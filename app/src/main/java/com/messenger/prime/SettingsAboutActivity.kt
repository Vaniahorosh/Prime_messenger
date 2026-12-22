package com.messenger.prime

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextUtils
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.google.android.material.card.MaterialCardView
import com.google.android.material.shape.CornerFamily
import com.google.android.material.shape.ShapeAppearanceModel
import com.messenger.prime.browser.AppBrowserManager
import com.messenger.prime.databinding.ActivitySettingsAboutBinding
import com.messenger.prime.shapes.M3EDrawable
import com.messenger.prime.shapes.M3EShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random

class SettingsAboutActivity : BaseSettingsDetailActivity() {

    private companion object {
        const val HEART_API_BASE = "https://abacus.jasoncameron.dev"
        const val HEART_NS = "vaniahorosh-prime-messenger"
        const val HEART_KEY = "hearts"
        const val HEART_COOLDOWN_MS = 24L * 60L * 60L * 1000L
        const val PREF_GLOBAL_HEARTS = "thanks_global_heart_count"
        const val PREF_HEART_LAST_TS = "thanks_heart_last_ts"
    }

    private lateinit var b: ActivitySettingsAboutBinding
    private val creditFrameAnimators = mutableListOf<ObjectAnimator>()
    private var isSendingHeart = false

    private data class CreditPerson(
        val name: String,
        val role: String? = null,
        val avatarResId: Int? = null,
        val monogram: String? = null,
        val url: String? = null
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySettingsAboutBinding.inflate(layoutInflater)
        setContentView(b.root)

        val versionName = try {
            val pInfo = packageManager.getPackageInfo(packageName, 0)
            val vName = pInfo.versionName ?: BuildConfig.VERSION_NAME
            getString(R.string.settings_about_version_simple_format, vName)
        } catch (_: Exception) {
            getString(R.string.settings_about_version_simple_format, BuildConfig.VERSION_NAME)
        }
        b.tvAppVersion.text = versionName

        setupDetailHeroChrome(
            rootView = b.root,
            heroStage = b.layoutAboutHeroStage,
            heroOverlay = b.layoutAboutHeroOverlay,
            scrollView = b.scrollAboutSettings,
            title = getString(R.string.settings_about_title),
            subtitle = null,
            heroHeightFraction = 0.34f,
            heroMinDp = 244,
            heroMaxDp = 304,
            animatedCards = listOf(b.layoutAboutActions, b.cardThanks)
        )

        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)

        b.vAboutHeroWallpaper.setLiveTempWallpaper(
            ChatWallpaper(
                id = "about_hero_backdrop",
                name = "About",
                type = "MATERIAL",
                patternType = "material_all",
                isAnimated = false
            )
        )

        val heroBgAlpha = if (isDark) 72 else 38
        b.flAboutHeroIcon.background = M3EDrawable(
            shape = M3EShapes.cookie7Sided,
            color = ColorUtils.setAlphaComponent(accentColor, heroBgAlpha)
        )
        b.ivAboutHeroLogo.imageTintList = ColorStateList.valueOf(accentColor)
        b.flAboutHeroIcon.addBounceTouchEffect()

        applyHorizontalSegmentedShape(b.cardGithub, isLeft = true)
        applyHorizontalSegmentedShape(b.cardCheckUpdate, isLeft = false)

        SettingsSupport.applyM3EBadgeIcon(b.ivIconGithub, accentColor, M3EShapes.clover4Leaf, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconCheckUpdate, accentColor, M3EShapes.verySunny, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivThanksIcon, accentColor, M3EShapes.cookie6Sided, isDark)

        b.tvTitleThanks.setTextColor(accentColor)

        b.cardGithub.addBounceTouchEffect()
        b.cardCheckUpdate.addBounceTouchEffect()

        b.cardGithub.setOnClickListener {
            AppBrowserManager.openUrl(this, "https://github.com/Vaniahorosh/Prime_messenger")
        }

        b.cardCheckUpdate.setOnClickListener {
            UpdateChecker.checkForUpdates(this, manualCheck = true)
            PrimeNotification.show(this, getString(R.string.settings_about_searching_updates))
        }

        setupThanksCard(accentColor, isDark)
        ColorAccentManager.tintViewTree(b.root, accentColor)
    }

    private fun applyHorizontalSegmentedShape(card: MaterialCardView, isLeft: Boolean) {
        val density = resources.displayMetrics.density
        val outer = 24f * density
        val inner = 10f * density
        val leftRadius = if (isLeft) outer else inner
        val rightRadius = if (isLeft) inner else outer

        card.strokeWidth = 0
        card.cardElevation = 0f
        card.shapeAppearanceModel = ShapeAppearanceModel.builder()
            .setTopLeftCorner(CornerFamily.ROUNDED, leftRadius)
            .setBottomLeftCorner(CornerFamily.ROUNDED, leftRadius)
            .setTopRightCorner(CornerFamily.ROUNDED, rightRadius)
            .setBottomRightCorner(CornerFamily.ROUNDED, rightRadius)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupThanksCard(accentColor: Int, isDark: Boolean) {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        var heartCount = sharedPrefs.getInt(PREF_GLOBAL_HEARTS, sharedPrefs.getInt("thanks_heart_count", 1)).coerceAtLeast(1)

        val isRateLimited = {
            val lastTs = sharedPrefs.getLong(PREF_HEART_LAST_TS, 0L)
            (System.currentTimeMillis() - lastTs) < HEART_COOLDOWN_MS
        }

        val updateHeartBadge = {
            b.layoutHeartBadge.visibility = View.VISIBLE
            b.tvHeartCount.text = heartCount.toString()
            b.layoutHeartBadge.alpha = if (isRateLimited()) 0.85f else 1f
        }
        updateHeartBadge()

        // Fetch official global heart counter from the same backend as the website
        lifecycleScope.launch(Dispatchers.IO) {
            val remoteVal = fetchHeartCounter(hit = false)
            if (remoteVal != null && remoteVal >= 0) {
                sharedPrefs.edit().putInt(PREF_GLOBAL_HEARTS, remoteVal).apply()
                withContext(Dispatchers.Main) {
                    if (!isFinishing && !isDestroyed) {
                        heartCount = remoteVal
                        updateHeartBadge()
                    }
                }
            }
        }

        val triggerLike = { x: Float, y: Float ->
            if (!isSendingHeart) {
                if (isRateLimited()) {
                    b.layoutHeartBadge.animate().cancel()
                    b.layoutHeartBadge.translationX = -8f * resources.displayMetrics.density
                    b.layoutHeartBadge.animate()
                        .translationX(0f)
                        .setDuration(260)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                    b.layoutHeartBadge.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    PrimeNotification.show(this, "Вы уже поддержали создателей")
                } else {
                    isSendingHeart = true
                    sharedPrefs.edit()
                        .putLong(PREF_HEART_LAST_TS, System.currentTimeMillis())
                        .apply()

                    heartCount++
                    sharedPrefs.edit().putInt(PREF_GLOBAL_HEARTS, heartCount).apply()
                    updateHeartBadge()

                    b.layoutHeartBadge.animate().cancel()
                    b.layoutHeartBadge.scaleX = 1.25f
                    b.layoutHeartBadge.scaleY = 1.25f
                    b.layoutHeartBadge.animate()
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .setDuration(200)
                        .start()

                    b.cardThanks.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    spawnFloatingHeart(x, y)

                    lifecycleScope.launch(Dispatchers.IO) {
                        val remoteVal = fetchHeartCounter(hit = true)
                        if (remoteVal != null && remoteVal >= 0) {
                            sharedPrefs.edit().putInt(PREF_GLOBAL_HEARTS, remoteVal).apply()
                            withContext(Dispatchers.Main) {
                                if (!isFinishing && !isDestroyed) {
                                    heartCount = remoteVal
                                    updateHeartBadge()
                                }
                            }
                        }
                        withContext(Dispatchers.Main) {
                            isSendingHeart = false
                        }
                    }
                }
            }
        }

        b.layoutHeartBadge.isClickable = true
        b.layoutHeartBadge.isFocusable = true
        b.layoutHeartBadge.setOnClickListener {
            val badgeX = b.layoutHeartBadge.x + b.layoutHeartBadge.width * 0.5f
            val badgeY = b.layoutHeartBadge.y + b.layoutHeartBadge.height * 0.5f
            triggerLike(badgeX, badgeY)
        }

        renderCreditsCards(accentColor, isDark)

        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                triggerLike(e.x, e.y)
                return true
            }
        })

        b.cardThanks.setOnTouchListener { v, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                v.performClick()
            }
            gestureDetector.onTouchEvent(event)
            false
        }
    }

    private fun fetchHeartCounter(hit: Boolean): Int? {
        val action = if (hit) "hit" else "get"
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("$HEART_API_BASE/$action/$HEART_NS/$HEART_KEY")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                useCaches = false
            }
            if (conn.responseCode in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                if (json.has("value")) json.optInt("value", -1).takeIf { it >= 0 } else null
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun renderCreditsCards(accentColor: Int, isDark: Boolean) {
        creditFrameAnimators.forEach { it.cancel() }
        creditFrameAnimators.clear()
        b.layoutCoreCredits.removeAllViews()
        b.layoutOtherCredits.removeAllViews()

        val rotatingShapeKeys = AvatarFrameHelper.AVAILABLE_FRAMES
            .map { it.key }
            .filter { it != AvatarFrameHelper.DEFAULT_FRAME_KEY }
        val animsDisabled = PrimeTransitions.areAnimationsDisabled(this)
        val density = resources.displayMetrics.density
        val strokeColor = ColorUtils.setAlphaComponent(accentColor, if (isDark) 130 else 95)
        val dividerColor = ContextCompat.getColor(this, R.color.prime_divider)
        val itemSurface = ContextCompat.getColor(this, R.color.prime_base)
        val textPrimary = ContextCompat.getColor(this, R.color.prime_text_primary)
        val monogramBg = ColorUtils.setAlphaComponent(accentColor, if (isDark) 62 else 36)

        fun pickRandomShape(exclude: String? = null): String {
            val pool = if (exclude != null) rotatingShapeKeys.filter { it != exclude } else rotatingShapeKeys
            return pool.randomOrNull() ?: AvatarFrameHelper.DEFAULT_FRAME_KEY
        }

        fun buildRotatingAvatar(person: CreditPerson, sizeDp: Int): AvatarFrameLayout {
            val sizePx = (sizeDp * density).toInt()
            var currentShape = pickRandomShape()
            val frame = AvatarFrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
                setFrameStyle(
                    frameKey = currentShape,
                    strokeColor = strokeColor,
                    strokeWidthPx = 1.5f * density,
                    fillColor = if (person.avatarResId == null) monogramBg else Color.TRANSPARENT
                )
                isClickable = true
                isFocusable = true
            }

            if (person.avatarResId != null) {
                val img = ImageView(this).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageResource(person.avatarResId)
                    contentDescription = person.name
                }
                frame.addView(img)
            } else {
                val monogramTv = TextView(this).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    gravity = Gravity.CENTER
                    text = person.monogram ?: person.name.take(1).uppercase()
                    setTextColor(accentColor)
                    textSize = if (sizeDp >= 52) 17f else 15f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                }
                frame.addView(monogramTv)
            }

            frame.setOnClickListener { v ->
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                currentShape = pickRandomShape(exclude = currentShape)
                val nextShape = currentShape
                if (animsDisabled) {
                    frame.setFrameStyle(
                        frameKey = nextShape,
                        strokeColor = strokeColor,
                        strokeWidthPx = 2f * density,
                        fillColor = if (person.avatarResId == null) monogramBg else Color.TRANSPARENT
                    )
                } else {
                    frame.animate().cancel()
                    frame.animate()
                        .scaleX(0.84f)
                        .scaleY(0.84f)
                        .alpha(0.65f)
                        .setDuration(110L)
                        .setInterpolator(FastOutSlowInInterpolator())
                        .withEndAction {
                            if (isFinishing || isDestroyed) return@withEndAction
                            frame.setFrameStyle(
                                frameKey = nextShape,
                                strokeColor = strokeColor,
                                strokeWidthPx = if (sizeDp >= 80) 2f * density else 1.5f * density,
                                fillColor = if (person.avatarResId == null) monogramBg else Color.TRANSPARENT
                            )
                            frame.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .alpha(1f)
                                .setDuration(220L)
                                .setInterpolator(OvershootInterpolator(1.6f))
                                .start()
                        }
                        .start()
                }
            }

            if (!animsDisabled) {
                val startAngle = Random.nextFloat() * 360f
                val reverse = Random.nextBoolean()
                val durationMs = Random.nextLong(16000L, 28000L)
                val animator = ObjectAnimator.ofFloat(
                    frame,
                    AvatarFrameLayout.FRAME_ROTATION,
                    startAngle,
                    if (reverse) startAngle - 360f else startAngle + 360f
                ).apply {
                    duration = durationMs
                    repeatCount = ObjectAnimator.INFINITE
                    interpolator = LinearInterpolator()
                    start()
                }
                creditFrameAnimators.add(animator)
            }

            return frame
        }

        val coreCreators = listOf(
            CreditPerson(
                name = "Vaniahorosh",
                role = "Главный разработчик",
                avatarResId = R.drawable.credit_vaniahorosh,
                url = "https://github.com/Vaniahorosh"
            ),
            CreditPerson(
                name = "Иван",
                role = "Автор идеи",
                avatarResId = R.drawable.credit_ivan
            ),
            CreditPerson(
                name = "Sora 2 / Vaniahorosh",
                role = "Автор визуализации",
                monogram = "S2"
            ),
            CreditPerson(
                name = "Gemini, Claude Code",
                role = "Помощник программиста",
                monogram = "AI"
            )
        )

        val gapPx = (10 * density).toInt()
        coreCreators.forEachIndexed { idx, person ->
            val card = MaterialCardView(this).apply {
                radius = 24f * density
                cardElevation = 0f
                strokeWidth = (1 * density).toInt().coerceAtLeast(1)
                setStrokeColor(ColorStateList.valueOf(dividerColor))
                setCardBackgroundColor(itemSurface)
                isClickable = person.url != null
                isFocusable = person.url != null
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx > 0) topMargin = gapPx
                }
                if (person.url != null) {
                    addBounceTouchEffect()
                    setOnClickListener {
                        AppBrowserManager.openUrl(this@SettingsAboutActivity, person.url)
                    }
                }
            }

            val colInner = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding((16 * density).toInt(), (18 * density).toInt(), (16 * density).toInt(), (18 * density).toInt())
            }

            val hasAvatar = person.avatarResId != null

            // Role on top
            colInner.addView(TextView(this).apply {
                text = person.role.orEmpty()
                setTextColor(accentColor)
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = if (hasAvatar) (12 * density).toInt() else (4 * density).toInt()
                }
            })

            // Big rotating M3E avatar centered in the middle (only for creators with photos)
            if (hasAvatar) {
                colInner.addView(buildRotatingAvatar(person, sizeDp = 108))
            }

            // Name/nick below the avatar
            colInner.addView(TextView(this).apply {
                text = person.name
                setTextColor(textPrimary)
                textSize = 18f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (hasAvatar) topMargin = (12 * density).toInt()
                }
            })

            card.addView(colInner)
            b.layoutCoreCredits.addView(card)
        }

        val otherCreators = listOf(
            CreditPerson("Григорий Хрюнов", avatarResId = R.drawable.credit_grigoriy_hryunov),
            CreditPerson("Креветки с акулами и круто", avatarResId = R.drawable.credit_krevetka_kruto),
            CreditPerson("Бочка регенератор", avatarResId = R.drawable.credit_bochka),
            CreditPerson("Финский снайпер", avatarResId = R.drawable.credit_finnish_sniper),
            CreditPerson("Тупейший сынище", avatarResId = R.drawable.credit_tupeyshiy),
            CreditPerson("Умнейший сынище", avatarResId = R.drawable.credit_umneyshiy),
            CreditPerson("Леха Тайлер", avatarResId = R.drawable.credit_leha_tyler),
            CreditPerson("Сургута не существует", avatarResId = R.drawable.credit_surgut),
            CreditPerson("Сырники", monogram = "С"),
            CreditPerson("Игра на виолончели", avatarResId = R.drawable.credit_cello),
            CreditPerson("Разгон ксеон", monogram = "Х"),
            CreditPerson("Мужик Иволга", avatarResId = R.drawable.credit_muzhik_ivolga),
            CreditPerson("Моя прайм эра", avatarResId = R.drawable.credit_prime_era),
            CreditPerson("Ждун", avatarResId = R.drawable.credit_zhdun)
        )

        for (i in otherCreators.indices step 2) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (i > 0) topMargin = gapPx
                }
            }

            for (col in 0 until 2) {
                val person = otherCreators.getOrNull(i + col)
                if (person == null) {
                    rowLayout.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, 1, 1f).apply {
                            if (col == 1) marginStart = gapPx
                        }
                    })
                    continue
                }
                val itemCard = MaterialCardView(this).apply {
                    radius = 18f * density
                    cardElevation = 0f
                    strokeWidth = (1 * density).toInt().coerceAtLeast(1)
                    setStrokeColor(ColorStateList.valueOf(dividerColor))
                    setCardBackgroundColor(itemSurface)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (col == 1) marginStart = gapPx
                    }
                }
                val inner = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding((10 * density).toInt(), (12 * density).toInt(), (10 * density).toInt(), (12 * density).toInt())
                }
                inner.addView(buildRotatingAvatar(person, sizeDp = 50))
                inner.addView(TextView(this).apply {
                    text = person.name
                    setTextColor(textPrimary)
                    textSize = 12f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    gravity = Gravity.CENTER
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = (8 * density).toInt()
                    }
                })
                itemCard.addView(inner)
                rowLayout.addView(itemCard)
            }
            b.layoutOtherCredits.addView(rowLayout)
        }
    }

    private fun spawnFloatingHeart(x: Float, y: Float) {
        val density = resources.displayMetrics.density
        val heartSize = (48 * density).toInt()
        val heartView = ImageView(this).apply {
            setImageResource(R.drawable.ic_heart)
            layoutParams = FrameLayout.LayoutParams(heartSize, heartSize)
            this.x = (x - heartSize / 2f).coerceAtLeast(0f)
            this.y = (y - heartSize / 2f).coerceAtLeast(0f)
            scaleX = 0.3f
            scaleY = 0.3f
            alpha = 1.0f
            rotation = (-20..20).random().toFloat()
        }

        b.overlayHeartsContainer.addView(heartView)
        val targetY = heartView.y - (120 * density)

        heartView.animate()
            .scaleX(1.2f)
            .scaleY(1.2f)
            .translationYBy(-40 * density)
            .setDuration(200)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                if (isFinishing || isDestroyed) return@withEndAction
                heartView.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .y(targetY)
                    .alpha(0f)
                    .setDuration(600)
                    .setInterpolator(AccelerateInterpolator())
                    .withEndAction {
                        if (!isFinishing && !isDestroyed) {
                            b.overlayHeartsContainer.removeView(heartView)
                        }
                    }
                    .start()
            }
            .start()
    }

    override fun onDestroy() {
        creditFrameAnimators.forEach { it.cancel() }
        creditFrameAnimators.clear()
        if (::b.isInitialized) {
            b.layoutHeartBadge.animate().cancel()
            for (i in 0 until b.overlayHeartsContainer.childCount) {
                b.overlayHeartsContainer.getChildAt(i).animate().cancel()
            }
            b.overlayHeartsContainer.removeAllViews()
        }
        super.onDestroy()
    }
}
