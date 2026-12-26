package com.messenger.prime

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.messenger.prime.databinding.DialogMediaPlayerSheetBinding
import java.util.Locale
import java.util.concurrent.Executors

class PrimeMusicPlayerDialog(private val context: Context) : PrimeMusicManager.PlayerListener {

    private var dialog: BottomSheetDialog? = null
    private var binding: DialogMediaPlayerSheetBinding? = null
    private var playlistAdapter: MusicTrackAdapter? = null
    private var isUserTrackingSeekBar = false
    private var pendingSeekProgress: Float = 0f
    private var currentDurationMs: Long = 1L
    private var playPauseAnimator: ValueAnimator? = null
    private var lastMorphedPlaying: Boolean? = null
    private var coverLoadToken: Long = 0L

    companion object {
        private val coverExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "PrimePlayerCover").apply { isDaemon = true }
        }
    }

    @JvmOverloads
    fun show(
        initialTrack: TrackItem? = null,
        playlist: List<TrackItem> = emptyList(),
        sourceChat: ActiveMediaSource? = PrimeMusicManager.activeSourceChat
    ) {
        if (dialog != null && dialog?.isShowing == true) {
            if (initialTrack != null) {
                PrimeMusicManager.playTrack(context, initialTrack, playlist, sourceChat)
            }
            return
        }

        val b = DialogMediaPlayerSheetBinding.inflate(LayoutInflater.from(context))
        binding = b
        lastMorphedPlaying = null

        val d = BottomSheetDialog(context, R.style.Theme_Prime_BottomSheetDialog)
        d.dismissWithAnimation = true
        d.setContentView(b.root)

        d.setOnShowListener {
            val bottomSheetView = d.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            if (bottomSheetView != null) {
                bottomSheetView.setBackgroundColor(Color.TRANSPARENT)
                val lp = bottomSheetView.layoutParams
                if (lp != null) {
                    val density = context.resources.displayMetrics.density
                    val maxSheetW = (560f * density).toInt()
                    val screenW = context.resources.displayMetrics.widthPixels
                    lp.width = if (screenW > maxSheetW) maxSheetW else ViewGroup.LayoutParams.MATCH_PARENT
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    bottomSheetView.layoutParams = lp
                }
                val behavior = BottomSheetBehavior.from(bottomSheetView)
                behavior.state = BottomSheetBehavior.STATE_EXPANDED
                behavior.skipCollapsed = true
                behavior.isFitToContents = true
            }
            b.blurViewPlayerSheet.post {
                if (d.isShowing) {
                    setBlurAutoUpdateSafe(b.blurViewPlayerSheet, true)
                    b.blurViewPlayerSheet.invalidate()
                }
            }
        }

        d.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.4f)
        }

        val activityRoot = (context as? Activity)?.window?.decorView?.findViewById<ViewGroup>(android.R.id.content)
        if (activityRoot != null) {
            val windowBackground = (context as Activity).window.decorView.background
            val overlayColor = getDefaultBlurOverlayColor(b.root.context)
            b.blurViewPlayerSheet.setupBlur(activityRoot, 20f, overlayColor, windowBackground)
        }

        val accentColor = ColorAccentManager.getCurrentAccentColor(context)
        val accentCsl = ColorStateList.valueOf(accentColor)
        val onAccentColor = ColorAccentManager.getOnAccentColor(accentColor)
        val inactiveTrackColor = ColorUtils.setAlphaComponent(accentColor, 56)
        val stopDotColor = ColorUtils.setAlphaComponent(accentColor, 140)

        b.sbPlayerProgress.setColors(accentColor, inactiveTrackColor, stopDotColor)
        b.ivPlayerCoverFallback.imageTintList = accentCsl
        b.ivPlayerPlayPause.imageTintList = ColorStateList.valueOf(onAccentColor)

        b.tvPlayerTitle.isSelected = true

        playlistAdapter = MusicTrackAdapter(
            tracks = PrimeMusicManager.getCurrentPlaylist(),
            onTrackClick = { track ->
                PrimeMusicManager.playTrack(context, track, PrimeMusicManager.getCurrentPlaylist(), sourceChat)
            },
            onSelectionChanged = { _ -> },
            isQueueMode = true
        )
        b.rvPlayerPlaylist.adapter = playlistAdapter

        b.btnPlayerPlayPauseContainer.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            PrimeMusicManager.togglePlayPause(context)
        }

        b.btnPlayerPrev.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            PrimeMusicManager.playPreviousTrack(context)
        }

        b.btnPlayerNext.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            PrimeMusicManager.playNextTrack(context)
        }

        b.btnPlayerRepeat.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            val enabled = PrimeMusicManager.toggleRepeatOne()
            updateRepeatButtonUi(enabled)
        }

        b.btnPlayerSaveCollection.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            val track = PrimeMusicManager.getCurrentTrack() ?: return@setOnClickListener
            if (PrimeMusicManager.isTrackInCollection(context, track.path, track.title)) {
                PrimeNotification.show(context, "Трек уже в коллекции")
                updateSaveButtonUi(track)
                return@setOnClickListener
            }
            PrimeMusicManager.saveTrackToCollectionAsync(context, track) { saved ->
                if (saved != null) {
                    PrimeNotification.show(context, "Трек сохранен в коллекцию")
                } else {
                    PrimeNotification.show(context, "Трек уже в коллекции")
                }
                updateSaveButtonUi(PrimeMusicManager.getCurrentTrack())
            }
        }

        b.sbPlayerProgress.onScrubStateChangeListener = { scrubbing ->
            isUserTrackingSeekBar = scrubbing
            if (!scrubbing) {
                val targetMs = (pendingSeekProgress.coerceIn(0f, 1f) * currentDurationMs.coerceAtLeast(1L)).toInt()
                PrimeMusicManager.seekTo(targetMs)
            }
        }
        b.sbPlayerProgress.onScrubProgressListener = { prog ->
            pendingSeekProgress = prog
            val previewMs = (prog.coerceIn(0f, 1f) * currentDurationMs.coerceAtLeast(1L)).toLong()
            b.tvPlayerCurrentTime.text = PrimeMusicManager.formatDuration(previewMs)
        }

        d.setOnDismissListener {
            playPauseAnimator?.cancel()
            playPauseAnimator = null
            setBlurAutoUpdateSafe(b.blurViewPlayerSheet, false)
            PrimeMusicManager.removeListener(this)
            dialog = null
            binding = null
        }

        dialog = d
        PrimeMusicManager.addListener(this)
        updateRepeatButtonUi(PrimeMusicManager.isRepeatOneEnabled)

        d.show()

        if (initialTrack != null) {
            PrimeMusicManager.playTrack(context, initialTrack, playlist, sourceChat)
        } else if (PrimeMusicManager.getCurrentTrack() == null && playlist.isNotEmpty()) {
            PrimeMusicManager.playTrack(context, playlist[0], playlist, sourceChat)
        } else {
            updateUI(PrimeMusicManager.getCurrentTrack())
        }
    }

    private fun updateRepeatButtonUi(enabled: Boolean) {
        val b = binding ?: return
        val accentColor = ColorAccentManager.getCurrentAccentColor(context)
        val density = context.resources.displayMetrics.density
        if (enabled) {
            b.btnPlayerRepeat.imageTintList = ColorStateList.valueOf(accentColor)
            b.btnPlayerRepeat.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14f * density
                setColor(ColorUtils.setAlphaComponent(accentColor, 32))
            }
        } else {
            b.btnPlayerRepeat.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.prime_text_secondary))
            b.btnPlayerRepeat.setBackgroundResource(android.R.color.transparent)
        }
    }

    private fun updateSaveButtonUi(track: TrackItem?) {
        val b = binding ?: return
        val accentColor = ColorAccentManager.getCurrentAccentColor(context)
        val inCollection = track != null && PrimeMusicManager.isTrackInCollection(context, track.path, track.title)
        if (inCollection) {
            b.btnPlayerSaveCollection.setImageResource(R.drawable.ic_done)
            b.btnPlayerSaveCollection.imageTintList = ColorStateList.valueOf(accentColor)
        } else {
            b.btnPlayerSaveCollection.setImageResource(R.drawable.ic_download)
            b.btnPlayerSaveCollection.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.prime_text_secondary))
        }
    }

    private fun applyPlayPauseMorph(isPlaying: Boolean, animate: Boolean) {
        val b = binding ?: return
        b.ivPlayerPlayPause.setImageResource(if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play)

        val density = context.resources.displayMetrics.density
        val accentColor = ColorAccentManager.getCurrentAccentColor(context)
        val targetRadius = if (isPlaying) 18f * density else 32f * density
        val existingBg = b.btnPlayerPlayPauseContainer.background as? GradientDrawable
        val bg = (existingBg?.mutate() as? GradientDrawable) ?: GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(accentColor)
        }
        bg.setColor(accentColor)
        b.btnPlayerPlayPauseContainer.backgroundTintList = null
        b.btnPlayerPlayPauseContainer.background = bg

        if (!animate || lastMorphedPlaying == null || PrimeTransitions.areAnimationsDisabled(context)) {
            bg.cornerRadius = targetRadius
            lastMorphedPlaying = isPlaying
            return
        }
        if (lastMorphedPlaying == isPlaying) return
        lastMorphedPlaying = isPlaying

        val startRadius = if (isPlaying) 32f * density else 18f * density
        playPauseAnimator?.cancel()
        playPauseAnimator = ValueAnimator.ofFloat(startRadius, targetRadius).apply {
            duration = 170L
            interpolator = FastOutSlowInInterpolator()
            addUpdateListener { anim ->
                bg.cornerRadius = anim.animatedValue as Float
            }
            start()
        }
    }

    private fun updateUI(track: TrackItem?) {
        val b = binding ?: return
        val isPlaying = PrimeMusicManager.isPlaying()
        applyPlayPauseMorph(isPlaying, animate = false)
        updateSaveButtonUi(track)
        updateRepeatButtonUi(PrimeMusicManager.isRepeatOneEnabled)

        if (track == null) {
            b.tvPlayerTitle.text = "Трек не выбран"
            b.tvPlayerArtist.text = "Выберите трек из списка"
            b.tvPlayerPlatformBadge.visibility = View.GONE
            b.ivPlayerCover.setImageDrawable(null)
            b.ivPlayerCover.visibility = View.GONE
            b.ivPlayerCoverFallback.visibility = View.VISIBLE
            currentDurationMs = 1L
            b.sbPlayerProgress.isPlaying = false
            b.sbPlayerProgress.setProgress(0f)
            b.tvPlayerCurrentTime.text = "0:00"
            b.tvPlayerTotalTime.text = "0:00"
            b.tvPlayerQueueCount.text = "0"
            return
        }

        b.tvPlayerTitle.text = track.title
        b.tvPlayerArtist.text = track.artist
        if (!track.platformName.isNullOrBlank()) {
            val accentColor = ColorAccentManager.getCurrentAccentColor(context)
            val density = context.resources.displayMetrics.density
            b.tvPlayerPlatformBadge.text = if (track.isPreview) {
                "${track.platformName} · Превью"
            } else {
                track.platformName
            }
            b.tvPlayerPlatformBadge.setTextColor(accentColor)
            b.tvPlayerPlatformBadge.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 10f * density
                setColor(ColorUtils.setAlphaComponent(accentColor, 28))
                setStroke((1f * density).toInt().coerceAtLeast(1), ColorUtils.setAlphaComponent(accentColor, 72))
            }
            b.tvPlayerPlatformBadge.visibility = View.VISIBLE
        } else {
            b.tvPlayerPlatformBadge.visibility = View.GONE
        }

        val durMs = PrimeMusicManager.getCurrentDuration().coerceAtLeast(track.durationMs).coerceAtLeast(1L)
        currentDurationMs = durMs
        val posMs = PrimeMusicManager.getCurrentPosition().coerceIn(0L, durMs)
        b.sbPlayerProgress.isPlaying = isPlaying
        if (!isUserTrackingSeekBar) {
            b.sbPlayerProgress.setProgress((posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f))
            b.tvPlayerCurrentTime.text = PrimeMusicManager.formatDuration(posMs)
            b.tvPlayerTotalTime.text = PrimeMusicManager.formatDuration(durMs)
        }

        val playlist = PrimeMusicManager.getCurrentPlaylist()
        val activeIdx = playlist.indexOfFirst { it.id == track.id || it.path == track.path }
        b.tvPlayerQueueCount.text = if (playlist.isNotEmpty() && activeIdx >= 0) {
            String.format(Locale.US, "%d / %d", activeIdx + 1, playlist.size)
        } else {
            playlist.size.toString()
        }

        playlistAdapter?.updateTracks(playlist)
        playlistAdapter?.setActiveTrack(track.id, isPlaying)

        val token = ++coverLoadToken
        val coverPath = track.coverPath
        if (coverPath.isNullOrEmpty()) {
            b.ivPlayerCover.setImageDrawable(null)
            b.ivPlayerCover.visibility = View.GONE
            b.ivPlayerCoverFallback.visibility = View.VISIBLE
            b.blurViewPlayerSheet.setOverlayColor(getDefaultBlurOverlayColor(b.root.context))
            return
        }

        val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        coverExecutor.execute {
            val bmp = PrimeMusicManager.loadCoverBitmap(coverPath, 512)
            val tint = if (bmp != null) extractAdaptiveOverlayColor(bmp, isDark) else null
            b.root.post {
                val activeBinding = binding ?: return@post
                if (token != coverLoadToken || dialog?.isShowing != true) return@post
                if (bmp != null && !bmp.isRecycled) {
                    activeBinding.ivPlayerCover.setImageBitmap(bmp)
                    activeBinding.ivPlayerCover.visibility = View.VISIBLE
                    activeBinding.ivPlayerCoverFallback.visibility = View.GONE
                    if (tint != null) {
                        activeBinding.blurViewPlayerSheet.setOverlayColor(tint)
                    }
                } else {
                    activeBinding.ivPlayerCover.setImageDrawable(null)
                    activeBinding.ivPlayerCover.visibility = View.GONE
                    activeBinding.ivPlayerCoverFallback.visibility = View.VISIBLE
                    activeBinding.blurViewPlayerSheet.setOverlayColor(getDefaultBlurOverlayColor(activeBinding.root.context))
                }
            }
        }
    }

    private fun extractAdaptiveOverlayColor(bitmap: Bitmap, isDarkTheme: Boolean): Int {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) {
            return getDefaultBlurOverlayColor(context)
        }

        var redSum = 0L
        var greenSum = 0L
        var blueSum = 0L
        var sampleCount = 0

        val stepX = (width / 10).coerceAtLeast(1)
        val stepY = (height / 10).coerceAtLeast(1)

        for (x in 0 until width step stepX) {
            for (y in 0 until height step stepY) {
                val pixel = bitmap.getPixel(x, y)
                redSum += Color.red(pixel)
                greenSum += Color.green(pixel)
                blueSum += Color.blue(pixel)
                sampleCount++
            }
        }

        if (sampleCount == 0) {
            return getDefaultBlurOverlayColor(context)
        }

        val avgRed = (redSum / sampleCount).toInt()
        val avgGreen = (greenSum / sampleCount).toInt()
        val avgBlue = (blueSum / sampleCount).toInt()
        val rawColor = Color.rgb(avgRed, avgGreen, avgBlue)
        val baseSurface = if (isDarkTheme) Color.parseColor("#0F172A") else Color.parseColor("#FFFFFF")
        val mutedColor = ColorUtils.blendARGB(baseSurface, rawColor, if (isDarkTheme) 0.35f else 0.22f)
        val alpha = if (isDarkTheme) 0x72 else 0x62
        return ColorUtils.setAlphaComponent(mutedColor, alpha)
    }

    override fun onTrackChanged(track: TrackItem?) {
        updateUI(track)
    }

    override fun onPlaybackStateChanged(isPlaying: Boolean) {
        applyPlayPauseMorph(isPlaying, animate = true)
        binding?.sbPlayerProgress?.isPlaying = isPlaying
        val track = PrimeMusicManager.getCurrentTrack()
        playlistAdapter?.setActiveTrack(track?.id, isPlaying)
    }

    override fun onProgressUpdated(progress: Long, duration: Long) {
        val b = binding ?: return
        val safeDur = duration.coerceAtLeast(1L)
        currentDurationMs = safeDur
        if (!isUserTrackingSeekBar) {
            b.sbPlayerProgress.isPlaying = PrimeMusicManager.isPlaying()
            b.sbPlayerProgress.setProgress((progress.coerceIn(0L, safeDur).toFloat() / safeDur.toFloat()).coerceIn(0f, 1f))
            b.tvPlayerCurrentTime.text = PrimeMusicManager.formatDuration(progress)
            b.tvPlayerTotalTime.text = PrimeMusicManager.formatDuration(safeDur)
        }
    }

    fun dismiss() {
        playPauseAnimator?.cancel()
        playPauseAnimator = null
        PrimeMusicManager.removeListener(this)
        dialog?.dismiss()
        dialog = null
        binding = null
    }
}
