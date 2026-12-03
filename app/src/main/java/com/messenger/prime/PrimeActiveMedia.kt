package com.messenger.prime

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.concurrent.Executors

data class ActiveMediaSource(
    val chatName: String,
    val deviceAddress: String,
    val isNotes: Boolean = false,
    val messageId: String? = null
)

sealed class ActiveMediaNavigationTarget {
    data class Notes(val messageId: String?) : ActiveMediaNavigationTarget()
    object AiChat : ActiveMediaNavigationTarget()
    data class PeerChat(
        val targetName: String,
        val deviceAddress: String,
        val messageId: String?
    ) : ActiveMediaNavigationTarget()
    object MusicDialogFallback : ActiveMediaNavigationTarget()
}

object ActiveMediaNavigationHelper {
    private val notesAliases = setOf(
        "заметки",
        "notes_chat_item",
        "заметки (избранное)",
        "notes",
        "избранное"
    )

    private val aiAliases = setOf(
        "prime ai",
        "ai prime chat",
        "ai_prime_chat"
    )

    fun isNotesName(value: String?): Boolean {
        val trimmed = value?.trim()?.lowercase(java.util.Locale.ROOT) ?: return false
        return trimmed in notesAliases
    }

    fun isAiName(value: String?): Boolean {
        val trimmed = value?.trim()?.lowercase(java.util.Locale.ROOT) ?: return false
        return trimmed in aiAliases
    }

    fun resolveDestination(
        source: ActiveMediaSource,
        chats: List<ChatModel>,
        displayNameLookup: (id: String, name: String) -> String?,
        boundMacLookup: (name: String) -> String?
    ): ActiveMediaNavigationTarget {
        if (source.isNotes ||
            source.deviceAddress.equals("notes_chat_item", ignoreCase = true) ||
            isNotesName(source.chatName)
        ) {
            return ActiveMediaNavigationTarget.Notes(source.messageId)
        }

        if (source.deviceAddress.equals("ai_prime_chat", ignoreCase = true) ||
            isAiName(source.chatName)
        ) {
            return ActiveMediaNavigationTarget.AiChat
        }

        val rawName = source.chatName.trim()
        val rawAddr = source.deviceAddress.trim()
        if (rawName.isEmpty() && rawAddr.isEmpty()) {
            return ActiveMediaNavigationTarget.MusicDialogFallback
        }

        val peerChats = chats.filter {
            !it.id.equals("notes_chat_item", ignoreCase = true) &&
                !it.id.equals("ai_prime_chat", ignoreCase = true) &&
                !it.id.equals("block_test_contact", ignoreCase = true)
        }

        val macFromBinding = if (rawAddr.isEmpty() && rawName.isNotEmpty()) {
            boundMacLookup(rawName)?.trim().orEmpty()
        } else {
            ""
        }

        val matchedChat = when {
            rawAddr.isNotEmpty() -> {
                peerChats.firstOrNull { it.id.equals(rawAddr, ignoreCase = true) }
                    ?: if (rawName.isNotEmpty()) {
                        peerChats.firstOrNull {
                            it.name.equals(rawName, ignoreCase = true) ||
                                displayNameLookup(it.id, it.name).equals(rawName, ignoreCase = true)
                        }
                    } else null
            }
            macFromBinding.isNotEmpty() -> {
                peerChats.firstOrNull { it.id.equals(macFromBinding, ignoreCase = true) }
                    ?: peerChats.firstOrNull {
                        it.name.equals(rawName, ignoreCase = true) ||
                            displayNameLookup(it.id, it.name).equals(rawName, ignoreCase = true)
                    }
            }
            else -> {
                peerChats.firstOrNull {
                    it.name.equals(rawName, ignoreCase = true) ||
                        displayNameLookup(it.id, it.name).equals(rawName, ignoreCase = true)
                }
            }
        }

        val resolvedAddress = matchedChat?.id?.takeIf { it.isNotBlank() }
            ?: rawAddr.ifEmpty { macFromBinding }
        val resolvedName = matchedChat?.name?.takeIf { it.isNotBlank() }
            ?: rawName.ifEmpty { resolvedAddress }

        return ActiveMediaNavigationTarget.PeerChat(
            targetName = resolvedName,
            deviceAddress = resolvedAddress,
            messageId = source.messageId
        )
    }
}

data class BackgroundVideoNoteState(
    val isPlaying: Boolean,
    val senderName: String,
    val videoPath: String,
    val shape: String,
    val positionMs: Int,
    val durationMs: Int,
    val speed: Float,
    val source: ActiveMediaSource?
)

object PrimeVideoNoteBackgroundManager {
    private val _state = MutableStateFlow<BackgroundVideoNoteState?>(null)
    val state: StateFlow<BackgroundVideoNoteState?> = _state

    private var mediaPlayer: MediaPlayer? = null
    private var mediaSessionManager: VideoNoteMediaSessionManager? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val handler = Handler(Looper.getMainLooper())
    private val releaseExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "PrimeBgVideoRelease").apply { isDaemon = true }
    }

    private val progressRunnable = object : Runnable {
        override fun run() {
            val curState = _state.value ?: return
            val mp = mediaPlayer ?: return
            if (curState.isPlaying) {
                val pos = try { mp.currentPosition } catch (_: Exception) { curState.positionMs }
                val dur = try { mp.duration.takeIf { it > 0 } ?: curState.durationMs } catch (_: Exception) { curState.durationMs }
                _state.value = curState.copy(positionMs = pos, durationMs = dur)
                handler.postDelayed(this, 150)
            }
        }
    }

    @JvmStatic
    fun handoffFromChat(
        context: Context,
        videoPath: String,
        senderName: String,
        shape: String,
        positionMs: Int,
        durationMs: Int,
        isPlaying: Boolean,
        speed: Float,
        source: ActiveMediaSource?
    ) {
        if (videoPath.isEmpty() || !File(videoPath).exists()) return
        val appContext = context.applicationContext
        stopInternal(appContext, clearState = false)

        val initialState = BackgroundVideoNoteState(
            isPlaying = isPlaying,
            senderName = senderName,
            videoPath = videoPath,
            shape = shape,
            positionMs = positionMs.coerceAtLeast(0),
            durationMs = durationMs.coerceAtLeast(0),
            speed = speed,
            source = source
        )
        _state.value = initialState

        val sessionMgr = VideoNoteMediaSessionManager(
            appContext,
            object : VideoNoteMediaSessionManager.OnMediaSessionActionListener {
                override fun onMediaPlay() {
                    setPlaying(appContext, true)
                }

                override fun onMediaPause() {
                    setPlaying(appContext, false)
                }

                override fun onMediaStop() {
                    stop(appContext)
                }

                override fun onMediaSeekTo(positionMs: Long) {
                    seekTo(positionMs.toInt())
                }
            }
        )
        mediaSessionManager = sessionMgr
        sessionMgr.startMediaSession(senderName, videoPath, durationMs, isPlaying, source)

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(videoPath)
                setOnPreparedListener { prepared ->
                    val actualDur = prepared.duration.coerceAtLeast(durationMs)
                    val cur = _state.value ?: return@setOnPreparedListener
                    val clampedPos = cur.positionMs.coerceIn(0, actualDur.coerceAtLeast(1))
                    if (clampedPos > 0) {
                        try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                prepared.seekTo(clampedPos.toLong(), MediaPlayer.SEEK_CLOSEST)
                            } else {
                                prepared.seekTo(clampedPos)
                            }
                        } catch (_: Exception) {}
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && kotlin.math.abs(cur.speed - 1.0f) > 0.05f) {
                        try {
                            val params = prepared.playbackParams
                            params.speed = cur.speed
                            prepared.playbackParams = params
                        } catch (_: Exception) {}
                    }
                    _state.value = cur.copy(durationMs = actualDur, positionMs = clampedPos)
                    if (cur.isPlaying) {
                        requestFocus(appContext)
                        prepared.start()
                        handler.removeCallbacks(progressRunnable)
                        handler.post(progressRunnable)
                    }
                    sessionMgr.updateDurationIfNeeded(senderName, videoPath, actualDur, cur.isPlaying, source)
                    sessionMgr.updatePlaybackState(cur.isPlaying, clampedPos.toLong(), if (cur.isPlaying) cur.speed else 0f)
                }
                setOnCompletionListener {
                    stop(appContext)
                }
                setOnErrorListener { _, _, _ ->
                    stop(appContext)
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (_: Exception) {
            stop(appContext)
        }
    }

    @JvmStatic
    fun togglePlayPause(context: Context) {
        val cur = _state.value ?: return
        setPlaying(context, !cur.isPlaying)
    }

    @JvmStatic
    fun setPlaying(context: Context, play: Boolean) {
        val appContext = context.applicationContext
        val cur = _state.value ?: return
        val mp = mediaPlayer ?: return
        try {
            if (play) {
                requestFocus(appContext)
                if (!mp.isPlaying) mp.start()
                handler.removeCallbacks(progressRunnable)
                handler.post(progressRunnable)
            } else {
                if (mp.isPlaying) mp.pause()
                handler.removeCallbacks(progressRunnable)
                abandonFocus()
            }
            val pos = try { mp.currentPosition } catch (_: Exception) { cur.positionMs }
            _state.value = cur.copy(isPlaying = play, positionMs = pos)
            mediaSessionManager?.updatePlaybackState(play, pos.toLong(), if (play) cur.speed else 0f)
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun seekTo(positionMs: Int) {
        val cur = _state.value ?: return
        val mp = mediaPlayer ?: return
        val dur = try { mp.duration.takeIf { it > 0 } ?: cur.durationMs } catch (_: Exception) { cur.durationMs }
        val clamped = if (dur > 0) positionMs.coerceIn(0, dur) else positionMs.coerceAtLeast(0)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                mp.seekTo(clamped.toLong(), MediaPlayer.SEEK_CLOSEST)
            } else {
                mp.seekTo(clamped)
            }
            _state.value = cur.copy(positionMs = clamped)
            mediaSessionManager?.updatePlaybackState(cur.isPlaying, clamped.toLong(), if (cur.isPlaying) cur.speed else 0f)
        } catch (_: Exception) {}
    }

    @JvmStatic
    fun setSpeed(context: Context, speed: Float) {
        val cur = _state.value ?: return
        val safeSpeed = speed.coerceIn(0.5f, 3.0f)
        context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            .edit()
            .putFloat("video_note_playback_speed", safeSpeed)
            .apply()
        val mp = mediaPlayer
        if (mp != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val wasPlaying = mp.isPlaying
                val params = mp.playbackParams
                params.speed = safeSpeed
                mp.playbackParams = params
                if (!wasPlaying && mp.isPlaying) {
                    mp.pause()
                }
            } catch (_: Exception) {}
        }
        val pos = try { mp?.currentPosition ?: cur.positionMs } catch (_: Exception) { cur.positionMs }
        _state.value = cur.copy(speed = safeSpeed, positionMs = pos)
        mediaSessionManager?.updatePlaybackState(cur.isPlaying, pos.toLong(), if (cur.isPlaying) safeSpeed else 0f)
    }

    @JvmStatic
    fun claimForChat(context: Context, messageId: String?): BackgroundVideoNoteState? {
        val cur = _state.value ?: return null
        val matches = messageId == null || cur.source?.messageId == null || cur.source.messageId == messageId
        if (!matches) return null
        val pos = try { mediaPlayer?.currentPosition ?: cur.positionMs } catch (_: Exception) { cur.positionMs }
        val snapshot = cur.copy(positionMs = pos)
        stop(context)
        return snapshot
    }

    @JvmStatic
    fun stop(context: Context) {
        stopInternal(context.applicationContext, clearState = true)
    }

    private fun stopInternal(appContext: Context, clearState: Boolean) {
        handler.removeCallbacks(progressRunnable)
        val mpToRelease = mediaPlayer
        mediaPlayer = null
        if (mpToRelease != null) {
            try {
                mpToRelease.setOnPreparedListener(null)
                mpToRelease.setOnCompletionListener(null)
                mpToRelease.setOnErrorListener(null)
            } catch (_: Exception) {}
            releaseExecutor.execute {
                try { mpToRelease.stop() } catch (_: Exception) {}
                try { mpToRelease.release() } catch (_: Exception) {}
            }
        }
        mediaSessionManager?.stopMediaSession()
        mediaSessionManager = null
        abandonFocus()
        if (clearState) {
            _state.value = null
        }
    }

    private fun requestFocus(context: Context) {
        val am = audioManager ?: (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.also {
            audioManager = it
        } ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .build()
                .also { audioFocusRequest = it }
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }
    }

    private fun abandonFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(null)
        }
    }
}
