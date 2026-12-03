package com.messenger.prime

import android.content.Intent
import android.content.res.ColorStateList
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.messenger.prime.databinding.ActivityChatListContentBinding
import kotlinx.coroutines.launch
import java.util.Locale

class ChatListMediaIslandController(
    private val activity: ChatListActivity,
    private val binding: ActivityChatListContentBinding,
    private val onNavigateToSource: (ActiveMediaSource) -> Unit,
    private val onVisibilityChanged: () -> Unit
) : PrimeMusicManager.PlayerListener {

    private enum class ActiveKind { NONE, VIDEO_NOTE, VOICE, MUSIC }

    private var activeKind = ActiveKind.NONE
    private var isBlurInitialized = false
    private var isAttached = false

    private val speedPopupController = SpeedSliderPopupController(
        menuBlur = binding.layoutChatListSpeedMenuBlur,
        itemsContainer = binding.layoutChatListSpeedItemsContainer,
        dismissView = binding.viewChatListSpeedMenuDismiss,
        anchorButton = binding.btnChatListMediaSpeed
    ) { speed ->
        when (activeKind) {
            ActiveKind.VIDEO_NOTE -> PrimeVideoNoteBackgroundManager.setSpeed(activity, speed)
            ActiveKind.VOICE -> {
                val intent = Intent(activity, PrimeMediaPlaybackService::class.java).apply {
                    action = "SET_SPEED"
                    putExtra("EXTRA_SPEED", speed)
                }
                activity.startService(intent)
            }
            else -> Unit
        }
    }

    init {
        binding.pbChatListMediaProgress.max = 1000
        binding.tvChatListMediaTitle.isSelected = true

        binding.btnChatListMediaPlayPause.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            when (activeKind) {
                ActiveKind.VIDEO_NOTE -> PrimeVideoNoteBackgroundManager.togglePlayPause(activity)
                ActiveKind.VOICE -> {
                    val intent = Intent(activity, PrimeMediaPlaybackService::class.java).apply {
                        action = "TOGGLE_VOICE"
                    }
                    activity.startService(intent)
                }
                ActiveKind.MUSIC -> PrimeMusicManager.togglePlayPause(activity)
                ActiveKind.NONE -> Unit
            }
        }

        binding.btnChatListMediaClose.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            speedPopupController.hideImmediate()
            when (activeKind) {
                ActiveKind.VIDEO_NOTE -> PrimeVideoNoteBackgroundManager.stop(activity)
                ActiveKind.VOICE -> {
                    val intent = Intent(activity, PrimeMediaPlaybackService::class.java).apply {
                        action = "STOP_VOICE"
                    }
                    activity.startService(intent)
                }
                ActiveKind.MUSIC -> PrimeMusicManager.stopAndReleasePlayer(activity)
                ActiveKind.NONE -> Unit
            }
        }

        binding.btnChatListMediaSpeed.setOnClickListener {
            speedPopupController.cycleNextSpeed()
        }

        binding.btnChatListMediaSpeed.setOnLongClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            speedPopupController.openAnimated()
            true
        }

        binding.layoutChatListMediaIsland.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            when (activeKind) {
                ActiveKind.VIDEO_NOTE -> {
                    PrimeVideoNoteBackgroundManager.state.value?.source?.let(onNavigateToSource)
                }
                ActiveKind.VOICE -> {
                    PrimeMediaPlaybackService.activeSourceChat?.let(onNavigateToSource)
                }
                ActiveKind.MUSIC -> {
                    val src = PrimeMusicManager.activeSourceChat
                    if (src != null) {
                        onNavigateToSource(src)
                    } else if (PrimeMusicManager.getCurrentTrack() != null) {
                        PrimeMusicPlayerDialog(activity).show(null, PrimeMusicManager.getCurrentPlaylist())
                    }
                }
                ActiveKind.NONE -> Unit
            }
        }
    }

    fun attach() {
        if (isAttached) return
        isAttached = true

        PrimeMusicManager.addListener(this)

        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    PrimeVideoNoteBackgroundManager.state.collect {
                        renderActiveMedia()
                    }
                }
                launch {
                    PrimeMediaPlaybackService.playbackState.collect {
                        renderActiveMedia()
                    }
                }
            }
        }

        renderActiveMedia()
    }

    fun onResume() {
        PrimeMusicManager.addListener(this)
        if (binding.layoutChatListMediaIsland.visibility == View.VISIBLE) {
            setBlurAutoUpdateSafe(binding.layoutChatListMediaIsland, true)
            applyBlurIntensity(binding.layoutChatListMediaIsland, 18f)
        }
        renderActiveMedia()
    }

    fun onPause() {
        speedPopupController.hideImmediate()
        setBlurAutoUpdateSafe(binding.layoutChatListMediaIsland, false)
    }

    fun onDestroy() {
        speedPopupController.hideImmediate()
        PrimeMusicManager.removeListener(this)
    }

    override fun onTrackChanged(track: TrackItem?) {
        activity.runOnUiThread { renderActiveMedia() }
    }

    override fun onPlaybackStateChanged(isPlaying: Boolean) {
        activity.runOnUiThread { renderActiveMedia() }
    }

    override fun onProgressUpdated(progress: Long, duration: Long) {
        activity.runOnUiThread {
            if (activeKind == ActiveKind.MUSIC) {
                updateProgressBar(progress.toInt(), duration.toInt())
            }
        }
    }

    private fun renderActiveMedia() {
        if (activity.isFinishing || activity.isDestroyed) return

        val bgVideo = PrimeVideoNoteBackgroundManager.state.value
        val voiceMsgId = PrimeMediaPlaybackService.currentVoiceMessageId
        val voiceState = PrimeMediaPlaybackService.playbackState.value
        val musicTrack = PrimeMusicManager.getCurrentTrack()

        when {
            bgVideo != null -> {
                activeKind = ActiveKind.VIDEO_NOTE
                showIsland()
                applyAccentColors()
                binding.ivChatListMediaTypeIcon.setImageResource(R.drawable.ic_video)
                binding.tvChatListMediaTitle.text = bgVideo.senderName.ifBlank { "Видеосообщение" }
                binding.tvChatListMediaSubtitle.text = buildSubtitle("Кружок", bgVideo.source)
                binding.btnChatListMediaPlayPause.setImageResource(
                    if (bgVideo.isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play
                )
                binding.pbChatListMediaProgress.isWaveActive = bgVideo.isPlaying
                binding.btnChatListMediaSpeed.visibility = View.VISIBLE
                binding.btnChatListMediaSpeed.text = SpeedSliderPopupController.formatCompactSpeed(bgVideo.speed)
                updateProgressBar(bgVideo.positionMs, bgVideo.durationMs)
            }
            voiceMsgId != null && voiceState !is PrimeMediaPlaybackService.PlaybackState.Idle -> {
                activeKind = ActiveKind.VOICE
                showIsland()
                applyAccentColors()
                val isPlaying = voiceState is PrimeMediaPlaybackService.PlaybackState.Playing
                val prog = when (voiceState) {
                    is PrimeMediaPlaybackService.PlaybackState.Playing -> voiceState.progress
                    is PrimeMediaPlaybackService.PlaybackState.Paused -> voiceState.progress
                    else -> 0f
                }
                val durMs = when (voiceState) {
                    is PrimeMediaPlaybackService.PlaybackState.Playing -> voiceState.durationMs
                    is PrimeMediaPlaybackService.PlaybackState.Paused -> voiceState.durationMs
                    else -> 0L
                }
                val curMs = (prog * durMs).toInt()
                binding.ivChatListMediaTypeIcon.setImageResource(R.drawable.ic_mic)
                binding.tvChatListMediaTitle.text = PrimeMediaPlaybackService.currentVoiceAuthor?.ifBlank { null }
                    ?: "Голосовое сообщение"
                binding.tvChatListMediaSubtitle.text = buildSubtitle("Голосовое сообщение", PrimeMediaPlaybackService.activeSourceChat)
                binding.btnChatListMediaPlayPause.setImageResource(
                    if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play
                )
                binding.pbChatListMediaProgress.isWaveActive = isPlaying
                binding.btnChatListMediaSpeed.visibility = View.VISIBLE
                binding.btnChatListMediaSpeed.text = SpeedSliderPopupController.formatCompactSpeed(
                    SpeedSliderPopupController.getSavedSpeed(activity)
                )
                updateProgressBar(curMs, durMs.toInt())
            }
            musicTrack != null -> {
                activeKind = ActiveKind.MUSIC
                showIsland()
                applyAccentColors()
                binding.ivChatListMediaTypeIcon.setImageResource(R.drawable.ic_music)
                binding.tvChatListMediaTitle.text = musicTrack.title
                binding.tvChatListMediaSubtitle.text = buildSubtitle(musicTrack.artist, PrimeMusicManager.activeSourceChat)
                binding.btnChatListMediaPlayPause.setImageResource(
                    if (PrimeMusicManager.isPlaying()) R.drawable.ic_media_pause else R.drawable.ic_media_play
                )
                binding.pbChatListMediaProgress.isWaveActive = PrimeMusicManager.isPlaying()
                binding.btnChatListMediaSpeed.visibility = View.GONE
                speedPopupController.hideImmediate()
                val durMs = PrimeMusicManager.getCurrentDuration().coerceAtLeast(musicTrack.durationMs)
                val posMs = PrimeMusicManager.getCurrentPosition()
                updateProgressBar(posMs.toInt(), durMs.toInt())
            }
            else -> {
                activeKind = ActiveKind.NONE
                binding.pbChatListMediaProgress.isWaveActive = false
                hideIsland()
            }
        }
    }

    private fun buildSubtitle(primary: String, source: ActiveMediaSource?): String {
        val chatLabel = when {
            source == null -> null
            source.isNotes -> "Заметки"
            source.chatName.isNotBlank() -> source.chatName
            source.deviceAddress.isNotBlank() -> source.deviceAddress
            else -> null
        }
        return if (!chatLabel.isNullOrBlank() && !chatLabel.equals(primary, ignoreCase = true)) {
            "$primary • $chatLabel"
        } else {
            primary
        }
    }

    private fun updateProgressBar(currentMs: Int, durationMs: Int) {
        val safeDur = durationMs.coerceAtLeast(0)
        val safeCur = if (safeDur > 0) currentMs.coerceIn(0, safeDur) else 0
        if (safeDur > 0) {
            val max = binding.pbChatListMediaProgress.max.coerceAtLeast(1)
            binding.pbChatListMediaProgress.progress = ((safeCur.toLong() * max) / safeDur).toInt().coerceIn(0, max)
        } else {
            binding.pbChatListMediaProgress.progress = 0
        }
        val curSec = safeCur / 1000
        val durSec = safeDur / 1000
        binding.tvChatListMediaTime.text = String.format(
            Locale.US,
            "%02d:%02d / %02d:%02d",
            curSec / 60, curSec % 60,
            durSec / 60, durSec % 60
        )
    }

    private fun applyAccentColors() {
        val accent = ColorAccentManager.getCurrentAccentColor(activity)
        val onAccent = ColorAccentManager.getOnAccentColor(accent)
        val accentCsl = ColorStateList.valueOf(accent)
        binding.btnChatListMediaPlayPause.backgroundTintList = accentCsl
        binding.btnChatListMediaPlayPause.imageTintList = ColorStateList.valueOf(onAccent)
        binding.ivChatListMediaTypeIcon.imageTintList = accentCsl
        binding.pbChatListMediaProgress.progressTintList = accentCsl
        binding.tvChatListMediaTime.setTextColor(accent)
        binding.btnChatListMediaSpeed.setTextColor(accent)
    }

    private fun ensureBlurInitialized() {
        if (isBlurInitialized) return
        val blurTarget = (binding.root as? ViewGroup)
            ?: activity.window?.decorView?.findViewById<ViewGroup>(android.R.id.content)
            ?: return
        binding.layoutChatListMediaIsland.setupBlur(
            rootView = blurTarget,
            blurRadius = 18f,
            tintColor = getDefaultBlurOverlayColor(activity),
            frameClearDrawable = activity.window?.decorView?.background
        )
        isBlurInitialized = true
    }

    private fun showIsland() {
        val island = binding.layoutChatListMediaIsland
        ensureBlurInitialized()
        setBlurAutoUpdateSafe(island, true)
        applyBlurIntensity(island, 18f)

        if (island.visibility == View.VISIBLE) return
        island.animate().cancel()
        island.visibility = View.VISIBLE
        onVisibilityChanged()

        if (PrimeTransitions.areAnimationsDisabled(activity)) {
            island.alpha = 1f
            island.translationY = 0f
            return
        }

        val density = activity.resources.displayMetrics.density
        island.alpha = 0f
        island.translationY = -12f * density
        island.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(170L)
            .setInterpolator(FastOutSlowInInterpolator())
            .start()
    }

    private fun hideIsland() {
        speedPopupController.hideImmediate()
        val island = binding.layoutChatListMediaIsland
        if (island.visibility != View.VISIBLE) {
            setBlurAutoUpdateSafe(island, false)
            return
        }

        island.animate().cancel()
        if (PrimeTransitions.areAnimationsDisabled(activity)) {
            island.visibility = View.GONE
            island.alpha = 1f
            island.translationY = 0f
            setBlurAutoUpdateSafe(island, false)
            onVisibilityChanged()
            return
        }

        val density = activity.resources.displayMetrics.density
        island.animate()
            .translationY(-10f * density)
            .alpha(0f)
            .setDuration(140L)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                island.visibility = View.GONE
                island.alpha = 1f
                island.translationY = 0f
                setBlurAutoUpdateSafe(island, false)
                onVisibilityChanged()
            }
            .start()
    }
}
