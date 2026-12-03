package com.messenger.prime

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.util.LruCache
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Publishes system MediaSession and Notification for Video Notes so they show up
 * in Android system media controls (Notification Shade, Lock Screen, Wearables)
 * and respond to System Media Play/Pause/Stop actions.
 */
class VideoNoteMediaSessionManager(
    context: Context,
    private val actionListener: OnMediaSessionActionListener? = null
) {
    interface OnMediaSessionActionListener {
        fun onMediaPlay()
        fun onMediaPause()
        fun onMediaStop()
        fun onMediaSeekTo(positionMs: Long) {}
    }

    private val appContext = context.applicationContext
    private var mediaSession: MediaSessionCompat? = null
    private var notificationManager: NotificationManager? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionVersion = AtomicInteger(0)

    private var lastSenderName: String = "Собеседник"
    private var lastVideoPath: String? = null
    private var lastDurationMs: Int = 0
    private var lastIsPlaying: Boolean = false
    private var lastThumbnail: Bitmap? = null
    private var lastSource: ActiveMediaSource? = null

    init {
        notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Воспроизведение кружков",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Управление воспроизведением видеосообщений"
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    @JvmOverloads
    fun startMediaSession(
        senderName: String,
        videoPath: String?,
        durationMs: Int,
        isPlaying: Boolean,
        source: ActiveMediaSource? = null
    ) {
        val version = sessionVersion.incrementAndGet()
        lastSenderName = senderName
        lastVideoPath = videoPath
        lastDurationMs = durationMs
        lastIsPlaying = isPlaying
        lastSource = source

        try {
            val session = mediaSession ?: MediaSessionCompat(appContext, "PrimeVideoNoteSession").apply {
                setCallback(object : MediaSessionCompat.Callback() {
                    override fun onPlay() {
                        actionListener?.onMediaPlay()
                        updatePlaybackState(true, controller.playbackState?.position ?: 0L, 1.0f)
                    }

                    override fun onPause() {
                        actionListener?.onMediaPause()
                        updatePlaybackState(false, controller.playbackState?.position ?: 0L, 0.0f)
                    }

                    override fun onSeekTo(pos: Long) {
                        actionListener?.onMediaSeekTo(pos)
                        val speed = if (lastIsPlaying) 1.0f else 0.0f
                        updatePlaybackState(lastIsPlaying, pos, speed)
                    }

                    override fun onStop() {
                        actionListener?.onMediaStop()
                        stopMediaSession()
                    }
                })
            }.also { mediaSession = it }

            if (!session.isActive) {
                session.isActive = true
            }
            activeManager = this

            val cachedThumb = if (!videoPath.isNullOrEmpty()) thumbnailCache.get(videoPath) else null
            lastThumbnail = cachedThumb
            applyMetadataAndNotify(session, senderName, durationMs, isPlaying, cachedThumb)

            if (cachedThumb == null && !videoPath.isNullOrEmpty()) {
                thumbnailExecutor.execute {
                    val decoded = decodeThumbnailSync(videoPath) ?: return@execute
                    thumbnailCache.put(videoPath, decoded)
                    mainHandler.post {
                        if (sessionVersion.get() == version && mediaSession === session && session.isActive) {
                            lastThumbnail = decoded
                            applyMetadataAndNotify(session, senderName, lastDurationMs, lastIsPlaying, decoded)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @JvmOverloads
    fun updateDurationIfNeeded(
        senderName: String,
        videoPath: String?,
        durationMs: Int,
        isPlaying: Boolean,
        source: ActiveMediaSource? = lastSource
    ) {
        val session = mediaSession ?: return
        if (!session.isActive) return
        if (durationMs > 0 && durationMs != lastDurationMs) {
            lastSenderName = senderName
            lastVideoPath = videoPath
            lastDurationMs = durationMs
            lastIsPlaying = isPlaying
            lastSource = source
            applyMetadataAndNotify(session, senderName, durationMs, isPlaying, lastThumbnail)
        }
    }

    private fun applyMetadataAndNotify(
        session: MediaSessionCompat,
        senderName: String,
        durationMs: Int,
        isPlaying: Boolean,
        videoThumbnail: Bitmap?
    ) {
        val metadataBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, "Видеосообщение")
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, senderName)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "Prime Messenger")
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs.coerceAtLeast(1).toLong())

        videoThumbnail?.let {
            metadataBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it)
            metadataBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ART, it)
        }

        session.setMetadata(metadataBuilder.build())
        updatePlaybackStateInternal(session, isPlaying, session.controller.playbackState?.position ?: 0L, if (isPlaying) 1.0f else 0.0f, forceRefreshNotification = true)
    }

    private fun decodeThumbnailSync(videoPath: String): Bitmap? {
        var retriever: MediaMetadataRetriever? = null
        return try {
            retriever = MediaMetadataRetriever()
            retriever.setDataSource(videoPath)
            val raw = retriever.getFrameAtTime(100000) ?: return null
            val maxDim = 256
            if (raw.width > maxDim || raw.height > maxDim) {
                val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height)
                val targetW = (raw.width * scale).toInt().coerceAtLeast(1)
                val targetH = (raw.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
                if (scaled !== raw) raw.recycle()
                scaled
            } else {
                raw
            }
        } catch (_: Exception) {
            null
        } finally {
            try { retriever?.release() } catch (_: Exception) {}
        }
    }

    fun updatePlaybackState(isPlaying: Boolean, positionMs: Long, speed: Float) {
        val session = mediaSession ?: return
        updatePlaybackStateInternal(session, isPlaying, positionMs, speed, forceRefreshNotification = false)
    }

    private fun updatePlaybackStateInternal(
        session: MediaSessionCompat,
        isPlaying: Boolean,
        positionMs: Long,
        speed: Float,
        forceRefreshNotification: Boolean
    ) {
        val stateChanged = lastIsPlaying != isPlaying
        lastIsPlaying = isPlaying
        val state = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        val actions = PlaybackStateCompat.ACTION_PLAY or
                PlaybackStateCompat.ACTION_PAUSE or
                PlaybackStateCompat.ACTION_PLAY_PAUSE or
                PlaybackStateCompat.ACTION_SEEK_TO or
                PlaybackStateCompat.ACTION_STOP

        val playbackState = PlaybackStateCompat.Builder()
            .setActions(actions)
            .setState(state, positionMs.coerceAtLeast(0L), speed)
            .build()

        session.setPlaybackState(playbackState)
        if (forceRefreshNotification || stateChanged) {
            showMediaNotification(lastSenderName, isPlaying, lastThumbnail)
        }
    }

    private fun showMediaNotification(senderName: String, isPlaying: Boolean, thumbnail: Bitmap?) {
        val session = mediaSession ?: return

        val openIntent = Intent(appContext, ChatListActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            lastSource?.let { src ->
                putExtra("EXTRA_CHAT_NAME", src.chatName)
                putExtra("EXTRA_DEVICE_ADDRESS", if (src.isNotes) "notes_chat_item" else src.deviceAddress)
                if (!src.messageId.isNullOrEmpty()) {
                    putExtra("EXTRA_TARGET_MESSAGE_ID", src.messageId)
                }
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext, 2025, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIntent = PendingIntent.getBroadcast(
            appContext,
            2026,
            Intent(ACTION_VIDEO_NOTE_PLAY_PAUSE).setPackage(appContext.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getBroadcast(
            appContext,
            2027,
            Intent(ACTION_VIDEO_NOTE_STOP).setPackage(appContext.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setContentTitle("Видеосообщение")
                .setContentText(senderName)
                .setSubText("Prime Messenger")
                .setSmallIcon(R.drawable.ic_camera)
                .setLargeIcon(thumbnail)
                .setContentIntent(pendingIntent)
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .addAction(
                    if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play,
                    if (isPlaying) "Пауза" else "Воспроизвести",
                    playPauseIntent
                )
                .addAction(R.drawable.ic_cancel, "Закрыть", stopIntent)
                .setStyle(
                    MediaStyle()
                        .setMediaSession(session.sessionToken)
                        .setShowActionsInCompactView(0, 1)
                )
                .setOngoing(isPlaying)
                .build()

            notificationManager?.notify(NOTIFICATION_ID, notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun stopMediaSession() {
        sessionVersion.incrementAndGet()
        if (activeManager === this) {
            activeManager = null
        }
        try {
            mediaSession?.apply {
                isActive = false
                release()
            }
            mediaSession = null
            notificationManager?.cancel(NOTIFICATION_ID)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    companion object {
        private const val CHANNEL_ID = "prime_video_note_playback"
        private const val NOTIFICATION_ID = 2025
        const val ACTION_VIDEO_NOTE_PLAY_PAUSE = "ACTION_VIDEO_NOTE_PLAY_PAUSE"
        const val ACTION_VIDEO_NOTE_STOP = "ACTION_VIDEO_NOTE_STOP"

        @Volatile
        private var activeManager: VideoNoteMediaSessionManager? = null

        @JvmStatic
        fun handleNotificationAction(action: String) {
            val mgr = activeManager ?: return
            when (action) {
                ACTION_VIDEO_NOTE_PLAY_PAUSE -> {
                    if (mgr.lastIsPlaying) {
                        mgr.actionListener?.onMediaPause()
                    } else {
                        mgr.actionListener?.onMediaPlay()
                    }
                }
                ACTION_VIDEO_NOTE_STOP -> {
                    mgr.actionListener?.onMediaStop()
                    mgr.stopMediaSession()
                }
            }
        }

        private val thumbnailCache = LruCache<String, Bitmap>(8)
        private val thumbnailExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "PrimeVideoThumb").apply { isDaemon = true }
        }
    }
}
