package com.messenger.prime

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.messenger.prime.shapes.M3EShapes
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class WinterSnowOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private data class Flake(
        var x: Float = 0f,
        var y: Float = 0f,
        var depth: Float = 0.5f,
        var sizeScale: Float = 1f,
        var swayPhase: Float = 0f,
        var swayFreq: Float = 1f,
        var swayAmp: Float = 12f,
        var rotation: Float = 0f,
        var rotationSpeed: Float = 0f,
        var shapeIndex: Int = 0,
        var isDot: Boolean = true,
        var colorVariant: Int = 0
    )

    companion object {
        private const val MAX_FLAKES = 115
        private const val SPRITE_SIZE_PX = 36
        private const val SPRITE_HALF_PX = SPRITE_SIZE_PX * 0.5f
        private const val SPRITE_SHAPE_RADIUS_PX = 15.5f
        private const val MAX_DRIFT_BITMAP_WIDTH = 2048
        private const val MAX_DRIFT_BITMAP_HEIGHT = 384

        private const val COLOR_LIGHT_FLAKE_0 = 0xFF38BDF8.toInt()
        private const val COLOR_LIGHT_FLAKE_1 = 0xFF60A5FA.toInt()
        private const val COLOR_LIGHT_FLAKE_2 = 0xFF93C5FD.toInt()
        private const val COLOR_DARK_FLAKE_0 = 0xFFFFFFFF.toInt()
        private const val COLOR_DARK_FLAKE_1 = 0xFFE0F2FE.toInt()
        private const val COLOR_DARK_FLAKE_2 = 0xFFBAE6FD.toInt()

        private const val COLOR_DRIFT_DARK_BACK = 0xFF7BA0C7.toInt()
        private const val COLOR_DRIFT_DARK_MID = 0xFFCBD5E1.toInt()
        private const val COLOR_DRIFT_DARK_FRONT_TOP = 0xFFF1F5F9.toInt()
        private const val COLOR_DRIFT_DARK_FRONT_BOTTOM = 0xFFCBD5E1.toInt()
        private const val COLOR_DRIFT_LIGHT_BACK = 0xFF93C5FD.toInt()
        private const val COLOR_DRIFT_LIGHT_MID = 0xFFBFDBFE.toInt()
        private const val COLOR_DRIFT_LIGHT_FRONT_TOP = 0xFFFFFFFF.toInt()
        private const val COLOR_DRIFT_LIGHT_FRONT_BOTTOM = 0xFFDBEAFE.toInt()
        private const val COLOR_DRIFT_LIGHT_RIM = 0xFF60A5FA.toInt()

        private val LIGHT_FLAKE_COLORS = intArrayOf(
            COLOR_LIGHT_FLAKE_0,
            COLOR_LIGHT_FLAKE_1,
            COLOR_LIGHT_FLAKE_2
        )
        private val DARK_FLAKE_COLORS = intArrayOf(
            COLOR_DARK_FLAKE_0,
            COLOR_DARK_FLAKE_1,
            COLOR_DARK_FLAKE_2
        )
        private val LIGHT_COLOR_FILTERS = Array(LIGHT_FLAKE_COLORS.size) { i ->
            PorterDuffColorFilter(LIGHT_FLAKE_COLORS[i], PorterDuff.Mode.SRC_IN)
        }
        private val DARK_COLOR_FILTERS = Array(DARK_FLAKE_COLORS.size) { i ->
            PorterDuffColorFilter(DARK_FLAKE_COLORS[i], PorterDuff.Mode.SRC_IN)
        }

        @Volatile
        private var cachedWeakDevice: Boolean? = null

        internal fun isWeakDevice(context: Context): Boolean {
            cachedWeakDevice?.let { return it }
            val result = try {
                if (isLowEndDevice(context)) {
                    true
                } else {
                    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    val memInfo = ActivityManager.MemoryInfo()
                    am?.getMemoryInfo(memInfo)
                    val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).toInt()
                    val cpuCores = Runtime.getRuntime().availableProcessors()
                    (totalRamMb in 1..3800) || cpuCores <= 4
                }
            } catch (_: Throwable) {
                false
            }
            cachedWeakDevice = result
            return result
        }

        private val m3eUnitPaths: List<Path> by lazy {
            listOf(
                M3EShapes.flower,
                M3EShapes.cookie6Sided,
                M3EShapes.verySunny,
                M3EShapes.clover4Leaf,
                M3EShapes.puffyDiamond,
                M3EShapes.softBurst,
                M3EShapes.cookie4Sided,
                M3EShapes.sunny,
                M3EShapes.cookie7Sided
            ).map { it.toNormalizedPath() }
        }

        private val m3eShapeSprites: List<Bitmap> by lazy {
            val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.WHITE
            }
            val matrix = Matrix()
            m3eUnitPaths.map { path ->
                val bmp = Bitmap.createBitmap(SPRITE_SIZE_PX, SPRITE_SIZE_PX, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                matrix.reset()
                matrix.postScale(SPRITE_SHAPE_RADIUS_PX, SPRITE_SHAPE_RADIUS_PX)
                matrix.postTranslate(SPRITE_HALF_PX, SPRITE_HALF_PX)
                c.save()
                c.concat(matrix)
                c.drawPath(path, spritePaint)
                c.restore()
                bmp
            }
        }

        private fun RoundedPolygon.toNormalizedPath(): Path {
            val path = this.toPath()
            val bounds = RectF()
            path.computeBounds(bounds, true)
            val maxDim = maxOf(bounds.width(), bounds.height())
            if (maxDim > 0f) {
                val scale = 2f / maxDim
                val matrix = Matrix()
                matrix.postTranslate(-bounds.centerX(), -bounds.centerY())
                matrix.postScale(scale, scale)
                path.transform(matrix)
            }
            return path
        }
    }

    private val isWeak = isWeakDevice(context)
    private var isPowerSaveMode = false
    private val useLightMode: Boolean
        get() = isWeak || isPowerSaveMode

    private val flakes = ArrayList<Flake>(MAX_FLAKES)
    private val flakePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val flakeCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }
    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val spriteMatrix = Matrix()
    private val driftBitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private val driftBackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val driftMidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val driftFrontPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val driftRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val driftBackPath = Path()
    private val driftMidPath = Path()
    private val driftFrontPath = Path()
    private val driftFrontRimPath = Path()

    private val topClipPath = Path()
    private val topClipRect = RectF()
    private val topClipRadii = FloatArray(8)
    private var cachedClipW = -1
    private var cachedClipH = -1
    private var cachedClipR = -1f

    private var cachedDriftBitmap: Bitmap? = null
    private var cachedDriftBitmapTopY = 0f
    private var cachedDriftWidth = -1
    private var cachedDriftHeight = -1
    private var cachedDriftHeightSetting = -1
    private var cachedBottomInset = -1
    private var cachedDriftDark = false
    private var cachedDriftGrowth = -1f
    private var cachedDriftLightMode = false
    private var cachedDriftSubtle = false

    private var bottomSystemInsetPx = 0
    private var isImeVisible = false
    private var driftVisibilityAlpha = 1f
    private var driftAlphaAnimator: ValueAnimator? = null

    private var isPreviewMode = false
    private var isSubtleChatMode = false
    private var isBackgroundMode = true
    private var previewScale = 1f
    private var forcedDarkTheme: Boolean? = null
    private var previewHideBottomInset = false
    private var topCornerRadiusPx = 0f

    private var snowEnabled = true
    private var snowflakeStyle = WinterThemeManager.SnowflakeStyle.M3E_SHAPES
    private var snowIntensity = 55
    private var snowSpeed = 45
    private var snowSize = 30
    private var windStrength = 35
    private var snowOpacity = 80
    private var snowdriftsEnabled = true
    private var snowdriftHeight = 45
    private var isDark = false
    private var animationsDisabled = false

    private var activeFlakeCount = 0
    private var lastFrameTimeMs = 0L
    private var elapsedSec = 0f
    private var isRunning = false
    private var isPaused = false

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!isRunning || isPaused || !isAttachedToWindow || !isShown || windowVisibility != VISIBLE) {
                isRunning = false
                return
            }
            val now = SystemClock.uptimeMillis()
            val minIntervalMs = getMinFrameIntervalMs()
            if (lastFrameTimeMs != 0L) {
                val elapsed = now - lastFrameTimeMs
                if (elapsed < minIntervalMs) {
                    val waitMs = (minIntervalMs - elapsed).coerceAtLeast(1L)
                    postOnAnimationDelayed(this, waitMs)
                    return
                }
            }
            val dt = if (lastFrameTimeMs == 0L) {
                minIntervalMs / 1000f
            } else {
                ((now - lastFrameTimeMs) / 1000f).coerceIn(0.001f, 0.08f)
            }
            lastFrameTimeMs = now

            if (snowEnabled && !animationsDisabled && width > 0 && height > 0) {
                stepPhysics(dt)
                invalidate()
            }
            if (isRunning && !isPaused && snowEnabled && !animationsDisabled) {
                postOnAnimationDelayed(this, minIntervalMs)
            } else {
                isRunning = false
            }
        }
    }

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setWillNotDraw(false)
        // Transparent snow overlay must never cast an elevation drop shadow over the sheet behind it.
        outlineProvider = null
        clipToOutline = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            outlineAmbientShadowColor = Color.TRANSPARENT
            outlineSpotShadowColor = Color.TRANSPARENT
        }
        initFlakesPool()
        reloadConfig()
        setupInsetsListener()
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean = false

    override fun dispatchTouchEvent(event: MotionEvent?): Boolean = false

    private fun getMinFrameIntervalMs(): Long {
        return when {
            isPreviewMode -> if (useLightMode) 33L else 18L
            isPowerSaveMode -> 42L
            isWeak -> 33L
            isBackgroundMode || isSubtleChatMode -> 20L
            else -> 16L
        }
    }

    fun setTopCornerRadiusDp(radiusDp: Float) {
        val px = (radiusDp * resources.displayMetrics.density).coerceAtLeast(0f)
        if (abs(px - topCornerRadiusPx) < 0.5f) return
        topCornerRadiusPx = px
        cachedClipW = -1
        invalidate()
    }

    fun setPreviewMode(
        enabled: Boolean,
        scale: Float = 1f,
        forceDark: Boolean? = null,
        ignoreSystemInsets: Boolean = true
    ) {
        isPreviewMode = enabled
        previewScale = scale.coerceIn(0.35f, 1.5f)
        forcedDarkTheme = forceDark
        previewHideBottomInset = ignoreSystemInsets
        invalidateDriftCache()
        reloadConfig()
    }

    fun setPlacementModes(subtleChat: Boolean, backgroundBehindUi: Boolean) {
        if (isSubtleChatMode == subtleChat && isBackgroundMode == backgroundBehindUi) return
        isSubtleChatMode = subtleChat
        isBackgroundMode = backgroundBehindUi
        updateActiveFlakeCount()
        invalidateDriftCache()
        invalidate()
    }

    fun setAnimationPaused(paused: Boolean) {
        if (isPaused == paused) return
        isPaused = paused
        if (paused) {
            isRunning = false
            removeCallbacks(frameRunnable)
            lastFrameTimeMs = 0L
        } else {
            startLoopIfNeeded()
        }
    }

    fun reloadConfig() {
        val ctx = context
        snowEnabled = WinterThemeManager.isSnowEnabled(ctx)
        snowflakeStyle = WinterThemeManager.getSnowflakeStyle(ctx)
        snowIntensity = WinterThemeManager.getSnowIntensity(ctx)
        snowSpeed = WinterThemeManager.getSnowSpeed(ctx)
        snowSize = WinterThemeManager.getSnowSize(ctx)
        windStrength = WinterThemeManager.getWindStrength(ctx)
        snowOpacity = WinterThemeManager.getSnowOpacity(ctx)
        snowdriftsEnabled = WinterThemeManager.isSnowdriftsEnabled(ctx)
        snowdriftHeight = WinterThemeManager.getSnowdriftHeight(ctx)
        animationsDisabled = PrimeTransitions.areAnimationsDisabled(ctx)
        isDark = forcedDarkTheme ?: SettingsSupport.isDarkThemeActive(ctx)
        isPowerSaveMode = try {
            (ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
        } catch (_: Throwable) {
            false
        }

        updateActiveFlakeCount()
        applyStyleToFlakes()
        invalidateDriftCache()
        invalidate()

        if (snowEnabled && !animationsDisabled && !isPaused) {
            startLoopIfNeeded()
        } else {
            removeCallbacks(frameRunnable)
            isRunning = false
        }
    }

    private fun invalidateDriftCache() {
        cachedDriftWidth = -1
    }

    private fun recycleDriftBitmap() {
        val bmp = cachedDriftBitmap
        cachedDriftBitmap = null
        if (bmp != null && !bmp.isRecycled) {
            bmp.recycle()
        }
    }

    private fun setupInsetsListener() {
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            if (!previewHideBottomInset) {
                val sysBottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
                val cutoutBottom = insets.getInsets(WindowInsetsCompat.Type.displayCutout()).bottom
                val newBottom = maxOf(sysBottom, cutoutBottom)
                if (newBottom != bottomSystemInsetPx) {
                    bottomSystemInsetPx = newBottom
                    invalidateDriftCache()
                    invalidate()
                }
                val newIme = insets.isVisible(WindowInsetsCompat.Type.ime())
                if (newIme != isImeVisible) {
                    isImeVisible = newIme
                    animateDriftVisibility(!newIme)
                }
            }
            insets
        }
    }

    private fun animateDriftVisibility(visible: Boolean) {
        val target = if (visible) 1f else 0f
        if (animationsDisabled || useLightMode) {
            driftAlphaAnimator?.cancel()
            driftVisibilityAlpha = target
            invalidate()
            return
        }
        driftAlphaAnimator?.cancel()
        driftAlphaAnimator = ValueAnimator.ofFloat(driftVisibilityAlpha, target).apply {
            duration = 160L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                driftVisibilityAlpha = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun initFlakesPool() {
        flakes.clear()
        val shapeCount = m3eUnitPaths.size
        for (i in 0 until MAX_FLAKES) {
            val depth = 0.28f + Random.nextFloat() * 0.72f
            flakes.add(
                Flake(
                    x = Random.nextFloat(),
                    y = Random.nextFloat(),
                    depth = depth,
                    sizeScale = 0.72f + Random.nextFloat() * 0.62f,
                    swayPhase = Random.nextFloat() * (2f * PI.toFloat()),
                    swayFreq = 0.7f + Random.nextFloat() * 1.1f,
                    swayAmp = 8f + Random.nextFloat() * 18f,
                    rotation = Random.nextFloat() * 360f,
                    rotationSpeed = (16f + Random.nextFloat() * 36f) * if (Random.nextBoolean()) 1f else -1f,
                    shapeIndex = i % shapeCount,
                    isDot = (i % 9) < 4,
                    colorVariant = i % 3
                )
            )
        }
    }

    private fun updateActiveFlakeCount() {
        val baseFraction = ((snowIntensity - 10) / 90f).coerceIn(0f, 1f)
        val rawTarget = (16 + (baseFraction * (MAX_FLAKES - 16))).toInt()
        val baseCount = when {
            isPreviewMode -> (rawTarget * (0.28f + 0.45f * previewScale)).toInt().coerceIn(8, 44)
            isSubtleChatMode -> (rawTarget * 0.56f).toInt().coerceIn(8, 56)
            isBackgroundMode -> (rawTarget * 0.70f).toInt().coerceIn(10, 72)
            else -> rawTarget.coerceIn(14, MAX_FLAKES)
        }
        activeFlakeCount = if (useLightMode) {
            val cap = when {
                isPreviewMode -> 24
                isSubtleChatMode -> 26
                isBackgroundMode -> 36
                else -> 42
            }
            val factor = if (isPowerSaveMode) 0.50f else 0.58f
            (baseCount * factor).toInt().coerceIn(minOf(10, baseCount), minOf(cap, baseCount))
        } else {
            baseCount
        }
    }

    private fun applyStyleToFlakes() {
        for (i in flakes.indices) {
            flakes[i].isDot = when (snowflakeStyle) {
                WinterThemeManager.SnowflakeStyle.DOTS -> true
                WinterThemeManager.SnowflakeStyle.M3E_SHAPES -> false
                WinterThemeManager.SnowflakeStyle.MIXED -> (i % 9) < 4
            }
        }
    }

    private fun seedFlakePositions(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        for (flake in flakes) {
            if (flake.x <= 1f && flake.y <= 1f) {
                flake.x *= w
                flake.y *= h
            } else {
                flake.x = flake.x.coerceIn(0f, w.toFloat())
                flake.y = flake.y.coerceIn(0f, h.toFloat())
            }
        }
    }

    private fun stepPhysics(dt: Float) {
        elapsedSec = (elapsedSec + dt) % (200f * PI.toFloat())
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val density = resources.displayMetrics.density
        val speedNorm = 0.45f + (snowSpeed / 100f) * 1.45f
        val windNorm = windStrength / 100f
        val baseFallSpeed = 52f * density * speedNorm * previewScale
        val steadyWindPx = 22f * density * windNorm * previewScale
        val margin = 20f * density
        val swayScale = density * (0.25f + windNorm * 0.95f) * previewScale
        var fallenThisFrame = 0

        for (i in 0 until activeFlakeCount) {
            val f = flakes[i]
            val depthSpeed = 0.45f + f.depth * 0.78f
            f.y += baseFallSpeed * depthSpeed * dt

            val sway = sin(elapsedSec * f.swayFreq + f.swayPhase) * f.swayAmp * swayScale
            f.x += (steadyWindPx * depthSpeed + sway) * dt
            if (!f.isDot) {
                f.rotation = (f.rotation + f.rotationSpeed * dt) % 360f
            }

            if (f.y > h + margin) {
                f.y = -margin - Random.nextFloat() * 18f * density
                f.x = Random.nextFloat() * w
                fallenThisFrame++
            }
            if (f.x > w + margin) {
                f.x = -margin
            } else if (f.x < -margin) {
                f.x = w + margin
            }
        }
        if (fallenThisFrame > 0 && !isPreviewMode) {
            WinterThemeManager.recordFallenFlakes(fallenThisFrame)
        }
    }

    private fun startLoopIfNeeded() {
        if (!isAttachedToWindow || !isShown || windowVisibility != VISIBLE ||
            !snowEnabled || animationsDisabled || isPaused
        ) {
            return
        }
        if (!isRunning) {
            isRunning = true
            lastFrameTimeMs = 0L
            removeCallbacks(frameRunnable)
            postOnAnimation(frameRunnable)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!previewHideBottomInset) {
            ViewCompat.requestApplyInsets(this)
        }
        startLoopIfNeeded()
    }

    override fun onDetachedFromWindow() {
        isRunning = false
        removeCallbacks(frameRunnable)
        driftAlphaAnimator?.cancel()
        recycleDriftBitmap()
        invalidateDriftCache()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && isShown) {
            startLoopIfNeeded()
        } else {
            isRunning = false
            removeCallbacks(frameRunnable)
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && isShown) {
            startLoopIfNeeded()
        } else {
            isRunning = false
            removeCallbacks(frameRunnable)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        reloadConfig()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            if (oldw == 0 || oldh == 0) {
                seedFlakePositions(w, h)
            } else if (w != oldw || h != oldh) {
                val sx = w.toFloat() / oldw.toFloat()
                val sy = h.toFloat() / oldh.toFloat()
                for (flake in flakes) {
                    flake.x *= sx
                    flake.y *= sy
                }
            }
            invalidateDriftCache()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width
        val h = height
        if (w <= 0 || h <= 0) return

        val r = topCornerRadiusPx
        val needsTopClip = r > 0.5f
        val saveCount = if (needsTopClip) {
            if (cachedClipW != w || cachedClipH != h || cachedClipR != r) {
                cachedClipW = w
                cachedClipH = h
                cachedClipR = r
                topClipRect.set(0f, 0f, w.toFloat(), h.toFloat())
                topClipRadii[0] = r
                topClipRadii[1] = r
                topClipRadii[2] = r
                topClipRadii[3] = r
                topClipRadii[4] = 0f
                topClipRadii[5] = 0f
                topClipRadii[6] = 0f
                topClipRadii[7] = 0f
                topClipPath.rewind()
                topClipPath.addRoundRect(topClipRect, topClipRadii, Path.Direction.CW)
            }
            canvas.save().also { canvas.clipPath(topClipPath) }
        } else {
            0
        }

        if (snowEnabled) {
            drawSnowflakes(canvas, h.toFloat())
        }

        if (snowdriftsEnabled && driftVisibilityAlpha > 0.01f) {
            drawSnowdrifts(canvas, w, h)
        }

        if (needsTopClip) {
            canvas.restoreToCount(saveCount)
        }
    }

    private fun drawSnowflakes(canvas: Canvas, h: Float) {
        val density = resources.displayMetrics.density
        val sizeNorm = 0.45f + (snowSize / 100f) * 0.90f
        val baseRadius = 2.15f * density * sizeNorm * previewScale
        val userOpacity = (snowOpacity / 100f).coerceIn(0.2f, 1f)
        val placementOpacity = when {
            isPreviewMode -> 1f
            isSubtleChatMode -> 0.42f
            isBackgroundMode -> 0.58f
            else -> 1f
        }
        val palette = if (isDark) DARK_FLAKE_COLORS else LIGHT_FLAKE_COLORS
        val colorFilters = if (isDark) DARK_COLOR_FILTERS else LIGHT_COLOR_FILTERS
        val sprites = m3eShapeSprites
        val lightMode = useLightMode
        val drawCore = !isDark && !isSubtleChatMode && !lightMode
        val fadeDist = 32f * density * previewScale

        val driftGrowth = if (isPreviewMode) {
            1f
        } else if (!snowEnabled) {
            0f
        } else {
            WinterThemeManager.getDriftAccumulationProgress()
        }
        val driftTopApprox = if (snowdriftsEnabled && driftGrowth > 0.01f) {
            val effectiveBottom = if (previewHideBottomInset) 0 else bottomSystemInsetPx
            h - (effectiveBottom * 0.48f * driftGrowth + getDriftBodyHeightPx() * driftGrowth) * 0.45f
        } else {
            h
        }

        val count = activeFlakeCount
        val subtleSizeMul = if (isSubtleChatMode) 0.90f else 1f
        val baseDepthAlpha = if (isDark) 0.28f else 0.36f
        val depthAlphaSpan = if (isDark) 0.62f else 0.50f
        val opacityMul = userOpacity * placementOpacity * 255f

        // Group draws by colorVariant so paint color and ColorFilter switch at most 3 times per frame.
        val variantCount = palette.size
        val hasDots = snowflakeStyle != WinterThemeManager.SnowflakeStyle.M3E_SHAPES
        val hasShapes = snowflakeStyle != WinterThemeManager.SnowflakeStyle.DOTS

        if (hasDots) {
            for (variant in 0 until variantCount) {
                flakePaint.color = palette[variant]
                for (i in 0 until count) {
                    val f = flakes[i]
                    if (!f.isDot || (f.colorVariant % variantCount) != variant) continue
                    val fadeBottom = if (f.y > driftTopApprox) {
                        (1f - ((f.y - driftTopApprox) / fadeDist)).coerceIn(0.15f, 1f)
                    } else {
                        1f
                    }
                    val alpha = ((baseDepthAlpha + f.depth * depthAlphaSpan) * opacityMul * fadeBottom)
                        .toInt()
                        .coerceIn(0, 255)
                    if (alpha <= 2) continue

                    val radius = baseRadius * (0.55f + f.depth * 0.72f) * f.sizeScale * subtleSizeMul
                    flakePaint.alpha = alpha
                    canvas.drawCircle(f.x, f.y, radius, flakePaint)
                    if (drawCore && f.depth > 0.68f) {
                        flakeCorePaint.alpha = (alpha * 0.65f).toInt().coerceIn(0, 255)
                        canvas.drawCircle(f.x, f.y, radius * 0.46f, flakeCorePaint)
                    }
                }
            }
        }

        if (hasShapes) {
            val spriteCount = sprites.size
            for (variant in 0 until variantCount) {
                spritePaint.colorFilter = colorFilters[variant]
                for (i in 0 until count) {
                    val f = flakes[i]
                    if (f.isDot || (f.colorVariant % variantCount) != variant) continue
                    val fadeBottom = if (f.y > driftTopApprox) {
                        (1f - ((f.y - driftTopApprox) / fadeDist)).coerceIn(0.15f, 1f)
                    } else {
                        1f
                    }
                    val alpha = ((baseDepthAlpha + f.depth * depthAlphaSpan) * opacityMul * fadeBottom)
                        .toInt()
                        .coerceIn(0, 255)
                    if (alpha <= 2) continue

                    val radius = baseRadius * (0.55f + f.depth * 0.72f) * f.sizeScale * subtleSizeMul
                    val shapeRadius = radius * 1.28f
                    val spriteScale = shapeRadius / SPRITE_SHAPE_RADIUS_PX
                    spritePaint.alpha = alpha

                    spriteMatrix.reset()
                    spriteMatrix.postTranslate(-SPRITE_HALF_PX, -SPRITE_HALF_PX)
                    spriteMatrix.postRotate(f.rotation)
                    spriteMatrix.postScale(spriteScale, spriteScale)
                    spriteMatrix.postTranslate(f.x, f.y)
                    canvas.drawBitmap(sprites[f.shapeIndex % spriteCount], spriteMatrix, spritePaint)
                }
            }
        }
    }

    private fun getDriftBodyHeightPx(): Float {
        val density = resources.displayMetrics.density
        val minDp = 6f
        val maxDp = 18f
        val dp = minDp + (maxDp - minDp) * ((snowdriftHeight - 15) / 85f).coerceIn(0f, 1f)
        return dp * density * previewScale
    }

    private fun drawSnowdrifts(canvas: Canvas, w: Int, h: Int) {
        val driftGrowth = if (isPreviewMode) {
            1f
        } else if (!snowEnabled) {
            0f
        } else {
            WinterThemeManager.getDriftAccumulationProgress()
        }
        if (driftGrowth <= 0.005f) return

        val lightMode = useLightMode
        val effectiveBottom = if (previewHideBottomInset) 0 else bottomSystemInsetPx
        val rebuildStep = if (lightMode) 0.04f else 0.02f
        val growthChanged = abs(driftGrowth - cachedDriftGrowth) >= rebuildStep ||
            (driftGrowth >= 0.999f && cachedDriftGrowth < 0.999f)

        if (cachedDriftWidth != w ||
            cachedDriftHeight != h ||
            cachedDriftHeightSetting != snowdriftHeight ||
            cachedBottomInset != effectiveBottom ||
            cachedDriftDark != isDark ||
            cachedDriftLightMode != lightMode ||
            cachedDriftSubtle != isSubtleChatMode ||
            growthChanged
        ) {
            rebuildDriftPaths(w, h, effectiveBottom, driftGrowth, lightMode)
        }

        val bmp = cachedDriftBitmap
        if (bmp != null && !bmp.isRecycled) {
            val alpha = (driftVisibilityAlpha * 255f).toInt().coerceIn(0, 255)
            driftBitmapPaint.alpha = alpha
            canvas.drawBitmap(bmp, 0f, cachedDriftBitmapTopY, driftBitmapPaint)
            return
        }

        // Fallback direct path rendering when bitmap strip exceeds size caps.
        drawDriftPathsToCanvas(canvas, driftGrowth, lightMode, driftVisibilityAlpha)
    }

    private fun drawDriftPathsToCanvas(
        canvas: Canvas,
        driftGrowth: Float,
        lightMode: Boolean,
        visibilityAlpha: Float
    ) {
        val chatDriftMultiplier = if (isSubtleChatMode) 0.58f else 1f
        val alphaScale = visibilityAlpha * (0.28f + 0.72f * driftGrowth) * chatDriftMultiplier
        if (isDark) {
            driftBackPaint.color = COLOR_DRIFT_DARK_BACK
            driftBackPaint.alpha = (28 * alphaScale).toInt()
            driftMidPaint.color = COLOR_DRIFT_DARK_MID
            driftMidPaint.alpha = (48 * alphaScale).toInt()
            driftFrontPaint.alpha = (135 * alphaScale).toInt()
            driftRimPaint.color = Color.WHITE
            driftRimPaint.alpha = (82 * alphaScale).toInt()
        } else {
            driftBackPaint.color = COLOR_DRIFT_LIGHT_BACK
            driftBackPaint.alpha = (38 * alphaScale).toInt()
            driftMidPaint.color = COLOR_DRIFT_LIGHT_MID
            driftMidPaint.alpha = (76 * alphaScale).toInt()
            driftFrontPaint.alpha = (165 * alphaScale).toInt()
            driftRimPaint.color = COLOR_DRIFT_LIGHT_RIM
            driftRimPaint.alpha = (75 * alphaScale).toInt()
        }

        if (!lightMode) {
            canvas.drawPath(driftBackPath, driftBackPaint)
        }
        canvas.drawPath(driftMidPath, driftMidPaint)
        canvas.drawPath(driftFrontPath, driftFrontPaint)
        if (!lightMode) {
            driftRimPaint.strokeWidth = 1.0f * resources.displayMetrics.density * previewScale
            canvas.drawPath(driftFrontRimPath, driftRimPaint)
        }
    }

    private fun rebuildDriftPaths(
        w: Int,
        h: Int,
        bottomInset: Int,
        driftGrowth: Float,
        lightMode: Boolean
    ) {
        cachedDriftWidth = w
        cachedDriftHeight = h
        cachedDriftHeightSetting = snowdriftHeight
        cachedBottomInset = bottomInset
        cachedDriftDark = isDark
        cachedDriftGrowth = driftGrowth
        cachedDriftLightMode = lightMode
        cachedDriftSubtle = isSubtleChatMode

        val wf = w.toFloat()
        val hf = h.toFloat()
        val bodyH = getDriftBodyHeightPx() * driftGrowth
        val totalBaseH = bodyH + bottomInset * 0.48f * driftGrowth
        val waveSteps = if (lightMode) 20 else 36

        val maxWaveReach = (totalBaseH * 1.15f + bodyH * 0.45f + 4f * resources.displayMetrics.density)
        val stripH = ceil(maxWaveReach).toInt().coerceIn(1, MAX_DRIFT_BITMAP_HEIGHT)
        val useBitmapStrip = w in 1..MAX_DRIFT_BITMAP_WIDTH && maxWaveReach <= MAX_DRIFT_BITMAP_HEIGHT

        val targetH = if (useBitmapStrip) stripH.toFloat() else hf
        cachedDriftBitmapTopY = hf - targetH

        if (!lightMode) {
            buildWavePath(
                path = driftBackPath,
                rimPath = null,
                width = wf,
                height = targetH,
                baseElevation = totalBaseH * 1.15f,
                amp1 = bodyH * 0.28f,
                amp2 = bodyH * 0.14f,
                phase1 = 0.4f,
                phase2 = 1.7f,
                steps = waveSteps
            )
        }

        buildWavePath(
            path = driftMidPath,
            rimPath = null,
            width = wf,
            height = targetH,
            baseElevation = totalBaseH * 0.88f,
            amp1 = bodyH * 0.24f,
            amp2 = bodyH * 0.13f,
            phase1 = 2.1f,
            phase2 = 0.6f,
            steps = waveSteps
        )

        buildWavePath(
            path = driftFrontPath,
            rimPath = if (lightMode) null else driftFrontRimPath,
            width = wf,
            height = targetH,
            baseElevation = totalBaseH * 0.62f,
            amp1 = bodyH * 0.22f,
            amp2 = bodyH * 0.10f,
            phase1 = 3.8f,
            phase2 = 2.9f,
            steps = waveSteps
        )

        val topY = (targetH - totalBaseH * 0.96f).coerceAtLeast(0f)
        driftFrontPaint.shader = if (isDark) {
            LinearGradient(
                0f, topY, 0f, targetH,
                ColorUtils.setAlphaComponent(COLOR_DRIFT_DARK_FRONT_TOP, 185),
                ColorUtils.setAlphaComponent(COLOR_DRIFT_DARK_FRONT_BOTTOM, 215),
                Shader.TileMode.CLAMP
            )
        } else {
            LinearGradient(
                0f, topY, 0f, targetH,
                ColorUtils.setAlphaComponent(COLOR_DRIFT_LIGHT_FRONT_TOP, 230),
                ColorUtils.setAlphaComponent(COLOR_DRIFT_LIGHT_FRONT_BOTTOM, 230),
                Shader.TileMode.CLAMP
            )
        }

        if (useBitmapStrip) {
            val existing = cachedDriftBitmap
            val bmp = if (existing != null && !existing.isRecycled &&
                existing.width == w && existing.height == stripH
            ) {
                existing.eraseColor(Color.TRANSPARENT)
                existing
            } else {
                recycleDriftBitmap()
                try {
                    Bitmap.createBitmap(w, stripH, Bitmap.Config.ARGB_8888)
                } catch (_: Throwable) {
                    null
                }
            }
            if (bmp != null) {
                cachedDriftBitmap = bmp
                val stripCanvas = Canvas(bmp)
                drawDriftPathsToCanvas(stripCanvas, driftGrowth, lightMode, visibilityAlpha = 1f)
            } else {
                cachedDriftBitmapTopY = 0f
                rebuildFallbackFullHeightPaths(wf, hf, bodyH, totalBaseH, waveSteps, lightMode)
            }
        } else {
            recycleDriftBitmap()
            cachedDriftBitmapTopY = 0f
        }
    }

    private fun rebuildFallbackFullHeightPaths(
        wf: Float,
        hf: Float,
        bodyH: Float,
        totalBaseH: Float,
        waveSteps: Int,
        lightMode: Boolean
    ) {
        if (!lightMode) {
            buildWavePath(driftBackPath, null, wf, hf, totalBaseH * 1.15f, bodyH * 0.28f, bodyH * 0.14f, 0.4f, 1.7f, waveSteps)
        }
        buildWavePath(driftMidPath, null, wf, hf, totalBaseH * 0.88f, bodyH * 0.24f, bodyH * 0.13f, 2.1f, 0.6f, waveSteps)
        buildWavePath(driftFrontPath, if (lightMode) null else driftFrontRimPath, wf, hf, totalBaseH * 0.62f, bodyH * 0.22f, bodyH * 0.10f, 3.8f, 2.9f, waveSteps)
    }

    private fun buildWavePath(
        path: Path,
        rimPath: Path?,
        width: Float,
        height: Float,
        baseElevation: Float,
        amp1: Float,
        amp2: Float,
        phase1: Float,
        phase2: Float,
        steps: Int
    ) {
        path.rewind()
        rimPath?.rewind()
        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val x = t * width
            val wave = sin(t * 2f * PI.toFloat() * 1.35f + phase1) * amp1 +
                cos(t * 2f * PI.toFloat() * 2.45f + phase2) * amp2
            val y = (height - baseElevation - wave).coerceAtMost(height)
            if (i == 0) {
                path.moveTo(x, y)
                rimPath?.moveTo(x, y)
            } else {
                path.lineTo(x, y)
                rimPath?.lineTo(x, y)
            }
        }
        path.lineTo(width, height)
        path.lineTo(0f, height)
        path.close()
    }
}
