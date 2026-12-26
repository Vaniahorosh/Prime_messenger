package com.messenger.prime

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import eightbitlab.com.blurview.BlurTarget
import eightbitlab.com.blurview.BlurView as EightBitBlurView

/**
 * Applies a Material 3 Expressive RoundedPolygon outline clip to a View.
 */
fun View.applyM3EShape(shape: RoundedPolygon) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        elevation = 0f
        outlineAmbientShadowColor = AndroidColor.TRANSPARENT
        outlineSpotShadowColor = AndroidColor.TRANSPARENT
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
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

                    val matrix = Matrix().apply {
                        postTranslate(-bounds.left, -bounds.top)
                        postScale(view.width.toFloat() / bounds.width(), view.height.toFloat() / bounds.height())
                    }
                    androidPath.transform(matrix)
                    cachedPath.rewind()
                    cachedPath.addPath(androidPath)
                }
                if (!cachedPath.isEmpty) {
                    outline.setPath(cachedPath)
                }
            }
        }
        invalidateOutline()
        doOnLayout { it.invalidateOutline() }
        post { invalidateOutline() }
    }
}

/**
 * Applies a dynamic path outline clip to a View on API 33+.
 */
fun View.applyM3EPathProvider(pathProvider: (width: Float, height: Float) -> Path) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        elevation = 0f
        outlineAmbientShadowColor = AndroidColor.TRANSPARENT
        outlineSpotShadowColor = AndroidColor.TRANSPARENT
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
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
                    if (!newPath.isEmpty) {
                        cachedPath.addPath(newPath)
                    }
                }
                if (!cachedPath.isEmpty) {
                    outline.setPath(cachedPath)
                }
            }
        }
        invalidateOutline()
        doOnLayout { it.invalidateOutline() }
        post { invalidateOutline() }
    }
}

const val PREF_BLUR_INTENSITY = "settings_blur_intensity"
const val DEFAULT_BLUR_INTENSITY = 100
private const val DEFAULT_BLUR_SCALE_FACTOR = 8f
private const val LIGHT_BLUR_SCALE_FACTOR = 8f
private const val DEFAULT_APPLY_NOISE = false
private const val FROSTED_NOISE_FACTOR = 0.0f

private fun resolveOptimalBlurScaleFactor(requested: Float): Float {
    return maxOf(requested, LIGHT_BLUR_SCALE_FACTOR)
}

@Suppress("UNUSED_PARAMETER")
private fun resolveOptimalNoise(requested: Boolean): Boolean {
    return false
}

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

private fun isDarkMode(context: Context): Boolean {
    return (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
}

@Volatile
private var cachedIsLowEndDevice: Boolean? = null

fun isLowEndDevice(context: Context): Boolean {
    cachedIsLowEndDevice?.let { return it }
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val isLowRam = am?.isLowRamDevice == true
    val lowMemClass = (am?.memoryClass ?: 256) <= 192
    val oldAndWeakCpu = Build.VERSION.SDK_INT < Build.VERSION_CODES.S && Runtime.getRuntime().availableProcessors() <= 4
    val result = isLowRam || lowMemClass || oldAndWeakCpu
    cachedIsLowEndDevice = result
    return result
}

private fun isLowRamDevice(context: Context): Boolean = isLowEndDevice(context)

/**
 * Calibrated translucent M3 frosted glass tint for light/dark themes.
 */
fun getBlurOverlayColorForLevel(context: Context, level: Int): Int {
    val t = level.coerceIn(0, 100) / 100f
    return if (isDarkMode(context)) {
        val alpha = (0x24 + (0x66 - 0x24) * t).toInt().coerceIn(0x24, 0x66)
        AndroidColor.argb(alpha, 0x14, 0x1E, 0x30)
    } else {
        val alpha = (0x38 + (0x85 - 0x38) * t).toInt().coerceIn(0x38, 0x85)
        AndroidColor.argb(alpha, 0xF8, 0xFA, 0xFC)
    }
}

fun getDefaultBlurOverlayColor(context: Context): Int {
    return getBlurOverlayColorForLevel(context, getBlurIntensity(context))
}

fun getLowRamBlurFallbackColor(context: Context): Int {
    return if (isDarkMode(context)) {
        AndroidColor.parseColor("#E01E293B")
    } else {
        AndroidColor.parseColor("#F0F8FAFC")
    }
}

fun getFrostedGlassBorderColor(darkTheme: Boolean): Color {
    return if (darkTheme) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.10f)
}

@JvmOverloads
fun resolveGlassBlurRadius(requestedRadius: Float, level: Int = DEFAULT_BLUR_INTENSITY): Float {
    if (requestedRadius <= 0f) return 0f
    val clampedLevel = level.coerceIn(0, 100)
    if (clampedLevel <= 0) return 0f
    val maxRadius = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (requestedRadius * 1.25f).coerceIn(20f, 32f)
    } else {
        (requestedRadius * 1.15f).coerceIn(18f, 25f)
    }
    val minRadius = 2f
    val t = clampedLevel / 100f
    return minRadius + (maxRadius - minRadius) * t
}

fun resolveGlassBlurRadius(context: Context, requestedRadius: Float): Float {
    return resolveGlassBlurRadius(requestedRadius, getBlurIntensity(context))
}

fun syncGlassBackgroundForBlur(view: View) {
    val bg = view.background ?: return
    when (bg) {
        is GradientDrawable -> {
            if (isLowRamDevice(view.context)) {
                val mutated = bg.mutate() as GradientDrawable
                mutated.setColor(getLowRamBlurFallbackColor(view.context))
                view.background = mutated
            } else {
                val fillAlpha = bg.color?.defaultColor?.let { AndroidColor.alpha(it) } ?: 255
                if (fillAlpha > 0) {
                    val mutated = bg.mutate() as GradientDrawable
                    mutated.setColor(AndroidColor.TRANSPARENT)
                    view.background = mutated
                }
            }
        }
        is ColorDrawable -> {
            if (isLowRamDevice(view.context)) {
                view.setBackgroundColor(getLowRamBlurFallbackColor(view.context))
            } else if (AndroidColor.alpha(bg.color) > 0) {
                view.setBackgroundColor(AndroidColor.TRANSPARENT)
            }
        }
    }
}

private fun applyPureGlassBackground(view: View, tintColor: Int) {
    val bg = view.background
    if (bg is GradientDrawable) {
        val mutated = bg.mutate() as GradientDrawable
        mutated.setColor(tintColor)
        view.background = mutated
    } else {
        view.setBackgroundColor(tintColor)
    }
}

private fun clearBackgroundFillForBlur(view: View) {
    val bg = view.background ?: return
    when (bg) {
        is GradientDrawable -> {
            val fillAlpha = bg.color?.defaultColor?.let { AndroidColor.alpha(it) } ?: 255
            if (fillAlpha > 0) {
                val mutated = bg.mutate() as GradientDrawable
                mutated.setColor(AndroidColor.TRANSPARENT)
                view.background = mutated
            }
        }
        is ColorDrawable -> {
            if (AndroidColor.alpha(bg.color) > 0) {
                view.setBackgroundColor(AndroidColor.TRANSPARENT)
            }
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
    val actualTintColor = customTintColor ?: getBlurOverlayColorForLevel(ctx, level)

    if (isLowRamDevice(ctx)) {
        blurView.setBlurEnabled(false)
        applyPureGlassBackground(blurView, customTintColor ?: getLowRamBlurFallbackColor(ctx))
        return
    }

    val clampedLevel = level.coerceIn(0, 100)
    if (clampedLevel <= 0) {
        blurView.setBlurAutoUpdate(false)
        blurView.setBlurEnabled(false)
        applyPureGlassBackground(blurView, actualTintColor)
        blurView.invalidate()
    } else {
        val effectiveRadius = resolveGlassBlurRadius(baseRadius, clampedLevel)
        clearBackgroundFillForBlur(blurView)
        try {
            blurView.setBlurEnabled(true)
            blurView.setBlurAutoUpdate(blurView.isVisible)
            blurView.setBlurRadius(effectiveRadius)
            blurView.setOverlayColor(actualTintColor)
            blurView.invalidate()
        } catch (_: Throwable) {}
    }
}

/**
 * Checks whether this view contains [target] as itself or any descendant.
 */
private fun View.containsView(target: View?): Boolean {
    if (target == null) return false
    var cur: View? = target
    while (cur != null) {
        if (cur === this) return true
        cur = cur.parent as? View
    }
    return false
}

/**
 * Returns true if this [BlurTarget] is not nested inside another [BlurTarget].
 * Prevents popups/dialogs from grabbing tiny sub-targets (such as avatarBlurTarget,
 * blurPreviewTarget, or languageHeroBlurTarget) instead of the screen/pane target.
 */
private fun BlurTarget.isTopLevelTarget(): Boolean {
    var p = parent
    while (p != null) {
        if (p is BlurTarget) return false
        p = p.parent
    }
    return true
}

/**
 * Finds the best BlurTarget inside [root] that does not contain [blurView].
 * Prefers R.id.blurTarget first, then top-level BlurTargets, and finally any BlurTarget.
 */
fun findBlurTarget(root: View?, blurView: View? = null): BlurTarget? {
    val rootGroup = root as? ViewGroup ?: return null
    val preferred = rootGroup.findViewById<View>(R.id.blurTarget)
    if (preferred is BlurTarget && !preferred.containsView(blurView)) {
        return preferred
    }
    var fallbackTarget: BlurTarget? = null
    val queue = ArrayDeque<View>()
    queue.add(rootGroup)
    while (queue.isNotEmpty()) {
        val current = queue.removeFirst()
        if (current is BlurTarget && !current.containsView(blurView)) {
            if (current.isTopLevelTarget()) {
                return current
            }
            if (fallbackTarget == null) {
                fallbackTarget = current
            }
        }
        if (current is ViewGroup) {
            for (i in 0 until current.childCount) {
                queue.add(current.getChildAt(i))
            }
        }
    }
    return fallbackTarget
}

/**
 * Resolves the best [BlurTarget] for a popup/menu anchored at [anchorView].
 * Prefers a top-level [BlurTarget] inside [anchorView]'s enclosing pane (tablet split-pane),
 * skipping tiny nested sub-targets, then [anchorView]'s own window root, and finally [fallbackRoot].
 */
@JvmOverloads
fun findBlurTargetForAnchor(
    anchorView: View?,
    blurView: View? = null,
    fallbackRoot: View? = null
): BlurTarget? {
    var cur: View? = anchorView
    while (cur != null) {
        if (cur is BlurTarget && !cur.containsView(blurView) && cur.isTopLevelTarget()) {
            return cur
        }
        val parent = cur.parent as? View
        if (parent is ViewGroup) {
            var firstSiblingTarget: BlurTarget? = null
            for (i in 0 until parent.childCount) {
                val sibling = parent.getChildAt(i)
                if (sibling is BlurTarget && !sibling.containsView(blurView) && sibling.isTopLevelTarget()) {
                    if (sibling.id == R.id.blurTarget) {
                        return sibling
                    }
                    if (firstSiblingTarget == null) {
                        firstSiblingTarget = sibling
                    }
                }
            }
            if (firstSiblingTarget != null) {
                return firstSiblingTarget
            }
        }
        cur = parent
    }
    anchorView?.rootView?.let { winRoot ->
        findBlurTarget(winRoot, blurView)?.let { return it }
    }
    return findBlurTarget(fallbackRoot, blurView)
}

/**
 * Modern BlurView 4.0.0 setup using an explicit BlurTarget:
 * - API 31+: native GPU RenderNodeBlurController (RenderEffect + blue noise)
 * - API 29-30: synchronous OpenGL blur pipeline (no deprecated RenderScript)
 * - API 26-28: automatic RenderScriptBlur fallback
 */
@JvmOverloads
fun EightBitBlurView.setupBlurTarget(
    blurTarget: BlurTarget,
    blurRadius: Float = 24f,
    tintColor: Int? = null,
    frameClearDrawable: Drawable? = null,
    scaleFactor: Float = DEFAULT_BLUR_SCALE_FACTOR,
    applyNoise: Boolean = DEFAULT_APPLY_NOISE,
    m3eShape: RoundedPolygon? = null,
    m3ePathProvider: ((width: Float, height: Float) -> Path)? = null
) {
    if (blurTarget.containsView(this)) {
        applyPureGlassBackground(this, tintColor ?: getLowRamBlurFallbackColor(context))
        setBlurEnabled(false)
        return
    }

    val isLowRam = isLowRamDevice(context)
    val initialLevel = getBlurIntensity(context)
    val setupSig = "${System.identityHashCode(blurTarget)}|$blurRadius|$initialLevel|$tintColor|$scaleFactor|$applyNoise|${m3eShape?.let { System.identityHashCode(it) } ?: 0}|${m3ePathProvider != null}"
    if (getTag(R.id.tag_blur_setup_sig) == setupSig && width > 0 && height > 0 && isAttachedToWindow) {
        setBlurAutoUpdateSafe(this, isVisible)
        return
    }

    applyBlurOutline(m3eShape, m3ePathProvider)

    if (isLowRam || blurRadius <= 0f) {
        setBlurAutoUpdateSafe(this, false)
        setBlurEnabled(false)
        applyPureGlassBackground(this, tintColor ?: getLowRamBlurFallbackColor(context))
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
                val safeClearDrawable = resolveSafeFrameClearDrawable(context, frameClearDrawable)
                val optimalScale = resolveOptimalBlurScaleFactor(scaleFactor)
                val optimalNoise = resolveOptimalNoise(applyNoise)
                setupWith(blurTarget, optimalScale, optimalNoise)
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
                    setBlurAutoUpdate(isVisible)
                    invalidate()
                }
                v.setTag(R.id.tag_blur_setup_sig, setupSig)
            } catch (_: Throwable) {
                applyPureGlassBackground(v, currentTintColor)
            }
        }
    }

    scheduleBlurInit(initBlur)
}

/**
 * Sets up a fixed-intensity BlurView for system bars (status bar / navigation bar).
 * Intentionally ignores the user's blur-intensity preference in Settings so system bars
 * always remain cleanly blurred on both phones and tablets.
 */
@JvmOverloads
fun EightBitBlurView.setupSystemBarFixedBlur(
    blurTarget: BlurTarget,
    blurRadius: Float = 25f,
    tintColor: Int? = null,
    frameClearDrawable: Drawable? = null,
    scaleFactor: Float = 12f
) {
    if (blurTarget.containsView(this)) {
        applyPureGlassBackground(this, tintColor ?: getLowRamBlurFallbackColor(context))
        setBlurEnabled(false)
        return
    }

    val isDark = SettingsSupport.isDarkThemeActive(context)
    val resolvedTint = tintColor ?: if (isDark) {
        android.graphics.Color.argb(108, 16, 16, 20)
    } else {
        android.graphics.Color.argb(128, 246, 246, 249)
    }

    if (isLowRamDevice(context)) {
        applyPureGlassBackground(this, resolvedTint)
        setBlurEnabled(false)
        return
    }

    val setupSig = "sysbar_v2|${System.identityHashCode(blurTarget)}|$blurRadius|$resolvedTint|$scaleFactor"
    if (getTag(R.id.tag_blur_setup_sig) == setupSig && width > 0 && height > 0 && isAttachedToWindow) {
        setBlurAutoUpdateSafe(this, isVisible)
        return
    }

    syncGlassBackgroundForBlur(this)
    val initBlur: (View) -> Unit = { v ->
        if (v.width > 0 && v.height > 0 && v.isAttachedToWindow) {
            try {
                val safeClearDrawable = resolveSafeFrameClearDrawable(context, frameClearDrawable)
                val optimalScale = maxOf(scaleFactor, 12f)
                setupWith(blurTarget, optimalScale, DEFAULT_APPLY_NOISE)
                    .setBlurRadius(blurRadius.coerceIn(1f, 25f))
                    .setOverlayColor(resolvedTint)
                    .setBlurAutoUpdate(isVisible)
                    .setFrameClearDrawable(safeClearDrawable)
                syncGlassBackgroundForBlur(v)
                setBlurEnabled(true)
                setBlurAutoUpdate(isVisible)
                invalidate()
                v.setTag(R.id.tag_blur_setup_sig, setupSig)
            } catch (_: Throwable) {
                applyPureGlassBackground(v, resolvedTint)
            }
        }
    }

    scheduleBlurInit(initBlur)
}

/**
 * Compatibility entry point that resolves the nearest BlurTarget inside [rootView]
 * (or the host Activity's decorView) and initializes BlurView 4.0.0.
 * If no BlurTarget exists yet for a view tree, applies calibrated translucent frosted glass fallback.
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
    val target = findBlurTarget(rootView, this)
        ?: findActivity(context)?.window?.decorView?.let { findBlurTarget(it, this) }
    if (target != null) {
        setupBlurTarget(
            blurTarget = target,
            blurRadius = blurRadius,
            tintColor = tintColor,
            frameClearDrawable = frameClearDrawable,
            scaleFactor = DEFAULT_BLUR_SCALE_FACTOR,
            applyNoise = DEFAULT_APPLY_NOISE,
            m3eShape = m3eShape,
            m3ePathProvider = m3ePathProvider
        )
    } else {
        applyBlurOutline(m3eShape, m3ePathProvider)
        setBlurEnabled(false)
        applyPureGlassBackground(this, tintColor ?: getLowRamBlurFallbackColor(context))
    }
}

private fun EightBitBlurView.applyBlurOutline(
    m3eShape: RoundedPolygon?,
    m3ePathProvider: ((width: Float, height: Float) -> Path)?
) {
    if (m3eShape != null || m3ePathProvider != null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            elevation = 0f
            outlineAmbientShadowColor = AndroidColor.TRANSPARENT
            outlineSpotShadowColor = AndroidColor.TRANSPARENT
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
                            val matrix = Matrix().apply {
                                postTranslate(-bounds.left, -bounds.top)
                                postScale(view.width.toFloat() / bounds.width(), view.height.toFloat() / bounds.height())
                            }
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
                    outline.setRect(0, 0, view.width, view.height)
                }
            }
        }
    } else {
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
    }
}

private fun View.scheduleBlurInit(initBlur: (View) -> Unit) {
    (getTag(R.id.tag_blur_layout_listener) as? View.OnLayoutChangeListener)?.let { oldListener ->
        removeOnLayoutChangeListener(oldListener)
        setTag(R.id.tag_blur_layout_listener, null)
    }

    if (width > 0 && height > 0 && isAttachedToWindow) {
        initBlur(this)
    } else {
        val listener = object : View.OnLayoutChangeListener {
            override fun onLayoutChange(
                v: View?, left: Int, top: Int, right: Int, bottom: Int,
                oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int
            ) {
                if (v != null && v.width > 0 && v.height > 0 && v.isAttachedToWindow) {
                    v.removeOnLayoutChangeListener(this)
                    v.setTag(R.id.tag_blur_layout_listener, null)
                    initBlur(v)
                }
            }
        }
        setTag(R.id.tag_blur_layout_listener, listener)
        addOnLayoutChangeListener(listener)
    }

    if (getTag(R.id.tag_blur_attach_listener) == null) {
        val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                if (v.width > 0 && v.height > 0) {
                    setBlurAutoUpdateSafe(v, v.isVisible)
                    v.invalidate()
                }
            }

            override fun onViewDetachedFromWindow(v: View) {
                setBlurAutoUpdateSafe(v, false)
            }
        }
        setTag(R.id.tag_blur_attach_listener, attachListener)
        addOnAttachStateChangeListener(attachListener)
    }
}

fun setBlurAutoUpdateSafe(view: View?, enabled: Boolean) {
    if (view is EightBitBlurView) {
        try {
            val effectiveEnabled = if (enabled) {
                val ctx = view.context
                !isLowRamDevice(ctx) && getBlurIntensity(ctx) > 0
            } else {
                false
            }
            view.setBlurAutoUpdate(effectiveEnabled)
        } catch (_: Throwable) {}
    }
}

/**
 * Modern Compose frosted glass modifier powered by Haze 2.3.0:
 * - True backdrop blur (RenderEffect on API 31+, fallback on older APIs)
 * - Subtle procedural anti-banding noise
 * - ColorMatrix saturation boost (1.28x) so colors behind glass stay crisp & vibrant
 * - Calibrated M3 translucent tint + subtle hairline border
 */
fun Modifier.primeFrostedGlass(
    hazeState: HazeState?,
    blurRadius: Dp = 24.dp,
    tint: Color = Color.Unspecified,
    shape: Shape = RectangleShape,
    showBorder: Boolean = true
): Modifier = composed {
    val context = LocalContext.current
    val darkTheme = isSystemInDarkTheme()
    val blurLevel = remember(context) { getBlurIntensity(context) }
    val lowRam = remember(context) { isLowRamDevice(context) }
    val resolvedTint = when {
        tint != Color.Unspecified -> tint
        lowRam -> Color(getLowRamBlurFallbackColor(context))
        else -> Color(getBlurOverlayColorForLevel(context, blurLevel))
    }
    val borderMod = if (showBorder) {
        Modifier.border(BorderStroke(0.75.dp, getFrostedGlassBorderColor(darkTheme)), shape)
    } else {
        Modifier
    }

    if (hazeState != null && !lowRam && blurLevel > 0) {
        val effectiveRadius = resolveGlassBlurRadius(blurRadius.value, blurLevel).dp
        val effectiveNoise = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) FROSTED_NOISE_FACTOR else 0f
        val blurStyle = remember(effectiveRadius, resolvedTint, effectiveNoise) {
            HazeStyle(
                backgroundColor = resolvedTint,
                tint = HazeTint(resolvedTint, BlendMode.SrcOver),
                blurRadius = effectiveRadius,
                noiseFactor = effectiveNoise,
                fallbackTint = HazeTint(resolvedTint.copy(alpha = 0.90f), BlendMode.SrcOver)
            )
        }
        this
            .clip(shape)
            .hazeEffect(
                state = hazeState,
                style = blurStyle
            )
            .then(borderMod)
    } else {
        this
            .clip(shape)
            .background(resolvedTint, shape)
            .then(borderMod)
    }
}

/**
 * Lightweight M3E + Haze frosted modifier intended for floating chat bars and headers.
 * Uses Haze when available on capable hardware, and falls back to a calm translucent
 * surface with a subtle hairline border on low-RAM devices or when blur is disabled.
 */
fun Modifier.primeM3EHazeBar(
    hazeState: HazeState?,
    shape: Shape,
    blurRadius: Dp = 20.dp,
    tint: Color = Color.Unspecified
): Modifier = primeFrostedGlass(
    hazeState = hazeState,
    blurRadius = blurRadius,
    tint = tint,
    shape = shape,
    showBorder = true
)

/**
 * Unified Compose frosted glass container:
 * - When a [LocalPrimeHazeState] is available (pure Compose screens), uses native Haze 2.3.0.
 * - Otherwise, binds BlurView 4.0.0 directly to the host Activity's BlurTarget.
 */
@Composable
fun BlurView(
    modifier: Modifier = Modifier,
    blurRadius: Dp = 24.dp,
    tint: Color = Color.Unspecified,
    shape: Shape = RectangleShape,
    content: (@Composable () -> Unit)? = null
) {
    val hazeState = LocalPrimeHazeState.current
    if (hazeState != null) {
        Box(
            modifier = modifier.primeFrostedGlass(
                hazeState = hazeState,
                blurRadius = blurRadius,
                tint = tint,
                shape = shape
            ),
            contentAlignment = Alignment.Center
        ) {
            if (content != null) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    content()
                }
            }
        }
        return
    }

    val context = LocalContext.current
    val darkTheme = isSystemInDarkTheme()
    val blurLevel = remember(context) { getBlurIntensity(context) }
    val isLowRam = remember(context) { isLowRamDevice(context) }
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

    Box(
        modifier = modifier
            .clip(shape)
            .border(BorderStroke(0.75.dp, getFrostedGlassBorderColor(darkTheme)), shape),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                EightBitBlurView(ctx).apply {
                    setBackgroundColor(latestOverlayColorInt)
                }
            },
            update = { blurView ->
                if (latestIsLowRam || latestBlurLevel <= 0) {
                    blurView.setBlurAutoUpdate(false)
                    blurView.setBlurEnabled(false)
                    blurView.setBackgroundColor(
                        if (latestIsLowRam) getLowRamBlurFallbackColor(blurView.context) else latestOverlayColorInt
                    )
                    return@AndroidView
                }
                val activity = findActivity(blurView.context)
                val target = activity?.window?.decorView?.let { findBlurTarget(it, blurView) }
                if (target != null) {
                    blurView.setupBlurTarget(
                        blurTarget = target,
                        blurRadius = latestSafeBlurRadius,
                        tintColor = latestOverlayColorInt,
                        frameClearDrawable = activity.window?.decorView?.background
                    )
                } else {
                    blurView.setBlurEnabled(false)
                    blurView.setBackgroundColor(latestOverlayColorInt)
                }
            },
            onRelease = { blurView ->
                setBlurAutoUpdateSafe(blurView, false)
            },
            modifier = Modifier.matchParentSize()
        )

        if (content != null) {
            Box(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

fun Modifier.blurView(
    blurRadius: Dp = 24.dp,
    tint: Color = Color.Unspecified
): Modifier = composed {
    primeFrostedGlass(
        hazeState = LocalPrimeHazeState.current,
        blurRadius = blurRadius,
        tint = tint
    )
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
            if (AndroidColor.alpha(drawable.color) >= 255) {
                return drawable
            }
        } else {
            return drawable
        }
    }
    return ContextCompat.getDrawable(context, R.color.prime_base)
        ?: ColorDrawable(AndroidColor.parseColor("#0F172A"))
}

fun findActivity(context: Context): Activity? {
    var ctx = context
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
