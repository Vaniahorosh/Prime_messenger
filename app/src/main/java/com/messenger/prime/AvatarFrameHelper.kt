package com.messenger.prime

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.signature.ObjectKey
import com.messenger.prime.shapes.M3EShapes
import java.util.Locale
import kotlin.math.hypot

object AvatarFrameHelper {

    const val PREFS_NAME = "PrimeLocalDB"
    const val PREF_AVATAR_FRAME_SHAPE = "settings_avatar_frame_shape"
    const val PREF_AVATAR_FRAME_ROTATION = "settings_avatar_frame_rotation"
    const val PREF_AVATAR_FRAME_ROTATION_SPEED = "settings_avatar_frame_rotation_speed"
    const val DEFAULT_FRAME_KEY = "default"
    const val ACTION_AVATAR_FRAME_CHANGED = "com.messenger.prime.AVATAR_FRAME_CHANGED"
    const val DEFAULT_ROTATION_DURATION_MS = 22000L
    const val MIN_ROTATION_SPEED_PERCENT = 50
    const val MAX_ROTATION_SPEED_PERCENT = 300
    const val DEFAULT_ROTATION_SPEED_PERCENT = 100
    const val ROTATION_SPEED_STEP = 25

    data class AvatarFrameOption(
        val key: String,
        @StringRes val nameRes: Int,
        val polygonProvider: (() -> RoundedPolygon)? = null
    )

    /**
     * Curated M3E shapes suitable as rotating avatar masks/frames:
     * - Default rounded square (static axis-aligned ExtraLarge squircle)
     * - Symmetric cookies, suns, soft bursts, 8-leaf clover, clamshell, gem, pentagon.
     * Excludes circles (rotation invisible), sharp spiky bursts/booms, triangles, and asymmetric/split paths.
     */
    val AVAILABLE_FRAMES: List<AvatarFrameOption> = listOf(
        AvatarFrameOption(DEFAULT_FRAME_KEY, R.string.settings_account_frame_default_name, null),
        AvatarFrameOption("cookie6Sided", R.string.shape_cookie6) { M3EShapes.cookie6Sided },
        AvatarFrameOption("cookie7Sided", R.string.shape_cookie7) { M3EShapes.cookie7Sided },
        AvatarFrameOption("cookie9Sided", R.string.shape_cookie9) { M3EShapes.cookie9Sided },
        AvatarFrameOption("cookie12Sided", R.string.shape_cookie12) { M3EShapes.cookie12Sided },
        AvatarFrameOption("cookie4Sided", R.string.shape_cookie4) { M3EShapes.cookie4Sided },
        AvatarFrameOption("puffy", R.string.shape_puffy) { M3EShapes.puffy },
        AvatarFrameOption("sunny", R.string.shape_sunny) { M3EShapes.sunny },
        AvatarFrameOption("verySunny", R.string.shape_very_sunny) { M3EShapes.verySunny },
        AvatarFrameOption("softBurst", R.string.shape_soft_burst) { M3EShapes.softBurst },
        AvatarFrameOption("clover8Leaf", R.string.shape_clover8) { M3EShapes.clover8Leaf },
        AvatarFrameOption("clamshell", R.string.shape_clamshell) { M3EShapes.clamshell },
        AvatarFrameOption("gem", R.string.shape_gem) { M3EShapes.gem },
        AvatarFrameOption("pentagon", R.string.shape_pentagon) { M3EShapes.pentagon }
    )

    @JvmStatic
    fun resolveOption(key: String?): AvatarFrameOption {
        val clean = key?.trim().orEmpty()
        return AVAILABLE_FRAMES.firstOrNull { it.key == clean } ?: AVAILABLE_FRAMES.first()
    }

    @JvmStatic
    fun getSavedFrameKey(context: Context): String {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentUser = sp.getString("current_user", "").orEmpty().trim()
        val raw = if (currentUser.isNotEmpty()) {
            sp.getString("${currentUser}_avatar_frame", null)
                ?: sp.getString(PREF_AVATAR_FRAME_SHAPE, DEFAULT_FRAME_KEY)
        } else {
            sp.getString(PREF_AVATAR_FRAME_SHAPE, DEFAULT_FRAME_KEY)
        }
        return resolveOption(raw).key
    }

    @JvmStatic
    fun isDefaultFrame(context: Context): Boolean {
        return getSavedFrameKey(context) == DEFAULT_FRAME_KEY
    }

    @JvmStatic
    fun setSavedFrameKey(context: Context, key: String) {
        val resolved = resolveOption(key).key
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentUser = sp.getString("current_user", "").orEmpty().trim()
        sp.edit().apply {
            putString(PREF_AVATAR_FRAME_SHAPE, resolved)
            if (currentUser.isNotEmpty()) {
                putString("${currentUser}_avatar_frame", resolved)
            }
            apply()
        }
        context.sendBroadcast(Intent(ACTION_AVATAR_FRAME_CHANGED).setPackage(context.packageName))
    }

    @JvmStatic
    fun isFrameRotationEnabled(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return sp.getBoolean(PREF_AVATAR_FRAME_ROTATION, true)
    }

    @JvmStatic
    fun setFrameRotationEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREF_AVATAR_FRAME_ROTATION, enabled)
            .apply()
        context.sendBroadcast(Intent(ACTION_AVATAR_FRAME_CHANGED).setPackage(context.packageName))
    }

    @JvmStatic
    fun normalizeRotationSpeedPercent(speedPercent: Int): Int {
        val clamped = speedPercent.coerceIn(MIN_ROTATION_SPEED_PERCENT, MAX_ROTATION_SPEED_PERCENT)
        val offset = clamped - MIN_ROTATION_SPEED_PERCENT
        val snappedSteps = (offset + ROTATION_SPEED_STEP / 2) / ROTATION_SPEED_STEP
        return (MIN_ROTATION_SPEED_PERCENT + snappedSteps * ROTATION_SPEED_STEP)
            .coerceIn(MIN_ROTATION_SPEED_PERCENT, MAX_ROTATION_SPEED_PERCENT)
    }

    @JvmStatic
    fun getFrameRotationSpeedPercent(context: Context): Int {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = sp.getInt(PREF_AVATAR_FRAME_ROTATION_SPEED, DEFAULT_ROTATION_SPEED_PERCENT)
        return normalizeRotationSpeedPercent(raw)
    }

    @JvmStatic
    @JvmOverloads
    fun setFrameRotationSpeedPercent(
        context: Context,
        speedPercent: Int,
        notify: Boolean = true
    ) {
        val normalized = normalizeRotationSpeedPercent(speedPercent)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(PREF_AVATAR_FRAME_ROTATION_SPEED, normalized)
            .apply()
        if (notify) {
            context.sendBroadcast(Intent(ACTION_AVATAR_FRAME_CHANGED).setPackage(context.packageName))
        }
    }

    @JvmStatic
    fun computeRotationDurationMs(speedPercent: Int): Long {
        val normalized = normalizeRotationSpeedPercent(speedPercent)
        return (DEFAULT_ROTATION_DURATION_MS * 100L / normalized).coerceIn(4000L, 60000L)
    }

    @JvmStatic
    fun getFrameRotationDurationMs(context: Context): Long {
        return computeRotationDurationMs(getFrameRotationSpeedPercent(context))
    }

    @JvmStatic
    fun formatRotationSpeedLabel(speedPercent: Int): String {
        val normalized = normalizeRotationSpeedPercent(speedPercent)
        val whole = normalized / 100
        val rem = normalized % 100
        return when {
            rem == 0 -> "$whole.0"
            rem % 10 == 0 -> "$whole.${rem / 10}"
            else -> "$whole.${rem.toString().padStart(2, '0')}"
        }
    }

    @JvmStatic
    @JvmOverloads
    fun shouldAnimateFrame(
        context: Context,
        frameKey: String = getSavedFrameKey(context)
    ): Boolean {
        return resolveOption(frameKey).key != DEFAULT_FRAME_KEY &&
            isFrameRotationEnabled(context) &&
            !PrimeTransitions.areAnimationsDisabled(context)
    }

    @JvmStatic
    fun getDisplayName(context: Context, key: String?): String {
        return context.getString(resolveOption(key).nameRes)
    }

    @JvmStatic
    @JvmOverloads
    @Suppress("UNUSED_PARAMETER")
    fun bindFrameLayout(
        frameLayout: AvatarFrameLayout,
        context: Context,
        frameKey: String = getSavedFrameKey(context),
        accentColor: Int = ColorAccentManager.getCurrentAccentColor(context),
        strokeWidthDp: Float = 0f
    ) {
        frameLayout.tag = "do_not_tint"
        frameLayout.setPassthrough(false)
        val resolvedKey = resolveOption(frameKey).key
        val fillColor = ContextCompat.getColor(context, R.color.prime_surface)
        frameLayout.setFrameStyle(
            frameKey = resolvedKey,
            strokeColor = Color.TRANSPARENT,
            strokeWidthPx = 0f,
            fillColor = fillColor
        )
    }

    @JvmStatic
    @JvmOverloads
    fun applyPeerAvatarFrame(
        frameLayout: AvatarFrameLayout,
        context: Context,
        frameKey: String,
        strokeWidthDp: Float = 0f
    ) {
        val resolvedKey = resolveOption(frameKey).key
        if (resolvedKey == DEFAULT_FRAME_KEY) {
            stopFrameRotation(frameLayout, resetAngle = true)
            frameLayout.setPassthrough(true)
        } else {
            frameLayout.setPassthrough(false)
            bindFrameLayout(
                frameLayout = frameLayout,
                context = context,
                frameKey = resolvedKey,
                strokeWidthDp = strokeWidthDp
            )
            syncFrameRotation(
                frameView = frameLayout,
                context = context,
                frameKey = resolvedKey
            )
        }
    }

    @JvmStatic
    @JvmOverloads
    fun syncFrameRotation(
        frameView: View,
        context: Context,
        durationMs: Long = getFrameRotationDurationMs(context),
        frameKey: String = getSavedFrameKey(context)
    ) {
        val existing = frameView.getTag(R.id.tag_avatar_frame_animator) as? ObjectAnimator
        if (!shouldAnimateFrame(context, frameKey)) {
            existing?.cancel()
            frameView.setTag(R.id.tag_avatar_frame_animator, null)
            if (frameView is AvatarFrameLayout) {
                frameView.rotation = 0f
                frameView.frameRotation = 0f
            } else {
                frameView.rotation = 0f
            }
            return
        }

        if (existing != null && existing.isRunning && existing.duration == durationMs) {
            return
        }

        existing?.cancel()
        val animator = if (frameView is AvatarFrameLayout) {
            frameView.rotation = 0f
            val startAngle = ((frameView.frameRotation % 360f) + 360f) % 360f
            ObjectAnimator.ofFloat(
                frameView,
                AvatarFrameLayout.FRAME_ROTATION,
                startAngle,
                startAngle + 360f
            )
        } else {
            val startAngle = ((frameView.rotation % 360f) + 360f) % 360f
            ObjectAnimator.ofFloat(frameView, View.ROTATION, startAngle, startAngle + 360f)
        }.apply {
            duration = durationMs
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = LinearInterpolator()
            start()
        }
        frameView.setTag(R.id.tag_avatar_frame_animator, animator)
    }

    @JvmStatic
    @JvmOverloads
    fun stopFrameRotation(frameView: View, resetAngle: Boolean = false) {
        val existing = frameView.getTag(R.id.tag_avatar_frame_animator) as? ObjectAnimator
        existing?.cancel()
        frameView.setTag(R.id.tag_avatar_frame_animator, null)
        if (resetAngle) {
            if (frameView is AvatarFrameLayout) {
                frameView.frameRotation = 0f
            } else {
                frameView.rotation = 0f
            }
        }
    }

    /**
     * Loads an avatar or fallback letter square full-bleed (CenterCrop only, no CircleCrop/RoundedCorners)
     * so that the enclosing AvatarFrameLayout clips the image cleanly to the M3E shape.
     */
    @JvmStatic
    fun loadFullBleedAvatar(
        context: Context,
        avatarSource: String?,
        imageView: ImageView,
        fallbackName: String,
        sizePx: Int
    ) {
        val activity = when (context) {
            is Activity -> context
            is ContextWrapper -> context.baseContext as? Activity
            else -> null
        }
        if (activity != null && (activity.isFinishing || activity.isDestroyed)) return

        if (imageView is com.google.android.material.imageview.ShapeableImageView) {
            imageView.shapeAppearanceModel = imageView.shapeAppearanceModel.toBuilder()
                .setAllCornerSizes(0f)
                .build()
        }

        val safeName = fallbackName.ifBlank { "Prime" }
        val safeSize = sizePx.coerceAtLeast(64)
        val letterKey = "FULLBLEED_LETTER_${safeName}_$safeSize"

        if (avatarSource.isNullOrBlank()) {
            val existingKey = imageView.getTag(R.id.tag_avatar_load_key) as? String
            if (existingKey == letterKey && imageView.drawable != null) {
                return
            }
            val fallbackDrawable = createLetterAvatarDrawable(context, safeName, 0f, safeSize)
            imageView.setTag(R.id.tag_avatar_load_key, letterKey)
            imageView.setImageDrawable(fallbackDrawable)
            return
        }

        val fallbackDrawable = createLetterAvatarDrawable(context, safeName, 0f, safeSize)
        val (model, file) = parseAvatarModelAndFile(avatarSource)
        val canLoad = model != null && (file == null || AvatarManager.checkFileExistsCached(file))
        if (!canLoad) {
            val existingKey = imageView.getTag(R.id.tag_avatar_load_key) as? String
            if (existingKey == letterKey && imageView.drawable != null) {
                return
            }
            imageView.setTag(R.id.tag_avatar_load_key, letterKey)
            imageView.setImageDrawable(fallbackDrawable)
            return
        }

        val stamp = if (file != null && AvatarManager.checkFileExistsCached(file)) {
            "${file.absolutePath}_${file.lastModified()}"
        } else {
            avatarSource
        }
        val renderKey = "FULLBLEED|$stamp|$safeSize"
        val existingKey = imageView.getTag(R.id.tag_avatar_load_key) as? String
        if (existingKey == renderKey && imageView.drawable != null) {
            return
        }
        imageView.setTag(R.id.tag_avatar_load_key, renderKey)

        val isGif = avatarSource.lowercase(Locale.US).contains(".gif")
        val signatureKey = ObjectKey(stamp)
        val placeholder = imageView.drawable ?: fallbackDrawable

        try {
            if (isGif) {
                Glide.with(context)
                    .asGif()
                    .load(model)
                    .centerCrop()
                    .signature(signatureKey)
                    .placeholder(placeholder)
                    .error(fallbackDrawable)
                    .dontAnimate()
                    .into(imageView)
            } else {
                Glide.with(context)
                    .load(model)
                    .transform(CenterCrop())
                    .signature(signatureKey)
                    .placeholder(placeholder)
                    .error(fallbackDrawable)
                    .dontAnimate()
                    .into(imageView)
            }
        } catch (_: Exception) {
            imageView.setImageDrawable(fallbackDrawable)
        }
    }

    internal fun buildNormalizedPath(
        outPath: Path,
        frameKey: String,
        cx: Float,
        cy: Float,
        minSide: Float,
        strokeW: Float
    ) {
        outPath.rewind()
        val option = resolveOption(frameKey)
        val polygonProvider = option.polygonProvider

        if (polygonProvider == null) {
            // Static axis-aligned ExtraLarge rounded square filling the container cleanly
            val halfSide = ((minSide / 2f) - strokeW).coerceAtLeast(1f)
            val corner = (halfSide * 2f) * (28f / 208f)
            outPath.addRoundRect(
                RectF(cx - halfSide, cy - halfSide, cx + halfSide, cy + halfSide),
                corner,
                corner,
                Path.Direction.CW
            )
            return
        }

        val targetMaxRadius = ((minSide / 2f) - strokeW).coerceAtLeast(1f)
        val rawPath = polygonProvider().toPath()
        val maxR = measureRadialRange(rawPath, 0f, 0f)[1].coerceAtLeast(0.001f)
        val scale = targetMaxRadius / maxR
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postTranslate(cx, cy)
        }
        rawPath.transform(matrix)
        outPath.addPath(rawPath)
    }

    /**
     * Samples every contour of [path] at sub-pixel steps and returns
     * `[minRadius, maxRadius]` relative to ([cx], [cy]).
     *
     * minRadius = exact inscribed radius of the shape around its origin,
     * maxRadius = exact circumscribed radius (farthest point of the outline).
     * Both are used to apply strict shape-aware clipping/expansion math.
     */
    internal fun measureRadialRange(path: Path, cx: Float, cy: Float): FloatArray {
        var minDist = Float.MAX_VALUE
        var maxDist = 0f
        var hasSamples = false
        val pm = PathMeasure(path, false)
        val pos = FloatArray(2)
        do {
            val length = pm.length
            if (length > 0f) {
                val steps = (length / 0.75f).toInt().coerceIn(256, 4096)
                for (i in 0..steps) {
                    val d = length * i / steps
                    if (pm.getPosTan(d, pos, null)) {
                        val dist = hypot(pos[0] - cx, pos[1] - cy)
                        if (dist < minDist) minDist = dist
                        if (dist > maxDist) maxDist = dist
                        hasSamples = true
                    }
                }
            }
        } while (pm.nextContour())

        if (!hasSamples) {
            val rect = RectF()
            path.computeBounds(rect, true)
            val corners = floatArrayOf(
                hypot(rect.left - cx, rect.top - cy),
                hypot(rect.right - cx, rect.top - cy),
                hypot(rect.left - cx, rect.bottom - cy),
                hypot(rect.right - cx, rect.bottom - cy)
            )
            minDist = corners.minOrNull() ?: 0f
            maxDist = corners.maxOrNull() ?: 0f
        }
        if (minDist == Float.MAX_VALUE) minDist = 0f
        return floatArrayOf(minDist, maxDist)
    }
}
