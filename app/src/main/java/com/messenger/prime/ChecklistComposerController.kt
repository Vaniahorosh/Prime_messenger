package com.messenger.prime

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton

class ChecklistComposerController(
    private val context: Context,
    rootView: View,
    private val onValidItemCountChanged: (Int) -> Unit
) {

    private val scrollSection: NestedScrollView? = rootView.findViewById(R.id.layoutSectionChecklist)
    private val etTitle: EditText? = rootView.findViewById(R.id.etChecklistTitle)
    private val chipBox: TextView? = rootView.findViewById(R.id.chipChecklistMarkerBox)
    private val chipCircle: TextView? = rootView.findViewById(R.id.chipChecklistMarkerCircle)
    private val chipNumber: TextView? = rootView.findViewById(R.id.chipChecklistMarkerNumber)
    private val chipBullet: TextView? = rootView.findViewById(R.id.chipChecklistMarkerBullet)
    private val chipProgress: TextView? = rootView.findViewById(R.id.chipChecklistProgressToggle)
    private val chipStrike: TextView? = rootView.findViewById(R.id.chipChecklistStrikeToggle)
    private val layoutSwatches: LinearLayout? = rootView.findViewById(R.id.layoutChecklistColorSwatches)
    private val layoutItems: LinearLayout? = rootView.findViewById(R.id.layoutChecklistItemsContainer)
    private val btnAddItem: MaterialButton? = rootView.findViewById(R.id.btnAddChecklistItem)

    private var selectedMarker: String = NotesHelper.ChecklistStyle.MARKER_CHECKBOX
    private var selectedColorHex: String? = null
    private var showProgress: Boolean = true
    private var strikeDone: Boolean = true

    private data class ItemRowHolder(
        val rowView: LinearLayout,
        val markerContainer: FrameLayout,
        val editText: EditText
    )

    private val itemRows = ArrayList<ItemRowHolder>()
    private val swatchViews = ArrayList<Pair<String?, FrameLayout>>()

    private val paletteColors = listOf<String?>(
        null, // Авто (цвет темы)
        "#3B82F6",
        "#10B981",
        "#F59E0B",
        "#EF4444",
        "#8B5CF6",
        "#EC4899"
    )

    init {
        setupStyleControls()
        setupSwatches()
        btnAddItem?.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            if (itemRows.size >= 30) {
                PrimeNotification.show(context, "Максимум 30 пунктов")
                return@setOnClickListener
            }
            addItemRow(focus = true)
        }
        reset()
    }

    private fun setupStyleControls() {
        val markerMap = listOf(
            chipBox to NotesHelper.ChecklistStyle.MARKER_CHECKBOX,
            chipCircle to NotesHelper.ChecklistStyle.MARKER_CIRCLE,
            chipNumber to NotesHelper.ChecklistStyle.MARKER_NUMBERED,
            chipBullet to NotesHelper.ChecklistStyle.MARKER_BULLET
        )
        markerMap.forEach { (view, marker) ->
            view?.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                selectedMarker = marker
                refreshStyleUi()
            }
        }
        chipProgress?.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            showProgress = !showProgress
            refreshStyleUi()
        }
        chipStrike?.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            strikeDone = !strikeDone
            refreshStyleUi()
        }
    }

    private fun setupSwatches() {
        val container = layoutSwatches ?: return
        container.removeAllViews()
        swatchViews.clear()
        val density = context.resources.displayMetrics.density
        val hitSize = (36 * density).toInt()
        val gap = (6 * density).toInt()

        paletteColors.forEachIndexed { idx, hex ->
            val holder = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(hitSize, hitSize).apply {
                    if (idx < paletteColors.lastIndex) marginEnd = gap
                }
                isClickable = true
                isFocusable = true
                contentDescription = if (hex == null) "Цвет темы" else "Цвет $hex"
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    selectedColorHex = hex
                    refreshStyleUi()
                }
            }
            container.addView(holder)
            swatchViews.add(hex to holder)
        }
    }

    private fun effectiveAccentColor(): Int {
        val hex = selectedColorHex
        if (!hex.isNullOrBlank()) {
            try {
                return Color.parseColor(hex)
            } catch (_: Throwable) {}
        }
        return ColorAccentManager.getCurrentAccentColor(context)
    }

    fun refreshStyleUi() {
        val density = context.resources.displayMetrics.density
        val accent = effectiveAccentColor()
        val onAccent = ColorAccentManager.getOnAccentColor(accent)
        val idleBg = ContextCompat.getColor(context, R.color.prime_search_bg)
        val idleText = ContextCompat.getColor(context, R.color.prime_text_secondary)
        val strokeColor = ContextCompat.getColor(context, R.color.chat_island_stroke)
        val strokePx = Math.max(1, density.toInt())

        fun applyChipStyle(tv: TextView?, active: Boolean) {
            if (tv == null) return
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 16f * density
                if (active) {
                    setColor(accent)
                } else {
                    setColor(idleBg)
                    setStroke(strokePx, strokeColor)
                }
            }
            tv.background = bg
            tv.setTextColor(if (active) onAccent else idleText)
        }

        applyChipStyle(chipBox, selectedMarker == NotesHelper.ChecklistStyle.MARKER_CHECKBOX)
        applyChipStyle(chipCircle, selectedMarker == NotesHelper.ChecklistStyle.MARKER_CIRCLE)
        applyChipStyle(chipNumber, selectedMarker == NotesHelper.ChecklistStyle.MARKER_NUMBERED)
        applyChipStyle(chipBullet, selectedMarker == NotesHelper.ChecklistStyle.MARKER_BULLET)
        applyChipStyle(chipProgress, showProgress)
        applyChipStyle(chipStrike, strikeDone)

        val themeAccent = ColorAccentManager.getCurrentAccentColor(context)
        val dotSize = (24 * density).toInt()
        swatchViews.forEach { (hex, holder) ->
            holder.removeAllViews()
            val dotColor = if (hex == null) themeAccent else Color.parseColor(hex)
            val isSelected = hex == selectedColorHex
            val ring = FrameLayout(context).apply {
                val ringSize = if (isSelected) (30 * density).toInt() else dotSize
                layoutParams = FrameLayout.LayoutParams(ringSize, ringSize, Gravity.CENTER)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(dotColor)
                    if (isSelected) {
                        setStroke((2.5f * density).toInt(), ContextCompat.getColor(context, R.color.prime_text_primary))
                    } else {
                        setStroke(strokePx, strokeColor)
                    }
                }
            }
            if (hex == null) {
                val tvAuto = TextView(context).apply {
                    text = "A"
                    textSize = 11f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    gravity = Gravity.CENTER
                    setTextColor(ColorAccentManager.getOnAccentColor(dotColor))
                }
                ring.addView(tvAuto, FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                ))
            } else if (isSelected) {
                val ivCheck = ImageView(context).apply {
                    setImageResource(R.drawable.ic_done)
                    imageTintList = ColorStateList.valueOf(ColorAccentManager.getOnAccentColor(dotColor))
                    val pad = (6 * density).toInt()
                    setPadding(pad, pad, pad, pad)
                }
                ring.addView(ivCheck, FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                ))
            }
            holder.addView(ring)
        }

        btnAddItem?.apply {
            setTextColor(accent)
            iconTint = ColorStateList.valueOf(accent)
        }

        refreshAllItemMarkers()
    }

    private fun refreshAllItemMarkers() {
        val density = context.resources.displayMetrics.density
        val accent = effectiveAccentColor()
        val strokePx = Math.max(1.5f * density, 2f).toInt()

        itemRows.forEachIndexed { index, holder ->
            holder.editText.hint = "Пункт ${index + 1}"
            val box = holder.markerContainer
            box.removeAllViews()
            when (selectedMarker) {
                NotesHelper.ChecklistStyle.MARKER_CIRCLE -> {
                    box.background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.TRANSPARENT)
                        setStroke(strokePx, accent)
                    }
                }
                NotesHelper.ChecklistStyle.MARKER_NUMBERED -> {
                    box.background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(ColorUtils.setAlphaComponent(accent, 34))
                        setStroke(Math.max(1, density.toInt()), ColorUtils.setAlphaComponent(accent, 110))
                    }
                    val tvNum = TextView(context).apply {
                        text = (index + 1).toString()
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        fontFeatureSettings = "tnum"
                        gravity = Gravity.CENTER
                        setTextColor(accent)
                    }
                    box.addView(tvNum, FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    ))
                }
                NotesHelper.ChecklistStyle.MARKER_BULLET -> {
                    box.background = null
                    val dot = View(context).apply {
                        val s = (8 * density).toInt()
                        layoutParams = FrameLayout.LayoutParams(s, s, Gravity.CENTER)
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(accent)
                        }
                    }
                    box.addView(dot)
                }
                else -> {
                    box.background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 6f * density
                        setColor(Color.TRANSPARENT)
                        setStroke(strokePx, accent)
                    }
                }
            }
        }
    }

    private fun addItemRow(focus: Boolean) {
        val container = layoutItems ?: return
        val density = context.resources.displayMetrics.density
        val textPrimary = ContextCompat.getColor(context, R.color.prime_text_primary)
        val textSecondary = ContextCompat.getColor(context, R.color.prime_text_secondary)

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = (6 * density).toInt()
            }
        }

        val markerSize = (22 * density).toInt()
        val markerContainer = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(markerSize, markerSize).apply {
                marginEnd = (10 * density).toInt()
            }
        }
        row.addView(markerContainer)

        val editText = EditText(context).apply {
            setTextColor(textPrimary)
            setHintTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            maxLines = 2
            imeOptions = EditorInfo.IME_ACTION_NEXT
            setPadding((12 * density).toInt(), (9 * density).toInt(), (12 * density).toInt(), (9 * density).toInt())
            setBackgroundResource(R.drawable.bg_search_input)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        editText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                notifyCountChanged()
            }
        })

        lateinit var holder: ItemRowHolder
        editText.setOnEditorActionListener { _, actionId, event ->
            val isEnter = actionId == EditorInfo.IME_ACTION_NEXT ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            if (isEnter) {
                val idx = itemRows.indexOf(holder)
                if (idx == itemRows.lastIndex && itemRows.size < 30) {
                    addItemRow(focus = true)
                } else if (idx in 0 until itemRows.lastIndex) {
                    itemRows[idx + 1].editText.requestFocus()
                }
                true
            } else {
                false
            }
        }
        row.addView(editText)

        val btnRemove = ImageButton(context).apply {
            setImageResource(R.drawable.ic_close)
            imageTintList = ColorStateList.valueOf(textSecondary)
            background = null
            contentDescription = "Удалить пункт"
            layoutParams = LinearLayout.LayoutParams((36 * density).toInt(), (36 * density).toInt()).apply {
                marginStart = (4 * density).toInt()
            }
        }
        holder = ItemRowHolder(row, markerContainer, editText)
        btnRemove.setOnClickListener {
            if (itemRows.size <= 1) {
                editText.setText("")
                return@setOnClickListener
            }
            itemRows.remove(holder)
            container.removeView(row)
            refreshAllItemMarkers()
            notifyCountChanged()
        }
        row.addView(btnRemove)

        itemRows.add(holder)
        container.addView(row)
        refreshAllItemMarkers()
        notifyCountChanged()

        if (focus) {
            editText.post {
                editText.requestFocus()
                scrollSection?.post {
                    scrollSection.smoothScrollTo(0, container.bottom)
                }
            }
        }
    }

    fun getValidItemCount(): Int {
        var count = 0
        for (row in itemRows) {
            if (!row.editText.text?.toString()?.trim().isNullOrEmpty()) {
                count++
            }
        }
        return count
    }

    fun buildChecklistText(): String? {
        val rawItems = ArrayList<String>()
        for (row in itemRows) {
            val txt = row.editText.text?.toString()?.trim().orEmpty()
            if (txt.isNotEmpty()) rawItems.add(txt)
        }
        if (rawItems.isEmpty()) return null
        val style = NotesHelper.ChecklistStyle(
            marker = selectedMarker,
            colorHex = selectedColorHex,
            showProgress = showProgress,
            strikeDone = strikeDone
        )
        return NotesHelper.buildChecklistText(etTitle?.text?.toString(), rawItems, style)
    }

    fun reset() {
        etTitle?.setText("")
        selectedMarker = NotesHelper.ChecklistStyle.MARKER_CHECKBOX
        selectedColorHex = null
        showProgress = true
        strikeDone = true
        itemRows.clear()
        layoutItems?.removeAllViews()
        addItemRow(focus = false)
        addItemRow(focus = false)
        refreshStyleUi()
        notifyCountChanged()
    }

    private fun notifyCountChanged() {
        onValidItemCountChanged(getValidItemCount())
    }
}
