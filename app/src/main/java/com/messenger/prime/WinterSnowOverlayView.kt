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
        private const val SPRITE_SIZE_PX = 44
        private const val SPRITE_HALF_PX = SPRITE_SIZE_PX * 0.5f
        private const val SPRITE_SHAPE_RADIUS_PX = 19f

        @Volatile
        private var cachedWeakDevice: Boolean? = null

        private fun isWeakDevice(context: Context): Boolean {
            cachedWeakDevice?.let { return it }
            val result = try {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val isLowRam = am?.isLowRamDevice == true
                val memoryClass = am?.memoryClass ?: 256
                val memInfo = ActivityManager.MemoryInfo()
                am?.getMemoryInfo(memInfo)
                val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).toInt()
                val cpuCores = Runtime.getRuntime().availableProcessors()
                isLowRam || memoryClass <= 128 || (totalRamMb in 1..3600) || cpuCores <= 4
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
    private val flakes = ArrayList<Flake>(MAX_FLAKES)
    private val flakePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val flakeCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val spriteMatrix = Matrix()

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

    private var cachedDriftWidth = -1
    private var cachedDriftHeight = -1
    private var cachedDriftHeightSetting = -1
    private var cachedBottomInset = -1
    private var cachedDriftDark = false
    private var cachedDriftGrowth = -1f

    private var bottomSystemInsetPx = 0
    private var isImeVisible = false
    private var driftVisibilityAlpha = 1f
    private var driftAlphaAnimator: ValueAnimator? = null

    private var isPreviewMode = false
    private var isSubtleChatMode = false
    private var isBackgroundMode = false
    private var previewScale = 1f
    private var forcedDarkTheme: Boolean? = null
    private var previewHideBottomInset = false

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

    private val lightFlakeColors = intArrayOf(
        Color.parseColor("#38BDF8"),
        Color.parseColor("#60A5FA"),
        Color.parseColor("#93C5FD")
    )
    private val darkFlakeColors = intArrayOf(
        Color.parseColor("#FFFFFF"),
        Color.parseColor("#E0F2FE"),
        Color.parseColor("#BAE6FD")
    )
    private val lightColorFilters = Array(lightFlakeColors.size) { i ->
        PorterDuffColorFilter(lightFlakeColors[i], PorterDuff.Mode.SRC_IN)
    }
    private val darkColorFilters = Array(darkFlakeColors.size) { i ->
        PorterDuffColorFilter(darkFlakeColors[i], PorterDuff.Mode.SRC_IN)
    }

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!isRunning || isPaused || !isAttachedToWindow || visibility != VISIBLE || windowVisibility != VISIBLE) {
                isRunning = false
                return
            }
            val now = SystemClock.uptimeMillis()
            val minIntervalMs = when {
                isWeak -> 32L
                isBackgroundMode || isSubtleChatMode -> 18L
                else -> 15L
            }
            if (lastFrameTimeMs != 0L && (now - lastFrameTimeMs) < minIntervalMs) {
                postOnAnimation(this)
                return
            }
            val dt = if (lastFrameTimeMs == 0L) 0.016f
            else ((now - lastFrameTimeMs) / 1000f).coerceIn(0.001f, 0.055f)
            lastFrameTimeMs = now

            if (snowEnabled && !animationsDisabled && width > 0 && height > 0) {
                stepPhysics(dt)
                invalidate()
            }
            if (isRunning && !isPaused && snowEnabled && !animationsDisabled) {
                postOnAnimation(this)
            }
        }
    }

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setWillNotDraw(false)
        initFlakesPool()
        reloadConfig()
        setupInsetsListener()
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean = false

    override fun dispatchTouchEvent(event: MotionEvent?): Boolean = false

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
        cachedDriftWidth = -1
        reloadConfig()
    }

    fun setPlacementModes(subtleChat: Boolean, backgroundBehindUi: Boolean) {
        if (isSubtleChatMode == subtleChat && isBackgroundMode == backgroundBehindUi) return
        isSubtleChatMode = subtleChat
        isBackgroundMode = backgroundBehindUi
        updateActiveFlakeCount()
        cachedDriftWidth = -1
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

        updateActiveFlakeCount()
        applyStyleToFlakes()
        cachedDriftWidth = -1
        invalidate()

        if (snowEnabled && !animationsDisabled && !isPaused) {
            startLoopIfNeeded()
        } else {
            removeCallbacks(frameRunnable)
            isRunning = false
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
                    cachedDriftWidth = -1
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
        if (animationsDisabled) {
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
        activeFlakeCount = if (isWeak && !isPreviewMode) {
            (baseCount * 0.68f).toInt().coerceIn(8, baseCount)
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
        var fallenThisFrame = 0

        for (i in 0 until activeFlakeCount) {
            val f = flakes[i]
            val depthSpeed = 0.45f + f.depth * 0.78f
            f.y += baseFallSpeed * depthSpeed * dt

            val sway = sin(elapsedSec * f.swayFreq + f.swayPhase) *
                f.swayAmp * density * (0.25f + windNorm * 0.95f) * previewScale
            f.x += (steadyWindPx * depthSpeed + sway) * dt
            f.rotation = (f.rotation + f.rotationSpeed * dt) % 360f

            val margin = 20f * density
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
        if (!isAttachedToWindow || visibility != VISIBLE || windowVisibility != VISIBLE ||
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
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) {
            startLoopIfNeeded()
        } else {
            isRunning = false
            removeCallbacks(frameRunnable)
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) {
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
            cachedDriftWidth = -1
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width
        val h = height
        if (w <= 0 || h <= 0) return

        if (snowEnabled) {
            drawSnowflakes(canvas, h.toFloat())
        }

        if (snowdriftsEnabled && driftVisibilityAlpha > 0.01f) {
            drawSnowdrifts(canvas, w, h)
        }
    }

    private fun drawSnowflakes(canvas: Canvas, h: Float) {
        val density = resources.displayMetrics.density
        val sizeNorm = 0.45f + (snowSize / 100f) * 0.90f
        val baseRadius = 2.15f * density * sizeNorm * previewScale
        val userOpacity = (snowOpacity / 100f).coerceIn(0.2f, 1f)
        val placementOpacity = when {
            isPreviewMode -> 1f
            isSubtleChatMode -> 0.44f
            isBackgroundMode -> 0.62f
            else -> 1f
        }
        val palette = if (isDark) darkFlakeColors else lightFlakeColors
        val colorFilters = if (isDark) darkColorFilters else lightColorFilters
        val sprites = m3eShapeSprites

        val driftGrowth = if (isPreviewMode) 1f else if (!snowEnabled) 0f else WinterThemeManager.getDriftAccumulationProgress()
        val driftTopApprox = if (snowdriftsEnabled && driftGrowth > 0.01f) {
            val effectiveBottom = if (previewHideBottomInset) 0 else bottomSystemInsetPx
            h - (effectiveBottom * 0.48f * driftGrowth + getDriftBodyHeightPx() * driftGrowth) * 0.45f
        } else {
            h
        }

        for (i in 0 until activeFlakeCount) {
            val f = flakes[i]
            val fadeBottom = if (f.y > driftTopApprox) {
                (1f - ((f.y - driftTopApprox) / (32f * density * previewScale))).coerceIn(0.15f, 1f)
            } else {
                1f
            }

            val depthAlpha = if (isDark) {
                (0.28f + f.depth * 0.62f)
            } else {
                (0.36f + f.depth * 0.50f)
            }
            val alpha = (depthAlpha * userOpacity * placementOpacity * fadeBottom * 255f)
                .toInt()
                .coerceIn(0, 255)
            if (alpha <= 2) continue

            val radius = baseRadius * (0.55f + f.depth * 0.72f) * f.sizeScale *
                (if (isSubtleChatMode) 0.90f else 1f)

            if (f.isDot) {
                flakePaint.color = palette[f.colorVariant % palette.size]
                flakePaint.alpha = alpha
                canvas.drawCircle(f.x, f.y, radius, flakePaint)
                if (!isDark && f.depth > 0.68f && !isSubtleChatMode) {
                    flakeCorePaint.color = Color.WHITE
                    flakeCorePaint.alpha = (alpha * 0.65f).toInt().coerceIn(0, 255)
                    canvas.drawCircle(f.x, f.y, radius * 0.46f, flakeCorePaint)
                }
            } else {
                val shapeRadius = radius * 1.28f
                val spriteScale = shapeRadius / SPRITE_SHAPE_RADIUS_PX
                val sprite = sprites[f.shapeIndex % sprites.size]
                spritePaint.colorFilter = colorFilters[f.colorVariant % colorFilters.size]
                spritePaint.alpha = alpha

                spriteMatrix.reset()
                spriteMatrix.postTranslate(-SPRITE_HALF_PX, -SPRITE_HALF_PX)
                spriteMatrix.postRotate(f.rotation)
                spriteMatrix.postScale(spriteScale, spriteScale)
                spriteMatrix.postTranslate(f.x, f.y)
                canvas.drawBitmap(sprite, spriteMatrix, spritePaint)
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

        val effectiveBottom = if (previewHideBottomInset) 0 else bottomSystemInsetPx
        val growthChanged = kotlin.math.abs(driftGrowth - cachedDriftGrowth) >= 0.02f ||
            (driftGrowth >= 0.999f && cachedDriftGrowth < 0.999f)

        if (cachedDriftWidth != w ||
            cachedDriftHeight != h ||
            cachedDriftHeightSetting != snowdriftHeight ||
            cachedBottomInset != effectiveBottom ||
            cachedDriftDark != isDark ||
            growthChanged
        ) {
            rebuildDriftPaths(w, h, effectiveBottom, driftGrowth)
        }

        val chatDriftMultiplier = if (isSubtleChatMode) 0.58f else 1f
        val alphaScale = driftVisibilityAlpha * (0.28f + 0.72f * driftGrowth) * chatDriftMultiplier
        if (isDark) {
            driftBackPaint.color = Color.parseColor("#7BA0C7")
            driftBackPaint.alpha = (28 * alphaScale).toInt()
            driftMidPaint.color = Color.parseColor("#CBD5E1")
            driftMidPaint.alpha = (48 * alphaScale).toInt()
            driftFrontPaint.alpha = (135 * alphaScale).toInt()
            driftRimPaint.color = Color.WHITE
            driftRimPaint.alpha = (82 * alphaScale).toInt()
        } else {
            driftBackPaint.color = Color.parseColor("#93C5FD")
            driftBackPaint.alpha = (38 * alphaScale).toInt()
            driftMidPaint.color = Color.parseColor("#BFDBFE")
            driftMidPaint.alpha = (76 * alphaScale).toInt()
            driftFrontPaint.alpha = (165 * alphaScale).toInt()
            driftRimPaint.color = Color.parseColor("#60A5FA")
            driftRimPaint.alpha = (75 * alphaScale).toInt()
        }

        driftRimPaint.strokeWidth = 1.0f * resources.displayMetrics.density * previewScale

        canvas.drawPath(driftBackPath, driftBackPaint)
        canvas.drawPath(driftMidPath, driftMidPaint)
        canvas.drawPath(driftFrontPath, driftFrontPaint)
        canvas.drawPath(driftFrontRimPath, driftRimPaint)
    }

    private fun rebuildDriftPaths(w: Int, h: Int, bottomInset: Int, driftGrowth: Float) {
        cachedDriftWidth = w
        cachedDriftHeight = h
        cachedDriftHeightSetting = snowdriftHeight
        cachedBottomInset = bottomInset
        cachedDriftDark = isDark
        cachedDriftGrowth = driftGrowth

        val wf = w.toFloat()
        val hf = h.toFloat()
        val bodyH = getDriftBodyHeightPx() * driftGrowth
        val totalBaseH = bodyH + bottomInset * 0.48f * driftGrowth

        buildWavePath(
            path = driftBackPath,
            rimPath = null,
            width = wf,
            height = hf,
            baseElevation = totalBaseH * 1.15f,
            amp1 = bodyH * 0.28f,
            amp2 = bodyH * 0.14f,
            phase1 = 0.4f,
            phase2 = 1.7f
        )

        buildWavePath(
            path = driftMidPath,
            rimPath = null,
            width = wf,
            height = hf,
            baseElevation = totalBaseH * 0.88f,
            amp1 = bodyH * 0.24f,
            amp2 = bodyH * 0.13f,
            phase1 = 2.1f,
            phase2 = 0.6f
        )

        buildWavePath(
            path = driftFrontPath,
            rimPath = driftFrontRimPath,
            width = wf,
            height = hf,
            baseElevation = totalBaseH * 0.62f,
            amp1 = bodyH * 0.22f,
            amp2 = bodyH * 0.10f,
            phase1 = 3.8f,
            phase2 = 2.9f
        )

        val topY = (hf - totalBaseH * 0.96f).coerceAtLeast(0f)
        driftFrontPaint.shader = if (isDark) {
            LinearGradient(
                0f, topY, 0f, hf,
                ColorUtils.setAlphaComponent(Color.parseColor("#F1F5F9"), 185),
                ColorUtils.setAlphaComponent(Color.parseColor("#CBD5E1"), 215),
                Shader.TileMode.CLAMP
            )
        } else {
            LinearGradient(
                0f, topY, 0f, hf,
                ColorUtils.setAlphaComponent(Color.parseColor("#FFFFFF"), 230),
                ColorUtils.setAlphaComponent(Color.parseColor("#DBEAFE"), 230),
                Shader.TileMode.CLAMP
            )
        }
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
        phase2: Float
    ) {
        path.rewind()
        rimPath?.rewind()
        val steps = 36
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
