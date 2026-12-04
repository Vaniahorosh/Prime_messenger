package com.messenger.prime

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Build
import com.r0adkll.slidr.Slidr
import com.r0adkll.slidr.model.SlidrConfig
import com.r0adkll.slidr.model.SlidrInterface
import com.r0adkll.slidr.model.SlidrListener
import com.r0adkll.slidr.model.SlidrPosition

/**
 * Centralized utility object providing Prime Activity transition animations
 * with full support for Android 14+ Predictive Back Gestures (API 34+),
 * dynamic Slidr swipe-to-dismiss translucency conversion, and backward compatibility.
 */
object PrimeTransitions {

    const val EXTRA_NAV_BAR_SLIDE = "EXTRA_NAV_BAR_SLIDE"
    const val EXTRA_NAV_BAR_FORWARD = "EXTRA_NAV_BAR_FORWARD"
    const val EXTRA_NAV_BAR_HOME_FORWARD = "EXTRA_NAV_BAR_HOME_FORWARD"

    private val navBarClosingAnim = java.util.WeakHashMap<Activity, Pair<Int, Int>>()

    /**
     * Checks if global animations are disabled in SharedPreferences for weak devices.
     */
    @JvmStatic
    fun areAnimationsDisabled(context: android.content.Context): Boolean {
        val sp = context.getSharedPreferences("PrimeLocalDB", android.content.Context.MODE_PRIVATE)
        return sp.getBoolean("disable_animations", false)
    }

    @JvmStatic
    fun isBottomBarNavMode(context: android.content.Context): Boolean {
        val sp = context.getSharedPreferences("PrimeLocalDB", android.content.Context.MODE_PRIVATE)
        return (sp.getString("navigation_style", "bottom_bar") ?: "bottom_bar") == "bottom_bar"
    }

    @JvmStatic
    fun isNavBarSlideActivity(activity: Activity): Boolean {
        return isBottomBarNavMode(activity) &&
            !areAnimationsDisabled(activity) &&
            activity.intent?.getBooleanExtra(EXTRA_NAV_BAR_SLIDE, false) == true
    }

    @JvmStatic
    fun isEmbedded(activity: Activity): Boolean {
        return try {
            androidx.window.embedding.ActivityEmbeddingController.getInstance(activity)
                .isActivityEmbedded(activity)
        } catch (_: Exception) {
            false
        }
    }

    @JvmStatic
    fun isTabletOrMultiPane(activity: Activity): Boolean {
        val config = activity.resources.configuration
        return config.screenWidthDp >= 600 ||
            (config.smallestScreenWidthDp >= 600 && config.screenWidthDp >= 520)
    }

    @JvmStatic
    fun isTabletFloatingModal(activity: Activity): Boolean {
        return activity is PersonInformationActivity &&
            activity.resources.configuration.smallestScreenWidthDp >= 600
    }

    @JvmStatic
    fun enforceOpaqueWindowIfSplitOrTablet(activity: Activity) {
        if (PrimePredictiveBack.isBottomSheetOrDialog(activity)) return
        if (isTabletFloatingModal(activity)) return
        if (activity is RichEditorActivity || activity is PhotoEditorActivity) return
        if (activity is MediaPlayerActivity && activity.intent?.hasExtra("EXTRA_RECT") == true) return
        if (!isEmbedded(activity) && !isTabletOrMultiPane(activity)) return

        val nightMask = activity.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK
        val decor = activity.window?.decorView
        if (decor?.getTag(R.id.tag_opaque_enforced) == nightMask) return

        try {
            activity.window.setBackgroundDrawableResource(R.color.prime_base)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.setTranslucent(false)
            }
            decor?.setTag(R.id.tag_opaque_enforced, nightMask)
        } catch (_: Throwable) {}
    }

    /**
     * Overrides system animation scales for the app process to instantly disable ALL 
     * ValueAnimators, ObjectAnimators and ViewPropertyAnimators if requested.
     */
    @JvmStatic
    fun applyGlobalAnimationScale(context: android.content.Context) {
        try {
            val scale = if (areAnimationsDisabled(context)) 0.0f else 1.0f
            val method = android.animation.ValueAnimator::class.java.getMethod("setDurationScale", Float::class.javaPrimitiveType)
            method.invoke(null, scale)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @JvmStatic
    fun applyNavBarSlideOpenOnCreated(activity: Activity) {
        if (areAnimationsDisabled(activity)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
            return
        }
        val isForward = activity.intent?.getBooleanExtra(EXTRA_NAV_BAR_FORWARD, true) ?: true
        val homeForward = activity.intent?.getBooleanExtra(EXTRA_NAV_BAR_HOME_FORWARD, isForward) ?: isForward

        val openEnter = if (isForward) R.anim.nav_slide_in_right else R.anim.nav_slide_in_left
        val openExit = if (isForward) R.anim.nav_slide_out_left else R.anim.nav_slide_out_right
        val closeEnter = if (homeForward) R.anim.nav_slide_in_left else R.anim.nav_slide_in_right
        val closeExit = if (homeForward) R.anim.nav_slide_out_right else R.anim.nav_slide_out_left

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, openEnter, openExit)
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, closeEnter, closeExit)
        } else {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(openEnter, openExit)
        }
    }

    /**
     * Launches a Bottom Navigation tab Activity with a smooth horizontal carousel slide.
     */
    @JvmStatic
    @JvmOverloads
    fun startNavTabActivity(
        activity: Activity,
        intent: Intent,
        isForward: Boolean,
        homeForward: Boolean = isForward,
        finishCurrent: Boolean = false
    ) {
        LavaBackgroundState.onTransitionStart()
        if (areAnimationsDisabled(activity)) {
            activity.startActivity(intent)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
                if (finishCurrent) {
                    activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
                }
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
            if (finishCurrent) {
                activity.finish()
            }
            return
        }

        if (isBottomBarNavMode(activity)) {
            intent.putExtra(EXTRA_NAV_BAR_SLIDE, true)
            intent.putExtra(EXTRA_NAV_BAR_FORWARD, isForward)
            intent.putExtra(EXTRA_NAV_BAR_HOME_FORWARD, homeForward)

            val enterAnim = if (isForward) R.anim.nav_slide_in_right else R.anim.nav_slide_in_left
            val exitAnim = if (isForward) R.anim.nav_slide_out_left else R.anim.nav_slide_out_right

            if (finishCurrent) {
                navBarClosingAnim[activity] = enterAnim to exitAnim
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, enterAnim, exitAnim)
                }
            }

            val options = android.app.ActivityOptions.makeCustomAnimation(activity, enterAnim, exitAnim).toBundle()
            activity.startActivity(intent, options)

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(enterAnim, exitAnim)
            }
            if (finishCurrent) {
                activity.finish()
            }
        } else {
            activity.startActivity(intent)
            applyPageFlipTransition(activity, isForward)
            if (finishCurrent) {
                activity.finish()
            }
        }
    }

    /**
     * Switches back to the root Bottom Navigation Activity (ChatListActivity) with a smooth horizontal slide.
     */
    @JvmStatic
    fun switchToExistingRootNavTab(
        activity: Activity,
        intent: Intent,
        isForward: Boolean
    ) {
        LavaBackgroundState.onTransitionStart()
        if (areAnimationsDisabled(activity)) {
            activity.startActivity(intent)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
            if (activity !is ChatListActivity) {
                activity.finish()
            }
            return
        }

        val enterAnim = if (isForward) R.anim.nav_slide_in_right else R.anim.nav_slide_in_left
        val exitAnim = if (isForward) R.anim.nav_slide_out_left else R.anim.nav_slide_out_right

        navBarClosingAnim[activity] = enterAnim to exitAnim
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, enterAnim, exitAnim)
        }

        val options = android.app.ActivityOptions.makeCustomAnimation(activity, enterAnim, exitAnim).toBundle()
        activity.startActivity(intent, options)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(enterAnim, exitAnim)
        }
        if (activity !is ChatListActivity) {
            activity.finish()
        }
    }

    /**
     * Registers both OPEN and CLOSE activity transitions upfront on Android 14+ (API 34+).
     * Registering CLOSE transition upfront in `onCreate` guarantees the system
     * predictive gesture engine can seek and animate the closing transition interactively.
     */
    @JvmStatic
    fun setupActivityTransitions(activity: Activity) {
        if (activity.isTaskRoot || PrimeApplication.getPreviousActivity() == null) {
            // Do not override transition for root activity so system Predictive Back to Home gesture works
            return
        }
        if (isNavBarSlideActivity(activity)) {
            applyNavBarSlideOpenOnCreated(activity)
            return
        }
        if (areAnimationsDisabled(activity)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            }
            return
        }
        if (activity is MediaPlayerActivity && activity.intent?.hasExtra("EXTRA_RECT") == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            }
            return
        }
        if (isTabletFloatingModal(activity)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            }
            return
        }
        val isTablet = isTabletOrMultiPane(activity)
        val isEmbedded = isEmbedded(activity)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_OPEN,
                if (!isTablet || isEmbedded) 0 else R.anim.prime_open_enter,
                if (!isTablet || isEmbedded) 0 else R.anim.prime_open_exit
            )
            activity.overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_CLOSE,
                if (!isTablet || isEmbedded) 0 else R.anim.prime_close_enter,
                if (!isTablet || isEmbedded) 0 else R.anim.prime_close_exit
            )
        }
    }

    /**
     * Applies the Prime Activity OPEN transition when launching a new Activity.
     * On API 34+, registers both OPEN and proactive CLOSE transitions upfront.
     * On API < 34, falls back to `overridePendingTransition`.
     */
    @JvmStatic
    fun applyOpenTransition(activity: Activity) {
        if (isNavBarSlideActivity(activity)) {
            applyNavBarSlideOpenOnCreated(activity)
            return
        }
        if (areAnimationsDisabled(activity) || isTabletFloatingModal(activity)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
            return
        }

        if (PrimePredictiveBack.isBottomSheetOrDialog(activity)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, R.anim.slide_in_bottom, R.anim.fade_out_hold)
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.fade_out_hold, R.anim.slide_out_bottom)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(R.anim.slide_in_bottom, R.anim.fade_out_hold)
            }
            return
        }

        val isTablet = isTabletOrMultiPane(activity)
        val isEmbedded = isEmbedded(activity)
        // Disable XML transitions for phones (custom PrimePredictiveBack handles Enter transition)
        // In dual-pane split on tablets, let ActivityEmbedding animate cleanly without shifting the calling pane
        val enterAnim = if (!isTablet || isEmbedded) 0 else R.anim.prime_open_enter
        val exitAnim = if (!isTablet || isEmbedded) 0 else R.anim.prime_open_exit
        val closeEnterAnim = if (!isTablet || isEmbedded) 0 else R.anim.prime_close_enter
        val closeExitAnim = if (!isTablet || isEmbedded) 0 else R.anim.prime_close_exit

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_OPEN,
                enterAnim,
                exitAnim
            )
            activity.overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_CLOSE,
                closeEnterAnim,
                closeExitAnim
            )
        } else {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(enterAnim, exitAnim)
        }
    }

    @Volatile
    private var isSlidrDismissing: Boolean = false

    /**
     * Applies the Prime Activity CLOSE transition when finishing an Activity.
     * On API 34+, registers the CLOSE transition.
     * On API < 34, falls back to `overridePendingTransition`.
     */
    @JvmStatic
    fun applyCloseTransition(activity: Activity) {
        if (PrimePredictiveBack.isFinishingWithSwipe(activity)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
            return
        }
        if (PrimePredictiveBack.isFinishingWithXmlSideClose(activity)) {
            applyExplicitCloseXmlTransition(activity, R.anim.prime_close_enter, R.anim.prime_close_exit)
            return
        }
        val pendingNavAnim = navBarClosingAnim.remove(activity)
        if (pendingNavAnim != null) {
            if (areAnimationsDisabled(activity)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
                } else {
                    @Suppress("DEPRECATION")
                    activity.overridePendingTransition(0, 0)
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    activity.overrideActivityTransition(
                        Activity.OVERRIDE_TRANSITION_CLOSE,
                        pendingNavAnim.first,
                        pendingNavAnim.second
                    )
                } else {
                    @Suppress("DEPRECATION")
                    activity.overridePendingTransition(pendingNavAnim.first, pendingNavAnim.second)
                }
            }
            return
        }
        if (activity is MediaPlayerActivity && activity.intent?.hasExtra("EXTRA_RECT") == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
            return
        }
        if (activity.isTaskRoot || PrimeApplication.getPreviousActivity() == null) {
            // Root activity exiting to Home: allow system Predictive Back to handle transition
            return
        }
        if (isSlidrDismissing) {
            // Skip playing close transition animation if activity was already swiped off screen by Slidr
            return
        }
        if (areAnimationsDisabled(activity) || isTabletFloatingModal(activity)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
            return
        }
        if (isNavBarSlideActivity(activity) && activity !is SearchHubActivity) {
            val homeForward = activity.intent?.getBooleanExtra(EXTRA_NAV_BAR_HOME_FORWARD, true) ?: true
            val closeEnter = if (homeForward) R.anim.nav_slide_in_left else R.anim.nav_slide_in_right
            val closeExit = if (homeForward) R.anim.nav_slide_out_right else R.anim.nav_slide_out_left
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, closeEnter, closeExit)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(closeEnter, closeExit)
            }
            return
        }

        if (PrimePredictiveBack.isBottomSheetOrDialog(activity)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.fade_out_hold, R.anim.slide_out_bottom)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(R.anim.fade_out_hold, R.anim.slide_out_bottom)
            }
            return
        }

        val isTablet = isTabletOrMultiPane(activity)
        val isEmbedded = isEmbedded(activity)
        val isDirectXmlFallback = activity is PhotoEditorActivity ||
            activity is WallpaperEditorActivity ||
            activity is CoverEditorActivity ||
            activity is SearchHubActivity
        // Disable XML transitions for phones handled by PrimePredictiveBack,
        // while keeping crisp side-close fallback for excluded editors and Hub.
        val enterAnim = if (isEmbedded || (!isTablet && !isDirectXmlFallback)) 0 else R.anim.prime_close_enter
        val exitAnim = if (isEmbedded || (!isTablet && !isDirectXmlFallback)) 0 else R.anim.prime_close_exit

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_CLOSE,
                enterAnim,
                exitAnim
            )
        } else {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(enterAnim, exitAnim)
        }
    }

    @JvmStatic
    fun applyExplicitCloseXmlTransition(activity: Activity, enterAnim: Int, exitAnim: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, enterAnim, exitAnim)
        } else {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(enterAnim, exitAnim)
        }
    }

    /**
     * Applies an exclusive horizontal slide transition when navigating between
     * Bottom Navigation tabs.
     */
    @JvmStatic
    @JvmOverloads
    fun applyPageFlipTransition(activity: Activity, isForward: Boolean = true) {
        if (areAnimationsDisabled(activity)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
            return
        }
        val enterAnim = if (isForward) R.anim.nav_slide_in_right else R.anim.nav_slide_in_left
        val exitAnim = if (isForward) R.anim.nav_slide_out_left else R.anim.nav_slide_out_right
        val closeEnter = if (isForward) R.anim.nav_slide_in_left else R.anim.nav_slide_in_right
        val closeExit = if (isForward) R.anim.nav_slide_out_right else R.anim.nav_slide_out_left

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_OPEN,
                enterAnim,
                exitAnim
            )
            activity.overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_CLOSE,
                closeEnter,
                closeExit
            )
        } else {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(enterAnim, exitAnim)
        }
    }

    /**
     * Helper method to start an Activity with transition and notify background lava animation state.
     */
    @JvmStatic
    fun startActivityWithTransition(activity: Activity, intent: Intent) {
        LavaBackgroundState.onTransitionStart()
        activity.startActivity(intent)
        applyOpenTransition(activity)
    }

    /**
     * Starts MediaPlayerActivity with zero window/activity transition so its custom hero
     * shared-element animation owns the entire open and close choreography without flashes.
     */
    @JvmStatic
    fun startMediaActivityWithHero(activity: Activity, intent: Intent) {
        LavaBackgroundState.onTransitionStart()
        val options = android.app.ActivityOptions.makeCustomAnimation(activity, 0, 0)
        activity.startActivity(intent, options.toBundle())
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(0, 0)
        }
    }

    /**
     * Helper method to finish an Activity with transition.
     */
    @JvmStatic
    fun finishWithTransition(activity: Activity) {
        LavaBackgroundState.onTransitionStart()
        activity.finish()
        applyCloseTransition(activity)
    }

    /**
     * Closes the Activity using the same swipe-to-side dismissal animation as a finger swipe,
     * optimal for phones, fullscreen tablets, split/embedded panes, RTL, and disabled animations.
     */
    @JvmStatic
    fun finishWithSwipeBack(activity: Activity) {
        LavaBackgroundState.onTransitionStart()
        if (activity is androidx.activity.ComponentActivity) {
            PrimePredictiveBack.finishWithSwipeAnimation(activity)
            return
        }
        if (areAnimationsDisabled(activity)) {
            activity.finish()
            applyExplicitCloseXmlTransition(activity, 0, 0)
        } else if (isEmbedded(activity)) {
            activity.finish()
            applyCloseTransition(activity)
        } else {
            activity.finish()
            applyExplicitCloseXmlTransition(activity, R.anim.prime_close_enter, R.anim.prime_close_exit)
        }
    }

    /**
     * Attaches Slidr swipe-to-dismiss gesture to the activity across all API levels.
     * Dynamically converts the Activity to translucent while dragging so the underlying Activity
     * is rendered during the swipe gesture, while preserving non-translucent window status for
     * Android 14+ native Predictive Back gestures.
     */
    @JvmStatic
    @JvmOverloads
    fun attachSlidr(activity: Activity, customListener: SlidrListener? = null): SlidrInterface? {
        if (activity.isTaskRoot || PrimeApplication.getPreviousActivity() == null) {
            return null
        }
        val config = activity.resources.configuration
        // Material Design 3 window size classes: 600dp+ is Medium/Expanded (multi-pane possible)
        val isMultiPane = config.screenWidthDp >= 600 || config.smallestScreenWidthDp >= 600

        if (isMultiPane) {
            activity.window.setBackgroundDrawableResource(R.color.prime_base)
            return null
        }

        // On Android 14+ with Predictive Back, edge swipes are consumed by the system gesture.
        // We intercept the predictive back callback to implement a real-time, interactive slide
        // that strictly follows the finger, mimicking iOS swipe-to-dismiss.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && activity is androidx.activity.ComponentActivity) {
            val backCallback = object : androidx.activity.OnBackPressedCallback(true) {
                var isLeftEdge = false
                var isGestureActive = false
                var screenWidth = 0f
                var contentView: android.view.View? = null
                var prevContentView: android.view.View? = null

                override fun handleOnBackStarted(backEvent: androidx.activity.BackEventCompat) {
                    isGestureActive = true
                    isLeftEdge = backEvent.swipeEdge == androidx.activity.BackEventCompat.EDGE_LEFT
                    screenWidth = activity.resources.displayMetrics.widthPixels.toFloat()
                    contentView = activity.findViewById(android.R.id.content)

                    val prevAct = PrimeApplication.getPreviousActivity()
                    prevContentView = prevAct?.findViewById(android.R.id.content)

                    // Make window fully transparent during interactive swipe so previous activity is visible
                    activity.window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
                    customListener?.onSlideOpened()
                }

                override fun handleOnBackProgressed(backEvent: androidx.activity.BackEventCompat) {
                    val content = contentView ?: return
                    if (isLeftEdge) {
                        // The user is swiping from the left edge to the right (dragging current activity right)
                        content.translationX = backEvent.touchX

                        val progress = (backEvent.touchX / screenWidth).coerceIn(0f, 1f)

                        val alpha = (0.55f * (1f - progress) * 255).toInt()
                        activity.window.decorView.setBackgroundColor(Color.argb(alpha, 0, 0, 0))

                        // Seamlessly slide previous activity in from the left (-20% -> 0%) and scale up (0.96 -> 1.0)
                        prevContentView?.let {
                            val scale = 0.96f + (0.04f * progress)
                            it.scaleX = scale
                            it.scaleY = scale
                            it.translationX = -0.2f * screenWidth * (1f - progress)
                        }

                        customListener?.onSlideChange(progress)
                    } else {
                        // For right edge back gesture, perform subtle scale feedback
                        val scale = 1f - (0.05f * backEvent.progress)
                        content.scaleX = scale
                        content.scaleY = scale
                    }
                }

                override fun handleOnBackCancelled() {
                    isGestureActive = false
                    val content = contentView ?: return
                    // Gesture cancelled, animate back to normal smoothly
                    content.animate()
                        .translationX(0f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(250)
                        .setInterpolator(android.view.animation.DecelerateInterpolator(1.5f))
                        .setUpdateListener {
                            if (isLeftEdge) {
                                val progress = (content.translationX / screenWidth).coerceIn(0f, 1f)
                                val alpha = (0.55f * (1f - progress) * 255).toInt()
                                activity.window.decorView.setBackgroundColor(Color.argb(alpha, 0, 0, 0))

                                prevContentView?.let { prev ->
                                    val scale = 0.96f + (0.04f * progress)
                                    prev.scaleX = scale
                                    prev.scaleY = scale
                                    prev.translationX = -0.2f * screenWidth * (1f - progress)
                                }
                            }
                        }
                        .withEndAction {
                            activity.window.decorView.setBackgroundColor(Color.TRANSPARENT)
                            prevContentView?.scaleX = 1f
                            prevContentView?.scaleY = 1f
                            prevContentView?.translationX = 0f
                        }
                        .start()
                }

                override fun handleOnBackPressed() {
                    if (!isGestureActive) {
                        if (activity.isTaskRoot || PrimeApplication.getPreviousActivity() == null) {
                            activity.finish()
                        } else {
                            activity.finish()
                            applyCloseTransition(activity)
                        }
                        return
                    }
                    isGestureActive = false
                    val content = contentView ?: return
                    if (isLeftEdge) {
                        isSlidrDismissing = true
                        customListener?.onSlideClosed()
                        // Animate current activity off-screen to the right and previous activity into place
                        content.animate()
                            .translationX(screenWidth)
                            .setDuration(200)
                            .setInterpolator(android.view.animation.AccelerateDecelerateInterpolator())
                            .setUpdateListener {
                                val progress = (content.translationX / screenWidth).coerceIn(0f, 1f)
                                val alpha = (0.55f * (1f - progress) * 255).toInt()
                                activity.window.decorView.setBackgroundColor(Color.argb(alpha, 0, 0, 0))

                                prevContentView?.let { prev ->
                                    val scale = 0.96f + (0.04f * progress)
                                    prev.scaleX = scale
                                    prev.scaleY = scale
                                    prev.translationX = -0.2f * screenWidth * (1f - progress)
                                }
                            }
                            .withEndAction {
                                prevContentView?.scaleX = 1f
                                prevContentView?.scaleY = 1f
                                prevContentView?.translationX = 0f
                                activity.finish()
                                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
                                activity.window.decorView.post { isSlidrDismissing = false }
                            }
                            .start()
                    } else {
                        content.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(150)
                            .withEndAction {
                                activity.finish()
                                applyCloseTransition(activity)
                            }
                            .start()
                    }
                }
            }
            activity.onBackPressedDispatcher.addCallback(activity, backCallback)
        }

        // Apply full-screen Slidr swipe-to-close across the entire screen
        val slidrConfig = SlidrConfig.Builder()
            .position(SlidrPosition.LEFT)
            .edge(false)
            .edgeSize(0f)
            .scrimColor(Color.BLACK)
            .scrimStartAlpha(0.55f)
            .scrimEndAlpha(0.0f)
            .velocityThreshold(2400f)
            .distanceThreshold(0.25f)
            .listener(object : SlidrListener {
                var prevContentView: android.view.View? = null

                override fun onSlideStateChanged(state: Int) {
                    customListener?.onSlideStateChanged(state)
                }

                override fun onSlideChange(percent: Float) {
                    val p = percent.coerceIn(0f, 1f)
                    prevContentView?.let {
                        val scale = 0.96f + (0.04f * p)
                        it.scaleX = scale
                        it.scaleY = scale
                    }
                    customListener?.onSlideChange(percent)
                }

                override fun onSlideOpened() {
                    val prevAct = PrimeApplication.getPreviousActivity()
                    prevContentView = prevAct?.findViewById(android.R.id.content)
                    customListener?.onSlideOpened()
                }

                override fun onSlideClosed(): Boolean {
                    prevContentView?.scaleX = 1f
                    prevContentView?.scaleY = 1f

                    isSlidrDismissing = true
                    val customHandled = customListener?.onSlideClosed() ?: false
                    if (!customHandled) {
                        activity.finish()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            activity.overrideActivityTransition(
                                Activity.OVERRIDE_TRANSITION_CLOSE,
                                0,
                                0
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            activity.overridePendingTransition(0, 0)
                        }
                    }
                    activity.window.decorView.post { isSlidrDismissing = false }
                    return customHandled
                }
            })
            .build()
        return Slidr.attach(activity, slidrConfig)
    }

    /**
     * Protects all HorizontalScrollViews, Sliders, and horizontal scrolling containers
     * from triggering Activity Slidr swipe-to-close gestures or parent interception.
     */
    @JvmStatic
    fun protectHorizontalScrollViews(container: android.view.ViewGroup, slidrInterface: SlidrInterface? = null) {
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i)
            val isHorizontalRecycler = child is androidx.recyclerview.widget.RecyclerView && 
                (child.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager)?.orientation == androidx.recyclerview.widget.RecyclerView.HORIZONTAL
                
            if (child is android.widget.HorizontalScrollView ||
                child is com.google.android.material.slider.Slider ||
                child is androidx.viewpager.widget.ViewPager ||
                child is androidx.viewpager2.widget.ViewPager2 ||
                isHorizontalRecycler
            ) {
                setupProtectionOnView(child, slidrInterface)
            }
            if (child is android.view.ViewGroup) {
                protectHorizontalScrollViews(child, slidrInterface)
            }
        }
    }

    /**
     * Attaches touch listener to a horizontal scrolling view to lock Slidr and request
     * disallowInterceptTouchEvent while horizontal scrolling is active.
     */
    @JvmStatic
    fun setupProtectionOnView(view: android.view.View, slidrInterface: SlidrInterface? = null) {
        if (view is androidx.viewpager2.widget.ViewPager2) {
            val internalRv = view.getChildAt(0) as? androidx.recyclerview.widget.RecyclerView ?: return
            if (view.getTag(R.id.tag_slider_touch_listener) != null) return
            val touchSlop = android.view.ViewConfiguration.get(view.context).scaledTouchSlop
            val downPos = FloatArray(2)
            val listener = object : androidx.recyclerview.widget.RecyclerView.OnItemTouchListener {
                override fun onInterceptTouchEvent(
                    rv: androidx.recyclerview.widget.RecyclerView,
                    event: android.view.MotionEvent
                ): Boolean {
                    when (event.actionMasked) {
                        android.view.MotionEvent.ACTION_DOWN -> {
                            downPos[0] = event.rawX
                            downPos[1] = event.rawY
                            val itemCount = view.adapter?.itemCount ?: 0
                            if (itemCount > 1) {
                                view.parent?.requestDisallowInterceptTouchEvent(true)
                                slidrInterface?.lock()
                            }
                        }
                        android.view.MotionEvent.ACTION_MOVE -> {
                            val itemCount = view.adapter?.itemCount ?: 0
                            if (itemCount <= 1) return false
                            val dx = kotlin.math.abs(event.rawX - downPos[0])
                            val dy = kotlin.math.abs(event.rawY - downPos[1])
                            if (dy > touchSlop && dy > dx * 1.25f) {
                                view.parent?.requestDisallowInterceptTouchEvent(false)
                                slidrInterface?.unlock()
                            } else if (dx > touchSlop) {
                                view.parent?.requestDisallowInterceptTouchEvent(true)
                                slidrInterface?.lock()
                            }
                        }
                        android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                            view.parent?.requestDisallowInterceptTouchEvent(false)
                            slidrInterface?.unlock()
                        }
                    }
                    return false
                }

                override fun onTouchEvent(rv: androidx.recyclerview.widget.RecyclerView, e: android.view.MotionEvent) {}
                override fun onRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {}
            }
            internalRv.addOnItemTouchListener(listener)
            view.setTag(R.id.tag_slider_touch_listener, listener)
            return
        }

        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    slidrInterface?.lock()
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    slidrInterface?.lock()
                    v.onTouchEvent(event)
                    return@setOnTouchListener true
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    v.onTouchEvent(event)
                    slidrInterface?.unlock()
                    return@setOnTouchListener true
                }
            }
            false
        }
    }
}
