package com.messenger.prime

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun WinterSnowBackground(
    modifier: Modifier = Modifier,
    subtle: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var configVersion by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                configVersion++
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(WinterThemeManager.ACTION_WINTER_SETTINGS_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    val shouldShow = remember(context, configVersion) {
        WinterThemeManager.isWinterThemeActive(context) &&
            (WinterThemeManager.isSnowEnabled(context) || WinterThemeManager.isSnowdriftsEnabled(context))
    }

    if (!shouldShow) return

    val overlayRef = remember { arrayOfNulls<WinterSnowOverlayView>(1) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val view = overlayRef[0] ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    view.reloadConfig()
                    view.setAnimationPaused(false)
                }
                Lifecycle.Event.ON_PAUSE -> view.setAnimationPaused(true)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            overlayRef[0]?.setAnimationPaused(true)
            overlayRef[0] = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WinterSnowOverlayView(ctx).apply {
                tag = "do_not_tint"
                elevation = 0f
                setPlacementModes(subtleChat = subtle, backgroundBehindUi = true)
                overlayRef[0] = this
            }
        },
        update = { view ->
            @Suppress("UNUSED_EXPRESSION")
            configVersion
            view.visibility = View.VISIBLE
            view.setPlacementModes(subtleChat = subtle, backgroundBehindUi = true)
            view.reloadConfig()
            view.setAnimationPaused(false)
        }
    )
}
