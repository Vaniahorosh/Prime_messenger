package com.messenger.prime

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView as EightBitBlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import java.lang.ref.WeakReference
import java.util.WeakHashMap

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
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val isLowRam = activityManager?.isLowRamDevice == true
    val safeBlurRadius = resolveGlassBlurRadius(blurRadius.value, blurLevel)
    val overlayColorInt = if (tint != Color.Unspecified) {
        tint.toArgb()
    } else {
        getBlurOverlayColorForLevel(context, blurLevel)
    }

    val latestSafeBlurRadius by rememberUpdatedState(safeBlurRadius)
    val latestOverlayColorInt by rememberUpdatedState(overlayColorInt)
    val latestBlurLevel by rememberUpdatedState(blurLevel)
    val latestIsLowRam by rememberUpdatedState(isLowRam)

    fun syncOrInitComposeBlur(blurView: EightBitBlurView) {
        val ctx = blurView.context
        if (latestIsLowRam) {
            blurView.setBlurAutoUpdate(false)
            blurView.setBlurEnabled(false)
            blurView.setBackgroundColor(getLowRamBlurFallbackColor(ctx))
            blurView.setTag(R.id.tag_blur_setup_sig, "compose_low_ram")
            return
        }

        if (blurView.width <= 0 || blurView.height <= 0 || !blurView.isAttachedToWindow) {
            if (blurView.getTag(R.id.tag_blur_setup_sig) == null) {
                blurView.setBackgroundColor(latestOverlayColorInt)
            }
            return
        }

        (blurView.getTag(R.id.tag_blur_layout_listener) as? View.OnLayoutChangeListener)?.let { oldListener ->
            blurView.removeOnLayoutChangeListener(oldListener)
            blurView.setTag(R.id.tag_blur_layout_listener, null)
        }

        try {
            val activity = findActivity(ctx)
            val targetRootView = activity?.window?.decorView?.findViewById<ViewGroup>(
                android.R.id.content
            )
                ?: (activity?.window?.decorView as? ViewGroup)
                ?: (blurView.rootView as? ViewGroup)

            if (targetRootView != null && targetRootView != blurView) {
                val expectedSig = System.identityHashCode(targetRootView)
                if (blurView.getTag(R.id.tag_blur_setup_sig) != expectedSig) {
                    val windowBackground = activity?.window?.decorView?.background
                    val algorithm = createSafeBlurAlgorithm(ctx, targetRootView, blurView)
                    val effectiveRadius = if (latestSafeBlurRadius > 0f) latestSafeBlurRadius else 1.5f
                    val safeClearDrawable = resolveSafeFrameClearDrawable(ctx, windowBackground)

                    blurView.setupWith(targetRootView, algorithm)
                        .setBlurRadius(effectiveRadius)
                        .setOverlayColor(latestOverlayColorInt)
                        .setBlurAutoUpdate(latestBlurLevel > 0)
                        .setFrameClearDrawable(safeClearDrawable)
                    blurView.setTag(R.id.tag_blur_setup_sig, expectedSig)
                }

                if (latestBlurLevel <= 0) {
                    blurView.setBlurAutoUpdate(false)
                    blurView.setBlurEnabled(false)
                    blurView.setBackgroundColor(latestOverlayColorInt)
                } else {
                    blurView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    blurView.setBlurEnabled(true)
                    blurView.setBlurAutoUpdate(true)
                    blurView.setBlurRadius(latestSafeBlurRadius)
                    blurView.setOverlayColor(latestOverlayColorInt)
                }
            } else {
                blurView.setBackgroundColor(latestOverlayColorInt)
            }
        } catch (e: Throwable) {
            e.printStackTrace()
            blurView.setBackgroundColor(latestOverlayColorInt)
        }
    }

    Box(
        modifier = modifier.clip(shape),
        contentAlignment = Alignment.Center
    ) {
        // 1. Подложка реального размытия через eightbitlab.com.blurview.BlurView
        AndroidView(
            factory = { ctx ->
                ComposeSafeBlurView(ctx).apply {
                    val layoutListener = object : View.OnLayoutChangeListener {
                        override fun onLayoutChange(
                            v: View?, left: Int, top: Int, right: Int, bottom: Int,
                            oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int
                        ) {
                            if (v is EightBitBlurView && v.width > 0 && v.height > 0 && v.isAttachedToWindow) {
                                v.post {
                                    if (v.isAttachedToWindow && v.width > 0 && v.height > 0) {
                                        syncOrInitComposeBlur(v)
                                    }
                                }
                            }
                        }
                    }
                    setTag(R.id.tag_blur_layout_listener, layoutListener)
                    addOnLayoutChangeListener(layoutListener)
                    addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(v: View) {
                            if (v is EightBitBlurView) {
                                v.post {
                                    if (v.isAttachedToWindow && v.width > 0 && v.height > 0) {
                                        syncOrInitComposeBlur(v)
                                    }
                                }
                            }
                        }

                        override fun onViewDetachedFromWindow(v: View) {
                            if (v is EightBitBlurView && v.getTag(R.id.tag_blur_setup_sig) != null) {
                                setBlurAutoUpdateSafe(v, false)
                            }
                        }
                    })
                    setBackgroundColor(latestOverlayColorInt)
                }
            },
            update = { blurView ->
                try {
                    if (blurView.getTag(R.id.tag_blur_setup_sig) != null) {
                        syncOrInitComposeBlur(blurView)
                    } else if (blurView.width > 0 && blurView.height > 0 && blurView.isAttachedToWindow) {
                        blurView.post {
                            if (blurView.isAttachedToWindow && blurView.width > 0 && blurView.height > 0) {
                                try {
                                    syncOrInitComposeBlur(blurView)
                                } catch (_: Throwable) {}
                            }
                        }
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
 * EightBitBlurView wrapper for Compose AndroidView: defers updateBlurViewSize()
 * out of View.onSizeChanged so PreDrawBlurController never calls rootView.draw()
 * while AndroidComposeView is inside onLayout (duringMeasureLayout == true).
 */
private class ComposeSafeBlurView(context: Context) : EightBitBlurView(context) {
    private var pendingSizeSync = false

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w <= 0 || h <= 0 || getTag(R.id.tag_blur_setup_sig) == null) {
            super.onSizeChanged(w, h, oldw, oldh)
            return
        }
        if (!pendingSizeSync) {
            pendingSizeSync = true
            post {
                pendingSizeSync = false
                if (isAttachedToWindow && width > 0 && height > 0) {
                    super.onSizeChanged(width, height, oldw, oldh)
                }
            }
        }
    }
}

private fun isInsideComposeHierarchy(view: View): Boolean {
    var cur: View? = view.parent as? View
    while (cur != null) {
        val name = cur.javaClass.name
        if (name.contains("AndroidComposeView") || name.contains("AndroidViewHolder")) {
            return true
        }
        cur = cur.parent as? View
    }
    return false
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
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val isLowRam = activityManager?.isLowRamDevice == true
    val initialLevel = getBlurIntensity(context)
    val setupSig = "${System.identityHashCode(rootView)}|$blurRadius|$initialLevel|$tintColor|${m3eShape?.let { System.identityHashCode(it) } ?: 0}|${m3ePathProvider != null}"
    if (getTag(R.id.tag_blur_setup_sig) == setupSig && width > 0 && height > 0 && isAttachedToWindow) {
        setBlurAutoUpdateSafe(this, isVisible)
        return
    }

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

    if (isLowRam) {
        val fallbackColor = tintColor ?: getLowRamBlurFallbackColor(context)
        applyPureGlassBackground(this, fallbackColor)
        this.setBlurEnabled(false)
        setTag(R.id.tag_blur_setup_sig, setupSig)
        return
    }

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

                val algorithm = createSafeBlurAlgorithm(context, targetRoot, this)
                val safeClearDrawable = resolveSafeFrameClearDrawable(context, frameClearDrawable)

                setupWith(targetRoot, algorithm)
                    .setBlurRadius(effectiveBlurRadius)
                    .setOverlayColor(currentTintColor)
                    .setBlurAutoUpdate(isVisible)
                    .setFrameClearDrawable(safeClearDrawable)

                if (currentLevel <= 0) {
                    setBlurEnabled(false)
                    applyPureGlassBackground(v, currentTintColor)
                } else {
                    syncGlassBackgroundForBlur(v)
                    setBlurEnabled(true)
                }
                v.setTag(R.id.tag_blur_setup_sig, setupSig)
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

    (getTag(R.id.tag_blur_layout_listener) as? View.OnLayoutChangeListener)?.let { oldListener ->
        removeOnLayoutChangeListener(oldListener)
        setTag(R.id.tag_blur_layout_listener, null)
    }

    if (width > 0 && height > 0 && isAttachedToWindow) {
        if (isInsideComposeHierarchy(this)) {
            post {
                if (isAttachedToWindow && width > 0 && height > 0) {
                    initBlur(this)
                }
            }
        } else {
            initBlur(this)
        }
    } else {
        val listener = object : View.OnLayoutChangeListener {
            override fun onLayoutChange(
                v: View?, left: Int, top: Int, right: Int, bottom: Int,
                oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int
            ) {
                if (v != null && v.width > 0 && v.height > 0 && v.isAttachedToWindow) {
                    v.removeOnLayoutChangeListener(this)
                    v.setTag(R.id.tag_blur_layout_listener, null)
                    if (isInsideComposeHierarchy(v)) {
                        v.post {
                            if (v.isAttachedToWindow && v.width > 0 && v.height > 0) {
                                initBlur(v)
                            }
                        }
                    } else {
                        initBlur(v)
                    }
                }
            }
        }
        setTag(R.id.tag_blur_layout_listener, listener)
        addOnLayoutChangeListener(listener)
    }
}

fun setBlurAutoUpdateSafe(view: View?, enabled: Boolean) {
    if (view is EightBitBlurView) {
        try {
            val effectiveEnabled = if (enabled) {
                val ctx = view.context
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val isLowRam = am?.isLowRamDevice == true
                !isLowRam && getBlurIntensity(ctx) > 0
            } else {
                false
            }
            view.setBlurAutoUpdate(effectiveEnabled)
        } catch (_: Throwable) {}
    }
}

fun Modifier.blurView(
    blurRadius: Dp = 24.dp,
    tint: Color = Color.Unspecified
): Modifier = composed {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val isLowRam = activityManager?.isLowRamDevice == true
    val actualTint = when {
        tint != Color.Unspecified -> tint
        isLowRam -> Color(getLowRamBlurFallbackColor(context))
        else -> Color(getDefaultBlurOverlayColor(context))
    }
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

fun resolveSafeFrameClearDrawable(context: Context, drawable: Drawable?): Drawable {
    if (drawable != null) {
        if (drawable is ColorDrawable) {
            if (android.graphics.Color.alpha(drawable.color) >= 255) {
                return drawable
            }
        } else {
            return drawable
        }
    }
    return ContextCompat.getDrawable(context, R.color.prime_base)
        ?: ColorDrawable(android.graphics.Color.parseColor("#0B0F17"))
}

@JvmOverloads
fun createSafeBlurAlgorithm(
    context: Context,
    rootView: ViewGroup? = null,
    blurView: View? = null
): BlurAlgorithm {
    val base: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        SafeRenderEffectBlur()
    } else {
        SafeRenderScriptBlur(context)
    }
    return if (rootView != null && blurView != null) {
        TextureAwareBlurAlgorithm(base, rootView, blurView)
    } else {
        base
    }
}

private object SharedTextureSnapshotCache {
    private const val MAX_CAPTURE_DIM = 160
    private const val MIN_CAPTURE_INTERVAL_MS = 45L

    private class CachedFrame(
        var bitmap: Bitmap,
        var lastCaptureMs: Long,
        var lastSurfaceTimestamp: Long,
        val lastTransform: Matrix = Matrix()
    )

    private val cache = WeakHashMap<TextureView, CachedFrame>()
    private val tmpMatrix = Matrix()

    fun getSnapshot(tv: TextureView): Bitmap? {
        if (Looper.myLooper() != Looper.getMainLooper()) return null
        if (!tv.isAvailable || !tv.isAttachedToWindow || tv.width <= 0 || tv.height <= 0) return null
        if (tv is TextureVideoView && !tv.hasRenderedFrame()) return null
        if (tv is VideoPreviewGLView && !tv.hasRenderedFrame()) return null

        val surfaceTex = tv.surfaceTexture ?: return null
        val surfaceTs = try { surfaceTex.timestamp } catch (_: Throwable) { 0L }
        tv.getTransform(tmpMatrix)

        val maxSide = maxOf(tv.width, tv.height).coerceAtLeast(1)
        val scale = minOf(1f, MAX_CAPTURE_DIM.toFloat() / maxSide)
        val targetW = (tv.width * scale).toInt().coerceIn(16, MAX_CAPTURE_DIM)
        val targetH = (tv.height * scale).toInt().coerceIn(16, MAX_CAPTURE_DIM)

        val now = SystemClock.uptimeMillis()
        val existing = cache[tv]
        if (existing != null && !existing.bitmap.isRecycled &&
            existing.bitmap.width == targetW && existing.bitmap.height == targetH
        ) {
            if (surfaceTs != 0L && surfaceTs == existing.lastSurfaceTimestamp && tmpMatrix == existing.lastTransform) {
                return existing.bitmap
            }
            if (now - existing.lastCaptureMs < MIN_CAPTURE_INTERVAL_MS) {
                return existing.bitmap
            }
            return try {
                tv.getBitmap(existing.bitmap)
                existing.lastCaptureMs = now
                existing.lastSurfaceTimestamp = surfaceTs
                existing.lastTransform.set(tmpMatrix)
                existing.bitmap
            } catch (_: Throwable) {
                existing.bitmap
            }
        }

        if (cache.size > 10) {
            val it = cache.entries.iterator()
            while (it.hasNext()) {
                val e = it.next()
                val k = e.key
                if (k == null || !k.isAttachedToWindow || !k.isAvailable) {
                    try {
                        if (!e.value.bitmap.isRecycled) e.value.bitmap.recycle()
                    } catch (_: Throwable) {}
                    it.remove()
                }
            }
        }

        return try {
            val fresh = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            tv.getBitmap(fresh)
            val entry = CachedFrame(fresh, now, surfaceTs, Matrix(tmpMatrix))
            cache[tv] = entry
            fresh
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * Wraps a BlurAlgorithm so active TextureViews (TextureVideoView, VideoPreviewGLView,
 * ExoPlayer PlayerView, CameraX PreviewView) behind the BlurView are composited into
 * BlurView's downscaled offscreen bitmap before blurring.
 */
private class TextureAwareBlurAlgorithm(
    private val delegate: BlurAlgorithm,
    rootView: ViewGroup,
    blurView: View
) : BlurAlgorithm {

    private val rootRef = WeakReference(rootView)
    private val blurRef = WeakReference(blurView)

    private val blurAncestors = HashSet<View>(16)
    private val locTmp = IntArray(2)
    private val visRectTmp = Rect()
    private val clipRectF = RectF()
    private val dstRectF = RectF()
    private val clipPathTmp = Path()
    private val scaleOutTmp = FloatArray(2)
    private val drawPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    override fun blur(bitmap: Bitmap, blurRadius: Float): Bitmap {
        if (Looper.myLooper() == Looper.getMainLooper() && bitmap.isMutable && !bitmap.isRecycled) {
            val root = rootRef.get()
            val bv = blurRef.get()
            if (root != null && bv != null &&
                bv.isAttachedToWindow && bv.isShown &&
                bv.width > 0 && bv.height > 0 &&
                bitmap.width > 0 && bitmap.height > 0
            ) {
                compositeBehindTextureViews(root, bv, bitmap)
            }
        }
        return delegate.blur(bitmap, blurRadius)
    }

    private object RootTextureScanCache {
        private const val CACHE_WINDOW_MS = 24L
        private class Entry(var lastScanMs: Long, val textures: ArrayList<TextureView> = ArrayList(4))
        private val map = WeakHashMap<ViewGroup, Entry>()

        fun getTextures(root: ViewGroup): List<TextureView> {
            val now = SystemClock.uptimeMillis()
            val entry = map.getOrPut(root) { Entry(0L) }
            if (now - entry.lastScanMs < CACHE_WINDOW_MS) {
                return entry.textures
            }
            entry.lastScanMs = now
            entry.textures.clear()
            collectVisibleTextureViews(root, entry.textures)
            return entry.textures
        }

        private fun collectVisibleTextureViews(node: View, out: MutableList<TextureView>) {
            if (node.visibility != View.VISIBLE || node.alpha <= 0.02f) return
            if (node is TextureView) {
                if (node.isAvailable && node.isAttachedToWindow && node.width > 0 && node.height > 0) {
                    out.add(node)
                }
                return
            }
            if (node is ViewGroup) {
                val count = node.childCount
                for (i in 0 until count) {
                    collectVisibleTextureViews(node.getChildAt(i), out)
                }
            }
        }
    }

    private fun compositeBehindTextureViews(root: ViewGroup, bv: View, bitmap: Bitmap) {
        val textures = RootTextureScanCache.getTextures(root)
        if (textures.isEmpty()) return

        bv.getLocationOnScreen(locTmp)
        computeCumulativeScale(bv, root, scaleOutTmp)
        val bvLeft = locTmp[0].toFloat()
        val bvTop = locTmp[1].toFloat()
        val bvScaledW = (bv.width * scaleOutTmp[0]).coerceAtLeast(1f)
        val bvScaledH = (bv.height * scaleOutTmp[1]).coerceAtLeast(1f)
        val bvRight = bvLeft + bvScaledW
        val bvBottom = bvTop + bvScaledH

        blurAncestors.clear()
        var bvIsInsideRoot = false
        var cur: View? = bv
        while (cur != null) {
            blurAncestors.add(cur)
            if (cur === root) {
                bvIsInsideRoot = true
                break
            }
            cur = cur.parent as? View
        }

        var canvas: Canvas? = null
        val bmScaleX = bitmap.width.toFloat() / bvScaledW
        val bmScaleY = bitmap.height.toFloat() / bvScaledH

        for (i in 0 until textures.size) {
            val tv = textures[i]
            if (tv === bv) continue
            if (bvIsInsideRoot && !isTextureBehindBlurView(tv, root, bv, blurAncestors)) continue
            if (!tv.getGlobalVisibleRect(visRectTmp)) continue

            val interLeft = maxOf(visRectTmp.left.toFloat(), bvLeft)
            val interTop = maxOf(visRectTmp.top.toFloat(), bvTop)
            val interRight = minOf(visRectTmp.right.toFloat(), bvRight)
            val interBottom = minOf(visRectTmp.bottom.toFloat(), bvBottom)
            if (interLeft >= interRight || interTop >= interBottom) continue

            val snap = SharedTextureSnapshotCache.getSnapshot(tv) ?: continue

            tv.getLocationOnScreen(locTmp)
            computeCumulativeScale(tv, root, scaleOutTmp)
            val tvLeft = locTmp[0].toFloat()
            val tvTop = locTmp[1].toFloat()
            val tvRight = tvLeft + tv.width * scaleOutTmp[0]
            val tvBottom = tvTop + tv.height * scaleOutTmp[1]
            if (tvRight <= tvLeft || tvBottom <= tvTop) continue

            val effectiveAlpha = computeCumulativeAlpha(tv, root)
            if (effectiveAlpha <= 0.01f) continue

            if (canvas == null) {
                canvas = Canvas(bitmap)
            }

            clipRectF.set(
                (interLeft - bvLeft) * bmScaleX,
                (interTop - bvTop) * bmScaleY,
                (interRight - bvLeft) * bmScaleX,
                (interBottom - bvTop) * bmScaleY
            )
            dstRectF.set(
                (tvLeft - bvLeft) * bmScaleX,
                (tvTop - bvTop) * bmScaleY,
                (tvRight - bvLeft) * bmScaleX,
                (tvBottom - bvTop) * bmScaleY
            )

            val saveCount = canvas.save()
            canvas.clipRect(clipRectF)
            applyTextureShapeClipIfPresent(tv, dstRectF, scaleOutTmp[0] * bmScaleX, canvas)
            drawPaint.alpha = (effectiveAlpha * 255f).toInt().coerceIn(0, 255)
            canvas.drawBitmap(snap, null, dstRectF, drawPaint)
            canvas.restoreToCount(saveCount)
        }
    }

    private fun isTextureBehindBlurView(
        tv: TextureView,
        root: ViewGroup,
        bv: View,
        bvAncestors: HashSet<View>
    ): Boolean {
        var childTv: View = tv
        var lca: ViewGroup? = null
        var p = tv.parent
        while (p is View) {
            if (p === bv) return false
            if (p in bvAncestors && p is ViewGroup) {
                lca = p
                break
            }
            if (p === root) break
            childTv = p
            p = p.parent
        }
        if (lca == null) return false

        var childBv: View = bv
        var bp = bv.parent
        while (bp is View && bp !== lca) {
            childBv = bp
            bp = bp.parent
        }
        if (childTv === childBv) return false

        val tvZ = childTv.z
        val bvZ = childBv.z
        if (tvZ < bvZ - 0.01f) return true
        if (tvZ > bvZ + 0.01f) return false
        return lca.indexOfChild(childTv) < lca.indexOfChild(childBv)
    }

    private fun computeCumulativeScale(view: View, stopAt: View, out: FloatArray) {
        var sx = 1f
        var sy = 1f
        var cur: View? = view
        while (cur != null) {
            sx *= cur.scaleX
            sy *= cur.scaleY
            if (cur === stopAt) break
            cur = cur.parent as? View
        }
        out[0] = if (sx > 0.01f) sx else 1f
        out[1] = if (sy > 0.01f) sy else 1f
    }

    private fun computeCumulativeAlpha(view: View, stopAt: View): Float {
        var alpha = 1f
        var cur: View? = view
        while (cur != null) {
            alpha *= cur.alpha
            if (cur === stopAt || alpha <= 0.01f) break
            cur = cur.parent as? View
        }
        return alpha.coerceIn(0f, 1f)
    }

    private fun applyTextureShapeClipIfPresent(
        tv: TextureView,
        dst: RectF,
        pxToBmScale: Float,
        canvas: Canvas
    ) {
        val parent = tv.parent as? View
        val shapeKey = (tv.getTag(R.id.tag_video_note_shape_key) as? String)
            ?: (parent?.getTag(R.id.tag_video_note_shape_key) as? String)
        if (shapeKey != null) {
            val tag = shapeKey.substringBefore(':')
            val path = VideoNoteShapeHelper.getShapePath(tag, dst.width(), dst.height(), 0f)
            if (path != null && !path.isEmpty) {
                clipPathTmp.rewind()
                clipPathTmp.addPath(path)
                clipPathTmp.offset(dst.left, dst.top)
                canvas.clipPath(clipPathTmp)
                return
            }
            val percent = VideoNoteShapeHelper.getCornerRadiusPercent(tag, 50)
            if (percent > 0) {
                val r = if (percent >= 50) {
                    minOf(dst.width(), dst.height()) * 0.5f
                } else {
                    minOf(dst.width(), dst.height()) * (percent / 100f)
                }
                clipPathTmp.rewind()
                clipPathTmp.addRoundRect(dst, r, r, Path.Direction.CW)
                canvas.clipPath(clipPathTmp)
                return
            }
        }

        val radiusPx = (tv.getTag(R.id.tag_clip_radius_key) as? Float)
            ?: (parent?.getTag(R.id.tag_clip_radius_key) as? Float)
        if (radiusPx != null && radiusPx > 0f) {
            val r = (radiusPx * pxToBmScale).coerceAtMost(minOf(dst.width(), dst.height()) * 0.5f)
            clipPathTmp.rewind()
            clipPathTmp.addRoundRect(dst, r, r, Path.Direction.CW)
            canvas.clipPath(clipPathTmp)
        }
    }

    override fun destroy() = delegate.destroy()

    override fun canModifyBitmap(): Boolean = delegate.canModifyBitmap()

    override fun getSupportedBitmapConfig(): Bitmap.Config = delegate.getSupportedBitmapConfig()

    override fun scaleFactor(): Float = delegate.scaleFactor()

    override fun render(canvas: Canvas, bitmap: Bitmap) = delegate.render(canvas, bitmap)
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
