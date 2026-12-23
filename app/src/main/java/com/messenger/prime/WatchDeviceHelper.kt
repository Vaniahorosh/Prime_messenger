package com.messenger.prime

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

/**
 * Helper for detecting Wear OS / watch form factors so Prime Messenger can present
 * a dedicated round/square-screen Wear OS Compose Material 3 experience automatically.
 */
object WatchDeviceHelper {

    @JvmStatic
    fun isWatch(context: Context): Boolean {
        if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH)) {
            return true
        }
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        if (uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_WATCH) {
            return true
        }
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        return uiMode == Configuration.UI_MODE_TYPE_WATCH
    }

    @JvmStatic
    fun isRound(context: Context): Boolean {
        return context.resources.configuration.isScreenRound
    }
}
