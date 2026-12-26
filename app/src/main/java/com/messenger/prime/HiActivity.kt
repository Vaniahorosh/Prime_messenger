package com.messenger.prime

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.AnimationUtils
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.google.android.material.button.MaterialButton
import com.messenger.prime.databinding.ActivityHiBinding
import eightbitlab.com.blurview.BlurView

class HiActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHiBinding
    private val handler = Handler(Looper.getMainLooper())
    private var currentDataIndex = -1
    private var isSequenceRunning = false

    private data class DynamicContent(val slogan: String, val button: String)

    private var hasIntroRun = false
    private var activePermissionsDialog: AlertDialog? = null

    private val contents = listOf(
        DynamicContent("Всегда будьте в", "Prime"),
        DynamicContent("Мгновенные сообщения", "Быстрее"),
        DynamicContent("Всегда оставайтесь на", "Связи"),
        DynamicContent("Полная защита и", "Приватность"),
        DynamicContent("Интерфейс под ваш стиль и", "Персонализация")
    )

    private val dynamicRunnable = object : Runnable {
        override fun run() {
            if (!isSequenceRunning) return
            var nextIndex: Int
            do {
                nextIndex = (contents.indices).random()
            } while (nextIndex == currentDataIndex)

            currentDataIndex = nextIndex
            val content = contents[currentDataIndex]

            binding.textSwitcherSlogan.setText(content.slogan)
            binding.textSwitcherButton.setText(content.button)

            handler.postDelayed(this, 3000)
        }
    }

    private val allViews: List<View> by lazy {
        listOf(
            binding.btnExit,
            binding.ivLogo,
            binding.textSwitcherSlogan,
            binding.composePromoCard,
            binding.btnPrime,
            binding.tvLicense
        )
    }

    private var isPendingNavigationAfterPermissions = false

    private val requestAllPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val missing = getMissingPermissions()
        if (missing.isEmpty()) {
            if (isPendingNavigationAfterPermissions) {
                isPendingNavigationAfterPermissions = false
                binding.btnPrime.isEnabled = false
                binding.btnExit.isEnabled = false
                stopDynamicSequence()
                fadeOutAndNavigateToLogin()
            }
        } else {
            isPendingNavigationAfterPermissions = false
            PrimeNotification.show(this, "Для перехода в приложение требуются разрешения")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)
        
        UpdateChecker.checkForUpdates(this)

        val sharedPreferences = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val isLoggedIn = sharedPreferences.getBoolean("is_logged_in", false)

        if (isLoggedIn) {
            val banExpiry = sharedPreferences.getLong("ban_expiry", 0)
            val isBanned = if (banExpiry == -1L) true else System.currentTimeMillis() < banExpiry
            
            if (isBanned) {
                val intent = Intent(this, BanActivity::class.java).apply {
                    val currentUser = sharedPreferences.getString("current_user", "") ?: ""
                    val userName = sharedPreferences.getString("${currentUser}_name", "Пользователь")
                    putExtra("EXTRA_USER_NAME", userName)
                    putExtra("EXTRA_REASON", sharedPreferences.getString("ban_reason", "Нарушение"))
                    putExtra("EXTRA_VALUE", sharedPreferences.getLong("ban_value", 0))
                    putExtra("EXTRA_UNIT", sharedPreferences.getString("ban_unit", "S"))
                }
                startActivity(intent)
            } else {
                startActivity(Intent(this, ChatListActivity::class.java))
            }
            finish()
            return
        }

        binding = ActivityHiBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupEdgeToEdge()

        binding.composeBackground.setContent {
            PrimeTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    LavaBackgroundState.onActivityResumed()
                    AnimatedBackground(
                        darkTheme = isSystemInDarkTheme()
                    )
                }
            }
        }

        binding.composePromoCard.setContent {
            PrimeTheme {
                PrimeFeaturePromoCard(
                    onSlideChanged = { prefix, button ->
                        binding.textSwitcherSlogan.setText(prefix)
                        binding.textSwitcherButton.setText(button)
                    }
                )
            }
        }

        setupTextSwitcher()
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        binding.tvLicense.setTextColor(if (isDark) Color.WHITE else Color.parseColor("#64748B"))
        binding.btnExit.setColorFilter(if (isDark) Color.WHITE else Color.parseColor("#1E293B"))
        binding.ivLogo.setColorFilter(ColorAccentManager.getCurrentAccentColor(this))

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val systemBarsInsets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val safeTop = maxOf(systemBarsInsets.top, cutout.top)
            val safeBottom = maxOf(systemBarsInsets.bottom, cutout.bottom)

            val headerParams = binding.topHeader.layoutParams as ConstraintLayout.LayoutParams
            headerParams.height = safeTop + (32 * resources.displayMetrics.density).toInt()
            binding.topHeader.layoutParams = headerParams

            val backParams = binding.btnExit.layoutParams as ConstraintLayout.LayoutParams
            backParams.topMargin = safeTop + (8 * resources.displayMetrics.density).toInt()
            binding.btnExit.layoutParams = backParams

            binding.root.setPadding(cutout.left, 0, cutout.right, safeBottom)

            windowInsets
        }

        runIntroHeroAnimation()

        binding.btnPrime.setOnClickListener {
            val missing = getMissingPermissions()
            if (missing.isNotEmpty()) {
                showPermissionsBlurDialog()
            } else {
                binding.btnPrime.isEnabled = false
                binding.btnExit.isEnabled = false
                stopDynamicSequence()
                fadeOutAndNavigateToLogin()
            }
        }

        binding.btnExit.setOnClickListener {
            finishAffinity()
        }

        setupHiUpdateCapsule()
    }

    private var pendingHiUpdateAfterPermission = false
    private val hiUpdateStateListener = object : UpdateChecker.UpdateStateListener {
        override fun onUpdateStateChanged(state: UpdateChecker.UpdateSessionState) {
            if (!::binding.isInitialized || isFinishing || isDestroyed) return
            renderHiUpdateState(state)
        }
    }

    private fun setupHiUpdateCapsule() {
        binding.pbHiUpdateWavy?.progressTintList = ColorStateList.valueOf(Color.parseColor("#1A1400"))
        binding.cardHiUpdate?.setOnClickListener {
            val state = UpdateChecker.getSessionState()
            when (state.phase) {
                UpdateChecker.UpdatePhase.AVAILABLE,
                UpdateChecker.UpdatePhase.FAILED -> startOrRequestPermissionForHiUpdate(state)
                UpdateChecker.UpdatePhase.WAITING_PERMISSION -> {
                    pendingHiUpdateAfterPermission = true
                    UpdateChecker.openUnknownSourcesSettings(this)
                }
                UpdateChecker.UpdatePhase.READY_TO_INSTALL -> {
                    UpdateChecker.continuePendingInstall(this, forceLaunch = true)
                }
                UpdateChecker.UpdatePhase.DOWNLOADING,
                UpdateChecker.UpdatePhase.IDLE -> Unit
            }
        }
        binding.btnHiUpdateCancel?.setOnClickListener {
            pendingHiUpdateAfterPermission = false
            UpdateChecker.cancelActiveUpdate(this)
        }
        UpdateChecker.registerStateListener(hiUpdateStateListener)
    }

    private fun startOrRequestPermissionForHiUpdate(state: UpdateChecker.UpdateSessionState) {
        if (!UpdateChecker.canInstallPackages(this)) {
            pendingHiUpdateAfterPermission = true
            PrimeNotification.show(this, "Разрешите установку обновлений из этого приложения")
            UpdateChecker.openUnknownSourcesSettings(this)
            return
        }
        pendingHiUpdateAfterPermission = false
        UpdateChecker.startUpdateInHub(
            activity = this,
            version = state.version,
            notes = state.notes,
            releaseUrl = state.releaseUrl,
            apkUrl = state.primaryApkUrl,
            openHub = false
        )
    }

    private fun renderHiUpdateState(state: UpdateChecker.UpdateSessionState) {
        when (state.phase) {
            UpdateChecker.UpdatePhase.IDLE -> {
                binding.cardHiUpdate?.visibility = View.GONE
                binding.pbHiUpdateWavy?.isWaveActive = false
            }
            UpdateChecker.UpdatePhase.AVAILABLE -> {
                binding.cardHiUpdate?.visibility = View.VISIBLE
                binding.tvHiUpdateAvailable?.visibility = View.VISIBLE
                binding.tvHiUpdateAvailable?.text = "Доступно обновление!"
                binding.layoutHiUpdateProgress?.visibility = View.GONE
                binding.pbHiUpdateWavy?.isWaveActive = false
            }
            UpdateChecker.UpdatePhase.WAITING_PERMISSION -> {
                binding.cardHiUpdate?.visibility = View.VISIBLE
                binding.tvHiUpdateAvailable?.visibility = View.VISIBLE
                binding.tvHiUpdateAvailable?.text = "Разрешить установку"
                binding.layoutHiUpdateProgress?.visibility = View.GONE
                binding.pbHiUpdateWavy?.isWaveActive = false
            }
            UpdateChecker.UpdatePhase.DOWNLOADING -> {
                binding.cardHiUpdate?.visibility = View.VISIBLE
                binding.tvHiUpdateAvailable?.visibility = View.GONE
                binding.layoutHiUpdateProgress?.visibility = View.VISIBLE
                val pct = state.progress.coerceIn(0, 100)
                binding.tvHiUpdateTitle?.text = "Обновление"
                binding.tvHiUpdatePercent?.text = if (state.totalBytes > 0L) "$pct%" else "…"
                binding.pbHiUpdateWavy?.isIndeterminate = state.totalBytes <= 0L
                binding.pbHiUpdateWavy?.progress = pct
                binding.pbHiUpdateWavy?.isWaveActive = true
            }
            UpdateChecker.UpdatePhase.READY_TO_INSTALL -> {
                binding.cardHiUpdate?.visibility = View.VISIBLE
                binding.tvHiUpdateAvailable?.visibility = View.VISIBLE
                binding.tvHiUpdateAvailable?.text = "Установить обновление"
                binding.layoutHiUpdateProgress?.visibility = View.GONE
                binding.pbHiUpdateWavy?.isWaveActive = false
            }
            UpdateChecker.UpdatePhase.FAILED -> {
                binding.cardHiUpdate?.visibility = View.VISIBLE
                binding.tvHiUpdateAvailable?.visibility = View.VISIBLE
                binding.tvHiUpdateAvailable?.text = "Повторить загрузку"
                binding.layoutHiUpdateProgress?.visibility = View.GONE
                binding.pbHiUpdateWavy?.isWaveActive = false
            }
        }
    }

    private fun handleHiUpdateOnResume() {
        if (!::binding.isInitialized) return
        if (pendingHiUpdateAfterPermission && UpdateChecker.canInstallPackages(this)) {
            val state = UpdateChecker.getSessionState()
            pendingHiUpdateAfterPermission = false
            if (state.phase == UpdateChecker.UpdatePhase.AVAILABLE ||
                state.phase == UpdateChecker.UpdatePhase.FAILED ||
                state.phase == UpdateChecker.UpdatePhase.WAITING_PERMISSION
            ) {
                UpdateChecker.startUpdateInHub(
                    activity = this,
                    version = state.version,
                    notes = state.notes,
                    releaseUrl = state.releaseUrl,
                    apkUrl = state.primaryApkUrl,
                    openHub = false
                )
            }
        }
        UpdateChecker.syncPermissionAndMaybeInstall(this)
        renderHiUpdateState(UpdateChecker.getSessionState())
    }

    private fun getAllRequiredPermissions(): Array<String> {
        val perms = mutableListOf<String>()
        
        // Камера, Микрофон и Контакты
        perms.add(Manifest.permission.CAMERA)
        perms.add(Manifest.permission.RECORD_AUDIO)
        perms.add(Manifest.permission.READ_CONTACTS)

        // Геолокация (требуется для поиска устройств поблизости по Bluetooth)
        perms.add(Manifest.permission.ACCESS_FINE_LOCATION)
        perms.add(Manifest.permission.ACCESS_COARSE_LOCATION)

        // Разрешения для Bluetooth на Android 12+ (API 31+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
            perms.add(Manifest.permission.BLUETOOTH_ADVERTISE)
        }

        // Уведомления и медиафайлы на Android 13+ (API 33+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
            perms.add(Manifest.permission.READ_MEDIA_IMAGES)
            perms.add(Manifest.permission.READ_MEDIA_VIDEO)
            perms.add(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            // Память для ранних версий Android
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                perms.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

        return perms.toTypedArray()
    }

    private fun getMissingPermissions(): List<String> {
        return getAllRequiredPermissions().filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
    }

    private fun showPermissionsBlurDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_permissions_blur, null)
        val blurCard = dialogView.findViewById<BlurView>(R.id.blurPermissionsCard)
        val btnAcceptAll = dialogView.findViewById<MaterialButton>(R.id.btnAcceptAllPermissions)
        val btnContinueWithout = dialogView.findViewById<MaterialButton>(R.id.btnContinueWithoutPermissions)
        val btnExitApp = dialogView.findViewById<MaterialButton>(R.id.btnExitApp)
        
        btnAcceptAll?.tag = "do_not_tint"
        btnContinueWithout?.tag = "do_not_tint"
        btnExitApp?.tag = "do_not_tint"

        // Применяем кастомный акцентный цвет к фону/заголовкам внутри диалога
        ColorAccentManager.tintViewTree(dialogView, ColorAccentManager.getCurrentAccentColor(this))

        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)

        // Настраиваем уникальные M3E фигуры, цвета и каскадную анимацию появления
        val bgAlpha = if (isDark) 60 else 45

        data class PermAnimSpec(
            val shapeViewId: Int,
            val iconViewId: Int,
            val color: Int,
            val shape: androidx.graphics.shapes.RoundedPolygon
        )

        val specs = listOf(
            PermAnimSpec(R.id.vPermShapeCamera, R.id.ivPermCamera, Color.parseColor("#38BDF8"), com.messenger.prime.shapes.M3EShapes.cookie6Sided),
            PermAnimSpec(R.id.vPermShapeMic, R.id.ivPermMic, Color.parseColor("#06B6D4"), com.messenger.prime.shapes.M3EShapes.flower),
            PermAnimSpec(R.id.vPermShapeContacts, R.id.ivPermContacts, Color.parseColor("#4ADE80"), com.messenger.prime.shapes.M3EShapes.clover4Leaf),
            PermAnimSpec(R.id.vPermShapeBluetooth, R.id.ivPermBluetooth, Color.parseColor("#EAB308"), com.messenger.prime.shapes.M3EShapes.verySunny),
            PermAnimSpec(R.id.vPermShapeSearch, R.id.ivPermSearch, Color.parseColor("#3B82F6"), com.messenger.prime.shapes.M3EShapes.pentagon),
            PermAnimSpec(R.id.vPermShapeNotifications, R.id.ivPermNotifications, Color.parseColor("#F43F5E"), com.messenger.prime.shapes.M3EShapes.cookie4Sided),
            PermAnimSpec(R.id.vPermShapeMedia, R.id.ivPermMedia, Color.parseColor("#A855F7"), com.messenger.prime.shapes.M3EShapes.gem)
        )

        specs.forEachIndexed { index, spec ->
            val vShape = dialogView.findViewById<View>(spec.shapeViewId)
            val ivIcon = dialogView.findViewById<android.widget.ImageView>(spec.iconViewId)

            if (vShape != null && ivIcon != null) {
                val bgColor = androidx.core.graphics.ColorUtils.setAlphaComponent(spec.color, bgAlpha)
                vShape.background = com.messenger.prime.shapes.M3EDrawable(
                    shape = spec.shape,
                    color = bgColor
                )
                ivIcon.imageTintList = ColorStateList.valueOf(spec.color)

                // 1. Начальное состояние M3E формы: уменьшена, прозрачна и повернута
                vShape.alpha = 0f
                vShape.scaleX = 0.15f
                vShape.scaleY = 0.15f
                vShape.rotation = -140f

                // 2. Начальное состояние иконки: прозрачна, НЕ крутится (rotation 0f)
                ivIcon.alpha = 0f
                ivIcon.rotation = 0f

                val startDelay = 120L + index * 60L

                // Каскадная анимация: форма плавно появляется
                vShape.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .rotation(0f)
                    .setStartDelay(startDelay)
                    .setDuration(320L)
                    .setInterpolator(androidx.interpolator.view.animation.FastOutSlowInInterpolator())
                    .start()

                // Иконка параллельно плавно проявляется из тьмы (без вращения)
                ivIcon.animate()
                    .alpha(1f)
                    .setStartDelay(startDelay + 40L)
                    .setDuration(280L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }

        if (isDark) {
            btnContinueWithout?.setTextColor(Color.WHITE)
            btnContinueWithout?.strokeColor = ColorStateList.valueOf(Color.parseColor("#33FFFFFF"))
        } else {
            btnContinueWithout?.setTextColor(ContextCompat.getColor(this, R.color.prime_text_primary))
            btnContinueWithout?.strokeColor = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.chat_island_stroke))
        }
        btnAcceptAll?.backgroundTintList = ColorStateList.valueOf(accentColor)
        btnAcceptAll?.setTextColor(ColorAccentManager.getOnAccentColor(accentColor))
        btnAcceptAll?.iconTint = ColorStateList.valueOf(ColorAccentManager.getOnAccentColor(accentColor))

        if (blurCard != null) {
            val rootView = window.decorView.findViewById<ViewGroup>(android.R.id.content)
                ?: window.decorView as ViewGroup
            val overlayColor = getDefaultBlurOverlayColor(this)
            blurCard.setupBlur(rootView, 20f, overlayColor, window.decorView.background)
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()
        activePermissionsDialog?.dismiss()
        activePermissionsDialog = dialog
        dialog.setOnShowListener {
            if (blurCard != null) {
                blurCard.post {
                    if (dialog.isShowing) {
                        setBlurAutoUpdateSafe(blurCard, true)
                        blurCard.invalidate()
                    }
                }
                if (!PrimeTransitions.areAnimationsDisabled(this)) {
                    val density = resources.displayMetrics.density
                    blurCard.alpha = 0f
                    blurCard.scaleX = 0.94f
                    blurCard.scaleY = 0.94f
                    blurCard.translationY = 16f * density
                    blurCard.animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .translationY(0f)
                        .setDuration(200L)
                        .setInterpolator(androidx.interpolator.view.animation.FastOutSlowInInterpolator())
                        .start()
                }
            }
        }
        dialog.setOnDismissListener {
            setBlurAutoUpdateSafe(blurCard, false)
            if (activePermissionsDialog === dialog) {
                activePermissionsDialog = null
            }
        }

        dialog.window?.let { win ->
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            win.setDimAmount(0.35f)
        }

        btnAcceptAll?.setOnClickListener {
            dialog.dismiss()
            isPendingNavigationAfterPermissions = true
            val missing = getMissingPermissions()
            if (missing.isNotEmpty()) {
                requestAllPermissionsLauncher.launch(missing.toTypedArray())
            } else {
                fadeOutAndNavigateToLogin()
            }
        }

        btnContinueWithout?.setOnClickListener {
            dialog.dismiss()
            binding.btnPrime.isEnabled = false
            binding.btnExit.isEnabled = false
            stopDynamicSequence()
            fadeOutAndNavigateToLogin()
        }

        btnExitApp?.setOnClickListener {
            dialog.dismiss()
            finishAffinity()
        }

        dialog.show()
        if (resources.configuration.screenWidthDp >= 600) {
            val maxDialogWidth = (460 * resources.displayMetrics.density).toInt()
            dialog.window?.setLayout(maxDialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    private var hasIntroAnimationFinished = false

    private fun restoreAllViews() {
        hasIntroAnimationFinished = true

        allViews.forEach { view ->
            view.animate().cancel()
            view.visibility = View.VISIBLE
            view.alpha = 1f
            view.translationX = 0f
            view.translationY = 0f
            view.scaleX = 1f
            view.scaleY = 1f
            view.isEnabled = true
        }

        binding.centerContainer.animate().cancel()
        binding.centerContainer.visibility = View.VISIBLE
        binding.centerContainer.alpha = 1f
        binding.centerContainer.translationX = 0f
        binding.centerContainer.translationY = 0f
        binding.centerContainer.scaleX = 1f
        binding.centerContainer.scaleY = 1f
    }

    private fun runIntroHeroAnimation() {
        if (hasIntroAnimationFinished) {
            restoreAllViews()
            return
        }

        // Изначально гарантируем полную невидимость до начала анимации
        binding.btnExit.visibility = View.INVISIBLE
        binding.btnExit.alpha = 0f
        binding.btnExit.translationX = -60f

        binding.centerContainer.visibility = View.INVISIBLE
        binding.centerContainer.alpha = 0f
        binding.centerContainer.translationY = 80f

        binding.tvLicense.visibility = View.INVISIBLE
        binding.tvLicense.alpha = 0f
        binding.tvLicense.translationY = 50f

        binding.ivLogo.visibility = View.INVISIBLE
        binding.ivLogo.alpha = 0f
        binding.ivLogo.scaleX = 0.5f
        binding.ivLogo.scaleY = 0.5f

        binding.root.post {
            if (isFinishing || isDestroyed || hasIntroAnimationFinished) return@post

            val screenHeight = resources.displayMetrics.heightPixels.toFloat()
            val logoCenterInTop = binding.ivLogo.top + binding.ivLogo.height / 2f
            val deltaY = (screenHeight / 2f) - logoCenterInTop

            binding.ivLogo.translationY = deltaY
            binding.ivLogo.visibility = View.VISIBLE

            // 1. Появление логотипа в центре
            binding.ivLogo.animate()
                .alpha(1f)
                .scaleX(1.15f)
                .scaleY(1.15f)
                .setDuration(550L)
                .setInterpolator(FastOutSlowInInterpolator())
                .withEndAction {
                    if (isFinishing || isDestroyed || hasIntroAnimationFinished) return@withEndAction

                    // 2. Плавный отъезд логотипа наверх к стрелке назад
                    binding.ivLogo.animate()
                        .translationY(0f)
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .setDuration(750L)
                        .setInterpolator(FastOutSlowInInterpolator())
                        .withEndAction {
                            if (isFinishing || isDestroyed || hasIntroAnimationFinished) return@withEndAction

                            // 3. Выезд остального интерфейса из тени:
                            binding.btnExit.visibility = View.VISIBLE
                            binding.btnExit.animate()
                                .alpha(1f)
                                .translationX(0f)
                                .setDuration(500L)
                                .setInterpolator(DecelerateInterpolator())
                                .start()

                            binding.centerContainer.visibility = View.VISIBLE
                            binding.centerContainer.animate()
                                .alpha(1f)
                                .translationY(0f)
                                .setDuration(600L)
                                .setInterpolator(DecelerateInterpolator())
                                .start()

                            binding.tvLicense.visibility = View.VISIBLE
                            binding.tvLicense.animate()
                                .alpha(1f)
                                .translationY(0f)
                                .setStartDelay(120L)
                                .setDuration(550L)
                                .setInterpolator(DecelerateInterpolator())
                                .withEndAction {
                                    hasIntroAnimationFinished = true
                                }
                                .start()
                        }
                        .start()
                }
                .start()
        }
    }

    private fun setupTextSwitcher() {
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        
        // Use user-selected accent color instead of hardcoded "#154B87", maintaining readability for dark themes
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val buttonTextColor = if (isDark) Color.WHITE else accentColor
        val density = resources.displayMetrics.density

        binding.textSwitcherSlogan.setFactory {
            OutlinedTextView(this).apply {
                gravity = Gravity.CENTER
                textSize = 20f
                if (!isDark) {
                    setTextColor(Color.WHITE)
                    strokeColor = Color.BLACK
                    strokeWidthPx = 4f * density
                    isStrokeEnabled = true
                } else {
                    setTextColor(Color.WHITE)
                    isStrokeEnabled = false
                }
                setTypeface(null, Typeface.BOLD)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                )
            }
        }

        binding.textSwitcherButton.setFactory {
            TextView(this).apply {
                gravity = Gravity.CENTER
                textSize = 22f
                setTextColor(buttonTextColor)
                setTypeface(null, Typeface.BOLD)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
        }

        val inAnim = AnimationUtils.loadAnimation(this, R.anim.slide_in_top_alpha)
        val outAnim = AnimationUtils.loadAnimation(this, R.anim.slide_out_bottom)

        binding.textSwitcherSlogan.inAnimation = inAnim
        binding.textSwitcherSlogan.outAnimation = outAnim
        
        binding.textSwitcherButton.inAnimation = inAnim
        binding.textSwitcherButton.outAnimation = outAnim
    }

    private fun startDynamicSequence() {
        // Оставляем управление текстом промо-блоку для 100% синхронизации
        isSequenceRunning = false
        handler.removeCallbacks(dynamicRunnable)
    }

    private fun stopDynamicSequence() {
        isSequenceRunning = false
        handler.removeCallbacks(dynamicRunnable)
    }

    override fun onResume() {
        super.onResume()
        handleHiUpdateOnResume()
        LavaBackgroundState.onActivityResumed()
        if (::binding.isInitialized) {
            ColorAccentManager.tintViewTree(binding.root, ColorAccentManager.getCurrentAccentColor(this))
            binding.ivLogo.setColorFilter(ColorAccentManager.getCurrentAccentColor(this))
            
            if (hasIntroRun) {
                // Восстанавливаем полную видимость всех элементов при возврате на экран (например, с LoginActivity)
                restoreAllViews()
            } else {
                hasIntroRun = true
            }
            binding.btnPrime.isEnabled = true
            binding.btnExit.isEnabled = true
            startDynamicSequence()
        }
    }

    override fun onPause() {
        super.onPause()
        if (::binding.isInitialized) {
            restoreAllViews()
        }
        stopDynamicSequence()
    }

    override fun onDestroy() {
        UpdateChecker.unregisterStateListener(hiUpdateStateListener)
        stopDynamicSequence()
        handler.removeCallbacksAndMessages(null)
        activePermissionsDialog?.dismiss()
        activePermissionsDialog = null
        super.onDestroy()
    }

    private fun fadeOutAndNavigateToLogin() {
        LavaBackgroundState.onTransitionStart()
        val fadeOutDuration = 400L

        allViews.forEachIndexed { index, view ->
            view.animate()
                .alpha(0f)
                .translationY(-30f)
                .setDuration(fadeOutDuration)
                .setStartDelay(index * 30L)
                .setInterpolator(android.view.animation.AccelerateInterpolator())
                .start()
        }

        handler.postDelayed({
            val intent = Intent(this, LoginActivity::class.java)
            startActivity(intent)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(android.app.Activity.OVERRIDE_TRANSITION_OPEN, android.R.anim.fade_in, android.R.anim.fade_out)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            }
        }, 250)
    }

    override fun finish() {
        LavaBackgroundState.onTransitionStart()
        super.finish()
        PrimeTransitions.applyCloseTransition(this)
    }
}
