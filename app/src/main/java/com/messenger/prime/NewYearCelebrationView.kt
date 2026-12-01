package com.messenger.prime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.core.graphics.toColorInt
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.messenger.prime.shapes.M3EShapes
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class NewYearCelebrationView(
    context: Context,
    private val onDismissed: () -> Unit
) : FrameLayout(context) {

    private val canvasView: FireworksAndConfettiCanvasView
    private var isClosing = false

    init {
        id = R.id.winter_new_year_overlay
        tag = "do_not_tint"
        clipChildren = false
        clipToPadding = false
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO

        canvasView = FireworksAndConfettiCanvasView(context) {
            if (!isClosing) {
                isClosing = true
            }
            post { onDismissed() }
        }
        addView(
            canvasView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean = false

    override fun dispatchTouchEvent(event: MotionEvent?): Boolean = false

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        playEntrance()
    }

    override fun onDetachedFromWindow() {
        canvasView.stopCelebration()
        super.onDetachedFromWindow()
    }

    fun setAnimationPaused(paused: Boolean) {
        canvasView.setPaused(paused)
    }

    private fun playEntrance() {
        if (PrimeTransitions.areAnimationsDisabled(context)) {
            post { onDismissed() }
            return
        }
        isClosing = false
        canvasView.startCelebration()
    }

    fun dismissSmoothly() {
        if (isClosing) return
        isClosing = true
        canvasView.beginFadeOut()
    }

    private class FireworksAndConfettiCanvasView(
        context: Context,
        private val onFinished: () -> Unit
    ) : View(context) {

        private data class Rocket(
            var x: Float,
            var y: Float,
            var vx: Float,
            var vy: Float,
            val targetY: Float,
            val color: Int,
            val trailX: FloatArray = FloatArray(7),
            val trailY: FloatArray = FloatArray(7),
            var trailCount: Int = 0
        )

        private data class Spark(
            var x: Float,
            var y: Float,
            var prevX: Float,
            var prevY: Float,
            var vx: Float,
            var vy: Float,
            val color: Int,
            var life: Float,
            val maxLife: Float,
            val sizePx: Float
        )

        private data class Confetti(
            var x: Float,
            var y: Float,
            var vy: Float,
            var vx: Float,
            var swayPhase: Float,
            var swayFreq: Float,
            var rotation: Float,
            var rotSpeed: Float,
            var flipPhase: Float,
            var flipSpeed: Float,
            var widthPx: Float,
            var heightPx: Float,
            val color: Int,
            val shapeIndex: Int,
            val isShape: Boolean
        )

        private val palette = intArrayOf(
            "#FACC15".toColorInt(),
            "#38BDF8".toColorInt(),
            "#FB7185".toColorInt(),
            "#34D399".toColorInt(),
            "#C084FC".toColorInt(),
            "#FDBA74".toColorInt()
        )

        private val m3eShapes: List<Path> by lazy {
            listOf(
                M3EShapes.flower,
                M3EShapes.puffyDiamond,
                M3EShapes.cookie4Sided
            ).map { it.toNormalizedPath() }
        }

        private val vibrator: Vibrator? by lazy {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    manager?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            } catch (_: Throwable) {
                null
            }
        }

        private val hapticsCalendar: Calendar = Calendar.getInstance()
        private var lastHapticUptimeMs: Long = 0L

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

        private val rockets = ArrayList<Rocket>(6)
        private val sparks = ArrayList<Spark>(320)
        private val confetti = ArrayList<Confetti>(60)

        private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val confettiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val rectTemp = RectF()

        private var isRunning = false
        private var isPaused = false
        private var isFadingOut = false
        private var globalFade = 1f
        private var swayTime = 0f
        private var rocketCooldownSec = 0.08f
        private var lastFrameMs = 0L
        private var confettiInitialized = false

        private val frameRunnable = object : Runnable {
            override fun run() {
                if (!isRunning || isPaused || !isAttachedToWindow) return
                val now = SystemClock.uptimeMillis()
                val dt = if (lastFrameMs == 0L) 0.016f
                else ((now - lastFrameMs) / 1000f).coerceIn(0.001f, 0.045f)
                lastFrameMs = now

                if (width > 0 && height > 0) {
                    step(dt)
                    invalidate()
                }
                if (isRunning && !isPaused) {
                    postOnAnimation(this)
                }
            }
        }

        init {
            isClickable = false
            isFocusable = false
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            setWillNotDraw(false)
        }

        override fun onTouchEvent(event: MotionEvent?): Boolean = false

        override fun dispatchTouchEvent(event: MotionEvent?): Boolean = false

        private fun isFireworkHapticsWindow(): Boolean {
            hapticsCalendar.timeInMillis = System.currentTimeMillis()
            return hapticsCalendar.get(Calendar.MONTH) == Calendar.JANUARY &&
                hapticsCalendar.get(Calendar.DAY_OF_MONTH) == 1 &&
                hapticsCalendar.get(Calendar.HOUR_OF_DAY) == 0 &&
                hapticsCalendar.get(Calendar.MINUTE) == 0
        }

        @SuppressLint("MissingPermission")
        private fun triggerFireworkHaptic(durationMs: Long, amplitude: Int) {
            if (!isAttachedToWindow || !hasWindowFocus() || isPaused || isFadingOut) return
            if (!isFireworkHapticsWindow()) return
            val nowUptime = SystemClock.uptimeMillis()
            if (nowUptime - lastHapticUptimeMs < 65L) return
            val vib = vibrator ?: return
            try {
                if (!vib.hasVibrator()) return
                lastHapticUptimeMs = nowUptime
                val effect = if (vib.hasAmplitudeControl()) {
                    VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255))
                } else {
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                }
                vib.vibrate(effect)
            } catch (_: Throwable) {
            }
        }

        fun startCelebration() {
            swayTime = 0f
            rocketCooldownSec = 0.08f
            isFadingOut = false
            globalFade = 1f
            rockets.clear()
            sparks.clear()
            confettiInitialized = false
            confetti.clear()
            isRunning = true
            lastFrameMs = 0L
            removeCallbacks(frameRunnable)
            postOnAnimation(frameRunnable)
        }

        fun beginFadeOut() {
            isFadingOut = true
        }

        fun stopCelebration() {
            isRunning = false
            removeCallbacks(frameRunnable)
            rockets.clear()
            sparks.clear()
            confetti.clear()
        }

        fun setPaused(paused: Boolean) {
            if (isPaused == paused) return
            isPaused = paused
            if (paused) {
                removeCallbacks(frameRunnable)
                lastFrameMs = 0L
            } else if (isRunning) {
                lastFrameMs = 0L
                postOnAnimation(frameRunnable)
            }
        }

        private fun initConfetti(w: Int, h: Int) {
            confetti.clear()
            val density = resources.displayMetrics.density
            val count = 56
            for (i in 0 until count) {
                confetti.add(
                    Confetti(
                        x = Random.nextFloat() * w,
                        y = -Random.nextFloat() * h * 0.7f,
                        vy = (90f + Random.nextFloat() * 125f) * density,
                        vx = (-18f + Random.nextFloat() * 36f) * density,
                        swayPhase = Random.nextFloat() * (2f * PI.toFloat()),
                        swayFreq = 1.6f + Random.nextFloat() * 1.8f,
                        rotation = Random.nextFloat() * 360f,
                        rotSpeed = (-160f + Random.nextFloat() * 320f),
                        flipPhase = Random.nextFloat() * (2f * PI.toFloat()),
                        flipSpeed = 3.5f + Random.nextFloat() * 4.5f,
                        widthPx = (4.5f + Random.nextFloat() * 4.2f) * density,
                        heightPx = (2.8f + Random.nextFloat() * 2.8f) * density,
                        color = palette[i % palette.size],
                        shapeIndex = i % m3eShapes.size,
                        isShape = (i % 4) == 0
                    )
                )
            }
            confettiInitialized = true
        }

        private fun spawnRocket(w: Int, h: Int) {
            val density = resources.displayMetrics.density
            val startX = w * (0.14f + Random.nextFloat() * 0.72f)
            val startY = h * 0.88f
            val targetY = h * (0.17f + Random.nextFloat() * 0.28f)
            val flightTime = 0.52f + Random.nextFloat() * 0.22f
            val vx = (-35f + Random.nextFloat() * 70f) * density
            val vy = -(startY - targetY) / flightTime
            rockets.add(
                Rocket(
                    x = startX,
                    y = startY,
                    vx = vx,
                    vy = vy,
                    targetY = targetY,
                    color = palette[Random.nextInt(palette.size)]
                )
            )
            triggerFireworkHaptic(durationMs = 15L, amplitude = 75)
        }

        private fun explodeRocket(rocket: Rocket) {
            val density = resources.displayMetrics.density
            val count = 40 + Random.nextInt(14)
            val secondaryColor = palette[Random.nextInt(palette.size)]
            for (i in 0 until count) {
                val angle = (2f * PI.toFloat() * i / count) + (-0.08f + Random.nextFloat() * 0.16f)
                val speed = (85f + Random.nextFloat() * 170f) * density
                val sparkColor = if (i % 3 == 0) secondaryColor else rocket.color
                sparks.add(
                    Spark(
                        x = rocket.x,
                        y = rocket.y,
                        prevX = rocket.x,
                        prevY = rocket.y,
                        vx = cos(angle) * speed,
                        vy = sin(angle) * speed,
                        color = sparkColor,
                        life = 0f,
                        maxLife = 0.85f + Random.nextFloat() * 0.52f,
                        sizePx = (1.6f + Random.nextFloat() * 1.4f) * density
                    )
                )
            }
            triggerFireworkHaptic(durationMs = 30L, amplitude = 155)
        }

        private fun step(dt: Float) {
            swayTime = (swayTime + dt) % (200f * PI.toFloat())
            val w = width
            val h = height
            val density = resources.displayMetrics.density

            if (!confettiInitialized) {
                initConfetti(w, h)
            }

            if (isFadingOut) {
                globalFade = (globalFade - dt * 0.65f).coerceAtLeast(0f)
                if (globalFade <= 0.01f && rockets.isEmpty() && sparks.isEmpty()) {
                    stopCelebration()
                    onFinished()
                    return
                }
            } else {
                rocketCooldownSec -= dt
                if (rocketCooldownSec <= 0f && rockets.size < 3) {
                    spawnRocket(w, h)
                    rocketCooldownSec = 0.85f + Random.nextFloat() * 0.85f
                }
            }

            val rIter = rockets.iterator()
            while (rIter.hasNext()) {
                val r = rIter.next()
                for (t in r.trailX.size - 1 downTo 1) {
                    r.trailX[t] = r.trailX[t - 1]
                    r.trailY[t] = r.trailY[t - 1]
                }
                r.trailX[0] = r.x
                r.trailY[0] = r.y
                if (r.trailCount < r.trailX.size) r.trailCount++

                r.x += r.vx * dt
                r.y += r.vy * dt
                r.vy += 120f * density * dt

                if (r.y <= r.targetY || r.vy >= -20f * density) {
                    explodeRocket(r)
                    rIter.remove()
                }
            }

            val gravity = 220f * density
            val sIter = sparks.iterator()
            while (sIter.hasNext()) {
                val s = sIter.next()
                s.prevX = s.x
                s.prevY = s.y
                s.vx *= 0.972f
                s.vy = s.vy * 0.972f + gravity * dt
                s.x += s.vx * dt
                s.y += s.vy * dt
                s.life += dt
                if (s.life >= s.maxLife) {
                    sIter.remove()
                }
            }

            val activeSpawnConfetti = !isFadingOut
            val cIter = confetti.iterator()
            while (cIter.hasNext()) {
                val c = cIter.next()
                val sway = sin(swayTime * c.swayFreq + c.swayPhase) * 32f * density
                c.x += (c.vx + sway) * dt
                c.y += c.vy * dt
                c.rotation = (c.rotation + c.rotSpeed * dt) % 360f
                c.flipPhase = (c.flipPhase + c.flipSpeed * dt) % (2f * PI.toFloat())

                if (c.y > h + 24f * density) {
                    if (activeSpawnConfetti) {
                        c.y = -18f * density
                        c.x = Random.nextFloat() * w
                    } else {
                        cIter.remove()
                    }
                }
            }
        }

        override fun onDraw(canvas: Canvas) {
            val fade = globalFade
            if (fade <= 0.01f) return

            for (c in confetti) {
                val flipScaleY = cos(c.flipPhase).coerceIn(-1f, 1f)
                val absScaleY = kotlin.math.abs(flipScaleY).coerceAtLeast(0.18f)
                confettiPaint.color = c.color
                confettiPaint.alpha = (205 * fade).toInt().coerceIn(0, 255)

                canvas.save()
                canvas.translate(c.x, c.y)
                canvas.rotate(c.rotation)
                canvas.scale(1f, absScaleY)
                if (c.isShape) {
                    val r = c.widthPx * 0.72f
                    canvas.scale(r, r)
                    canvas.drawPath(m3eShapes[c.shapeIndex % m3eShapes.size], confettiPaint)
                } else {
                    val hw = c.widthPx * 0.5f
                    val hh = c.heightPx * 0.5f
                    rectTemp.set(-hw, -hh, hw, hh)
                    canvas.drawRoundRect(rectTemp, hh * 0.45f, hh * 0.45f, confettiPaint)
                }
                canvas.restore()
            }

            for (r in rockets) {
                headPaint.color = r.color
                headPaint.alpha = (235 * fade).toInt().coerceIn(0, 255)
                canvas.drawCircle(r.x, r.y, 2.5f * resources.displayMetrics.density, headPaint)

                for (t in 0 until r.trailCount) {
                    val tailAlpha = ((1f - t.toFloat() / r.trailX.size) * 150f * fade).toInt().coerceIn(0, 255)
                    headPaint.alpha = tailAlpha
                    val rad = (2.1f - t * 0.22f).coerceAtLeast(0.6f) * resources.displayMetrics.density
                    canvas.drawCircle(r.trailX[t], r.trailY[t], rad, headPaint)
                }
            }

            for (s in sparks) {
                val progress = (s.life / s.maxLife).coerceIn(0f, 1f)
                val alpha = ((1f - progress) * (1f - progress * 0.35f) * 245f * fade).toInt().coerceIn(0, 255)
                if (alpha <= 2) continue
                sparkPaint.color = s.color
                sparkPaint.alpha = alpha
                sparkPaint.strokeWidth = s.sizePx * (1f - progress * 0.45f)
                canvas.drawLine(s.prevX, s.prevY, s.x, s.y, sparkPaint)
            }
        }
    }
}
