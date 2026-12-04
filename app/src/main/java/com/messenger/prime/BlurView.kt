package com.messenger.prime

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.edit
import androidx.core.view.doOnPreDraw
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView as EightBitBlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import com.messenger.prime.shapes.PolygonShape
import com.messenger.prime.shapes.PathShape
import android.graphics.Outline
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Canvas
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.messenger.prime.shapes.M3EShapes

fun View.applyM3EShape(shape: RoundedPolygon) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        this.elevation = 0f // CRITICAL: Prevent Mali/Lenovo GPU ANR from concave shadow casting
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            this.outlineAmbientShadowColor = android.graphics.Color.TRANSPARENT
            this.outlineSpotShadowColor = android.graphics.Color.TRANSPARENT
        }
        this.clipToOutline = true
        this.outlineProvider = object : ViewOutlineProvider() {
            private val cachedPath = Path()
            private var lastWidth = 0
            private var lastHeight = 0

            override fun getOutline(view: View, outline: Outline) {
                if (view.width <= 0 || view.height <= 0) return
                if (view.width != lastWidth || view.height != lastHeight) {
                    lastWidth = view.width
                    lastHeight = view.height
                    
                    val androidPath = shape.toPath()
                    val bounds = RectF()
                    androidPath.computeBounds(bounds, true)
                    
                    if (bounds.width() <= 0f || bounds.height() <= 0f) return

                    val scaleX = view.width.toFloat() / bounds.width()
                    val scaleY = view.height.toFloat() / bounds.height()
                    val matrix = android.graphics.Matrix()
                    matrix.postTranslate(-bounds.left, -bounds.top)
                    matrix.postScale(scaleX, scaleY)
                    androidPath.transform(matrix)
                    
                    cachedPath.rewind()
                    cachedPath.addPath(androidPath)
                }
                if (!cachedPath.isEmpty) {
                    outline.setPath(cachedPath)
                }
            }
        }
        this.invalidateOutline()
        this.doOnLayout { it.invalidateOutline() }
        this.post { this.invalidateOutline() }
    }
}

fun View.applyM3EPathProvider(pathProvider: (width: Float, height: Float) -> Path) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        this.elevation = 0f // CRITICAL: Prevent Mali/Lenovo GPU ANR from concave shadow casting
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            this.outlineAmbientShadowColor = android.graphics.Color.TRANSPARENT
            this.outlineSpotShadowColor = android.graphics.Color.TRANSPARENT
        }
        this.clipToOutline = true
        this.outlineProvider = object : ViewOutlineProvider() {
            private val cachedPath = Path()
            private var lastWidth = 0
            private var lastHeight = 0

            override fun getOutline(view: View, outline: Outline) {
                if (view.width <= 0 || view.height <= 0) return
                if (view.width != lastWidth || view.height != lastHeight) {
                    lastWidth = view.width
                    lastHeight = view.height
                    cachedPath.rewind()
                    val newPath = pathProvider(view.width.toFloat(), view.height.toFloat())
                    if (newPath != null && !newPath.isEmpty) {
                        cachedPath.addPath(newPath)
                    }
                }
                if (!cachedPath.isEmpty) {
                    outline.setPath(cachedPath)
                }
            }
        }
        this.invalidateOutline()
        this.doOnLayout { it.invalidateOutline() }
        this.post { this.invalidateOutline() }
    }
}

const val PREF_BLUR_INTENSITY = "settings_blur_intensity"
const val DEFAULT_BLUR_INTENSITY = 100

fun getBlurIntensity(context: Context): Int {
    return try {
        context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            .getInt(PREF_BLUR_INTENSITY, DEFAULT_BLUR_INTENSITY)
            .coerceIn(0, 100)
    } catch (_: Throwable) {
        DEFAULT_BLUR_INTENSITY
    }
}

fun setBlurIntensity(context: Context, intensity: Int) {
    context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE).edit {
        putInt(PREF_BLUR_INTENSITY, intensity.coerceIn(0, 100))
    }
}

fun getBlurOverlayColorForLevel(context: Context, level: Int): Int {
    val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val t = level.coerceIn(0, 100) / 100f
    return if (isDark) {
        val alpha = (0x1C + (0x59 - 0x1C) * t).toInt().coerceIn(0x1C, 0x59)
        android.graphics.Color.argb(alpha, 0x0F, 0x17, 0x2A)
    } else {
        val alpha = (0x28 + (0x6B - 0x28) * t).toInt().coerceIn(0x28, 0x6B)
        android.graphics.Color.argb(alpha, 0xFF, 0xFF, 0xFF)
    }
}

fun getDefaultBlurOverlayColor(context: Context): Int {
    return getBlurOverlayColorForLevel(context, getBlurIntensity(context))
}

fun getLowRamBlurFallbackColor(context: Context): Int {
    val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    return if (isDark) {
        android.graphics.Color.parseColor("#D91E293B")
    } else {
        android.graphics.Color.parseColor("#EBFFFFFF")
    }
}

@JvmOverloads
fun resolveGlassBlurRadius(requestedRadius: Float, level: Int = DEFAULT_BLUR_INTENSITY): Float {
    val clampedLevel = level.coerceIn(0, 100)
    if (clampedLevel <= 0) return 0f
    val maxRadius = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (requestedRadius * 1.35f).coerceIn(22f, 32f)
    } else {
        // RenderScriptBlur throws if radius > 25f
        (requestedRadius * 1.25f).coerceIn(20f, 25f)
    }
    val minRadius = 1.5f
    val t = clampedLevel / 100f
    return minRadius + (maxRadius - minRadius) * t
}

fun resolveGlassBlurRadius(context: Context, requestedRadius: Float): Float {
    return resolveGlassBlurRadius(requestedRadius, getBlurIntensity(context))
}

fun syncGlassBackgroundForBlur(view: View) {
    val bg = view.background ?: return
    if (bg is android.graphics.drawable.GradientDrawable) {
        val activityManager = view.context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = activityManager?.isLowRamDevice == true
        if (isLowRam) {
            val mutated = bg.mutate() as android.graphics.drawable.GradientDrawable
            mutated.setColor(getLowRamBlurFallbackColor(view.context))
            view.background = mutated
        } else {
            val fillAlpha = bg.color?.defaultColor?.let { android.graphics.Color.alpha(it) } ?: 255
            if (fillAlpha > 0x26) {
                val mutated = bg.mutate() as android.graphics.drawable.GradientDrawable
                mutated.setColor(android.graphics.Color.TRANSPARENT)
                view.background = mutated
            }
        }
    }
}

private fun applyPureGlassBackground(view: View, tintColor: Int) {
    val bg = view.background
    if (bg is android.graphics.drawable.GradientDrawable) {
        val mutated = bg.mutate() as android.graphics.drawable.GradientDrawable
        mutated.setColor(tintColor)
        view.background = mutated
    } else {
        view.setBackgroundColor(tintColor)
    }
}

private fun clearBackgroundFillForBlur(view: View) {
    val bg = view.background
    if (bg is android.graphics.drawable.GradientDrawable) {
        val fillAlpha = bg.color?.defaultColor?.let { android.graphics.Color.alpha(it) } ?: 255
        if (fillAlpha > 0) {
            val mutated = bg.mutate() as android.graphics.drawable.GradientDrawable
            mutated.setColor(android.graphics.Color.TRANSPARENT)
            view.background = mutated
        }
    }
}

@JvmOverloads
fun applyBlurIntensity(
    blurView: EightBitBlurView,
    baseRadius: Float = 18f,
    level: Int = getBlurIntensity(blurView.context),
    customTintColor: Int? = null
) {
    val ctx = blurView.context
    val activityManager = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val isLowRam = activityManager?.isLowRamDevice == true
    val actualTintColor = customTintColor ?: getBlurOverlayColorForLevel(ctx, level)

    if (isLowRam) {
        blurView.setBlurEnabled(false)
        applyPureGlassBackground(blurView, customTintColor ?: getLowRamBlurFallbackColor(ctx))
        return
    }

    val clampedLevel = level.coerceIn(0, 100)
    if (clampedLevel <= 0) {
        blurView.setBlurEnabled(false)
        applyPureGlassBackground(blurView, actualTintColor)
        blurView.invalidate()
    } else {
        val effectiveRadius = resolveGlassBlurRadius(baseRadius, clampedLevel)
        clearBackgroundFillForBlur(blurView)
        try {
            blurView.setBlurEnabled(true)
            blurView.setBlurRadius(effectiveRadius)
            blurView.setOverlayColor(actualTintColor)
            blurView.invalidate()
        } catch (_: Throwable) {}
    }
}

/**
 * BlurView - Настоящее размытие фона с использованием библиотеки Dimezis BlurView
 * через AndroidView в Jetpack Compose с неразмываемым контентом поверх.
 */
@Composable
fun BlurView(
    modifier: Modifier = Modifier,
    blurRadius: Dp = 24.dp,
    tint: Color = Color.Unspecified,
    shape: Shape = RectangleShape,
    content: (@Composable () -> Unit)? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val blurLevel = getBlurIntensity(context)
    val safeBlurRadius = resolveGlassBlurRadius(blurRadius.value, blurLevel)
    val overlayColorInt = if (tint != Color.Unspecified) {
        tint.toArgb()
    } else {
        getBlurOverlayColorForLevel(context, blurLevel)
    }

    Box(
        modifier = modifier.clip(shape),
        contentAlignment = Alignment.Center
    ) {
        // 1. Подложка реального размытия через eightbitlab.com.blurview.BlurView
        AndroidView(
            factory = { ctx ->
                EightBitBlurView(ctx).apply {
                    doOnPreDraw { view ->
                        if (view.width <= 0 || view.height <= 0 || !view.isAttachedToWindow) return@doOnPreDraw
                        try {
                            val activity = findActivity(ctx)
                            val targetRootView = activity?.window?.decorView?.findViewById<ViewGroup>(
                                android.R.id.content)
                                ?: (activity?.window?.decorView as? ViewGroup)
                                ?: (view.rootView as? ViewGroup)

                            if (targetRootView != null && targetRootView != this) {
                                val windowBackground = activity?.window?.decorView?.background
                                val activityManager = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                                val isLowRam = activityManager?.isLowRamDevice == true

                                if (isLowRam) {
                                    setBlurEnabled(false)
                                    setBackgroundColor(getLowRamBlurFallbackColor(ctx))
                                } else {
                                    val algorithm = createSafeBlurAlgorithm(ctx)
                                    val effectiveRadius = if (safeBlurRadius > 0f) safeBlurRadius else 1.5f

                                    setupWith(targetRootView, algorithm)
                                        .setBlurRadius(effectiveRadius)
                                        .setOverlayColor(overlayColorInt)
                                        .apply {
                                            if (windowBackground != null) {
                                                setFrameClearDrawable(windowBackground)
                                            }
                                        }
                                    if (blurLevel <= 0) {
                                        setBlurEnabled(false)
                                        setBackgroundColor(overlayColorInt)
                                    }
                                }
                            } else {
                                setBackgroundColor(overlayColorInt)
                            }
                        } catch (e: Throwable) {
                            e.printStackTrace()
                            setBackgroundColor(overlayColorInt)
                        }
                    }
                }
            },
            update = { blurView ->
                try {
                    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    if (activityManager?.isLowRamDevice == true) {
                        blurView.setBlurEnabled(false)
                        blurView.setBackgroundColor(getLowRamBlurFallbackColor(context))
                    } else if (blurLevel <= 0) {
                        blurView.setBlurEnabled(false)
                        blurView.setBackgroundColor(overlayColorInt)
                    } else {
                        blurView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        blurView.setBlurEnabled(true)
                        blurView.setBlurRadius(safeBlurRadius)
                        blurView.setOverlayColor(overlayColorInt)
                    }
                } catch (_: Throwable) {}
            },
            modifier = Modifier.matchParentSize()
        )

        // 2. Четкий контент строго поверх размытия
        if (content != null) {
            Box(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

/**
 * Поиск родительской Activity.
 */
private fun findActivity(context: Context): Activity? {
    var ctx = context
    while (ctx is ContextWrapper) {
        if (ctx is Activity) {
            return ctx
        }
        ctx = ctx.baseContext
    }
    return null
}

/**
 * Расширение для настройки eightbitlab.com.blurview.BlurView в XML-разметках Activity.
 */
@JvmOverloads
fun EightBitBlurView.setupBlur(
    rootView: ViewGroup,
    blurRadius: Float = 24f,
    tintColor: Int? = null,
    frameClearDrawable: Drawable? = null,
    m3eShape: RoundedPolygon? = null,
    m3ePathProvider: ((width: Float, height: Float) -> Path)? = null
) {
    // Custom clip path for API < 33 if needed, or ViewOutlineProvider for API 33+
    if (m3eShape != null || m3ePathProvider != null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            this.elevation = 0f // CRITICAL: Prevent Mali/Lenovo GPU ANR from concave shadow casting
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                this.outlineAmbientShadowColor = android.graphics.Color.TRANSPARENT
                this.outlineSpotShadowColor = android.graphics.Color.TRANSPARENT
            }
        }
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            private val cachedPath = Path()
            private var lastWidth = 0
            private var lastHeight = 0

            override fun getOutline(view: View, outline: Outline) {
                if (view.width <= 0 || view.height <= 0) return
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (view.width != lastWidth || view.height != lastHeight) {
                        lastWidth = view.width
                        lastHeight = view.height
                        val path = if (m3eShape != null) {
                            val androidPath = m3eShape.toPath()
                            val bounds = RectF()
                            androidPath.computeBounds(bounds, true)
                            if (bounds.width() <= 0f || bounds.height() <= 0f) return
                            val scaleX = view.width.toFloat() / bounds.width()
                            val scaleY = view.height.toFloat() / bounds.height()
                            val matrix = android.graphics.Matrix()
                            matrix.postTranslate(-bounds.left, -bounds.top)
                            matrix.postScale(scaleX, scaleY)
                            androidPath.transform(matrix)
                            androidPath
                        } else {
                            m3ePathProvider!!.invoke(view.width.toFloat(), view.height.toFloat())
                        }
                        cachedPath.rewind()
                        cachedPath.addPath(path)
                    }
                    if (!cachedPath.isEmpty) {
                        outline.setPath(cachedPath)
                    }
                } else {
                    // Fallback for older APIs: set bounds outline and we'll clip on draw if necessary
                    outline.setRect(0, 0, view.width, view.height)
                }
            }
        }
    } else {
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
    }

    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val isLowRam = activityManager?.isLowRamDevice == true

    if (isLowRam) {
        val fallbackColor = tintColor ?: getLowRamBlurFallbackColor(context)
        applyPureGlassBackground(this, fallbackColor)
        this.setBlurEnabled(false)
        return
    }

    val initialLevel = getBlurIntensity(context)
    val initialTintColor = tintColor ?: getBlurOverlayColorForLevel(context, initialLevel)
    if (initialLevel <= 0) {
        applyPureGlassBackground(this, initialTintColor)
    } else {
        syncGlassBackgroundForBlur(this)
    }

    val initBlur: (View) -> Unit = { v ->
        if (v.width > 0 && v.height > 0 && v.isAttachedToWindow) {
            val currentLevel = getBlurIntensity(context)
            val currentTintColor = tintColor ?: getBlurOverlayColorForLevel(context, currentLevel)
            val effectiveBlurRadius = resolveGlassBlurRadius(blurRadius, currentLevel.coerceAtLeast(1))
            try {
                val targetRoot = if (rootView == v) {
                    (v.parent as? ViewGroup) ?: rootView
                } else {
                    rootView
                }

                val algorithm = createSafeBlurAlgorithm(context)

                setupWith(targetRoot, algorithm)
                    .setBlurRadius(effectiveBlurRadius)
                    .setOverlayColor(currentTintColor)
                    .setBlurAutoUpdate(isVisible)
                    .apply {
                        if (frameClearDrawable != null) {
                            setFrameClearDrawable(frameClearDrawable)
                        }
                    }

                if (currentLevel <= 0) {
                    setBlurEnabled(false)
                    applyPureGlassBackground(v, currentTintColor)
                } else {
                    syncGlassBackgroundForBlur(v)
                    setBlurEnabled(true)
                }
            } catch (e: Throwable) {
                e.printStackTrace()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try {
                        setRenderEffect(RenderEffect.createBlurEffect(effectiveBlurRadius, effectiveBlurRadius, Shader.TileMode.CLAMP))
                    } catch (_: Throwable) {
                        applyPureGlassBackground(v, currentTintColor)
                    }
                } else {
                    applyPureGlassBackground(v, currentTintColor)
                }
            }
        }
    }

    if (width > 0 && height > 0 && isAttachedToWindow) {
        initBlur(this)
    } else {
        addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(
                v: View?, left: Int, top: Int, right: Int, bottom: Int,
                oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int
            ) {
                if (v != null && v.width > 0 && v.height > 0 && v.isAttachedToWindow) {
                    v.removeOnLayoutChangeListener(this)
                    initBlur(v)
                }
            }
        })
    }
}

fun setBlurAutoUpdateSafe(view: View?, enabled: Boolean) {
    if (view is EightBitBlurView) {
        try {
            view.setBlurAutoUpdate(enabled)
        } catch (_: Throwable) {}
    }
}

fun Modifier.blurView(
    blurRadius: Dp = 24.dp,
    tint: Color = Color.Unspecified
): Modifier = composed {
    val context = androidx.compose.ui.platform.LocalContext.current
    val actualTint = if (tint != Color.Unspecified) tint else Color(getDefaultBlurOverlayColor(context))
    this.then(Modifier.background(actualTint))
}

fun View.applyBlurView(radius: Float = 30f) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
    } else {
        setBackgroundColor(getDefaultBlurOverlayColor(context))
    }
}

object BlurViewHelper {
    @JvmStatic
    @JvmOverloads
    fun setupBlurView(composeView: ComposeView?, tint: Color = Color.Unspecified) {
        composeView?.setContent {
            BlurView(
                modifier = Modifier.fillMaxSize(),
                blurRadius = 24.dp,
                tint = tint
            )
        }
    }
}

fun createSafeBlurAlgorithm(context: Context): BlurAlgorithm {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        SafeRenderEffectBlur()
    } else {
        SafeRenderScriptBlur(context)
    }
}

@androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
private class SafeRenderEffectBlur : RenderEffectBlur() {
    private val fallbackPaint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)

    override fun render(canvas: Canvas, bitmap: android.graphics.Bitmap) {
        if (canvas.isHardwareAccelerated) {
            try {
                super.render(canvas, bitmap)
                return
            } catch (_: Throwable) {
            }
        }
        if (!bitmap.isRecycled) {
            canvas.drawBitmap(bitmap, 0f, 0f, fallbackPaint)
        }
    }
}

@Suppress("DEPRECATION")
private class SafeRenderScriptBlur(context: Context) : BlurAlgorithm {
    private val appContext = context.applicationContext ?: context
    private var delegate: RenderScriptBlur? = try {
        RenderScriptBlur(appContext)
    } catch (_: Throwable) {
        null
    }
    private var rsFailed = delegate == null
    private val fallbackPaint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)

    override fun blur(bitmap: android.graphics.Bitmap, blurRadius: Float): android.graphics.Bitmap {
        if (!rsFailed) {
            try {
                return delegate?.blur(bitmap, blurRadius) ?: bitmap
            } catch (_: Throwable) {
                rsFailed = true
                try {
                    delegate?.destroy()
                } catch (_: Throwable) {}
                delegate = null
            }
        }
        return bitmap
    }

    override fun destroy() {
        try {
            delegate?.destroy()
        } catch (_: Throwable) {}
        delegate = null
    }

    override fun canModifyBitmap(): Boolean = true

    override fun getSupportedBitmapConfig(): android.graphics.Bitmap.Config =
        android.graphics.Bitmap.Config.ARGB_8888

    override fun scaleFactor(): Float = 6.0f

    override fun render(canvas: Canvas, bitmap: android.graphics.Bitmap) {
        if (!rsFailed) {
            try {
                delegate?.render(canvas, bitmap)
                return
            } catch (_: Throwable) {
                rsFailed = true
            }
        }
        if (!bitmap.isRecycled) {
            canvas.drawBitmap(bitmap, 0f, 0f, fallbackPaint)
        }
    }
}
