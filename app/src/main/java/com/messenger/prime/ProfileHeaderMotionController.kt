package com.messenger.prime

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.viewpager2.widget.ViewPager2
import eightbitlab.com.blurview.BlurTarget
import eightbitlab.com.blurview.BlurView as EightBitBlurView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Calm, deterministic scroll/pull header motion controller shared by SettingsActivity
 * and PersonInformationActivity.
 *
 * Fixes all alignment & clipping issues when photoCard has a non-centered horizontalBias:
 * - Always centers expanded avatar horizontally with equal side margins (12dp).
 * - Always arcs collapsed droplet horizontally straight into the front camera cutout.
 * - Clips collapse droplet cleanly to a rounded oval so RenderEffect never shows square edges.
 * - Uses a real BlurView 4.0.0 frosted glass capsule targeting photoCard's inner BlurTarget
 *   for the expanded nickname pill.
 * - Uses cached neutral geometry (zero per-frame getLocationOnScreen or measure/layout churn).
 */
class ProfileHeaderMotionController(
    private val context: Context,
    private val nestedScrollView: NestedScrollView,
    private val headerStaticBlock: View,
    private val photoCard: View,
    private val avatarPager: ViewPager2?,
    private val avatarCounter: TextView?,
    private val nameView: TextView,
    private val statusView: View,
    private val leftButtonsColumn: View,
    private val coverViews: List<View>,
    private val sheetBackground: View?,
    private val contentSection: View? = null,
    private val editCoverButton: View? = null,
    private val onExpandedLockChanged: ((Boolean) -> Unit)? = null,
    private val onExpandProgressChanged: ((Float) -> Unit)? = null,
    private val onOpenFullScreenPhoto: (() -> Unit)? = null,
    private val isDisabled: () -> Boolean = { false },
    private val noPhotoLayout: View? = null,
    private val noPhotoNameView: TextView? = null,
    private val noPhotoStatusView: View? = null,
    private val noPhotoButtonsRow: View? = null
) {
    private enum class DragMode { NONE, VERTICAL_EXPAND, CONTINUOUS_SCROLL, HORIZONTAL_HISTORY }

    private val density = context.resources.displayMetrics.density
    private val viewConfig = ViewConfiguration.get(context)
    private val touchSlop = viewConfig.scaledTouchSlop
    private val minFlingVelocity = viewConfig.scaledMinimumFlingVelocity
    private val maxFlingVelocity = viewConfig.scaledMaximumFlingVelocity
    private val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    // Cached neutral geometry (captured once at scrollY == 0, scale == 1, translation == 0)
    private var topInsetPx = 0
    private var cutoutCenterXInWindow = 0f
    private var cutoutCenterYInWindow = 0f
    private var baseCardWidth = 0f
    private var baseCardHeight = 0f
    private var baseCardTopInWindow = 0f
    private var baseCardCenterYInWindow = 0f
    private var baseCardCenterXInParent = 0f
    private var baseParentWidth = 0f
    private var baseLeftColCenterXInParent = 0f
    private var baseLeftColWidth = 0f
    private var baseLeftColTopInParent = 0f
    private var baseCardCenterYInParent = 0f
    private var baseNameTopInParent = 0f
    private var baseNameHeight = 0f
    private var baseStatusTopInParent = 0f
    private var baseStatusHeight = 0f
    private var baseContentTopInScroll = 0f
    private var buttonNeutralCentersY = FloatArray(0)
    private var geometryReady = false

    // No-photo mode geometry (layoutNoPhoto cluster, coordinates relative to layoutNoPhoto)
    private var noPhotoBlockHeight = 0f
    private var noPhotoLayoutLeft = 0f
    private var noPhotoLayoutTop = 0f
    private var noPhotoCenterX = 0f
    private var noPhotoCenterY = 0f
    private var noPhotoNameCenterX = 0f
    private var noPhotoNameCenterY = 0f
    private var noPhotoStatusCenterX = 0f
    private var noPhotoStatusCenterY = 0f
    private var noPhotoButtonCentersX = FloatArray(0)
    private var noPhotoButtonCentersY = FloatArray(0)
    private var noPhotoBaseCenterYInWindow = 0f

    private val isNoPhotoModeActive: Boolean
        get() = noPhotoLayout != null && noPhotoNameView != null && noPhotoLayout.visibility == View.VISIBLE

    private val activeNameView: TextView
        get() = if (isNoPhotoModeActive) (noPhotoNameView ?: nameView) else nameView

    private val activeStatusView: View
        get() = if (isNoPhotoModeActive) (noPhotoStatusView ?: statusView) else statusView

    private var basePhotoCardTranslationZ = photoCard.translationZ
    private var baseNameTranslationZ = nameView.translationZ
    private var baseStatusTranslationZ = statusView.translationZ
    private var baseLeftColElevation = leftButtonsColumn.elevation
    private var baseLeftColTranslationZ = leftButtonsColumn.translationZ
    private var baseHeaderTranslationZ = headerStaticBlock.translationZ
    private var basePhotoOutlineProvider: ViewOutlineProvider? = photoCard.outlineProvider
    private var basePhotoClipToOutline = photoCard.clipToOutline
    private val basePhotoElevation = photoCard.elevation
    private var basePhotoSpotShadowColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) photoCard.outlineSpotShadowColor else 0
    private var basePhotoAmbientShadowColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) photoCard.outlineAmbientShadowColor else 0
    private var avatarFrameLayout: AvatarFrameLayout? = null
    private var lastAppliedBlurRadius = 0f
    private var currentClipRadiusPx = 0f
    private var photoCardShadowSuppressed = false
    private var isCustomOutlineActive = false
    private var baseShapeCenterLocalX = 0f
    private var baseShapeCenterLocalY = 0f
    private var baseShapeCenterXInParent = 0f
    private var baseShapeCenterYInParent = 0f
    private var baseShapeCenterYInWindow = 0f

    // Normalized channels (mutually exclusive: expand > 0 disables collapse)
    private var collapseProgress = 0f
    private var expandProgress = 0f
    private var isExpandedLocked = false
    private var currentScrollY = 0

    // Touch state machine (multi-touch safe, unified scroll <-> expand continuous axis)
    private var dragMode = DragMode.NONE
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var rawExpand = 0f
    private var continuousScrollPos = 0f
    private var totalAbsDragY = 0f
    private var prevObservedScrollY = 0
    private var scrollMovedInGesture = false
    private var canStartHorizontal = false
    private var velocityTracker: VelocityTracker? = null
    private var openPhotoHapticFired = false
    private var didCancelChildren = false
    private var startedFromScroll = false
    private var startedExpandedLocked = false
    private var suppressUntilUp = false
    private val tempScrollLoc = IntArray(2)

    // Local BlurTarget wrapping ONLY the avatar photo view inside photoCard (never counter/capsule)
    private var avatarBlurTarget: BlurTarget? = null
    private var wrappedAvatarView: View? = null
    private var avatarContentViews: List<View> = emptyList()

    // Rounded dynamic outline for crisp circular droplet (collapse) and rounded card (expand).
    // Alpha 0 removes the cast elevation shadow so photoCard never paints a rectangular
    // grey shadow around the user's custom avatar frame shape while collapsing.
    private val dynamicOutlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            if (view.width <= 0 || view.height <= 0) return
            val maxR = min(view.width, view.height) * 0.5f
            outline.setRoundRect(0, 0, view.width, view.height, currentClipRadiusPx.coerceIn(0f, maxR))
            if (photoCardShadowSuppressed) outline.alpha = 0f
        }
    }

    // Feathered radial haze dot: no hard rim or stroke, just a soft misty core melting into air
    inner class HazeDotView(context: Context, dotColor: Int) : View(context) {
        private val hazePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        private var hazeShader: RadialGradient? = null
        private val baseColor = dotColor

        init {
            isClickable = false
            isFocusable = false
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            if (w <= 0 || h <= 0) return
            val radius = min(w, h) * 0.5f
            val cx = w * 0.5f
            val cy = h * 0.5f
            val r = Color.red(baseColor)
            val g = Color.green(baseColor)
            val b = Color.blue(baseColor)
            val colors = intArrayOf(
                Color.argb(235, r, g, b),
                Color.argb(168, r, g, b),
                Color.argb(72, r, g, b),
                Color.argb(0, r, g, b)
            )
            val stops = floatArrayOf(0f, 0.32f, 0.66f, 1f)
            hazeShader = RadialGradient(cx, cy, radius, colors, stops, Shader.TileMode.CLAMP)
        }

        override fun onDraw(canvas: Canvas) {
            val radius = min(width, height) * 0.5f
            if (radius <= 0f) return
            hazePaint.shader = hazeShader
            canvas.drawCircle(width * 0.5f, height * 0.5f, radius, hazePaint)
        }
    }

    private var baseNoPhotoNameTranslationZ = noPhotoNameView?.translationZ ?: 0f
    private var baseNoPhotoStatusTranslationZ = noPhotoStatusView?.translationZ ?: 0f
    private var baseNoPhotoButtonsTranslationZ = noPhotoButtonsRow?.translationZ ?: 0f
    private var baseNoPhotoButtonsElevation = noPhotoButtonsRow?.elevation ?: 0f
    private var lastNoPhotoNameBlurRadius = 0f
    private var lastNoPhotoStatusBlurRadius = 0f

    // Subtle optical sheen for the photo collapse droplet (kept light to avoid dark shadow trails)
    private val dropletOverlay = View(context).apply {
        isClickable = false
        isFocusable = false
        alpha = 0f
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = 175f * density
            colors = intArrayOf(
                Color.argb(60, 12, 16, 24),
                Color.argb(95, 8, 11, 18),
                Color.argb(145, 5, 7, 11)
            )
        }
    }

    /**
     * Surface-tension liquid bridge (metaball meniscus) drawn right beneath the camera cutout.
     * As the collapsing droplet approaches the camera block, a concave obsidian neck links the
     * droplet to the hardware cutout, widens as the droplet flows upward, settles with a subtle
     * pulse, and clears completely before the sticky toolbar appears.
     */
    private inner class CameraMergeBridgeView(context: Context) : View(context) {
        private val bridgePath = Path()
        private val bridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val anchorRect = RectF()
        private val dropRect = RectF()
        private val selfLoc = IntArray(2)

        private var anchorXWin = 0f
        private var anchorYWin = 0f
        private var anchorRx = 3.5f * density
        private var anchorRy = 3.5f * density

        private var dropXWin = 0f
        private var dropYWin = 0f
        private var dropRx = 0f
        private var dropRy = 0f
        private var approachPull = 0f
        private var bridgeT = 0f
        private var absorbT = 0f
        private var overallAlpha = 0f
        private var settlePulse = 0f
        private var bottomColorBase = Color.rgb(6, 9, 14)

        private var lastGradTop = Float.NaN
        private var lastGradBot = Float.NaN
        private var lastGradNeckAlpha = -1
        private var lastGradUpperAlpha = -1
        private var lastGradBotAlpha = -1
        private var lastGradBottomColor = 0

        init {
            isClickable = false
            isFocusable = false
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            visibility = GONE
            elevation = 24f * density
            translationZ = 24f * density
        }

        fun updateState(
            anchorWinX: Float,
            anchorWinY: Float,
            dropWinX: Float,
            dropWinY: Float,
            dropRadiusX: Float,
            dropRadiusY: Float,
            flyLinear: Float,
            collapseT: Float,
            isNoPhoto: Boolean
        ) {
            if (collapseT <= 0.44f || flyLinear <= 0.02f || dropRadiusX <= 0.5f || dropRadiusY <= 0.5f) {
                hide()
                return
            }

            // Fade cleanly to zero as collapse completes so zero dark pixels linger over the toolbar.
            val endFade = 1f - smoothStep(((collapseT - 0.90f) / 0.10f).coerceIn(0f, 1f))
            val startFade = smoothStep(((flyLinear - 0.02f) / 0.14f).coerceIn(0f, 1f))
            val rawAlpha = startFade * endFade
            if (rawAlpha <= 0.005f) {
                hide()
                return
            }

            // Keep the anchor dot genuinely tiny right inside the physical camera lens hole.
            val poolRx = 3.5f * density
            val poolRy = 3.5f * density

            val dist = hypot(dropWinX - anchorWinX, dropWinY - anchorWinY)
            val surfaceGap = dist - (poolRy + dropRadiusY)
            val reachPx = 46f * density
            if (surfaceGap >= reachPx && collapseT < 0.88f) {
                hide()
                return
            }

            val rawApproach = ((reachPx - surfaceGap) / reachPx).coerceIn(0f, 1f)
            val contactSpan = (poolRy + dropRadiusY + 34f * density).coerceAtLeast(1f)
            val rawBridge = ((contactSpan - dist) / contactSpan).coerceIn(0f, 1f)
            val rawAbsorb = ((-surfaceGap) / (poolRy + dropRadiusY).coerceAtLeast(1f)).coerceIn(0f, 1f)

            anchorXWin = anchorWinX
            anchorYWin = anchorWinY
            anchorRx = poolRx
            anchorRy = poolRy

            dropXWin = dropWinX
            dropYWin = dropWinY
            dropRx = dropRadiusX
            dropRy = dropRadiusY

            approachPull = smoothStep(rawApproach)
            bridgeT = smoothStep(rawBridge)
            absorbT = smoothStep(rawAbsorb)
            settlePulse = sin(rawAbsorb * PI.toFloat()).coerceIn(0f, 1f) * smoothStep(rawApproach)
            // Keep overall bridge fade gradual across the full approach distance.
            // In no-photo mode match the blurred text tone so no stark black dot appears.
            if (isNoPhoto) {
                overallAlpha = rawAlpha * approachPull * 0.62f
                bottomColorBase = ColorUtils.blendARGB(resolveHazeDotColor(), activeNameView.currentTextColor, 0.55f)
            } else {
                overallAlpha = rawAlpha * approachPull
                bottomColorBase = Color.rgb(6, 9, 14)
            }

            if (overallAlpha <= 0.005f) {
                hide()
                return
            }
            if (visibility != View.VISIBLE) {
                visibility = View.VISIBLE
            }
            invalidate()
        }

        fun hide() {
            if (visibility != View.GONE) {
                visibility = View.GONE
            }
            overallAlpha = 0f
            bridgeT = 0f
            approachPull = 0f
            absorbT = 0f
            settlePulse = 0f
        }

        override fun onDraw(canvas: Canvas) {
            if (overallAlpha <= 0.005f || width <= 0 || height <= 0) return

            getLocationInWindow(selfLoc)
            val cx = anchorXWin - selfLoc[0]
            val ay = anchorYWin - selfLoc[1]
            val dx = dropXWin - selfLoc[0]
            val dy = dropYWin - selfLoc[1]

            // Tiny anchor dot at the camera center with only a restrained settle pulse.
            val collarPulse = 1f + 0.28f * settlePulse
            val effRx = anchorRx * collarPulse * lerp(0.88f, 1.0f, approachPull)
            val effRy = anchorRy * (1f + 0.24f * settlePulse)
            val preContactDrop = (1f - bridgeT) * approachPull * (2.5f * density)

            anchorRect.set(
                cx - effRx,
                ay - effRy,
                cx + effRx,
                ay + effRy + preContactDrop
            )

            // Single CW WINDING path avoids alpha double-blending at the joint.
            bridgePath.reset()
            val collarCorner = min(effRx, effRy)
            bridgePath.addRoundRect(anchorRect, collarCorner, collarCorner, Path.Direction.CW)

            val shouldDrawDropAndNeck = bridgeT > 0.005f && dy > ay - effRy * 0.35f
            if (shouldDrawDropAndNeck) {
                // Match the exact live ellipse of the collapsing avatar droplet (scaleX/scaleY).
                dropRect.set(dx - dropRx, dy - dropRy, dx + dropRx, dy + dropRy)
                bridgePath.addOval(dropRect, Path.Direction.CW)

                // Fuller attachment angles and plump outward-biased control points keep the
                // liquid neck noticeably thicker while flowing tangentially from the avatar flanks.
                val thetaA = lerp(1.10f, 1.48f, bridgeT)
                val thetaB = lerp(1.18f, 1.50f, bridgeT)
                val sinA = sin(thetaA)
                val cosA = cos(thetaA)
                val sinB = sin(thetaB)
                val cosB = cos(thetaB)

                val topHalfAnchor = effRx * sinA
                val botHalfAnchor = dropRx * sinB

                val axL = cx - topHalfAnchor
                val axR = cx + topHalfAnchor
                val ayJoin = (ay + effRy * cosA).coerceAtMost(ay + effRy + preContactDrop)

                val bxL = dx - botHalfAnchor
                val bxR = dx + botHalfAnchor
                val byJoin = dy - dropRy * cosB

                if (byJoin > ayJoin + 1f) {
                    val verticalGap = (byJoin - ayJoin).coerceAtLeast(1f)
                    val span = hypot(dx - cx, verticalGap).coerceAtLeast(1f)

                    val aLen = hypot(effRx * cosA, effRy * sinA).coerceAtLeast(0.001f)
                    val aAbsTx = (effRx * cosA) / aLen
                    val aTy = (effRy * sinA) / aLen

                    val bLen = hypot(dropRx * cosB, dropRy * sinB).coerceAtLeast(0.001f)
                    val bAbsTx = (dropRx * cosB) / bLen
                    val bTy = (dropRy * sinB) / bLen

                    val hA = min(verticalGap * 0.45f, span * 0.36f)
                    val hB = min(verticalGap * 0.52f, span * 0.46f)

                    val upperFlairHalfW = min(
                        max(topHalfAnchor, botHalfAnchor),
                        max(topHalfAnchor * 1.02f, lerp(topHalfAnchor, botHalfAnchor, 0.30f * bridgeT))
                    )
                    val lowerFlairHalfW = min(
                        botHalfAnchor * 0.96f,
                        lerp(topHalfAnchor * 1.15f, botHalfAnchor * 0.94f, bridgeT)
                    )

                    val c1XR = max(cx + upperFlairHalfW, axR - aAbsTx * hA)
                    val c1YR = ayJoin + aTy * hA
                    val c2XR = max(dx + lowerFlairHalfW, bxR - bAbsTx * hB)
                    val c2YR = byJoin - bTy * hB

                    val c2XL = min(dx - lowerFlairHalfW, bxL + bAbsTx * hB)
                    val c2YL = c2YR
                    val c1XL = min(cx - upperFlairHalfW, axL + aAbsTx * hA)
                    val c1YL = c1YR

                    bridgePath.moveTo(axR, ayJoin)
                    bridgePath.cubicTo(c1XR, c1YR, c2XR, c2YR, bxR, byJoin)
                    bridgePath.lineTo(bxL, byJoin)
                    bridgePath.cubicTo(c2XL, c2YL, c1XL, c1YL, axL, ayJoin)
                    bridgePath.close()
                }
            }

            val gradTop = anchorRect.top
            val gradBot = if (shouldDrawDropAndNeck) max(anchorRect.bottom, dy + dropRy) else anchorRect.bottom
            // Keep darkening strictly gradual: black right inside the camera dot, creeping downward
            // smoothly across the neck, while leaving the avatar bottom clear until final absorb.
            val neckDarkT = smoothStep(max(absorbT * 0.90f, bridgeT * 0.70f))
            val upperDropDarkT = smoothStep((absorbT * 0.85f + bridgeT * 0.15f).coerceIn(0f, 1f))
            val neckAlphaInt = lerp(90f, 255f, neckDarkT).toInt().coerceIn(0, 255)
            val upperAlphaInt = lerp(20f, 235f, upperDropDarkT).toInt().coerceIn(0, 255)
            val botAlphaInt = lerp(0f, 220f, absorbT * absorbT).toInt().coerceIn(0, 255)
            val gradChanged = lastGradTop.isNaN() ||
                abs(gradTop - lastGradTop) > 1.5f ||
                abs(gradBot - lastGradBot) > 1.5f ||
                abs(neckAlphaInt - lastGradNeckAlpha) > 3 ||
                abs(upperAlphaInt - lastGradUpperAlpha) > 3 ||
                abs(botAlphaInt - lastGradBotAlpha) > 3 ||
                bottomColorBase != lastGradBottomColor

            if (gradChanged && gradBot > gradTop + 1f) {
                lastGradTop = gradTop
                lastGradBot = gradBot
                lastGradNeckAlpha = neckAlphaInt
                lastGradUpperAlpha = upperAlphaInt
                lastGradBotAlpha = botAlphaInt
                lastGradBottomColor = bottomColorBase
                val r = Color.red(bottomColorBase)
                val g = Color.green(bottomColorBase)
                val b = Color.blue(bottomColorBase)
                val neckColor = Color.argb(neckAlphaInt, r / 4, g / 4, b / 4)
                val upperDropColor = Color.argb(upperAlphaInt, r / 2, g / 2, b / 2)
                val botColor = Color.argb(botAlphaInt, r, g, b)
                bridgePaint.shader = LinearGradient(
                    0f, gradTop,
                    0f, gradBot,
                    intArrayOf(Color.BLACK, neckColor, upperDropColor, botColor),
                    floatArrayOf(0f, 0.45f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            bridgePaint.alpha = (overallAlpha * 255f).toInt().coerceIn(0, 255)
            canvas.drawPath(bridgePath, bridgePaint)
        }
    }

    private val cameraMergeBridge = CameraMergeBridgeView(context)
    private val tempWindowLoc = IntArray(2)

    private fun resolveHazeDotColor(): Int {
        // Dark themes keep the deep black haze; light themes use the theme's on-surface ink
        // so the dot automatically follows the active palette.
        return if (SettingsSupport.isDarkThemeActive(context)) {
            Color.BLACK
        } else {
            ContextCompat.getColor(context, R.color.prime_text_primary)
        }
    }

    // Real BlurView 4.0.0 frosted capsule mounted inside headerStaticBlock (in front of avatar)
    private val capsuleNameText = TextView(context).apply {
        setTextColor(if (isDark) Color.WHITE else Color.parseColor("#0F172A"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        includeFontPadding = false
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.CENTER
    }

    private val capsuleStatusText = TextView(context).apply {
        setTextColor(if (isDark) Color.argb(225, 241, 245, 249) else Color.argb(210, 30, 41, 59))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        includeFontPadding = false
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.CENTER
    }

    private val capsuleContent = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(
            (14f * density).toInt(),
            (5f * density).toInt(),
            (14f * density).toInt(),
            (5f * density).toInt()
        )
        addView(
            capsuleNameText,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        addView(
            capsuleStatusText,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private val capsuleBorderDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = 20f * density
        setColor(
            if (isDark) Color.argb(110, 15, 23, 42)
            else Color.argb(150, 255, 255, 255)
        )
        setStroke(
            maxOf(1, (0.75f * density).toInt()),
            if (isDark) Color.argb(72, 255, 255, 255)
            else Color.argb(46, 15, 23, 42)
        )
    }

    private val expandedCapsule = EightBitBlurView(context).apply {
        isClickable = false
        isFocusable = false
        alpha = 0f
        visibility = View.GONE
        elevation = 14f * density
        translationZ = 14f * density
        background = capsuleBorderDrawable
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
        addView(
            capsuleContent,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
    }

    private var cachedCapsuleWidth = 0
    private var cachedCapsuleHeight = 0

    // Calm critically-damped spring (no jittery overshoot)
    private val expandValueHolder = FloatValueHolder(0f)
    private val expandSpring = SpringAnimation(expandValueHolder).apply {
        spring = SpringForce(0f).apply {
            stiffness = 280f
            dampingRatio = 0.88f
        }
        minimumVisibleChange = 0.002f
        addUpdateListener { _, value, _ ->
            expandProgress = value.coerceIn(0f, 1.04f)
            applyState()
        }
        addEndListener { _, canceled, value, _ ->
            if (!canceled) {
                expandProgress = value.coerceIn(0f, 1f)
                rawExpand = expandProgress
                val locked = expandProgress >= 0.96f
                if (locked != isExpandedLocked) {
                    isExpandedLocked = locked
                    onExpandedLockChanged?.invoke(locked)
                }
                applyState()
            }
        }
    }

    private val layoutChangeListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        if (isAttached && !isDisabled() &&
            collapseProgress <= 0.001f && expandProgress <= 0.001f && nestedScrollView.scrollY == 0
        ) {
            captureNeutralGeometry()
        }
    }

    private var isAttached = false

    fun attach() {
        if (isAttached) return
        isAttached = true

        // Disable clipping up the immediate parent chain so expanded avatar never clips top/right edges
        (photoCard.parent as? ViewGroup)?.apply {
            clipChildren = false
            clipToPadding = false
        }
        (headerStaticBlock as? ViewGroup)?.apply {
            clipChildren = false
            clipToPadding = false
        }
        (headerStaticBlock.parent as? ViewGroup)?.apply {
            clipChildren = false
            clipToPadding = false
        }
        nestedScrollView.clipChildren = false
        nestedScrollView.clipToPadding = false

        // Keep buttons and receding labels strictly behind photoCard (zero per-frame elevation churn).
        // photoCard keeps outline.alpha = 0 during collapse so translationZ never casts a rectangular shadow.
        leftButtonsColumn.elevation = 0f
        leftButtonsColumn.translationZ = 0f
        nameView.translationZ = 0f
        statusView.translationZ = 0f
        photoCard.translationZ = maxOf(basePhotoCardTranslationZ, 14f * density)
        (noPhotoLayout as? ViewGroup)?.apply {
            clipChildren = false
            clipToPadding = false
        }
        (noPhotoButtonsRow as? ViewGroup)?.apply {
            clipChildren = false
            clipToPadding = false
            elevation = 0f
            translationZ = 0f
        }

        wrapAvatarInBlurTarget()

        // Mount dark droplet sheen inside the avatar frame so AvatarFrameLayout clips it
        // exactly to the user's chosen M3E shape (flower, clover, gem, etc.).
        val overlayParent = avatarFrameLayout ?: (photoCard as? ViewGroup)
        if (overlayParent != null && dropletOverlay.parent == null) {
            overlayParent.addView(
                dropletOverlay,
                overlayParent.childCount,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }

        // Mount frosted nickname capsule in headerStaticBlock (front of expanded photoCard)
        (headerStaticBlock as? ViewGroup)?.let { headerGroup ->
            if (expandedCapsule.parent == null) {
                headerGroup.addView(
                    expandedCapsule,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
            }
        }

        // Bind BlurView 4.0.0 capsule directly to avatarBlurTarget for genuine live photo blur
        avatarBlurTarget?.let { target ->
            val tint = if (isDark) Color.argb(120, 15, 23, 42) else Color.argb(155, 248, 250, 252)
            expandedCapsule.setupBlurTarget(
                blurTarget = target,
                blurRadius = 20f,
                tintColor = tint,
                scaleFactor = 4f,
                applyNoise = true
            )
            expandedCapsule.setBlurAutoUpdate(false)
        }

        syncCapsuleText()
        val contentRoot = nestedScrollView.rootView?.findViewById<ViewGroup>(android.R.id.content)
        if (contentRoot != null && cameraMergeBridge.parent == null) {
            val stripH = maxOf((topInsetPx + 180f * density).toInt(), (240f * density).toInt())
            contentRoot.addView(
                cameraMergeBridge,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    stripH,
                    Gravity.TOP
                )
            )
        }
        photoCard.addOnLayoutChangeListener(layoutChangeListener)
        noPhotoLayout?.addOnLayoutChangeListener(layoutChangeListener)

        nestedScrollView.post {
            if (!isAttached || isDisabled()) return@post
            updateWindowInsets(ViewCompat.getRootWindowInsets(nestedScrollView))
            captureNeutralGeometry()
            currentScrollY = nestedScrollView.scrollY
            collapseProgress = computeCollapseProgress(currentScrollY)
            applyState()
        }
    }

    private fun wrapAvatarInBlurTarget() {
        val cardGroup = photoCard as? ViewGroup ?: return
        if (avatarBlurTarget != null) return

        // Find the avatar frame child (skip tvAvatarCounter)
        val avatarChild = (0 until cardGroup.childCount)
            .map { cardGroup.getChildAt(it) }
            .firstOrNull { it !== avatarCounter && it !== dropletOverlay }
            ?: return

        val idx = cardGroup.indexOfChild(avatarChild)
        val lp = avatarChild.layoutParams
        cardGroup.removeView(avatarChild)

        val target = BlurTarget(context).apply {
            layoutParams = lp
            clipChildren = false
            clipToPadding = false
        }
        target.addView(
            avatarChild,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        cardGroup.addView(target, idx)
        avatarBlurTarget = target
        wrappedAvatarView = avatarChild
        avatarFrameLayout = avatarChild as? AvatarFrameLayout
        avatarContentViews = avatarChild.let { container ->
            if (container is ViewGroup) {
                (0 until container.childCount)
                    .map { container.getChildAt(it) }
                    .filter { it !== dropletOverlay }
            } else {
                emptyList()
            }
        }
    }

    private fun unwrapAvatarBlurTarget() {
        val cardGroup = photoCard as? ViewGroup ?: return
        val target = avatarBlurTarget ?: return
        val child = wrappedAvatarView ?: return
        val idx = cardGroup.indexOfChild(target)
        val lp = target.layoutParams
        target.removeView(child)
        cardGroup.removeView(target)
        if (idx >= 0) {
            cardGroup.addView(child, idx, lp)
        } else {
            cardGroup.addView(child, lp)
        }
        avatarBlurTarget = null
        wrappedAvatarView = null
        avatarContentViews = emptyList()
    }

    fun detach() {
        isAttached = false
        expandSpring.cancel()
        releaseVelocityTracker()
        photoCard.removeOnLayoutChangeListener(layoutChangeListener)
        noPhotoLayout?.removeOnLayoutChangeListener(layoutChangeListener)
        expandedCapsule.setBlurAutoUpdate(false)
        cameraMergeBridge.hide()
        (cameraMergeBridge.parent as? ViewGroup)?.removeView(cameraMergeBridge)
        (dropletOverlay.parent as? ViewGroup)?.removeView(dropletOverlay)
        (expandedCapsule.parent as? ViewGroup)?.removeView(expandedCapsule)
        unwrapAvatarBlurTarget()
        clearPhotoRenderEffect()
        restorePhotoOutline()
        resetViews()
    }

    fun onScrollChanged(scrollY: Int) {
        currentScrollY = scrollY
        if (!isAttached || isDisabled() || PrimeTransitions.areAnimationsDisabled(context)) return
        if (isNoPhotoModeActive) {
            if (!geometryReady) captureNeutralGeometry()
            collapseProgress = computeCollapseProgress(scrollY)
            applyState()
            return
        }
        if (!geometryReady) {
            captureNeutralGeometry()
        }
        if (isExpandedLocked || dragMode == DragMode.VERTICAL_EXPAND) {
            if (scrollY != 0) nestedScrollView.scrollTo(0, 0)
            return
        }
        if (expandProgress > 0.01f && scrollY > 0) {
            snapExpandTo(0f)
        }
        collapseProgress = computeCollapseProgress(scrollY)
        applyState()
    }

    /**
     * Re-applies the current scroll-linked header state without resetting neutral geometry.
     * Safe to call on Activity resume after returning from a child section.
     */
    fun syncScrollState() {
        if (!isAttached) return
        if (isDisabled() || PrimeTransitions.areAnimationsDisabled(context)) {
            resetIfDisabled()
            return
        }
        nestedScrollView.post {
            if (!isAttached || isDisabled() || PrimeTransitions.areAnimationsDisabled(context)) return@post
            updateWindowInsets(ViewCompat.getRootWindowInsets(nestedScrollView))
            if (!geometryReady) {
                captureNeutralGeometry()
            }
            currentScrollY = nestedScrollView.scrollY
            if (!isExpandedLocked && dragMode != DragMode.VERTICAL_EXPAND) {
                collapseProgress = computeCollapseProgress(currentScrollY)
            }
            applyState()
            if (isExpandedLocked && expandedCapsule.visibility == View.VISIBLE) {
                expandedCapsule.setBlurAutoUpdate(true)
            }
        }
    }

    fun updateWindowInsets(insets: WindowInsetsCompat?) {
        if (insets == null) return
        val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
        topInsetPx = maxOf(systemBars.top, cutout.top)

        val rect = insets.displayCutout?.boundingRects?.firstOrNull()
        val dm = context.resources.displayMetrics
        if (rect != null && rect.width() > 0 && rect.height() > 0) {
            cutoutCenterXInWindow = rect.exactCenterX()
            cutoutCenterYInWindow = rect.exactCenterY()
        } else {
            cutoutCenterXInWindow = dm.widthPixels * 0.5f
            cutoutCenterYInWindow = (topInsetPx * 0.50f).coerceAtLeast(18f * density)
        }
        val minStripH = maxOf((topInsetPx + 180f * density).toInt(), (240f * density).toInt())
        cameraMergeBridge.layoutParams?.let { lp ->
            if (lp.height < minStripH) {
                lp.height = minStripH
                cameraMergeBridge.layoutParams = lp
            }
        }
    }

    fun syncCapsuleText() {
        val nameText = activeNameView.text?.toString().orEmpty()
        capsuleNameText.text = nameText
        val statusText = when (val status = activeStatusView) {
            is TextView -> status.text?.toString().orEmpty()
            is ViewGroup -> findFirstTextView(status)?.text?.toString().orEmpty()
            else -> ""
        }
        capsuleStatusText.text = statusText
        capsuleStatusText.visibility = if (statusText.isBlank()) View.GONE else View.VISIBLE

        val screenWidth = context.resources.displayMetrics.widthPixels
        val maxW = minOf(
            screenWidth - (64f * density).toInt(),
            (236f * density).toInt()
        ).coerceAtLeast((140f * density).toInt())
        capsuleNameText.maxWidth = (maxW - (36f * density).toInt()).coerceAtLeast((104f * density).toInt())
        capsuleStatusText.maxWidth = capsuleNameText.maxWidth
        expandedCapsule.measure(
            View.MeasureSpec.makeMeasureSpec(maxW, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        cachedCapsuleWidth = expandedCapsule.measuredWidth
        cachedCapsuleHeight = expandedCapsule.measuredHeight
    }

    fun handleBackPressed(): Boolean {
        if (isNoPhotoModeActive) return false
        if (isExpandedLocked || expandProgress > 0.08f) {
            collapseExpandedMode()
            return true
        }
        return false
    }

    fun isInExpandedMode(): Boolean = !isNoPhotoModeActive && (isExpandedLocked || expandProgress > 0.05f)

    /**
     * Returns true only when the header is strictly in its neutral default position
     * (scroll at top, not collapsed, not expanded, and no active drag or spring animation).
     */
    fun isAtDefaultState(): Boolean {
        return !isExpandedLocked &&
            !expandSpring.isRunning &&
            expandProgress <= 0.005f &&
            collapseProgress <= 0.005f &&
            nestedScrollView.scrollY <= 1 &&
            dragMode == DragMode.NONE
    }

    fun collapseExpandedMode() {
        dragMode = DragMode.NONE
        isExpandedLocked = false
        onExpandedLockChanged?.invoke(false)
        snapExpandTo(0f)
    }

    fun resetIfDisabled() {
        if (isDisabled()) {
            cancelActiveGesture(forceCollapseIfUnlocked = false)
            collapseProgress = 0f
            expandProgress = 0f
            isExpandedLocked = false
            clearPhotoRenderEffect()
            restorePhotoOutline()
            resetViews()
        }
    }

    /**
     * Cancels any in-flight drag gesture, velocity tracker, or spring animation so
     * navigating to another section, pausing, or opening a dialog never leaves the
     * header stuck mid-transition.
     */
    fun cancelActiveGesture(forceCollapseIfUnlocked: Boolean = true) {
        expandSpring.cancel()
        releaseVelocityTracker()
        dragMode = DragMode.NONE
        activePointerId = MotionEvent.INVALID_POINTER_ID
        didCancelChildren = false
        openPhotoHapticFired = false
        startedFromScroll = false
        startedExpandedLocked = false
        scrollMovedInGesture = false
        canStartHorizontal = false
        totalAbsDragY = 0f
        suppressUntilUp = false
        expandedCapsule.setBlurAutoUpdate(false)
        if (!isAttached) return
        if (forceCollapseIfUnlocked && !isExpandedLocked && expandProgress > 0f) {
            rawExpand = 0f
            expandProgress = 0f
            currentScrollY = nestedScrollView.scrollY
            collapseProgress = computeCollapseProgress(currentScrollY)
            applyState()
        } else if (isExpandedLocked && expandProgress != 1f) {
            rawExpand = 1f
            expandProgress = 1f
            applyState()
        }
    }

    fun onHostPause() {
        cancelActiveGesture(forceCollapseIfUnlocked = true)
        if (isAttached && !isExpandedLocked && currentScrollY <= 1 && collapseProgress <= 0.04f) {
            cameraMergeBridge.hide()
        }
    }

    /**
     * Re-binds the controller after the header switched between photo / no-photo state
     * or after the adaptive (tablet / two-pane) disabled state changed.
     */
    fun onModeChanged() {
        if (!isAttached) return
        cancelActiveGesture(forceCollapseIfUnlocked = false)
        expandProgress = 0f
        val wasLocked = isExpandedLocked
        isExpandedLocked = false
        if (wasLocked) onExpandedLockChanged?.invoke(false)
        clearPhotoRenderEffect()
        restorePhotoOutline()
        resetViews()
        geometryReady = false
        if (isDisabled()) return
        currentScrollY = nestedScrollView.scrollY
        // Capture immediately when the target header cluster is already laid out to avoid a 1-frame flash.
        val readyForImmediateCapture = if (isNoPhotoModeActive) {
            val l = noPhotoLayout
            val n = noPhotoNameView
            l != null && n != null && l.width > 0 && l.height > 0 && n.width > 0 && n.height > 0
        } else {
            photoCard.width > 0 && photoCard.height > 0
        }
        if (readyForImmediateCapture) {
            captureNeutralGeometry()
            collapseProgress = computeCollapseProgress(currentScrollY)
            applyState()
        } else {
            collapseProgress = 0f
            nestedScrollView.post {
                if (!isAttached || isDisabled()) return@post
                captureNeutralGeometry()
                currentScrollY = nestedScrollView.scrollY
                collapseProgress = computeCollapseProgress(currentScrollY)
                applyState()
            }
        }
    }

    private fun captureNeutralGeometry() {
        if (isNoPhotoModeActive) {
            captureNoPhotoGeometry()
            return
        }
        if (photoCard.width <= 0 || photoCard.height <= 0) {
            geometryReady = false
            return
        }

        val prevTx = photoCard.translationX
        val prevTy = photoCard.translationY
        val prevSx = photoCard.scaleX
        val prevSy = photoCard.scaleY

        photoCard.translationX = 0f
        photoCard.translationY = 0f
        photoCard.scaleX = 1f
        photoCard.scaleY = 1f

        val loc = IntArray(2)
        photoCard.getLocationInWindow(loc)
        // Window Y shifts by -scrollY while scrolled; normalize back to neutral scrollY == 0.
        val scrollOffsetY = nestedScrollView.scrollY
        baseCardWidth = photoCard.width.toFloat()
        baseCardHeight = photoCard.height.toFloat()
        baseCardTopInWindow = (loc[1] + scrollOffsetY).toFloat()
        baseCardCenterYInWindow = (loc[1] + scrollOffsetY) + baseCardHeight * 0.5f
        baseCardCenterXInParent = photoCard.left + baseCardWidth * 0.5f
        baseCardCenterYInParent = photoCard.top + baseCardHeight * 0.5f
        val frameView = avatarFrameLayout?.takeIf { it.width > 0 && it.height > 0 }
        baseShapeCenterLocalX = frameView?.shapeCenterX ?: (baseCardWidth * 0.5f)
        baseShapeCenterLocalY = frameView?.shapeCenterY ?: (baseCardHeight * 0.5f)
        baseShapeCenterXInParent = photoCard.left + baseShapeCenterLocalX
        baseShapeCenterYInParent = photoCard.top + baseShapeCenterLocalY
        baseShapeCenterYInWindow = (loc[1] + scrollOffsetY) + baseShapeCenterLocalY
        baseParentWidth = (photoCard.parent as? View)?.width?.toFloat()
            ?: context.resources.displayMetrics.widthPixels.toFloat()

        baseLeftColWidth = leftButtonsColumn.width.toFloat()
        baseLeftColCenterXInParent = leftButtonsColumn.left + baseLeftColWidth * 0.5f
        baseLeftColTopInParent = leftButtonsColumn.top.toFloat()

        baseNameTopInParent = nameView.top.toFloat()
        baseNameHeight = nameView.height.toFloat().coerceAtLeast(24f * density)
        baseStatusTopInParent = statusView.top.toFloat()
        baseStatusHeight = statusView.height.toFloat().coerceAtLeast(18f * density)
        baseContentTopInScroll = contentSection?.top?.toFloat() ?: 0f

        if (leftButtonsColumn is ViewGroup) {
            val count = leftButtonsColumn.childCount
            if (buttonNeutralCentersY.size != count) {
                buttonNeutralCentersY = FloatArray(count)
            }
            for (i in 0 until count) {
                val child = leftButtonsColumn.getChildAt(i)
                buttonNeutralCentersY[i] = baseLeftColTopInParent + child.top + child.height * 0.5f
            }
        }

        photoCard.translationX = prevTx
        photoCard.translationY = prevTy
        photoCard.scaleX = prevSx
        photoCard.scaleY = prevSy

        geometryReady = true
    }

    private fun captureNoPhotoGeometry() {
        val layout = noPhotoLayout
        val npName = noPhotoNameView
        if (layout == null || npName == null || layout.width <= 0 || layout.height <= 0) {
            geometryReady = false
            return
        }

        noPhotoBlockHeight = layout.height.toFloat()
        noPhotoLayoutLeft = layout.left.toFloat()
        noPhotoLayoutTop = layout.top.toFloat()
        noPhotoCenterX = layout.width * 0.5f
        noPhotoCenterY = layout.height * 0.5f
        noPhotoNameCenterX = npName.left + npName.width * 0.5f
        noPhotoNameCenterY = npName.top + npName.height * 0.5f

        val npStatus = noPhotoStatusView
        if (npStatus != null) {
            noPhotoStatusCenterX = npStatus.left + npStatus.width * 0.5f
            noPhotoStatusCenterY = npStatus.top + npStatus.height * 0.5f
        } else {
            noPhotoStatusCenterX = noPhotoCenterX
            noPhotoStatusCenterY = noPhotoCenterY
        }

        val row = noPhotoButtonsRow
        if (row is ViewGroup) {
            val count = row.childCount
            if (noPhotoButtonCentersX.size != count) {
                noPhotoButtonCentersX = FloatArray(count)
                noPhotoButtonCentersY = FloatArray(count)
            }
            for (i in 0 until count) {
                val child = row.getChildAt(i)
                noPhotoButtonCentersX[i] = row.left + child.left + child.width * 0.5f
                noPhotoButtonCentersY[i] = row.top + child.top + child.height * 0.5f
            }
        }

        val loc = IntArray(2)
        layout.getLocationInWindow(loc)
        // Window Y is affected by current scroll; normalize back to neutral scrollY == 0.
        noPhotoBaseCenterYInWindow = loc[1] + noPhotoCenterY + nestedScrollView.scrollY
        geometryReady = true
    }

    private fun computeCollapseProgress(scrollY: Int): Float {
        val baseRange = (220f * density).coerceAtLeast(1f)
        val range = if (isNoPhotoModeActive) {
            // Short lists (e.g. search results) must still reach the fully hidden state at the bottom.
            val child = nestedScrollView.getChildAt(0)
            val viewport = nestedScrollView.height - nestedScrollView.paddingTop - nestedScrollView.paddingBottom
            val maxScroll = if (child != null && viewport > 0) {
                (child.measuredHeight - viewport).coerceAtLeast(0)
            } else {
                0
            }
            if (maxScroll in 1 until baseRange.toInt()) maxScroll.toFloat() else baseRange
        } else {
            baseRange
        }
        return (scrollY / range).coerceIn(0f, 1f)
    }

    private fun pointerRawX(event: MotionEvent, pointerIndex: Int): Float =
        if (event.pointerCount > 0 && pointerIndex in 0 until event.pointerCount) {
            event.getX(pointerIndex) + (event.rawX - event.getX(0))
        } else {
            event.rawX
        }

    private fun pointerRawY(event: MotionEvent, pointerIndex: Int): Float =
        if (event.pointerCount > 0 && pointerIndex in 0 until event.pointerCount) {
            event.getY(pointerIndex) + (event.rawY - event.getY(0))
        } else {
            event.rawY
        }

    private fun isPointInsideViewOnScreen(view: View, rawX: Float, rawY: Float): Boolean {
        if (!view.isShown) return false
        view.getLocationOnScreen(tempScrollLoc)
        val left = tempScrollLoc[0].toFloat()
        val top = tempScrollLoc[1].toFloat()
        return rawX >= left && rawX <= left + view.width && rawY >= top && rawY <= top + view.height
    }

    private fun canChildScrollUpAt(rawX: Float, rawY: Float): Boolean {
        val child = nestedScrollView.getChildAt(0) ?: return false
        return findChildCanScrollUp(child, rawX, rawY)
    }

    private fun findChildCanScrollUp(view: View, rawX: Float, rawY: Float): Boolean {
        if (!view.isShown || view.visibility != View.VISIBLE) return false
        if (!isPointInsideViewOnScreen(view, rawX, rawY)) return false
        if (view is ViewGroup && view !== avatarPager) {
            for (i in view.childCount - 1 downTo 0) {
                if (findChildCanScrollUp(view.getChildAt(i), rawX, rawY)) {
                    return true
                }
            }
        }
        return view !== nestedScrollView && view !== avatarPager && view.canScrollVertically(-1)
    }

    private fun getMaxScrollY(): Int {
        val child = nestedScrollView.getChildAt(0) ?: return 0
        val viewportH = nestedScrollView.height - nestedScrollView.paddingTop - nestedScrollView.paddingBottom
        return (child.height - viewportH).coerceAtLeast(0)
    }

    private fun isPointInsideHorizontalScrollable(rawX: Float, rawY: Float): Boolean {
        val child = nestedScrollView.getChildAt(0) ?: return false
        return findHorizontalScrollableAt(child, rawX, rawY)
    }

    private fun findHorizontalScrollableAt(view: View, rawX: Float, rawY: Float): Boolean {
        if (!view.isShown || view.visibility != View.VISIBLE) return false
        if (!isPointInsideViewOnScreen(view, rawX, rawY)) return false
        if (view === avatarPager && collapseProgress <= 0.05f && !isExpandedLocked) return true
        if (view !== nestedScrollView && view !== avatarPager &&
            (view.canScrollHorizontally(-1) || view.canScrollHorizontally(1))
        ) {
            return true
        }
        if (view is ViewGroup) {
            for (i in view.childCount - 1 downTo 0) {
                if (findHorizontalScrollableAt(view.getChildAt(i), rawX, rawY)) {
                    return true
                }
            }
        }
        return false
    }

    private fun resetGestureFlags() {
        releaseVelocityTracker()
        activePointerId = MotionEvent.INVALID_POINTER_ID
        dragMode = DragMode.NONE
        didCancelChildren = false
        openPhotoHapticFired = false
        startedFromScroll = false
        startedExpandedLocked = false
        scrollMovedInGesture = false
        canStartHorizontal = false
        totalAbsDragY = 0f
        suppressUntilUp = false
    }

    private fun enterVerticalExpand(
        event: MotionEvent,
        initialOvershootPx: Float,
        fromScroll: Boolean,
        dispatchCancel: (MotionEvent) -> Unit
    ) {
        if (!geometryReady) captureNeutralGeometry()
        dragMode = DragMode.VERTICAL_EXPAND
        startedFromScroll = fromScroll
        val pullRange = (if (startedExpandedLocked && isExpandedLocked) 165f else 195f) * density
        if (fromScroll) {
            if (nestedScrollView.scrollY != 0) {
                nestedScrollView.scrollTo(0, 0)
            }
            nestedScrollView.stopNestedScroll()
            currentScrollY = 0
            collapseProgress = 0f
            continuousScrollPos = 0f
            rawExpand = (initialOvershootPx / pullRange.coerceAtLeast(1f)).coerceAtLeast(0f)
            expandProgress = if (rawExpand > 1f) 1f + (rawExpand - 1f) * 0.32f else rawExpand
            resetVelocityTracker()
            velocityTracker?.addMovement(event)
        } else {
            val baseRaw = if (expandProgress > 1f) 1f + (expandProgress - 1f) / 0.32f else expandProgress
            rawExpand = baseRaw + initialOvershootPx / pullRange.coerceAtLeast(1f)
            expandProgress = when {
                rawExpand < 0f -> 0f
                rawExpand > 1f -> 1f + (rawExpand - 1f) * 0.32f
                else -> rawExpand
            }
        }
        if (!didCancelChildren) {
            didCancelChildren = true
            val cancelEv = MotionEvent.obtain(event)
            cancelEv.action = MotionEvent.ACTION_CANCEL
            dispatchCancel(cancelEv)
            cancelEv.recycle()
        }
    }

    private fun enterContinuousScroll(scrollDeltaPx: Float) {
        rawExpand = 0f
        expandProgress = 0f
        if (isExpandedLocked) {
            isExpandedLocked = false
            onExpandedLockChanged?.invoke(false)
        }
        startedExpandedLocked = false
        startedFromScroll = false
        openPhotoHapticFired = false
        dragMode = DragMode.CONTINUOUS_SCROLL
        val maxScroll = getMaxScrollY().toFloat()
        continuousScrollPos = scrollDeltaPx.coerceIn(0f, maxScroll)
        val targetScrollY = continuousScrollPos.toInt()
        if (nestedScrollView.scrollY != targetScrollY) {
            nestedScrollView.scrollTo(0, targetScrollY)
        } else {
            currentScrollY = targetScrollY
            collapseProgress = computeCollapseProgress(targetScrollY)
            applyState()
        }
    }

    /**
     * Call from Activity.dispatchTouchEvent(ev) so collapse (droplet), neutral, and
     * expand (zoom) operate on a single continuous, unbounded vertical axis in either
     * direction without lifting a finger or hitting a stop wall.
     *
     * Returns true when this controller consumed the event (Activity should return true).
     */
    fun onDispatchTouchEvent(event: MotionEvent, dispatchCancel: (MotionEvent) -> Unit): Boolean {
        if (!isAttached || isDisabled() || PrimeTransitions.areAnimationsDisabled(context)) {
            if (dragMode != DragMode.NONE) {
                cancelActiveGesture(forceCollapseIfUnlocked = true)
            }
            return false
        }
        // No-photo mode has no avatar to zoom, so pull-to-expand / photo-open is disabled;
        // scrolling still drives the collapse droplet through onScrollChanged().
        if (isNoPhotoModeActive) {
            if (dragMode != DragMode.NONE) {
                cancelActiveGesture(forceCollapseIfUnlocked = false)
            }
            return false
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                resetGestureFlags()
                if (expandSpring.isRunning) {
                    expandSpring.cancel()
                }
                val ptrIdx = 0
                activePointerId = event.getPointerId(ptrIdx)
                downRawX = pointerRawX(event, ptrIdx)
                downRawY = pointerRawY(event, ptrIdx)
                lastRawX = downRawX
                lastRawY = downRawY
                rawExpand = if (expandProgress > 1f) 1f + (expandProgress - 1f) / 0.32f else expandProgress
                continuousScrollPos = nestedScrollView.scrollY.toFloat()
                prevObservedScrollY = nestedScrollView.scrollY
                startedExpandedLocked = isExpandedLocked
                startedFromScroll = nestedScrollView.scrollY > 0
                canStartHorizontal = isPointInsideHorizontalScrollable(downRawX, downRawY)
                if (!isExpandedLocked && expandProgress <= 0.01f &&
                    !isPointInsideViewOnScreen(nestedScrollView, downRawX, downRawY)
                ) {
                    suppressUntilUp = true
                    return false
                }
                resetVelocityTracker()
                velocityTracker?.addMovement(event)
                return false
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (suppressUntilUp) return false
                return dragMode == DragMode.VERTICAL_EXPAND || dragMode == DragMode.CONTINUOUS_SCROLL
            }

            MotionEvent.ACTION_POINTER_UP -> {
                if (suppressUntilUp) return false
                val upIndex = event.actionIndex
                if (event.getPointerId(upIndex) == activePointerId) {
                    val newIndex = if (upIndex == 0) 1 else 0
                    if (newIndex < event.pointerCount) {
                        activePointerId = event.getPointerId(newIndex)
                        val newRawX = pointerRawX(event, newIndex)
                        val newRawY = pointerRawY(event, newIndex)
                        downRawX = newRawX
                        downRawY = newRawY
                        lastRawX = newRawX
                        lastRawY = newRawY
                    }
                }
                return dragMode == DragMode.VERTICAL_EXPAND || dragMode == DragMode.CONTINUOUS_SCROLL
            }

            MotionEvent.ACTION_MOVE -> {
                if (suppressUntilUp) return false
                val ptrIdx = event.findPointerIndex(activePointerId)
                if (ptrIdx < 0) {
                    if (dragMode == DragMode.VERTICAL_EXPAND) {
                        val target = if (isExpandedLocked) 1f else 0f
                        resetGestureFlags()
                        snapExpandTo(target)
                        return true
                    }
                    if (dragMode == DragMode.CONTINUOUS_SCROLL) {
                        resetGestureFlags()
                        return true
                    }
                    if (event.pointerCount > 0) {
                        activePointerId = event.getPointerId(0)
                        val newRawX = pointerRawX(event, 0)
                        val newRawY = pointerRawY(event, 0)
                        downRawX = newRawX
                        downRawY = newRawY
                        lastRawX = newRawX
                        lastRawY = newRawY
                        prevObservedScrollY = nestedScrollView.scrollY
                        startedFromScroll = prevObservedScrollY > 0
                        startedExpandedLocked = isExpandedLocked
                        rawExpand = if (expandProgress > 1f) 1f + (expandProgress - 1f) / 0.32f else expandProgress
                        continuousScrollPos = prevObservedScrollY.toFloat()
                        canStartHorizontal = isPointInsideHorizontalScrollable(newRawX, newRawY)
                        resetVelocityTracker()
                        velocityTracker?.addMovement(event)
                    }
                    return false
                }

                velocityTracker?.addMovement(event)
                val rawX = pointerRawX(event, ptrIdx)
                val rawY = pointerRawY(event, ptrIdx)
                val stepDy = rawY - lastRawY
                val dx = rawX - downRawX
                val dy = rawY - downRawY
                val prevScrollY = nestedScrollView.scrollY
                if (prevScrollY != prevObservedScrollY) {
                    scrollMovedInGesture = true
                    prevObservedScrollY = prevScrollY
                }
                totalAbsDragY += abs(stepDy)

                if (dragMode == DragMode.HORIZONTAL_HISTORY) {
                    lastRawX = rawX
                    lastRawY = rawY
                    return false
                }

                var justEnteredExpand = false
                if (dragMode == DragMode.NONE) {
                    val minSlop = (touchSlop * 0.85f).coerceAtLeast(6f * density)
                    val alreadyScrolling = startedFromScroll || scrollMovedInGesture || totalAbsDragY > minSlop
                    if (!alreadyScrolling && abs(dx) < minSlop && abs(dy) < minSlop) {
                        lastRawX = rawX
                        lastRawY = rawY
                        return false
                    }
                    if (!startedExpandedLocked && !scrollMovedInGesture && canStartHorizontal &&
                        abs(dx) > minSlop && abs(dx) > abs(dy) * 1.10f
                    ) {
                        dragMode = DragMode.HORIZONTAL_HISTORY
                        lastRawX = rawX
                        lastRawY = rawY
                        return false
                    }

                    val atTop = prevScrollY <= 2
                    val draggingInExpanded = isExpandedLocked && abs(dy) > minSlop
                    val pullingDownAtTop = !isExpandedLocked &&
                        atTop &&
                        stepDy > 0f &&
                        (alreadyScrolling || dy > minSlop) &&
                        !canChildScrollUpAt(rawX, rawY)
                    val crossingTopFromScroll = !isExpandedLocked &&
                        !atTop &&
                        stepDy > 0f &&
                        stepDy >= prevScrollY &&
                        alreadyScrolling &&
                        !canChildScrollUpAt(rawX, rawY)

                    when {
                        draggingInExpanded -> {
                            enterVerticalExpand(event, initialOvershootPx = stepDy, fromScroll = false, dispatchCancel = dispatchCancel)
                            justEnteredExpand = true
                        }
                        pullingDownAtTop -> {
                            val fromScroll = startedFromScroll || scrollMovedInGesture
                            val overshoot = if (fromScroll) (stepDy - prevScrollY.toFloat()).coerceAtLeast(0f) else stepDy
                            enterVerticalExpand(event, initialOvershootPx = overshoot, fromScroll = fromScroll, dispatchCancel = dispatchCancel)
                            justEnteredExpand = true
                        }
                        crossingTopFromScroll -> {
                            val overshoot = (stepDy - prevScrollY.toFloat()).coerceAtLeast(0f)
                            enterVerticalExpand(event, initialOvershootPx = overshoot, fromScroll = true, dispatchCancel = dispatchCancel)
                            justEnteredExpand = true
                        }
                        else -> {
                            lastRawX = rawX
                            lastRawY = rawY
                            return false
                        }
                    }
                }

                if (dragMode == DragMode.CONTINUOUS_SCROLL) {
                    val nextPos = continuousScrollPos - stepDy
                    if (nextPos < 0f && !canChildScrollUpAt(rawX, rawY)) {
                        val overshootPx = -nextPos
                        continuousScrollPos = 0f
                        if (nestedScrollView.scrollY != 0) {
                            nestedScrollView.scrollTo(0, 0)
                        }
                        currentScrollY = 0
                        collapseProgress = 0f
                        startedFromScroll = true
                        startedExpandedLocked = false
                        openPhotoHapticFired = false
                        dragMode = DragMode.VERTICAL_EXPAND
                        val pullRange = 195f * density
                        rawExpand = overshootPx / pullRange
                        expandProgress = if (rawExpand > 1f) 1f + (rawExpand - 1f) * 0.32f else rawExpand
                        resetVelocityTracker()
                        velocityTracker?.addMovement(event)
                        applyState()
                    } else {
                        val maxScroll = getMaxScrollY().toFloat()
                        continuousScrollPos = nextPos.coerceIn(0f, maxScroll)
                        val targetScrollY = continuousScrollPos.toInt()
                        if (nestedScrollView.scrollY != targetScrollY) {
                            nestedScrollView.scrollTo(0, targetScrollY)
                        }
                    }
                    lastRawX = rawX
                    lastRawY = rawY
                    return true
                }

                if (dragMode == DragMode.VERTICAL_EXPAND) {
                    val pullRange = (if (startedExpandedLocked && isExpandedLocked) 165f else 195f) * density
                    if (!justEnteredExpand) {
                        rawExpand += stepDy / pullRange.coerceAtLeast(1f)
                    }
                    // Unbounded transition past neutral 0 straight into continuous scrolling & droplet collapse
                    if (rawExpand < 0f) {
                        val scrollDeltaPx = (-rawExpand) * pullRange
                        enterContinuousScroll(scrollDeltaPx)
                        lastRawX = rawX
                        lastRawY = rawY
                        return true
                    }
                    expandProgress = if (rawExpand > 1f) {
                        1f + (rawExpand - 1f) * 0.32f
                    } else {
                        rawExpand
                    }
                    if (isExpandedLocked && startedExpandedLocked && expandProgress >= 1.12f && !openPhotoHapticFired) {
                        openPhotoHapticFired = true
                        try {
                            photoCard.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                        } catch (_: Throwable) {}
                    } else if (expandProgress < 1.10f) {
                        openPhotoHapticFired = false
                    }
                    applyState()
                    lastRawX = rawX
                    lastRawY = rawY
                    return true
                }
                lastRawX = rawX
                lastRawY = rawY
                return false
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (suppressUntilUp) {
                    suppressUntilUp = false
                    return false
                }
                val wasCanceled = event.actionMasked == MotionEvent.ACTION_CANCEL
                val wasContinuousScroll = dragMode == DragMode.CONTINUOUS_SCROLL
                val wasExpanding = dragMode == DragMode.VERTICAL_EXPAND
                val wasFromScroll = startedFromScroll
                val wasStartedLocked = startedExpandedLocked
                val vy = if (activePointerId != MotionEvent.INVALID_POINTER_ID) {
                    velocityTracker?.addMovement(event)
                    velocityTracker?.computeCurrentVelocity(1000, maxFlingVelocity.toFloat())
                    velocityTracker?.getYVelocity(activePointerId) ?: 0f
                } else {
                    0f
                }
                resetGestureFlags()

                if (wasContinuousScroll) {
                    if (!wasCanceled && abs(vy) > minFlingVelocity && nestedScrollView.scrollY > 0) {
                        nestedScrollView.fling((-vy).toInt())
                    }
                    return true
                }

                if (wasExpanding) {
                    if (!wasCanceled && wasStartedLocked && isExpandedLocked &&
                        onOpenFullScreenPhoto != null && (expandProgress >= 1.12f || vy > 780f)
                    ) {
                        snapExpandTo(1f)
                        onOpenFullScreenPhoto.invoke()
                        return true
                    }
                    val target = when {
                        wasCanceled -> if (isExpandedLocked) 1f else 0f
                        isExpandedLocked -> if (expandProgress < 0.84f || vy < -320f) 0f else 1f
                        wasFromScroll -> if (expandProgress >= 0.34f || (vy > 900f && expandProgress >= 0.12f)) 1f else 0f
                        else -> if (expandProgress >= 0.34f || vy > 520f) 1f else 0f
                    }
                    snapExpandTo(target)
                    return true
                }
                if (isExpandedLocked && expandProgress < 0.99f) {
                    snapExpandTo(1f)
                }
                return false
            }
        }
        return false
    }

    private fun snapExpandTo(target: Float) {
        val clamped = target.coerceIn(0f, 1f)
        rawExpand = expandProgress
        expandValueHolder.value = expandProgress
        expandSpring.animateToFinalPosition(clamped)
    }

    private fun applyState() {
        if (!isAttached || isDisabled() || !geometryReady) return
        if (isNoPhotoModeActive) {
            // No avatar => no pull-to-expand / zoom; only the collapse droplet runs.
            onExpandProgressChanged?.invoke(0f)
            applyNoPhotoCollapseState(collapseProgress.coerceIn(0f, 1f))
            return
        }
        if (baseCardWidth <= 0f) return

        val eRaw = expandProgress
        val e = eRaw.coerceIn(0f, 1f)
        onExpandProgressChanged?.invoke(e)
        if (e > 0.001f) {
            applyExpandState(eRaw, e)
        } else {
            applyCollapseState(collapseProgress.coerceIn(0f, 1f))
        }
    }

    private fun applyNoPhotoCollapseState(c: Float) {
        val npName = noPhotoNameView ?: return
        val npStatus = noPhotoStatusView
        val row = noPhotoButtonsRow

        // Keep photo-only / expand-only visuals in their neutral state
        avatarFrameLayout?.setExpandToSquareFraction(0f)
        avatarFrameLayout?.setCollapseCircleFraction(0f)
        coverViews.forEach {
            it.translationY = 0f
            it.alpha = 1f
        }
        sheetBackground?.translationY = 0f
        headerStaticBlock.translationZ = baseHeaderTranslationZ
        nameView.translationZ = baseNameTranslationZ
        statusView.translationZ = baseStatusTranslationZ
        if (expandedCapsule.visibility != View.GONE) {
            expandedCapsule.setBlurAutoUpdate(false)
            expandedCapsule.alpha = 0f
            capsuleContent.alpha = 0f
            expandedCapsule.visibility = View.GONE
        }
        dropletOverlay.alpha = 0f
        clearPhotoRenderEffect()

        // Stage 1 (0.00..0.50): buttons tuck behind the text as name & status compress into a blurred clump.
        // Stage 2 (0.46..1.00): that blurred text clump lifts straight upward into the camera cutout like a photo droplet.
        val animC = (c / 0.58f).coerceIn(0f, 1f)
        val formT = smoothStep((animC / 0.50f).coerceIn(0f, 1f))
        val flyLinear = ((animC - 0.46f) / 0.54f).coerceIn(0f, 1f)
        val flyT = flyLinear * flyLinear * (3f - 2f * flyLinear)

        val holdCompensationY = currentScrollY * 0.42f * formT
        val dropletCenterX = noPhotoCenterX
        val dropletCenterY = noPhotoCenterY + holdCompensationY

        val dm = context.resources.displayMetrics
        val resolvedCutoutX = if (cutoutCenterXInWindow > 0f) cutoutCenterXInWindow else dm.widthPixels * 0.5f
        val resolvedCutoutY = if (cutoutCenterYInWindow > 0f) cutoutCenterYInWindow else (topInsetPx * 0.50f).coerceAtLeast(18f * density)
        val stretch = sin(flyLinear * PI.toFloat()) * 0.10f
        val pullT = smoothStep(((flyLinear - 0.35f) / 0.55f).coerceIn(0f, 1f))
        val pullPulse = sin(pullT * PI.toFloat())
        val flyScale = if (flyLinear <= 0f) 1f else lerp(1f, 0.24f, flyT)
        val clumpFadeOut = 1f - smoothStep(((animC - 0.80f) / 0.18f).coerceIn(0f, 1f))

        val dyToCutout = resolvedCutoutY - (noPhotoBaseCenterYInWindow - currentScrollY)
        val flyShiftY = (dyToCutout - holdCompensationY) * flyT
        val clumpCenterY = lerp(noPhotoCenterY, dropletCenterY, formT) + flyShiftY
        val nameStage1Y = lerp(noPhotoNameCenterY, dropletCenterY, formT)
        val statusStage1Y = lerp(noPhotoStatusCenterY, dropletCenterY + 4f * density * flyScale, formT)

        // 1. All buttons gather individually BEHIND the forming blurred text clump
        if (row != null) {
            row.elevation = 0f
            row.translationZ = 0f
            row.translationX = 0f
            row.translationY = 0f
            row.scaleX = 1f
            row.scaleY = 1f
            row.alpha = 1f
            row.isEnabled = animC < 0.25f
            if (row is ViewGroup && row.childCount > 0) {
                var anyBtnVisible = false
                for (i in 0 until row.childCount) {
                    val btnChild = row.getChildAt(i)
                    val stagger = i * 0.028f
                    val localT = smoothStep(((animC - stagger) / 0.42f).coerceIn(0f, 1f))
                    val btnCenterX = noPhotoButtonCentersX.getOrNull(i) ?: noPhotoCenterX
                    val btnCenterY = noPhotoButtonCentersY.getOrNull(i) ?: noPhotoCenterY
                    val dx = dropletCenterX - btnCenterX
                    val dy = dropletCenterY - btnCenterY
                    val alpha = (1f - ((animC - stagger) / 0.34f).coerceIn(0f, 1f))
                    btnChild.translationX = dx * localT
                    btnChild.translationY = dy * localT
                    val s = lerp(1f, 0.30f, localT)
                    btnChild.scaleX = s
                    btnChild.scaleY = s
                    btnChild.alpha = alpha
                    btnChild.visibility = if (alpha <= 0.01f) View.INVISIBLE else View.VISIBLE
                    if (alpha > 0.01f) anyBtnVisible = true
                }
                row.visibility = if (anyBtnVisible) View.VISIBLE else View.INVISIBLE
            }
        }

        // 2. Name & status compress into one tight blurred text clump IN FRONT of the buttons,
        //    then fly upward together into the camera cutout instead of forming a black dot.
        val hasRenderEffect = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        npName.translationZ = maxOf(baseNoPhotoNameTranslationZ, 14f * density)
        npName.pivotX = npName.width * 0.5f
        npName.pivotY = npName.height * 0.5f
        npName.translationX = (dropletCenterX - noPhotoNameCenterX) * formT
        npName.translationY = (nameStage1Y + flyShiftY) - noPhotoNameCenterY
        val nameScaleX = lerp(1f, 0.34f, formT) * flyScale * (1f - 0.10f * pullPulse)
        val nameScaleY = (lerp(1f, 0.62f, formT) * flyScale) + (stretch + 0.055f * pullPulse) * flyLinear
        npName.scaleX = nameScaleX
        npName.scaleY = nameScaleY
        val nameAlpha = if (hasRenderEffect) {
            clumpFadeOut
        } else {
            lerp(1f, 0.55f, formT) * clumpFadeOut
        }
        npName.alpha = nameAlpha
        npName.visibility = if (nameAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE

        if (npStatus != null) {
            npStatus.translationZ = maxOf(baseNoPhotoStatusTranslationZ, 13f * density)
            npStatus.pivotX = npStatus.width * 0.5f
            npStatus.pivotY = npStatus.height * 0.5f
            npStatus.translationX = (dropletCenterX - noPhotoStatusCenterX) * formT
            npStatus.translationY = (statusStage1Y + flyShiftY) - noPhotoStatusCenterY
            val statusScaleX = lerp(1f, 0.32f, formT) * flyScale * (1f - 0.10f * pullPulse)
            val statusScaleY = (lerp(1f, 0.56f, formT) * flyScale) + (stretch + 0.05f * pullPulse) * flyLinear
            npStatus.scaleX = statusScaleX
            npStatus.scaleY = statusScaleY
            val statusBaseAlpha = if (hasRenderEffect) lerp(1f, 0.72f, formT) else lerp(1f, 0.42f, formT)
            val statusAlpha = statusBaseAlpha * clumpFadeOut
            npStatus.alpha = statusAlpha
            npStatus.visibility = if (statusAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE
        }

        if (animC > 0.04f) {
            val blurT = smoothStep(((animC - 0.04f) / 0.56f).coerceIn(0f, 1f))
            val flyBlurBoost = 4f * density * flyT
            applyNoPhotoTextBlur(
                nameRadius = blurT * 10f * density + flyBlurBoost,
                statusRadius = blurT * 11f * density + flyBlurBoost
            )
        } else {
            applyNoPhotoTextBlur(0f, 0f)
        }

        // 3. Soft tinted meniscus bridges the flying blurred text clump into the camera cutout
        headerStaticBlock.getLocationInWindow(tempWindowLoc)
        val noPhotoDropWinX = tempWindowLoc[0] + noPhotoLayoutLeft + dropletCenterX
        val noPhotoDropWinY = tempWindowLoc[1] + noPhotoLayoutTop + clumpCenterY
        val clumpHalfW = (npName.width * 0.5f * npName.scaleX).coerceIn(6f * density, 28f * density)
        val clumpHalfH = (npName.height * 0.5f * npName.scaleY).coerceIn(5f * density, 20f * density)
        cameraMergeBridge.updateState(
            anchorWinX = resolvedCutoutX,
            anchorWinY = resolvedCutoutY,
            dropWinX = noPhotoDropWinX,
            dropWinY = noPhotoDropWinY,
            dropRadiusX = clumpHalfW * 0.68f,
            dropRadiusY = clumpHalfH * 0.72f,
            flyLinear = flyLinear,
            collapseT = animC,
            isNoPhoto = true
        )

        // 4. Bottom content smoothly rises to fill the empty header space
        val collapseFillPx = (noPhotoBlockHeight * 0.55f).coerceIn(56f * density, 132f * density)
        val contentLiftY = -collapseFillPx * smoothStep((c / 0.72f).coerceIn(0f, 1f))
        contentSection?.translationY = contentLiftY
        sheetBackground?.translationY = contentLiftY * 0.55f
    }

    private fun applyCollapseState(c: Float) {
        // Reset expand-only visuals
        avatarFrameLayout?.setExpandToSquareFraction(0f)
        // Suppress photoCard's hardware elevation shadow throughout collapse so no dark
        // rectangular trail ever smears behind the shrinking/flying avatar shape, while
        // keeping photoCard's translationZ strictly ABOVE the receding buttons and labels.
        leftButtonsColumn.elevation = 0f
        leftButtonsColumn.translationZ = 0f
        nameView.translationZ = 0f
        statusView.translationZ = 0f
        if (c > 0.002f) {
            photoCard.elevation = 0f
            photoCard.translationZ = maxOf(basePhotoCardTranslationZ, 14f * density)
            photoCardShadowSuppressed = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                photoCard.outlineSpotShadowColor = Color.TRANSPARENT
                photoCard.outlineAmbientShadowColor = Color.TRANSPARENT
            }
            if (!isCustomOutlineActive || photoCard.clipToOutline) {
                photoCard.outlineProvider = dynamicOutlineProvider
                photoCard.clipToOutline = false
                isCustomOutlineActive = true
            }
            photoCard.invalidateOutline()
        } else {
            restorePhotoOutline()
            photoCard.elevation = basePhotoElevation
            photoCard.translationZ = maxOf(basePhotoCardTranslationZ, 14f * density)
        }
        coverViews.forEach {
            it.translationY = 0f
            it.alpha = 1f
        }
        sheetBackground?.translationY = 0f
        contentSection?.translationY = 0f
        headerStaticBlock.translationZ = baseHeaderTranslationZ
        if (expandedCapsule.visibility != View.GONE) {
            expandedCapsule.setBlurAutoUpdate(false)
            expandedCapsule.alpha = 0f
            capsuleContent.alpha = 0f
            expandedCapsule.visibility = View.GONE
        }

        // Two-stage collapse:
        // Stage 1 (0.00..0.50): buttons/name gather in, avatar forms a round dark-frosted droplet dead-center.
        // Stage 2 (0.44..0.96): formed droplet launches straight upward, connects via liquid bridge, and flows into the camera cutout.
        val formT = smoothStep((c / 0.50f).coerceIn(0f, 1f))
        val flyLinear = ((c - 0.44f) / 0.52f).coerceIn(0f, 1f)
        val flyT = flyLinear * flyLinear * (3f - 2f * flyLinear)

        // Live parent-to-window coordinates eliminate any drift from stale padding/inset captures.
        val parentView = photoCard.parent as? View
        parentView?.getLocationInWindow(tempWindowLoc)
        val liveShapeCenterXInParent = photoCard.left + baseShapeCenterLocalX
        val liveShapeCenterYInParent = photoCard.top + baseShapeCenterLocalY
        val dm = context.resources.displayMetrics
        val resolvedCutoutX = if (cutoutCenterXInWindow > 0f) cutoutCenterXInWindow else dm.widthPixels * 0.5f
        val resolvedCutoutY = if (cutoutCenterYInWindow > 0f) cutoutCenterYInWindow else (topInsetPx * 0.50f).coerceAtLeast(18f * density)
        val centerCorrectionX = if (parentView != null && parentView.width > 0) {
            (resolvedCutoutX - tempWindowLoc[0]) - liveShapeCenterXInParent
        } else {
            (baseParentWidth * 0.5f) - liveShapeCenterXInParent
        }

        // 1. All 4 buttons individually fly straight into the forming droplet's exact (cx, cy) center!
        val holdCompensationY = currentScrollY * 0.42f * formT
        val dropletCenterX = liveShapeCenterXInParent + centerCorrectionX * formT
        val dropletCenterY = liveShapeCenterYInParent + holdCompensationY

        leftButtonsColumn.translationX = 0f
        leftButtonsColumn.translationY = 0f
        leftButtonsColumn.scaleX = 1f
        leftButtonsColumn.scaleY = 1f
        leftButtonsColumn.alpha = 1f
        leftButtonsColumn.isEnabled = c < 0.25f

        if (leftButtonsColumn is ViewGroup && leftButtonsColumn.childCount > 0) {
            var anyBtnVisible = false
            for (i in 0 until leftButtonsColumn.childCount) {
                val btnChild = leftButtonsColumn.getChildAt(i)
                val stagger = i * 0.028f
                val localT = smoothStep(((c - stagger) / 0.42f).coerceIn(0f, 1f))
                val btnCenterY = buttonNeutralCentersY.getOrNull(i) ?: baseCardCenterYInParent
                val dx = (dropletCenterX - baseLeftColCenterXInParent)
                val dy = (dropletCenterY - btnCenterY)
                val alpha = (1f - ((c - stagger) / 0.36f).coerceIn(0f, 1f))
                btnChild.translationX = dx * localT
                btnChild.translationY = dy * localT
                val s = lerp(1f, 0.30f, localT)
                btnChild.scaleX = s
                btnChild.scaleY = s
                btnChild.alpha = alpha
                btnChild.visibility = if (alpha <= 0.01f) View.INVISIBLE else View.VISIBLE
                if (alpha > 0.01f) anyBtnVisible = true
            }
            leftButtonsColumn.visibility = if (anyBtnVisible) View.VISIBLE else View.INVISIBLE
        } else {
            val btnAlpha = (1f - (c / 0.36f).coerceIn(0f, 1f))
            leftButtonsColumn.translationX = (dropletCenterX - baseLeftColCenterXInParent) * formT
            leftButtonsColumn.alpha = btnAlpha
            leftButtonsColumn.visibility = if (btnAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE
        }

        editCoverButton?.let { btn ->
            val editAlpha = (1f - (c / 0.34f).coerceIn(0f, 1f))
            btn.translationX = 0f
            btn.scaleX = 1f - 0.30f * formT
            btn.scaleY = 1f - 0.30f * formT
            btn.alpha = editAlpha
            btn.visibility = if (editAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE
            btn.isEnabled = c < 0.25f
        }

        // 2. Name & status glide precisely straight into the forming droplet center
        val nameCenterY = baseNameTopInParent + baseNameHeight * 0.5f
        val nameDeltaY = dropletCenterY - nameCenterY
        val nameAlpha = (1f - (c / 0.42f).coerceIn(0f, 1f))
        nameView.translationY = nameDeltaY * formT
        nameView.scaleX = lerp(1f, 0.42f, formT)
        nameView.scaleY = lerp(1f, 0.42f, formT)
        nameView.alpha = nameAlpha
        nameView.visibility = if (nameAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE

        val statusCenterY = baseStatusTopInParent + baseStatusHeight * 0.5f
        val statusDeltaY = dropletCenterY - statusCenterY
        val statusAlpha = (1f - (c / 0.38f).coerceIn(0f, 1f))
        statusView.translationY = statusDeltaY * formT
        statusView.scaleX = lerp(1f, 0.38f, formT)
        statusView.scaleY = lerp(1f, 0.38f, formT)
        statusView.alpha = statusAlpha
        statusView.visibility = if (statusAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE

        // 3. Stage 1 holds avatar gently while morphing any frame shape into a circle.
        //    Stage 2 launches the droplet directly into the exact live cutout (X, Y) in window.
        val currentUnshiftedCenterY = if (parentView != null) {
            tempWindowLoc[1] + liveShapeCenterYInParent
        } else {
            baseShapeCenterYInWindow - currentScrollY
        }
        val dyToCutout = resolvedCutoutY - currentUnshiftedCenterY
        val dropletY = lerp(holdCompensationY, dyToCutout, flyT)

        val stretch = sin(flyLinear * PI.toFloat()) * 0.065f
        val pullT = smoothStep(((flyLinear - 0.35f) / 0.55f).coerceIn(0f, 1f))
        val pullPulse = sin(pullT * PI.toFloat())
        val dropletScaleX = if (flyLinear <= 0f) {
            lerp(1f, 0.28f, formT)
        } else {
            lerp(0.28f, 0.075f, flyT) * (1f - 0.10f * pullPulse)
        }
        val dropletScaleY = if (flyLinear <= 0f) {
            lerp(1f, 0.28f, formT)
        } else {
            lerp(0.28f, 0.085f, flyT) + stretch + 0.055f * pullPulse
        }

        photoCard.pivotX = baseShapeCenterLocalX
        photoCard.pivotY = baseShapeCenterLocalY
        photoCard.translationX = centerCorrectionX * formT
        photoCard.translationY = dropletY
        photoCard.scaleX = dropletScaleX
        photoCard.scaleY = dropletScaleY
        photoCard.alpha = (1f - ((c - 0.80f) / 0.17f).coerceIn(0f, 1f))
        photoCard.visibility = if (photoCard.alpha <= 0.01f) View.INVISIBLE else View.VISIBLE
        val strictlyDefault = c <= 0.005f && currentScrollY <= 1 && !isExpandedLocked && expandProgress <= 0.005f
        photoCard.isClickable = strictlyDefault
        photoCard.isLongClickable = strictlyDefault

        // Smooth per-shape morph from ANY M3E silhouette into a true circle BEFORE computing
        // the exact live droplet ellipse radii for the camera merge bridge.
        val roundT = smoothStep((c / 0.56f).coerceIn(0f, 1f))
        avatarFrameLayout?.setCollapseCircleFraction(roundT)

        val localDropRadius = avatarFrameLayout?.getCollapseCircleRadius(roundT)
            ?.takeIf { it > 0.5f }
            ?: (min(baseCardWidth, baseCardHeight) * 0.5f)
        val dropWinX = if (parentView != null) {
            tempWindowLoc[0] + liveShapeCenterXInParent + photoCard.translationX
        } else {
            resolvedCutoutX
        }
        val dropWinY = currentUnshiftedCenterY + photoCard.translationY
        val dropRadiusX = localDropRadius * dropletScaleX
        val dropRadiusY = localDropRadius * dropletScaleY
        cameraMergeBridge.updateState(
            anchorWinX = resolvedCutoutX,
            anchorWinY = resolvedCutoutY,
            dropWinX = dropWinX,
            dropWinY = dropWinY,
            dropRadiusX = dropRadiusX,
            dropRadiusY = dropRadiusY,
            flyLinear = flyLinear,
            collapseT = c,
            isNoPhoto = false
        )

        avatarCounter?.let { counter ->
            if (counter.visibility == View.VISIBLE) {
                counter.animate().cancel()
                counter.scaleX = 1f
                counter.scaleY = 1f
                counter.translationY = 0f
                counter.alpha = (1f - (c / 0.28f).coerceIn(0f, 1f))
            }
        }

        if (c > 0.04f) {
            applyDropletBlur(c)
            val connectDarken = smoothStep(((flyLinear - 0.45f) / 0.52f).coerceIn(0f, 1f))
            val softDarken = connectDarken * connectDarken
            dropletOverlay.alpha = lerp(formT * 0.22f, lerp(0.42f, 0.86f, softDarken), flyT)
        } else {
            clearPhotoRenderEffect()
            dropletOverlay.alpha = 0f
        }

        // 4. Bottom content smoothly rises to fill the empty space behind the hidden header elements
        val collapseFillPx = (baseCardHeight * 0.52f).coerceIn(84f * density, 132f * density)
        val contentLiftY = -collapseFillPx * smoothStep((c / 0.72f).coerceIn(0f, 1f))
        contentSection?.translationY = contentLiftY
        sheetBackground?.translationY = contentLiftY * 0.55f
    }

    private fun applyExpandState(eRaw: Float, e: Float) {
        val easedE = smoothStep(e)

        // Ensure normal visibility on expand
        photoCard.visibility = View.VISIBLE
        clearPhotoRenderEffect()
        dropletOverlay.alpha = 0f
        cameraMergeBridge.hide()
        headerStaticBlock.translationZ = maxOf(baseHeaderTranslationZ, 24f * density)

        // 1. All 4 buttons slide calmly outward to the sides with subtle stagger
        val sideExitDist = (baseLeftColWidth.coerceAtLeast(92f * density) + 32f * density)
        val btnAlpha = (1f - e * 2.1f).coerceIn(0f, 1f)
        leftButtonsColumn.translationX = -sideExitDist * easedE
        leftButtonsColumn.translationY = 0f
        leftButtonsColumn.scaleX = 1f - 0.08f * easedE
        leftButtonsColumn.scaleY = 1f - 0.08f * easedE
        leftButtonsColumn.alpha = btnAlpha
        leftButtonsColumn.visibility = if (btnAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE
        leftButtonsColumn.isEnabled = e < 0.25f
        resetButtonChildren()

        editCoverButton?.let { btn ->
            val editAlpha = (1f - e * 2.2f).coerceIn(0f, 1f)
            btn.translationX = 64f * density * easedE
            btn.scaleX = 1f - 0.08f * easedE
            btn.scaleY = 1f - 0.08f * easedE
            btn.alpha = editAlpha
            btn.visibility = if (editAlpha <= 0.01f) View.INVISIBLE else View.VISIBLE
            btn.isEnabled = e < 0.25f
        }

        // 2. Cover/banner glides smoothly upward; never pull lower content up in expand mode.
        val coverHideDist = 140f * density
        coverViews.forEach { cv ->
            cv.translationY = -coverHideDist * easedE
            cv.alpha = (1f - e * 1.5f).coerceIn(0f, 1f)
        }
        sheetBackground?.translationY = 0f

        // 3. Center expanded avatar horizontally with EQUAL 12dp side margins!
        val screenW = (nestedScrollView.width.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels).toFloat()
        val screenH = (nestedScrollView.height.takeIf { it > 0 } ?: context.resources.displayMetrics.heightPixels).toFloat()
        val sideMargin = 12f * density
        val maxExpandedSize = min(screenW - sideMargin * 2f, screenH * 0.44f)
        val targetScale = (maxExpandedSize / baseCardWidth).coerceAtLeast(1.0f)
        val rubber = (eRaw - 1f).coerceAtLeast(0f) * 0.16f
        val currentScale = lerp(1f, targetScale, easedE) + rubber

        val centerCorrectionX = (baseParentWidth * 0.5f) - baseCardCenterXInParent
        val desiredTopInWindow = topInsetPx + 14f * density
        val topLift = (desiredTopInWindow - baseCardTopInWindow)

        photoCard.pivotX = baseCardWidth * 0.5f
        photoCard.pivotY = 0f
        photoCard.translationX = centerCorrectionX * easedE
        photoCard.translationY = topLift * easedE
        photoCard.scaleX = currentScale
        photoCard.scaleY = currentScale
        photoCard.alpha = 1f
        // Disable avatar click/long-click whenever expanded so avatar actions only open from default state
        photoCard.isClickable = false
        photoCard.isLongClickable = false

        // Smoothly bloom any custom M3E avatar frame shape into the default rounded square (28dp).
        // The exact expansion scale is computed inside AvatarFrameLayout from the real frame path
        // (inscribed radius -> covers the rounded-square clip completely, no gaps at corners).
        avatarFrameLayout?.setCollapseCircleFraction(0f)
        avatarFrameLayout?.setExpandToSquareFraction(easedE)
        // Only cast the expanded card's shadow once the morph has fully settled into the
        // rounded square; while transitioning the outline does not match the avatar shape.
        applyRoundedOutline(
            (28f * density) / currentScale,
            suppressShadow = e < 0.999f
        )

        // Keep avatar counter at its exact default physical size (counter-scaled against photoCard zoom)
        // and always visible when shown so it never grows huge or disappears.
        avatarCounter?.let { counter ->
            if (counter.visibility == View.VISIBLE) {
                counter.animate().cancel()
                val invScale = if (currentScale > 0.01f) 1f / currentScale else 1f
                counter.pivotX = counter.width * 0.5f
                counter.pivotY = 0f
                counter.scaleX = invScale
                counter.scaleY = invScale
                counter.translationY = 0f
                counter.alpha = 1f
            }
        }

        // Only push lower content down when the expanded avatar would actually overlap it
        // (e.g. PersonInformationActivity tabs bar right under the shorter 96dp header).
        val parentLeft = (photoCard.parent as? View)?.left?.toFloat() ?: 0f
        val parentTop = (photoCard.parent as? View)?.top?.toFloat() ?: 0f
        val expandedBottomInHeader = parentTop + photoCard.top + topLift * easedE + (baseCardHeight * currentScale)
        val expandedBottomInScroll = headerStaticBlock.top + expandedBottomInHeader
        val contentTopInScroll = contentSection?.top?.toFloat() ?: 0f
        contentSection?.translationY = if (contentTopInScroll > 0f) {
            (expandedBottomInScroll + 12f * density - contentTopInScroll).coerceAtLeast(0f)
        } else {
            0f
        }

        // 4. Visible smooth glide of Name & Status IN FRONT of the avatar straight INTO the frosted capsule!
        val capsuleHeight = cachedCapsuleHeight.takeIf { it > 0 }?.toFloat() ?: (46f * density)
        val capsuleTargetTopInHeader = expandedBottomInHeader - capsuleHeight - 14f * density
        val capsuleTargetCenterInParent = (capsuleTargetTopInHeader - parentTop) + capsuleHeight * 0.5f

        val textFrontZ = expandedCapsule.elevation + expandedCapsule.translationZ + 2f * density
        nameView.translationZ = maxOf(baseNameTranslationZ, textFrontZ - nameView.elevation)
        statusView.translationZ = maxOf(baseStatusTranslationZ, textFrontZ - statusView.elevation)

        val capsuleAlpha = smoothStep(((e - 0.16f) / 0.42f).coerceIn(0f, 1f))
        if (capsuleAlpha > 0.005f && cachedCapsuleWidth > 0 && cachedCapsuleHeight > 0) {
            if (expandedCapsule.visibility != View.VISIBLE) {
                syncCapsuleText()
                expandedCapsule.visibility = View.VISIBLE
                expandedCapsule.setBlurAutoUpdate(true)
            }
            if (expandedCapsule.width != cachedCapsuleWidth || expandedCapsule.height != cachedCapsuleHeight) {
                expandedCapsule.layout(0, 0, cachedCapsuleWidth, cachedCapsuleHeight)
            }
            val headerW = headerStaticBlock.width.takeIf { it > 0 }?.toFloat() ?: screenW
            val avatarCenterXInHeader = parentLeft + baseCardCenterXInParent + centerCorrectionX * easedE

            expandedCapsule.translationX = (avatarCenterXInHeader - cachedCapsuleWidth * 0.5f)
                .coerceIn(16f * density, (headerW - cachedCapsuleWidth - 16f * density).coerceAtLeast(16f * density))
            expandedCapsule.translationY = capsuleTargetTopInHeader
            val cScale = lerp(0.86f, 1f, capsuleAlpha)
            expandedCapsule.scaleX = cScale
            expandedCapsule.scaleY = cScale
            expandedCapsule.alpha = capsuleAlpha
            expandedCapsule.invalidate()
        } else {
            expandedCapsule.setBlurAutoUpdate(false)
            expandedCapsule.alpha = 0f
            capsuleContent.alpha = 0f
            expandedCapsule.visibility = View.GONE
        }

        val nameOffsetInCapsule = if (capsuleNameText.height > 0 && expandedCapsule.height > 0) {
            (capsuleContent.top + capsuleNameText.top + capsuleNameText.height * 0.5f) - capsuleHeight * 0.5f
        } else {
            -9f * density
        }
        val statusOffsetInCapsule = if (capsuleStatusText.visibility == View.VISIBLE && capsuleStatusText.height > 0 && expandedCapsule.height > 0) {
            (capsuleContent.top + capsuleStatusText.top + capsuleStatusText.height * 0.5f) - capsuleHeight * 0.5f
        } else {
            12f * density
        }

        val nameNeutralCenterY = baseNameTopInParent + baseNameHeight * 0.5f
        val statusNeutralCenterY = baseStatusTopInParent + baseStatusHeight * 0.5f
        val targetNameCenterY = capsuleTargetCenterInParent + nameOffsetInCapsule
        val targetStatusCenterY = capsuleTargetCenterInParent + statusOffsetInCapsule

        val moveT = smoothStep((e / 0.82f).coerceIn(0f, 1f))
        // Clean handoff once the real text has settled onto the frosted capsule (zero ghosting)
        val handoffT = smoothStep(((e - 0.56f) / 0.28f).coerceIn(0f, 1f))
        val textCrossfade = 1f - handoffT
        capsuleContent.alpha = handoffT

        nameView.translationY = (targetNameCenterY - nameNeutralCenterY) * moveT
        nameView.scaleX = lerp(1f, 0.71f, moveT)
        nameView.scaleY = lerp(1f, 0.71f, moveT)
        nameView.alpha = textCrossfade
        nameView.visibility = if (textCrossfade <= 0.01f) View.INVISIBLE else View.VISIBLE

        statusView.translationY = (targetStatusCenterY - statusNeutralCenterY) * moveT
        statusView.scaleX = lerp(1f, 0.86f, moveT)
        statusView.scaleY = lerp(1f, 0.86f, moveT)
        statusView.alpha = textCrossfade
        statusView.visibility = if (textCrossfade <= 0.01f) View.INVISIBLE else View.VISIBLE
    }

    private fun applyRoundedOutline(radiusPx: Float, suppressShadow: Boolean = false) {
        currentClipRadiusPx = radiusPx
        photoCardShadowSuppressed = suppressShadow
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val shadowColor = if (suppressShadow) Color.TRANSPARENT else Color.BLACK
            photoCard.outlineSpotShadowColor = shadowColor
            photoCard.outlineAmbientShadowColor = shadowColor
        }
        if (!isCustomOutlineActive || !photoCard.clipToOutline) {
            photoCard.outlineProvider = dynamicOutlineProvider
            photoCard.clipToOutline = true
            isCustomOutlineActive = true
        }
        photoCard.invalidateOutline()
    }

    private fun restorePhotoOutline() {
        photoCard.elevation = basePhotoElevation
        photoCard.translationZ = maxOf(basePhotoCardTranslationZ, 14f * density)
        if (isCustomOutlineActive) {
            photoCard.outlineProvider = basePhotoOutlineProvider
            photoCard.clipToOutline = basePhotoClipToOutline
            isCustomOutlineActive = false
            photoCardShadowSuppressed = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                photoCard.outlineSpotShadowColor = basePhotoSpotShadowColor
                photoCard.outlineAmbientShadowColor = basePhotoAmbientShadowColor
            }
            photoCard.invalidateOutline()
        }
    }

    private fun applyDropletBlur(collapse: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val radius = if (collapse <= 0.12f) {
            0f
        } else {
            smoothStep(((collapse - 0.12f) / 0.80f).coerceIn(0f, 1f)) * (14f * density)
        }
        if (abs(radius - lastAppliedBlurRadius) < 0.75f) return
        lastAppliedBlurRadius = radius
        val effect = if (radius <= 0.5f) {
            null
        } else {
            RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
        }
        // Apply the blur to the content INSIDE AvatarFrameLayout so its exact frame path
        // (and strict collapse circle clip) masks the blurred layer; never on the
        // rectangular wrapper/photoCard, which would leak a square haze around the shape.
        avatarContentViews.forEach { it.setRenderEffect(effect) }
        avatarBlurTarget?.setRenderEffect(null)
        photoCard.setRenderEffect(null)
    }

    private fun applyNoPhotoTextBlur(nameRadius: Float, statusRadius: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val npName = noPhotoNameView
        if (npName != null && abs(nameRadius - lastNoPhotoNameBlurRadius) >= 0.75f) {
            lastNoPhotoNameBlurRadius = nameRadius
            npName.setRenderEffect(
                if (nameRadius <= 0.5f) null
                else RenderEffect.createBlurEffect(nameRadius, nameRadius, Shader.TileMode.DECAL)
            )
        }
        val npStatus = noPhotoStatusView
        if (npStatus != null && abs(statusRadius - lastNoPhotoStatusBlurRadius) >= 0.75f) {
            lastNoPhotoStatusBlurRadius = statusRadius
            npStatus.setRenderEffect(
                if (statusRadius <= 0.5f) null
                else RenderEffect.createBlurEffect(statusRadius, statusRadius, Shader.TileMode.DECAL)
            )
        }
    }

    private fun clearPhotoRenderEffect() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            avatarContentViews.forEach { it.setRenderEffect(null) }
            avatarBlurTarget?.setRenderEffect(null)
            photoCard.setRenderEffect(null)
            noPhotoNameView?.setRenderEffect(null)
            noPhotoStatusView?.setRenderEffect(null)
        }
        lastAppliedBlurRadius = 0f
        lastNoPhotoNameBlurRadius = 0f
        lastNoPhotoStatusBlurRadius = 0f
    }

    private fun resetButtonChildren(container: View?) {
        if (container is ViewGroup) {
            for (i in 0 until container.childCount) {
                container.getChildAt(i).apply {
                    translationX = 0f
                    translationY = 0f
                    scaleX = 1f
                    scaleY = 1f
                    alpha = 1f
                    visibility = View.VISIBLE
                }
            }
        }
    }

    private fun resetButtonChildren() {
        resetButtonChildren(leftButtonsColumn)
        resetButtonChildren(noPhotoButtonsRow)
    }

    private fun resetViews() {
        resetButtonChildren()
        avatarCounter?.let { counter ->
            counter.animate().cancel()
            counter.scaleX = 1f
            counter.scaleY = 1f
            counter.translationY = 0f
            if (counter.visibility == View.VISIBLE) {
                counter.alpha = 1f
            }
        }
        leftButtonsColumn.apply {
            visibility = View.VISIBLE
            translationX = 0f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
            isEnabled = true
            elevation = baseLeftColElevation
            translationZ = baseLeftColTranslationZ
        }
        noPhotoButtonsRow?.apply {
            visibility = View.VISIBLE
            translationX = 0f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
            isEnabled = true
            elevation = baseNoPhotoButtonsElevation
            translationZ = baseNoPhotoButtonsTranslationZ
        }
        noPhotoNameView?.apply {
            visibility = View.VISIBLE
            translationX = 0f
            translationY = 0f
            translationZ = baseNoPhotoNameTranslationZ
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
        noPhotoStatusView?.apply {
            visibility = View.VISIBLE
            translationX = 0f
            translationY = 0f
            translationZ = baseNoPhotoStatusTranslationZ
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
        editCoverButton?.apply {
            visibility = View.VISIBLE
            translationX = 0f
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
            isEnabled = true
        }
        nameView.apply {
            visibility = View.VISIBLE
            translationY = 0f
            translationZ = baseNameTranslationZ
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
        statusView.apply {
            visibility = View.VISIBLE
            translationY = 0f
            translationZ = baseStatusTranslationZ
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
        photoCard.apply {
            visibility = View.VISIBLE
            pivotX = width * 0.5f
            pivotY = height * 0.5f
            translationX = 0f
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
            isClickable = true
            isLongClickable = true
            translationZ = basePhotoCardTranslationZ
        }
        avatarFrameLayout?.setExpandToSquareFraction(0f)
        avatarFrameLayout?.setCollapseCircleFraction(0f)
        coverViews.forEach {
            it.translationY = 0f
            it.alpha = 1f
        }
        sheetBackground?.translationY = 0f
        contentSection?.translationY = 0f
        headerStaticBlock.translationZ = baseHeaderTranslationZ
        dropletOverlay.alpha = 0f
        cameraMergeBridge.hide()
        expandedCapsule.setBlurAutoUpdate(false)
        expandedCapsule.alpha = 0f
        capsuleContent.alpha = 0f
        expandedCapsule.visibility = View.GONE
    }

    private fun findFirstTextView(group: ViewGroup): TextView? {
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child is TextView) return child
            if (child is ViewGroup) {
                findFirstTextView(child)?.let { return it }
            }
        }
        return null
    }

    private fun resetVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = VelocityTracker.obtain()
    }

    private fun releaseVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smoothStep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
}
