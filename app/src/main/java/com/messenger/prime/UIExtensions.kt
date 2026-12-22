package com.messenger.prime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Color
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.animation.PathInterpolatorCompat
import java.io.File
import kotlin.math.ceil

fun View.addBounceTouchEffect() {
    val decelerate = DecelerateInterpolator()

    setOnTouchListener { v, event ->
        if (PrimeTransitions.areAnimationsDisabled(v.context)) return@setOnTouchListener false
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                v.animate().cancel()
                v.animate()
                    .scaleX(0.97f)
                    .scaleY(0.97f)
                    .setDuration(80)
                    .setInterpolator(decelerate)
                    .start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                v.animate().cancel()
                v.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(120)
                    .setInterpolator(decelerate)
                    .start()
            }
        }
        false
    }
}

/**
 * Material 3 Expressive tactile spring bounce touch effect.
 * Uses the theme's official M3E fast spatial spring (MotionUtils.resolveThemeSpringForce)
 * instead of hardcoded duration/overshoot curves.
 */
fun View.addM3EBounceEffect(
    scaleDown: Float = 0.96f,
    onClick: (() -> Unit)? = null
) {
    if (onClick != null) {
        isClickable = true
        isFocusable = true
        setOnClickListener {
            onClick.invoke()
        }
    }

    setOnTouchListener { v, event ->
        if (PrimeTransitions.areAnimationsDisabled(v.context)) return@setOnTouchListener false
        val targetScale = when (event.action) {
            MotionEvent.ACTION_DOWN -> scaleDown
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> 1.0f
            else -> return@setOnTouchListener false
        }
        val animX = (v.getTag(R.id.tag_m3e_spring_x) as? androidx.dynamicanimation.animation.SpringAnimation)
            ?: androidx.dynamicanimation.animation.SpringAnimation(v, androidx.dynamicanimation.animation.DynamicAnimation.SCALE_X).apply {
                // M3 Expressive Fast Spatial spring physics (stiffness = 800, dampingRatio = 0.6)
                spring = androidx.dynamicanimation.animation.SpringForce().apply {
                    stiffness = 800f
                    dampingRatio = 0.6f
                }
                v.setTag(R.id.tag_m3e_spring_x, this)
            }
        val animY = (v.getTag(R.id.tag_m3e_spring_y) as? androidx.dynamicanimation.animation.SpringAnimation)
            ?: androidx.dynamicanimation.animation.SpringAnimation(v, androidx.dynamicanimation.animation.DynamicAnimation.SCALE_Y).apply {
                spring = androidx.dynamicanimation.animation.SpringForce().apply {
                    stiffness = 800f
                    dampingRatio = 0.6f
                }
                v.setTag(R.id.tag_m3e_spring_y, this)
            }
        animX.animateToFinalPosition(targetScale)
        animY.animateToFinalPosition(targetScale)
        false
    }
}

fun applyBottomNavLabelsVisibility(
    navView: View,
    showLabels: Boolean,
    activeTab: PrimeBottomNavHelper.NavTab? = null,
    animate: Boolean = true
) {
    data class NavLabelItem(
        val btnId: Int,
        val wrapId: Int,
        val labelId: Int,
        val tab: PrimeBottomNavHelper.NavTab
    )

    val container = navView.findViewById<ViewGroup>(R.id.llNavContainer)
    val allItems = listOf(
        NavLabelItem(R.id.btnNavChats, R.id.flNavChatsLabelWrap, R.id.tvNavChatsLabel, PrimeBottomNavHelper.NavTab.CHATS),
        NavLabelItem(R.id.btnNavAi, R.id.flNavAiLabelWrap, R.id.tvNavAiLabel, PrimeBottomNavHelper.NavTab.AI),
        NavLabelItem(R.id.btnNavHub, R.id.flNavHubLabelWrap, R.id.tvNavHubLabel, PrimeBottomNavHelper.NavTab.HUB),
        NavLabelItem(R.id.btnNavProfile, R.id.flNavProfileLabelWrap, R.id.tvNavProfileLabel, PrimeBottomNavHelper.NavTab.PROFILE)
    )

    val orderedItems = if (container != null) {
        val byButtonId = allItems.associateBy { it.btnId }
        (0 until container.childCount).mapNotNull { idx ->
            byButtonId[container.getChildAt(idx).id]
        }
    } else {
        allItems
    }

    val disableAnims = PrimeTransitions.areAnimationsDisabled(navView.context) || !animate
    val smoothInterpolator = PathInterpolatorCompat.create(0.22f, 0.0f, 0.1f, 1.0f)

    if (PrimeBottomNavHelper.isRailMode(navView)) {
        orderedItems.forEach { item ->
            val wrap = navView.findViewById<View>(item.wrapId) ?: return@forEach
            val label = navView.findViewById<TextView>(item.labelId) ?: return@forEach
            val contentView = (wrap as? ViewGroup)?.getChildAt(0) ?: label
            (wrap.tag as? ValueAnimator)?.cancel()
            contentView.animate().cancel()
            contentView.translationX = 0f
            contentView.alpha = 1f
            contentView.visibility = View.VISIBLE
            label.visibility = View.VISIBLE
            wrap.visibility = if (showLabels) View.VISIBLE else View.GONE
            wrap.layoutParams = wrap.layoutParams.apply {
                width = ViewGroup.LayoutParams.MATCH_PARENT
            }
        }
        return
    }

    orderedItems.forEach { item ->
        val btn = navView.findViewById<View>(item.btnId)
        val wrap = navView.findViewById<View>(item.wrapId) ?: return@forEach
        val label = navView.findViewById<TextView>(item.labelId) ?: return@forEach
        val contentView = (wrap as? ViewGroup)?.getChildAt(0) ?: label

        (wrap.tag as? ValueAnimator)?.cancel()
        contentView.animate().cancel()

        val textWidth = ceil(label.paint.measureText(label.text?.toString() ?: "")).toInt()
        val fallbackWidth = (textWidth + wrap.paddingStart + wrap.paddingEnd).coerceAtLeast(1)
        val targetWidth = if (wrap is ViewGroup) {
            val prevW = wrap.layoutParams.width
            wrap.layoutParams = wrap.layoutParams.apply { width = ViewGroup.LayoutParams.WRAP_CONTENT }
            val spec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            wrap.measure(spec, spec)
            val measured = wrap.measuredWidth
            wrap.layoutParams = wrap.layoutParams.apply { width = prevW }
            measured.coerceAtLeast(fallbackWidth)
        } else {
            fallbackWidth
        }
        val shouldShow = showLabels && (activeTab == null || item.tab == activeTab)

        if (shouldShow) {
            val shouldAnimateItem = !disableAnims && btn?.visibility == View.VISIBLE &&
                (wrap.visibility != View.VISIBLE || wrap.width == 0)

            contentView.visibility = View.VISIBLE
            label.visibility = View.VISIBLE
            if (!shouldAnimateItem) {
                wrap.visibility = View.VISIBLE
                wrap.layoutParams = wrap.layoutParams.apply {
                    width = ViewGroup.LayoutParams.WRAP_CONTENT
                }
                contentView.translationX = 0f
                contentView.alpha = 1f
            } else {
                wrap.visibility = View.VISIBLE
                wrap.layoutParams = wrap.layoutParams.apply { width = 0 }
                contentView.translationX = -(targetWidth * 0.45f)
                contentView.alpha = 0f

                val widthAnimator = ValueAnimator.ofInt(0, targetWidth).apply {
                    duration = 280L
                    interpolator = smoothInterpolator
                    addUpdateListener { anim ->
                        val w = anim.animatedValue as Int
                        wrap.layoutParams = wrap.layoutParams.apply { width = w }
                    }
                    addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            wrap.tag = null
                            wrap.layoutParams = wrap.layoutParams.apply {
                                width = ViewGroup.LayoutParams.WRAP_CONTENT
                            }
                        }
                    })
                }
                wrap.tag = widthAnimator
                widthAnimator.start()

                contentView.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(280L)
                    .setInterpolator(smoothInterpolator)
                    .start()
            }
        } else {
            val startWidth = wrap.width.takeIf { it > 0 } ?: targetWidth
            val shouldAnimateHide = !disableAnims && wrap.visibility == View.VISIBLE && btn?.visibility == View.VISIBLE
            if (!shouldAnimateHide) {
                wrap.visibility = View.GONE
                wrap.layoutParams = wrap.layoutParams.apply {
                    width = ViewGroup.LayoutParams.WRAP_CONTENT
                }
                contentView.translationX = 0f
                contentView.alpha = 1f
            } else {
                val widthAnimator = ValueAnimator.ofInt(startWidth, 0).apply {
                    duration = 220L
                    interpolator = smoothInterpolator
                    addUpdateListener { anim ->
                        val w = anim.animatedValue as Int
                        wrap.layoutParams = wrap.layoutParams.apply { width = w }
                    }
                    addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            wrap.tag = null
                            wrap.visibility = View.GONE
                            wrap.layoutParams = wrap.layoutParams.apply {
                                width = ViewGroup.LayoutParams.WRAP_CONTENT
                            }
                            contentView.translationX = 0f
                            contentView.alpha = 1f
                        }
                    })
                }
                wrap.tag = widthAnimator
                widthAnimator.start()

                contentView.animate()
                    .translationX(-(startWidth * 0.45f))
                    .alpha(0f)
                    .setDuration(220L)
                    .setInterpolator(smoothInterpolator)
                    .start()
            }
        }
    }
}

fun parseAvatarModelAndFile(avatarUriStr: String?): Pair<Any?, File?> {
    if (avatarUriStr.isNullOrEmpty()) return Pair(null, null)
    return try {
        val trimmed = avatarUriStr.trim()
        val ctx = PrimeApplication.appContext

        if (trimmed.startsWith("android.resource://")) {
            val uri = Uri.parse(trimmed)
            val pathSegments = uri.pathSegments
            if (pathSegments.size == 2) {
                val type = pathSegments[0]
                val name = pathSegments[1]
                if (ctx != null) {
                    val resId = ctx.resources.getIdentifier(name, type, ctx.packageName)
                    if (resId != 0) return Pair(resId, null)
                }
            } else if (pathSegments.size == 1) {
                val segment = pathSegments[0]
                val numericId = segment.toIntOrNull()
                if (numericId != null && numericId > 0 && ctx != null) {
                    try {
                        val entryName = ctx.resources.getResourceEntryName(numericId)
                        val resId = ctx.resources.getIdentifier(entryName, "drawable", ctx.packageName)
                        if (resId != 0) return Pair(resId, null)
                    } catch (_: Exception) {}
                    return Pair(numericId, null)
                }
            }
            Pair(uri, null)
        } else if (trimmed.startsWith("content://") ||
            trimmed.startsWith("http://") ||
            trimmed.startsWith("https://")
        ) {
            Pair(Uri.parse(trimmed), null)
        } else if (trimmed.startsWith("file://")) {
            val path = Uri.parse(trimmed).path ?: trimmed.removePrefix("file://")
            val file = File(path)
            if (file.exists()) {
                Pair(file, file)
            } else {
                Pair(Uri.parse(trimmed), null)
            }
        } else {
            val file = File(trimmed)
            if (file.exists()) {
                Pair(file, file)
            } else {
                val resId = trimmed.toIntOrNull()
                if (resId != null && resId > 0) {
                    Pair(resId, null)
                } else if (ctx != null) {
                    val namedResId = ctx.resources.getIdentifier(trimmed, "drawable", ctx.packageName)
                    if (namedResId != 0) {
                        Pair(namedResId, null)
                    } else {
                        Pair(Uri.parse(trimmed), null)
                    }
                } else {
                    Pair(Uri.parse(trimmed), null)
                }
            }
        }
    } catch (_: Exception) {
        Pair(null, null)
    }
}

// Устанавливает прозрачные системные бары и растягивает контент
fun Activity.setupEdgeToEdge(isDarkIcons: Boolean = false) {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    window.statusBarColor = Color.TRANSPARENT
    window.navigationBarColor = Color.TRANSPARENT

    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.isAppearanceLightStatusBars = isDarkIcons
    controller.isAppearanceLightNavigationBars = isDarkIcons
}

// Автоматически добавляет отступ сверху для статус-бара на любой View/Toolbar/Header
fun View.applyStatusBarTopPadding() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val statusBarInset = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
        if (statusBarInset > 0) {
            v.setPadding(v.paddingLeft, statusBarInset + v.paddingTop, v.paddingRight, v.paddingBottom)
        }
        insets
    }
}

fun Activity.setDynamicStatusBar(colorResId: Int, isDarkIcons: Boolean) {
    window.statusBarColor = ContextCompat.getColor(this, colorResId)
    WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = isDarkIcons
}

fun TextView.animateSlideDownText(newText: CharSequence?, duration: Long = 180L, onComplete: (() -> Unit)? = null) {
    val target = newText?.toString() ?: ""
    if (this is RollingDigitTextView) {
        this.setRollingText(target, animate = true)
        onComplete?.invoke()
        return
    }
    if (this.text?.toString() == target) return
    if (this.visibility != View.VISIBLE || this.text.isNullOrEmpty()) {
        this.text = target
        onComplete?.invoke()
        return
    }

    this.animate().cancel()
    this.animate()
        .translationY(24f)
        .alpha(0f)
        .setDuration(duration)
        .setInterpolator(DecelerateInterpolator())
        .withEndAction {
            this.text = target
            this.translationY = -24f
            this.alpha = 0f
            this.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(duration)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    onComplete?.invoke()
                }
                .start()
        }
        .start()
}

fun animateAvatarCounterBadge(counterView: TextView?, currentIdx: Int, totalCount: Int) {
    if (counterView == null) return
    if (totalCount <= 1) {
        if (counterView.visibility == View.VISIBLE) {
            counterView.animate().cancel()
            counterView.animate()
                .alpha(0f)
                .translationY(24f)
                .setDuration(180)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    counterView.visibility = View.GONE
                    counterView.translationY = 0f
                }
                .start()
        } else {
            counterView.visibility = View.GONE
        }
        return
    }

    val targetText = counterView.context.getString(
        R.string.settings_avatar_counter_format,
        currentIdx + 1,
        totalCount
    )

    if (counterView.visibility != View.VISIBLE || counterView.alpha < 0.1f) {
        counterView.text = targetText
        counterView.visibility = View.VISIBLE
        counterView.translationY = -24f
        counterView.alpha = 0f
        counterView.animate().cancel()
        counterView.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(220)
            .setInterpolator(DecelerateInterpolator())
            .start()
    } else {
        counterView.animateSlideDownText(targetText)
    }
}
