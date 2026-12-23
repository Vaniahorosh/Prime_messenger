package com.messenger.prime

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import eightbitlab.com.blurview.BlurView as EightBitBlurView

/**
 * Глобальное универсальное выпадающее меню в стиле M3 Expressive с поддержкой настоящего BlurView.
 */
class PrimePopupMenu private constructor(
    private val context: Context,
    private val anchorView: View
) {
    data class MenuItem(
        val id: Int,
        val title: CharSequence,
        @DrawableRes val iconResId: Int? = null,
        val isSelected: Boolean = false,
        val onClick: () -> Unit
    )

    private val items = mutableListOf<MenuItem>()
    private var popupWindow: PopupWindow? = null
    private var isDismissing = false

    fun addItem(
        id: Int,
        title: CharSequence,
        @DrawableRes iconResId: Int? = null,
        isSelected: Boolean = false,
        onClick: () -> Unit
    ): PrimePopupMenu {
        items.add(MenuItem(id, title, iconResId, isSelected, onClick))
        return this
    }

    fun addItem(
        title: CharSequence,
        @DrawableRes iconResId: Int? = null,
        isSelected: Boolean = false,
        onClick: () -> Unit
    ): PrimePopupMenu {
        items.add(MenuItem(items.size, title, iconResId, isSelected, onClick))
        return this
    }

    fun show() {
        if (items.isEmpty()) return

        val activity = (context as? Activity) ?: (anchorView.context as? Activity)
        if (activity != null && (activity.isFinishing || activity.isDestroyed)) return
        if (!anchorView.isAttachedToWindow) return

        val density = context.resources.displayMetrics.density
        val accentColor = ColorAccentManager.getCurrentAccentColor(context)
        val onAccentColor = ColorAccentManager.getOnAccentColor(accentColor)
        val isDark = RichEditorActivity.isDarkTheme(context)

        val fallbackBgColor = if (isDark) Color.parseColor("#CC0F172A") else Color.parseColor("#EBF8FAFC")
        val itemRippleColor = if (isDark) Color.parseColor("#24FFFFFF") else Color.parseColor("#140F172A")
        val itemTextColor = ContextCompat.getColor(context, R.color.prime_text_primary)
        val defaultIconColor = ContextCompat.getColor(context, R.color.prime_text_secondary)

        // M3 Expressive Vertical Menu container with rounded 24dp corners + hairline stroke
        val borderColor = if (isDark) Color.argb(46, 255, 255, 255) else Color.argb(28, 15, 23, 42)
        val blurCard = EightBitBlurView(context).apply {
            val bgDrawable = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 24f * density
                setColor(if (activity != null) Color.TRANSPARENT else fallbackBgColor)
                setStroke((1f * density).toInt().coerceAtLeast(1), borderColor)
            }
            background = bgDrawable
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            elevation = 0f
            setPadding((6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt())
        }

        // Real backdrop blur targeting the parent Activity's BlurTarget (scaleFactor=8, blue noise)
        if (activity != null) {
            try {
                val rootView = (activity.window.decorView.findViewById<ViewGroup>(android.R.id.content))
                    ?: (activity.window.decorView as ViewGroup)
                val windowBg = activity.window.decorView.background
                val overlayColor = if (isDark) {
                    Color.argb(128, 18, 22, 32)
                } else {
                    Color.argb(148, 248, 250, 252)
                }
                val blurTarget = findBlurTarget(rootView, blurCard)
                if (blurTarget != null) {
                    blurCard.setupBlurTarget(
                        blurTarget = blurTarget,
                        blurRadius = 24f,
                        tintColor = overlayColor,
                        frameClearDrawable = windowBg,
                        scaleFactor = 8f,
                        applyNoise = true
                    )
                } else {
                    blurCard.setupBlur(rootView, 24f, overlayColor, windowBg)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Items container layout
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Build items
        items.forEachIndexed { _, item ->
            val itemView = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (48 * density).toInt()
                ).apply {
                    setMargins(0, (2 * density).toInt(), 0, (2 * density).toInt())
                }
                setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)

                val itemContentBg = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 14f * density
                    setColor(if (item.isSelected) accentColor else Color.TRANSPARENT)
                }
                val itemMask = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 14f * density
                    setColor(Color.WHITE)
                }
                background = RippleDrawable(
                    ColorStateList.valueOf(itemRippleColor),
                    itemContentBg,
                    itemMask
                )

                if (item.iconResId != null && item.iconResId != 0) {
                    val iconIv = ImageView(context).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            (20 * density).toInt(),
                            (20 * density).toInt()
                        ).apply {
                            setMargins(0, 0, (12 * density).toInt(), 0)
                        }
                        setImageResource(item.iconResId)
                        val iconColor = if (item.isSelected) onAccentColor else defaultIconColor
                        setColorFilter(iconColor)
                    }
                    addView(iconIv)
                }

                val tv = TextView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                    text = item.title
                    textSize = 14f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(if (item.isSelected) onAccentColor else itemTextColor)
                    setSingleLine()
                    ellipsize = TextUtils.TruncateAt.END
                }
                addView(tv)

                setOnTouchListener { v, event ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            v.animate().scaleX(0.98f).scaleY(0.98f).setDuration(80).start()
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(140).setInterpolator(FastOutSlowInInterpolator()).start()
                        }
                    }
                    false
                }

                setOnClickListener {
                    dismissAnimated {
                        item.onClick()
                    }
                }
            }
            container.addView(itemView)
        }

        val scrollView = android.widget.ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(container)
        }
        blurCard.addView(scrollView)

        val screenWidth = context.resources.displayMetrics.widthPixels
        val screenHeight = context.resources.displayMetrics.heightPixels

        // Measure card dimensions
        blurCard.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec((screenHeight * 0.65f).toInt(), View.MeasureSpec.AT_MOST)
        )

        val minWidth = (192 * density).toInt()
        val popupWidth = Math.max(blurCard.measuredWidth, minWidth)
        val popupHeight = Math.min(blurCard.measuredHeight, (screenHeight * 0.65f).toInt())

        popupWindow = PopupWindow(
            blurCard,
            popupWidth,
            popupHeight,
            true
        ).apply {
            elevation = 12f * density
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            isFocusable = true
            setOnDismissListener {
                setBlurAutoUpdateSafe(blurCard, false)
            }
        }

        // Screen position calculation
        val location = IntArray(2)
        anchorView.getLocationOnScreen(location)
        val anchorX = location[0]
        val anchorY = location[1]
        val anchorWidth = anchorView.width
        val anchorHeight = anchorView.height

        var x = anchorX + (anchorWidth / 2) - (popupWidth / 2)
        if (x + popupWidth > screenWidth - (16 * density).toInt()) {
            x = screenWidth - popupWidth - (16 * density).toInt()
        }
        if (x < (16 * density).toInt()) {
            x = (16 * density).toInt()
        }

        var y = anchorY + anchorHeight + (4 * density).toInt()
        val isAbove = (y + popupHeight > screenHeight - (32 * density).toInt())
        if (isAbove) {
            y = (anchorY - popupHeight - (4 * density).toInt()).coerceAtLeast((16 * density).toInt())
        }

        val pivotX = if (x + (popupWidth / 2) > anchorX + (anchorWidth / 2)) 0f else popupWidth.toFloat()
        val pivotY = if (isAbove) popupHeight.toFloat() else 0f

        popupWindow?.showAtLocation(anchorView, Gravity.NO_GRAVITY, x, y)

        if (PrimeTransitions.areAnimationsDisabled(context)) {
            blurCard.scaleX = 1.0f
            blurCard.scaleY = 1.0f
            blurCard.alpha = 1.0f
            return
        }

        blurCard.pivotX = pivotX
        blurCard.pivotY = pivotY
        blurCard.scaleX = 0.94f
        blurCard.scaleY = 0.94f
        blurCard.alpha = 0f

        // Card scale animation
        blurCard.animate()
            .scaleX(1.0f)
            .scaleY(1.0f)
            .alpha(1.0f)
            .setDuration(180)
            .setInterpolator(FastOutSlowInInterpolator())
            .start()

        // Cascade children items animation
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i)
            child.alpha = 0f
            child.translationY = if (isAbove) (8f * density) else (-8f * density)
            child.animate()
                .alpha(1.0f)
                .translationY(0f)
                .setDuration(150)
                .setStartDelay(i * 15L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    fun dismiss() {
        dismissAnimated(null)
    }

    private fun dismissAnimated(onComplete: (() -> Unit)? = null) {
        if (isDismissing) return
        isDismissing = true

        val popup = popupWindow ?: run {
            onComplete?.invoke()
            return
        }
        popupWindow = null

        val blurCard = popup.contentView as? ViewGroup ?: run {
            try { if (popup.isShowing) popup.dismiss() } catch (_: Exception) {}
            onComplete?.invoke()
            return
        }
        setBlurAutoUpdateSafe(blurCard, false)

        if (PrimeTransitions.areAnimationsDisabled(context)) {
            try { if (popup.isShowing) popup.dismiss() } catch (_: Exception) {}
            onComplete?.invoke()
            return
        }

        val scroll = blurCard.getChildAt(0) as? ViewGroup
        val container = scroll?.getChildAt(0) as? ViewGroup
        val density = context.resources.displayMetrics.density

        if (container != null) {
            for (i in 0 until container.childCount) {
                val child = container.getChildAt(i)
                child.animate().cancel()
                child.animate()
                    .alpha(0f)
                    .translationY(-10f * density)
                    .setDuration(120)
                    .start()
            }
        }

        blurCard.animate().cancel()
        blurCard.animate()
            .scaleX(0.94f)
            .scaleY(0.94f)
            .alpha(0f)
            .setDuration(140)
            .setInterpolator(FastOutSlowInInterpolator())
            .withEndAction {
                try {
                    popup.dismiss()
                } catch (ignored: Exception) {}
                onComplete?.invoke()
            }
            .start()
    }

    companion object {
        @JvmStatic
        fun create(context: Context, anchorView: View): PrimePopupMenu {
            return PrimePopupMenu(context, anchorView)
        }

        @JvmStatic
        fun show(
            context: Context,
            anchorView: View,
            titles: List<String>,
            icons: List<Int>?,
            selectedIndex: Int,
            onItemSelect: (Int) -> Unit
        ) {
            val menu = create(context, anchorView)
            titles.forEachIndexed { index, title ->
                val icon = if (icons != null && index in icons.indices) icons[index] else null
                menu.addItem(index, title, iconResId = icon, isSelected = (index == selectedIndex)) {
                    onItemSelect(index)
                }
            }
            menu.show()
        }
    }
}
