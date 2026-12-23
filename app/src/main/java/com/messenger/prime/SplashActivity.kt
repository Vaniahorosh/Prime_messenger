package com.messenger.prime

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)

        setupEdgeToEdge()

        if (WatchDeviceHelper.isWatch(this)) {
            startActivity(
                Intent(this, com.messenger.prime.wear.WearPrimeActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
            )
            finish()
            return
        }

        if (!intent.getBooleanExtra(TvNoticeActivity.EXTRA_SKIP_TV_NOTICE, false) &&
            TvDeviceHelper.isTv(this)
        ) {
            startActivity(
                Intent(this, TvNoticeActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
            )
            finish()
            return
        }

        // Pre-warm SharedPreferences, chat list JSON, notes history, and plugin hook cache while splash runs
        val appCtx = applicationContext
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                ChatHistoryManager.getPersistedChatsJson(appCtx)
                ChatHistoryManager.loadMessages(appCtx, NotesHelper.NOTES_CANONICAL_NAME)
                PluginManager.hasEnabledHook(appCtx, PluginHook.ON_SCREEN_OPEN)
            } catch (_: Exception) {}
        }

        setContent {
            val darkTheme = isSystemInDarkTheme()
            PrimeTheme(darkTheme = darkTheme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LavaBackgroundState.onActivityResumed()
                    AnimatedBackground(darkTheme = darkTheme)

                    AndroidView(
                        factory = { context ->
                            PrimeSplashView(context).apply {
                                setOnAnimationFinishedListener {
                                    checkLoginAndNavigate()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        LavaBackgroundState.onActivityResumed()
    }

    private fun checkLoginAndNavigate() {
        LavaBackgroundState.onTransitionStart()
        val sharedPreferences = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val isLoggedIn = sharedPreferences.getBoolean("is_logged_in", false)

        val nextIntent = if (isLoggedIn) {
            val banExpiry = sharedPreferences.getLong("ban_expiry", 0)
            val isBanned = if (banExpiry == -1L) true else System.currentTimeMillis() < banExpiry

            if (isBanned) {
                Intent(this, BanActivity::class.java).apply {
                    val currentUser = sharedPreferences.getString("current_user", "") ?: ""
                    val userName = sharedPreferences.getString("${currentUser}_name", "Пользователь")
                    putExtra("EXTRA_USER_NAME", userName)
                    putExtra("EXTRA_REASON", sharedPreferences.getString("ban_reason", "Нарушение"))
                    putExtra("EXTRA_VALUE", sharedPreferences.getLong("ban_value", 0))
                    putExtra("EXTRA_UNIT", sharedPreferences.getString("ban_unit", "S"))
                }
            } else {
                Intent(this, ChatListActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
            }
        } else {
            Intent(this, HiActivity::class.java)
        }

        startActivity(nextIntent)
        PrimeTransitions.applyOpenTransition(this)
        finish()
    }
}
