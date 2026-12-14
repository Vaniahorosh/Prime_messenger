package com.messenger.prime

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.messenger.prime.databinding.ActivityChatPlaceholderBinding

class ChatPlaceholderActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatPlaceholderBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val isEmbedded = try {
            androidx.window.embedding.ActivityEmbeddingController.getInstance(this).isActivityEmbedded(this)
        } catch (_: Exception) {
            false
        }

        // Safety guard: ChatPlaceholderActivity must ONLY exist as a secondary (right-pane) embedded window on tablets/foldables.
        // If it is ever brought to the front standalone, finish it immediately!
        if (!isEmbedded) {
            finish()
            return
        }

        binding = ActivityChatPlaceholderBinding.inflate(layoutInflater)
        setContentView(binding.root)
        lastNightModeMask = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        SplitDividerManager.attach(this, isPrimaryPane = false)

        val wallpaper = binding.vRightPaneWallpaper
        wallpaper.updateThemeColors()
        wallpaper.startEntranceAnimation()

        val blur = binding.blurRightPaneEmpty
        val overlayColor = getDefaultBlurOverlayColor(this)
        blur.setupBlur(binding.root, 16f, overlayColor, wallpaper.background)

        // Clear active chat tracking when placeholder is showing
        PrimeApplication.currentActiveChatAddress = null
        PrimeApplication.currentActiveChatName = null
        ChatListNotifier.notifyChanged()

        // Make the placeholder functional: tap to open AiChatActivity
        blur.setOnClickListener {
            val intent = android.content.Intent(this, AiChatActivity::class.java)
            startActivity(intent)
        }
    }

    private var lastNightModeMask: Int = -1

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val isEmbedded = PrimeTransitions.isEmbedded(this)
        if (!isEmbedded) {
            finish()
            return
        }
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        val nightMask = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (lastNightModeMask != nightMask && ::binding.isInitialized) {
            lastNightModeMask = nightMask
            binding.vRightPaneWallpaper.updateThemeColors()
            val overlayColor = getDefaultBlurOverlayColor(this)
            binding.blurRightPaneEmpty.setupBlur(binding.root, 16f, overlayColor, binding.vRightPaneWallpaper.background)
        }
    }

    override fun onResume() {
        super.onResume()
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        if (::binding.isInitialized) {
            setBlurAutoUpdateSafe(binding.blurRightPaneEmpty, true)
        }
        PrimeApplication.currentActiveChatAddress = null
        PrimeApplication.currentActiveChatName = null
        ChatListNotifier.notifyChanged()
    }

    override fun onPause() {
        if (::binding.isInitialized) {
            setBlurAutoUpdateSafe(binding.blurRightPaneEmpty, false)
        }
        super.onPause()
    }

    override fun onDestroy() {
        if (::binding.isInitialized) {
            setBlurAutoUpdateSafe(binding.blurRightPaneEmpty, false)
            binding.vRightPaneWallpaper.animate().cancel()
        }
        super.onDestroy()
    }
}
