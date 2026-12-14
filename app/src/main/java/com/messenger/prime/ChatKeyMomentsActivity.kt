package com.messenger.prime

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import eightbitlab.com.blurview.BlurView
import java.io.File
import java.util.Calendar
import java.util.concurrent.Executors

class ChatKeyMomentsActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_CHAT_NAME = "extra_chat_name"
        const val EXTRA_DEVICE_ADDRESS = "extra_device_address"
        const val EXTRA_INITIAL_QUERY = "extra_initial_query"
        const val EXTRA_RESULT_MESSAGE_ID = "extra_result_message_id"
        const val EXTRA_RESULT_HIGHLIGHT_QUERY = "extra_result_highlight_query"

        private val M3E_OPEN_INTERPOLATOR = PathInterpolator(0.05f, 0.7f, 0.1f, 1.0f)
        private val M3E_CLOSE_INTERPOLATOR = PathInterpolator(0.32f, 0.0f, 0.18f, 1.0f)

        @Volatile
        private var pendingBackdropBitmap: Bitmap? = null

        @JvmStatic
        fun captureBackdrop(sourceView: View?) {
            if (sourceView == null || sourceView.width <= 0 || sourceView.height <= 0) {
                pendingBackdropBitmap = null
                return
            }
            try {
                val scale = 0.18f
                val targetW = (sourceView.width * scale).toInt().coerceAtLeast(64)
                val targetH = (sourceView.height * scale).toInt().coerceAtLeast(64)
                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.scale(targetW.toFloat() / sourceView.width, targetH.toFloat() / sourceView.height)
                sourceView.draw(canvas)
                pendingBackdropBitmap = bmp
            } catch (_: Throwable) {
                pendingBackdropBitmap = null
            }
        }

        @JvmStatic
        @JvmOverloads
        fun createLaunchIntent(
            context: Context,
            targetUsername: String?,
            deviceAddress: String?,
            initialQuery: String? = null
        ): Intent {
            return Intent(context, ChatKeyMomentsActivity::class.java).apply {
                putExtra(EXTRA_CHAT_NAME, targetUsername ?: "")
                putExtra(EXTRA_DEVICE_ADDRESS, deviceAddress ?: "")
                if (!initialQuery.isNullOrBlank()) {
                    putExtra(EXTRA_INITIAL_QUERY, initialQuery)
                }
            }
        }
    }

    private val ioExecutor = Executors.newSingleThreadExecutor()

    private lateinit var rootView: FrameLayout
    private lateinit var ivBackdrop: ImageView
    private lateinit var vScrim: View
    private lateinit var cardWrapper: FrameLayout
    private lateinit var blurCard: BlurView
    private lateinit var tvSubtitle: TextView
    private lateinit var etSearch: EditText
    private lateinit var btnClearSearch: ImageButton
    private lateinit var btnDate: ImageButton
    private lateinit var layoutDateBadge: LinearLayout
    private lateinit var tvDateBadge: TextView
    private lateinit var btnClearDate: ImageButton
    private lateinit var layoutChips: LinearLayout
    private lateinit var rvMoments: RecyclerView
    private lateinit var layoutEmpty: LinearLayout

    private lateinit var adapter: KeyMomentsAdapter

    private var targetUsername: String = ""
    private var deviceAddress: String = ""
    private var accentColor: Int = 0
    private var onAccentColor: Int = Color.WHITE
    private var strokeColor: Int = 0
    private var surfaceFillColor: Int = 0
    private var textPrimaryColor: Int = 0
    private var textSecondaryColor: Int = 0

    private var selectedCategory = ChatSearchEngine.KeyMomentCategory.ALL
    private var currentQuery: String = ""
    private var dateFromMs: Long? = null
    private var dateToMs: Long? = null
    private var selectedDateLabel: String? = null

    private var cachedMessages: List<ChatMessage> = emptyList()
    private var isClosing = false
    private var activeBackdropRef: Bitmap? = null

    private val chipViews = LinkedHashMap<ChatSearchEngine.KeyMomentCategory, TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)
        disableWindowTransitions()
        setContentView(R.layout.activity_chat_key_moments)

        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        setupEdgeToEdge(!isDark)

        targetUsername = intent.getStringExtra(EXTRA_CHAT_NAME).orEmpty()
        deviceAddress = intent.getStringExtra(EXTRA_DEVICE_ADDRESS).orEmpty()
        currentQuery = intent.getStringExtra(EXTRA_INITIAL_QUERY).orEmpty()

        accentColor = ColorAccentManager.getCurrentAccentColor(this)
        onAccentColor = ColorAccentManager.getOnAccentColor(accentColor)
        strokeColor = ContextCompat.getColor(this, R.color.chat_island_stroke)
        surfaceFillColor = ContextCompat.getColor(this, R.color.prime_search_bg)
        textPrimaryColor = ContextCompat.getColor(this, R.color.prime_text_primary)
        textSecondaryColor = ContextCompat.getColor(this, R.color.prime_text_secondary)

        bindViews()
        setupBackdrop(isDark)
        setupCardSurfaceAndBlur()
        setupWindowInsets()
        setupPredictiveBack()
        setupChips()
        setupListeners()
        loadChatMessagesAndFilter()
        playEnterAnimation()
    }

    private fun bindViews() {
        rootView = findViewById(R.id.keyMomentsRoot)
        ivBackdrop = findViewById(R.id.ivMomentsBackdrop)
        vScrim = findViewById(R.id.vMomentsScrim)
        cardWrapper = findViewById(R.id.keyMomentsCardWrapper)
        blurCard = findViewById(R.id.blurKeyMomentsCard)
        tvSubtitle = findViewById(R.id.tvMomentsSubtitle)
        etSearch = findViewById(R.id.etKeyMomentsSearch)
        btnClearSearch = findViewById(R.id.btnClearKeyMomentsSearch)
        btnDate = findViewById(R.id.btnKeyMomentsDate)
        layoutDateBadge = findViewById(R.id.layoutKeyMomentsDateBadge)
        tvDateBadge = findViewById(R.id.tvMomentsDateBadge)
        btnClearDate = findViewById(R.id.btnClearMomentsDate)
        layoutChips = findViewById(R.id.layoutMomentsChips)
        rvMoments = findViewById(R.id.rvKeyMoments)
        layoutEmpty = findViewById(R.id.layoutKeyMomentsEmpty)

        adapter = KeyMomentsAdapter(
            accentColor = accentColor,
            surfaceColor = surfaceFillColor,
            textPrimary = textPrimaryColor,
            textSecondary = textSecondaryColor,
            onItemClick = { item ->
                val result = Intent().apply {
                    putExtra(EXTRA_RESULT_MESSAGE_ID, item.messageId)
                    if (!item.highlightQuery.isNullOrBlank()) {
                        putExtra(EXTRA_RESULT_HIGHLIGHT_QUERY, item.highlightQuery)
                    }
                }
                setResult(RESULT_OK, result)
                dismissWithAnimation()
            }
        )
        rvMoments.layoutManager = LinearLayoutManager(this)
        rvMoments.adapter = adapter

        if (currentQuery.isNotEmpty()) {
            etSearch.setText(currentQuery)
            etSearch.setSelection(currentQuery.length)
            btnClearSearch.visibility = View.VISIBLE
        }
    }

    private fun setupBackdrop(isDark: Boolean) {
        val snapshot = pendingBackdropBitmap
        pendingBackdropBitmap = null
        activeBackdropRef = snapshot
        if (snapshot != null && !snapshot.isRecycled) {
            ivBackdrop.setImageBitmap(snapshot)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ivBackdrop.setRenderEffect(RenderEffect.createBlurEffect(28f, 28f, Shader.TileMode.CLAMP))
            }
            vScrim.setBackgroundColor(if (isDark) 0x80090E1A.toInt() else 0x5C0F172A)
        } else {
            ivBackdrop.visibility = View.GONE
            vScrim.setBackgroundColor(if (isDark) 0xA6090E1A.toInt() else 0x800F172A.toInt())
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply {
                    blurBehindRadius = 32
                }
            } catch (_: Throwable) {}
        }
    }

    private fun setupCardSurfaceAndBlur() {
        val density = resources.displayMetrics.density
        val headerBadge = findViewById<FrameLayout>(R.id.layoutMomentsBadgeIcon)
        val ivHeaderIcon = findViewById<ImageView>(R.id.ivMomentsHeaderIcon)
        headerBadge.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 12f * density
            setColor(ColorUtils.setAlphaComponent(accentColor, 34))
        }
        ivHeaderIcon.imageTintList = ColorStateList.valueOf(accentColor)

        val searchBox = findViewById<LinearLayout>(R.id.layoutMomentsSearchBox)
        searchBox.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 16f * density
            setColor(ColorUtils.setAlphaComponent(surfaceFillColor, 215))
        }

        layoutDateBadge.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 10f * density
            setColor(ColorUtils.setAlphaComponent(accentColor, 28))
        }
        findViewById<ImageView>(R.id.ivMomentsDateBadgeIcon).imageTintList = ColorStateList.valueOf(accentColor)
        tvDateBadge.setTextColor(accentColor)
        btnClearDate.imageTintList = ColorStateList.valueOf(accentColor)

        blurCard.setupBlur(
            rootView = rootView,
            blurRadius = 22f,
            tintColor = getDefaultBlurOverlayColor(this)
        )
        setBlurAutoUpdateSafe(blurCard, true)
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val density = resources.displayMetrics.density
            val dm = resources.displayMetrics
            val maxW = (560f * density).toInt()
            val sideMargin = (16f * density).toInt()
            val availW = (dm.widthPixels - sideMargin * 2).coerceAtLeast(1)
            val bottomInset = maxOf(sys.bottom, ime.bottom)
            val topInset = sys.top + (16f * density).toInt()
            val botMargin = bottomInset + (16f * density).toInt()
            val availH = (dm.heightPixels - topInset - botMargin).coerceAtLeast((280f * density).toInt())
            val targetH = (availH * 0.86f).toInt().coerceAtMost((680f * density).toInt())

            val lp = cardWrapper.layoutParams as FrameLayout.LayoutParams
            lp.width = minOf(availW, maxW)
            lp.height = targetH
            lp.topMargin = topInset
            lp.bottomMargin = botMargin
            cardWrapper.layoutParams = lp
            insets
        }
    }

    private fun setupPredictiveBack() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackStarted(backEvent: BackEventCompat) {
                if (!PrimeTransitions.areAnimationsDisabled(this@ChatKeyMomentsActivity)) {
                    cardWrapper.animate().cancel()
                }
            }

            override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                if (PrimeTransitions.areAnimationsDisabled(this@ChatKeyMomentsActivity)) return
                val progress = backEvent.progress.coerceIn(0f, 1f)
                val scale = 1f - 0.08f * progress
                cardWrapper.scaleX = scale
                cardWrapper.scaleY = scale
                cardWrapper.alpha = 1f - 0.35f * progress
                vScrim.alpha = 1f - 0.4f * progress
            }

            override fun handleOnBackCancelled() {
                if (PrimeTransitions.areAnimationsDisabled(this@ChatKeyMomentsActivity)) return
                cardWrapper.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(160L)
                    .setInterpolator(M3E_OPEN_INTERPOLATOR)
                    .start()
                vScrim.animate().alpha(1f).setDuration(160L).start()
            }

            override fun handleOnBackPressed() {
                dismissWithAnimation()
            }
        })
    }

    private fun setupChips() {
        val isNotesChat = NotesHelper.isNotesTarget(targetUsername) || NotesHelper.isNotesTarget(deviceAddress)
        val categories = buildList {
            add(ChatSearchEngine.KeyMomentCategory.ALL to "Все")
            add(ChatSearchEngine.KeyMomentCategory.PINNED to "Закреплённые")
            add(ChatSearchEngine.KeyMomentCategory.LINKS to "Ссылки")
            add(ChatSearchEngine.KeyMomentCategory.IMPORTANT to "Важное и даты")
            if (!isNotesChat) {
                add(ChatSearchEngine.KeyMomentCategory.REACTIONS to "Реакции")
            }
            add(ChatSearchEngine.KeyMomentCategory.MEDIA to "Медиа и файлы")
        }
        val density = resources.displayMetrics.density
        layoutChips.removeAllViews()
        chipViews.clear()

        for ((idx, pair) in categories.withIndex()) {
            val (category, title) = pair
            val chip = TextView(this).apply {
                text = title
                textSize = 13f
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                setPadding(
                    (12f * density).toInt(),
                    (8f * density).toInt(),
                    (12f * density).toInt(),
                    (8f * density).toInt()
                )
                minHeight = (36f * density).toInt()
                gravity = android.view.Gravity.CENTER
                isClickable = true
                isFocusable = true
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx > 0) marginStart = (8f * density).toInt()
                }
                setOnClickListener {
                    if (selectedCategory != category) {
                        selectedCategory = category
                        refreshChipStyles()
                        applyFilterAsync()
                    }
                }
            }
            chip.addBounceTouchEffect()
            layoutChips.addView(chip)
            chipViews[category] = chip
        }
        refreshChipStyles()
    }

    private fun refreshChipStyles() {
        val density = resources.displayMetrics.density
        for ((category, chip) in chipViews) {
            val selected = category == selectedCategory
            chip.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 12f * density
                if (selected) {
                    setColor(accentColor)
                } else {
                    setColor(ColorUtils.setAlphaComponent(surfaceFillColor, 180))
                }
            }
            chip.setTextColor(if (selected) onAccentColor else textPrimaryColor)
        }
    }

    private fun setupListeners() {
        vScrim.setOnClickListener { dismissWithAnimation() }
        findViewById<ImageButton>(R.id.btnCloseKeyMoments).setOnClickListener { dismissWithAnimation() }
        btnClearSearch.setOnClickListener {
            etSearch.setText("")
        }
        btnDate.setOnClickListener { showDateFilterMenu() }
        btnClearDate.setOnClickListener {
            dateFromMs = null
            dateToMs = null
            selectedDateLabel = null
            updateDateBadgeUi()
            applyFilterAsync()
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val next = s?.toString()?.trim().orEmpty()
                btnClearSearch.visibility = if (next.isEmpty()) View.GONE else View.VISIBLE
                if (next != currentQuery) {
                    currentQuery = next
                    applyFilterAsync()
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun showDateFilterMenu() {
        val options = if (dateFromMs != null) {
            arrayOf("Сегодня", "Вчера", "За последние 7 дней", "Выбрать дату", "Сбросить дату")
        } else {
            arrayOf("Сегодня", "Вчера", "За последние 7 дней", "Выбрать дату")
        }
        PrimeBlurDialog.showList(this, "Фильтр по дате", options, null) { index, _ ->
            when (index) {
                0 -> {
                    val bounds = ChatSearchEngine.dayBoundsForTimestamp(System.currentTimeMillis())
                    dateFromMs = bounds.first
                    dateToMs = bounds.second
                    selectedDateLabel = "Сегодня"
                    updateDateBadgeUi()
                    applyFilterAsync()
                }
                1 -> {
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                    val bounds = ChatSearchEngine.dayBoundsForTimestamp(cal.timeInMillis)
                    dateFromMs = bounds.first
                    dateToMs = bounds.second
                    selectedDateLabel = "Вчера"
                    updateDateBadgeUi()
                    applyFilterAsync()
                }
                2 -> {
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }
                    val startBounds = ChatSearchEngine.dayBoundsForTimestamp(cal.timeInMillis)
                    val endBounds = ChatSearchEngine.dayBoundsForTimestamp(System.currentTimeMillis())
                    dateFromMs = startBounds.first
                    dateToMs = endBounds.second
                    selectedDateLabel = "За 7 дней"
                    updateDateBadgeUi()
                    applyFilterAsync()
                }
                3 -> openSystemDatePicker()
                4 -> {
                    dateFromMs = null
                    dateToMs = null
                    selectedDateLabel = null
                    updateDateBadgeUi()
                    applyFilterAsync()
                }
            }
        }
    }

    private fun openSystemDatePicker() {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                val picked = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, dayOfMonth)
                }
                val bounds = ChatSearchEngine.dayBoundsForTimestamp(picked.timeInMillis)
                dateFromMs = bounds.first
                dateToMs = bounds.second
                selectedDateLabel = ChatSearchEngine.formatDateBadge(picked.timeInMillis)
                updateDateBadgeUi()
                applyFilterAsync()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun updateDateBadgeUi() {
        val active = dateFromMs != null && !selectedDateLabel.isNullOrBlank()
        layoutDateBadge.visibility = if (active) View.VISIBLE else View.GONE
        if (active) {
            tvDateBadge.text = selectedDateLabel
            btnDate.imageTintList = ColorStateList.valueOf(accentColor)
        } else {
            btnDate.imageTintList = ColorStateList.valueOf(textSecondaryColor)
        }
    }

    private fun loadChatMessagesAndFilter() {
        val rawName = targetUsername
        val rawAddr = deviceAddress
        ioExecutor.execute {
            val primaryKey = when {
                rawName.isNotBlank() -> rawName
                rawAddr.isNotBlank() -> rawAddr
                else -> ""
            }
            val list = if (primaryKey.isNotEmpty()) {
                ChatHistoryManager.loadMessages(applicationContext, primaryKey).toMutableList()
            } else {
                mutableListOf()
            }
            if (list.isEmpty() && rawAddr.isNotBlank() && !rawAddr.equals(primaryKey, ignoreCase = true)) {
                list.addAll(ChatHistoryManager.loadMessages(applicationContext, rawAddr))
            }
            cachedMessages = list
            val moments = ChatSearchEngine.extractKeyMoments(
                applicationContext,
                rawName,
                rawAddr,
                cachedMessages,
                selectedCategory,
                currentQuery,
                dateFromMs,
                dateToMs
            )
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    renderMoments(moments)
                }
            }
        }
    }

    private fun applyFilterAsync() {
        val msgs = cachedMessages
        val cat = selectedCategory
        val query = currentQuery
        val from = dateFromMs
        val to = dateToMs
        val rawName = targetUsername
        val rawAddr = deviceAddress

        ioExecutor.execute {
            val moments = ChatSearchEngine.extractKeyMoments(
                applicationContext,
                rawName,
                rawAddr,
                msgs,
                cat,
                query,
                from,
                to
            )
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    renderMoments(moments)
                }
            }
        }
    }

    private fun renderMoments(moments: List<ChatSearchEngine.KeyMomentItem>) {
        adapter.submitList(moments)
        val displayChatName = when {
            targetUsername.equals("notes_chat_item", ignoreCase = true) ||
                targetUsername.equals("Заметки", ignoreCase = true) -> "Заметки"
            targetUsername.isNotBlank() -> AvatarManager.getContactDisplayName(this, deviceAddress, targetUsername, targetUsername)
            else -> "Чат"
        }
        tvSubtitle.text = "$displayChatName · ${formatMomentsCount(moments.size)}"
        val empty = moments.isEmpty()
        layoutEmpty.visibility = if (empty) View.VISIBLE else View.GONE
        rvMoments.visibility = if (empty) View.GONE else View.VISIBLE
    }

    private fun formatMomentsCount(count: Int): String {
        val mod100 = count % 100
        val mod10 = count % 10
        val word = when {
            mod100 in 11..14 -> "моментов"
            mod10 == 1 -> "момент"
            mod10 in 2..4 -> "момента"
            else -> "моментов"
        }
        return "$count $word"
    }

    private fun playEnterAnimation() {
        if (PrimeTransitions.areAnimationsDisabled(this)) {
            vScrim.alpha = 1f
            cardWrapper.alpha = 1f
            cardWrapper.scaleX = 1f
            cardWrapper.scaleY = 1f
            return
        }
        vScrim.alpha = 0f
        cardWrapper.alpha = 0f
        cardWrapper.scaleX = 0.94f
        cardWrapper.scaleY = 0.94f
        vScrim.animate()
            .alpha(1f)
            .setDuration(180L)
            .setInterpolator(M3E_OPEN_INTERPOLATOR)
            .start()
        cardWrapper.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(200L)
            .setInterpolator(M3E_OPEN_INTERPOLATOR)
            .start()
    }

    private fun dismissWithAnimation() {
        if (isClosing) return
        isClosing = true
        hideKeyboard()
        if (PrimeTransitions.areAnimationsDisabled(this)) {
            finish()
            disableWindowTransitions()
            return
        }
        vScrim.animate()
            .alpha(0f)
            .setDuration(150L)
            .setInterpolator(M3E_CLOSE_INTERPOLATOR)
            .start()
        cardWrapper.animate()
            .alpha(0f)
            .scaleX(0.95f)
            .scaleY(0.95f)
            .setDuration(160L)
            .setInterpolator(M3E_CLOSE_INTERPOLATOR)
            .withEndAction {
                finish()
                disableWindowTransitions()
            }
            .start()
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(etSearch.windowToken, 0)
    }

    @Suppress("DEPRECATION")
    private fun disableWindowTransitions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            overridePendingTransition(0, 0)
        }
    }

    override fun onResume() {
        super.onResume()
        if (::blurCard.isInitialized) {
            setBlurAutoUpdateSafe(blurCard, true)
        }
    }

    override fun onPause() {
        if (::blurCard.isInitialized) {
            setBlurAutoUpdateSafe(blurCard, false)
        }
        super.onPause()
    }

    override fun onDestroy() {
        if (::cardWrapper.isInitialized) cardWrapper.animate().cancel()
        if (::vScrim.isInitialized) vScrim.animate().cancel()
        super.onDestroy()
        ioExecutor.shutdownNow()
        setBlurAutoUpdateSafe(blurCard, false)
        ivBackdrop.setImageDrawable(null)
        activeBackdropRef?.let {
            if (!it.isRecycled) it.recycle()
        }
        activeBackdropRef = null
        pendingBackdropBitmap = null
    }

    private class KeyMomentsAdapter(
        private val accentColor: Int,
        private val surfaceColor: Int,
        private val textPrimary: Int,
        private val textSecondary: Int,
        private val onItemClick: (ChatSearchEngine.KeyMomentItem) -> Unit
    ) : RecyclerView.Adapter<KeyMomentsAdapter.MomentViewHolder>() {

        private val items = ArrayList<ChatSearchEngine.KeyMomentItem>()

        fun submitList(newItems: List<ChatSearchEngine.KeyMomentItem>) {
            items.clear()
            items.addAll(newItems)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MomentViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_key_moment, parent, false)
            return MomentViewHolder(view)
        }

        override fun onBindViewHolder(holder: MomentViewHolder, position: Int) {
            val item = items[position]
            val density = holder.itemView.resources.displayMetrics.density

            holder.card.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 16f * density
                setColor(ColorUtils.setAlphaComponent(surfaceColor, 190))
            }
            holder.badge.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 10f * density
                setColor(ColorUtils.setAlphaComponent(accentColor, 30))
            }

            val iconRes = when (item.category) {
                ChatSearchEngine.KeyMomentCategory.PINNED -> R.drawable.ic_pin
                ChatSearchEngine.KeyMomentCategory.LINKS -> R.drawable.ic_format_link
                ChatSearchEngine.KeyMomentCategory.IMPORTANT -> R.drawable.ic_clock
                ChatSearchEngine.KeyMomentCategory.REACTIONS -> R.drawable.ic_heart
                ChatSearchEngine.KeyMomentCategory.MEDIA -> R.drawable.ic_photo
                ChatSearchEngine.KeyMomentCategory.ALL -> R.drawable.ic_star
            }
            holder.ivCategory.setImageResource(iconRes)
            holder.ivCategory.imageTintList = ColorStateList.valueOf(accentColor)

            holder.tvCategory.text = item.categoryLabel
            holder.tvCategory.setTextColor(accentColor)
            holder.tvMeta.text = "${item.senderLabel} · ${item.formattedTime} · ${item.formattedDate}"
            holder.tvMeta.setTextColor(textSecondary)

            holder.tvTitle.text = item.title
            holder.tvTitle.setTextColor(textPrimary)

            if (item.snippet.isNotBlank() && item.snippet != item.title) {
                holder.tvSnippet.visibility = View.VISIBLE
                holder.tvSnippet.text = item.snippet
                holder.tvSnippet.setTextColor(textSecondary)
            } else {
                holder.tvSnippet.visibility = View.GONE
            }

            val path = item.mediaPreviewPath
            if (!path.isNullOrBlank()) {
                holder.ivThumb.visibility = View.VISIBLE
                val prevPath = holder.ivThumb.getTag(R.id.tag_media_path_key) as? String
                if (prevPath != path || holder.ivThumb.drawable == null) {
                    val samePath = prevPath == path
                    holder.ivThumb.setTag(R.id.tag_media_path_key, path)
                    Glide.with(holder.ivThumb)
                        .load(File(path))
                        .centerCrop()
                        .dontAnimate()
                        .placeholder(if (samePath) holder.ivThumb.drawable else null)
                        .listener(object : com.bumptech.glide.request.RequestListener<android.graphics.drawable.Drawable> {
                            override fun onLoadFailed(
                                e: com.bumptech.glide.load.engine.GlideException?,
                                model: Any?,
                                target: com.bumptech.glide.request.target.Target<android.graphics.drawable.Drawable>,
                                isFirstResource: Boolean
                            ): Boolean {
                                holder.ivThumb.visibility = View.GONE
                                return false
                            }

                            override fun onResourceReady(
                                resource: android.graphics.drawable.Drawable,
                                model: Any,
                                target: com.bumptech.glide.request.target.Target<android.graphics.drawable.Drawable>?,
                                dataSource: com.bumptech.glide.load.DataSource,
                                isFirstResource: Boolean
                            ): Boolean = false
                        })
                        .into(holder.ivThumb)
                }
            } else {
                holder.ivThumb.setTag(R.id.tag_media_path_key, null)
                holder.ivThumb.visibility = View.GONE
            }

            holder.card.addBounceTouchEffect()
            holder.card.setOnClickListener { onItemClick(item) }
        }

        override fun getItemCount(): Int = items.size

        class MomentViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val card: LinearLayout = view.findViewById(R.id.layoutMomentCard)
            val badge: FrameLayout = view.findViewById(R.id.layoutMomentCategoryBadge)
            val ivCategory: ImageView = view.findViewById(R.id.ivMomentCategoryIcon)
            val tvCategory: TextView = view.findViewById(R.id.tvMomentCategory)
            val tvMeta: TextView = view.findViewById(R.id.tvMomentMeta)
            val tvTitle: TextView = view.findViewById(R.id.tvMomentTitle)
            val tvSnippet: TextView = view.findViewById(R.id.tvMomentSnippet)
            val ivThumb: ImageView = view.findViewById(R.id.ivMomentThumb)
        }
    }
}
