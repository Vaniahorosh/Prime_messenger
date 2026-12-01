package com.messenger.prime

import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.toColorInt
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton
import eightbitlab.com.blurview.BlurView

abstract class BaseSettingsDetailActivity : AppCompatActivity() {

    private var cachedToolbarBlurViews: List<BlurView> = emptyList()
    private var cachedRootView: ViewGroup? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        cachedToolbarBlurViews.forEach { setBlurAutoUpdateSafe(it, true) }
    }

    override fun onPause() {
        cachedToolbarBlurViews.forEach { setBlurAutoUpdateSafe(it, false) }
        super.onPause()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        cachedRootView?.let { ViewCompat.requestApplyInsets(it) }
    }

    protected fun setupDetailHeroChrome(
        rootView: ViewGroup,
        heroStage: View,
        heroOverlay: View? = null,
        scrollView: NestedScrollView,
        title: String,
        subtitle: String? = null,
        heroHeightFraction: Float = 0.30f,
        heroMinDp: Int = 212,
        heroMaxDp: Int = 276,
        imeHeroHeightFraction: Float = 0.19f,
        imeHeroMinDp: Int = 152,
        imeHeroMaxDp: Int = 196,
        applyDefaultBackdrop: Boolean = true,
        animatedCards: List<View> = emptyList(),
        onImeVisibilityChanged: ((Boolean) -> Unit)? = null
    ) {
        cachedRootView = rootView
        val isDark = SettingsSupport.isDarkThemeActive(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setupEdgeToEdge(isDarkIcons = !isDark)
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)

        val baseColor = ContextCompat.getColor(this, R.color.prime_base)
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        rootView.setBackgroundColor(baseColor)

        if (applyDefaultBackdrop) {
            applyHeroBackdrop(heroStage, accentColor, isDark, baseColor)
        }

        val toolbarHost = rootView.findViewById<View>(R.id.layoutDetailToolbarHost)
        val toolbarRow = rootView.findViewById<View>(R.id.layoutDetailToolbarRow)
        val tvTitle = rootView.findViewById<TextView>(R.id.tvDetailTitle)
        val tvSubtitle = rootView.findViewById<TextView>(R.id.tvDetailSubtitle)
        val btnBack = rootView.findViewById<MaterialButton>(R.id.btnDetailBack)
        val blurBack = rootView.findViewById<BlurView>(R.id.blurDetailBack)
        val blurToolbar = rootView.findViewById<BlurView>(R.id.blurDetailToolbar)
        val blurAction = rootView.findViewById<BlurView>(R.id.blurDetailAction)
        cachedToolbarBlurViews = listOfNotNull(blurBack, blurToolbar, blurAction)

        tvTitle?.text = title
        if (!subtitle.isNullOrBlank()) {
            tvSubtitle?.text = subtitle
            tvSubtitle?.visibility = View.VISIBLE
        } else {
            tvSubtitle?.visibility = View.GONE
        }

        btnBack?.let { backBtn ->
            backBtn.tag = "do_not_tint"
            backBtn.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
            backBtn.iconTint = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.prime_text_primary))
            backBtn.setOnClickListener { PrimeTransitions.finishWithSwipeBack(this) }
        }

        applyToolbarBlur(blurBack, rootView, isDark, baseColor)
        applyToolbarBlur(blurToolbar, rootView, isDark, baseColor)

        val density = resources.displayMetrics.density
        val mainContainer = heroStage.parent as? ConstraintLayout
        val detailSheet = rootView.findViewById<View>(R.id.layoutDetailSheet)
        val overlapAnchor = rootView.findViewById<View>(R.id.vSheetOverlapAnchor)

        val origOverlayPadL = heroOverlay?.paddingLeft ?: 0
        val origOverlayPadR = heroOverlay?.paddingRight ?: 0

        val initialTopMargin = getFallbackStatusBarHeight() + (8 * density).toInt()
        val marginTarget = toolbarRow ?: blurToolbar
        marginTarget?.let { target ->
            (target.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                lp.topMargin = initialTopMargin
                target.layoutParams = lp
            }
        }

        var latestSafeTop = getFallbackStatusBarHeight()
        var latestTopMargin = initialTopMargin
        var latestBottomInset = 0
        var latestImeVisible = false
        var latestTwoPane: Boolean? = null
        var latestProfile = SettingsAdaptiveHelper.computeWindowProfile(
            activity = this,
            safeTopPx = latestSafeTop,
            safeBottomPx = 0,
            cutoutLeftPx = 0,
            cutoutRightPx = 0,
            imeBottomPx = 0,
            imeVisible = false
        )

        val syncHeroOverlayAndStage = {
            val profile = latestProfile
            val isTwoPane = profile.isTwoPaneDetail && mainContainer != null && detailSheet != null
            val bleedPx = (24 * density).toInt()

            if (heroOverlay != null) {
                val toolbarHeight = marginTarget?.height?.takeIf { it > 0 } ?: (52 * density).toInt()
                val topPad = latestTopMargin + toolbarHeight + (12 * density).toInt()
                val bottomPad = when {
                    isTwoPane -> latestBottomInset + (24 * density).toInt()
                    latestImeVisible -> (24 * density).toInt()
                    else -> (36 * density).toInt()
                }
                val rightPad = if (isTwoPane) origOverlayPadR + bleedPx else origOverlayPadR
                if (heroOverlay.paddingTop != topPad ||
                    heroOverlay.paddingBottom != bottomPad ||
                    heroOverlay.paddingRight != rightPad
                ) {
                    heroOverlay.updatePadding(
                        left = origOverlayPadL,
                        top = topPad,
                        right = rightPad,
                        bottom = bottomPad
                    )
                }
            }

            if (profile.isTwoPaneDetail && mainContainer != null && detailSheet != null) {
                val leftWidthPx = SettingsAdaptiveHelper.computeTwoPaneLeftWidthPx(
                    profile = profile,
                    minDp = 296,
                    maxDp = 420
                )

                val constraintSet = ConstraintSet()
                constraintSet.clone(mainContainer)

                constraintSet.connect(heroStage.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
                constraintSet.clear(heroStage.id, ConstraintSet.END)
                constraintSet.constrainWidth(heroStage.id, leftWidthPx + bleedPx)
                constraintSet.connect(heroStage.id, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
                constraintSet.connect(heroStage.id, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)
                constraintSet.constrainHeight(heroStage.id, ConstraintSet.MATCH_CONSTRAINT)

                if (overlapAnchor != null) {
                    constraintSet.setVisibility(overlapAnchor.id, View.GONE)
                }

                constraintSet.connect(detailSheet.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
                constraintSet.setMargin(detailSheet.id, ConstraintSet.START, leftWidthPx)
                constraintSet.connect(detailSheet.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
                constraintSet.connect(detailSheet.id, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
                constraintSet.connect(detailSheet.id, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)
                constraintSet.constrainWidth(detailSheet.id, ConstraintSet.MATCH_CONSTRAINT)
                constraintSet.constrainHeight(detailSheet.id, ConstraintSet.MATCH_CONSTRAINT)

                constraintSet.applyTo(mainContainer)

                if (latestTwoPane != true) {
                    detailSheet.background = SettingsAdaptiveHelper.createTwoPaneSheetBackground(this, 28f)
                    detailSheet.outlineProvider = ViewOutlineProvider.BACKGROUND
                    detailSheet.clipToOutline = true
                }

                (toolbarHost?.layoutParams as? CoordinatorLayout.LayoutParams)?.let { tlp ->
                    if (tlp.width != leftWidthPx || tlp.gravity != (Gravity.TOP or Gravity.START)) {
                        tlp.width = leftWidthPx
                        tlp.gravity = Gravity.TOP or Gravity.START
                        toolbarHost.layoutParams = tlp
                    }
                }

                scrollView.updatePadding(
                    top = latestSafeTop + (16 * density).toInt(),
                    bottom = latestBottomInset + (28 * density).toInt()
                )
            } else {
                if (mainContainer != null && detailSheet != null && latestTwoPane != false) {
                    val constraintSet = ConstraintSet()
                    constraintSet.clone(mainContainer)

                    constraintSet.connect(heroStage.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
                    constraintSet.connect(heroStage.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
                    constraintSet.constrainWidth(heroStage.id, ConstraintSet.MATCH_CONSTRAINT)
                    constraintSet.connect(heroStage.id, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
                    constraintSet.clear(heroStage.id, ConstraintSet.BOTTOM)

                    if (overlapAnchor != null) {
                        constraintSet.setVisibility(overlapAnchor.id, View.VISIBLE)
                        constraintSet.connect(overlapAnchor.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
                        constraintSet.connect(overlapAnchor.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
                        constraintSet.connect(overlapAnchor.id, ConstraintSet.BOTTOM, heroStage.id, ConstraintSet.BOTTOM)
                        constraintSet.connect(detailSheet.id, ConstraintSet.TOP, overlapAnchor.id, ConstraintSet.TOP)
                    } else {
                        constraintSet.connect(detailSheet.id, ConstraintSet.TOP, heroStage.id, ConstraintSet.BOTTOM)
                    }

                    constraintSet.connect(detailSheet.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
                    constraintSet.setMargin(detailSheet.id, ConstraintSet.START, 0)
                    constraintSet.connect(detailSheet.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
                    constraintSet.connect(detailSheet.id, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)
                    constraintSet.constrainWidth(detailSheet.id, ConstraintSet.MATCH_CONSTRAINT)
                    constraintSet.constrainHeight(detailSheet.id, ConstraintSet.MATCH_CONSTRAINT)

                    constraintSet.applyTo(mainContainer)

                    detailSheet.setBackgroundResource(R.drawable.bg_editor_sheet_top)
                    detailSheet.outlineProvider = ViewOutlineProvider.BACKGROUND
                    detailSheet.clipToOutline = true
                }

                (toolbarHost?.layoutParams as? CoordinatorLayout.LayoutParams)?.let { tlp ->
                    if (tlp.width != ViewGroup.LayoutParams.MATCH_PARENT || tlp.gravity != Gravity.TOP) {
                        tlp.width = ViewGroup.LayoutParams.MATCH_PARENT
                        tlp.gravity = Gravity.TOP
                        toolbarHost.layoutParams = tlp
                    }
                }

                val desiredStageHeight = SettingsAdaptiveHelper.computeSinglePaneHeroHeightPx(
                    profile = profile,
                    heroHeightFraction = heroHeightFraction,
                    heroMinDp = heroMinDp,
                    heroMaxDp = heroMaxDp,
                    imeHeroHeightFraction = imeHeroHeightFraction,
                    imeHeroMinDp = imeHeroMinDp,
                    imeHeroMaxDp = imeHeroMaxDp
                )
                val targetStageHeight = if (heroOverlay != null && !latestImeVisible) {
                    val availableWidth = heroStage.width.takeIf { it > 0 }
                        ?: (rootView.width - rootView.paddingLeft - rootView.paddingRight).takeIf { it > 0 }
                        ?: resources.displayMetrics.widthPixels
                    val widthSpec = View.MeasureSpec.makeMeasureSpec(availableWidth, View.MeasureSpec.EXACTLY)
                    val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                    heroOverlay.measure(widthSpec, heightSpec)
                    maxOf(desiredStageHeight, heroOverlay.measuredHeight)
                } else {
                    desiredStageHeight
                }

                heroStage.layoutParams?.let { lp ->
                    if (lp.height != targetStageHeight) {
                        lp.height = targetStageHeight
                        heroStage.layoutParams = lp
                    }
                }

                scrollView.updatePadding(
                    top = (16 * density).toInt(),
                    bottom = latestBottomInset + (28 * density).toInt()
                )
            }

            latestTwoPane = isTwoPane
            heroOverlay?.post {
                SettingsAdaptiveHelper.fitLinearHeroOverlay(heroOverlay)
            }
        }

        detailSheet?.apply {
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
        }
        scrollView.clipToPadding = false
        scrollView.updatePadding(top = (16 * density).toInt(), bottom = (28 * density).toInt())
        syncHeroOverlayAndStage()

        marginTarget?.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            syncHeroOverlayAndStage()
        }

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val newImeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            val imeChanged = latestImeVisible != newImeVisible
            latestImeVisible = newImeVisible

            rootView.setPadding(cutout.left, 0, cutout.right, 0)

            val safeTop = maxOf(systemBars.top, cutout.top).takeIf { it > 0 } ?: getFallbackStatusBarHeight()
            latestSafeTop = safeTop
            latestTopMargin = safeTop + (8 * density).toInt()
            latestBottomInset = maxOf(systemBars.bottom, navBars.bottom, cutout.bottom, ime.bottom)

            latestProfile = SettingsAdaptiveHelper.computeWindowProfile(
                activity = this,
                safeTopPx = safeTop,
                safeBottomPx = maxOf(systemBars.bottom, navBars.bottom, cutout.bottom),
                cutoutLeftPx = cutout.left,
                cutoutRightPx = cutout.right,
                imeBottomPx = ime.bottom,
                imeVisible = newImeVisible
            )

            marginTarget?.let { target ->
                (target.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                    if (lp.topMargin != latestTopMargin) {
                        lp.topMargin = latestTopMargin
                        target.layoutParams = lp
                    }
                }
            }

            if (imeChanged) {
                onImeVisibilityChanged?.invoke(newImeVisible)
            }
            syncHeroOverlayAndStage()
            insets
        }
        if (rootView.isAttachedToWindow) {
            ViewCompat.requestApplyInsets(rootView)
        } else {
            rootView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    v.removeOnAttachStateChangeListener(this)
                    ViewCompat.requestApplyInsets(v)
                }

                override fun onViewDetachedFromWindow(v: View) = Unit
            })
        }

        rootView.post {
            syncHeroOverlayAndStage()
            PrimeTransitions.protectHorizontalScrollViews(rootView, null)
        }

        if (animatedCards.isNotEmpty()) {
            SettingsSupport.animateStaggeredEntrance(this, animatedCards)
        }
    }

    protected fun applyHeroBackdrop(
        heroStage: View,
        accentColor: Int = ColorAccentManager.getCurrentAccentColor(this),
        isDark: Boolean = SettingsSupport.isDarkThemeActive(this),
        baseColor: Int = ContextCompat.getColor(this, R.color.prime_base)
    ) {
        val ratio = if (isDark) 0.16f else 0.09f
        heroStage.setBackgroundColor(ColorUtils.blendARGB(baseColor, accentColor, ratio))
    }

    private fun applyToolbarBlur(blurView: BlurView?, rootView: ViewGroup, isDark: Boolean, baseColor: Int) {
        blurView ?: return
        val overlayColor = if (isDark) {
            "#730F172A".toColorInt()
        } else {
            "#99FFFFFF".toColorInt()
        }
        val frameClear = window.decorView.background ?: baseColor.toDrawable()
        blurView.setupBlur(
            rootView = rootView,
            blurRadius = 20f,
            tintColor = overlayColor,
            frameClearDrawable = frameClear
        )
    }

    protected fun configureDetailAction(
        rootView: ViewGroup,
        @DrawableRes iconRes: Int,
        contentDescription: String,
        onClick: () -> Unit
    ) {
        val blurAction = rootView.findViewById<BlurView>(R.id.blurDetailAction)
        val btnAction = rootView.findViewById<MaterialButton>(R.id.btnDetailAction) ?: return
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val baseColor = ContextCompat.getColor(this, R.color.prime_base)
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)

        blurAction?.visibility = View.VISIBLE
        applyToolbarBlur(blurAction, rootView, isDark, baseColor)

        btnAction.tag = "do_not_tint"
        btnAction.visibility = View.VISIBLE
        btnAction.contentDescription = contentDescription
        btnAction.setIconResource(iconRes)
        btnAction.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
        btnAction.iconTint = ColorStateList.valueOf(accentColor)
        btnAction.setOnClickListener { onClick() }
    }

    protected fun updateDetailSubtitle(rootView: ViewGroup, subtitle: String?) {
        val tvSubtitle = rootView.findViewById<TextView>(R.id.tvDetailSubtitle) ?: return
        if (!subtitle.isNullOrBlank()) {
            tvSubtitle.text = subtitle
            tvSubtitle.visibility = View.VISIBLE
        } else {
            tvSubtitle.visibility = View.GONE
        }
    }

    private fun getFallbackStatusBarHeight(): Int {
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else (32 * resources.displayMetrics.density).toInt()
    }

    override fun finish() {
        LavaBackgroundState.onTransitionStart()
        super.finish()
        PrimeTransitions.applyCloseTransition(this)
    }
}
