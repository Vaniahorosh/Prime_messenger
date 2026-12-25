package com.messenger.prime

import android.app.Activity
import android.content.Intent
import android.os.Build

/**
 * Centralized utility object providing Prime Activity transition animations
 * with full support for Android 14+ Predictive Back Gestures (API 34+) and backward compatibility.
 */
object PrimeTransitions {

    const val EXTRA_NAV_BAR_SLIDE = "EXTRA_NAV_BAR_SLIDE"
    const val EXTRA_NAV_BAR_FORWARD = "EXTRA_NAV_BAR_FORWARD"
    const val EXTRA_NAV_BAR_HOME_FORWARD = "EXTRA_NAV_BAR_HOME_FORWARD"

    private val navBarClosingAnim = java.util.WeakHashMap<Activity, Pair<Int, Int>>()

    @Volatile
    private var cachedUseLightweightTransitions: Boolean? = null

    /**
     * Checks if global animations are disabled in SharedPreferences for weak devices.
     */
    @JvmStatic
    fun areAnimationsDisabled(context: android.content.Context): Boolean {
        val sp = context.getSharedPreferences("PrimeLocalDB", android.content.Context.MODE_PRIVATE)
        return sp.getBoolean("disable_animations", false)
    }

    /**
     * Returns true on low-end/weak devices (low RAM, <= 3.5 GB total RAM, small heap class,
     * or pre-API 31 quad-core) where forcing translucent Activity windows + custom per-frame
     * rounded-shadow enter transitions causes noticeable launch stalls.
     * Those devices keep smooth opaque compositor-driven XML slide transitions instead.
     */
    @JvmStatic
    fun shouldUseLightweightTransitions(context: android.content.Context): Boolean {
        if (areAnimationsDisabled(context)) return true
        cachedUseLightweightTransitions?.let { return it }
        val result = try {
            val am = context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            val lowEnd = isLowEndDevice(context)
            val memInfo = android.app.ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            val lowTotalRam = memInfo.totalMem in 1L..(3_584L * 1024L * 1024L)
            lowEnd || lowTotalRam
        } catch (_: Throwable) {
            false
        }
        cachedUseLightweightTransitions = result
        return result
    }

    @JvmStatic
    fun isBottomBarNavMode(context: android.content.Context): Boolean {
        val sp = context.getSharedPreferences("PrimeLocalDB", android.content.Context.MODE_PRIVATE)
        return (sp.getString("navigation_style", "island") ?: "island") == "bottom_bar"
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
        if (activity is MediaPlayerActivity && !isEmbedded(activity)) return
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
        val useXmlTransition = isTabletOrMultiPane(activity) || shouldUseLightweightTransitions(activity)
        val isEmbedded = isEmbedded(activity)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_OPEN,
                if (!useXmlTransition || isEmbedded) 0 else R.anim.prime_open_enter,
                if (!useXmlTransition || isEmbedded) 0 else R.anim.prime_open_exit
            )
            activity.overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_CLOSE,
                if (!useXmlTransition || isEmbedded) 0 else R.anim.prime_close_enter,
                if (!useXmlTransition || isEmbedded) 0 else R.anim.prime_close_exit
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

        val useXmlTransition = isTabletOrMultiPane(activity) || shouldUseLightweightTransitions(activity)
        val isEmbedded = isEmbedded(activity)
        // Phones use custom PrimePredictiveBack unless running lightweight opaque XML transitions on weak devices.
        // In dual-pane split on tablets, let ActivityEmbedding animate cleanly without shifting the calling pane.
        val enterAnim = if (!useXmlTransition || isEmbedded) 0 else R.anim.prime_open_enter
        val exitAnim = if (!useXmlTransition || isEmbedded) 0 else R.anim.prime_open_exit
        val closeEnterAnim = if (!useXmlTransition || isEmbedded) 0 else R.anim.prime_close_enter
        val closeExitAnim = if (!useXmlTransition || isEmbedded) 0 else R.anim.prime_close_exit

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
        if (areAnimationsDisabled(activity) || isTabletFloatingModal(activity)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
            return
        }
        if (isNavBarSlideActivity(activity)) {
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
     * Protects all HorizontalScrollViews, Sliders, and horizontal scrolling containers
     * from triggering Activity swipe-to-close gestures or parent interception.
     */
    @JvmStatic
    fun protectHorizontalScrollViews(container: android.view.ViewGroup) {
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
                setupProtectionOnView(child)
            }
            if (child is android.view.ViewGroup) {
                protectHorizontalScrollViews(child)
            }
        }
    }

    /**
     * Attaches touch listener to a horizontal scrolling view to request
     * disallowInterceptTouchEvent while horizontal scrolling is active.
     */
    @JvmStatic
    fun setupProtectionOnView(view: android.view.View) {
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
                            }
                        }
                        android.view.MotionEvent.ACTION_MOVE -> {
                            val itemCount = view.adapter?.itemCount ?: 0
                            if (itemCount <= 1) return false
                            val dx = kotlin.math.abs(event.rawX - downPos[0])
                            val dy = kotlin.math.abs(event.rawY - downPos[1])
                            if (dy > touchSlop && dy > dx * 1.25f) {
                                view.parent?.requestDisallowInterceptTouchEvent(false)
                            } else if (dx > touchSlop) {
                                view.parent?.requestDisallowInterceptTouchEvent(true)
                            }
                        }
                        android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                            view.parent?.requestDisallowInterceptTouchEvent(false)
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
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    v.onTouchEvent(event)
                    return@setOnTouchListener true
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    v.onTouchEvent(event)
                    return@setOnTouchListener true
                }
            }
            false
        }
    }
}
