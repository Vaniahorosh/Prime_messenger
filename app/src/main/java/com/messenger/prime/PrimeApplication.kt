package com.messenger.prime

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import android.app.Activity
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.window.WindowSdkExtensions
import androidx.window.embedding.DividerAttributes
import androidx.window.embedding.EmbeddingAnimationBackground
import androidx.window.embedding.EmbeddingAnimationParams
import androidx.window.embedding.RuleController
import androidx.window.embedding.SplitAttributes
import androidx.window.embedding.SplitController
import androidx.window.layout.FoldingFeature
import com.google.android.material.color.DynamicColors
import java.lang.ref.WeakReference

class PrimeApplication : Application(), Application.ActivityLifecycleCallbacks {
    override fun onCreate() {
        super.onCreate()
        appContext = this.applicationContext

        // Android 17 (Baklava) UI Stability & Strict Mode Support
        // Detects any attempts to modify attached Views off the main thread, 
        // which prevents Sync Barrier Leak ANRs.
        if (android.os.Build.VERSION.SDK_INT >= 37) {
            android.view.View.registerCalledFromWrongThreadListener {
                android.util.Log.e("PrimeApp", "Android 17: UI thread violation detected! This causes ANRs in older versions.", java.lang.Exception())
            }
        }

        if (BuildConfig.DEBUG) {
            android.os.StrictMode.setThreadPolicy(
                android.os.StrictMode.ThreadPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build()
            )
            android.os.StrictMode.setVmPolicy(
                android.os.StrictMode.VmPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build()
            )
        }

        PrimeLocaleManager.applySavedLocale(this)
        PrimeTransitions.applyGlobalAnimationScale(this)
        registerActivityLifecycleCallbacks(this)
        sanitizeLocalUserProfile(this)
        val theme = WinterThemeManager.getEffectiveTheme(this)
        AppCompatDelegate.setDefaultNightMode(WinterThemeManager.getNightModeForTheme(this, theme))
        
        // Auto-apply Kasane Teto accent globally on app start if the theme is active
        if (theme == "teto_light" || theme == "teto_dark") {
            val tetoColor = if (theme == "teto_light") 0xFFD80032.toInt() else 0xFFFF4D6D.toInt()
            ColorAccentManager.setAccentCustom(this, tetoColor)
        }
        
        if (ColorAccentManager.getAccentType(this) == ColorAccentManager.ACCENT_TYPE_SYSTEM) {
            DynamicColors.applyToActivitiesIfAvailable(this)
        }
        createNotificationChannels()
        try {
            val langFilter = IntentFilter(PrimeLocaleManager.ACTION_LANGUAGE_CHANGED)
            ContextCompat.registerReceiver(
                this,
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        createNotificationChannels()
                    }
                },
                langFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Exception) {}
        try {
            PrimeCompanionServer.start(this)
            PrimeBluetoothService.startService(this)
        } catch (_: Exception) {}
        
        configureSplitEmbedding()
    }

    private fun configureSplitEmbedding() {
        try {
            RuleController.getInstance(this)
                .setRules(RuleController.parseRules(this, R.xml.main_split_config))
        } catch (e: Exception) {
            e.printStackTrace()
        }

        try {
            if (WindowSdkExtensions.getInstance().extensionVersion >= 2) {
                registerSplitAttributesCalculator()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @androidx.window.RequiresWindowSdkExtension(version = 2)
    private fun registerSplitAttributesCalculator() {
        SplitController.getInstance(this).setSplitAttributesCalculator { params ->
            if (!params.areDefaultConstraintsSatisfied) {
                return@setSplitAttributesCalculator SplitAttributes.Builder()
                    .setSplitType(SplitAttributes.SplitType.SPLIT_TYPE_EXPAND)
                    .build()
            }

            val isDark = (params.parentConfiguration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val dividerColor = if (isDark) 0xFF334155.toInt() else 0xFFE2E8F0.toInt()
            val animBgColor = if (isDark) 0xFF0F172A.toInt() else 0xFFF8FAFC.toInt()

            val parentWidthDp = params.parentConfiguration.screenWidthDp
            val defaultRatio = if (parentWidthDp >= 840) 0.36f else 0.40f
            val minRatio = if (parentWidthDp >= 840) 0.25f else 0.28f
            val maxRatio = 0.56f

            val separatingVerticalFold = params.parentWindowLayoutInfo.displayFeatures
                .asSequence()
                .filterIsInstance<FoldingFeature>()
                .firstOrNull {
                    it.orientation == FoldingFeature.Orientation.VERTICAL && it.isSeparating
                }

            val splitType = if (separatingVerticalFold != null) {
                SplitAttributes.SplitType.SPLIT_TYPE_HINGE
            } else {
                SplitAttributes.SplitType.ratio(defaultRatio)
            }

            val builder = SplitAttributes.Builder()
                .setSplitType(splitType)
                .setLayoutDirection(SplitAttributes.LayoutDirection.LEFT_TO_RIGHT)

            if (WindowSdkExtensions.getInstance().extensionVersion >= 5) {
                applyEmbeddingAnimationBackground(builder, animBgColor)
            }

            if (WindowSdkExtensions.getInstance().extensionVersion >= 6) {
                applySplitDividerAttributes(
                    builder = builder,
                    dividerColor = dividerColor,
                    minRatio = minRatio,
                    maxRatio = maxRatio,
                    hasSeparatingFold = separatingVerticalFold != null
                )
            }

            builder.build()
        }
    }

    @androidx.window.RequiresWindowSdkExtension(version = 5)
    private fun applyEmbeddingAnimationBackground(
        builder: SplitAttributes.Builder,
        animBgColor: Int
    ) {
        val animBuilder = EmbeddingAnimationParams.Builder()
            .setAnimationBackground(EmbeddingAnimationBackground.createColorBackground(animBgColor))
        builder.setAnimationParams(animBuilder.build())
    }

    @androidx.window.RequiresWindowSdkExtension(version = 6)
    private fun applySplitDividerAttributes(
        builder: SplitAttributes.Builder,
        dividerColor: Int,
        minRatio: Float,
        maxRatio: Float,
        hasSeparatingFold: Boolean
    ) {
        if (!hasSeparatingFold) {
            val dividerBuilder = DividerAttributes.DraggableDividerAttributes.Builder()
                .setWidthDp(1)
                .setColor(dividerColor)
                .setDragRange(DividerAttributes.DragRange.SplitRatioDragRange(minRatio, maxRatio))
            if (WindowSdkExtensions.getInstance().extensionVersion >= 7) {
                enableDraggingToFullscreen(dividerBuilder)
            }
            builder.setDividerAttributes(dividerBuilder.build())
        } else {
            val fixedDivider = DividerAttributes.FixedDividerAttributes.Builder()
                .setWidthDp(1)
                .setColor(dividerColor)
                .build()
            builder.setDividerAttributes(fixedDivider)
        }
    }

    @androidx.window.RequiresWindowSdkExtension(version = 7)
    private fun enableDraggingToFullscreen(
        dividerBuilder: DividerAttributes.DraggableDividerAttributes.Builder
    ) {
        dividerBuilder.setDraggingToFullscreenAllowed(true)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val localizedCtx = PrimeLocaleManager.getLocalizedContext(this)

            // Канал сообщений (со звуком и вибрацией)
            val messagesChannel = NotificationChannel(
                CHANNEL_MESSAGES_ID,
                localizedCtx.getString(R.string.channel_messages_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = localizedCtx.getString(R.string.channel_messages_desc)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 250, 250)
                enableLights(true)
                setShowBadge(true)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .build()
                )
            }

            // Канал тихих сообщений (без звука и вибрации)
            val silentMessagesChannel = NotificationChannel(
                CHANNEL_MESSAGES_SILENT_ID,
                localizedCtx.getString(R.string.channel_messages_silent_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = localizedCtx.getString(R.string.channel_messages_silent_desc)
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(true)
            }

            // Канал фонового Bluetooth сервиса
            val btServiceChannel = NotificationChannel(
                PrimeBluetoothService.CHANNEL_ID,
                localizedCtx.getString(R.string.channel_bt_service_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = localizedCtx.getString(R.string.channel_bt_service_desc)
                setSound(null, null)
                enableVibration(false)
            }

            notificationManager.createNotificationChannel(messagesChannel)
            notificationManager.createNotificationChannel(silentMessagesChannel)
            notificationManager.createNotificationChannel(btServiceChannel)
        }
    }

    companion object {
        const val CHANNEL_MESSAGES_ID = "prime_messages"
        const val CHANNEL_MESSAGES_SILENT_ID = "prime_messages_silent"
        
        @JvmStatic
        var appContext: Context? = null
            private set

        @JvmStatic
        var isAppInForeground: Boolean = false
            private set
            
        @JvmStatic
        private var currentActivityRef: WeakReference<Activity>? = null
        
        @JvmField
        var currentActiveChatAddress: String? = null
        
        @JvmField
        var currentActiveChatName: String? = null
        
        @JvmStatic
        @JvmOverloads
        fun isChatActive(address: String?, name: String? = null): Boolean {
            if (!isAppInForeground) return false
            val activeAddr = currentActiveChatAddress
            val activeName = currentActiveChatName
            if (activeAddr.isNullOrEmpty() && activeName.isNullOrEmpty()) return false

            val matchAddr = !address.isNullOrEmpty() && (
                activeAddr?.equals(address, ignoreCase = true) == true ||
                activeName?.equals(address, ignoreCase = true) == true
            )
            val matchName = !name.isNullOrEmpty() && (
                activeAddr?.equals(name, ignoreCase = true) == true ||
                activeName?.equals(name, ignoreCase = true) == true
            )

            return matchAddr || matchName
        }
        
        @JvmStatic
        fun getCurrentActivity(): Activity? = currentActivityRef?.get()

        @JvmStatic
        @JvmOverloads
        fun getPreviousActivity(current: Activity? = null): Activity? {
            val top = current ?: currentActivityRef?.get() ?: activityStack.lastOrNull()?.get()
            for (i in activityStack.size - 1 downTo 0) {
                val act = activityStack[i].get()
                if (act != null && act !== top && !act.isDestroyed && !act.isFinishing) {
                    return act
                }
            }
            return null
        }
        
        val activityStack = mutableListOf<WeakReference<Activity>>()
    }
    
    private var activityReferences = 0
    private var isActivityChangingConfigurations = false

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        activityStack.add(WeakReference(activity))
        ColorAccentManager.applyAccentToActivity(activity)
        val isExcluded = activity is PhotoEditorActivity || 
                         activity is WallpaperEditorActivity || 
                         activity is RichEditorActivity
        if (!isExcluded || PrimePredictiveBack.isBottomSheetOrDialog(activity)) {
            PrimeTransitions.setupActivityTransitions(activity)
        }
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(activity)
        
        if (!isExcluded) {
            val isBottomSheet = PrimePredictiveBack.isBottomSheetOrDialog(activity)
            val isRootActivity = activity.isTaskRoot || getPreviousActivity(activity) == null
            val isNavBarSlide = PrimeTransitions.isNavBarSlideActivity(activity)
            val isTabletOrMultiPane = PrimeTransitions.isTabletOrMultiPane(activity)
            val isEmbedded = PrimeTransitions.isEmbedded(activity)

            if (isNavBarSlide && !isBottomSheet && !isRootActivity) {
                PrimeTransitions.applyNavBarSlideOpenOnCreated(activity)
            } else {
                if (activity is ComponentActivity && !isBottomSheet && !isRootActivity) {
                    // Attach predictive back & touch swiper on phones, and subtle multi-pane support on tablets
                    PrimePredictiveBack.attach(activity, playEnterTransition = savedInstanceState == null)
                }

                // Disable system transitions ONLY for phone custom swiper OR embedded split windows (so ActivityEmbedding animates splits cleanly).
                // Fullscreen tablet screens keep setupActivityTransitions() so native tablet open/close animations & predictive back work cleanly.
                if (!isBottomSheet && !isRootActivity && (!isTabletOrMultiPane || isEmbedded)) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
                        activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
                    } else {
                        @Suppress("DEPRECATION")
                        activity.overridePendingTransition(0, 0)
                    }
                }
            }
        } else if (PrimePredictiveBack.isBottomSheetOrDialog(activity)) {
            // Apply bottom slide up explicitly for excluded modal activities (e.g. MediaPlayerActivity)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, R.anim.slide_in_bottom, R.anim.fade_out_hold)
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.fade_out_hold, R.anim.slide_out_bottom)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(R.anim.slide_in_bottom, R.anim.fade_out_hold)
            }
        }
    }
    override fun onActivityStarted(activity: Activity) {
        if (++activityReferences == 1 && !isActivityChangingConfigurations) {
            isAppInForeground = true
        }
    }
    override fun onActivityResumed(activity: Activity) {
        currentActivityRef = WeakReference(activity)
        // Ensure it's at the top of the stack
        activityStack.removeAll { it.get() == null || it.get() == activity }
        activityStack.add(WeakReference(activity))
        
        try {
            val contentView = activity.findViewById<View>(android.R.id.content)
            if (contentView != null) {
                val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
                ColorAccentManager.tintViewTree(contentView, accentColor)
            }
        } catch (_: Exception) {}
        try {
            WinterThemeManager.attachOrUpdateOverlay(activity)
            WinterThemeManager.attachOrUpdateNewYearCelebration(activity)
        } catch (_: Exception) {}
    }
    override fun onActivityPaused(activity: Activity) {
        try {
            WinterThemeManager.pauseOverlay(activity)
            WinterThemeManager.pauseNewYearCelebration(activity)
        } catch (_: Exception) {}
        if (currentActivityRef?.get() == activity) {
            currentActivityRef?.clear()
            currentActivityRef = null
        }
    }
    override fun onActivityStopped(activity: Activity) {
        isActivityChangingConfigurations = activity.isChangingConfigurations
        if (--activityReferences == 0 && !isActivityChangingConfigurations) {
            isAppInForeground = false
        }
    }
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {
        try {
            WinterThemeManager.detachOverlay(activity)
            WinterThemeManager.detachNewYearCelebration(activity)
        } catch (_: Exception) {}
        activityStack.removeAll { it.get() == null || it.get() == activity }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_MODERATE) {
            com.messenger.prime.emoji.StickerBitmapCache.clear()
            AvatarManager.invalidateAvatarFileCache()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        com.messenger.prime.emoji.StickerBitmapCache.clear()
        AvatarManager.invalidateAvatarFileCache()
    }
}
