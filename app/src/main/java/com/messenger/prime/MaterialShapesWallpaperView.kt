package com.messenger.prime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RenderNode
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.messenger.prime.shapes.M3EShapes
import java.io.File
import java.util.EnumMap
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class MaterialShapesWallpaperView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    companion object {
        private const val WAVE_DURATION_MS = 820L
        private const val WAVE_WINDOW = 0.45f
        private const val DEFAULT_ENTRANCE_DELAY_MS = 180L
        private const val WEAK_ENTRANCE_DELAY_MS = 240L
        private const val SPRITE_PAD_RATIO = 0.92f
    }

    private enum class ShapeType {
        CIRCLE, SQUARE, TRIANGLE, PENTAGON, GEM, CLAMSHELL,
        SUNNY, VERY_SUNNY, COOKIE_4, COOKIE_6, COOKIE_7, COOKIE_9, COOKIE_12,
        CLOVER_4, CLOVER_8, BURST, SOFT_BURST, BOOM, SOFT_BOOM,
        FLOWER, PUFFY, PUFFY_DIAMOND, ARCH, SEMICIRCLE, PILL, SLANTED, HEART,
        BRAND_LOGO
    }

    private data class GridShape(
        val type: ShapeType,
        val col: Int,
        val row: Int,
        val x: Float,
        val y: Float,
        val size: Float,
        val radius: Float,
        val rotation: Float,
        val alphaMultiplier: Float,
        val waveStart: Float
    )

    private val shapes = mutableListOf<GridShape>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }

    private var brandLogoDrawable: Drawable? = null
    private var tetoBaguetteDrawable: Drawable? = null
    private var tetoDrillsDrawable: Drawable? = null
    private var tetoHeadsetDrawable: Drawable? = null
    private var tetoAvatarDrawable: Drawable? = null

    private val matrix3D = Matrix()
    private val linearInterpolator = LinearInterpolator()

    private val imageDrawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dimPaint = Paint()
    private val patternTextPaint = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }
    private val whitespaceRegex = Regex("\\s+")
    private var cachedPatternRaw: String? = null
    private var cachedPatternParts: List<String> = emptyList()

    private var animProgress = 0f
    private var animator: ValueAnimator? = null
    private var hasAnimatedEntrance = false
    private var pendingEntranceAnimation = false
    private var lastGridWidth = 0
    private var lastGridHeight = 0
    private var maxStableHeight = 0

    private var maxCols = 1
    private var maxRows = 1

    private var baseColor = Color.TRANSPARENT
    private var baseAlpha = 30
    private var cachedEffectiveBgColor = Color.parseColor("#0F172A")
    private var cachedIsTetoTheme = false
    private var isLowRamDeviceCached = false
    private var isWeakDeviceCached = false

    private var staticRenderNode: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        RenderNode("MaterialShapesStatic")
    } else {
        null
    }
    private var staticRenderNodeDirty = true

    private val shapeSprites = EnumMap<ShapeType, Bitmap>(ShapeType::class.java)
    private var spritesColor = Color.TRANSPARENT
    private val spriteGenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val spriteDstRect = RectF()
    private val fullDstRect = RectF()

    private var staticBitmapCache: Bitmap? = null
    private var staticBitmapDirty = true
    private val staticBitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private val unitPaths = mutableMapOf<ShapeType, Path>()

    init {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        isLowRamDeviceCached = activityManager?.isLowRamDevice == true
        isWeakDeviceCached = detectWeakDevice(activityManager)
        brandLogoDrawable = ContextCompat.getDrawable(context, R.drawable.ic_prime_statusbar)?.mutate()
        tetoBaguetteDrawable = ContextCompat.getDrawable(context, R.drawable.ic_teto_baguette)?.mutate()
        tetoDrillsDrawable = ContextCompat.getDrawable(context, R.drawable.ic_teto_drills)?.mutate()
        tetoHeadsetDrawable = ContextCompat.getDrawable(context, R.drawable.ic_teto_headset)?.mutate()
        tetoAvatarDrawable = ContextCompat.getDrawable(context, R.drawable.ic_teto_avatar)?.mutate()
        initUnitPaths()
        updateThemeColors()
    }

    private fun detectWeakDevice(activityManager: ActivityManager?): Boolean {
        if (isLowRamDeviceCached) return true
        if (Runtime.getRuntime().availableProcessors() <= 4) return true
        if (activityManager != null) {
            if (activityManager.memoryClass <= 128) return true
            try {
                val memInfo = ActivityManager.MemoryInfo()
                activityManager.getMemoryInfo(memInfo)
                if (memInfo.totalMem in 1L..3_600_000_000L) return true
            } catch (_: Exception) {}
        }
        return false
    }

    private fun Path.normalizeToUnit(): Path {
        val bounds = RectF()
        this.computeBounds(bounds, true)
        val width = bounds.width()
        val height = bounds.height()
        val maxDim = maxOf(width, height)
        if (maxDim <= 0f) return this
        val scale = 2f / maxDim
        val centerX = bounds.centerX()
        val centerY = bounds.centerY()

        val matrix = Matrix()
        matrix.postTranslate(-centerX, -centerY)
        matrix.postScale(scale, scale)
        this.transform(matrix)
        return this
    }

    private fun RoundedPolygon.toNormalizedPath(): Path {
        return this.toPath().normalizeToUnit()
    }

    private fun initUnitPaths() {
        unitPaths[ShapeType.CIRCLE] = M3EShapes.circle.toNormalizedPath()
        unitPaths[ShapeType.SQUARE] = M3EShapes.square.toNormalizedPath()
        unitPaths[ShapeType.TRIANGLE] = M3EShapes.triangle.toNormalizedPath()
        unitPaths[ShapeType.PENTAGON] = M3EShapes.pentagon.toNormalizedPath()
        unitPaths[ShapeType.GEM] = M3EShapes.gem.toNormalizedPath()
        unitPaths[ShapeType.CLAMSHELL] = M3EShapes.clamshell.toNormalizedPath()
        unitPaths[ShapeType.SUNNY] = M3EShapes.sunny.toNormalizedPath()
        unitPaths[ShapeType.VERY_SUNNY] = M3EShapes.verySunny.toNormalizedPath()
        unitPaths[ShapeType.COOKIE_4] = M3EShapes.cookie4Sided.toNormalizedPath()
        unitPaths[ShapeType.COOKIE_6] = M3EShapes.cookie6Sided.toNormalizedPath()
        unitPaths[ShapeType.COOKIE_7] = M3EShapes.cookie7Sided.toNormalizedPath()
        unitPaths[ShapeType.COOKIE_9] = M3EShapes.cookie9Sided.toNormalizedPath()
        unitPaths[ShapeType.COOKIE_12] = M3EShapes.cookie12Sided.toNormalizedPath()
        unitPaths[ShapeType.CLOVER_4] = M3EShapes.clover4Leaf.toNormalizedPath()
        unitPaths[ShapeType.CLOVER_8] = M3EShapes.clover8Leaf.toNormalizedPath()
        unitPaths[ShapeType.BURST] = M3EShapes.burst.toNormalizedPath()
        unitPaths[ShapeType.SOFT_BURST] = M3EShapes.softBurst.toNormalizedPath()
        unitPaths[ShapeType.BOOM] = M3EShapes.boom.toNormalizedPath()
        unitPaths[ShapeType.SOFT_BOOM] = M3EShapes.softBoom.toNormalizedPath()
        unitPaths[ShapeType.FLOWER] = M3EShapes.flower.toNormalizedPath()
        unitPaths[ShapeType.PUFFY] = M3EShapes.puffy.toNormalizedPath()
        unitPaths[ShapeType.PUFFY_DIAMOND] = M3EShapes.puffyDiamond.toNormalizedPath()
        unitPaths[ShapeType.ARCH] = M3EShapes.arch().normalizeToUnit()
        unitPaths[ShapeType.SEMICIRCLE] = M3EShapes.semicircle().normalizeToUnit()
        unitPaths[ShapeType.PILL] = M3EShapes.pill().normalizeToUnit()
        unitPaths[ShapeType.SLANTED] = M3EShapes.slanted().normalizeToUnit()
        unitPaths[ShapeType.HEART] = M3EShapes.heart().normalizeToUnit()
    }

    private var isLavaEnabled = true
    private var contactKey: String? = null
    private var customImageBitmap: Bitmap? = null
    private var activeWallpaper: ChatWallpaper? = null
    private var loadedImagePath: String? = null

    fun setContactKey(key: String?) {
        if (this.contactKey != key) {
            this.activeWallpaper = null
            this.contactKey = key
            updateThemeColors()
        }
    }

    fun setLiveTempWallpaper(wallpaper: ChatWallpaper, bitmap: Bitmap? = null) {
        this.activeWallpaper = wallpaper
        if (wallpaper.type == "IMAGE") {
            if (bitmap != null) {
                this.customImageBitmap = bitmap
            } else if (!wallpaper.imagePath.isNullOrEmpty()) {
                val f = File(wallpaper.imagePath)
                if (f.exists()) {
                    try {
                        this.customImageBitmap = BitmapFactory.decodeFile(f.absolutePath)
                    } catch (_: Exception) {
                        this.customImageBitmap = null
                    }
                }
            }
        } else {
            this.customImageBitmap = null
        }

        updateThemeColors(skipImageDecode = true, forcePreviewShapes = wallpaper.type == "MATERIAL")

        if (wallpaper.type == "MATERIAL" && width > 0 && height > 0) {
            generateGridShapes(width, height)
        }

        val isLoopingPattern = wallpaper.type == "PATTERN" &&
            wallpaper.isAnimated &&
            wallpaper.animationEffect in listOf("float", "pulse", "rotate")
        if (wallpaper.type == "PATTERN" && !isLoopingPattern) {
            animator?.cancel()
            animator = null
            animProgress = 1f
            hasAnimatedEntrance = true
            pendingEntranceAnimation = false
        } else if (wallpaper.type == "MATERIAL" || wallpaper.type == "DEFAULT") {
            animator?.cancel()
            animator = null
            animProgress = 1f
            hasAnimatedEntrance = true
            pendingEntranceAnimation = false
            staticRenderNodeDirty = true
        }

        invalidate()
    }

    fun refreshWallpaper() {
        val freshWp = WallpaperManager.getActiveWallpaper(context, contactKey)
        val unchanged = activeWallpaper == freshWp &&
            (freshWp.type != "IMAGE" || (freshWp.imagePath == loadedImagePath && customImageBitmap != null))
        activeWallpaper = freshWp
        if (unchanged) {
            return
        }
        updateThemeColors()
    }

    fun updateThemeColors(skipImageDecode: Boolean = false, forcePreviewShapes: Boolean = false) {
        val wp = activeWallpaper ?: WallpaperManager.getActiveWallpaper(context, contactKey)
        activeWallpaper = wp

        if (!skipImageDecode) {
            if (wp.type == "IMAGE" && !wp.imagePath.isNullOrEmpty()) {
                if (wp.imagePath != loadedImagePath || customImageBitmap == null || customImageBitmap?.isRecycled == true) {
                    val f = File(wp.imagePath)
                    if (f.exists()) {
                        try {
                            customImageBitmap = BitmapFactory.decodeFile(f.absolutePath)
                            loadedImagePath = wp.imagePath
                        } catch (_: Exception) {
                            customImageBitmap = null
                            loadedImagePath = null
                        }
                    } else {
                        customImageBitmap = null
                        loadedImagePath = null
                    }
                }
            } else {
                customImageBitmap = null
                loadedImagePath = null
            }
        }

        val sharedPrefs = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        isLavaEnabled = forcePreviewShapes || sharedPrefs.getBoolean("settings_lava_bg", true)
        val darkTheme = SettingsSupport.isDarkThemeActive(context)

        val customBgHex = wp.backgroundColor
        val isDefaultBg = customBgHex.isNullOrBlank() || customBgHex.equals("#151D2A", ignoreCase = true) || customBgHex.equals("#0F172A", ignoreCase = true)
        cachedIsTetoTheme = ColorAccentManager.isTetoTheme(context)

        cachedEffectiveBgColor = when {
            !isDefaultBg -> {
                try { Color.parseColor(customBgHex) } catch (_: Exception) { if (darkTheme) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9") }
            }
            cachedIsTetoTheme -> if (darkTheme) Color.parseColor("#180D10") else Color.parseColor("#FFF5F6")
            darkTheme -> Color.parseColor("#0F172A")
            else -> Color.parseColor("#F1F5F9")
        }

        // Luminance check to detect light vs dark background
        val red = Color.red(cachedEffectiveBgColor)
        val green = Color.green(cachedEffectiveBgColor)
        val blue = Color.blue(cachedEffectiveBgColor)
        val isLightBg = (0.299 * red + 0.587 * green + 0.114 * blue) > 160

        if (cachedIsTetoTheme) {
            baseColor = if (isLightBg) Color.parseColor("#D80032") else Color.parseColor("#FF4D6D")
            baseAlpha = 36
        } else if (isLightBg) {
            baseColor = ColorAccentManager.getCurrentAccentColor(context)
            baseAlpha = 42
        } else {
            baseColor = Color.parseColor("#E2E8F0")
            baseAlpha = 24
        }

        paint.color = baseColor
        strokePaint.color = baseColor
        brandLogoDrawable?.setTint(baseColor)
        tetoBaguetteDrawable?.setTint(baseColor)
        tetoDrillsDrawable?.setTint(baseColor)
        tetoHeadsetDrawable?.setTint(baseColor)
        if (spritesColor != baseColor) {
            clearShapeSprites()
        }
        staticRenderNodeDirty = true
        staticBitmapDirty = true

        val isLoopingPattern = wp.type == "PATTERN" && wp.isAnimated && wp.animationEffect in listOf("float", "pulse", "rotate")
        if (isLoopingPattern && (animator == null || !animator!!.isRunning)) {
            startEntranceAnimation()
        }

        invalidate()
    }

    private fun clearShapeSprites() {
        for (bmp in shapeSprites.values) {
            if (!bmp.isRecycled) bmp.recycle()
        }
        shapeSprites.clear()
        spritesColor = Color.TRANSPARENT
    }

    private fun clearStaticBitmapCache() {
        staticBitmapCache?.let {
            if (!it.isRecycled) it.recycle()
        }
        staticBitmapCache = null
        staticBitmapDirty = true
    }

    private fun getOrCreateShapeSprite(type: ShapeType): Bitmap? {
        if (spritesColor == baseColor) {
            val cached = shapeSprites[type]
            if (cached != null && !cached.isRecycled) return cached
        } else {
            clearShapeSprites()
            spritesColor = baseColor
        }
        val unitPath = unitPaths[type] ?: return null
        val density = resources.displayMetrics.density
        val spriteSize = if (isWeakDeviceCached) {
            (18f * density).roundToInt().coerceIn(28, 44)
        } else {
            (24f * density).roundToInt().coerceIn(36, 64)
        }
        return try {
            val bmp = Bitmap.createBitmap(spriteSize, spriteSize, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            spriteGenPaint.color = baseColor
            spriteGenPaint.alpha = 255
            c.translate(spriteSize * 0.5f, spriteSize * 0.5f)
            val r = spriteSize * 0.5f * SPRITE_PAD_RATIO
            c.scale(r, r)
            c.drawPath(unitPath, spriteGenPaint)
            shapeSprites[type] = bmp
            bmp
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        updateThemeColors()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            if (isLowRamDeviceCached) {
                shapes.clear()
                invalidate()
                return
            }

            // Avoid regenerating and re-animating the wallpaper when the keyboard opens/closes (width unchanged)
            val widthChanged = w != lastGridWidth
            if (widthChanged) {
                maxStableHeight = maxOf(h, resources.displayMetrics.heightPixels)
            } else if (h > maxStableHeight) {
                maxStableHeight = h
            }
            val targetHeight = maxOf(h, maxStableHeight)
            val needsMoreHeight = targetHeight > lastGridHeight
            if (shapes.isEmpty() || widthChanged || needsMoreHeight) {
                lastGridWidth = w
                lastGridHeight = targetHeight
                generateGridShapes(w, targetHeight)
                if (!hasAnimatedEntrance || pendingEntranceAnimation) {
                    hasAnimatedEntrance = true
                    pendingEntranceAnimation = false
                    val delay = if (isWeakDeviceCached) WEAK_ENTRANCE_DELAY_MS else DEFAULT_ENTRANCE_DELAY_MS
                    startEntranceAnimation(delay)
                } else if (animator?.isStarted != true && animator?.isRunning != true) {
                    animProgress = 1f
                    staticRenderNodeDirty = true
                    staticBitmapDirty = true
                    invalidate()
                }
            }
        }
    }

    private fun generateGridShapes(w: Int, h: Int) {
        shapes.clear()
        staticRenderNodeDirty = true
        staticBitmapDirty = true
        val density = resources.displayMetrics.density
        val cellSizeDp = if (isWeakDeviceCached) 66 else 50
        val cellSize = (cellSizeDp * density).toInt().coerceAtLeast(1)
        val shapeBaseSize = (if (isWeakDeviceCached) 15.5f else 16f) * density

        maxCols = (w / cellSize) + 1
        maxRows = (h / cellSize) + 1
        val maxColRow = (maxCols + maxRows).coerceAtLeast(1)

        val types = when (activeWallpaper?.patternType) {
            "material_geo" -> arrayOf(
                ShapeType.SQUARE, ShapeType.TRIANGLE, ShapeType.PENTAGON,
                ShapeType.GEM, ShapeType.CLAMSHELL, ShapeType.ARCH,
                ShapeType.SEMICIRCLE, ShapeType.SLANTED, ShapeType.PILL
            )
            "material_stars" -> arrayOf(
                ShapeType.SUNNY, ShapeType.VERY_SUNNY, ShapeType.BURST,
                ShapeType.SOFT_BURST, ShapeType.BOOM, ShapeType.SOFT_BOOM,
                ShapeType.COOKIE_4, ShapeType.COOKIE_6, ShapeType.COOKIE_7,
                ShapeType.COOKIE_12, ShapeType.CLOVER_4, ShapeType.CLOVER_8
            )
            "material_waves" -> arrayOf(
                ShapeType.FLOWER, ShapeType.PUFFY, ShapeType.PUFFY_DIAMOND,
                ShapeType.CIRCLE, ShapeType.SEMICIRCLE, ShapeType.PILL, ShapeType.HEART
            )
            else -> arrayOf(
                ShapeType.CIRCLE, ShapeType.SQUARE, ShapeType.TRIANGLE, ShapeType.PENTAGON,
                ShapeType.GEM, ShapeType.CLAMSHELL, ShapeType.SUNNY, ShapeType.VERY_SUNNY,
                ShapeType.COOKIE_4, ShapeType.COOKIE_6, ShapeType.COOKIE_7, ShapeType.COOKIE_9,
                ShapeType.COOKIE_12, ShapeType.CLOVER_4, ShapeType.CLOVER_8, ShapeType.BURST,
                ShapeType.SOFT_BURST, ShapeType.BOOM, ShapeType.SOFT_BOOM, ShapeType.FLOWER,
                ShapeType.PUFFY, ShapeType.PUFFY_DIAMOND, ShapeType.ARCH, ShapeType.SEMICIRCLE,
                ShapeType.PILL, ShapeType.SLANTED, ShapeType.HEART
            )
        }

        for (col in 0 until maxCols) {
            for (row in 0 until maxRows) {
                val cellSeed = (col.toLong() * 73856093L) xor (row.toLong() * 19349663L) xor 42L
                val random = Random(cellSeed)

                val offsetX = (random.nextFloat() - 0.5f) * 12 * density
                val offsetY = (random.nextFloat() - 0.5f) * 12 * density

                val cx = (col * cellSize) + (cellSize / 2f) + offsetX
                val cy = (row * cellSize) + (cellSize / 2f) + offsetY

                val isLogo = random.nextFloat() < 0.07f
                val type = if (isLogo) {
                    ShapeType.BRAND_LOGO
                } else {
                    types[random.nextInt(types.size)]
                }

                val rot = random.nextFloat() * 360f
                val sizeVar = shapeBaseSize * (0.8f + random.nextFloat() * 0.4f)
                val alphaVar = 0.7f + random.nextFloat() * 0.5f
                val normDistance = (col + row).toFloat() / maxColRow
                val waveJitter = (random.nextFloat() - 0.5f) * 0.05f
                val waveStart = (normDistance * (1f - WAVE_WINDOW) + waveJitter).coerceIn(0f, 1f - WAVE_WINDOW)

                shapes.add(GridShape(type, col, row, cx, cy, sizeVar, sizeVar * 0.5f, rot, alphaVar, waveStart))
            }
        }
    }

    fun skipEntranceAnimation() {
        animator?.cancel()
        animator = null
        hasAnimatedEntrance = true
        pendingEntranceAnimation = false
        animProgress = 1f
        staticRenderNodeDirty = true
        staticBitmapDirty = true
        invalidate()
    }

    @JvmOverloads
    fun startEntranceAnimation(delayMs: Long = DEFAULT_ENTRANCE_DELAY_MS) {
        animator?.cancel()
        animator = null
        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        if (sp.getBoolean("disable_animations", false) || !ValueAnimator.areAnimatorsEnabled()) {
            hasAnimatedEntrance = true
            pendingEntranceAnimation = false
            animProgress = 1f
            staticRenderNodeDirty = true
            staticBitmapDirty = true
            invalidate()
            return
        }

        if (width <= 0 || height <= 0) {
            hasAnimatedEntrance = false
            pendingEntranceAnimation = true
            return
        }

        val wp = activeWallpaper ?: WallpaperManager.getActiveWallpaper(context, contactKey)
        val isLoopingPatternAnim = wp.type == "PATTERN" && wp.isAnimated && wp.animationEffect in listOf("float", "pulse", "rotate")
        if (wp.type == "IMAGE") {
            hasAnimatedEntrance = true
            pendingEntranceAnimation = false
            animProgress = 1f
            invalidate()
            return
        }

        hasAnimatedEntrance = true
        pendingEntranceAnimation = false
        animProgress = 0f
        staticRenderNodeDirty = true
        staticBitmapDirty = true

        val effectiveDelay = if (isLoopingPatternAnim) {
            0L
        } else if (isWeakDeviceCached && delayMs == DEFAULT_ENTRANCE_DELAY_MS) {
            WEAK_ENTRANCE_DELAY_MS
        } else {
            delayMs.coerceAtLeast(0L)
        }
        val minFrameIntervalNs = if (isWeakDeviceCached) 32_000_000L else 15_500_000L
        var lastWaveFrameNs = 0L

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (isLoopingPatternAnim) 3000L else WAVE_DURATION_MS
            startDelay = effectiveDelay
            repeatCount = if (isLoopingPatternAnim) ValueAnimator.INFINITE else 0
            repeatMode = ValueAnimator.RESTART
            interpolator = linearInterpolator
            addUpdateListener { va ->
                val v = va.animatedValue as Float
                animProgress = v
                if (isLoopingPatternAnim || v >= 1f || v <= 0f) {
                    lastWaveFrameNs = System.nanoTime()
                    invalidate()
                } else {
                    val nowNs = System.nanoTime()
                    if (lastWaveFrameNs == 0L || (nowNs - lastWaveFrameNs) >= minFrameIntervalNs) {
                        lastWaveFrameNs = nowNs
                        invalidate()
                    }
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animator === animation) {
                        animator = null
                    }
                }

                override fun onAnimationCancel(animation: Animator) {
                    if (animator === animation) {
                        animator = null
                    }
                }
            })
            start()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
        animator = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (staticRenderNode as? RenderNode)?.discardDisplayList()
        }
        staticRenderNodeDirty = true
        clearStaticBitmapCache()
        clearShapeSprites()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility != VISIBLE) {
            animator?.pause()
        } else if (animator?.isPaused == true) {
            animator?.resume()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val wp = activeWallpaper ?: WallpaperManager.getActiveWallpaper(context, contactKey)

        if (wp.type == "IMAGE" && customImageBitmap != null) {
            val bmp = customImageBitmap!!
            val viewW = width.toFloat()
            val viewH = maxOf(height, maxStableHeight).toFloat()

            if (viewW > 0 && viewH > 0 && !bmp.isRecycled && bmp.width > 0 && bmp.height > 0) {
                val scaleX = viewW / bmp.width
                val scaleY = viewH / bmp.height
                val scale = Math.max(scaleX, scaleY) * wp.scale

                val dx = (viewW - bmp.width * scale) / 2f + wp.offsetX
                val dy = (viewH - bmp.height * scale) / 2f + wp.offsetY

                matrix3D.reset()
                matrix3D.postScale(scale, scale)
                if (wp.rotation != 0f) {
                    matrix3D.postRotate(wp.rotation, viewW / 2f, viewH / 2f)
                }
                matrix3D.postTranslate(dx, dy)

                canvas.drawBitmap(bmp, matrix3D, imageDrawPaint)

                // Dimming overlay
                if (wp.dimOpacity > 0f) {
                    dimPaint.color = Color.BLACK
                    dimPaint.alpha = (wp.dimOpacity * 255).toInt().coerceIn(0, 255)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
                }
            }
            return
        }

        if (wp.type == "PATTERN") {
            drawEmojiPattern(canvas, wp)
            return
        }

        // MATERIAL / DEFAULT mode: Draw cached background color
        canvas.drawColor(cachedEffectiveBgColor)

        if (!isLavaEnabled || shapes.isEmpty() || animProgress <= 0f) return

        val progress = animProgress
        val targetH = maxOf(height, lastGridHeight).coerceAtLeast(1)
        if (progress >= 1f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && canvas.isHardwareAccelerated) {
            val node = staticRenderNode as? RenderNode
            if (node != null) {
                if (staticRenderNodeDirty || !node.hasDisplayList()) {
                    node.setPosition(0, 0, width, targetH)
                    val recordingCanvas = node.beginRecording(width, targetH)
                    drawShapesToCanvas(recordingCanvas, 1f, allowRotation = true)
                    node.endRecording()
                    staticRenderNodeDirty = false
                }
                canvas.drawRenderNode(node)
                return
            }
        }

        if (progress >= 1f && !isLowRamDeviceCached && width > 0 && targetH > 0) {
            val cachedBmp = getOrBuildStaticBitmapCache(width, targetH)
            if (cachedBmp != null && !cachedBmp.isRecycled) {
                fullDstRect.set(0f, 0f, width.toFloat(), targetH.toFloat())
                canvas.drawBitmap(cachedBmp, null, fullDstRect, staticBitmapPaint)
                return
            }
        }

        val allowRot = !isWeakDeviceCached || canvas.isHardwareAccelerated
        drawShapesToCanvas(canvas, progress, allowRotation = allowRot)
    }

    private fun getOrBuildStaticBitmapCache(viewW: Int, viewH: Int): Bitmap? {
        val cacheScale = if (isWeakDeviceCached) 0.5f else 0.75f
        val bmpW = (viewW * cacheScale).roundToInt().coerceAtLeast(1)
        val bmpH = (viewH * cacheScale).roundToInt().coerceAtLeast(1)
        val current = staticBitmapCache
        if (!staticBitmapDirty && current != null && !current.isRecycled &&
            current.width == bmpW && current.height == bmpH
        ) {
            return current
        }
        clearStaticBitmapCache()
        return try {
            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.scale(cacheScale, cacheScale)
            drawShapesToCanvas(c, 1f, allowRotation = true)
            staticBitmapCache = bmp
            staticBitmapDirty = false
            bmp
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun drawShapesToCanvas(canvas: Canvas, progress: Float, allowRotation: Boolean) {
        val isComplete = progress >= 1f
        val isTeto = cachedIsTetoTheme
        val alphaBase = baseAlpha

        for (i in 0 until shapes.size) {
            val shape = shapes[i]
            val shapeProgress: Float
            if (isComplete) {
                shapeProgress = 1f
            } else {
                val rawProgress = (progress - shape.waveStart) / WAVE_WINDOW
                if (rawProgress <= 0f) continue
                shapeProgress = if (rawProgress >= 1f) {
                    1f
                } else {
                    val inv = 1f - rawProgress
                    1f - (inv * inv * inv)
                }
            }

            val localScale = 0.45f + (0.55f * shapeProgress)
            val currentAlpha = (alphaBase * shape.alphaMultiplier * shapeProgress).toInt().coerceIn(0, 255)
            if (currentAlpha <= 0) continue

            canvas.save()
            canvas.translate(shape.x, shape.y)
            if (allowRotation && shape.rotation != 0f) {
                canvas.rotate(shape.rotation)
            }

            val isSpecialTetoNode = isTeto && ((shape.col * 7 + shape.row * 13) % 4 == 0)

            if (isSpecialTetoNode) {
                val tetoIconIndex = (shape.col + shape.row) % 4
                val drawableToDraw = when (tetoIconIndex) {
                    0 -> tetoBaguetteDrawable
                    1 -> tetoDrillsDrawable
                    2 -> tetoHeadsetDrawable
                    else -> tetoAvatarDrawable
                }
                drawableToDraw?.let { drawable ->
                    if (!isComplete) {
                        canvas.scale(localScale, localScale)
                    }
                    val iconHalf = (shape.size * 0.65f).toInt()
                    drawable.setBounds(-iconHalf, -iconHalf, iconHalf, iconHalf)
                    drawable.alpha = (currentAlpha * 1.2f).toInt().coerceIn(0, 255)
                    drawable.draw(canvas)
                }
            } else if (shape.type == ShapeType.BRAND_LOGO) {
                brandLogoDrawable?.let { drawable ->
                    if (!isComplete) {
                        canvas.scale(localScale, localScale)
                    }
                    val logoHalf = (shape.size * 0.6f).toInt()
                    drawable.setBounds(-logoHalf, -logoHalf, logoHalf, logoHalf)
                    drawable.alpha = currentAlpha
                    drawable.draw(canvas)
                }
            } else {
                val sprite = getOrCreateShapeSprite(shape.type)
                if (sprite != null) {
                    val halfDst = (localScale * shape.radius) / SPRITE_PAD_RATIO
                    spriteDstRect.set(-halfDst, -halfDst, halfDst, halfDst)
                    spritePaint.alpha = currentAlpha
                    canvas.drawBitmap(sprite, null, spriteDstRect, spritePaint)
                } else {
                    unitPaths[shape.type]?.let { unitPath ->
                        paint.alpha = currentAlpha
                        val finalScale = localScale * shape.radius
                        canvas.scale(finalScale, finalScale)
                        canvas.drawPath(unitPath, paint)
                    }
                }
            }

            canvas.restore()
        }
    }

    private fun drawEmojiPattern(canvas: Canvas, wp: ChatWallpaper) {
        canvas.drawColor(cachedEffectiveBgColor)

        val emojis = wp.customEmojis.let {
            if (it.isNullOrBlank()) "😎 ⭐ 🌸 🔷" else it
        }

        if (emojis != cachedPatternRaw) {
            cachedPatternRaw = emojis
            cachedPatternParts = emojis.split(whitespaceRegex).filter { it.isNotBlank() }
        }
        val parts = cachedPatternParts
        if (parts.isEmpty()) return

        val density = resources.displayMetrics.density
        patternTextPaint.textSize = 24f * density * wp.scale

        val cellW = 68f * density * wp.scale
        val cellH = 68f * density * wp.scale

        val stableH = maxOf(height, maxStableHeight).toFloat()
        val cols = (width / cellW).toInt() + 2
        val rows = (stableH / cellH).toInt() + 2

        canvas.save()

        if (wp.isAnimated && animProgress > 0f) {
            when (wp.animationEffect) {
                "float" -> {
                    val animOffsetY = sin(animProgress * Math.PI.toFloat() * 2) * 10f * density
                    canvas.translate(0f, animOffsetY)
                }
                "pulse" -> {
                    val scale = 0.96f + sin(animProgress * Math.PI.toFloat() * 2) * 0.04f
                    canvas.scale(scale, scale, width / 2f, stableH / 2f)
                }
                "rotate" -> {
                    val rot = animProgress * 360f
                    canvas.rotate(rot, width / 2f, stableH / 2f)
                }
            }
        }

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val index = (r * cols + c) % parts.size
                val emojiStr = parts[index]

                var x = c * cellW + (cellW / 2f)
                val y = r * cellH + (cellH / 2f)

                if (wp.layoutOrientation == "staggered" && r % 2 == 1) {
                    x += cellW / 2f
                } else if (wp.layoutOrientation == "spiral") {
                    x += (r % 3) * (cellW / 3f)
                }

                canvas.drawText(emojiStr, x, y, patternTextPaint)
            }
        }

        canvas.restore()

        if (wp.dimOpacity > 0f) {
            dimPaint.color = Color.BLACK
            dimPaint.alpha = (wp.dimOpacity * 255).toInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
        }
    }
}
