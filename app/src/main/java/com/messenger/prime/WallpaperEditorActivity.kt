package com.messenger.prime

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.transition.Fade
import android.transition.TransitionManager
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.toColorInt
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.messenger.prime.databinding.ActivityWallpaperEditorBinding
import com.messenger.prime.databinding.DialogColorPickerBinding
import com.messenger.prime.shapes.M3EShapes
import eightbitlab.com.blurview.BlurView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

class WallpaperEditorActivity : androidx.appcompat.app.AppCompatActivity() {

    private lateinit var binding: ActivityWallpaperEditorBinding
    private var sheetBehavior: BottomSheetBehavior<View>? = null

    private var targetContactKey: String? = null
    private var targetContactName: String? = null
    private var editingWallpaperId: String? = null

    private var selectedMode = "PATTERN" // "PATTERN", "MATERIAL", "IMAGE"
    private var selectedPatternType = "emojis"
    private var selectedOrientation = "grid" // "grid", "staggered", "spiral"
    private var selectedColor = "#151D2A"
    private var selectedColorEnd: String? = null
    private var isGradientEnabled = false
    private var selectedAnimation = "float" // "none", "float", "pulse", "rotate"
    private var selectedImageLocalPath: String? = null

    private var patternScale = 1.0f
    private var patternOpacity = 0.65f
    private var materialScale = 1.0f
    private var materialOpacity = 1.0f

    private var photoScale = 1.0f
    private var photoDx = 0f
    private var photoDy = 0f
    private var photoRotation = 0f
    private var photoDimOpacity = 0.2f
    private var loadedBitmap: Bitmap? = null
    private var isSyncingSliders = false
    private var activePhotoPickerSheet: PhotoPickerBottomSheet? = null

    private var isFullPreviewMode = false
    private var isTwoPaneActive = false
    private var lastAppliedStatusBarLight: Boolean? = null
    private var latestSafeTopPx = 0
    private var latestSafeBottomPx = 0
    private var latestSheetSlideOffset = 0.5f

    private val galleryPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            activePhotoPickerSheet?.refreshMedia()
        }

    private data class PatternChoice(
        val type: String,
        val label: String,
        val emojis: String
    )

    private val patternChoices = listOf(
        PatternChoice("emojis", "Смайлы", "😎 ⭐ 🌸 🔷"),
        PatternChoice("stars", "Звёзды", "⭐ ✨ 🌟 💫"),
        PatternChoice("hearts", "Сердечки", "❤️ 💖 💙 💜"),
        PatternChoice("cats", "Зверята", "🐱 🐶 🦊 🐼"),
        PatternChoice("space", "Космос", "🚀 🛸 👾 🎮"),
        PatternChoice("food", "Еда", "🍕 🍔 🍦 ☕"),
        PatternChoice("party", "Праздник", "🎉 🎈 🎁 🎨"),
        PatternChoice("flowers", "Цветы", "🌸 🌺 🌻 🌼")
    )

    private data class MaterialStyleChoice(
        val type: String,
        val label: String
    )

    private val materialStyleChoices = listOf(
        MaterialStyleChoice("material_all", "Вселенная"),
        MaterialStyleChoice("material_geo", "Геометрия"),
        MaterialStyleChoice("material_stars", "Звёзды и космос"),
        MaterialStyleChoice("material_waves", "Волны и овалы")
    )

    private data class ColorChoice(
        val hex: String,
        val label: String
    )

    private val colorChoices = listOf(
        ColorChoice("#151D2A", "По теме"),
        ColorChoice("#F1F5F9", "Светлый"),
        ColorChoice("#E0F2FE", "Небесный"),
        ColorChoice("#DCFCE7", "Мятный"),
        ColorChoice("#EDE9FE", "Лаванда"),
        ColorChoice("#FEF3C7", "Песок"),
        ColorChoice("#0F172A", "Полночь"),
        ColorChoice("#090D16", "Обсидиан"),
        ColorChoice("#0C2438", "Глубина"),
        ColorChoice("#1E1B2E", "Сумерки"),
        ColorChoice("#062C22", "Изумруд"),
        ColorChoice("#261C14", "Эспрессо")
    )

    private data class AnimationChoice(
        val key: String,
        val label: String
    )

    private val animationChoices = listOf(
        AnimationChoice("none", "Без анимации"),
        AnimationChoice("float", "Парение"),
        AnimationChoice("pulse", "Пульсация"),
        AnimationChoice("rotate", "Вращение")
    )

    private val pickMediaLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            if (uri != null) {
                saveImageFromUri(uri)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)

        val isDark = SettingsSupport.isDarkThemeActive(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setupEdgeToEdge(isDarkIcons = !isDark)

        binding = ActivityWallpaperEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        targetContactKey = intent.getStringExtra(WallpaperManager.EXTRA_CONTACT_KEY)
        targetContactName = intent.getStringExtra(WallpaperManager.EXTRA_CONTACT_NAME)
        val requestedEditId = intent.getStringExtra(WallpaperManager.EXTRA_WALLPAPER_ID)

        if (!targetContactName.isNullOrBlank()) {
            binding.tvHeaderSubtitle.text = "Чат: $targetContactName"
        } else {
            binding.tvHeaderSubtitle.text = "Общие обои"
        }

        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val accentTint = ColorStateList.valueOf(accentColor)

        setupBlurViews()
        setupM3EChrome(accentColor, accentTint, isDark)
        setupExactChatPreviewChrome(accentColor, isDark)
        setupBottomSheet()
        setupInsetsAndAdaptiveStage()
        setupListeners()
        setupPhotoTouchGestures()
        setupChipsAndSwatches()
        restoreEditingWallpaperIfNeeded(requestedEditId)
        syncSlidersFromState()
        updatePreviewUI(animateTransition = false, updateChromeSelection = true)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isFullPreviewMode) {
                    setFullPreviewMode(false)
                } else {
                    PrimeTransitions.finishWithSwipeBack(this@WallpaperEditorActivity)
                }
            }
        })

        SettingsSupport.animateStaggeredEntrance(
            this,
            listOf(
                binding.cardModeSelector,
                binding.cardEmojiControls,
                binding.cardColorControls,
                binding.cardAnimationControls,
                binding.cardWallpaperName
            )
        )

        binding.rootContainer.post {
            PrimeTransitions.protectHorizontalScrollViews(binding.rootContainer)
            repositionPreviewMessages()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        ViewCompat.requestApplyInsets(binding.rootContainer)
    }

    override fun onResume() {
        super.onResume()
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        setAllBlursAutoUpdate(true)
    }

    override fun onPause() {
        setAllBlursAutoUpdate(false)
        super.onPause()
    }

    private fun setAllBlursAutoUpdate(enabled: Boolean) {
        setBlurAutoUpdateSafe(binding.blurEditorBack, enabled)
        setBlurAutoUpdateSafe(binding.blurEditorTitle, enabled)
        setBlurAutoUpdateSafe(binding.blurEditorPreview, enabled)
        setBlurAutoUpdateSafe(binding.blurEditorSave, enabled)
        setBlurAutoUpdateSafe(binding.blurExitFullPreview, enabled)
        setBlurAutoUpdateSafe(binding.blurPreviewChatBack, enabled)
        setBlurAutoUpdateSafe(binding.blurPreviewChatInfo, enabled)
        setBlurAutoUpdateSafe(binding.blurPreviewInputAttach, enabled)
        setBlurAutoUpdateSafe(binding.blurPreviewInputEt, enabled)
        setBlurAutoUpdateSafe(binding.blurPreviewInputSend, enabled)
    }

    private fun setupBlurViews() {
        val baseColor = ContextCompat.getColor(this, R.color.prime_base)
        val overlayColor = getDefaultBlurOverlayColor(this)
        val frameClear = window.decorView.background ?: baseColor.toDrawable()

        val editorBlurs = listOf(
            binding.blurEditorBack,
            binding.blurEditorTitle,
            binding.blurEditorPreview,
            binding.blurEditorSave,
            binding.blurExitFullPreview
        )
        for (bv in editorBlurs) {
            bv.setupBlur(
                rootView = binding.layoutPreviewStage,
                blurRadius = 20f,
                tintColor = overlayColor,
                frameClearDrawable = frameClear
            )
            bv.clipToOutline = true
        }

        val chatPreviewBlurs = listOf(
            binding.blurPreviewChatBack,
            binding.blurPreviewChatInfo,
            binding.blurPreviewInputAttach,
            binding.blurPreviewInputEt,
            binding.blurPreviewInputSend
        )
        for (bv in chatPreviewBlurs) {
            bv.setupBlur(
                rootView = binding.layoutPreviewStage,
                blurRadius = 18f,
                tintColor = overlayColor,
                frameClearDrawable = frameClear
            )
            applyBlurIntensity(bv, 18f)
        }
    }

    private fun setupM3EChrome(accentColor: Int, accentTint: ColorStateList, isDark: Boolean) {
        val textPrimary = ContextCompat.getColor(this, R.color.prime_text_primary)
        val inactiveTrack = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, 56))
        val haloTint = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, 28))

        binding.btnBack.tag = "do_not_tint"
        binding.btnBack.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
        binding.btnBack.iconTint = ColorStateList.valueOf(textPrimary)

        binding.btnTogglePreview.tag = "do_not_tint"
        binding.btnTogglePreview.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
        binding.btnTogglePreview.iconTint = ColorStateList.valueOf(textPrimary)

        binding.btnSave.tag = "do_not_tint"
        binding.btnSave.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
        binding.btnSave.iconTint = accentTint

        binding.btnExitFullPreview.tag = "do_not_tint"
        binding.btnExitFullPreview.iconTint = accentTint

        binding.btnPickGallery.backgroundTintList = accentTint

        val sliders = listOf(
            binding.sliderPatternScale,
            binding.sliderPatternOpacity,
            binding.sliderMaterialScale,
            binding.sliderMaterialOpacity,
            binding.sliderPhotoZoom,
            binding.sliderPhotoRotation,
            binding.sliderPhotoDim
        )
        for (slider in sliders) {
            slider.thumbTintList = accentTint
            slider.trackActiveTintList = accentTint
            slider.trackInactiveTintList = inactiveTrack
            slider.haloTintList = haloTint
        }

        binding.switchBgGradient.thumbTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(Color.WHITE, ContextCompat.getColor(this, R.color.prime_text_secondary))
        )
        binding.switchBgGradient.trackTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(accentColor, ContextCompat.getColor(this, R.color.prime_search_bg))
        )

        SettingsSupport.applyM3EBadgeIcon(binding.ivIconEmojiSection, accentColor, M3EShapes.cookie6Sided, isDark)
        SettingsSupport.applyM3EBadgeIcon(binding.ivIconMaterialSection, accentColor, M3EShapes.gem, isDark)
        SettingsSupport.applyM3EBadgeIcon(binding.ivIconColorSection, accentColor, M3EShapes.sunny, isDark)
        SettingsSupport.applyM3EBadgeIcon(binding.ivIconAnimationSection, accentColor, M3EShapes.clover4Leaf, isDark)
        SettingsSupport.applyM3EBadgeIcon(binding.ivIconPhotoSection, accentColor, M3EShapes.cookie4Sided, isDark)
        SettingsSupport.applyM3EBadgeIcon(binding.ivIconNameSection, accentColor, M3EShapes.pentagon, isDark)

        binding.tvTitleEmojiSection.setTextColor(accentColor)
        binding.tvTitleMaterialSection.setTextColor(accentColor)
        binding.tvTitleColorSection.setTextColor(accentColor)
        binding.tvTitleAnimationSection.setTextColor(accentColor)
        binding.tvTitlePhotoSection.setTextColor(accentColor)
        binding.tvTitleNameSection.setTextColor(accentColor)
    }

    private fun setupExactChatPreviewChrome(accentColor: Int, isDark: Boolean) {
        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val density = resources.displayMetrics.density
        val headerStyle = sp.getString("settings_chat_header_style", "block") ?: "block"
        val isNoBlock = headerStyle == "no_block"
        val m3eChatShapes = sp.getBoolean("m3e_shapes_chat_enabled", true)
        val topRadiusPx = sp.getInt("settings_top_bar_radius_dp", 24) * density
        val bottomRadiusPx = sp.getInt("settings_bottom_bar_radius_dp", 24) * density

        binding.vPreviewTopGradient.background = null
        binding.vPreviewTopGradient.visibility = View.GONE
        binding.vPreviewBottomGradient.background = null
        binding.vPreviewBottomGradient.visibility = View.GONE

        // Bubbles matching ChatAdapter + ColorAccentManager
        binding.bubblePreviewIncoming.background = ColorAccentManager.createIncomingBubbleDrawable(this)
        binding.bubblePreviewIncoming.backgroundTintList = null
        binding.tvPreviewIncomingText.setTextColor(ContextCompat.getColor(this, R.color.chat_bubble_incoming_text))
        binding.tvPreviewIncomingTime.setTextColor(ContextCompat.getColor(this, R.color.chat_bubble_incoming_time))

        val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
        val onAccentSecondary = ColorUtils.setAlphaComponent(onAccent, 204)
        binding.bubblePreviewOutgoing.background = ColorAccentManager.createOutgoingBubbleDrawable(this)
        binding.bubblePreviewOutgoing.backgroundTintList = null
        binding.tvPreviewOutgoingText.setTextColor(onAccent)
        binding.tvPreviewOutgoingTime.setTextColor(onAccentSecondary)
        binding.ivPreviewOutgoingStatus.imageTintList = ColorStateList.valueOf(onAccentSecondary)

        // Contact name & avatar in chat header preview
        val displayChatName = targetContactName?.takeIf { it.isNotBlank() } ?: "Собеседник"
        binding.tvPreviewChatName.text = displayChatName
        val avatarSizePx = (40 * density).toInt()
        val avatarRadiusPx = getAvatarCornerRadiusPx(this, avatarSizePx).toFloat()
        binding.ivPreviewChatAvatar.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: android.graphics.Outline) {
                if (view.width > 0 && view.height > 0) {
                    outline.setRoundRect(0, 0, view.width, view.height, avatarRadiusPx)
                }
            }
        }
        binding.ivPreviewChatAvatar.clipToOutline = true
        val avatarUri = if (!targetContactKey.isNullOrBlank()) {
            AvatarManager.getContactAvatarUriOrFile(this, targetContactKey, targetContactName, null)
        } else null
        if (!avatarUri.isNullOrBlank()) {
            loadAvatarIntoView(this, avatarUri, binding.ivPreviewChatAvatar, displayChatName)
        } else {
            binding.ivPreviewChatAvatar.setImageResource(R.drawable.ic_person)
            binding.ivPreviewChatAvatar.imageTintList = ColorStateList.valueOf(accentColor)
            binding.ivPreviewChatAvatar.setBackgroundColor(ColorUtils.setAlphaComponent(accentColor, if (isDark) 38 else 22))
        }

        // Chat header islands style
        val overlayColor = getDefaultBlurOverlayColor(this)
        listOf(binding.blurPreviewChatBack, binding.blurPreviewChatInfo).forEach { island ->
            if (isNoBlock) {
                island.setBlurEnabled(false)
                island.setOverlayColor(Color.TRANSPARENT)
                island.background = null
                island.clipToOutline = false
            } else if (m3eChatShapes && island === binding.blurPreviewChatBack && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                island.setBlurEnabled(true)
                island.setOverlayColor(overlayColor)
                island.setBackgroundResource(R.drawable.bg_floating_island)
                island.applyM3EShape(M3EShapes.flower)
            } else {
                island.setBlurEnabled(true)
                island.setOverlayColor(overlayColor)
                island.setBackgroundResource(R.drawable.bg_floating_island)
                island.clipToOutline = true
                island.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: android.graphics.Outline) {
                        if (view.width > 0 && view.height > 0) {
                            outline.setRoundRect(0, 0, view.width, view.height, topRadiusPx)
                        }
                    }
                }
                island.invalidateOutline()
            }
        }

        // Chat bottom input bar islands style
        binding.ivPreviewInputAttach.setImageResource(ColorAccentManager.getAttachIconRes(this))
        binding.ivPreviewInputAttach.imageTintList = ColorStateList.valueOf(accentColor)
        binding.ivPreviewInputEmoji.imageTintList = ColorStateList.valueOf(accentColor)
        binding.ivPreviewInputMic.setImageResource(ColorAccentManager.getMicIconRes(this))
        binding.ivPreviewInputMic.imageTintList = ColorStateList.valueOf(accentColor)

        listOf(binding.blurPreviewInputAttach, binding.blurPreviewInputEt, binding.blurPreviewInputSend).forEach { bv ->
            if (m3eChatShapes && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (bv === binding.blurPreviewInputAttach) {
                    bv.applyM3EShape(M3EShapes.cookie6Sided)
                    return@forEach
                } else if (bv === binding.blurPreviewInputSend) {
                    bv.applyM3EShape(M3EShapes.verySunny)
                    return@forEach
                }
            }
            bv.clipToOutline = true
            bv.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    if (view.width > 0 && view.height > 0) {
                        outline.setRoundRect(0, 0, view.width, view.height, bottomRadiusPx)
                    }
                }
            }
            bv.invalidateOutline()
        }
    }

    private fun setupBottomSheet() {
        val behavior = BottomSheetBehavior.from(binding.layoutEditorSheet as View)
        sheetBehavior = behavior
        behavior.isFitToContents = false
        behavior.halfExpandedRatio = 0.46f
        behavior.isHideable = false
        behavior.state = BottomSheetBehavior.STATE_HALF_EXPANDED

        behavior.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
            override fun onStateChanged(bottomSheet: View, newState: Int) {
                repositionPreviewMessages()
            }

            override fun onSlide(bottomSheet: View, slideOffset: Float) {
                latestSheetSlideOffset = slideOffset
                repositionPreviewMessages()
            }
        })
    }

    private fun setupInsetsAndAdaptiveStage() {
        val density = resources.displayMetrics.density
        val initialTopMargin = getFallbackStatusBarHeight() + (8 * density).toInt()
        (binding.layoutEditorToolbarRow.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
            lp.topMargin = initialTopMargin
            binding.layoutEditorToolbarRow.layoutParams = lp
        }

        var latestSafeTop = getFallbackStatusBarHeight()
        var latestTopMargin = initialTopMargin
        var latestBottomInset = 0
        var latestProfile = SettingsAdaptiveHelper.computeWindowProfile(
            activity = this,
            safeTopPx = latestSafeTop,
            safeBottomPx = 0,
            cutoutLeftPx = 0,
            cutoutRightPx = 0,
            imeBottomPx = 0,
            imeVisible = false
        )

        val syncAdaptiveLayout = {
            val profile = latestProfile
            val twoPane = profile.isTwoPaneDetail
            isTwoPaneActive = twoPane

            val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
            val isNoBlock = (sp.getString("settings_chat_header_style", "block") ?: "block") == "no_block"
            val topGradHeight = latestSafeTop + ((if (isNoBlock) 96 else 52) * density).toInt()
            val bottomGradHeight = latestBottomInset + (72 * density).toInt()

            binding.vPreviewTopGradient.layoutParams?.let { lp ->
                if (lp.height != topGradHeight) {
                    lp.height = topGradHeight
                    binding.vPreviewTopGradient.layoutParams = lp
                }
            }
            binding.vPreviewBottomGradient.layoutParams?.let { lp ->
                if (lp.height != bottomGradHeight) {
                    lp.height = bottomGradHeight
                    binding.vPreviewBottomGradient.layoutParams = lp
                }
            }

            (binding.layoutPreviewChatHeader.layoutParams as? ViewGroup.MarginLayoutParams)?.let { hlp ->
                if (hlp.topMargin != latestTopMargin) {
                    hlp.topMargin = latestTopMargin
                    binding.layoutPreviewChatHeader.layoutParams = hlp
                }
            }
            val inputBottomMargin = latestBottomInset + (16 * density).toInt()
            (binding.layoutPreviewInputContainer.layoutParams as? ViewGroup.MarginLayoutParams)?.let { ilp ->
                if (ilp.bottomMargin != inputBottomMargin) {
                    ilp.bottomMargin = inputBottomMargin
                    binding.layoutPreviewInputContainer.layoutParams = ilp
                }
            }
            val exitPillBottomMargin = latestBottomInset + (84 * density).toInt()
            (binding.blurExitFullPreview.layoutParams as? CoordinatorLayout.LayoutParams)?.let { elp ->
                if (elp.bottomMargin != exitPillBottomMargin) {
                    elp.bottomMargin = exitPillBottomMargin
                    binding.blurExitFullPreview.layoutParams = elp
                }
            }

            val stageLp = binding.layoutPreviewStage.layoutParams as? CoordinatorLayout.LayoutParams
            val sheetLp = binding.layoutEditorSheet.layoutParams as? CoordinatorLayout.LayoutParams
            val toolbarLp = binding.layoutEditorToolbarHost.layoutParams as? CoordinatorLayout.LayoutParams

            if (twoPane && !isFullPreviewMode) {
                val leftWidthPx = SettingsAdaptiveHelper.computeTwoPaneLeftWidthPx(
                    profile = profile,
                    minDp = 312,
                    maxDp = 436
                )
                if (stageLp != null && (stageLp.width != leftWidthPx || stageLp.height != ViewGroup.LayoutParams.MATCH_PARENT)) {
                    stageLp.width = leftWidthPx
                    stageLp.height = ViewGroup.LayoutParams.MATCH_PARENT
                    stageLp.gravity = Gravity.START or Gravity.TOP
                    binding.layoutPreviewStage.layoutParams = stageLp
                }
                if (sheetLp != null) {
                    sheetBehavior?.isDraggable = false
                    sheetBehavior?.state = BottomSheetBehavior.STATE_EXPANDED
                    sheetLp.width = ViewGroup.LayoutParams.MATCH_PARENT
                    sheetLp.height = ViewGroup.LayoutParams.MATCH_PARENT
                    sheetLp.marginStart = leftWidthPx
                    binding.layoutEditorSheet.layoutParams = sheetLp
                }
                binding.layoutEditorSheet.background = SettingsAdaptiveHelper.createTwoPaneSheetBackground(this, 28f)
                binding.layoutEditorSheet.outlineProvider = ViewOutlineProvider.BACKGROUND
                binding.layoutEditorSheet.clipToOutline = true
                binding.vSheetDragHandle.visibility = View.GONE
                binding.layoutSheetHeader.updatePadding(top = latestSafeTop + (12 * density).toInt())
                binding.nestedScrollView.updatePadding(bottom = latestBottomInset + (28 * density).toInt())

                if (toolbarLp != null && (toolbarLp.width != leftWidthPx || toolbarLp.gravity != (Gravity.TOP or Gravity.START))) {
                    toolbarLp.width = leftWidthPx
                    toolbarLp.gravity = Gravity.TOP or Gravity.START
                    binding.layoutEditorToolbarHost.layoutParams = toolbarLp
                }
            } else {
                if (stageLp != null && (stageLp.width != ViewGroup.LayoutParams.MATCH_PARENT || stageLp.height != ViewGroup.LayoutParams.MATCH_PARENT)) {
                    stageLp.width = ViewGroup.LayoutParams.MATCH_PARENT
                    stageLp.height = ViewGroup.LayoutParams.MATCH_PARENT
                    stageLp.gravity = Gravity.TOP or Gravity.START
                    binding.layoutPreviewStage.layoutParams = stageLp
                }
                if (sheetLp != null) {
                    sheetLp.width = ViewGroup.LayoutParams.MATCH_PARENT
                    sheetLp.height = ViewGroup.LayoutParams.MATCH_PARENT
                    sheetLp.marginStart = 0
                    binding.layoutEditorSheet.layoutParams = sheetLp
                }
                binding.layoutEditorSheet.setBackgroundResource(R.drawable.bg_editor_sheet_top)
                binding.layoutEditorSheet.outlineProvider = ViewOutlineProvider.BACKGROUND
                binding.layoutEditorSheet.clipToOutline = true
                binding.vSheetDragHandle.visibility = View.VISIBLE
                binding.layoutSheetHeader.updatePadding(top = (8 * density).toInt())

                val toolbarH = binding.layoutEditorToolbarRow.height.takeIf { it > 0 } ?: (52 * density).toInt()
                sheetBehavior?.let { beh ->
                    beh.isDraggable = !isFullPreviewMode
                    beh.expandedOffset = latestTopMargin + toolbarH + (12 * density).toInt()
                    beh.peekHeight = (80 * density).toInt() + latestSafeBottomPx
                    if (profile.imeVisible && beh.state != BottomSheetBehavior.STATE_EXPANDED && !isFullPreviewMode) {
                        beh.state = BottomSheetBehavior.STATE_EXPANDED
                    }
                }
                binding.nestedScrollView.updatePadding(bottom = latestBottomInset + (28 * density).toInt())

                if (toolbarLp != null && (toolbarLp.width != ViewGroup.LayoutParams.MATCH_PARENT || toolbarLp.gravity != Gravity.TOP)) {
                    toolbarLp.width = ViewGroup.LayoutParams.MATCH_PARENT
                    toolbarLp.gravity = Gravity.TOP
                    binding.layoutEditorToolbarHost.layoutParams = toolbarLp
                }
            }

            repositionPreviewMessages()
        }

        binding.layoutEditorToolbarRow.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            syncAdaptiveLayout()
        }
        binding.layoutEditorSheet.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            repositionPreviewMessages()
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())

            binding.rootContainer.setPadding(cutout.left, 0, cutout.right, 0)

            val safeTop = maxOf(systemBars.top, cutout.top).takeIf { it > 0 } ?: getFallbackStatusBarHeight()
            latestSafeTop = safeTop
            latestSafeTopPx = safeTop
            latestTopMargin = safeTop + (8 * density).toInt()
            latestBottomInset = maxOf(systemBars.bottom, cutout.bottom, ime.bottom)
            latestSafeBottomPx = maxOf(systemBars.bottom, cutout.bottom)

            (binding.layoutEditorToolbarRow.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                if (lp.topMargin != latestTopMargin) {
                    lp.topMargin = latestTopMargin
                    binding.layoutEditorToolbarRow.layoutParams = lp
                }
            }

            latestProfile = SettingsAdaptiveHelper.computeWindowProfile(
                activity = this,
                safeTopPx = safeTop,
                safeBottomPx = systemBars.bottom,
                cutoutLeftPx = cutout.left,
                cutoutRightPx = cutout.right,
                imeBottomPx = ime.bottom,
                imeVisible = imeVisible
            )
            syncAdaptiveLayout()
            insets
        }
        ViewCompat.requestApplyInsets(binding.rootContainer)
    }

    private fun repositionPreviewMessages() {
        val stageH = binding.layoutPreviewStage.height
        val msgs = binding.layoutPreviewMessages
        val msgH = msgs.height
        if (stageH <= 0 || msgH <= 0) return

        val density = resources.displayMetrics.density
        val headerBottom = binding.layoutPreviewChatHeader.bottom.takeIf { it > 0 }
            ?: (latestSafeTopPx + (64 * density).toInt())

        if (isTwoPaneActive || isFullPreviewMode) {
            // In two-pane or full preview, messages sit naturally above the bottom input bar
            msgs.translationY = 0f
            binding.layoutPreviewInputContainer.alpha = 1f
            binding.layoutPreviewInputContainer.visibility = View.VISIBLE
            return
        }

        val sheetTop = binding.layoutEditorSheet.top
        val peekTop = stageH - (sheetBehavior?.peekHeight ?: (80 * density).toInt())
        val effectiveSheetTop = if (sheetTop > 0) sheetTop else (stageH * 0.54f).toInt()

        // Fade in the bottom input bar smoothly when the sheet is dragged near collapsed state
        val inputTop = binding.layoutPreviewInputContainer.top.takeIf { it > 0 } ?: (stageH - (80 * density).toInt())
        val revealProgress = ((effectiveSheetTop - inputTop) / (64f * density)).coerceIn(0f, 1f)
        binding.layoutPreviewInputContainer.visibility = View.VISIBLE
        binding.layoutPreviewInputContainer.alpha = revealProgress

        val availableBottom = minOf(effectiveSheetTop, inputTop) - (12 * density).toInt()
        val availableTop = headerBottom + (8 * density).toInt()
        val desiredTop = if (availableBottom - availableTop >= msgH) {
            availableTop + ((availableBottom - availableTop - msgH) * 0.48f)
        } else {
            availableTop.toFloat()
        }
        val currentTop = msgs.top.toFloat()
        val targetTranslationY = desiredTop - currentTop
        if (kotlin.math.abs(msgs.translationY - targetTranslationY) > 0.5f) {
            msgs.translationY = targetTranslationY
        }

        // Keep messages subtly visible unless completely covered by expanded sheet
        val sheetCoverage = ((availableTop + msgH * 0.5f) - effectiveSheetTop) / (48f * density)
        msgs.alpha = (1f - sheetCoverage.coerceIn(0f, 1f))
        if (peekTop < 0) msgs.alpha = 1f
    }

    private fun setFullPreviewMode(enabled: Boolean) {
        if (isFullPreviewMode == enabled) return
        isFullPreviewMode = enabled

        val interpolator = FastOutSlowInInterpolator()
        val animDur = if (PrimeTransitions.areAnimationsDisabled(this)) 0L else 220L

        if (enabled) {
            binding.layoutEditorToolbarHost.animate().cancel()
            binding.layoutEditorToolbarHost.animate()
                .alpha(0f)
                .setDuration(animDur)
                .setInterpolator(interpolator)
                .withEndAction {
                    binding.layoutEditorToolbarHost.visibility = View.GONE
                }
                .start()

            binding.layoutPreviewChatHeader.visibility = View.VISIBLE
            binding.layoutPreviewChatHeader.animate().cancel()
            binding.layoutPreviewChatHeader.animate()
                .alpha(1f)
                .setDuration(animDur)
                .setInterpolator(interpolator)
                .start()

            binding.blurExitFullPreview.visibility = View.VISIBLE
            binding.blurExitFullPreview.alpha = 0f
            binding.blurExitFullPreview.animate().cancel()
            binding.blurExitFullPreview.animate()
                .alpha(1f)
                .setDuration(animDur)
                .setInterpolator(interpolator)
                .start()

            if (!isTwoPaneActive) {
                sheetBehavior?.isDraggable = false
                binding.layoutEditorSheet.animate().cancel()
                binding.layoutEditorSheet.animate()
                    .translationY(binding.layoutEditorSheet.height.toFloat().coerceAtLeast(1200f))
                    .setDuration(animDur)
                    .setInterpolator(interpolator)
                    .withEndAction {
                        binding.layoutEditorSheet.visibility = View.GONE
                        repositionPreviewMessages()
                    }
                    .start()
            } else {
                ViewCompat.requestApplyInsets(binding.rootContainer)
                binding.layoutEditorSheet.animate().cancel()
                binding.layoutEditorSheet.animate()
                    .alpha(0f)
                    .setDuration(animDur)
                    .setInterpolator(interpolator)
                    .withEndAction {
                        binding.layoutEditorSheet.visibility = View.GONE
                    }
                    .start()
            }
        } else {
            binding.layoutEditorToolbarHost.visibility = View.VISIBLE
            binding.layoutEditorToolbarHost.animate().cancel()
            binding.layoutEditorToolbarHost.animate()
                .alpha(1f)
                .setDuration(animDur)
                .setInterpolator(interpolator)
                .start()

            binding.layoutPreviewChatHeader.animate().cancel()
            binding.layoutPreviewChatHeader.animate()
                .alpha(0f)
                .setDuration(animDur)
                .setInterpolator(interpolator)
                .withEndAction {
                    binding.layoutPreviewChatHeader.visibility = View.INVISIBLE
                }
                .start()

            binding.blurExitFullPreview.animate().cancel()
            binding.blurExitFullPreview.animate()
                .alpha(0f)
                .setDuration(animDur)
                .setInterpolator(interpolator)
                .withEndAction {
                    binding.blurExitFullPreview.visibility = View.GONE
                }
                .start()

            binding.layoutEditorSheet.visibility = View.VISIBLE
            if (!isTwoPaneActive) {
                sheetBehavior?.isDraggable = true
                binding.layoutEditorSheet.animate().cancel()
                binding.layoutEditorSheet.animate()
                    .translationY(0f)
                    .setDuration(animDur)
                    .setInterpolator(interpolator)
                    .withEndAction {
                        repositionPreviewMessages()
                    }
                    .start()
            } else {
                binding.layoutEditorSheet.alpha = 0f
                binding.layoutEditorSheet.animate().cancel()
                binding.layoutEditorSheet.animate()
                    .alpha(1f)
                    .setDuration(animDur)
                    .setInterpolator(interpolator)
                    .start()
                ViewCompat.requestApplyInsets(binding.rootContainer)
            }
        }
        repositionPreviewMessages()
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener {
            PrimeTransitions.finishWithSwipeBack(this)
        }

        binding.btnTogglePreview.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            setFullPreviewMode(true)
        }

        binding.btnExitFullPreview.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            setFullPreviewMode(false)
        }

        binding.btnSave.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            saveAndFinish()
        }

        binding.btnPickGallery.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            showWallpaperPhotoPicker()
        }

        binding.btnRotate90.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            photoRotation = (photoRotation + 90f) % 360f
            isSyncingSliders = true
            try {
                binding.sliderPhotoRotation.value = photoRotation
            } finally {
                isSyncingSliders = false
            }
            clampCurrentPhotoOffsets()
            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
        }

        binding.btnResetPhotoTransform.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            photoScale = 1.0f
            photoRotation = 0f
            photoDx = 0f
            photoDy = 0f
            photoDimOpacity = 0.2f

            isSyncingSliders = true
            try {
                binding.sliderPhotoZoom.value = 1.0f
                binding.sliderPhotoRotation.value = 0f
                binding.sliderPhotoDim.value = 0.2f
            } finally {
                isSyncingSliders = false
            }

            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
        }

        binding.btnClearEmojis.setOnClickListener {
            binding.etCustomEmojis.setText("")
        }

        binding.btnClearName.setOnClickListener {
            binding.etWallpaperName.setText("")
        }

        val expandSheetIfCollapsed = {
            if (!isTwoPaneActive && sheetBehavior?.state == BottomSheetBehavior.STATE_COLLAPSED) {
                sheetBehavior?.state = BottomSheetBehavior.STATE_HALF_EXPANDED
            }
        }

        binding.btnTabEmoji.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            selectedMode = "PATTERN"
            if (selectedPatternType.startsWith("material_")) {
                selectedPatternType = "emojis"
            }
            expandSheetIfCollapsed()
            updatePreviewUI(animateTransition = true, updateChromeSelection = true)
        }

        binding.btnTabMaterial.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            selectedMode = "MATERIAL"
            if (!selectedPatternType.startsWith("material_")) {
                selectedPatternType = "material_all"
            }
            expandSheetIfCollapsed()
            updatePreviewUI(animateTransition = true, updateChromeSelection = true)
        }

        binding.btnTabGallery.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            expandSheetIfCollapsed()
            if (selectedImageLocalPath.isNullOrEmpty()) {
                showWallpaperPhotoPicker()
            } else {
                selectedMode = "IMAGE"
                updatePreviewUI(animateTransition = true, updateChromeSelection = true)
            }
        }

        // Pattern orientation
        binding.btnOrientGrid.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            selectedOrientation = "grid"
            updatePreviewUI(animateTransition = false, updateChromeSelection = true)
        }
        binding.btnOrientStaggered.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            selectedOrientation = "staggered"
            updatePreviewUI(animateTransition = false, updateChromeSelection = true)
        }
        binding.btnOrientSpiral.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            selectedOrientation = "spiral"
            updatePreviewUI(animateTransition = false, updateChromeSelection = true)
        }

        // Material orientation
        binding.btnMaterialOrientGrid.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            selectedOrientation = "grid"
            updatePreviewUI(animateTransition = false, updateChromeSelection = true)
        }
        binding.btnMaterialOrientStaggered.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            selectedOrientation = "staggered"
            updatePreviewUI(animateTransition = false, updateChromeSelection = true)
        }
        binding.btnMaterialOrientSpiral.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            selectedOrientation = "spiral"
            updatePreviewUI(animateTransition = false, updateChromeSelection = true)
        }

        // Pattern sliders
        binding.sliderPatternScale.addOnChangeListener { _, value, _ ->
            if (isSyncingSliders) return@addOnChangeListener
            patternScale = value
            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
        }
        binding.sliderPatternOpacity.addOnChangeListener { _, value, _ ->
            if (isSyncingSliders) return@addOnChangeListener
            patternOpacity = value
            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
        }

        // Material sliders
        binding.sliderMaterialScale.addOnChangeListener { _, value, _ ->
            if (isSyncingSliders) return@addOnChangeListener
            materialScale = value
            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
        }
        binding.sliderMaterialOpacity.addOnChangeListener { _, value, _ ->
            if (isSyncingSliders) return@addOnChangeListener
            materialOpacity = value
            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
        }

        // Photo sliders
        binding.sliderPhotoZoom.addOnChangeListener { _, value, _ ->
            if (isSyncingSliders) return@addOnChangeListener
            photoScale = value
            clampCurrentPhotoOffsets()
            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
        }
        binding.sliderPhotoRotation.addOnChangeListener { _, value, _ ->
            if (isSyncingSliders) return@addOnChangeListener
            photoRotation = value
            clampCurrentPhotoOffsets()
            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
        }
        binding.sliderPhotoDim.addOnChangeListener { _, value, _ ->
            if (isSyncingSliders) return@addOnChangeListener
            photoDimOpacity = value
            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
        }

        // Gradient switch
        binding.switchBgGradient.setOnCheckedChangeListener { _, isChecked ->
            isGradientEnabled = isChecked
            if (isChecked && selectedColorEnd.isNullOrBlank()) {
                selectedColorEnd = suggestSecondGradientColor(selectedColor)
            }
            binding.layoutGradientEndContainer.visibility = if (isChecked) View.VISIBLE else View.GONE
            updateSelectionStates()
            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
        }

        val expandForTyping = View.OnFocusChangeListener { _, hasFocus ->
            if (hasFocus && !isTwoPaneActive && !isFullPreviewMode) {
                sheetBehavior?.state = BottomSheetBehavior.STATE_EXPANDED
            }
        }
        binding.etCustomEmojis.onFocusChangeListener = expandForTyping
        binding.etWallpaperName.onFocusChangeListener = expandForTyping

        binding.etCustomEmojis.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                binding.btnClearEmojis.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
                if (selectedMode == "PATTERN") {
                    updatePreviewUI(animateTransition = false, updateChromeSelection = false)
                }
            }
        })

        binding.etWallpaperName.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                binding.btnClearName.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
            }
        })
    }

    private fun restoreEditingWallpaperIfNeeded(editId: String?) {
        if (editId.isNullOrBlank() || editId == "default") return
        val existing = WallpaperManager.getWallpapersList(this).find { it.id == editId } ?: return
        if (existing.type == "DEFAULT") return

        editingWallpaperId = existing.id
        selectedMode = existing.type
        selectedPatternType = existing.patternType ?: if (existing.type == "MATERIAL") "material_all" else "emojis"
        selectedOrientation = existing.layoutOrientation
        selectedColor = existing.backgroundColor ?: "#151D2A"
        selectedColorEnd = existing.backgroundColorEnd
        isGradientEnabled = !existing.backgroundColorEnd.isNullOrBlank()
        selectedAnimation = existing.animationEffect
        selectedImageLocalPath = existing.imagePath

        binding.etWallpaperName.setText(existing.name)
        if (!existing.customEmojis.isNullOrBlank()) {
            binding.etCustomEmojis.setText(existing.customEmojis)
        }
        binding.switchBgGradient.isChecked = isGradientEnabled
        binding.layoutGradientEndContainer.visibility = if (isGradientEnabled) View.VISIBLE else View.GONE

        when (existing.type) {
            "PATTERN" -> {
                patternScale = existing.scale.coerceIn(0.55f, 1.85f)
                patternOpacity = existing.patternOpacity.coerceIn(0.15f, 1.0f)
            }
            "MATERIAL" -> {
                materialScale = existing.scale.coerceIn(0.65f, 1.75f)
                materialOpacity = existing.patternOpacity.coerceIn(0.30f, 1.80f)
            }
            "IMAGE" -> {
                photoScale = existing.scale.coerceIn(1.0f, 3.0f)
                photoRotation = ((existing.rotation % 360f) + 360f) % 360f
                photoDimOpacity = existing.dimOpacity.coerceIn(0f, 0.85f)
                val dm = resources.displayMetrics
                photoDx = existing.offsetXNorm?.let { it * dm.widthPixels } ?: existing.offsetX
                photoDy = existing.offsetYNorm?.let { it * dm.heightPixels } ?: existing.offsetY

                val path = existing.imagePath
                if (!path.isNullOrBlank()) {
                    lifecycleScope.launch(Dispatchers.IO) {
                        val bmp = WallpaperManager.decodeSampledBitmapWithExif(path, 2048)
                        withContext(Dispatchers.Main) {
                            loadedBitmap = bmp
                            clampCurrentPhotoOffsets()
                            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
                        }
                    }
                }
            }
        }
    }

    private fun syncSlidersFromState() {
        isSyncingSliders = true
        try {
            binding.sliderPatternScale.value = patternScale.coerceIn(binding.sliderPatternScale.valueFrom, binding.sliderPatternScale.valueTo)
            binding.sliderPatternOpacity.value = patternOpacity.coerceIn(binding.sliderPatternOpacity.valueFrom, binding.sliderPatternOpacity.valueTo)
            binding.sliderMaterialScale.value = materialScale.coerceIn(binding.sliderMaterialScale.valueFrom, binding.sliderMaterialScale.valueTo)
            binding.sliderMaterialOpacity.value = materialOpacity.coerceIn(binding.sliderMaterialOpacity.valueFrom, binding.sliderMaterialOpacity.valueTo)
            binding.sliderPhotoZoom.value = photoScale.coerceIn(binding.sliderPhotoZoom.valueFrom, binding.sliderPhotoZoom.valueTo)
            binding.sliderPhotoRotation.value = photoRotation.coerceIn(binding.sliderPhotoRotation.valueFrom, binding.sliderPhotoRotation.valueTo)
            binding.sliderPhotoDim.value = photoDimOpacity.coerceIn(binding.sliderPhotoDim.valueFrom, binding.sliderPhotoDim.valueTo)
        } finally {
            isSyncingSliders = false
        }
    }

    private fun suggestSecondGradientColor(startHex: String): String {
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val base = resolveSwatchDisplayColor(startHex, isDark)
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(base, hsl)
        hsl[0] = (hsl[0] + 22f) % 360f
        hsl[2] = if (ColorUtils.calculateLuminance(base) > 0.5) {
            (hsl[2] - 0.08f).coerceIn(0.70f, 0.96f)
        } else {
            (hsl[2] + 0.08f).coerceIn(0.06f, 0.28f)
        }
        val endInt = ColorUtils.HSLToColor(hsl)
        return String.format("#%06X", 0xFFFFFF and endInt)
    }

    private fun showWallpaperPhotoPicker() {
        val sheet = PhotoPickerBottomSheet(
            activity = this,
            title = "Фото для обоев",
            allowGif = false,
            showPresets = false,
            onMediaSelected = { uri, _ ->
                activePhotoPickerSheet = null
                saveImageFromUri(uri)
            },
            onOpenSystemPicker = {
                activePhotoPickerSheet = null
                pickMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRequestPermission = {
                galleryPermissionLauncher.launch(PhotoPickerBottomSheet.getRequiredImagePermissions())
            },
            onDismissWithoutSelection = {
                activePhotoPickerSheet = null
            }
        )
        activePhotoPickerSheet = sheet
        sheet.show()
    }

    private fun clampCurrentPhotoOffsets() {
        val bmp = loadedBitmap ?: return
        val viewW = binding.vPreviewWallpaper.width.takeIf { it > 0 }?.toFloat()
            ?: resources.displayMetrics.widthPixels.toFloat()
        val viewH = binding.vPreviewWallpaper.height.takeIf { it > 0 }?.toFloat()
            ?: resources.displayMetrics.heightPixels.toFloat()
        val (clampedX, clampedY) = MaterialShapesWallpaperView.clampPhotoOffset(
            viewW = viewW,
            viewH = viewH,
            bmpW = bmp.width.toFloat(),
            bmpH = bmp.height.toFloat(),
            rotationDeg = photoRotation,
            userScale = photoScale,
            dx = photoDx,
            dy = photoDy
        )
        photoDx = clampedX
        photoDy = clampedY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupPhotoTouchGestures() {
        var lastX = 0f
        var lastY = 0f
        var activePointerId = MotionEvent.INVALID_POINTER_ID
        var prevFocusX = 0f
        var prevFocusY = 0f

        val scaleDetector = ScaleGestureDetector(
            this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                    prevFocusX = detector.focusX
                    prevFocusY = detector.focusY
                    return selectedMode == "IMAGE"
                }

                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    if (selectedMode != "IMAGE") return false
                    val factor = detector.scaleFactor
                    if (!factor.isFinite() || factor <= 0f) return false

                    val oldScale = photoScale
                    val newScale = (oldScale * factor).coerceIn(
                        binding.sliderPhotoZoom.valueFrom,
                        binding.sliderPhotoZoom.valueTo
                    )
                    val ratio = if (oldScale > 0f) newScale / oldScale else 1f
                    val focusX = detector.focusX
                    val focusY = detector.focusY
                    val viewCenterX = binding.vPreviewWallpaper.width * 0.5f
                    val viewCenterY = binding.vPreviewWallpaper.height * 0.5f

                    // Scale offset smoothly around the pinch focal point + allow two-finger pan
                    photoDx = (photoDx - (focusX - viewCenterX)) * ratio + (focusX - viewCenterX) + (focusX - prevFocusX)
                    photoDy = (photoDy - (focusY - viewCenterY)) * ratio + (focusY - viewCenterY) + (focusY - prevFocusY)
                    prevFocusX = focusX
                    prevFocusY = focusY

                    photoScale = newScale
                    clampCurrentPhotoOffsets()
                    isSyncingSliders = true
                    try {
                        binding.sliderPhotoZoom.value = newScale
                    } finally {
                        isSyncingSliders = false
                    }
                    updatePreviewUI(animateTransition = false, updateChromeSelection = false)
                    return true
                }
            }
        )

        binding.layoutPreviewStage.setOnTouchListener { v: View, event: MotionEvent ->
            if (selectedMode != "IMAGE") return@setOnTouchListener false
            scaleDetector.onTouchEvent(event)

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    activePointerId = event.getPointerId(0)
                    lastX = event.x
                    lastY = event.y
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!scaleDetector.isInProgress) {
                        val pointerIndex = event.findPointerIndex(activePointerId)
                        if (pointerIndex >= 0) {
                            val x = event.getX(pointerIndex)
                            val y = event.getY(pointerIndex)
                            photoDx += x - lastX
                            photoDy += y - lastY
                            lastX = x
                            lastY = y
                            clampCurrentPhotoOffsets()
                            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
                        }
                    }
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_POINTER_UP -> {
                    val pointerIndex = event.actionIndex
                    val pointerId = event.getPointerId(pointerIndex)
                    val remainingIndex = if (pointerIndex == 0) 1 else 0
                    if (remainingIndex < event.pointerCount) {
                        lastX = event.getX(remainingIndex)
                        lastY = event.getY(remainingIndex)
                        if (pointerId == activePointerId) {
                            activePointerId = event.getPointerId(remainingIndex)
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    activePointerId = MotionEvent.INVALID_POINTER_ID
                    v.performClick()
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                }
                MotionEvent.ACTION_CANCEL -> {
                    activePointerId = MotionEvent.INVALID_POINTER_ID
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
            true
        }
    }

    private fun setupChipsAndSwatches() {
        setupPatternChips()
        setupMaterialChips()
        setupColorSwatches(binding.layoutColorSwatches, isEndColor = false)
        setupColorSwatches(binding.layoutColorEndSwatches, isEndColor = true)
        setupAnimationChips()
    }

    private fun createTonalChip(label: String): Chip {
        val density = resources.displayMetrics.density
        return Chip(this).apply {
            text = label
            isCheckable = true
            isCheckedIconVisible = false
            isClickable = true
            isFocusable = true
            chipCornerRadius = 12f * density
            chipStrokeWidth = 0f
            chipMinHeight = 36f * density
            setEnsureMinTouchTargetSize(false)
            textSize = 13f
        }
    }

    private fun setupPatternChips() {
        binding.layoutPatternChips.removeAllViews()
        patternChoices.forEach { choice ->
            val chip = createTonalChip(choice.label).apply {
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    selectedMode = "PATTERN"
                    selectedPatternType = choice.type
                    binding.etCustomEmojis.setText(choice.emojis)
                    updatePreviewUI(animateTransition = false, updateChromeSelection = true)
                }
            }
            binding.layoutPatternChips.addView(chip)
        }
    }

    private fun setupMaterialChips() {
        binding.layoutMaterialChips.removeAllViews()
        materialStyleChoices.forEach { choice ->
            val chip = createTonalChip(choice.label).apply {
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    selectedMode = "MATERIAL"
                    selectedPatternType = choice.type
                    updatePreviewUI(animateTransition = false, updateChromeSelection = true)
                }
            }
            binding.layoutMaterialChips.addView(chip)
        }
    }

    private fun setupAnimationChips() {
        binding.layoutAnimationChips.removeAllViews()
        animationChoices.forEach { choice ->
            val chip = createTonalChip(choice.label).apply {
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    selectedAnimation = choice.key
                    updatePreviewUI(animateTransition = false, updateChromeSelection = true)
                }
            }
            binding.layoutAnimationChips.addView(chip)
        }
    }

    private fun setupColorSwatches(targetGroup: ViewGroup, isEndColor: Boolean) {
        targetGroup.removeAllViews()
        val density = resources.displayMetrics.density
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val itemSize = (48 * density).toInt()
        val circleSize = (36 * density).toInt()
        val checkSize = (18 * density).toInt()
        val gap = (8 * density).toInt()

        colorChoices.forEach { choice ->
            val resolvedColor = resolveSwatchDisplayColor(choice.hex, isDark)
            val isLightSwatch = ColorUtils.calculateLuminance(resolvedColor) > 0.55

            val container = FrameLayout(this).apply {
                layoutParams = ViewGroup.MarginLayoutParams(itemSize, itemSize).apply {
                    marginEnd = gap
                }
                tag = choice.hex
                contentDescription = choice.label
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    if (isEndColor) {
                        val effectiveEnd = String.format("#%06X", 0xFFFFFF and resolvedColor)
                        selectedColorEnd = effectiveEnd
                    } else {
                        selectedColor = choice.hex
                        if (isGradientEnabled) {
                            selectedColorEnd = suggestSecondGradientColor(choice.hex)
                        }
                    }
                    updatePreviewUI(animateTransition = false, updateChromeSelection = true)
                }
            }

            val circleView = View(this).apply {
                layoutParams = FrameLayout.LayoutParams(circleSize, circleSize, Gravity.CENTER)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(resolvedColor)
                    if (isLightSwatch) {
                        setStroke((1 * density).toInt(), ContextCompat.getColor(this@WallpaperEditorActivity, R.color.prime_divider))
                    }
                }
            }

            val checkIcon = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(checkSize, checkSize, Gravity.CENTER)
                setImageResource(R.drawable.ic_done)
                imageTintList = ColorStateList.valueOf(
                    if (isLightSwatch) "#0F172A".toColorInt() else Color.WHITE
                )
                visibility = View.GONE
            }

            container.addView(circleView)
            container.addView(checkIcon)
            targetGroup.addView(container)
        }

        // Custom Spectrum Color Picker swatch at end
        val customContainer = FrameLayout(this).apply {
            layoutParams = ViewGroup.MarginLayoutParams(itemSize, itemSize)
            tag = "CUSTOM_PICKER"
            contentDescription = "Свой цвет"
            isClickable = true
            isFocusable = true
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                val initialHex = if (isEndColor) {
                    selectedColorEnd ?: suggestSecondGradientColor(selectedColor)
                } else {
                    selectedColor
                }
                showCustomColorPickerDialog(resolveSwatchDisplayColor(initialHex, isDark)) { pickedColor ->
                    val hex = String.format("#%06X", 0xFFFFFF and pickedColor)
                    if (isEndColor) {
                        selectedColorEnd = hex
                    } else {
                        selectedColor = hex
                        if (isGradientEnabled && selectedColorEnd.isNullOrBlank()) {
                            selectedColorEnd = suggestSecondGradientColor(hex)
                        }
                    }
                    updatePreviewUI(animateTransition = false, updateChromeSelection = true)
                }
            }
        }

        val customCircle = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(circleSize, circleSize, Gravity.CENTER)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ContextCompat.getColor(this@WallpaperEditorActivity, R.color.prime_search_bg))
                setStroke((1 * density).toInt(), ContextCompat.getColor(this@WallpaperEditorActivity, R.color.prime_divider))
            }
        }

        val pipetteIcon = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(checkSize, checkSize, Gravity.CENTER)
            setImageResource(R.drawable.ic_pipette)
            imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@WallpaperEditorActivity, R.color.prime_text_primary))
        }

        customContainer.addView(customCircle)
        customContainer.addView(pipetteIcon)
        targetGroup.addView(customContainer)
    }

    private fun showCustomColorPickerDialog(initialColor: Int, onColorPicked: (Int) -> Unit) {
        val dialogBinding = DialogColorPickerBinding.inflate(layoutInflater)
        dialogBinding.root.setViewTreeLifecycleOwner(this)
        dialogBinding.root.setViewTreeSavedStateRegistryOwner(this)
        dialogBinding.btnPipette.visibility = View.GONE

        val blurCard = dialogBinding.root.findViewById<BlurView>(R.id.blurDialogCard)
        if (blurCard != null) {
            val rootView = window.decorView.findViewById<ViewGroup>(android.R.id.content)
                ?: window.decorView as ViewGroup
            val overlayColor = getDefaultBlurOverlayColor(this)
            blurCard.setupBlur(rootView, 16f, overlayColor, window.decorView.background)
        }

        val dialog: AlertDialog = MaterialAlertDialogBuilder(this, R.style.Theme_Prime_AlertDialog)
            .setView(dialogBinding.root)
            .create()

        dialog.window?.let { win ->
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            win.setDimAmount(0.35f)
        }
        dialog.setOnShowListener {
            if (blurCard != null) {
                blurCard.post {
                    if (dialog.isShowing) {
                        setBlurAutoUpdateSafe(blurCard, true)
                        blurCard.invalidate()
                    }
                }
                if (!PrimeTransitions.areAnimationsDisabled(this)) {
                    val density = resources.displayMetrics.density
                    blurCard.alpha = 0f
                    blurCard.scaleX = 0.94f
                    blurCard.scaleY = 0.94f
                    blurCard.translationY = 16f * density
                    blurCard.animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .translationY(0f)
                        .setDuration(200L)
                        .setInterpolator(androidx.interpolator.view.animation.FastOutSlowInInterpolator())
                        .start()
                }
            }
        }
        dialog.setOnDismissListener {
            setBlurAutoUpdateSafe(blurCard, false)
        }

        var pickedColor = initialColor
        var isInternalChange = false

        fun updateDialogFields(color: Int) {
            if (isInternalChange) return
            isInternalChange = true
            try {
                dialogBinding.viewColorPreview.backgroundTintList = ColorStateList.valueOf(color)
                val hexStr = String.format("#%06X", 0xFFFFFF and color)
                if (dialogBinding.etHex.text?.toString() != hexStr) dialogBinding.etHex.setText(hexStr)
                val rStr = Color.red(color).toString()
                if (dialogBinding.etR.text?.toString() != rStr) dialogBinding.etR.setText(rStr)
                val gStr = Color.green(color).toString()
                if (dialogBinding.etG.text?.toString() != gStr) dialogBinding.etG.setText(gStr)
                val bStr = Color.blue(color).toString()
                if (dialogBinding.etB.text?.toString() != bStr) dialogBinding.etB.setText(bStr)
            } catch (_: Exception) {
            } finally {
                isInternalChange = false
            }
        }

        updateDialogFields(pickedColor)

        dialogBinding.spectrumView.setOnColorChangedListener { color ->
            pickedColor = color
            updateDialogFields(color)
        }

        val rgbWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (isInternalChange) return
                try {
                    val r = dialogBinding.etR.text.toString().toInt().coerceIn(0, 255)
                    val g = dialogBinding.etG.text.toString().toInt().coerceIn(0, 255)
                    val bVal = dialogBinding.etB.text.toString().toInt().coerceIn(0, 255)
                    val color = Color.rgb(r, g, bVal)
                    pickedColor = color
                    isInternalChange = true
                    dialogBinding.etHex.setText(String.format("#%06X", 0xFFFFFF and color))
                    dialogBinding.viewColorPreview.backgroundTintList = ColorStateList.valueOf(color)
                } catch (_: Exception) {
                } finally {
                    isInternalChange = false
                }
            }
        }

        val hexWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (isInternalChange) return
                try {
                    var hex = s.toString().trim()
                    if (!hex.startsWith("#")) hex = "#$hex"
                    val color = hex.toColorInt()
                    pickedColor = color
                    isInternalChange = true
                    dialogBinding.etR.setText(Color.red(color).toString())
                    dialogBinding.etG.setText(Color.green(color).toString())
                    dialogBinding.etB.setText(Color.blue(color).toString())
                    dialogBinding.viewColorPreview.backgroundTintList = ColorStateList.valueOf(color)
                } catch (_: Exception) {
                } finally {
                    isInternalChange = false
                }
            }
        }

        dialogBinding.etHex.addTextChangedListener(hexWatcher)
        dialogBinding.etR.addTextChangedListener(rgbWatcher)
        dialogBinding.etG.addTextChangedListener(rgbWatcher)
        dialogBinding.etB.addTextChangedListener(rgbWatcher)

        dialogBinding.btnApplyColor.setOnClickListener {
            try {
                var hex = dialogBinding.etHex.text.toString().trim()
                if (!hex.startsWith("#")) hex = "#$hex"
                pickedColor = hex.toColorInt()
            } catch (_: Exception) {}
            onColorPicked(pickedColor)
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun resolveSwatchDisplayColor(hex: String, isDark: Boolean): Int {
        return if (hex.equals("#151D2A", ignoreCase = true)) {
            if (isDark) "#0F172A".toColorInt() else "#F1F5F9".toColorInt()
        } else {
            try {
                hex.toColorInt()
            } catch (_: Exception) {
                if (isDark) "#0F172A".toColorInt() else "#F1F5F9".toColorInt()
            }
        }
    }

    private fun updateSelectionStates() {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
        val searchBgColor = ContextCompat.getColor(this, R.color.prime_search_bg)
        val surfaceColor = ContextCompat.getColor(this, R.color.prime_surface)
        val textPrimary = ContextCompat.getColor(this, R.color.prime_text_primary)
        val textSecondary = ContextCompat.getColor(this, R.color.prime_text_secondary)

        val styleTab = { btn: MaterialButton, selected: Boolean ->
            btn.backgroundTintList = ColorStateList.valueOf(if (selected) accentColor else Color.TRANSPARENT)
            val fg = if (selected) onAccent else textSecondary
            btn.setTextColor(fg)
            btn.iconTint = ColorStateList.valueOf(fg)
        }
        styleTab(binding.btnTabEmoji, selectedMode == "PATTERN")
        styleTab(binding.btnTabMaterial, selectedMode == "MATERIAL")
        styleTab(binding.btnTabGallery, selectedMode == "IMAGE")

        val styleOrientationBtn = { btn: MaterialButton, selected: Boolean ->
            btn.backgroundTintList = ColorStateList.valueOf(if (selected) surfaceColor else Color.TRANSPARENT)
            btn.setTextColor(if (selected) accentColor else textSecondary)
        }
        styleOrientationBtn(binding.btnOrientGrid, selectedOrientation == "grid")
        styleOrientationBtn(binding.btnOrientStaggered, selectedOrientation == "staggered")
        styleOrientationBtn(binding.btnOrientSpiral, selectedOrientation == "spiral")

        styleOrientationBtn(binding.btnMaterialOrientGrid, selectedOrientation == "grid")
        styleOrientationBtn(binding.btnMaterialOrientStaggered, selectedOrientation == "staggered")
        styleOrientationBtn(binding.btnMaterialOrientSpiral, selectedOrientation == "spiral")

        fun styleChips(container: ChipGroup, isSelectedBlock: (Int) -> Boolean) {
            for (i in 0 until container.childCount) {
                val chip = container.getChildAt(i) as? Chip ?: continue
                val selected = isSelectedBlock(i)
                chip.isChecked = selected
                chip.chipStrokeWidth = 0f
                chip.chipBackgroundColor = ColorStateList.valueOf(if (selected) accentColor else searchBgColor)
                chip.setTextColor(if (selected) onAccent else textPrimary)
            }
        }

        styleChips(binding.layoutPatternChips) { i ->
            patternChoices.getOrNull(i)?.type == selectedPatternType && selectedMode == "PATTERN"
        }
        styleChips(binding.layoutMaterialChips) { i ->
            materialStyleChoices.getOrNull(i)?.type == selectedPatternType && selectedMode == "MATERIAL"
        }
        styleChips(binding.layoutAnimationChips) { i ->
            animationChoices.getOrNull(i)?.key == selectedAnimation
        }

        val isDark = SettingsSupport.isDarkThemeActive(this)
        updateSwatchGroupSelection(binding.layoutColorSwatches, selectedColor, isDark)
        updateSwatchGroupSelection(binding.layoutColorEndSwatches, selectedColorEnd ?: "", isDark)

        val label = colorChoices.find { it.hex.equals(selectedColor, ignoreCase = true) }?.label
            ?: selectedColor.uppercase(Locale.US)
        binding.tvSelectedColorName.text = label
    }

    private fun updateSwatchGroupSelection(group: ViewGroup, activeHex: String, isDark: Boolean) {
        var matchedPreset = false
        for (i in 0 until group.childCount) {
            val container = group.getChildAt(i) as? FrameLayout ?: continue
            val tagHex = container.tag as? String ?: continue
            if (tagHex == "CUSTOM_PICKER") {
                val circleView = container.getChildAt(0)
                val iconView = container.getChildAt(1) as? ImageView
                val isCustomSelected = !matchedPreset && activeHex.isNotBlank()
                if (isCustomSelected) {
                    val customInt = resolveSwatchDisplayColor(activeHex, isDark)
                    val isLight = ColorUtils.calculateLuminance(customInt) > 0.55
                    (circleView.background as? GradientDrawable)?.setColor(customInt)
                    iconView?.imageTintList = ColorStateList.valueOf(
                        if (isLight) "#0F172A".toColorInt() else Color.WHITE
                    )
                    container.animate().scaleX(1.08f).scaleY(1.08f).setDuration(140).start()
                } else {
                    (circleView.background as? GradientDrawable)?.setColor(
                        ContextCompat.getColor(this, R.color.prime_search_bg)
                    )
                    iconView?.imageTintList = ColorStateList.valueOf(
                        ContextCompat.getColor(this, R.color.prime_text_primary)
                    )
                    container.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
                }
                continue
            }

            val selected = tagHex.equals(activeHex, ignoreCase = true)
            if (selected) matchedPreset = true
            val checkIcon = container.getChildAt(1) as? ImageView
            checkIcon?.visibility = if (selected) View.VISIBLE else View.GONE
            container.animate().scaleX(if (selected) 1.08f else 1f).scaleY(if (selected) 1.08f else 1f).setDuration(140).start()
        }
    }

    private fun saveImageFromUri(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val time = System.currentTimeMillis()
                val localFile = File(filesDir, "wallpaper_img_${time}.jpg")
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(localFile).use { output ->
                        input.copyTo(output)
                    }
                }
                val bmp = WallpaperManager.decodeSampledBitmapWithExif(localFile.absolutePath, 2048)
                withContext(Dispatchers.Main) {
                    if (isFinishing || isDestroyed) return@withContext
                    selectedImageLocalPath = localFile.absolutePath
                    loadedBitmap = bmp
                    selectedMode = "IMAGE"
                    photoScale = 1.0f
                    photoDx = 0f
                    photoDy = 0f
                    photoRotation = 0f
                    syncSlidersFromState()
                    updatePreviewUI(animateTransition = true, updateChromeSelection = true)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun updatePreviewUI(animateTransition: Boolean, updateChromeSelection: Boolean = true) {
        if (updateChromeSelection) {
            updateSelectionStates()
        }

        binding.tvValuePatternScale.text = String.format(Locale.US, "%.2f×", patternScale)
        binding.tvValuePatternOpacity.text = "${(patternOpacity * 100).toInt()}%"
        binding.tvValueMaterialScale.text = String.format(Locale.US, "%.2f×", materialScale)
        binding.tvValueMaterialOpacity.text = "${(materialOpacity * 100).toInt()}%"
        binding.tvValuePhotoZoom.text = String.format(Locale.US, "%.2f×", photoScale)
        binding.tvValuePhotoRotation.text = "${photoRotation.toInt()}°"
        binding.tvValuePhotoDim.text = "${(photoDimOpacity * 100).toInt()}%"

        if (animateTransition && !PrimeTransitions.areAnimationsDisabled(this)) {
            val fadeTransition = Fade().apply {
                duration = 160L
                interpolator = FastOutSlowInInterpolator()
            }
            TransitionManager.beginDelayedTransition(binding.layoutEditorCardsContainer, fadeTransition)
        }

        when (selectedMode) {
            "IMAGE" -> {
                binding.cardPhotoControls.visibility = View.VISIBLE
                binding.cardMaterialControls.visibility = View.GONE
                binding.cardEmojiControls.visibility = View.GONE
                binding.cardColorControls.visibility = View.GONE
                binding.cardAnimationControls.visibility = View.GONE

                val imgPath = selectedImageLocalPath
                if (!imgPath.isNullOrEmpty() && loadedBitmap == null) {
                    lifecycleScope.launch(Dispatchers.IO) {
                        val bmp = WallpaperManager.decodeSampledBitmapWithExif(imgPath, 2048)
                        withContext(Dispatchers.Main) {
                            if (isFinishing || isDestroyed) return@withContext
                            loadedBitmap = bmp
                            clampCurrentPhotoOffsets()
                            updatePreviewUI(animateTransition = false, updateChromeSelection = false)
                        }
                    }
                }
            }
            "MATERIAL" -> {
                binding.cardPhotoControls.visibility = View.GONE
                binding.cardMaterialControls.visibility = View.VISIBLE
                binding.cardEmojiControls.visibility = View.GONE
                binding.cardColorControls.visibility = View.VISIBLE
                binding.cardAnimationControls.visibility = View.GONE
            }
            else -> {
                binding.cardPhotoControls.visibility = View.GONE
                binding.cardMaterialControls.visibility = View.GONE
                binding.cardEmojiControls.visibility = View.VISIBLE
                binding.cardColorControls.visibility = View.VISIBLE
                binding.cardAnimationControls.visibility = View.VISIBLE
            }
        }

        val customEmojisText = binding.etCustomEmojis.text?.toString().let {
            if (it.isNullOrBlank()) "😎 ⭐ 🌸 🔷" else it
        }

        val viewW = binding.vPreviewWallpaper.width.takeIf { it > 0 }?.toFloat()
            ?: resources.displayMetrics.widthPixels.toFloat()
        val viewH = binding.vPreviewWallpaper.height.takeIf { it > 0 }?.toFloat()
            ?: resources.displayMetrics.heightPixels.toFloat()

        val activeScale = when (selectedMode) {
            "IMAGE" -> photoScale
            "MATERIAL" -> materialScale
            else -> patternScale
        }
        val activePatternOpacity = when (selectedMode) {
            "MATERIAL" -> materialOpacity
            else -> patternOpacity
        }

        val tempWallpaper = ChatWallpaper(
            id = editingWallpaperId ?: "preview_temp",
            name = "Preview",
            type = selectedMode,
            imagePath = selectedImageLocalPath,
            patternType = selectedPatternType,
            customEmojis = customEmojisText,
            backgroundColor = selectedColor,
            layoutOrientation = selectedOrientation,
            scale = activeScale,
            offsetX = if (selectedMode == "IMAGE") photoDx else 0f,
            offsetY = if (selectedMode == "IMAGE") photoDy else 0f,
            rotation = if (selectedMode == "IMAGE") photoRotation else 0f,
            dimOpacity = if (selectedMode == "IMAGE") photoDimOpacity else 0f,
            animationEffect = selectedAnimation,
            isAnimated = selectedMode == "PATTERN" && selectedAnimation != "none",
            patternOpacity = activePatternOpacity,
            backgroundColorEnd = if (selectedMode != "IMAGE" && isGradientEnabled) selectedColorEnd else null,
            offsetXNorm = if (selectedMode == "IMAGE") (photoDx / viewW) else null,
            offsetYNorm = if (selectedMode == "IMAGE") (photoDy / viewH) else null
        )

        binding.vPreviewWallpaper.setLiveTempWallpaper(tempWallpaper, loadedBitmap)
        updateStatusBarIconContrast()
    }

    private fun updateStatusBarIconContrast() {
        val isDarkTheme = SettingsSupport.isDarkThemeActive(this)
        val previewIsLight = when (selectedMode) {
            "IMAGE" -> false
            else -> {
                val bgColor = resolveSwatchDisplayColor(selectedColor, isDarkTheme)
                ColorUtils.calculateLuminance(bgColor) > 0.5
            }
        }
        if (lastAppliedStatusBarLight != previewIsLight) {
            lastAppliedStatusBarLight = previewIsLight
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = previewIsLight
            controller.isAppearanceLightNavigationBars = !isDarkTheme
        }
    }

    private fun getFallbackStatusBarHeight(): Int {
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else (32 * resources.displayMetrics.density).toInt()
    }

    private fun saveAndFinish() {
        val name = binding.etWallpaperName.text?.toString()?.trim().let {
            if (it.isNullOrBlank()) "Мои обои" else it
        }

        val time = System.currentTimeMillis()
        val id = editingWallpaperId ?: "wp_$time"

        val viewW = binding.vPreviewWallpaper.width.takeIf { it > 0 }?.toFloat()
            ?: resources.displayMetrics.widthPixels.toFloat()
        val viewH = binding.vPreviewWallpaper.height.takeIf { it > 0 }?.toFloat()
            ?: resources.displayMetrics.heightPixels.toFloat()

        val activeScale = when (selectedMode) {
            "IMAGE" -> photoScale
            "MATERIAL" -> materialScale
            else -> patternScale
        }
        val activePatternOpacity = when (selectedMode) {
            "MATERIAL" -> materialOpacity
            else -> patternOpacity
        }

        val wallpaper = ChatWallpaper(
            id = id,
            name = name,
            type = selectedMode,
            imagePath = if (selectedMode == "IMAGE") selectedImageLocalPath else null,
            patternType = selectedPatternType,
            customEmojis = binding.etCustomEmojis.text?.toString(),
            backgroundColor = selectedColor,
            layoutOrientation = selectedOrientation,
            scale = activeScale,
            offsetX = if (selectedMode == "IMAGE") photoDx else 0f,
            offsetY = if (selectedMode == "IMAGE") photoDy else 0f,
            rotation = if (selectedMode == "IMAGE") photoRotation else 0f,
            dimOpacity = if (selectedMode == "IMAGE") photoDimOpacity else 0f,
            animationEffect = selectedAnimation,
            isAnimated = selectedMode == "PATTERN" && selectedAnimation != "none",
            createdAt = time,
            patternOpacity = activePatternOpacity,
            backgroundColorEnd = if (selectedMode != "IMAGE" && isGradientEnabled) selectedColorEnd else null,
            offsetXNorm = if (selectedMode == "IMAGE") (photoDx / viewW) else null,
            offsetYNorm = if (selectedMode == "IMAGE") (photoDy / viewH) else null
        )

        WallpaperManager.saveCustomWallpaper(this, wallpaper)
        WallpaperManager.setActiveWallpaper(this, id, targetContactKey)

        sendBroadcast(Intent(WallpaperManager.ACTION_WALLPAPER_CHANGED).setPackage(packageName))

        setResult(Activity.RESULT_OK)
        finish()
        PrimeTransitions.applyCloseTransition(this)
    }

    override fun onDestroy() {
        activePhotoPickerSheet?.dismiss()
        activePhotoPickerSheet = null
        if (::binding.isInitialized) {
            binding.layoutEditorToolbarHost.animate().cancel()
            binding.layoutPreviewChatHeader.animate().cancel()
            binding.blurExitFullPreview.animate().cancel()
            binding.layoutEditorSheet.animate().cancel()
        }
        super.onDestroy()
    }
}
