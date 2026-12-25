package com.messenger.prime

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.messenger.prime.databinding.ActivityBanContentBinding

import java.text.SimpleDateFormat
import java.util.*

class BanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBanContentBinding
    private val handler = Handler(Looper.getMainLooper())
    
    private var banExpiryTimestamp: Long = 0
    private var isPermanent = false
    private var unit: String = ""

    private val timerRunnable = object : Runnable {
        override fun run() {
            if (updateTimeText()) {
                handler.postDelayed(this, 1000)
            } else {
                returnToApp()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)
        if (resources.configuration.smallestScreenWidthDp < 600) {
            requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

        setContentView(R.layout.activity_ban)
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        setupEdgeToEdge(isDarkIcons = !isDark)

        // Параметры из интента
        val userName = intent.getStringExtra("EXTRA_USER_NAME") ?: "Пользователь"
        val reason = intent.getStringExtra("EXTRA_REASON") ?: "Нарушение правил"
        val value = intent.getLongExtra("EXTRA_VALUE", 0)
        unit = intent.getStringExtra("EXTRA_UNIT") ?: "S"

        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        banExpiryTimestamp = sharedPrefs.getLong("ban_expiry", 0)

        isPermanent = value <= 0

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finishAffinity()
            }
        })

        findViewById<ComposeView>(R.id.composeRoot).setContent {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { _ ->
                        val view = layoutInflater.inflate(R.layout.activity_ban_content, null)
                        binding = ActivityBanContentBinding.bind(view)

                        ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                            val cutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
                            view.setPadding(
                                cutout.left,
                                maxOf(insets.top, cutout.top),
                                cutout.right,
                                maxOf(insets.bottom, cutout.bottom)
                            )
                            windowInsets
                        }
                        
                        setupUI(userName, reason)
                        view.post {
                            if (!isFinishing && !isDestroyed) {
                                WinterThemeManager.attachOrUpdateOverlay(this@BanActivity)
                            }
                        }
                        view
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized) {
            setBlurAutoUpdateSafe(binding.blurBanCard, true)
        }
        if (!isPermanent) {
            handler.post(timerRunnable)
        }
    }

    override fun onPause() {
        if (::binding.isInitialized) {
            setBlurAutoUpdateSafe(binding.blurBanCard, false)
        }
        super.onPause()
        handler.removeCallbacks(timerRunnable)
    }

    private fun setupUI(userName: String, reason: String) {
        val rootGroup = binding.root as? ViewGroup ?: window.decorView.findViewById(android.R.id.content)
        binding.blurBanCard.setupBlur(
            rootGroup,
            16f,
            getDefaultBlurOverlayColor(this),
            window.decorView.background
        )

        binding.tvBanTitle.text = "$userName, аккаунт заблокирован"
        binding.tvBanReason.text = "Причина: $reason"

        val textPrimaryColor = ContextCompat.getColor(this, R.color.prime_text_primary)
        if (binding.tsBanTime.childCount == 0) {
            binding.tsBanTime.setFactory {
                TextView(this).apply {
                    gravity = Gravity.CENTER
                    setTextColor(textPrimaryColor)
                    textSize = 15f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    fontFeatureSettings = "tnum"
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
            }
        }

        if (isPermanent) {
            binding.tsBanTime.setText("Бессрочно")
            binding.tvBanExpiry.visibility = View.GONE
            binding.btnBanAction.text = "Удалить аккаунт"
            binding.btnBanAction.backgroundTintList = android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.prime_danger)
            )
            binding.btnBanAction.strokeWidth = 0
            binding.btnBanAction.setTextColor(Color.WHITE)
            binding.tvDeleteWarning.visibility = View.VISIBLE
            
            binding.btnBanAction.setOnClickListener { deleteAccountAndFinish() }
        } else {
            updateTimeText()
            
            val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
            binding.tvBanExpiry.text = "Блокировка истекает: ${sdf.format(Date(banExpiryTimestamp))}"
            
            binding.btnBanAction.text = "Выйти из приложения"
            binding.btnBanAction.backgroundTintList = android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.prime_surface)
            )
            binding.btnBanAction.strokeWidth = (resources.displayMetrics.density).toInt().coerceAtLeast(1)
            binding.btnBanAction.strokeColor = android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.prime_divider)
            )
            binding.btnBanAction.setTextColor(textPrimaryColor)
            binding.btnBanAction.setOnClickListener { finishAffinity() }
        }
    }


    private fun updateTimeText(): Boolean {
        if (!::binding.isInitialized) return true
        val currentTime = System.currentTimeMillis()
        val totalSecondsLeft = (banExpiryTimestamp - currentTime) / 1000

        if (totalSecondsLeft <= 0) {
            binding.tsBanTime.setText("0 сек.")
            return false
        }

        val text = when {
            totalSecondsLeft >= 86400 -> "${totalSecondsLeft / 86400} дн."
            totalSecondsLeft >= 3600 -> "${totalSecondsLeft / 3600} ч."
            totalSecondsLeft >= 60 -> "${totalSecondsLeft / 60} мин."
            else -> "$totalSecondsLeft сек."
        }
        binding.tsBanTime.setText(text)
        return true
    }

    private fun returnToApp() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        sharedPrefs.edit().apply {
            remove("ban_reason")
            remove("ban_value")
            remove("ban_unit")
            remove("ban_expiry")
            apply()
        }

        LavaBackgroundState.onTransitionStart()
        val intent = Intent(this, ChatListActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        PrimeTransitions.applyOpenTransition(this)
        finish()
    }

    private fun deleteAccountAndFinish() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = sharedPrefs.getString("current_user", "") ?: ""

        if (currentUser.isNotBlank()) {
            AccountManager.removeAccount(this, currentUser)
        } else {
            AccountManager.signOutCurrentSession(this)
        }
        sharedPrefs.edit().apply {
            remove("ban_reason")
            remove("ban_value")
            remove("ban_unit")
            remove("ban_expiry")
            apply()
        }

        LavaBackgroundState.onTransitionStart()
        val intent = Intent(this, HiActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        PrimeTransitions.applyOpenTransition(this)
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun finish() {
        super.finish()
        PrimeTransitions.applyCloseTransition(this)
    }
}
