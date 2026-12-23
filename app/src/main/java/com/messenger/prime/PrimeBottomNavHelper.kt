package com.messenger.prime

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.animation.PathInterpolatorCompat
import androidx.window.embedding.ActivityEmbeddingController
import com.google.android.material.imageview.ShapeableImageView
import com.messenger.prime.shapes.M3EShapes
import eightbitlab.com.blurview.BlurView
import org.json.JSONArray
import kotlin.math.ceil

object PrimeBottomNavHelper {

    enum class NavTab {
        CHATS, AI, HUB, PROFILE
    }

    private data class NavEntry(
        val id: String,
        val tab: NavTab,
        val view: View,
        val iconWrap: View?,
        val labelWrap: View?,
        val labelView: TextView?,
        val userVisible: Boolean
    )

    fun isTabletDevice(context: Context): Boolean {
        return context.resources.configuration.smallestScreenWidthDp >= 600
    }

    fun isRailMode(navView: View?): Boolean {
        val container = navView?.findViewById<ViewGroup>(R.id.llNavContainer) as? LinearLayout
        return container?.orientation == LinearLayout.VERTICAL
    }

    @JvmOverloads
    fun getRailRightEdgePx(navView: View?, ignoreVisibility: Boolean = false): Int {
        if (navView == null || !isRailMode(navView)) return 0
        if (!ignoreVisibility && navView.visibility != View.VISIBLE) return 0
        val density = navView.resources.displayMetrics.density
        val lp = navView.layoutParams as? ViewGroup.MarginLayoutParams
        val startMargin = lp?.marginStart ?: (12 * density).toInt()
        val railWidth = navView.layoutParams?.width?.takeIf { it > 0 }
            ?: navView.width.takeIf { it > 0 }
            ?: (72 * density).toInt()
        return startMargin + railWidth
    }

    fun getRailClearancePx(navView: View?): Int {
        if (navView == null || navView.visibility != View.VISIBLE || !isRailMode(navView)) return 0
        val density = navView.resources.displayMetrics.density
        // Rail right edge + 8dp gap (on 4dp grid), honoring any left systemBar/cutout margin
        return maxOf((92 * density).toInt(), getRailRightEdgePx(navView) + (8 * density).toInt())
    }

    fun isBottomBarEnabled(activity: Activity, hideOnTabletOrEmbedded: Boolean = false): Boolean {
        val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val navStyle = sharedPrefs.getString("navigation_style", "island") ?: "island"
        if (navStyle != "bottom_bar") return false
        if (!hideOnTabletOrEmbedded) return true

        val isEmbedded = try {
            ActivityEmbeddingController.getInstance(activity).isActivityEmbedded(activity)
        } catch (_: Exception) {
            false
        }
        if (isEmbedded) return false
        if (isTabletDevice(activity)) return true

        val isWideWindow = activity.resources.configuration.screenWidthDp >= 600
        return !isWideWindow
    }

    fun applyBottomMargin(navView: View, bottomInsetPx: Int, extraDp: Int = 12) {
        if (isRailMode(navView)) {
            applyRailPositionAndMargins(navView = navView, bottomInsetPx = bottomInsetPx)
            return
        }
        val density = navView.resources.displayMetrics.density
        val lp = navView.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        val targetMargin = bottomInsetPx + (extraDp * density).toInt()
        if (lp.bottomMargin != targetMargin) {
            lp.bottomMargin = targetMargin
            navView.layoutParams = lp
        }
    }

    fun applyWindowInsetsMargins(
        navView: View,
        systemBars: Insets,
        cutout: Insets,
        parentAlreadyAppliesCutout: Boolean = false
    ) {
        if (isRailMode(navView)) {
            val leftInset = if (parentAlreadyAppliesCutout) {
                maxOf(0, systemBars.left - cutout.left)
            } else {
                maxOf(systemBars.left, cutout.left)
            }
            applyRailPositionAndMargins(
                navView = navView,
                leftInsetPx = leftInset,
                topInsetPx = maxOf(systemBars.top, cutout.top),
                bottomInsetPx = maxOf(systemBars.bottom, cutout.bottom)
            )
        } else {
            applyBottomMargin(navView, maxOf(systemBars.bottom, cutout.bottom))
        }
    }

    fun applyRailPositionAndMargins(
        navView: View,
        leftInsetPx: Int = 0,
        topInsetPx: Int = 0,
        bottomInsetPx: Int = 0
    ) {
        if (!isRailMode(navView)) return
        val density = navView.resources.displayMetrics.density
        val startMargin = leftInsetPx + (12 * density).toInt()
        val topMargin = topInsetPx + (12 * density).toInt()
        val bottomMargin = bottomInsetPx + (12 * density).toInt()

        var changed = false
        val lp = navView.layoutParams ?: return
        when (lp) {
            is ConstraintLayout.LayoutParams -> {
                if (lp.startToStart != ConstraintLayout.LayoutParams.PARENT_ID) {
                    lp.startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                    changed = true
                }
                if (lp.endToEnd != ConstraintLayout.LayoutParams.UNSET) {
                    lp.endToEnd = ConstraintLayout.LayoutParams.UNSET
                    changed = true
                }
                if (lp.topToTop != ConstraintLayout.LayoutParams.PARENT_ID) {
                    lp.topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                    changed = true
                }
                if (lp.bottomToBottom != ConstraintLayout.LayoutParams.PARENT_ID) {
                    lp.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    changed = true
                }
                if (lp.verticalBias != 0.5f) {
                    lp.verticalBias = 0.5f
                    changed = true
                }
                if (lp.constrainedWidth) {
                    lp.constrainedWidth = false
                    changed = true
                }
            }
            is FrameLayout.LayoutParams -> {
                val targetGravity = Gravity.START or Gravity.CENTER_VERTICAL
                if (lp.gravity != targetGravity) {
                    lp.gravity = targetGravity
                    changed = true
                }
            }
            is CoordinatorLayout.LayoutParams -> {
                val targetGravity = Gravity.START or Gravity.CENTER_VERTICAL
                if (lp.gravity != targetGravity) {
                    lp.gravity = targetGravity
                    changed = true
                }
            }
        }
        if (lp is ViewGroup.MarginLayoutParams) {
            if (lp.marginStart != startMargin) {
                lp.marginStart = startMargin
                changed = true
            }
            if (lp.marginEnd != 0) {
                lp.marginEnd = 0
                changed = true
            }
            if (lp.topMargin != topMargin) {
                lp.topMargin = topMargin
                changed = true
            }
            if (lp.bottomMargin != bottomMargin) {
                lp.bottomMargin = bottomMargin
                changed = true
            }
        }
        if (changed) {
            navView.layoutParams = lp
        }
    }

    fun updateForIme(navView: View?, isImeVisible: Boolean, shouldShowWhenClosed: Boolean) {
        if (navView == null) return
        if (!shouldShowWhenClosed) {
            navView.visibility = View.GONE
            setBlurAutoUpdateSafe(navView, false)
            return
        }
        if (isRailMode(navView)) {
            navView.animate().cancel()
            navView.alpha = 1f
            navView.translationY = 0f
            if (navView.visibility != View.VISIBLE) {
                navView.visibility = View.VISIBLE
            }
            setBlurAutoUpdateSafe(navView, true)
            return
        }
        if (isImeVisible) {
            if (navView.visibility == View.VISIBLE) {
                navView.animate().cancel()
                navView.visibility = View.GONE
                setBlurAutoUpdateSafe(navView, false)
            }
        } else {
            if (navView.visibility != View.VISIBLE) {
                navView.alpha = 0f
                navView.translationY = 18f * navView.resources.displayMetrics.density
                navView.visibility = View.VISIBLE
                navView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(260L)
                    .setInterpolator(PathInterpolatorCompat.create(0.05f, 0.7f, 0.1f, 1.0f))
                    .start()
            }
            setBlurAutoUpdateSafe(navView, true)
        }
    }

    fun setup(
        activity: Activity,
        activeTab: NavTab,
        blurTargetRoot: ViewGroup? = null,
        hideOnTabletOrEmbedded: Boolean = false,
        onBeforeNavigate: (() -> Unit)? = null,
        onSameTabReselect: ((NavTab) -> Unit)? = null,
        onTabClickOverride: ((NavTab) -> Boolean)? = null
    ): View? {
        val navView = activity.findViewById<View>(R.id.blurBottomNav) ?: return null
        if (!isBottomBarEnabled(activity, hideOnTabletOrEmbedded)) {
            navView.visibility = View.GONE
            setBlurAutoUpdateSafe(navView, false)
            return navView
        }

        val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val railMode = isRailMode(navView)
        navView.visibility = View.VISIBLE
        navView.translationY = 0f
        navView.alpha = 1f
        navView.bringToFront()

        val rootInsets = ViewCompat.getRootWindowInsets(navView) ?: ViewCompat.getRootWindowInsets(activity.window.decorView)
        if (rootInsets != null) {
            val sysBars = rootInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = rootInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
            applyWindowInsetsMargins(navView, sysBars, cutout)
        } else if (railMode) {
            applyRailPositionAndMargins(navView)
        }

        val btnNavChats = navView.findViewById<View>(R.id.btnNavChats)
        val btnNavAi = navView.findViewById<View>(R.id.btnNavAi)
        val btnNavHub = navView.findViewById<View>(R.id.btnNavHub)
        val btnNavProfile = navView.findViewById<View>(R.id.btnNavProfile)

        val flNavChatsIcon = navView.findViewById<View>(R.id.flNavChatsIcon)
        val flNavAiIcon = navView.findViewById<View>(R.id.flNavAiIcon)
        val flNavHubIcon = navView.findViewById<View>(R.id.flNavHubIcon)
        val flNavProfileIcon = navView.findViewById<View>(R.id.flNavProfileIcon)

        val flNavChatsLabelWrap = navView.findViewById<View>(R.id.flNavChatsLabelWrap)
        val flNavAiLabelWrap = navView.findViewById<View>(R.id.flNavAiLabelWrap)
        val flNavHubLabelWrap = navView.findViewById<View>(R.id.flNavHubLabelWrap)
        val flNavProfileLabelWrap = navView.findViewById<View>(R.id.flNavProfileLabelWrap)

        val tvNavChatsLabel = navView.findViewById<TextView>(R.id.tvNavChatsLabel)
        val tvNavAiLabel = navView.findViewById<TextView>(R.id.tvNavAiLabel)
        val tvNavHubLabel = navView.findViewById<TextView>(R.id.tvNavHubLabel)
        val tvNavProfileLabel = navView.findViewById<TextView>(R.id.tvNavProfileLabel)

        val navContainer = navView.findViewById<ViewGroup>(R.id.llNavContainer)
            ?: ((navView as? ViewGroup)?.getChildAt(0) as? ViewGroup)

        val showLabels = sharedPrefs.getBoolean("nav_show_labels", false)
        val effectiveShowLabels = resolveEffectiveShowLabels(navView, showLabels)
        val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
        val isDark = SettingsSupport.isDarkThemeActive(activity)
        val pillColors = resolveActivePillColors(accentColor, isDark)
        navView.setTag(R.id.tvNavChatsUnreadBadge, activeTab to effectiveShowLabels)

        updateNavUnreadBadge(activity, navView, activeTab, effectiveShowLabels, pillColors, isDark)

        val entries = mutableListOf<NavEntry>()

        if (navContainer != null) {
            val defaultOrder = "chats,ai,hub,profile"
            val currentOrderStr = sharedPrefs.getString("nav_buttons_order", defaultOrder) ?: defaultOrder
            val sanitizedOrder = currentOrderStr.split(",")
                .filter { it.isNotEmpty() && it != "devices" }
                .map { if (it == "search" || it == "downloads") "hub" else it }
                .distinct()

            navContainer.removeAllViews()

            val allNavIds = listOf("chats", "ai", "hub", "profile")
            val orderToUse = if (sanitizedOrder.containsAll(allNavIds)) {
                sanitizedOrder
            } else {
                defaultOrder.split(",")
            }

            for (id in orderToUse) {
                val entry = when (id) {
                    "chats" -> btnNavChats?.let {
                        NavEntry(id, NavTab.CHATS, it, flNavChatsIcon, flNavChatsLabelWrap, tvNavChatsLabel,
                            sharedPrefs.getBoolean("nav_button_chats_visible", true))
                    }
                    "ai" -> btnNavAi?.let {
                        NavEntry(id, NavTab.AI, it, flNavAiIcon, flNavAiLabelWrap, tvNavAiLabel,
                            sharedPrefs.getBoolean("nav_button_ai_visible", true))
                    }
                    "hub" -> btnNavHub?.let {
                        val hubVisible = if (sharedPrefs.contains("nav_button_hub_visible")) {
                            sharedPrefs.getBoolean("nav_button_hub_visible", true)
                        } else {
                            sharedPrefs.getBoolean("nav_button_search_visible", true) ||
                                sharedPrefs.getBoolean("nav_button_downloads_visible", true)
                        }
                        NavEntry(id, NavTab.HUB, it, flNavHubIcon, flNavHubLabelWrap, tvNavHubLabel, hubVisible)
                    }
                    "profile" -> btnNavProfile?.let {
                        NavEntry(id, NavTab.PROFILE, it, flNavProfileIcon, flNavProfileLabelWrap, tvNavProfileLabel, true)
                    }
                    else -> null
                }
                if (entry != null) {
                    entry.view.visibility = if (entry.userVisible) View.VISIBLE else View.GONE
                    navContainer.addView(entry.view)
                    entries.add(entry)
                }
            }

            applySmartOverflowLayout(navView, navContainer, entries, activeTab, effectiveShowLabels)
            installParentResizeOverflowListener(navView, navContainer, entries, activeTab, showLabels, pillColors, isDark)
        }

        applyBottomNavLabelsVisibility(navView, effectiveShowLabels, activeTab = activeTab)

        val vNavChatsIndicator = navView.findViewById<View>(R.id.vNavChatsIndicator)
        val vNavAiIndicator = navView.findViewById<View>(R.id.vNavAiIndicator)
        val vNavHubIndicator = navView.findViewById<View>(R.id.vNavHubIndicator)
        val vNavProfileIndicator = navView.findViewById<View>(R.id.vNavProfileIndicator)

        val ivNavChatsIcon = navView.findViewById<ImageView>(R.id.ivNavChatsIcon)
        val ivNavAiIcon = navView.findViewById<ImageView>(R.id.ivNavAiIcon)
        val ivNavHubIcon = navView.findViewById<ImageView>(R.id.ivNavHubIcon)

        val disableAnims = PrimeTransitions.areAnimationsDisabled(activity)
        updateTabState(activity, activeTab == NavTab.CHATS, vNavChatsIndicator, ivNavChatsIcon, tvNavChatsLabel, pillColors, accentColor, isDark, railMode, disableAnims)
        updateTabState(activity, activeTab == NavTab.AI, vNavAiIndicator, ivNavAiIcon, tvNavAiLabel, pillColors, accentColor, isDark, railMode, disableAnims)
        updateTabState(activity, activeTab == NavTab.HUB, vNavHubIndicator, ivNavHubIcon, tvNavHubLabel, pillColors, accentColor, isDark, railMode, disableAnims)
        updateTabState(activity, activeTab == NavTab.PROFILE, vNavProfileIndicator, null, tvNavProfileLabel, pillColors, accentColor, isDark, railMode, disableAnims)

        applyHubUpdateBadge(
            activity = activity,
            navView = navView,
            vNavHubIndicator = vNavHubIndicator,
            ivNavHubIcon = ivNavHubIcon,
            tvNavHubLabel = tvNavHubLabel,
            flNavHubLabelWrap = flNavHubLabelWrap,
            showLabels = effectiveShowLabels && !railMode,
            disableAnims = disableAnims
        )

        val profileAvatarIv = navView.findViewById<ImageView>(R.id.ivNavProfileAvatar)
        if (profileAvatarIv != null) {
            val myAvatar = AvatarManager.getMyAvatarUri(activity)
            val myName = AvatarManager.getMyDisplayName(activity)
            loadAvatarIntoView(activity, myAvatar, profileAvatarIv, myName)
            if (profileAvatarIv is ShapeableImageView) {
                val density = activity.resources.displayMetrics.density
                if (activeTab == NavTab.PROFILE) {
                    profileAvatarIv.strokeColor = ColorStateList.valueOf(pillColors.contentColor)
                    profileAvatarIv.strokeWidth = 2f * density
                } else {
                    profileAvatarIv.strokeWidth = 0f
                }
            }
        }

        val blurNavView = navView as? BlurView
        if (blurNavView != null) {
            val overlayColor = getDefaultBlurOverlayColor(activity)
            val targetRootView = blurTargetRoot
                ?: activity.window.decorView.findViewById<ViewGroup>(android.R.id.content)
                ?: (activity.window.decorView as ViewGroup)
            blurNavView.setupBlur(targetRootView, 20f, overlayColor, activity.window.decorView.background)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                blurNavView.applyM3EPathProvider(M3EShapes::pill)
            }
            setBlurAutoUpdateSafe(blurNavView, true)
        }

        val hapticTap = { view: View ->
            try {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            } catch (_: Exception) {}
        }

        val openArchiveOnLongPress = View.OnLongClickListener { v ->
            if (!ArchiveManager.isArchiveEnabled(activity)) return@OnLongClickListener false
            hapticTap(v)
            val intent = Intent(activity, ArchiveActivity::class.java)
            PrimeTransitions.startActivityWithTransition(activity, intent)
            true
        }

        val bindTab = { view: View?, tab: NavTab, action: () -> Unit ->
            view?.let { v ->
                if (!disableAnims) {
                    v.addM3EBounceEffect(scaleDown = 0.93f)
                }
                v.setOnClickListener {
                    hapticTap(it)
                    if (onTabClickOverride?.invoke(tab) == true) return@setOnClickListener
                    if (tab == activeTab) {
                        onSameTabReselect?.invoke(tab)
                    } else {
                        onBeforeNavigate?.invoke()
                        action()
                    }
                }
                if (tab == NavTab.CHATS) {
                    v.setOnLongClickListener(openArchiveOnLongPress)
                } else {
                    v.setOnLongClickListener(null)
                    v.isLongClickable = false
                }
            }
        }

        bindTab(btnNavChats, NavTab.CHATS) {
            val intent = Intent(activity, ChatListActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val isForward = tabOrderForward(activity, activeTab, NavTab.CHATS)
            PrimeTransitions.switchToExistingRootNavTab(activity, intent, isForward)
        }

        bindTab(btnNavAi, NavTab.AI) {
            val intent = Intent(activity, AiChatActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            PrimeTransitions.startNavTabActivity(
                activity = activity,
                intent = intent,
                isForward = tabOrderForward(activity, activeTab, NavTab.AI),
                homeForward = tabOrderForward(activity, NavTab.CHATS, NavTab.AI),
                finishCurrent = activity !is ChatListActivity
            )
        }

        bindTab(btnNavHub, NavTab.HUB) {
            val intent = Intent(activity, SearchHubActivity::class.java).apply {
                putExtra("EXTRA_INITIAL_TAB", "all")
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            PrimeTransitions.startNavTabActivity(
                activity = activity,
                intent = intent,
                isForward = tabOrderForward(activity, activeTab, NavTab.HUB),
                homeForward = tabOrderForward(activity, NavTab.CHATS, NavTab.HUB),
                finishCurrent = activity !is ChatListActivity
            )
        }

        bindTab(btnNavProfile, NavTab.PROFILE) {
            val intent = Intent(activity, SettingsActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            PrimeTransitions.startNavTabActivity(
                activity = activity,
                intent = intent,
                isForward = tabOrderForward(activity, activeTab, NavTab.PROFILE),
                homeForward = tabOrderForward(activity, NavTab.CHATS, NavTab.PROFILE),
                finishCurrent = activity !is ChatListActivity
            )
        }

        return navView
    }

    private fun applySmartOverflowLayout(
        navView: View,
        navContainer: ViewGroup,
        entries: List<NavEntry>,
        activeTab: NavTab,
        showLabels: Boolean
    ) {
        val density = navView.resources.displayMetrics.density
        if (isRailMode(navView)) {
            val parentHeight = (navView.parent as? View)?.height?.takeIf { it > 0 }
                ?: navView.resources.displayMetrics.heightPixels
            val navMarginsV = (navView.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
                it.topMargin + it.bottomMargin
            } ?: (24 * density).toInt()
            val containerPaddingV = navContainer.paddingTop + navContainer.paddingBottom
            val safetyBuffer = (8 * density).toInt()
            val maxContentHeight = (parentHeight - navMarginsV - containerPaddingV - safetyBuffer)
                .coerceAtLeast((56 * density).toInt())

            val itemHeightPx = if (showLabels) (64 * density).toInt() else (48 * density).toInt()
            val kept = entries.filter { it.userVisible }.toMutableList()
            var totalHeight = kept.size * itemHeightPx
            if (totalHeight > maxContentHeight && kept.size > 1) {
                var idx = kept.lastIndex
                while (totalHeight > maxContentHeight && kept.size > 1 && idx >= 0) {
                    val candidate = kept[idx]
                    if (candidate.tab != activeTab && candidate.id != "chats" && candidate.id != "profile") {
                        kept.removeAt(idx)
                        totalHeight -= itemHeightPx
                    }
                    idx--
                }
                if (totalHeight > maxContentHeight && kept.size > 1) {
                    idx = kept.lastIndex
                    while (totalHeight > maxContentHeight && kept.size > 1 && idx >= 0) {
                        val candidate = kept[idx]
                        if (candidate.tab != activeTab) {
                            kept.removeAt(idx)
                            totalHeight -= itemHeightPx
                        }
                        idx--
                    }
                }
            }
            val keptSet = kept.toSet()
            for (entry in entries) {
                val targetVis = if (entry.userVisible && entry in keptSet) View.VISIBLE else View.GONE
                if (entry.view.visibility != targetVis) {
                    entry.view.visibility = targetVis
                }
            }
            return
        }

        val parentWidth = (navView.parent as? View)?.width?.takeIf { it > 0 }
            ?: navView.resources.displayMetrics.widthPixels
        val navMargins = (navView.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
            it.marginStart + it.marginEnd
        } ?: (24 * density).toInt()
        val containerPadding = navContainer.paddingLeft + navContainer.paddingRight
        val safetyBuffer = (4 * density).toInt()
        val maxContentWidth = (parentWidth - navMargins - containerPadding - safetyBuffer)
            .coerceAtLeast((56 * density).toInt())

        val candidateWidths = HashMap<NavEntry, Int>(entries.size)
        val kept = mutableListOf<NavEntry>()

        for (entry in entries) {
            if (!entry.userVisible) {
                if (entry.view.visibility != View.GONE) {
                    entry.view.visibility = View.GONE
                }
                continue
            }
            val iconWrapW = entry.iconWrap?.layoutParams?.width?.takeIf { it > 0 } ?: (44 * density).toInt()
            val indicatorPadW = (entry.iconWrap?.parent as? View)?.let { it.paddingStart + it.paddingEnd } ?: 0
            val blockW = iconWrapW + indicatorPadW
            val btnPadW = entry.view.paddingStart + entry.view.paddingEnd
            val showsLabel = showLabels && entry.tab == activeTab
            val labelW = if (showsLabel && entry.labelWrap != null && entry.labelView != null) {
                val textW = ceil(entry.labelView.paint.measureText(entry.labelView.text?.toString() ?: "")).toInt()
                val fallbackLabelW = textW + entry.labelWrap.paddingStart + entry.labelWrap.paddingEnd
                if (entry.labelWrap is ViewGroup) {
                    val prevW = entry.labelWrap.layoutParams.width
                    entry.labelWrap.layoutParams = entry.labelWrap.layoutParams.apply {
                        width = ViewGroup.LayoutParams.WRAP_CONTENT
                    }
                    val spec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                    entry.labelWrap.measure(spec, spec)
                    val measured = entry.labelWrap.measuredWidth
                    entry.labelWrap.layoutParams = entry.labelWrap.layoutParams.apply { width = prevW }
                    measured.coerceAtLeast(fallbackLabelW)
                } else {
                    fallbackLabelW
                }
            } else {
                0
            }
            candidateWidths[entry] = btnPadW + blockW + labelW
            kept.add(entry)
        }

        var totalWidth = kept.sumOf { candidateWidths[it] ?: 0 }
        if (totalWidth > maxContentWidth && kept.size > 1) {
            // Tier 1: hide non-active, non-mandatory, non-home buttons from right to left
            var idx = kept.lastIndex
            while (totalWidth > maxContentWidth && kept.size > 1 && idx >= 0) {
                val candidate = kept[idx]
                if (candidate.tab != activeTab && candidate.id != "chats" && candidate.id != "profile") {
                    kept.removeAt(idx)
                    totalWidth -= (candidateWidths[candidate] ?: 0)
                }
                idx--
            }
            // Tier 2: if still overflowing (e.g. very narrow split-screen), drop non-active home before profile
            if (totalWidth > maxContentWidth && kept.size > 1) {
                idx = kept.lastIndex
                while (totalWidth > maxContentWidth && kept.size > 1 && idx >= 0) {
                    val candidate = kept[idx]
                    if (candidate.tab != activeTab && candidate.id != "profile") {
                        kept.removeAt(idx)
                        totalWidth -= (candidateWidths[candidate] ?: 0)
                    }
                    idx--
                }
            }
            // Tier 3: last resort - keep activeTab even on ultra-narrow windows
            if (totalWidth > maxContentWidth && kept.size > 1) {
                idx = kept.lastIndex
                while (totalWidth > maxContentWidth && kept.size > 1 && idx >= 0) {
                    val candidate = kept[idx]
                    if (candidate.tab != activeTab) {
                        kept.removeAt(idx)
                        totalWidth -= (candidateWidths[candidate] ?: 0)
                    }
                    idx--
                }
            }
        }

        val keptSet = kept.toSet()
        for (entry in entries) {
            val targetVis = if (entry.userVisible && entry in keptSet) View.VISIBLE else View.GONE
            if (entry.view.visibility != targetVis) {
                entry.view.visibility = targetVis
            }
        }
    }

    private fun resolveEffectiveShowLabels(
        navView: View,
        showLabels: Boolean,
        explicitParentWidthPx: Int = -1,
        explicitParentHeightPx: Int = -1
    ): Boolean {
        if (!showLabels) return false
        val density = navView.resources.displayMetrics.density
        if (isRailMode(navView)) {
            val parentHeight = if (explicitParentHeightPx > 0) {
                explicitParentHeightPx
            } else {
                (navView.parent as? View)?.height?.takeIf { it > 0 }
                    ?: navView.resources.displayMetrics.heightPixels
            }
            return parentHeight >= (300 * density).toInt()
        }
        val parentWidth = if (explicitParentWidthPx > 0) {
            explicitParentWidthPx
        } else {
            (navView.parent as? View)?.width?.takeIf { it > 0 }
                ?: navView.resources.displayMetrics.widthPixels
        }
        return parentWidth >= (340 * density).toInt()
    }

    private fun installParentResizeOverflowListener(
        navView: View,
        navContainer: ViewGroup,
        entries: List<NavEntry>,
        activeTab: NavTab,
        showLabels: Boolean,
        pillColors: NavPillColors,
        isDark: Boolean
    ) {
        val parentView = navView.parent as? View ?: return
        val existingListener = navView.getTag(R.id.llNavContainer) as? View.OnLayoutChangeListener
        if (existingListener != null) {
            parentView.removeOnLayoutChangeListener(existingListener)
        }
        var lastParentWidth = parentView.width
        var lastParentHeight = parentView.height
        var lastEffectiveLabels = resolveEffectiveShowLabels(navView, showLabels, lastParentWidth, lastParentHeight)
        val minDeltaPx = (8 * navView.resources.displayMetrics.density).toInt()
        val listener = View.OnLayoutChangeListener { v, left, top, right, bottom, _, _, _, _ ->
            val newWidth = right - left
            val newHeight = bottom - top
            val newEffectiveLabels = resolveEffectiveShowLabels(navView, showLabels, newWidth, newHeight)
            val labelsChanged = newEffectiveLabels != lastEffectiveLabels
            val sizeChanged = if (isRailMode(navView)) {
                newHeight > 0 && (labelsChanged || kotlin.math.abs(newHeight - lastParentHeight) >= minDeltaPx)
            } else {
                newWidth > 0 && (labelsChanged || kotlin.math.abs(newWidth - lastParentWidth) >= minDeltaPx)
            }
            if (sizeChanged) {
                lastParentWidth = newWidth
                lastParentHeight = newHeight
                v.post {
                    if (navView.isAttachedToWindow) {
                        val effectiveLabels = resolveEffectiveShowLabels(navView, showLabels, newWidth, newHeight)
                        val labelStateChanged = effectiveLabels != lastEffectiveLabels
                        lastEffectiveLabels = effectiveLabels
                        navView.setTag(R.id.tvNavChatsUnreadBadge, activeTab to effectiveLabels)
                        if (labelStateChanged) {
                            applyBottomNavLabelsVisibility(navView, effectiveLabels, activeTab = activeTab, animate = false)
                            updateNavUnreadBadge(navView.context, navView, activeTab, effectiveLabels, pillColors, isDark)
                        }
                        applySmartOverflowLayout(navView, navContainer, entries, activeTab, effectiveLabels)
                    }
                }
            }
        }
        navView.setTag(R.id.llNavContainer, listener)
        parentView.addOnLayoutChangeListener(listener)
    }

    private fun tabOrderForward(context: Context, from: NavTab, to: NavTab): Boolean {
        val defaultOrder = listOf("chats", "ai", "hub", "profile")
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val saved = (sp.getString("nav_buttons_order", null) ?: "")
            .split(",")
            .filter { it.isNotEmpty() && it != "devices" }
            .map { if (it == "search" || it == "downloads") "hub" else it }
            .distinct()
        val order = if (saved.containsAll(defaultOrder)) saved else defaultOrder

        fun keyFor(tab: NavTab) = when (tab) {
            NavTab.CHATS -> "chats"
            NavTab.AI -> "ai"
            NavTab.HUB -> "hub"
            NavTab.PROFILE -> "profile"
        }

        val fromIdx = order.indexOf(keyFor(from))
        val toIdx = order.indexOf(keyFor(to))
        return if (fromIdx >= 0 && toIdx >= 0) toIdx > fromIdx else to.ordinal > from.ordinal
    }

    private fun updateNavUnreadBadge(
        context: Context,
        navView: View,
        activeTab: NavTab,
        showLabels: Boolean,
        pillColors: NavPillColors,
        isDark: Boolean
    ) {
        val tvIconBadge = navView.findViewById<TextView>(R.id.tvNavChatsUnreadBadge)
        val tvInlineBadge = navView.findViewById<TextView>(R.id.tvNavChatsInlineUnreadBadge)
        if (tvIconBadge == null && tvInlineBadge == null) return

        var totalUnread = 0
        try {
            val json = ChatHistoryManager.getPersistedChatsJson(context)
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                totalUnread += obj.optInt("unreadCount", 0)
            }
        } catch (_: Exception) {}

        if (totalUnread <= 0) {
            tvIconBadge?.visibility = View.GONE
            tvInlineBadge?.visibility = View.GONE
            return
        }

        val badgeText = if (totalUnread > 99) "99+" else totalUnread.toString()
        val density = context.resources.displayMetrics.density
        val useInline = !isRailMode(navView) && (activeTab == NavTab.CHATS) && showLabels && tvInlineBadge != null

        if (useInline) {
            tvIconBadge?.visibility = View.GONE
            tvInlineBadge.text = badgeText
            tvInlineBadge.visibility = View.VISIBLE
            tvInlineBadge.setTextColor(pillColors.badgeTextColor)
            tvInlineBadge.backgroundTintList = null
            tvInlineBadge.background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = 100f * density
                setColor(pillColors.badgeFillColor)
            }
        } else {
            tvInlineBadge?.visibility = View.GONE
            if (tvIconBadge != null) {
                tvIconBadge.text = badgeText
                tvIconBadge.visibility = View.VISIBLE
                tvIconBadge.backgroundTintList = null
                val strokeWidthPx = (1.5f * density).toInt().coerceAtLeast(1)
                val panelCutout = if (isDark) Color.parseColor("#182235") else Color.parseColor("#F3F6FA")
                tvIconBadge.setTextColor(pillColors.badgeTextColor)
                tvIconBadge.background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                    cornerRadius = 100f * density
                    setColor(pillColors.badgeFillColor)
                    setStroke(strokeWidthPx, panelCutout)
                }
            }
        }
    }

    private data class NavPillColors(
        val fillColor: Int,
        val strokeColor: Int,
        val contentColor: Int,
        val badgeFillColor: Int,
        val badgeTextColor: Int
    )

    private fun resolveReadableAccent(accentColor: Int, isDark: Boolean): Int {
        val surface = if (isDark) Color.parseColor("#131C2E") else Color.parseColor("#F3F6FA")
        var candidate = ColorUtils.setAlphaComponent(accentColor, 255)
        if (ColorUtils.calculateContrast(candidate, surface) >= 4.5) return candidate
        val pole = if (isDark) Color.WHITE else Color.parseColor("#0F172A")
        var ratio = 0.14f
        while (ratio <= 0.9f) {
            candidate = ColorUtils.blendARGB(candidate, pole, ratio)
            if (ColorUtils.calculateContrast(candidate, surface) >= 4.5) return candidate
            ratio += 0.08f
        }
        return pole
    }

    private fun resolveActivePillColors(accentColor: Int, isDark: Boolean): NavPillColors {
        val solidAccent = resolveReadableAccent(accentColor, isDark)
        val fillColor = ColorUtils.setAlphaComponent(solidAccent, if (isDark) 58 else 32)
        val strokeColor = ColorUtils.setAlphaComponent(solidAccent, if (isDark) 115 else 64)

        val darkInk = Color.parseColor("#0F172A")
        val whiteInk = Color.WHITE
        val whiteContrast = ColorUtils.calculateContrast(whiteInk, solidAccent)
        val darkContrast = ColorUtils.calculateContrast(darkInk, solidAccent)
        val badgeTextColor = if (whiteContrast >= 4.5 || whiteContrast >= darkContrast) whiteInk else darkInk

        return NavPillColors(
            fillColor = fillColor,
            strokeColor = strokeColor,
            contentColor = solidAccent,
            badgeFillColor = solidAccent,
            badgeTextColor = badgeTextColor
        )
    }

    private fun resolveRailActiveLabelColor(accentColor: Int, isDark: Boolean): Int {
        return resolveReadableAccent(accentColor, isDark)
    }

    private fun updateTabState(
        context: Context,
        isActive: Boolean,
        indicatorView: View?,
        iconView: ImageView?,
        labelView: TextView?,
        pillColors: NavPillColors,
        accentColor: Int,
        isDark: Boolean,
        isRailMode: Boolean,
        disableAnims: Boolean
    ) {
        if (indicatorView == null) return
        val inactiveColor = ContextCompat.getColor(context, R.color.prime_text_secondary)
        val smoothInterpolator = PathInterpolatorCompat.create(0.2f, 0.0f, 0.0f, 1.0f)
        val density = context.resources.displayMetrics.density

        indicatorView.visibility = View.VISIBLE
        indicatorView.animate().cancel()
        indicatorView.backgroundTintList = null
        iconView?.animate()?.cancel()

        val pillDrawable = (indicatorView.background?.mutate() as? android.graphics.drawable.GradientDrawable)
            ?: android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = 100f * density
            }
        pillDrawable.setColor(if (isActive) pillColors.fillColor else Color.TRANSPARENT)
        pillDrawable.setStroke(0, Color.TRANSPARENT)
        indicatorView.background = pillDrawable

        if (isActive) {
            if (disableAnims) {
                indicatorView.alpha = 1.0f
                indicatorView.scaleX = 1.0f
                indicatorView.scaleY = 1.0f
            } else {
                indicatorView.alpha = 0.72f
                indicatorView.scaleX = 0.94f
                indicatorView.scaleY = 0.94f
                indicatorView.animate()
                    .alpha(1.0f)
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(180L)
                    .setInterpolator(smoothInterpolator)
                    .start()
            }
            iconView?.scaleX = 1.0f
            iconView?.scaleY = 1.0f
            iconView?.setColorFilter(pillColors.contentColor)
            val activeLabelColor = if (isRailMode) {
                resolveRailActiveLabelColor(accentColor, isDark)
            } else {
                pillColors.contentColor
            }
            labelView?.setTextColor(activeLabelColor)
        } else {
            indicatorView.alpha = 1.0f
            indicatorView.scaleX = 1.0f
            indicatorView.scaleY = 1.0f
            iconView?.scaleX = 1.0f
            iconView?.scaleY = 1.0f
            iconView?.setColorFilter(inactiveColor)
            labelView?.setTextColor(if (isDark) Color.parseColor("#CBD5E1") else inactiveColor)
        }
    }

    private val HUB_UPDATE_YELLOW = Color.parseColor("#EAB308")
    private val HUB_UPDATE_ON_YELLOW = Color.parseColor("#1A1400")
    private const val TAG_HUB_VERSION_BADGE = "prime_nav_hub_version_badge"
    private val hubTickers = java.util.WeakHashMap<View, Runnable>()

    private fun applyHubUpdateBadge(
        activity: Activity,
        navView: View,
        vNavHubIndicator: View?,
        ivNavHubIcon: ImageView?,
        tvNavHubLabel: TextView?,
        flNavHubLabelWrap: View?,
        showLabels: Boolean,
        disableAnims: Boolean
    ) {
        val indicatorGroup = vNavHubIndicator as? ViewGroup ?: return
        val versionBadge = UpdateChecker.getAvailableVersionBadge()
        val hasUpdate = versionBadge.isNotEmpty()
        val density = activity.resources.displayMetrics.density

        hubTickers.remove(navView)?.let { navView.removeCallbacks(it) }

        val existingBadge = indicatorGroup.findViewWithTag<TextView>(TAG_HUB_VERSION_BADGE)
        if (!hasUpdate) {
            existingBadge?.visibility = View.GONE
            if (showLabels && tvNavHubLabel != null) {
                tvNavHubLabel.animate().cancel()
                tvNavHubLabel.translationY = 0f
                tvNavHubLabel.alpha = 1f
                tvNavHubLabel.text = activity.getString(R.string.nav_hub)
            }
            return
        }

        // Yellow styling on Hub indicator/icon/label when an update is available.
        val yellowBg = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = 20f * density
            setColor(HUB_UPDATE_YELLOW)
        }
        indicatorGroup.background = yellowBg
        ivNavHubIcon?.imageTintList = ColorStateList.valueOf(HUB_UPDATE_ON_YELLOW)
        tvNavHubLabel?.setTextColor(HUB_UPDATE_ON_YELLOW)

        if (!showLabels) {
            // Labels OFF: show compact "V.n" on the RIGHT side of the yellow Hub button.
            val badgeTv = existingBadge ?: TextView(activity).apply {
                tag = TAG_HUB_VERSION_BADGE
                textSize = 11.5f
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                fontFeatureSettings = "tnum"
                includeFontPadding = false
                setPadding((2 * density).toInt(), 0, (12 * density).toInt(), 0)
                gravity = android.view.Gravity.CENTER_VERTICAL
            }.also { tv ->
                indicatorGroup.addView(
                    tv,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
            badgeTv.text = versionBadge
            badgeTv.setTextColor(HUB_UPDATE_ON_YELLOW)
            badgeTv.visibility = View.VISIBLE
            flNavHubLabelWrap?.visibility = View.GONE
        } else {
            // Labels ON: alternate smoothly between "Хаб" <-> "V.n" every 3 seconds without clipping.
            existingBadge?.visibility = View.GONE
            val labelTv = tvNavHubLabel ?: return
            val labelWrap = flNavHubLabelWrap
            val hubText = activity.getString(R.string.nav_hub)
            if (labelWrap != null) {
                labelWrap.visibility = View.VISIBLE
                labelWrap.layoutParams = labelWrap.layoutParams.apply {
                    width = ViewGroup.LayoutParams.WRAP_CONTENT
                }
            }
            labelTv.ellipsize = null
            labelTv.maxLines = 1
            labelTv.isSingleLine = true
            labelTv.fontFeatureSettings = "tnum"
            labelTv.layoutParams = labelTv.layoutParams.apply {
                width = ViewGroup.LayoutParams.WRAP_CONTENT
            }
            labelTv.text = hubText
            labelTv.translationY = 0f
            labelTv.alpha = 1f
            labelTv.requestLayout()

            var showingVersion = false
            val ticker = object : Runnable {
                override fun run() {
                    if (!navView.isAttachedToWindow || activity.isFinishing || activity.isDestroyed) {
                        hubTickers.remove(navView)
                        return
                    }
                    val latestBadge = UpdateChecker.getAvailableVersionBadge()
                    if (latestBadge.isEmpty()) {
                        hubTickers.remove(navView)
                        return
                    }
                    showingVersion = !showingVersion
                    val nextText = if (showingVersion) latestBadge else hubText
                    if (disableAnims) {
                        labelTv.text = nextText
                        labelTv.requestLayout()
                    } else {
                        val shift = 14f * density
                        labelTv.animate().cancel()
                        labelTv.animate()
                            .translationY(-shift)
                            .alpha(0f)
                            .setDuration(180L)
                            .withEndAction {
                                labelTv.text = nextText
                                labelTv.translationY = shift
                                labelTv.alpha = 0f
                                labelTv.requestLayout()
                                labelWrap?.requestLayout()
                                labelTv.animate()
                                    .translationY(0f)
                                    .alpha(1f)
                                    .setDuration(220L)
                                    .setInterpolator(androidx.interpolator.view.animation.FastOutSlowInInterpolator())
                                    .start()
                            }
                            .start()
                    }
                    navView.postDelayed(this, 3000L)
                }
            }
            hubTickers[navView] = ticker
            navView.postDelayed(ticker, 3000L)
        }
    }
}
