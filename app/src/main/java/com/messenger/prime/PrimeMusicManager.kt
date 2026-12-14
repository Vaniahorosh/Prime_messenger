package com.messenger.prime

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.util.Log
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

data class TrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val path: String,
    val durationMs: Long,
    val durationStr: String = "00:00",
    val coverPath: String? = null,
    val isSaved: Boolean = false,
    val fileSize: Long = 0L,
    val sourceUrl: String? = null,
    val platformName: String? = null,
    val isPreview: Boolean = false
)

object PrimeMusicManager {

    interface PlayerListener {
        fun onTrackChanged(track: TrackItem?) {}
        fun onPlaybackStateChanged(isPlaying: Boolean) {}
        fun onProgressUpdated(progress: Long, duration: Long) {}
    }

    private val listeners = CopyOnWriteArrayList<WeakReference<PlayerListener>>()
    private val ioExecutor = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "PrimeMusicIO").apply { isDaemon = true }
    }
    private val coverCache = LruCache<String, Bitmap>(24)

    private var mediaPlayer: MediaPlayer? = null
    private var currentTrack: TrackItem? = null
    private var currentPlaylist: List<TrackItem> = emptyList()
    private var currentTrackIndex: Int = -1
    private var isPrepared: Boolean = false
    private var playbackGeneration: Long = 0L

    @Volatile
    var activeSourceChat: ActiveMediaSource? = null

    @Volatile
    var isRepeatOneEnabled: Boolean = false
        private set

    var mediaSession: MediaSessionCompat? = null
        private set

    @Volatile
    private var appContextRef: Context? = null

    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var wasPlayingBeforeTransientLoss = false

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        val ctx = appContextRef ?: return@OnAudioFocusChangeListener
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                wasPlayingBeforeTransientLoss = false
                if (isPlaying()) {
                    togglePlayPause(ctx)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (isPlaying()) {
                    wasPlayingBeforeTransientLoss = true
                    togglePlayPause(ctx)
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (wasPlayingBeforeTransientLoss && !isPlaying() && currentTrack != null) {
                    wasPlayingBeforeTransientLoss = false
                    togglePlayPause(ctx)
                }
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val progressRunnable = object : Runnable {
        override fun run() {
            val mp = mediaPlayer
            if (mp != null && isPrepared && mp.isPlaying) {
                val pos = try { mp.currentPosition.toLong() } catch (_: Exception) { 0L }
                val dur = try { mp.duration.toLong().coerceAtLeast(1L) } catch (_: Exception) { 1L }
                notifyProgress(pos, dur)
                handler.postDelayed(this, 250)
            }
        }
    }

    private fun showToastOnUi(context: Context, text: String) {
        handler.post {
            try {
                PrimeNotification.show(context, text)
            } catch (_: Exception) {}
        }
    }

    fun addListener(listener: PlayerListener) {
        listeners.removeAll { it.get() == null || it.get() === listener }
        listeners.add(WeakReference(listener))
        val mp = mediaPlayer
        val track = currentTrack
        if (mp != null && isPrepared && track != null) {
            val pos = try { mp.currentPosition.toLong().coerceAtLeast(0L) } catch (_: Exception) { 0L }
            val dur = try { mp.duration.toLong().coerceAtLeast(track.durationMs.coerceAtLeast(1L)) } catch (_: Exception) { track.durationMs.coerceAtLeast(1L) }
            listener.onProgressUpdated(pos, dur)
        } else if (track != null) {
            listener.onProgressUpdated(0L, track.durationMs.coerceAtLeast(1L))
        }
    }

    fun removeListener(listener: PlayerListener) {
        listeners.removeAll { it.get() == null || it.get() === listener }
    }

    fun isPlaying(): Boolean = try {
        isPrepared && mediaPlayer?.isPlaying == true
    } catch (_: Exception) {
        false
    }

    fun getCurrentPosition(): Long = try {
        if (isPrepared) mediaPlayer?.currentPosition?.toLong()?.coerceAtLeast(0L) ?: 0L else 0L
    } catch (_: Exception) {
        0L
    }

    fun getCurrentDuration(): Long {
        val mpDur = try {
            if (isPrepared) mediaPlayer?.duration?.toLong() ?: 0L else 0L
        } catch (_: Exception) {
            0L
        }
        return if (mpDur > 0L) mpDur else (currentTrack?.durationMs ?: 0L)
    }

    fun getCurrentTrack(): TrackItem? = currentTrack

    fun getCurrentPlaylist(): List<TrackItem> = currentPlaylist

    fun toggleRepeatOne(): Boolean {
        isRepeatOneEnabled = !isRepeatOneEnabled
        return isRepeatOneEnabled
    }

    fun setRepeatOne(enabled: Boolean) {
        isRepeatOneEnabled = enabled
    }

    private fun initMediaSessionIfNeeded(context: Context) {
        val appContext = context.applicationContext
        appContextRef = appContext
        val existing = mediaSession
        if (existing != null) {
            if (!existing.isActive) existing.isActive = true
            return
        }
        val session = MediaSessionCompat(appContext, "PrimeMusicSession")
        session.setCallback(object : MediaSessionCompat.Callback() {
            override fun onPlay() {
                if (!isPlaying()) togglePlayPause(appContext)
            }

            override fun onPause() {
                if (isPlaying()) togglePlayPause(appContext)
            }

            override fun onSkipToNext() {
                playNextTrack(appContext)
            }

            override fun onSkipToPrevious() {
                playPreviousTrack(appContext)
            }

            override fun onSeekTo(pos: Long) {
                seekTo(pos.toInt())
            }

            override fun onStop() {
                stopAndReleasePlayer(appContext)
            }
        })
        session.isActive = true
        mediaSession = session
    }

    private fun requestAudioFocus(context: Context) {
        val am = audioManager ?: (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.also {
            audioManager = it
        } ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(audioFocusChangeListener, handler)
                .build()
                .also { audioFocusRequest = it }
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(audioFocusChangeListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(audioFocusChangeListener)
        }
    }

    private fun updateService(context: Context) {
        try {
            val intent = Intent(context.applicationContext, PrimeMusicService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.applicationContext.startForegroundService(intent)
            } else {
                context.applicationContext.startService(intent)
            }
        } catch (e: Exception) {
            Log.e("PrimeMusic", "Failed to start music service", e)
        }
    }

    private fun stopService(context: Context) {
        try {
            val intent = Intent(context.applicationContext, PrimeMusicService::class.java)
            intent.action = "STOP_SERVICE"
            context.applicationContext.startService(intent)
        } catch (e: Exception) {
            Log.e("PrimeMusic", "Failed to stop music service", e)
        }
    }

    @JvmOverloads
    fun playTrack(
        context: Context,
        track: TrackItem,
        playlist: List<TrackItem> = listOf(track),
        sourceChat: ActiveMediaSource? = activeSourceChat
    ) {
        val appContext = context.applicationContext
        val cleanPath = track.path.replace("file://", "").trim()

        if (cleanPath.isEmpty()) {
            showToastOnUi(appContext, "Файл трека не найден")
            return
        }

        val isRemoteOrContent = cleanPath.startsWith("content://") ||
            cleanPath.startsWith("http://") ||
            cleanPath.startsWith("https://")
        if (!isRemoteOrContent && !File(cleanPath).exists()) {
            showToastOnUi(appContext, "Файл не найден на устройстве")
            return
        }

        // Stop other active voice/video players cleanly before starting music
        try {
            if (PrimeMediaPlaybackService.currentVoiceMessageId != null) {
                val stopVoice = Intent(appContext, PrimeMediaPlaybackService::class.java).apply {
                    action = "STOP_VOICE"
                }
                appContext.startService(stopVoice)
            }
        } catch (_: Throwable) {}
        try {
            PrimeVideoNoteBackgroundManager.stop(appContext)
        } catch (_: Throwable) {}

        val realTrack = track.copy(path = cleanPath)
        val gen = ++playbackGeneration

        initMediaSessionIfNeeded(appContext)
        activeSourceChat = sourceChat
        currentPlaylist = if (playlist.isNotEmpty()) playlist else listOf(realTrack)
        val foundIdx = currentPlaylist.indexOfFirst { it.path.replace("file://", "").trim() == cleanPath }
        currentTrackIndex = if (foundIdx >= 0) foundIdx else 0
        currentTrack = realTrack
        isPrepared = false
        wasPlayingBeforeTransientLoss = false

        releaseCurrentPlayerAsync()

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                if (isRemoteOrContent) {
                    setDataSource(appContext, Uri.parse(cleanPath))
                } else {
                    setDataSource(File(cleanPath).absolutePath)
                }
                setOnPreparedListener { player ->
                    if (gen != playbackGeneration) {
                        releasePlayerAsync(player)
                        return@setOnPreparedListener
                    }
                    try {
                        isPrepared = true
                        requestAudioFocus(appContext)
                        player.start()
                        val dur = player.duration.toLong().coerceAtLeast(1L)
                        val updatedTrack = realTrack.copy(durationMs = dur, durationStr = formatDuration(dur))
                        currentTrack = updatedTrack

                        updateMediaSessionMetadataAsync(updatedTrack, gen)
                        handler.post {
                            notifyTrackChanged(updatedTrack)
                            notifyPlaybackState(true)
                            notifyProgress(0L, dur)
                            updateService(appContext)
                        }
                        handler.removeCallbacks(progressRunnable)
                        handler.post(progressRunnable)
                    } catch (e: Exception) {
                        Log.e("PrimeMusic", "Error starting player", e)
                    }
                }
                setOnCompletionListener { player ->
                    if (gen != playbackGeneration) return@setOnCompletionListener
                    handler.post {
                        if (isRepeatOneEnabled) {
                            try {
                                player.seekTo(0)
                                player.start()
                                val dur = player.duration.toLong().coerceAtLeast(1L)
                                notifyProgress(0L, dur)
                                notifyPlaybackState(true)
                                handler.removeCallbacks(progressRunnable)
                                handler.post(progressRunnable)
                            } catch (e: Exception) {
                                Log.e("PrimeMusic", "Repeat playback failed", e)
                            }
                        } else if (currentPlaylist.size > 1) {
                            notifyPlaybackState(false)
                            playNextTrack(appContext)
                        } else {
                            handler.removeCallbacks(progressRunnable)
                            try {
                                player.seekTo(0)
                            } catch (_: Exception) {}
                            val dur = try { player.duration.toLong().coerceAtLeast(1L) } catch (_: Exception) { 1L }
                            notifyProgress(0L, dur)
                            notifyPlaybackState(false)
                            updateService(appContext)
                        }
                    }
                }
                setOnErrorListener { _, what, extra ->
                    Log.e("PrimeMusic", "MediaPlayer error: what=$what extra=$extra")
                    isPrepared = false
                    handler.post {
                        notifyPlaybackState(false)
                        showToastOnUi(appContext, "Ошибка воспроизведения аудио")
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
            updateMediaSessionMetadataAsync(realTrack, gen)
            notifyTrackChanged(realTrack)
            notifyProgress(0L, realTrack.durationMs.coerceAtLeast(1L))
        } catch (e: Exception) {
            Log.e("PrimeMusic", "Error setting up player for: ${realTrack.title}", e)
            showToastOnUi(appContext, "Ошибка воспроизведения аудио")
            handler.post {
                notifyPlaybackState(false)
            }
        }
    }

    fun togglePlayPause(context: Context) {
        val appContext = context.applicationContext
        val mp = mediaPlayer
        if (mp == null || !isPrepared) {
            val track = currentTrack
            if (track != null) {
                playTrack(appContext, track, currentPlaylist, activeSourceChat)
            }
            return
        }

        try {
            if (mp.isPlaying) {
                mp.pause()
                abandonAudioFocus()
                handler.removeCallbacks(progressRunnable)
                handler.post { notifyPlaybackState(false) }
            } else {
                requestAudioFocus(appContext)
                mp.start()
                handler.post { notifyPlaybackState(true) }
                handler.removeCallbacks(progressRunnable)
                handler.post(progressRunnable)
            }
            currentTrack?.let { updateMediaSessionMetadataAsync(it, playbackGeneration) }
            updateService(appContext)
        } catch (e: Exception) {
            Log.e("PrimeMusic", "Error toggling play pause", e)
        }
    }

    fun playNextTrack(context: Context) {
        if (currentPlaylist.isEmpty()) return
        currentTrackIndex = (currentTrackIndex + 1) % currentPlaylist.size
        val nextTrack = currentPlaylist[currentTrackIndex]
        playTrack(context, nextTrack, currentPlaylist, activeSourceChat)
    }

    fun playPreviousTrack(context: Context) {
        if (currentPlaylist.isEmpty()) return
        currentTrackIndex = if (currentTrackIndex - 1 < 0) currentPlaylist.size - 1 else currentTrackIndex - 1
        val prevTrack = currentPlaylist[currentTrackIndex]
        playTrack(context, prevTrack, currentPlaylist, activeSourceChat)
    }

    fun seekTo(positionMs: Int) {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        try {
            val dur = mp.duration.coerceAtLeast(1)
            val clamped = positionMs.coerceIn(0, dur)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                mp.seekTo(clamped.toLong(), MediaPlayer.SEEK_CLOSEST)
            } else {
                mp.seekTo(clamped)
            }
            notifyProgress(clamped.toLong(), dur.toLong())
            notifyPlaybackState(mp.isPlaying)
        } catch (e: Exception) {
            Log.e("PrimeMusic", "Error seeking", e)
        }
    }

    @JvmOverloads
    fun stopAndReleasePlayer(context: Context? = null) {
        playbackGeneration++
        isPrepared = false
        wasPlayingBeforeTransientLoss = false
        handler.removeCallbacks(progressRunnable)
        releaseCurrentPlayerAsync()
        abandonAudioFocus()

        if (context != null) {
            currentTrack = null
            currentPlaylist = emptyList()
            currentTrackIndex = -1
            activeSourceChat = null
            try {
                mediaSession?.setPlaybackState(
                    PlaybackStateCompat.Builder()
                        .setState(PlaybackStateCompat.STATE_STOPPED, 0L, 0f)
                        .build()
                )
                mediaSession?.isActive = false
                mediaSession?.release()
                mediaSession = null
            } catch (_: Exception) {}
            notifyPlaybackState(false)
            notifyTrackChanged(null)
            stopService(context)
        } else {
            notifyPlaybackState(false)
        }
    }

    private fun releaseCurrentPlayerAsync() {
        val old = mediaPlayer
        mediaPlayer = null
        if (old != null) {
            releasePlayerAsync(old)
        }
    }

    private fun releasePlayerAsync(mp: MediaPlayer) {
        try {
            mp.setOnPreparedListener(null)
            mp.setOnCompletionListener(null)
            mp.setOnErrorListener(null)
        } catch (_: Exception) {}
        ioExecutor.execute {
            try { mp.stop() } catch (_: Exception) {}
            try { mp.release() } catch (_: Exception) {}
        }
    }

    fun loadCoverBitmap(coverPath: String?, maxDim: Int = 512): Bitmap? {
        if (coverPath.isNullOrEmpty()) return null
        val key = "$coverPath#$maxDim"
        coverCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }

        val targetFile: File = if (coverPath.startsWith("http://", ignoreCase = true) ||
            coverPath.startsWith("https://", ignoreCase = true)
        ) {
            val cacheRoot = appContextRef?.cacheDir ?: PrimeApplication.appContext?.cacheDir ?: return null
            val coversDir = File(cacheRoot, "music_covers")
            if (!coversDir.exists()) coversDir.mkdirs()
            val cachedFile = File(coversDir, "remote_cover_${coverPath.hashCode()}.jpg")
            if (!cachedFile.exists() || cachedFile.length() == 0L) {
                var conn: java.net.HttpURLConnection? = null
                try {
                    conn = (java.net.URL(coverPath).openConnection() as java.net.HttpURLConnection).apply {
                        connectTimeout = 5000
                        readTimeout = 7000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Mozilla/5.0")
                    }
                    conn.connect()
                    if (conn.responseCode in 200..299) {
                        conn.inputStream.use { input ->
                            FileOutputStream(cachedFile).use { output ->
                                input.copyTo(output)
                                output.flush()
                            }
                        }
                    }
                } catch (_: Exception) {
                    if (cachedFile.exists() && cachedFile.length() == 0L) cachedFile.delete()
                } finally {
                    try { conn?.disconnect() } catch (_: Exception) {}
                }
            }
            cachedFile
        } else {
            File(coverPath)
        }

        if (!targetFile.exists() || targetFile.length() == 0L) return null
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(targetFile.absolutePath, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > maxDim || boundsOpts.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(targetFile.absolutePath, decodeOpts)?.also { bmp ->
                coverCache.put(key, bmp)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun updateMediaSessionMetadataAsync(track: TrackItem, expectedGen: Long) {
        val coverPath = track.coverPath
        val cachedBmp = coverPath?.let { coverCache.get("$it#384")?.takeIf { bmp -> !bmp.isRecycled } }

        val baseBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track.artist)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "Prime Collection")
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, track.durationMs.coerceAtLeast(0L))

        if (cachedBmp != null) {
            baseBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, cachedBmp)
            baseBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ART, cachedBmp)
            mediaSession?.setMetadata(baseBuilder.build())
            return
        }

        mediaSession?.setMetadata(baseBuilder.build())

        if (!coverPath.isNullOrEmpty()) {
            ioExecutor.execute {
                val bmp = loadCoverBitmap(coverPath, 384) ?: return@execute
                handler.post {
                    if (expectedGen != playbackGeneration) return@post
                    val current = currentTrack ?: return@post
                    val fullBuilder = MediaMetadataCompat.Builder()
                        .putString(MediaMetadataCompat.METADATA_KEY_TITLE, current.title)
                        .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, current.artist)
                        .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "Prime Collection")
                        .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, current.durationMs.coerceAtLeast(0L))
                        .putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, bmp)
                        .putBitmap(MediaMetadataCompat.METADATA_KEY_ART, bmp)
                    mediaSession?.setMetadata(fullBuilder.build())
                }
            }
        }
    }

    private fun notifyTrackChanged(track: TrackItem?) {
        if (track != null) {
            PrimeApplication.appContext?.let { appCtx ->
                try {
                    PluginRuntime.dispatchMediaPlay(appCtx, track.title, track.artist, track.path)
                } catch (_: Exception) {}
            }
        }
        handler.post {
            val toRemove = mutableListOf<WeakReference<PlayerListener>>()
            for (ref in listeners) {
                val l = ref.get()
                if (l != null) {
                    l.onTrackChanged(track)
                } else {
                    toRemove.add(ref)
                }
            }
            if (toRemove.isNotEmpty()) {
                listeners.removeAll(toRemove)
            }
        }
    }

    private fun notifyPlaybackState(isPlaying: Boolean) {
        handler.post {
            val state = if (currentTrack == null) {
                PlaybackStateCompat.STATE_STOPPED
            } else if (isPlaying) {
                PlaybackStateCompat.STATE_PLAYING
            } else {
                PlaybackStateCompat.STATE_PAUSED
            }
            val pos = getCurrentPosition()

            mediaSession?.setPlaybackState(
                PlaybackStateCompat.Builder()
                    .setState(state, pos, if (isPlaying) 1f else 0f)
                    .setActions(
                        PlaybackStateCompat.ACTION_PLAY or
                                PlaybackStateCompat.ACTION_PAUSE or
                                PlaybackStateCompat.ACTION_PLAY_PAUSE or
                                PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                                PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                                PlaybackStateCompat.ACTION_SEEK_TO or
                                PlaybackStateCompat.ACTION_STOP
                    )
                    .build()
            )

            val toRemove = mutableListOf<WeakReference<PlayerListener>>()
            for (ref in listeners) {
                val l = ref.get()
                if (l != null) {
                    l.onPlaybackStateChanged(isPlaying)
                } else {
                    toRemove.add(ref)
                }
            }
            if (toRemove.isNotEmpty()) {
                listeners.removeAll(toRemove)
            }
        }
    }

    private fun notifyProgress(pos: Long, dur: Long) {
        handler.post {
            val toRemove = mutableListOf<WeakReference<PlayerListener>>()
            for (ref in listeners) {
                val l = ref.get()
                if (l != null) {
                    l.onProgressUpdated(pos, dur)
                } else {
                    toRemove.add(ref)
                }
            }
            if (toRemove.isNotEmpty()) {
                listeners.removeAll(toRemove)
            }
        }
    }

    // --- Device & Saved Music Scanning ---

    fun getDeviceTracks(context: Context): List<TrackItem> {
        val list = mutableListOf<TrackItem>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE
        )

        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"
        val foundPaths = HashSet<String>()

        try {
            val cursor = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )

            cursor?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val dataCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

                while (c.moveToNext()) {
                    val path = c.getString(dataCol) ?: continue
                    if (foundPaths.contains(path)) continue
                    foundPaths.add(path)

                    val id = c.getLong(idCol).toString()
                    val title = c.getString(titleCol) ?: "Неизвестный трек"
                    val artist = c.getString(artistCol) ?: "Неизвестный исполнитель"
                    val dur = c.getLong(durCol)

                    list.add(
                        TrackItem(
                            id = id,
                            title = title,
                            artist = if (artist == "<unknown>") "Неизвестный исполнитель" else artist,
                            path = path,
                            durationMs = dur,
                            durationStr = formatDuration(dur)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("PrimeMusic", "Error loading device tracks", e)
        }

        return list
    }

    fun getSavedTracks(context: Context): List<TrackItem> {
        val list = mutableListOf<TrackItem>()
        val savedDir = File(context.filesDir, "saved_music")
        if (!savedDir.exists()) return list

        val files = savedDir.listFiles() ?: return list
        for (f in files) {
            if (f.isFile && (f.name.endsWith(".mp3") || f.name.endsWith(".m4a") || f.name.endsWith(".wav") || f.name.endsWith(".ogg"))) {
                val meta = extractMetadata(context, f.absolutePath)
                list.add(meta.copy(isSaved = true))
            }
        }
        return list
    }

    private fun buildRemoteSavedFileName(trackPath: String, title: String?): String {
        val cleanTitle = (title ?: "").trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .take(40)
            .ifEmpty { "track" }
        val ext = trackPath.substringBefore('?').substringAfterLast('.', "").lowercase(Locale.US)
            .takeIf { it in setOf("mp3", "m4a", "aac", "ogg", "flac", "wav") } ?: "mp3"
        val hash = Integer.toHexString(trackPath.hashCode())
        return "${cleanTitle}_$hash.$ext"
    }

    fun isTrackInCollection(context: Context, path: String, title: String? = null): Boolean {
        if (path.isEmpty()) return false
        val savedDir = File(context.filesDir, "saved_music")
        if (!savedDir.exists()) return false
        if (path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true)) {
            val hashSuffix = "_" + Integer.toHexString(path.hashCode()) + "."
            val exactName = buildRemoteSavedFileName(path, title)
            return savedDir.listFiles()?.any { it.name == exactName || it.name.contains(hashSuffix) } == true
        }
        val fileName = File(path.replace("file://", "").trim()).name
        if (fileName.isEmpty()) return false
        return savedDir.listFiles()?.any { it.name == fileName } == true
    }

    fun saveTrackToCollectionAsync(context: Context, track: TrackItem, onComplete: (TrackItem?) -> Unit) {
        val appCtx = context.applicationContext
        val cleanPath = track.path.replace("file://", "").trim()
        if (cleanPath.startsWith("http://", ignoreCase = true) || cleanPath.startsWith("https://", ignoreCase = true)) {
            ioExecutor.execute {
                val saved = try {
                    val savedDir = File(appCtx.filesDir, "saved_music")
                    if (!savedDir.exists()) savedDir.mkdirs()
                    val targetFile = File(savedDir, buildRemoteSavedFileName(cleanPath, track.title))
                    if (targetFile.exists() && targetFile.length() > 0L) {
                        null
                    } else {
                        val conn = (java.net.URL(cleanPath).openConnection() as java.net.HttpURLConnection).apply {
                            connectTimeout = 8000
                            readTimeout = 15000
                            instanceFollowRedirects = true
                            setRequestProperty("User-Agent", "Mozilla/5.0")
                        }
                        conn.connect()
                        if (conn.responseCode in 200..299) {
                            conn.inputStream.use { input ->
                                FileOutputStream(targetFile).use { output ->
                                    input.copyTo(output)
                                    output.flush()
                                }
                            }
                            val meta = extractMetadata(appCtx, targetFile.absolutePath)
                            meta.copy(
                                title = track.title.ifBlank { meta.title },
                                artist = track.artist.ifBlank { meta.artist },
                                coverPath = meta.coverPath ?: track.coverPath,
                                isSaved = true,
                                sourceUrl = track.sourceUrl,
                                platformName = track.platformName,
                                isPreview = track.isPreview
                            )
                        } else {
                            if (targetFile.exists()) targetFile.delete()
                            null
                        }
                    }
                } catch (e: Exception) {
                    Log.e("PrimeMusic", "Error saving remote track to collection", e)
                    null
                }
                handler.post { onComplete(saved) }
            }
            return
        }

        ioExecutor.execute {
            val saved = saveTrackToCollection(appCtx, cleanPath, track.title, track.artist)
            handler.post { onComplete(saved) }
        }
    }

    fun saveTrackToCollection(context: Context, sourcePath: String, title: String, artist: String): TrackItem? {
        if (sourcePath.isEmpty()) return null
        try {
            val savedDir = File(context.filesDir, "saved_music")
            if (!savedDir.exists()) savedDir.mkdirs()

            val srcFile = File(sourcePath.replace("file://", "").trim())
            val targetFile = File(savedDir, if (srcFile.name.isNotBlank()) srcFile.name else "music_${System.currentTimeMillis()}.mp3")
            if (targetFile.exists() && targetFile.length() > 0L) {
                return null
            }

            if (srcFile.exists()) {
                srcFile.copyTo(targetFile, overwrite = true)
            } else if (sourcePath.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(sourcePath))?.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        input.copyTo(output)
                    }
                }
            } else {
                return null
            }

            val meta = extractMetadata(context, targetFile.absolutePath)
            return meta.copy(
                title = if (title.isNotBlank()) title else meta.title,
                artist = if (artist.isNotBlank()) artist else meta.artist,
                isSaved = true
            )
        } catch (e: Exception) {
            Log.e("PrimeMusic", "Error saving track to collection", e)
            return null
        }
    }

    fun extractMetadata(context: Context, path: String?): TrackItem {
        if (path.isNullOrEmpty()) {
            return TrackItem("unknown", "Аудиозапись", "Неизвестный исполнитель", "", 0L, "00:00")
        }

        val cleanPath = path.replace("file://", "").trim()
        var title = "Аудиозапись"
        var artist = "Неизвестный исполнитель"
        var durMs = 0L
        var coverPath: String? = null

        try {
            val file = File(cleanPath)
            if (file.exists() && file.nameWithoutExtension.isNotBlank()) {
                title = file.nameWithoutExtension
            }
        } catch (_: Exception) {}

        val retriever = MediaMetadataRetriever()
        try {
            if (cleanPath.startsWith("content://")) {
                retriever.setDataSource(context, Uri.parse(cleanPath))
            } else {
                retriever.setDataSource(cleanPath)
            }

            val metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val metaDur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)

            if (!metaTitle.isNullOrBlank()) title = metaTitle
            if (!metaArtist.isNullOrBlank()) artist = metaArtist
            if (!metaDur.isNullOrBlank()) durMs = metaDur.toLongOrNull() ?: 0L

            val artBytes = retriever.embeddedPicture
            if (artBytes != null) {
                val coversDir = File(context.filesDir, "music_covers")
                if (!coversDir.exists()) coversDir.mkdirs()
                val coverFile = File(coversDir, "cover_${cleanPath.hashCode()}.jpg")
                if (!coverFile.exists()) {
                    FileOutputStream(coverFile).use { out ->
                        out.write(artBytes)
                    }
                }
                coverPath = coverFile.absolutePath
            }
        } catch (e: Exception) {
            Log.e("PrimeMusic", "Metadata extraction failed for $cleanPath", e)
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }

        return TrackItem(
            id = cleanPath,
            title = title,
            artist = artist,
            path = cleanPath,
            durationMs = durMs,
            durationStr = formatDuration(durMs),
            coverPath = coverPath
        )
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0) return "0:00"
        val totalSec = ms / 1000
        val min = totalSec / 60
        val sec = totalSec % 60
        return String.format(Locale.US, "%d:%02d", min, sec)
    }
}
