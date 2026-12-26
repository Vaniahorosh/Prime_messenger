package com.messenger.prime

import android.app.Activity
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.google.android.material.button.MaterialButton
import eightbitlab.com.blurview.BlurView as EightBitBlurView

/**
 * Единый универсальный инновационный диалог в стиле Prime Glassmorphism BlurView с плавной анимацией появления.
 */
object PrimeBlurDialog {

    @JvmStatic
    @JvmOverloads
    fun show(
        activity: Activity,
        title: String,
        message: String? = null,
        positiveText: String = "Да",
        negativeText: String? = "Нет",
        iconRes: Int? = null,
        isPositiveDanger: Boolean = false,
        customView: View? = null,
        onPositive: (() -> Unit)? = null,
        onNegative: (() -> Unit)? = null
    ): AlertDialog? {
        if (activity.isFinishing || activity.isDestroyed) return null
        val dialogView = LayoutInflater.from(activity).inflate(R.layout.dialog_blur_generic, null)
        val blurCard = dialogView.findViewById<EightBitBlurView>(R.id.blurDialogCard)
        val ivIcon = dialogView.findViewById<ImageView>(R.id.ivDialogIcon)
        val tvTitle = dialogView.findViewById<TextView>(R.id.tvDialogTitle)
        val tvMessage = dialogView.findViewById<TextView>(R.id.tvDialogMessage)
        val customContainer = dialogView.findViewById<FrameLayout>(R.id.dialogCustomViewContainer)
        val btnPositive = dialogView.findViewById<MaterialButton>(R.id.btnDialogPositive)
        val btnNegative = dialogView.findViewById<MaterialButton>(R.id.btnDialogNegative)

        if (blurCard != null) {
            val rootView = activity.window.decorView.findViewById<ViewGroup>(android.R.id.content)
                ?: activity.window.decorView as ViewGroup
            val overlayColor = getDefaultBlurOverlayColor(activity)
            val windowBg = activity.window.decorView.background
            blurCard.setupBlur(rootView, 20f, overlayColor, windowBg)
        }

        tvTitle.text = title

        if (!message.isNullOrEmpty()) {
            tvMessage.text = message
            tvMessage.visibility = View.VISIBLE
        } else {
            tvMessage.visibility = View.GONE
        }

        if (iconRes != null) {
            ivIcon.setImageResource(iconRes)
            ivIcon.visibility = View.VISIBLE
        } else {
            ivIcon.visibility = View.GONE
        }

        if (customView != null) {
            customContainer.removeAllViews()
            customContainer.addView(customView)
            customContainer.visibility = View.VISIBLE
        } else {
            customContainer.visibility = View.GONE
        }

        val dialog = AlertDialog.Builder(activity)
            .setView(dialogView)
            .create()

        dialog.window?.let { win ->
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            win.setDimAmount(0.35f)
        }

        if (positiveText.isNotEmpty()) {
            btnPositive.text = positiveText
            btnPositive.visibility = View.VISIBLE
            if (isPositiveDanger) {
                btnPositive.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(activity, R.color.prime_danger))
                btnPositive.setTextColor(Color.WHITE)
            } else {
                val isDark = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
                if (isDark) {
                    btnPositive.backgroundTintList = ColorStateList.valueOf(Color.WHITE)
                    btnPositive.setTextColor(Color.parseColor("#0F172A"))
                } else {
                    btnPositive.backgroundTintList = ColorStateList.valueOf(accentColor)
                    btnPositive.setTextColor(ColorAccentManager.getOnAccentColor(accentColor))
                }
            }
            btnPositive.setOnClickListener {
                dialog.dismiss()
                onPositive?.invoke()
            }
        } else {
            btnPositive.visibility = View.GONE
        }

        if (negativeText != null) {
            btnNegative.text = negativeText
            btnNegative.visibility = View.VISIBLE
            btnNegative.setOnClickListener {
                dialog.dismiss()
                onNegative?.invoke()
            }
        } else {
            btnNegative.visibility = View.GONE
        }

        (btnPositive.parent as? View)?.visibility = if (positiveText.isNotEmpty() || negativeText != null) View.VISIBLE else View.GONE

        // Restrained M3E entrance transition + blur lifecycle refresh
        dialog.setOnShowListener {
            if (blurCard != null) {
                blurCard.post {
                    if (dialog.isShowing) {
                        setBlurAutoUpdateSafe(blurCard, true)
                        blurCard.invalidate()
                    }
                }
                if (!PrimeTransitions.areAnimationsDisabled(activity)) {
                    val density = activity.resources.displayMetrics.density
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

        dialog.show()
        return dialog
    }

    @JvmStatic
    @JvmOverloads
    fun showList(
        activity: Activity,
        title: String,
        items: Array<String>,
        iconRes: Int? = null,
        onItemSelected: ((Int, String) -> Unit)? = null
    ): AlertDialog? {
        if (activity.isFinishing || activity.isDestroyed) return null
        val listView = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        var alertDialog: AlertDialog? = null

        val density = activity.resources.displayMetrics.density
        val isDark = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val itemTextColor = ContextCompat.getColor(activity, R.color.prime_text_primary)
        val itemBgColor = if (isDark) Color.parseColor("#14FFFFFF") else Color.parseColor("#0D0F172A")
        val padH = (16 * density).toInt()
        val padV = (12 * density).toInt()
        val marginV = (4 * density).toInt()

        val itemRippleColor = if (isDark) Color.parseColor("#24FFFFFF") else Color.parseColor("#140F172A")

        items.forEachIndexed { index, itemText ->
            val itemView = TextView(activity).apply {
                text = itemText
                setTextColor(itemTextColor)
                textSize = 15f
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                minHeight = (48 * density).toInt()
                setPadding(padH, padV, padH, padV)
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true

                val glassShape = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 14f * density
                    setColor(itemBgColor)
                }
                background = android.graphics.drawable.RippleDrawable(
                    ColorStateList.valueOf(itemRippleColor),
                    glassShape,
                    null
                )

                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, marginV, 0, marginV)
                }
                layoutParams = lp

                setOnClickListener {
                    alertDialog?.dismiss()
                    onItemSelected?.invoke(index, itemText)
                }
            }
            listView.addView(itemView)
        }

        alertDialog = show(
            activity = activity,
            title = title,
            customView = listView,
            positiveText = "Отмена",
            negativeText = null,
            iconRes = iconRes,
            onPositive = null
        )

        return alertDialog
    }

    @JvmStatic
    @JvmOverloads
    fun showConfirmation(
        activity: Activity,
        title: String,
        message: String,
        positiveText: String = "Да",
        negativeText: String = "Отмена",
        isPositiveDanger: Boolean = false,
        onPositive: Runnable? = null
    ): AlertDialog? {
        return show(
            activity = activity,
            title = title,
            message = message,
            positiveText = positiveText,
            negativeText = negativeText,
            isPositiveDanger = isPositiveDanger,
            onPositive = { onPositive?.run() }
        )
    }

    @JvmStatic
    @JvmOverloads
    fun createStyledInput(
        context: android.content.Context,
        hint: String = "",
        initialText: String = "",
        inputType: Int = android.text.InputType.TYPE_CLASS_TEXT,
        maxLines: Int = 1,
        minLines: Int = 1
    ): android.widget.EditText {
        val density = context.resources.displayMetrics.density
        val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val bgColor = if (isDark) Color.parseColor("#14FFFFFF") else Color.parseColor("#0D0F172A")
        val padH = (14 * density).toInt()
        val padV = (12 * density).toInt()

        return android.widget.EditText(context).apply {
            this.hint = hint
            if (initialText.isNotEmpty()) setText(initialText)
            this.inputType = inputType
            if (maxLines == 1) {
                isSingleLine = true
            } else {
                isSingleLine = false
                this.minLines = minLines
                this.maxLines = maxLines
                gravity = Gravity.TOP or Gravity.START
            }
            minHeight = (48 * density).toInt()
            textSize = 14f
            setTextColor(ContextCompat.getColor(context, R.color.prime_text_primary))
            setHintTextColor(ContextCompat.getColor(context, R.color.prime_text_secondary))
            setPadding(padH, padV, padH, padV)
            background = createInputBoxDrawable(context, bgColor)
        }
    }

    @JvmStatic
    @JvmOverloads
    fun createInputBoxDrawable(
        context: android.content.Context,
        fillColor: Int = if ((context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES) Color.parseColor("#14FFFFFF") else Color.parseColor("#0D0F172A"),
        @Suppress("UNUSED_PARAMETER") strokeColor: Int = ContextCompat.getColor(context, R.color.chat_island_stroke)
    ): GradientDrawable {
        val density = context.resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 14f * density
            setColor(fillColor)
        }
    }
}
