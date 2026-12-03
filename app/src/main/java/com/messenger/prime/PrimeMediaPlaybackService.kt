package com.messenger.prime

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class PrimeMediaPlaybackService : Service() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSessionCompat? = null
    private var progressJob: Job? = null
    private var avatarJob: Job? = null
    private val serviceJob = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Main + serviceJob)
    private var pendingInitialSeekProgress: Float = -1f
    private var cachedAvatarBitmap: Bitmap? = null
    private var lastMetadataDurationMs: Long = -1L

    companion object {
        private const val CHANNEL_ID = "prime_voice_playback_channel"
        private const val NOTIFICATION_ID = 2004

        private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
        val playbackState: StateFlow<PlaybackState> = _playbackState

        @Volatile
        var currentVoiceMessageId: String? = null

        @Volatile
        var currentVoiceAuthor: String? = null

        @Volatile
        var activeSourceChat: ActiveMediaSource? = null

        @Volatile
        var currentPlaybackSpeed: Float = 1.0f

        @JvmStatic
        fun observePlaybackState(
            lifecycleOwner: androidx.lifecycle.LifecycleOwner,
            listener: PlaybackStateListener
        ) {
            lifecycleOwner.lifecycleScope.launch {
                playbackState.collect { state ->
                    listener.onStateChanged(currentVoiceMessageId, state)
                }
            }
        }
    }

    fun interface PlaybackStateListener {
        fun onStateChanged(msgId: String?, state: PlaybackState)
    }

    sealed class PlaybackState {
        object Idle : PlaybackState()
        data class Playing(val progress: Float, val durationMs: Long) : PlaybackState()
        data class Paused(val progress: Float, val durationMs: Long) : PlaybackState()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        initMediaSession()

        player = ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )

            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    val dur = duration.coerceAtLeast(0L)
                    val pos = currentPosition.coerceAtLeast(0L)
                    val prog = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f

                    if (isPlaying) {
                        _playbackState.value = PlaybackState.Playing(prog, dur)
                        startProgressLoop()
                    } else {
                        stopProgressLoop()
                        if (currentVoiceMessageId != null) {
                            _playbackState.value = PlaybackState.Paused(prog, dur)
                        }
                    }
                    if (currentVoiceMessageId != null) {
                        updateMediaSessionPlaybackState(isPlaying, pos, dur)
                        updateNotificationIfActive(isPlaying)
                    }
                }

                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY) {
                        val p = player ?: return
                        val dur = p.duration.coerceAtLeast(0L)
                        val pending = pendingInitialSeekProgress
                        if (pending in 0f..1f && dur > 0L) {
                            pendingInitialSeekProgress = -1f
                            val targetMs = (pending * dur).toLong().coerceIn(0L, dur)
                            p.seekTo(targetMs)
                            _playbackState.value = if (p.isPlaying) {
                                PlaybackState.Playing(pending, dur)
                            } else {
                                PlaybackState.Paused(pending, dur)
                            }
                        }
                        if (dur > 0L && dur != lastMetadataDurationMs) {
                            updateMediaSessionMetadata(
                                author = currentVoiceAuthor ?: "Prime",
                                durationMs = dur,
                                avatar = cachedAvatarBitmap
                            )
                        }
                        updateMediaSessionPlaybackState(
                            p.isPlaying,
                            p.currentPosition.coerceAtLeast(0L),
                            dur
                        )
                    } else if (state == Player.STATE_ENDED) {
                        stopVoicePlayback()
                    }
                }
            })
        }
    }

    private fun initMediaSession() {
        if (mediaSession != null) return
        val session = MediaSessionCompat(applicationContext, "PrimeVoiceSession")
        session.setCallback(object : MediaSessionCompat.Callback() {
            override fun onPlay() {
                player?.play()
            }

            override fun onPause() {
                player?.pause()
            }

            override fun onSeekTo(pos: Long) {
                val p = player ?: return
                val dur = p.duration.coerceAtLeast(0L)
                val targetMs = if (dur > 0L) pos.coerceIn(0L, dur) else pos.coerceAtLeast(0L)
                p.seekTo(targetMs)
                val prog = if (dur > 0L) (targetMs.toFloat() / dur).coerceIn(0f, 1f) else 0f
                _playbackState.value = if (p.isPlaying) {
                    PlaybackState.Playing(prog, dur)
                } else {
                    PlaybackState.Paused(prog, dur)
                }
                updateMediaSessionPlaybackState(p.isPlaying, targetMs, dur)
            }

            override fun onStop() {
                stopVoicePlayback()
            }
        })
        mediaSession = session
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val p = player
                if (p != null && p.isPlaying) {
                    val dur = p.duration.coerceAtLeast(0L)
                    val pos = p.currentPosition.coerceAtLeast(0L)
                    val prog = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
                    _playbackState.value = PlaybackState.Playing(prog, dur)
                }
                delay(50)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        when (action) {
            "PLAY_VOICE" -> {
                val path = intent.getStringExtra("EXTRA_PATH")
                val author = intent.getStringExtra("EXTRA_AUTHOR")?.takeIf { it.isNotBlank() } ?: "Собеседник"
                val msgId = intent.getStringExtra("EXTRA_MSG_ID")
                val initialSeekProgress = intent.getFloatExtra("EXTRA_SEEK_PROGRESS", -1f)
                val chatName = intent.getStringExtra("EXTRA_CHAT_NAME")
                val deviceAddress = intent.getStringExtra("EXTRA_DEVICE_ADDRESS")
                val isNotes = intent.getBooleanExtra("EXTRA_IS_NOTES", false)

                if (path != null) {
                    // Stop conflicting active audio sources (music & background video note)
                    try {
                        PrimeMusicManager.stopAndReleasePlayer(applicationContext)
                    } catch (_: Throwable) {}
                    try {
                        PrimeVideoNoteBackgroundManager.stop(applicationContext)
                    } catch (_: Throwable) {}

                    currentVoiceMessageId = msgId
                    currentVoiceAuthor = author
                    activeSourceChat = if (!chatName.isNullOrBlank() || !deviceAddress.isNullOrBlank() || isNotes) {
                        ActiveMediaSource(
                            chatName = chatName.orEmpty(),
                            deviceAddress = deviceAddress.orEmpty(),
                            isNotes = isNotes,
                            messageId = msgId
                        )
                    } else {
                        null
                    }
                    lastMetadataDurationMs = -1L
                    cachedAvatarBitmap = null

                    val savedSpeed = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                        .getFloat("video_note_playback_speed", 1.0f)
                        .coerceIn(0.5f, 3.0f)
                    currentPlaybackSpeed = savedSpeed

                    val metadata = MediaMetadata.Builder()
                        .setTitle("Голосовое сообщение")
                        .setArtist(author)
                        .build()

                    val mediaItem = MediaItem.Builder()
                        .setUri(path)
                        .setMediaMetadata(metadata)
                        .build()

                    mediaSession?.isActive = true
                    updateMediaSessionMetadata(author, 0L, null)
                    updateMediaSessionPlaybackState(true, 0L, 0L)
                    startForegroundWithNotification(author, isPlaying = true, avatar = null)
                    loadAvatarAsync(msgId, author, deviceAddress)

                    player?.let { p ->
                        pendingInitialSeekProgress = if (initialSeekProgress in 0f..1f) initialSeekProgress else -1f
                        p.setMediaItem(mediaItem)
                        p.prepare()
                        try {
                            p.setPlaybackSpeed(savedSpeed)
                        } catch (_: Exception) {}
                        if (initialSeekProgress in 0f..1f && p.duration > 0) {
                            p.seekTo((initialSeekProgress * p.duration).toLong())
                            pendingInitialSeekProgress = -1f
                        }
                        p.play()
                    }
                }
            }
            "PAUSE_VOICE" -> {
                player?.pause()
            }
            "RESUME_VOICE" -> {
                player?.play()
            }
            "TOGGLE_VOICE" -> {
                player?.let { p ->
                    if (p.isPlaying) p.pause() else p.play()
                }
            }
            "SET_SPEED" -> {
                val speed = intent.getFloatExtra("EXTRA_SPEED", 1.0f).coerceIn(0.5f, 3.0f)
                currentPlaybackSpeed = speed
                getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                    .edit()
                    .putFloat("video_note_playback_speed", speed)
                    .apply()
                player?.let { p ->
                    try {
                        p.setPlaybackSpeed(speed)
                    } catch (_: Exception) {}
                    updateMediaSessionPlaybackState(
                        p.isPlaying,
                        p.currentPosition.coerceAtLeast(0L),
                        p.duration.coerceAtLeast(0L)
                    )
                }
            }
            "SEEK_VOICE" -> {
                val prog = intent.getFloatExtra("EXTRA_PROGRESS", -1f)
                player?.let { p ->
                    if (prog in 0f..1f) {
                        val dur = p.duration
                        if (dur > 0) {
                            val targetMs = (prog * dur).toLong().coerceIn(0L, dur)
                            p.seekTo(targetMs)
                            _playbackState.value = if (p.isPlaying) {
                                PlaybackState.Playing(prog, dur)
                            } else {
                                PlaybackState.Paused(prog, dur)
                            }
                            updateMediaSessionPlaybackState(p.isPlaying, targetMs, dur)
                        } else {
                            pendingInitialSeekProgress = prog
                        }
                    }
                }
            }
            "STOP_VOICE" -> {
                pendingInitialSeekProgress = -1f
                stopVoicePlayback()
            }
        }
        return START_NOT_STICKY
    }

    private fun stopVoicePlayback() {
        stopProgressLoop()
        avatarJob?.cancel()
        avatarJob = null
        try {
            player?.stop()
        } catch (_: Exception) {}
        currentVoiceMessageId = null
        currentVoiceAuthor = null
        activeSourceChat = null
        cachedAvatarBitmap = null
        lastMetadataDurationMs = -1L
        _playbackState.value = PlaybackState.Idle

        try {
            mediaSession?.setPlaybackState(
                PlaybackStateCompat.Builder()
                    .setState(PlaybackStateCompat.STATE_STOPPED, 0L, 0f)
                    .build()
            )
            mediaSession?.isActive = false
        } catch (_: Exception) {}

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateMediaSessionMetadata(author: String, durationMs: Long, avatar: Bitmap?) {
        val session = mediaSession ?: return
        lastMetadataDurationMs = durationMs
        val builder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, "Голосовое сообщение")
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, author)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "Prime Messenger")
        if (durationMs > 0L) {
            builder.putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs)
        }
        if (avatar != null && !avatar.isRecycled) {
            builder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, avatar)
            builder.putBitmap(MediaMetadataCompat.METADATA_KEY_ART, avatar)
        }
        session.setMetadata(builder.build())
    }

    private fun updateMediaSessionPlaybackState(isPlaying: Boolean, positionMs: Long, durationMs: Long) {
        val session = mediaSession ?: return
        val state = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        val speed = if (isPlaying) currentPlaybackSpeed else 0f
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setState(state, positionMs.coerceAtLeast(0L), speed)
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                            PlaybackStateCompat.ACTION_PAUSE or
                            PlaybackStateCompat.ACTION_PLAY_PAUSE or
                            PlaybackStateCompat.ACTION_SEEK_TO or
                            PlaybackStateCompat.ACTION_STOP
                )
                .build()
        )
        if (durationMs > 0L && durationMs != lastMetadataDurationMs) {
            updateMediaSessionMetadata(currentVoiceAuthor ?: "Собеседник", durationMs, cachedAvatarBitmap)
        }
    }

    private fun loadAvatarAsync(expectedMsgId: String?, author: String, deviceAddress: String?) {
        avatarJob?.cancel()
        avatarJob = scope.launch(Dispatchers.IO) {
            val bmp = decodeSenderAvatar(author, deviceAddress)
            withContext(Dispatchers.Main) {
                if (bmp != null && currentVoiceMessageId == expectedMsgId) {
                    cachedAvatarBitmap = bmp
                    val p = player
                    val dur = p?.duration?.coerceAtLeast(0L) ?: 0L
                    updateMediaSessionMetadata(author, dur, bmp)
                    updateNotificationIfActive(p?.isPlaying == true)
                }
            }
        }
    }

    private fun decodeSenderAvatar(author: String, deviceAddress: String?): Bitmap? {
        return try {
            val dir = filesDir ?: return null
            val candidates = listOfNotNull(
                deviceAddress?.takeIf { it.isNotBlank() }?.let { File(dir, "rec_avatar_${it}.jpg") },
                deviceAddress?.takeIf { it.isNotBlank() }?.let { File(dir, "rec_avatar_${it}.gif") },
                author.takeIf { it.isNotBlank() }?.let { File(dir, "rec_avatar_${it}.jpg") },
                author.takeIf { it.isNotBlank() }?.let { File(dir, "rec_avatar_${it}.gif") }
            )
            val file = candidates.firstOrNull { it.exists() && it.length() > 0 } ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > 256 || bounds.outHeight / sample > 256) {
                sample *= 2
            }
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (_: Throwable) {
            null
        }
    }

    private fun buildVoiceNotification(author: String, isPlaying: Boolean, avatar: Bitmap?): Notification {
        val src = activeSourceChat
        val openIntent = Intent(this, ChatListActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (src != null) {
                if (src.isNotes) {
                    putExtra("EXTRA_CHAT_NAME", "Заметки")
                    putExtra("EXTRA_DEVICE_ADDRESS", "notes_chat_item")
                } else {
                    if (src.chatName.isNotEmpty()) putExtra("EXTRA_CHAT_NAME", src.chatName)
                    if (src.deviceAddress.isNotEmpty()) putExtra("EXTRA_DEVICE_ADDRESS", src.deviceAddress)
                }
                if (!src.messageId.isNullOrEmpty()) {
                    putExtra("EXTRA_TARGET_MESSAGE_ID", src.messageId)
                }
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 2004, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(this, PrimeMediaPlaybackService::class.java).apply {
            action = "TOGGLE_VOICE"
        }
        val togglePendingIntent = PendingIntent.getService(
            this, 2005, toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, PrimeMediaPlaybackService::class.java).apply {
            action = "STOP_VOICE"
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 2006, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val mediaStyle = androidx.media.app.NotificationCompat.MediaStyle()
            .setShowActionsInCompactView(0, 1)
        mediaSession?.sessionToken?.let { token ->
            mediaStyle.setMediaSession(token)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Голосовое сообщение")
            .setContentText(author)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentIntent(pendingIntent)
            .setOngoing(isPlaying)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play,
                if (isPlaying) "Пауза" else "Воспроизвести",
                togglePendingIntent
            )
            .addAction(R.drawable.ic_close, "Закрыть", stopPendingIntent)
            .setStyle(mediaStyle)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (avatar != null && !avatar.isRecycled) {
            builder.setLargeIcon(avatar)
        }
        return builder.build()
    }

    private fun startForegroundWithNotification(author: String, isPlaying: Boolean, avatar: Bitmap?) {
        val notification = buildVoiceNotification(author, isPlaying, avatar)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {}
    }

    private fun updateNotificationIfActive(isPlaying: Boolean) {
        if (currentVoiceMessageId == null) return
        val author = currentVoiceAuthor ?: "Собеседник"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIFICATION_ID, buildVoiceNotification(author, isPlaying, cachedAvatarBitmap))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Голосовые сообщения",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Управление голосовыми сообщениями в шторке уведомлений"
                setSound(null, null)
                enableVibration(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        stopProgressLoop()
        avatarJob?.cancel()
        serviceJob.cancel()
        try {
            mediaSession?.isActive = false
            mediaSession?.release()
        } catch (_: Exception) {}
        mediaSession = null
        player?.release()
        player = null
        currentVoiceMessageId = null
        currentVoiceAuthor = null
        activeSourceChat = null
        _playbackState.value = PlaybackState.Idle
        super.onDestroy()
    }
}
