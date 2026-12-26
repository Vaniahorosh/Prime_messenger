package com.messenger.prime

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.toColorInt
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.bumptech.glide.Glide
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.messenger.prime.databinding.ActivitySettingsChatBinding
import com.messenger.prime.databinding.DialogColorPickerBinding
import com.messenger.prime.shapes.M3EShapes
import eightbitlab.com.blurview.BlurView
import java.io.File

class SettingsChatActivity : BaseSettingsDetailActivity() {

    private lateinit var b: ActivitySettingsChatBinding
    private var wallpaperInDeleteModeId: String? = null

    private val wallpaperEditorLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                setupWallpaperSection()
                sendBroadcast(Intent("com.messenger.prime.WALLPAPER_CHANGED").setPackage(packageName))
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySettingsChatBinding.inflate(layoutInflater)
        setContentView(b.root)

        setupDetailHeroChrome(
            rootView = b.root,
            heroStage = b.layoutChatHeroStage,
            heroOverlay = b.layoutChatHeroOverlay,
            scrollView = b.scrollChatSettings,
            title = getString(R.string.settings_hub_chat_title),
            subtitle = getString(R.string.settings_chat_hero_subtitle),
            heroHeightFraction = 0.36f,
            heroMinDp = 276,
            heroMaxDp = 340,
            applyDefaultBackdrop = false,
            animatedCards = listOf(
                b.cardWallpaperSection,
                b.cardChatBubblesAndAvatars,
                b.cardChatUiAndGestures,
                b.cardVideoNotesSection
            )
        )

        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)

        SettingsSupport.applyM3EBadgeIcon(b.ivIconWallpaper, accentColor, M3EShapes.clover4Leaf, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconChatBubbles, accentColor, M3EShapes.circle, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconVideoNotes, accentColor, M3EShapes.cookie7Sided, isDark)
        tintSliders(accentColor)

        setupWallpaperSection()
        setupBubbleCustomizationSection()
        setupAvatarRadiusSection()
        setupChatStyleSection()
        setupPartnerInfoOpenModeSection()
        setupPartnerInfoSection()
        setupM3EShapesChatSection()
        setupMediaPipSection()
        setupBottomBarRadiusSection()
        setupVideoMessageSection()

        ColorAccentManager.tintViewTree(b.root, accentColor)
    }

    private fun tintSliders(accentColor: Int) {
        val colorStateList = ColorStateList.valueOf(accentColor)
        val inactiveTrackTint = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, 60))
        val haloTint = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, 32))

        val sliders = listOf(
            b.sliderGlassOpacity,
            b.sliderBubbleRadius,
            b.sliderBubbleTextSize,
            b.sliderAvatarRadius,
            b.sliderBottomBarRadius,
            b.sliderVideoCornerRadius,
            b.sliderVideoSize
        )
        for (slider in sliders) {
            slider.thumbTintList = colorStateList
            slider.trackActiveTintList = colorStateList
            slider.trackInactiveTintList = inactiveTrackTint
            slider.haloTintList = haloTint
        }
    }

    private fun setupWallpaperSection() {
        val density = resources.displayMetrics.density
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isNight = SettingsSupport.isDarkThemeActive(this)

        val wallpapers = WallpaperManager.getWallpapersList(this)
        val activeWp = WallpaperManager.getActiveWallpaper(this)

        b.vHeroChatWallpaper.setLiveTempWallpaper(activeWp)
        b.tvWallpaperSummary.text = WallpaperManager.getDisplayName(this, activeWp)
        b.layoutWallpaperOptions.removeAllViews()

        for (wp in wallpapers) {
            val isActive = (wp.id == activeWp.id)
            val isDeleteMode = (wallpaperInDeleteModeId == wp.id && wp.type != "DEFAULT")

            val itemContainer = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    (88 * density).toInt(),
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, (8 * density).toInt(), 0)
                }
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                isClickable = true
                isFocusable = true
                background = ContextCompat.getDrawable(this@SettingsChatActivity, R.drawable.bg_chat_item_light)
                setPadding((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
            }

            val card = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    (76 * density).toInt(),
                    (138 * density).toInt()
                ).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
                radius = 18 * density
                cardElevation = 0f
                strokeWidth = if (isActive) (2.5f * density).toInt() else (1f * density).toInt().coerceAtLeast(1)
                strokeColor = if (isActive) accentColor else ContextCompat.getColor(this@SettingsChatActivity, R.color.prime_divider)
            }

            val cardFrame = FrameLayout(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            when (wp.type) {
                "IMAGE" if !wp.imagePath.isNullOrEmpty() -> {
                    val iv = ImageView(this).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                    val f = File(wp.imagePath)
                    if (f.exists()) {
                        Glide.with(this).load(f).into(iv)
                    }
                    cardFrame.addView(iv)

                    if (wp.dimOpacity > 0f) {
                        val dimView = View(this).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(Color.BLACK)
                            alpha = wp.dimOpacity
                        }
                        cardFrame.addView(dimView)
                    }
                }
                "PATTERN" -> {
                    val emojis = wp.customEmojis.let { if (it.isNullOrBlank()) "😎 ⭐ 🌸 🔷" else it }
                    val parts = emojis.split(Regex("\\s+")).filter { it.isNotBlank() }
                    val line1 = parts.joinToString(" ")
                    val line2 = parts.reversed().joinToString(" ")
                    val line3 = if (parts.size > 2) parts.drop(1).plus(parts.first()).joinToString(" ") else line1
                    val customHex = wp.backgroundColor
                    val isDefaultPatternBg = customHex.isNullOrBlank() ||
                        customHex.equals("#151D2A", ignoreCase = true) ||
                        customHex.equals("#0F172A", ignoreCase = true)
                    val patternBg = if (!isDefaultPatternBg) {
                        try {
                            customHex.toColorInt()
                        } catch (_: Exception) {
                            if (isNight) "#0F172A".toColorInt() else "#F8FAFC".toColorInt()
                        }
                    } else {
                        if (isNight) "#0F172A".toColorInt() else "#F8FAFC".toColorInt()
                    }
                    val isLightPatternBg = ColorUtils.calculateLuminance(patternBg) > 0.5
                    val tv = TextView(this).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(patternBg)
                        gravity = Gravity.CENTER
                        text = listOf(line1, line2, line3).joinToString("\n")
                        textSize = 10f
                        setTextColor(if (isLightPatternBg) "#80000000".toColorInt() else "#B0FFFFFF".toColorInt())
                    }
                    cardFrame.addView(tv)
                }
                "MATERIAL" -> {
                    val matView = MaterialShapesWallpaperView(this).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setLiveTempWallpaper(wp)
                    }
                    cardFrame.addView(matView)
                }
                else -> {
                    val tv = TextView(this).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(if (isNight) Color.parseColor("#151D2A") else Color.parseColor("#F1F5F9"))
                        gravity = Gravity.CENTER
                        text = getString(R.string.settings_chat_wallpaper_preview_brand)
                        textSize = 11f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(accentColor)
                    }
                    cardFrame.addView(tv)
                }
            }

            val notch = View(this).apply {
                layoutParams = FrameLayout.LayoutParams((16 * density).toInt(), (4 * density).toInt()).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    topMargin = (4 * density).toInt()
                }
                background = ContextCompat.getDrawable(this@SettingsChatActivity, R.drawable.bg_m3_active_indicator)
                backgroundTintList = ColorStateList.valueOf(
                    if (isNight) Color.parseColor("#40FFFFFF") else Color.parseColor("#30000000")
                )
            }
            cardFrame.addView(notch)
            card.addView(cardFrame)
            itemContainer.addView(card)

            val labelTv = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (8 * density).toInt()
                    gravity = Gravity.CENTER_HORIZONTAL
                }
                gravity = Gravity.CENTER
                text = WallpaperManager.getDisplayName(this@SettingsChatActivity, wp)
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                isSingleLine = true
                setTextColor(ContextCompat.getColor(this@SettingsChatActivity, R.color.prime_text_primary))
            }
            itemContainer.addView(labelTv)

            if (isDeleteMode) {
                val deleteIcon = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams((24 * density).toInt(), (24 * density).toInt()).apply {
                        topMargin = (4 * density).toInt()
                        gravity = Gravity.CENTER_HORIZONTAL
                    }
                    setImageResource(R.drawable.ic_cancel)
                    imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@SettingsChatActivity, R.color.prime_danger))
                    isClickable = true
                    setOnClickListener {
                        WallpaperManager.deleteCustomWallpaper(this@SettingsChatActivity, wp.id)
                        wallpaperInDeleteModeId = null
                        setupWallpaperSection()
                        sendBroadcast(Intent("com.messenger.prime.WALLPAPER_CHANGED").setPackage(packageName))
                    }
                }
                itemContainer.addView(deleteIcon)
            } else {
                val radioBtn = RadioButton(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = (4 * density).toInt()
                        gravity = Gravity.CENTER_HORIZONTAL
                    }
                    minWidth = 0
                    minHeight = 0
                    setPadding(0, 0, 0, 0)
                    isChecked = isActive
                    isClickable = false
                    isFocusable = false
                    buttonTintList = ColorStateList(
                        arrayOf(
                            intArrayOf(android.R.attr.state_checked),
                            intArrayOf(-android.R.attr.state_checked)
                        ),
                        intArrayOf(
                            accentColor,
                            if (isNight) Color.parseColor("#66FFFFFF") else Color.parseColor("#66000000")
                        )
                    )
                }
                itemContainer.addView(radioBtn)
            }

            itemContainer.setOnClickListener {
                if (wallpaperInDeleteModeId != null) {
                    wallpaperInDeleteModeId = null
                    setupWallpaperSection()
                } else {
                    WallpaperManager.setActiveWallpaper(this, wp.id)
                    setupWallpaperSection()
                    sendBroadcast(Intent("com.messenger.prime.WALLPAPER_CHANGED").setPackage(packageName))
                }
            }

            if (wp.type != "DEFAULT") {
                itemContainer.setOnLongClickListener {
                    wallpaperInDeleteModeId = if (wallpaperInDeleteModeId == wp.id) null else wp.id
                    setupWallpaperSection()
                    true
                }
            }

            b.layoutWallpaperOptions.addView(itemContainer)
        }

        val addContainer = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams((88 * density).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            isClickable = true
            isFocusable = true
            background = ContextCompat.getDrawable(this@SettingsChatActivity, R.drawable.bg_chat_item_light)
            setPadding((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())

            setOnClickListener {
                val intent = Intent(this@SettingsChatActivity, WallpaperEditorActivity::class.java)
                wallpaperEditorLauncher.launch(intent)
                PrimeTransitions.applyOpenTransition(this@SettingsChatActivity)
            }
        }

        val addCard = MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams((76 * density).toInt(), (138 * density).toInt()).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
            radius = 18 * density
            cardElevation = 0f
            strokeWidth = 0
            setCardBackgroundColor(ColorUtils.setAlphaComponent(accentColor, if (isNight) 44 else 24))
        }

        val addFrame = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val addPlusIcon = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams((32 * density).toInt(), (32 * density).toInt()).apply {
                gravity = Gravity.CENTER
            }
            setImageResource(R.drawable.ic_add)
            imageTintList = ColorStateList.valueOf(accentColor)
        }
        addFrame.addView(addPlusIcon)
        addCard.addView(addFrame)
        addContainer.addView(addCard)

        val addLabel = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (8 * density).toInt()
                gravity = Gravity.CENTER_HORIZONTAL
            }
            gravity = Gravity.CENTER
            text = getString(R.string.settings_chat_wallpaper_add)
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(accentColor)
        }
        addContainer.addView(addLabel)
        b.layoutWallpaperOptions.addView(addContainer)
    }

    private fun updateThemeChatPreview(animate: Boolean = true) {
        val density = resources.displayMetrics.density
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val config = ChatBubbleStyleManager.getConfig(this)

        val avatarRadiusPx = getAvatarCornerRadiusPx(this, (28 * density).toInt())
        val avatarBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = avatarRadiusPx.toFloat()
            setColor(ColorAccentManager.getAvatarColor("Prime"))
        }
        b.tvPreviewAvatar.background = avatarBg

        val inPalette = ChatBubbleStyleManager.resolveBubblePalette(
            config = config,
            accentColor = accentColor,
            isDark = isDark,
            density = density,
            isOutgoing = false
        )
        val outPalette = ChatBubbleStyleManager.resolveBubblePalette(
            config = config,
            accentColor = accentColor,
            isDark = isDark,
            density = density,
            isOutgoing = true
        )

        val outFirstPos = if (config.groupingEnabled) {
            ChatBubbleStyleManager.GroupPosition.FIRST
        } else {
            ChatBubbleStyleManager.GroupPosition.SINGLE
        }
        val outSecondPos = if (config.groupingEnabled) {
            ChatBubbleStyleManager.GroupPosition.LAST
        } else {
            ChatBubbleStyleManager.GroupPosition.SINGLE
        }

        val padDp = ChatBubbleStyleManager.computeBubblePaddingDp(config.density)
        val padH = (padDp[0] * density).toInt()
        val padV = ((padDp[1] - 1).coerceAtLeast(6) * density).toInt()
        val previewTextSize = (config.textSizeSp - 2f).coerceIn(11f, 16f)

        b.layoutPreviewIncomingBubble.setPadding(padH, padV, padH, padV)
        b.layoutPreviewIncomingBubble.background = ChatBubbleStyleManager.createBubbleDrawable(
            context = this,
            isOutgoing = false,
            groupPos = ChatBubbleStyleManager.GroupPosition.SINGLE,
            config = config,
            accentColor = accentColor
        )
        b.tvPreviewIncomingText.textSize = previewTextSize
        b.tvPreviewIncomingText.setTextColor(inPalette.textPrimary)
        b.tvPreviewIncomingTime.setTextColor(inPalette.textSecondary)

        val firstLp = b.layoutPreviewOutgoingBubbleFirst.layoutParams as? LinearLayout.LayoutParams
        if (firstLp != null) {
            val targetGap = if (config.groupingEnabled) (2 * density).toInt() else (6 * density).toInt()
            if (firstLp.bottomMargin != targetGap) {
                firstLp.bottomMargin = targetGap
                b.layoutPreviewOutgoingBubbleFirst.layoutParams = firstLp
            }
        }
        b.layoutPreviewOutgoingBubbleFirst.setPadding(padH, padV, padH, padV)
        b.layoutPreviewOutgoingBubbleFirst.background = ChatBubbleStyleManager.createBubbleDrawable(
            context = this,
            isOutgoing = true,
            groupPos = outFirstPos,
            config = config,
            accentColor = accentColor
        )
        b.tvPreviewOutgoingFirstText.textSize = previewTextSize
        b.tvPreviewOutgoingFirstText.setTextColor(outPalette.textPrimary)
        b.tvPreviewOutgoingFirstTime.setTextColor(outPalette.textSecondary)
        b.ivPreviewOutgoingFirstStatus.imageTintList = ColorStateList.valueOf(outPalette.textSecondary)

        b.layoutPreviewOutgoingBubble.setPadding(padH, padV, padH, padV)
        b.layoutPreviewOutgoingBubble.background = ChatBubbleStyleManager.createBubbleDrawable(
            context = this,
            isOutgoing = true,
            groupPos = outSecondPos,
            config = config,
            accentColor = accentColor
        )
        b.tvPreviewOutgoingText.textSize = previewTextSize
        b.tvPreviewOutgoingText.setTextColor(outPalette.textPrimary)
        b.tvPreviewOutgoingTime.setTextColor(outPalette.textSecondary)
        b.ivPreviewOutgoingStatus.imageTintList = ColorStateList.valueOf(outPalette.textSecondary)

        if (animate && !PrimeTransitions.areAnimationsDisabled(this)) {
            val interp = FastOutSlowInInterpolator()
            val bubbles = listOf(
                b.layoutPreviewIncomingBubble,
                b.layoutPreviewOutgoingBubbleFirst,
                b.layoutPreviewOutgoingBubble
            )
            bubbles.forEach { bubble ->
                bubble.animate().cancel()
                bubble.alpha = 0.88f
                bubble.animate()
                    .alpha(1.0f)
                    .setDuration(170L)
                    .setInterpolator(interp)
                    .start()
            }
        }
    }

    private fun broadcastBubbleStyleChanged() {
        sendBroadcast(Intent(ChatBubbleStyleManager.ACTION_BUBBLE_STYLE_CHANGED).setPackage(packageName))
        sendBroadcast(Intent(ChatBubbleStyleManager.ACTION_BUBBLE_RADIUS_CHANGED).setPackage(packageName))
    }

    private fun styleBubbleControlChip(chip: Chip, selected: Boolean, accentColor: Int, isDark: Boolean) {
        val density = resources.displayMetrics.density
        if (selected) {
            chip.chipBackgroundColor = ColorStateList.valueOf(
                ColorUtils.setAlphaComponent(accentColor, if (isDark) 72 else 36)
            )
            chip.setTextColor(accentColor)
            chip.chipStrokeColor = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, 140))
            chip.chipStrokeWidth = 1f * density
        } else {
            chip.chipBackgroundColor = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.prime_base))
            chip.setTextColor(ContextCompat.getColor(this, R.color.prime_text_primary))
            chip.chipStrokeColor = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.prime_divider))
            chip.chipStrokeWidth = 1f * density
        }
    }

    private fun applySegmentedSelection(
        buttons: List<Pair<MaterialButton, Boolean>>,
        accentColor: Int,
        onAccent: Int,
        unselectedColor: Int
    ) {
        val activeList = ColorStateList.valueOf(accentColor)
        val transparentList = ColorStateList.valueOf(Color.TRANSPARENT)
        for ((btn, selected) in buttons) {
            btn.tag = "do_not_tint"
            btn.backgroundTintList = if (selected) activeList else transparentList
            btn.setTextColor(if (selected) onAccent else unselectedColor)
        }
    }

    private fun setupBubbleCustomizationSection() {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
        val unselectedColor = ContextCompat.getColor(this, R.color.prime_text_secondary)

        fun refreshResetAllButton() {
            val config = ChatBubbleStyleManager.getConfig(this)
            b.btnResetAllBubbleStyles.visibility = if (config.isDefault()) View.GONE else View.VISIBLE
        }

        fun refreshGlassVisibility(config: ChatBubbleStyleManager.BubbleStyleConfig) {
            val showGlass = config.style == ChatBubbleStyleManager.BubbleStyle.GLASS ||
                config.incomingTint == ChatBubbleStyleManager.IncomingBubbleTint.TRANSLUCENT
            b.layoutGlassOpacitySection.visibility = if (showGlass) View.VISIBLE else View.GONE
        }

        fun renderOutgoingSwatches(selectedOverride: Int) {
            val density = resources.displayMetrics.density
            val dp40 = (40 * density).toInt()
            val dp8 = (8 * density).toInt()
            val strokeDefault = ContextCompat.getColor(this, R.color.prime_divider)
            val activeRingDark = ContextCompat.getColor(this, R.color.prime_text_primary)

            b.layoutOutgoingColorSwatches.tag = "do_not_tint"
            b.layoutOutgoingColorSwatches.removeAllViews()

            val isAuto = selectedOverride == 0
            val autoBtn = MaterialButton(this).apply {
                tag = "do_not_tint"
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp40
                ).apply { marginEnd = dp8 }
                insetTop = 0
                insetBottom = 0
                minWidth = 0
                minimumWidth = 0
                setPadding((14 * density).toInt(), 0, (14 * density).toInt(), 0)
                cornerRadius = dp40 / 2
                text = getString(R.string.settings_chat_bubble_outgoing_color_auto)
                isAllCaps = false
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                backgroundTintList = ColorStateList.valueOf(
                    if (isAuto) accentColor else ContextCompat.getColor(this@SettingsChatActivity, R.color.prime_base)
                )
                setTextColor(
                    if (isAuto) onAccent else ContextCompat.getColor(this@SettingsChatActivity, R.color.prime_text_primary)
                )
                strokeColor = ColorStateList.valueOf(if (isAuto) accentColor else strokeDefault)
                strokeWidth = (1 * density).toInt()
                setOnClickListener {
                    ChatBubbleStyleManager.setOutgoingColorOverride(this@SettingsChatActivity, 0)
                    renderOutgoingSwatches(0)
                    refreshResetAllButton()
                    updateThemeChatPreview()
                    broadcastBubbleStyleChanged()
                }
            }
            b.layoutOutgoingColorSwatches.addView(autoBtn)

            ColorAccentManager.PRESET_COLORS.forEach { preset ->
                val swatchColor = if (isDark) preset.darkColor else preset.lightColor
                val isSelected = selectedOverride != 0 &&
                    (selectedOverride == swatchColor || selectedOverride == preset.lightColor || selectedOverride == preset.darkColor)
                val swatchBtn = MaterialButton(this).apply {
                    tag = "do_not_tint"
                    layoutParams = LinearLayout.LayoutParams(dp40, dp40).apply { marginEnd = dp8 }
                    insetTop = 0
                    insetBottom = 0
                    minWidth = 0
                    minimumWidth = 0
                    cornerRadius = dp40 / 2
                    backgroundTintList = ColorStateList.valueOf(swatchColor)
                    if (isSelected) {
                        val ringColor = if (ChatBubbleStyleManager.isLightColor(swatchColor)) activeRingDark else Color.WHITE
                        strokeColor = ColorStateList.valueOf(ringColor)
                        strokeWidth = (2.5f * density).toInt()
                    } else {
                        strokeColor = ColorStateList.valueOf(strokeDefault)
                        strokeWidth = (1 * density).toInt()
                    }
                    setOnClickListener {
                        ChatBubbleStyleManager.setOutgoingColorOverride(this@SettingsChatActivity, swatchColor)
                        renderOutgoingSwatches(swatchColor)
                        refreshResetAllButton()
                        updateThemeChatPreview()
                        broadcastBubbleStyleChanged()
                    }
                }
                b.layoutOutgoingColorSwatches.addView(swatchBtn)
            }

            val isCustomOther = selectedOverride != 0 && ColorAccentManager.PRESET_COLORS.none {
                it.lightColor == selectedOverride || it.darkColor == selectedOverride
            }
            val pickerBtn = MaterialButton(this).apply {
                tag = "do_not_tint"
                layoutParams = LinearLayout.LayoutParams(dp40, dp40)
                insetTop = 0
                insetBottom = 0
                minWidth = 0
                minimumWidth = 0
                cornerRadius = dp40 / 2
                contentDescription = getString(R.string.settings_chat_bubble_outgoing_color_custom_cd)
                setIconResource(R.drawable.ic_pipette)
                iconSize = (18 * density).toInt()
                iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
                iconPadding = 0
                val bgCol = if (isCustomOther) selectedOverride else ContextCompat.getColor(this@SettingsChatActivity, R.color.prime_base)
                val fgCol = if (isCustomOther) {
                    ColorAccentManager.getOnAccentColor(selectedOverride)
                } else {
                    ContextCompat.getColor(this@SettingsChatActivity, R.color.prime_text_primary)
                }
                backgroundTintList = ColorStateList.valueOf(bgCol)
                iconTint = ColorStateList.valueOf(fgCol)
                strokeColor = ColorStateList.valueOf(if (isCustomOther) fgCol else strokeDefault)
                strokeWidth = if (isCustomOther) (2 * density).toInt() else (1 * density).toInt()
                setOnClickListener {
                    showCustomOutgoingColorPicker { chosen ->
                        ChatBubbleStyleManager.setOutgoingColorOverride(this@SettingsChatActivity, chosen)
                        renderOutgoingSwatches(chosen)
                        refreshResetAllButton()
                        updateThemeChatPreview()
                        broadcastBubbleStyleChanged()
                    }
                }
            }
            b.layoutOutgoingColorSwatches.addView(pickerBtn)
        }

        val initialConfig = ChatBubbleStyleManager.getConfig(this)

        // 1. Style chips
        val styleEntries = listOf(
            ChatBubbleStyleManager.BubbleStyle.CLASSIC to R.string.settings_chat_bubble_style_classic,
            ChatBubbleStyleManager.BubbleStyle.GLASS to R.string.settings_chat_bubble_style_glass,
            ChatBubbleStyleManager.BubbleStyle.GRADIENT to R.string.settings_chat_bubble_style_gradient,
            ChatBubbleStyleManager.BubbleStyle.OUTLINED to R.string.settings_chat_bubble_style_outlined
        )
        b.chipGroupBubbleStyle.removeAllViews()
        styleEntries.forEach { (style, labelRes) ->
            val selected = initialConfig.style == style
            val chip = Chip(this).apply {
                id = View.generateViewId()
                tag = style.key
                text = getString(labelRes)
                isCheckable = true
                isClickable = true
                isChecked = selected
                styleBubbleControlChip(this, selected, accentColor, isDark)
                setOnClickListener { b.chipGroupBubbleStyle.check(id) }
            }
            b.chipGroupBubbleStyle.addView(chip)
        }
        b.chipGroupBubbleStyle.setOnCheckedStateChangeListener { group, checkedIds ->
            val checkedId = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            val chip = group.findViewById<Chip>(checkedId) ?: return@setOnCheckedStateChangeListener
            val chosen = ChatBubbleStyleManager.BubbleStyle.fromKey(chip.tag as? String)
            ChatBubbleStyleManager.setBubbleStyle(this, chosen)
            for (i in 0 until group.childCount) {
                val c = group.getChildAt(i) as? Chip ?: continue
                styleBubbleControlChip(c, c.id == checkedId, accentColor, isDark)
            }
            refreshGlassVisibility(ChatBubbleStyleManager.getConfig(this))
            refreshResetAllButton()
            updateThemeChatPreview()
            broadcastBubbleStyleChanged()
        }

        // 2. Glass opacity slider
        val updateGlassOpacityUi = { opacity: Int ->
            b.tvGlassOpacityValue.text = getString(R.string.settings_percent_format, opacity)
            b.btnResetGlassOpacity.visibility =
                if (opacity != ChatBubbleStyleManager.DEFAULT_GLASS_OPACITY) View.VISIBLE else View.GONE
        }
        b.sliderGlassOpacity.value = initialConfig.glassOpacityPercent.toFloat()
        updateGlassOpacityUi(initialConfig.glassOpacityPercent)
        refreshGlassVisibility(initialConfig)

        b.btnResetGlassOpacity.setOnClickListener {
            val def = ChatBubbleStyleManager.DEFAULT_GLASS_OPACITY
            ChatBubbleStyleManager.setGlassOpacityPercent(this, def)
            b.sliderGlassOpacity.value = def.toFloat()
            updateGlassOpacityUi(def)
            refreshResetAllButton()
            updateThemeChatPreview()
            broadcastBubbleStyleChanged()
        }
        b.sliderGlassOpacity.addOnChangeListener { _, value, fromUser ->
            val opacity = value.toInt()
            updateGlassOpacityUi(opacity)
            if (fromUser) {
                ChatBubbleStyleManager.setGlassOpacityPercent(this, opacity)
                refreshResetAllButton()
                updateThemeChatPreview(animate = false)
                broadcastBubbleStyleChanged()
            }
        }

        // 3. Bubble corner radius
        val updateBubbleRadiusUi = { percent: Int ->
            b.tvBubbleRadiusValue.text = getString(R.string.settings_percent_format, percent)
            b.btnResetBubbleRadius.visibility =
                if (percent != ChatBubbleStyleManager.DEFAULT_RADIUS_PERCENT) View.VISIBLE else View.GONE
        }
        b.sliderBubbleRadius.value = initialConfig.radiusPercent.toFloat()
        updateBubbleRadiusUi(initialConfig.radiusPercent)

        b.btnResetBubbleRadius.setOnClickListener {
            val def = ChatBubbleStyleManager.DEFAULT_RADIUS_PERCENT
            ChatBubbleStyleManager.setBubbleRadiusPercent(this, def)
            b.sliderBubbleRadius.value = def.toFloat()
            updateBubbleRadiusUi(def)
            refreshResetAllButton()
            updateThemeChatPreview()
            broadcastBubbleStyleChanged()
        }
        b.sliderBubbleRadius.addOnChangeListener { _, value, fromUser ->
            val percent = value.toInt()
            updateBubbleRadiusUi(percent)
            if (fromUser) {
                ChatBubbleStyleManager.setBubbleRadiusPercent(this, percent)
                refreshResetAllButton()
                updateThemeChatPreview(animate = false)
                broadcastBubbleStyleChanged()
            }
        }

        // 4. Tail mode segmented pill
        val updateTailModeUi = { mode: ChatBubbleStyleManager.BubbleTailMode ->
            applySegmentedSelection(
                listOf(
                    b.btnTailModeGroup to (mode == ChatBubbleStyleManager.BubbleTailMode.GROUP),
                    b.btnTailModeAll to (mode == ChatBubbleStyleManager.BubbleTailMode.ALL),
                    b.btnTailModeNone to (mode == ChatBubbleStyleManager.BubbleTailMode.NONE)
                ),
                accentColor, onAccent, unselectedColor
            )
        }
        updateTailModeUi(initialConfig.tailMode)
        listOf(
            b.btnTailModeGroup to ChatBubbleStyleManager.BubbleTailMode.GROUP,
            b.btnTailModeAll to ChatBubbleStyleManager.BubbleTailMode.ALL,
            b.btnTailModeNone to ChatBubbleStyleManager.BubbleTailMode.NONE
        ).forEach { (btn, mode) ->
            btn.setOnClickListener {
                if (ChatBubbleStyleManager.getConfig(this).tailMode != mode) {
                    ChatBubbleStyleManager.setBubbleTailMode(this, mode)
                    updateTailModeUi(mode)
                    refreshResetAllButton()
                    updateThemeChatPreview()
                    broadcastBubbleStyleChanged()
                }
            }
        }

        // 5. Grouping & Border switches
        b.switchBubbleGrouping.isChecked = initialConfig.groupingEnabled
        b.switchBubbleGrouping.setOnCheckedChangeListener { _, isChecked ->
            ChatBubbleStyleManager.setGroupingEnabled(this, isChecked)
            refreshResetAllButton()
            updateThemeChatPreview()
            broadcastBubbleStyleChanged()
        }
        b.rowBubbleGrouping.setOnClickListener { b.switchBubbleGrouping.toggle() }

        b.switchBubbleBorder.isChecked = initialConfig.borderEnabled
        b.switchBubbleBorder.setOnCheckedChangeListener { _, isChecked ->
            ChatBubbleStyleManager.setBorderEnabled(this, isChecked)
            refreshResetAllButton()
            updateThemeChatPreview()
            broadcastBubbleStyleChanged()
        }
        b.rowBubbleBorder.setOnClickListener { b.switchBubbleBorder.toggle() }

        // 6. Text size slider
        val updateTextSizeUi = { sizeSp: Int ->
            b.tvBubbleTextSizeValue.text = getString(R.string.settings_sp_format, sizeSp)
            b.btnResetBubbleTextSize.visibility =
                if (sizeSp != ChatBubbleStyleManager.DEFAULT_TEXT_SIZE_SP) View.VISIBLE else View.GONE
        }
        b.sliderBubbleTextSize.value = initialConfig.textSizeSp.toFloat()
        updateTextSizeUi(initialConfig.textSizeSp)

        b.btnResetBubbleTextSize.setOnClickListener {
            val def = ChatBubbleStyleManager.DEFAULT_TEXT_SIZE_SP
            ChatBubbleStyleManager.setTextSizeSp(this, def)
            b.sliderBubbleTextSize.value = def.toFloat()
            updateTextSizeUi(def)
            refreshResetAllButton()
            updateThemeChatPreview()
            broadcastBubbleStyleChanged()
        }
        b.sliderBubbleTextSize.addOnChangeListener { _, value, fromUser ->
            val sizeSp = value.toInt()
            updateTextSizeUi(sizeSp)
            if (fromUser) {
                ChatBubbleStyleManager.setTextSizeSp(this, sizeSp)
                refreshResetAllButton()
                updateThemeChatPreview(animate = false)
                broadcastBubbleStyleChanged()
            }
        }

        // 7. Density segmented pill
        val updateDensityUi = { densityMode: ChatBubbleStyleManager.BubbleDensity ->
            applySegmentedSelection(
                listOf(
                    b.btnDensityCompact to (densityMode == ChatBubbleStyleManager.BubbleDensity.COMPACT),
                    b.btnDensityNormal to (densityMode == ChatBubbleStyleManager.BubbleDensity.NORMAL),
                    b.btnDensitySpacious to (densityMode == ChatBubbleStyleManager.BubbleDensity.SPACIOUS)
                ),
                accentColor, onAccent, unselectedColor
            )
        }
        updateDensityUi(initialConfig.density)
        listOf(
            b.btnDensityCompact to ChatBubbleStyleManager.BubbleDensity.COMPACT,
            b.btnDensityNormal to ChatBubbleStyleManager.BubbleDensity.NORMAL,
            b.btnDensitySpacious to ChatBubbleStyleManager.BubbleDensity.SPACIOUS
        ).forEach { (btn, densityMode) ->
            btn.setOnClickListener {
                if (ChatBubbleStyleManager.getConfig(this).density != densityMode) {
                    ChatBubbleStyleManager.setDensity(this, densityMode)
                    updateDensityUi(densityMode)
                    refreshResetAllButton()
                    updateThemeChatPreview()
                    broadcastBubbleStyleChanged()
                }
            }
        }

        // 8. Outgoing color swatches
        renderOutgoingSwatches(initialConfig.outgoingColorOverride)

        // 9. Incoming tint segmented pill
        val updateIncomingTintUi = { tintMode: ChatBubbleStyleManager.IncomingBubbleTint ->
            applySegmentedSelection(
                listOf(
                    b.btnIncomingTintNeutral to (tintMode == ChatBubbleStyleManager.IncomingBubbleTint.NEUTRAL),
                    b.btnIncomingTintTinted to (tintMode == ChatBubbleStyleManager.IncomingBubbleTint.TINTED),
                    b.btnIncomingTintTranslucent to (tintMode == ChatBubbleStyleManager.IncomingBubbleTint.TRANSLUCENT)
                ),
                accentColor, onAccent, unselectedColor
            )
        }
        updateIncomingTintUi(initialConfig.incomingTint)
        listOf(
            b.btnIncomingTintNeutral to ChatBubbleStyleManager.IncomingBubbleTint.NEUTRAL,
            b.btnIncomingTintTinted to ChatBubbleStyleManager.IncomingBubbleTint.TINTED,
            b.btnIncomingTintTranslucent to ChatBubbleStyleManager.IncomingBubbleTint.TRANSLUCENT
        ).forEach { (btn, tintMode) ->
            btn.setOnClickListener {
                if (ChatBubbleStyleManager.getConfig(this).incomingTint != tintMode) {
                    ChatBubbleStyleManager.setIncomingTint(this, tintMode)
                    updateIncomingTintUi(tintMode)
                    refreshGlassVisibility(ChatBubbleStyleManager.getConfig(this))
                    refreshResetAllButton()
                    updateThemeChatPreview()
                    broadcastBubbleStyleChanged()
                }
            }
        }

        // 10. Reset all
        refreshResetAllButton()
        b.btnResetAllBubbleStyles.setOnClickListener {
            ChatBubbleStyleManager.resetAll(this)
            val def = ChatBubbleStyleManager.getConfig(this)

            for (i in 0 until b.chipGroupBubbleStyle.childCount) {
                val c = b.chipGroupBubbleStyle.getChildAt(i) as? Chip ?: continue
                val matches = (c.tag as? String) == def.style.key
                if (matches) b.chipGroupBubbleStyle.check(c.id)
                styleBubbleControlChip(c, matches, accentColor, isDark)
            }
            b.sliderGlassOpacity.value = def.glassOpacityPercent.toFloat()
            updateGlassOpacityUi(def.glassOpacityPercent)
            refreshGlassVisibility(def)

            b.sliderBubbleRadius.value = def.radiusPercent.toFloat()
            updateBubbleRadiusUi(def.radiusPercent)

            updateTailModeUi(def.tailMode)
            b.switchBubbleGrouping.isChecked = def.groupingEnabled
            b.switchBubbleBorder.isChecked = def.borderEnabled

            b.sliderBubbleTextSize.value = def.textSizeSp.toFloat()
            updateTextSizeUi(def.textSizeSp)

            updateDensityUi(def.density)
            renderOutgoingSwatches(0)
            updateIncomingTintUi(def.incomingTint)

            refreshResetAllButton()
            updateThemeChatPreview()
            broadcastBubbleStyleChanged()
        }

        updateThemeChatPreview(animate = false)
    }

    private fun showCustomOutgoingColorPicker(onColorSelected: (Int) -> Unit) {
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

        val dialog = MaterialAlertDialogBuilder(this, R.style.Theme_Prime_AlertDialog)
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
                        .setInterpolator(FastOutSlowInInterpolator())
                        .start()
                }
            }
        }
        dialog.setOnDismissListener {
            setBlurAutoUpdateSafe(blurCard, false)
        }

        val initialOverride = ChatBubbleStyleManager.getConfig(this).outgoingColorOverride
        var selectedColorInt = if (initialOverride != 0) {
            initialOverride
        } else {
            ColorAccentManager.getCurrentAccentColor(this)
        }
        var isInternalChange = false

        fun updateDialogColors(color: Int) {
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

        updateDialogColors(selectedColorInt)

        dialogBinding.spectrumView.setOnColorChangedListener { color ->
            selectedColorInt = color
            updateDialogColors(color)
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
                    selectedColorInt = color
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
                    val color = Color.parseColor(s.toString())
                    selectedColorInt = color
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
                selectedColorInt = Color.parseColor(hex)
            } catch (_: Exception) {}

            onColorSelected(selectedColorInt)
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun setupAvatarRadiusSection() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val savedPercent = sharedPrefs.getInt("settings_avatar_radius_percent", 50)
        b.sliderAvatarRadius.value = savedPercent.toFloat().coerceIn(0f, 100f)

        val currentUser = sharedPrefs.getString("current_user", "") ?: ""
        val myAvatar = sharedPrefs.getString("my_avatar", null)
            ?: sharedPrefs.getString("my_local_avatar", null)
            ?: sharedPrefs.getString("my_avatar_uri", null)
            ?: sharedPrefs.getString("${currentUser}_avatar", null)
        val myName = AvatarManager.getMyDisplayName(this).ifBlank { getString(R.string.settings_default_user) }

        if (!myAvatar.isNullOrEmpty()) {
            b.ivAvatarPreviewImage.visibility = View.VISIBLE
            b.tvAvatarPreviewInitials.visibility = View.GONE
            loadAvatarIntoView(this, myAvatar, b.ivAvatarPreviewImage, myName)
        } else {
            b.ivAvatarPreviewImage.visibility = View.GONE
            b.tvAvatarPreviewInitials.visibility = View.VISIBLE
            b.tvAvatarPreviewInitials.text = myName.take(1).uppercase()
        }

        val density = resources.displayMetrics.density
        val viewSizePx = (48 * density).toInt()
        b.layoutAvatarPreviewBg.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 16 * density
            setColor(ContextCompat.getColor(this@SettingsChatActivity, R.color.prime_base))
        }

        val updateAvatarPreview = { percent: Int ->
            b.tvAvatarRadiusValue.text = getString(R.string.settings_percent_format, percent)
            val radiusPx = getAvatarCornerRadiusPx(this, viewSizePx)

            if (b.tvAvatarPreviewInitials.visibility == View.VISIBLE) {
                b.tvAvatarPreviewInitials.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = radiusPx.toFloat()
                    setColor(ColorAccentManager.getAvatarColor(myName))
                }
            }

            b.ivAvatarPreviewImage.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, radiusPx.toFloat())
                }
            }
            b.ivAvatarPreviewImage.clipToOutline = true
            b.ivAvatarPreviewImage.invalidateOutline()
            updateThemeChatPreview()
        }

        val updateResetVisibility = { percent: Int ->
            b.btnResetAvatarRadius.visibility = if (percent != 50) View.VISIBLE else View.GONE
        }

        updateResetVisibility(savedPercent)
        updateAvatarPreview(savedPercent)

        b.btnResetAvatarRadius.setOnClickListener {
            sharedPrefs.edit().putInt("settings_avatar_radius_percent", 50).apply()
            b.sliderAvatarRadius.value = 50f
            AvatarManager.clearAvatarRadiusCache()
            updateAvatarPreview(50)
            updateResetVisibility(50)
            sendBroadcast(Intent("com.messenger.prime.AVATAR_RADIUS_CHANGED").setPackage(packageName))
        }

        b.sliderAvatarRadius.addOnChangeListener { _, value, fromUser ->
            val percent = value.toInt()
            sharedPrefs.edit().putInt("settings_avatar_radius_percent", percent).apply()
            AvatarManager.clearAvatarRadiusCache()
            updateAvatarPreview(percent)
            updateResetVisibility(percent)
            if (fromUser) {
                sendBroadcast(Intent("com.messenger.prime.AVATAR_RADIUS_CHANGED").setPackage(packageName))
            }
        }
    }

    private fun setupChatStyleSection() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        var currentStyle = sharedPrefs.getString("settings_chat_header_style", "block") ?: "block"
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)

        val onAccent = ColorAccentManager.getOnAccentColor(accentColor)

        b.vPreviewTopFog.background = null
        b.vPreviewTopFog.visibility = View.GONE
        b.btnChatStyleBlock.tag = "do_not_tint"
        b.btnChatStyleNoBlock.tag = "do_not_tint"

        val updateChatStyleUi = { style: String ->
            currentStyle = style
            val isBlock = style == "block"

            val activeColorStateList = ColorStateList.valueOf(accentColor)
            val transparentColorStateList = ColorStateList.valueOf(Color.TRANSPARENT)
            val secondaryTextColor = ContextCompat.getColor(this, R.color.prime_text_secondary)

            b.btnChatStyleBlock.backgroundTintList = if (isBlock) activeColorStateList else transparentColorStateList
            b.btnChatStyleBlock.setTextColor(if (isBlock) onAccent else secondaryTextColor)

            b.btnChatStyleNoBlock.backgroundTintList = if (!isBlock) activeColorStateList else transparentColorStateList
            b.btnChatStyleNoBlock.setTextColor(if (!isBlock) onAccent else secondaryTextColor)

            if (isBlock) {
                b.cardHeaderPreviewIsland.setCardBackgroundColor(
                    ContextCompat.getColor(this, R.color.prime_surface)
                )
                b.cardHeaderPreviewIsland.strokeWidth = 0
                b.cardHeaderPreviewIsland.cardElevation = 2 * resources.displayMetrics.density
            } else {
                b.cardHeaderPreviewIsland.setCardBackgroundColor(Color.TRANSPARENT)
                b.cardHeaderPreviewIsland.strokeWidth = 0
                b.cardHeaderPreviewIsland.cardElevation = 0f
            }

            val blockAlpha = if (isBlock) 1.0f else 0.4f
            b.tvTitleBottomBarRadius.alpha = blockAlpha
            b.tvBottomBarRadiusValue.alpha = blockAlpha
            b.btnResetBottomBarRadius.isEnabled = isBlock
            b.btnResetBottomBarRadius.alpha = blockAlpha
            b.sliderBottomBarRadius.isEnabled = isBlock
            b.sliderBottomBarRadius.alpha = blockAlpha
            b.cardBottomBarPreviewBlock.alpha = blockAlpha
        }

        updateChatStyleUi(currentStyle)

        b.btnChatStyleBlock.setOnClickListener {
            if (currentStyle != "block") {
                sharedPrefs.edit().putString("settings_chat_header_style", "block").apply()
                updateChatStyleUi("block")
                sendBroadcast(Intent("com.messenger.prime.CHAT_UI_RADIUS_CHANGED").setPackage(packageName))
            }
        }

        b.btnChatStyleNoBlock.setOnClickListener {
            if (currentStyle != "no_block") {
                sharedPrefs.edit().putString("settings_chat_header_style", "no_block").apply()
                updateChatStyleUi("no_block")
                sendBroadcast(Intent("com.messenger.prime.CHAT_UI_RADIUS_CHANGED").setPackage(packageName))
            }
        }
    }

    private fun setupPartnerInfoOpenModeSection() {
        val sec = b.cardPartnerInfoOpenModeSection
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        var currentMode = sharedPrefs.getString("settings_partner_info_open_mode", "drag") ?: "drag"
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val onAccent = ColorAccentManager.getOnAccentColor(accentColor)

        sec.tvTitlePartnerInfoOpenMode.setTextColor(accentColor)
        sec.ivPreviewGestureIcon.imageTintList = ColorStateList.valueOf(accentColor)
        sec.tvPreviewGestureHint.setTextColor(accentColor)
        sec.vPreviewOutgoingBubble.backgroundTintList = ColorStateList.valueOf(accentColor)
        sec.vPreviewOutgoingBubble.setTextColor(onAccent)
        sec.btnPartnerInfoModeDrag.tag = "do_not_tint"
        sec.btnPartnerInfoModeSwipe.tag = "do_not_tint"

        var isAnimationRunning = false
        val runPreviewAnimation = { mode: String ->
            val chatFg = sec.vPreviewChatForeground
            val chatHeader = sec.vPreviewChatHeader
            if (!isAnimationRunning && !PrimeTransitions.areAnimationsDisabled(this)) {
                isAnimationRunning = true
                chatFg.animate().cancel()
                chatHeader.animate().cancel()

                chatFg.translationX = 0f
                chatFg.scaleX = 1f
                chatFg.scaleY = 1f
                chatFg.alpha = 1f
                chatHeader.translationY = 0f

                if (mode == "swipe") {
                    val targetX = -chatFg.width.toFloat() * 0.45f
                    chatFg.animate()
                        .translationX(if (targetX != 0f) targetX else -160f)
                        .scaleX(0.96f)
                        .scaleY(0.96f)
                        .alpha(0.7f)
                        .setDuration(420)
                        .setInterpolator(DecelerateInterpolator())
                        .withEndAction {
                            if (isFinishing || isDestroyed) return@withEndAction
                            chatFg.postDelayed({
                                if (isFinishing || isDestroyed) return@postDelayed
                                chatFg.animate()
                                    .translationX(0f)
                                    .scaleX(1.0f)
                                    .scaleY(1.0f)
                                    .alpha(1.0f)
                                    .setDuration(380)
                                    .setInterpolator(DecelerateInterpolator())
                                    .withEndAction { isAnimationRunning = false }
                                    .start()
                            }, 450)
                        }
                        .start()
                } else {
                    val density = resources.displayMetrics.density
                    chatHeader.animate()
                        .translationY(22f * density)
                        .setDuration(380)
                        .setInterpolator(DecelerateInterpolator())
                        .withEndAction {
                            if (isFinishing || isDestroyed) return@withEndAction
                            chatHeader.postDelayed({
                                if (isFinishing || isDestroyed) return@postDelayed
                                chatHeader.animate()
                                    .translationY(0f)
                                    .setDuration(340)
                                    .setInterpolator(DecelerateInterpolator())
                                    .withEndAction { isAnimationRunning = false }
                                    .start()
                            }, 450)
                        }
                        .start()
                }
            }
        }

        val updateModeUi = { mode: String, triggerAnim: Boolean ->
            currentMode = mode
            val isDrag = mode == "drag"

            val activeColorStateList = ColorStateList.valueOf(accentColor)
            val transparentColorStateList = ColorStateList.valueOf(Color.TRANSPARENT)
            val unselectedTextColor = ContextCompat.getColor(this, R.color.prime_text_secondary)

            sec.btnPartnerInfoModeDrag.backgroundTintList = if (isDrag) activeColorStateList else transparentColorStateList
            sec.btnPartnerInfoModeDrag.setTextColor(if (isDrag) onAccent else unselectedTextColor)

            sec.btnPartnerInfoModeSwipe.backgroundTintList = if (!isDrag) activeColorStateList else transparentColorStateList
            sec.btnPartnerInfoModeSwipe.setTextColor(if (!isDrag) onAccent else unselectedTextColor)

            if (isDrag) {
                sec.tvPreviewGestureHint.text = getString(R.string.settings_chat_partner_info_hint_drag)
                sec.ivPreviewGestureIcon.setImageResource(R.drawable.ic_arrow_back)
                sec.ivPreviewGestureIcon.rotation = -90f
                b.cardPartnerInfoSection.alpha = 1.0f
                b.cardPartnerInfoSection.isClickable = true
                b.switchPartnerInfo.isEnabled = true
                b.switchPartnerInfo.isChecked = sharedPrefs.getBoolean("settings_partner_info_enabled", true)
                b.tvSubtitlePartnerInfo.text = getString(R.string.settings_chat_partner_info_desc_drag)
            } else {
                sec.tvPreviewGestureHint.text = getString(R.string.settings_chat_partner_info_hint_swipe)
                sec.ivPreviewGestureIcon.setImageResource(R.drawable.ic_arrow_back)
                sec.ivPreviewGestureIcon.rotation = 0f
                b.cardPartnerInfoSection.alpha = 0.45f
                b.cardPartnerInfoSection.isClickable = false
                b.switchPartnerInfo.isEnabled = false
                b.switchPartnerInfo.isChecked = false
                b.tvSubtitlePartnerInfo.text = getString(R.string.settings_chat_partner_info_unavailable)
            }

            if (triggerAnim) {
                sec.vPreviewChatForeground.post { runPreviewAnimation(mode) }
            }
        }

        updateModeUi(currentMode, false)
        sec.vPreviewChatForeground.post { runPreviewAnimation(currentMode) }

        sec.btnPartnerInfoModeDrag.setOnClickListener {
            if (currentMode != "drag") {
                sharedPrefs.edit().putString("settings_partner_info_open_mode", "drag").apply()
                updateModeUi("drag", true)
            }
        }

        sec.btnPartnerInfoModeSwipe.setOnClickListener {
            if (currentMode != "swipe") {
                sharedPrefs.edit().putString("settings_partner_info_open_mode", "swipe").apply()
                updateModeUi("swipe", true)
            }
        }

        sec.btnResetPartnerInfoOpenMode.setOnClickListener {
            if (currentMode != "drag") {
                sharedPrefs.edit().putString("settings_partner_info_open_mode", "drag").apply()
                updateModeUi("drag", true)
            }
        }
    }

    private fun setupPartnerInfoSection() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val openMode = sharedPrefs.getString("settings_partner_info_open_mode", "drag") ?: "drag"
        val isEnabled = sharedPrefs.getBoolean("settings_partner_info_enabled", true)

        if (openMode == "swipe") {
            b.switchPartnerInfo.isChecked = false
            b.switchPartnerInfo.isEnabled = false
            b.cardPartnerInfoSection.alpha = 0.45f
            b.cardPartnerInfoSection.isClickable = false
            b.tvSubtitlePartnerInfo.text = getString(R.string.settings_chat_partner_info_unavailable)
        } else {
            b.switchPartnerInfo.isChecked = isEnabled
            b.switchPartnerInfo.isEnabled = true
            b.cardPartnerInfoSection.alpha = 1.0f
            b.cardPartnerInfoSection.isClickable = true
            b.tvSubtitlePartnerInfo.text = getString(R.string.settings_chat_partner_info_desc_drag)
        }

        b.switchPartnerInfo.setOnCheckedChangeListener { _, isChecked ->
            if (b.switchPartnerInfo.isEnabled) {
                sharedPrefs.edit().putBoolean("settings_partner_info_enabled", isChecked).apply()
            }
        }
        b.cardPartnerInfoSection.setOnClickListener {
            if (b.switchPartnerInfo.isEnabled) {
                b.switchPartnerInfo.toggle()
            }
        }
    }

    private fun setupM3EShapesChatSection() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        b.switchM3EShapesChat.isChecked = sharedPrefs.getBoolean("m3e_shapes_chat_enabled", true)
        b.switchM3EShapesChat.setOnCheckedChangeListener { _, isChecked ->
            sharedPrefs.edit().putBoolean("m3e_shapes_chat_enabled", isChecked).apply()
            sendBroadcast(Intent("com.messenger.prime.CHAT_UI_RADIUS_CHANGED").setPackage(packageName))
        }
        b.rowM3EShapesChat.setOnClickListener { b.switchM3EShapesChat.toggle() }
    }

    private fun setupMediaPipSection() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        b.switchMediaPip.isChecked = sharedPrefs.getBoolean("media_player_pip_enabled", true)
        b.switchMediaPip.setOnCheckedChangeListener { _, isChecked ->
            sharedPrefs.edit().putBoolean("media_player_pip_enabled", isChecked).apply()
        }
        b.rowMediaPip.setOnClickListener { b.switchMediaPip.toggle() }
    }

    private fun setupBottomBarRadiusSection() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentRadius = sharedPrefs.getInt(
            "settings_chat_ui_radius_dp",
            sharedPrefs.getInt("settings_bottom_bar_radius_dp", 24)
        )
        val density = resources.displayMetrics.density

        b.layoutBottomBarPreviewBg.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 16 * density
            setColor(ContextCompat.getColor(this@SettingsChatActivity, R.color.prime_base))
        }
        b.cardHeaderPreviewInput.strokeWidth = 0
        b.cardBottomBarPreviewInput.strokeWidth = 0

        val updatePreview = { radiusDp: Int ->
            val percent = Math.round((radiusDp / 36f) * 100)
            b.tvBottomBarRadiusValue.text = getString(R.string.settings_percent_format, percent)
            val radiusPx = radiusDp * density
            b.cardHeaderPreviewInput.radius = radiusPx
            b.cardBottomBarPreviewInput.radius = radiusPx
            b.cardHeaderPreviewIsland.radius = radiusPx
        }

        val updateResetVisibility = { radiusDp: Int ->
            b.btnResetBottomBarRadius.visibility = if (radiusDp != 24) View.VISIBLE else View.GONE
        }

        updatePreview(currentRadius)
        b.sliderBottomBarRadius.value = currentRadius.coerceIn(0, 36).toFloat()
        updateResetVisibility(currentRadius)

        b.btnResetBottomBarRadius.setOnClickListener {
            sharedPrefs.edit()
                .putInt("settings_chat_ui_radius_dp", 24)
                .putInt("settings_bottom_bar_radius_dp", 24)
                .putInt("settings_top_bar_radius_dp", 24)
                .apply()
            b.sliderBottomBarRadius.value = 24f
            updatePreview(24)
            updateResetVisibility(24)
            sendBroadcast(Intent("com.messenger.prime.CHAT_UI_RADIUS_CHANGED").setPackage(packageName))
            sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
        }

        b.sliderBottomBarRadius.addOnChangeListener { _, value, fromUser ->
            val radiusInt = value.toInt()
            updatePreview(radiusInt)
            updateResetVisibility(radiusInt)
            if (fromUser) {
                sharedPrefs.edit()
                    .putInt("settings_chat_ui_radius_dp", radiusInt)
                    .putInt("settings_bottom_bar_radius_dp", radiusInt)
                    .putInt("settings_top_bar_radius_dp", radiusInt)
                    .apply()
                sendBroadcast(Intent("com.messenger.prime.CHAT_UI_RADIUS_CHANGED").setPackage(packageName))
                sendBroadcast(Intent("com.messenger.prime.NAV_STYLE_CHANGED").setPackage(packageName))
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupVideoMessageSection() {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)

        val savedShape = sharedPrefs.getString("video_message_shape", "50") ?: "50"
        val savedRadiusPercent = sharedPrefs.getInt(
            "video_message_corner_radius",
            VideoNoteShapeHelper.getCornerRadiusPercent(savedShape, 50)
        )
        val savedSizeDp = sharedPrefs.getInt("video_message_size_dp", 180)

        b.layoutVideoNotePreviewBg.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 16 * resources.displayMetrics.density
            setColor(ContextCompat.getColor(this@SettingsChatActivity, R.color.prime_base))
        }

        fun updatePreviewAndLabels(shapeTag: String, radiusPercent: Int, sizeDp: Int) {
            val shapeOption = VideoNoteShapeHelper.AVAILABLE_SHAPES.firstOrNull {
                it.tag.equals(shapeTag, ignoreCase = true)
            }
            val shapeName = if (shapeOption != null) {
                VideoNoteShapeHelper.getDisplayName(this, shapeOption.tag, shapeOption.displayName)
            } else {
                when {
                    radiusPercent >= 50 -> getString(R.string.shape_circle)
                    radiusPercent == 0 -> getString(R.string.shape_square)
                    else -> getString(R.string.settings_percent_format, radiusPercent)
                }
            }
            b.tvVideoShapeValue.text = shapeName

            b.tvVideoCornerRadiusValue.text = when {
                VideoNoteShapeHelper.isM3EShape(shapeTag) -> shapeName
                radiusPercent >= 50 -> getString(R.string.settings_video_corner_circle_format, radiusPercent)
                radiusPercent == 0 -> getString(R.string.settings_video_corner_square)
                else -> getString(R.string.settings_video_corner_squircle_format, radiusPercent)
            }

            val sizePercent = Math.round(((sizeDp - 120f) / (260f - 120f)) * 100)
            b.tvVideoSizeValue.text = getString(R.string.settings_percent_format, sizePercent)

            b.layoutVideoNotePreviewFrame.let { frame ->
                val previewSizePx = (sizeDp * resources.displayMetrics.density).toInt()
                val lp = frame.layoutParams
                if (lp != null && (lp.width != previewSizePx || lp.height != previewSizePx)) {
                    lp.width = previewSizePx
                    lp.height = previewSizePx
                    frame.layoutParams = lp
                }
                VideoNoteShapeHelper.applyShapeToView(frame, shapeTag, radiusPercent)
            }

            val camPad = (sizeDp * 0.24f * resources.displayMetrics.density).toInt()
            b.ivVideoNotePreviewCamera.setPadding(camPad, camPad, camPad, camPad)

            b.pbVideoNotePreviewFrame.let { pb ->
                pb.isBorderProgressMode = true
                pb.isBorderWaveActive = true
                pb.staticShapeType = shapeTag
                pb.setIndicatorColor(accentColor)
                pb.progress = 65
            }
        }

        fun updateResetBtnsVisibility(shapeTag: String, radiusPercent: Int, sizeDp: Int) {
            b.btnResetVideoCorner.visibility = if (shapeTag != "50" || radiusPercent != 50) View.VISIBLE else View.GONE
            b.btnResetVideoSize.visibility = if (sizeDp != 180) View.VISIBLE else View.GONE
        }

        fun styleChip(chip: Chip, selected: Boolean) {
            val bgColor = if (selected) {
                ColorUtils.setAlphaComponent(accentColor, if (isDark) 72 else 36)
            } else {
                ContextCompat.getColor(this, R.color.prime_base)
            }
            chip.chipBackgroundColor = ColorStateList.valueOf(bgColor)
            chip.setTextColor(
                if (selected) accentColor else ContextCompat.getColor(this, R.color.prime_text_primary)
            )
            chip.chipStrokeWidth = 0f
        }

        b.sliderVideoCornerRadius.value = savedRadiusPercent.toFloat().coerceIn(0f, 50f)
        b.sliderVideoSize.value = savedSizeDp.toFloat().coerceIn(120f, 260f)

        b.chipGroupVideoShapes.let { chipGroup ->
            chipGroup.removeAllViews()
            val currentShape = sharedPrefs.getString("video_message_shape", "50") ?: "50"
            VideoNoteShapeHelper.AVAILABLE_SHAPES.forEach { shape ->
                val isSelected = shape.tag.equals(currentShape, ignoreCase = true)
                val chip = Chip(this).apply {
                    id = View.generateViewId()
                    tag = shape.tag
                    text = VideoNoteShapeHelper.getDisplayName(this@SettingsChatActivity, shape.tag, shape.displayName)
                    isCheckable = true
                    isClickable = true
                    isChecked = isSelected
                    styleChip(this, isSelected)
                    setOnClickListener { chipGroup.check(id) }
                }
                chipGroup.addView(chip)
            }

            chipGroup.setOnCheckedStateChangeListener { group, checkedIds ->
                val checkedId = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
                val selectedChip = group.findViewById<Chip>(checkedId) ?: return@setOnCheckedStateChangeListener
                val selectedTag = selectedChip.tag as? String ?: return@setOnCheckedStateChangeListener

                val currentRadius = when (selectedTag) {
                    "0" -> 0
                    "50" -> 50
                    else -> VideoNoteShapeHelper.getCornerRadiusPercent(
                        selectedTag,
                        b.sliderVideoCornerRadius.value.toInt()
                    )
                }
                val currentSize = b.sliderVideoSize.value.toInt()

                sharedPrefs.edit()
                    .putString("video_message_shape", selectedTag)
                    .putInt("video_message_corner_radius", currentRadius)
                    .apply()

                b.sliderVideoCornerRadius.value = currentRadius.toFloat().coerceIn(0f, 50f)
                updatePreviewAndLabels(selectedTag, currentRadius, currentSize)
                updateResetBtnsVisibility(selectedTag, currentRadius, currentSize)

                for (i in 0 until group.childCount) {
                    val child = group.getChildAt(i) as? Chip ?: continue
                    styleChip(child, child.id == checkedId)
                }
            }
        }

        updatePreviewAndLabels(savedShape, savedRadiusPercent, savedSizeDp)
        updateResetBtnsVisibility(savedShape, savedRadiusPercent, savedSizeDp)

        b.btnResetVideoCorner.setOnClickListener {
            sharedPrefs.edit()
                .putInt("video_message_corner_radius", 50)
                .putString("video_message_shape", "50")
                .apply()
            b.sliderVideoCornerRadius.value = 50f
            val currentSize = b.sliderVideoSize.value.toInt()
            updatePreviewAndLabels("50", 50, currentSize)
            updateResetBtnsVisibility("50", 50, currentSize)

            for (i in 0 until b.chipGroupVideoShapes.childCount) {
                val chip = b.chipGroupVideoShapes.getChildAt(i) as? Chip ?: continue
                val matches = chip.tag == "50"
                chip.isChecked = matches
                styleChip(chip, matches)
            }
        }

        b.btnResetVideoSize.setOnClickListener {
            sharedPrefs.edit().putInt("video_message_size_dp", 180).apply()
            b.sliderVideoSize.value = 180f
            val currentShapeTag = sharedPrefs.getString("video_message_shape", "50") ?: "50"
            val currentRadius = b.sliderVideoCornerRadius.value.toInt()
            updatePreviewAndLabels(currentShapeTag, currentRadius, 180)
            updateResetBtnsVisibility(currentShapeTag, currentRadius, 180)
        }

        b.sliderVideoCornerRadius.addOnChangeListener { _, value, fromUser ->
            val radius = value.toInt()
            val currentSize = b.sliderVideoSize.value.toInt()
            if (fromUser) {
                val shapeTag = radius.toString()
                updateResetBtnsVisibility(shapeTag, radius, currentSize)
                sharedPrefs.edit()
                    .putInt("video_message_corner_radius", radius)
                    .putString("video_message_shape", shapeTag)
                    .apply()
                updatePreviewAndLabels(shapeTag, radius, currentSize)

                if (radius in 1..49) {
                    b.chipGroupVideoShapes.clearCheck()
                }
                for (i in 0 until b.chipGroupVideoShapes.childCount) {
                    val chip = b.chipGroupVideoShapes.getChildAt(i) as? Chip ?: continue
                    val tag = chip.tag as? String
                    val matches = (radius >= 50 && tag == "50") || (radius == 0 && tag == "0")
                    chip.isChecked = matches
                    styleChip(chip, matches)
                }
            } else {
                val currentShapeTag = sharedPrefs.getString("video_message_shape", "50") ?: "50"
                updateResetBtnsVisibility(currentShapeTag, radius, currentSize)
            }
        }

        b.sliderVideoSize.addOnChangeListener { _, value, fromUser ->
            val size = value.toInt()
            val currentShapeTag = sharedPrefs.getString("video_message_shape", "50") ?: "50"
            val currentRadius = b.sliderVideoCornerRadius.value.toInt()
            updateResetBtnsVisibility(currentShapeTag, currentRadius, size)
            if (fromUser) {
                sharedPrefs.edit().putInt("video_message_size_dp", size).apply()
                updatePreviewAndLabels(currentShapeTag, currentRadius, size)
            }
        }

        val qualityOptions = arrayOf(
            getString(R.string.settings_camera_quality_low),
            getString(R.string.settings_camera_quality_medium),
            getString(R.string.settings_camera_quality_high)
        )
        var qualityIdx = sharedPrefs.getInt("video_message_quality", 0).coerceIn(0, qualityOptions.lastIndex)
        b.tvVideoQualityValue.text = qualityOptions[qualityIdx]
        b.tvVideoQualityValue.setTextColor(accentColor)
        b.rowVideoQuality.setOnClickListener { v ->
            val menu = PrimePopupMenu.create(this, v)
            qualityOptions.forEachIndexed { index, title ->
                menu.addItem(title, isSelected = (index == qualityIdx)) {
                    qualityIdx = index
                    sharedPrefs.edit().putInt("video_message_quality", index).apply()
                    b.tvVideoQualityValue.text = title
                }
            }
            menu.show()
        }

        val fpsOptions = arrayOf(
            getString(R.string.settings_camera_fps_30),
            getString(R.string.settings_camera_fps_60_smooth)
        )
        var fpsIdx = sharedPrefs.getInt("video_message_fps", 0).coerceIn(0, fpsOptions.lastIndex)
        b.tvVideoFpsValue.text = fpsOptions[fpsIdx]
        b.tvVideoFpsValue.setTextColor(accentColor)
        b.rowVideoFps.setOnClickListener { v ->
            val menu = PrimePopupMenu.create(this, v)
            fpsOptions.forEachIndexed { index, title ->
                menu.addItem(title, isSelected = (index == fpsIdx)) {
                    fpsIdx = index
                    sharedPrefs.edit().putInt("video_message_fps", index).apply()
                    b.tvVideoFpsValue.text = title
                }
            }
            menu.show()
        }

        b.switchVideoStabilization.isChecked = sharedPrefs.getBoolean("video_message_stabilization", true)
        b.switchVideoStabilization.setOnCheckedChangeListener { _, isChecked ->
            sharedPrefs.edit().putBoolean("video_message_stabilization", isChecked).apply()
        }
        b.rowVideoStabilization.setOnClickListener { b.switchVideoStabilization.toggle() }

        val apiOptions = arrayOf(
            getString(R.string.settings_camera_api_camerax),
            getString(R.string.settings_camera_api_camera2_legacy)
        )
        var apiIdx = sharedPrefs.getInt("video_message_api", 0).coerceIn(0, apiOptions.lastIndex)
        b.tvCameraApiValue.text = apiOptions[apiIdx]
        b.tvCameraApiValue.setTextColor(accentColor)
        b.rowCameraApi.setOnClickListener { v ->
            val menu = PrimePopupMenu.create(this, v)
            apiOptions.forEachIndexed { index, title ->
                menu.addItem(title, isSelected = (index == apiIdx)) {
                    apiIdx = index
                    sharedPrefs.edit().putInt("video_message_api", index).apply()
                    b.tvCameraApiValue.text = title
                }
            }
            menu.show()
        }
    }

    override fun onDestroy() {
        if (::b.isInitialized) {
            b.cardPartnerInfoOpenModeSection.vPreviewChatForeground.animate().cancel()
            b.cardPartnerInfoOpenModeSection.vPreviewChatHeader.animate().cancel()
        }
        super.onDestroy()
    }
}
