package com.messenger.prime

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.Editable
import android.text.TextWatcher
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.bumptech.glide.Glide
import com.google.android.material.imageview.ShapeableImageView
import com.messenger.prime.databinding.ActivityLoginContentBinding
import java.io.File
import java.io.FileOutputStream

class LoginActivity : AppCompatActivity() {

    private var binding: ActivityLoginContentBinding? = null
    private var isPasswordState = false
    private var isRegistrationMode = false
    private var isAddingNewAccount = false
    private var isDarkThemeActive = false
    private var avatarUri: Uri? = null
    private lateinit var loginBackCallback: OnBackPressedCallback
    private var activePhotoPickerSheet: PhotoPickerBottomSheet? = null
    private var presetAvatarViews: List<Pair<ShapeableImageView, String>> = emptyList()

    private val galleryPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        activePhotoPickerSheet?.refreshMedia()
    }

    private val photoPickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            handlePickedAvatarUri(uri)
        }
    }

    private fun handlePickedAvatarUri(uri: Uri) {
        val uriStr = uri.toString().lowercase()
        val mime = try { contentResolver.getType(uri) } catch (_: Exception) { null }
        val isGif = uriStr.endsWith(".gif") || uriStr.contains("gif") || "image/gif".equals(mime, ignoreCase = true)

        if (isGif) {
            try {
                val destFile = File(cacheDir, "temp_login_avatar_${System.currentTimeMillis()}.gif")
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }
                avatarUri = Uri.fromFile(destFile)
            } catch (_: Exception) {
                avatarUri = uri
            }
            binding?.ivRegisterAvatar?.let { iv ->
                Glide.with(this).asGif().load(avatarUri ?: uri).centerCrop().into(iv)
            }
            binding?.tvSelectPhoto?.visibility = View.GONE
            clearPresetAvatarSelection()
            PrimeNotification.show(this, getString(R.string.login_gif_selected))
        } else {
            val intent = Intent(this, PhotoEditorActivity::class.java).apply {
                setDataAndType(uri, mime ?: "image/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra("EXTRA_IMAGE_URI", uri.toString())
                putExtra("IS_PROFILE_PHOTO", true)
            }
            photoEditorLauncher.launch(intent)
            PrimeTransitions.applyOpenTransition(this)
        }
    }

    private val photoEditorLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val editedUriStr = result.data?.getStringExtra("EDITED_IMAGE_URI")
                ?: result.data?.getStringExtra("EXTRA_IMAGE_URI")
            if (editedUriStr != null) {
                avatarUri = Uri.parse(editedUriStr)
                binding?.ivRegisterAvatar?.let { iv ->
                    Glide.with(this).load(avatarUri).centerCrop().into(iv)
                }
                binding?.tvSelectPhoto?.visibility = View.GONE
                clearPresetAvatarSelection()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)

        isAddingNewAccount = intent.getBooleanExtra("IS_ADDING_NEW_ACCOUNT", false)
        UpdateChecker.checkForUpdates(this)
        setupEdgeToEdge()

        val sharedPreferences = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)

        loginBackCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                val b = binding
                if (isRegistrationMode && b != null) {
                    toggleMode(b)
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, loginBackCallback)

        setContent {
            val darkTheme = isSystemInDarkTheme()
            isDarkThemeActive = darkTheme
            PrimeTheme(darkTheme = darkTheme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LavaBackgroundState.onActivityResumed()
                    AnimatedBackground(darkTheme = darkTheme)

                    AndroidView(
                        factory = { _ ->
                            val view = layoutInflater.inflate(R.layout.activity_login_content, null)
                            val b = ActivityLoginContentBinding.bind(view)
                            binding = b

                            val baseLeftPad = b.rootConstraint.paddingLeft
                            val baseRightPad = b.rootConstraint.paddingRight
                            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                                val cutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
                                val density = resources.displayMetrics.density
                                b.rootConstraint.setPadding(
                                    baseLeftPad + cutout.left,
                                    b.rootConstraint.paddingTop,
                                    baseRightPad + cutout.right,
                                    maxOf(insets.bottom, cutout.bottom) + (24 * density).toInt()
                                )
                                windowInsets
                            }

                            b.tsTitle.setFactory {
                                TextView(this@LoginActivity).apply {
                                    textSize = 22f
                                    val titleColor = if (darkTheme) {
                                        AndroidColor.parseColor("#F1F5F9")
                                    } else {
                                        AndroidColor.parseColor("#0F172A")
                                    }
                                    setTextColor(titleColor)
                                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                                }
                            }
                            b.tsTitle.inAnimation = AnimationUtils.loadAnimation(this@LoginActivity, android.R.anim.slide_in_left)
                            b.tsTitle.outAnimation = AnimationUtils.loadAnimation(this@LoginActivity, android.R.anim.slide_out_right)
                            b.tsTitle.setText(getDefaultLoginTitle())

                            val targetRoot = window.decorView.findViewById<ViewGroup>(android.R.id.content)
                                ?: (window.decorView as? ViewGroup)
                                ?: b.rootConstraint
                            b.loginBlurCard.setupBlur(
                                rootView = targetRoot,
                                blurRadius = 20f,
                                tintColor = getDefaultBlurOverlayColor(this@LoginActivity),
                                frameClearDrawable = window.decorView.background
                            )
                            b.btnBack.setOnClickListener {
                                if (isRegistrationMode) {
                                    onBackPressedDispatcher.onBackPressed()
                                } else {
                                    PrimeTransitions.finishWithSwipeBack(this@LoginActivity)
                                }
                            }

                            val animatableViews = listOf(b.btnBack, b.tsTitle, b.flLoginAvatar, b.loginBlurCard)
                            animatableViews.forEach {
                                it.alpha = 0f
                                if (it != b.btnBack) {
                                    it.translationY = 36f
                                }
                            }
                            b.btnBack.animate().alpha(1f).setDuration(240L).start()
                            b.tsTitle.animate().alpha(1f).translationY(0f).setDuration(280L).setStartDelay(60L)
                                .setInterpolator(FastOutSlowInInterpolator()).start()
                            b.flLoginAvatar.animate().alpha(1f).translationY(0f).setDuration(280L).setStartDelay(90L)
                                .setInterpolator(FastOutSlowInInterpolator()).start()
                            b.loginBlurCard.animate().alpha(1f).translationY(0f).setDuration(280L).setStartDelay(120L)
                                .setInterpolator(FastOutSlowInInterpolator()).start()

                            setupContrastColors(b, darkTheme)
                            updateToggleModeButtonStyle(b, darkTheme, isSecondary = false)
                            b.llSavedProfilesSection.visibility = View.GONE

                            b.etEmail.addTextChangedListener(object : TextWatcher {
                                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                                    hideError(b)
                                    b.inputLayoutEmail.error = null
                                    if (!isRegistrationMode) {
                                        updateLoginMatchState(b, sharedPreferences, s?.toString()?.trim().orEmpty())
                                    }
                                }
                                override fun afterTextChanged(s: Editable?) {}
                            })

                            val textHideErrorWatcher = object : TextWatcher {
                                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                                    hideError(b)
                                }
                                override fun afterTextChanged(s: Editable?) {}
                            }
                            b.etUsername.addTextChangedListener(textHideErrorWatcher)
                            b.etName.addTextChangedListener(textHideErrorWatcher)
                            b.etPassword.addTextChangedListener(textHideErrorWatcher)

                            b.etEmail.setOnEditorActionListener { _, actionId, _ ->
                                if (actionId == EditorInfo.IME_ACTION_NEXT || actionId == EditorInfo.IME_ACTION_DONE) {
                                    if (isRegistrationMode) {
                                        b.etUsername.requestFocus()
                                        showKeyboard(b.etUsername)
                                    } else {
                                        val query = b.etEmail.text?.toString()?.trim().orEmpty()
                                        if (query.isEmpty()) {
                                            showError(b, getString(R.string.login_error_enter_email_or_username))
                                        } else {
                                            val account = findMatchingAccount(sharedPreferences, query)
                                            if (account != null) {
                                                b.etPassword.requestFocus()
                                                showKeyboard(b.etPassword)
                                            } else {
                                                showError(b, getString(R.string.login_error_account_not_found))
                                            }
                                        }
                                    }
                                    true
                                } else false
                            }

                            b.etUsername.setOnEditorActionListener { _, actionId, _ ->
                                if (actionId == EditorInfo.IME_ACTION_NEXT || actionId == EditorInfo.IME_ACTION_DONE) {
                                    b.etName.requestFocus()
                                    showKeyboard(b.etName)
                                    true
                                } else false
                            }

                            b.etName.setOnEditorActionListener { _, actionId, _ ->
                                if (actionId == EditorInfo.IME_ACTION_NEXT || actionId == EditorInfo.IME_ACTION_DONE) {
                                    b.etPassword.requestFocus()
                                    showKeyboard(b.etPassword)
                                    true
                                } else false
                            }

                            b.etPassword.setOnEditorActionListener { _, actionId, _ ->
                                if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_NEXT) {
                                    if (isRegistrationMode) {
                                        b.btnRegisterSubmit.performClick()
                                    } else if (isPasswordState) {
                                        submitLogin(b, sharedPreferences)
                                    }
                                    true
                                } else false
                            }

                            b.btnSubmitArrow.setOnClickListener {
                                if (!isRegistrationMode) submitLogin(b, sharedPreferences)
                            }

                            b.btnToggleMode.setOnClickListener {
                                toggleMode(b)
                            }

                            b.btnRegisterSubmit.setOnClickListener {
                                submitRegistration(b, sharedPreferences)
                            }

                            b.flRegisterAvatar.setOnClickListener {
                                if (isRegistrationMode) {
                                    val sheet = PhotoPickerBottomSheet(
                                        activity = this@LoginActivity,
                                        title = getString(R.string.login_avatar_sheet_title),
                                        allowGif = true,
                                        showPresets = true,
                                        onMediaSelected = { uri, _ ->
                                            activePhotoPickerSheet = null
                                            handlePickedAvatarUri(uri)
                                        },
                                        onPresetSelected = { presetUri ->
                                            activePhotoPickerSheet = null
                                            avatarUri = presetUri
                                            Glide.with(this@LoginActivity)
                                                .load(presetUri)
                                                .centerCrop()
                                                .into(b.ivRegisterAvatar)
                                            b.tvSelectPhoto.visibility = View.GONE
                                            clearPresetAvatarSelection()
                                        },
                                        onOpenSystemPicker = {
                                            activePhotoPickerSheet = null
                                            photoPickerLauncher.launch("image/*")
                                        },
                                        onRequestPermission = {
                                            galleryPermissionLauncher.launch(PhotoPickerBottomSheet.getRequiredImagePermissions())
                                        },
                                        onDismissWithoutSelection = {
                                            activePhotoPickerSheet = null
                                        }
                                    )
                                    activePhotoPickerSheet = sheet
                                    sheet.show()
                                }
                            }

                            presetAvatarViews = listOf(
                                b.ivAvatar1 to "android.resource://$packageName/drawable/avatar_1",
                                b.ivAvatar2 to "android.resource://$packageName/drawable/avatar_2",
                                b.ivAvatar3 to "android.resource://$packageName/drawable/avatar_3",
                                b.ivAvatar4 to "android.resource://$packageName/drawable/avatar_4",
                                b.ivAvatar5 to "android.resource://$packageName/drawable/avatar_5"
                            )

                            val selectedStrokePx = 2.5f * resources.displayMetrics.density
                            presetAvatarViews.forEach { (imageView, uriString) ->
                                imageView.setOnClickListener {
                                    if (isRegistrationMode) {
                                        avatarUri = Uri.parse(uriString)
                                        Glide.with(this@LoginActivity)
                                            .load(avatarUri)
                                            .centerCrop()
                                            .into(b.ivRegisterAvatar)
                                        b.tvSelectPhoto.visibility = View.GONE

                                        presetAvatarViews.forEach { (iv, _) -> iv.strokeWidth = 0f }
                                        imageView.strokeWidth = selectedStrokePx
                                    }
                                }
                            }

                            view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                                override fun onViewAttachedToWindow(v: View) {
                                    v.removeOnAttachStateChangeListener(this)
                                    v.post {
                                        if (!isFinishing && !isDestroyed) {
                                            WinterThemeManager.attachOrUpdateOverlay(this@LoginActivity)
                                        }
                                    }
                                }

                                override fun onViewDetachedFromWindow(v: View) = Unit
                            })
                            view
                        },
                        modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding()
                    )
                }
            }
        }
    }

    private fun getDefaultLoginTitle(): String =
        getString(if (isAddingNewAccount) R.string.login_title_add_account else R.string.login_title_default)

    private fun findMatchingAccount(
        sharedPreferences: android.content.SharedPreferences,
        query: String
    ): UserAccount? {
        if (query.isBlank()) return null
        return AccountManager.findAccountByUsername(sharedPreferences, query)
            ?: AccountManager.findAccountByEmailOrLegacy(sharedPreferences, query)
    }

    private fun updateLoginMatchState(
        b: ActivityLoginContentBinding,
        sharedPreferences: android.content.SharedPreferences,
        query: String
    ) {
        val account = findMatchingAccount(sharedPreferences, query)
        if (account != null) {
            setTitleText(b, getString(R.string.login_title_matched_format, account.displayName))
            b.btnToggleMode.setText(R.string.login_btn_create_profile)
            updateToggleModeButtonStyle(b, isDarkThemeActive, isSecondary = true)

            val badgeText = if (account.username.isNotBlank()) "@${account.username}" else account.email
            b.tvMatchedUsernameBadge.text = badgeText
            b.tvMatchedUsernameBadge.visibility = if (badgeText.isNotBlank()) View.VISIBLE else View.GONE

            if (b.llPasswordContainer.visibility != View.VISIBLE) {
                b.llPasswordContainer.visibility = View.VISIBLE
                b.llPasswordContainer.translationY = -20f
                b.llPasswordContainer.alpha = 0f
                b.llPasswordContainer.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(200L)
                    .setInterpolator(FastOutSlowInInterpolator())
                    .start()
            }
            isPasswordState = true
            loadAvatarIntoView(this, account.avatarUri, b.ivLoginAvatar, account.displayName)
        } else {
            setTitleText(b, getDefaultLoginTitle())
            b.btnToggleMode.setText(R.string.login_btn_create_profile)
            updateToggleModeButtonStyle(b, isDarkThemeActive, isSecondary = false)
            b.tvMatchedUsernameBadge.visibility = View.GONE

            if (b.llPasswordContainer.visibility == View.VISIBLE) {
                b.llPasswordContainer.animate()
                    .translationY(-12f)
                    .alpha(0f)
                    .setDuration(150L)
                    .withEndAction { b.llPasswordContainer.visibility = View.GONE }
                    .start()
            }
            isPasswordState = false
            Glide.with(this).clear(b.ivLoginAvatar)
            b.ivLoginAvatar.setImageDrawable(null)
        }
    }

    private fun clearPresetAvatarSelection() {
        presetAvatarViews.forEach { (iv, _) -> iv.strokeWidth = 0f }
    }

    private fun setTitleText(b: ActivityLoginContentBinding, newTitle: String) {
        val currentText = (b.tsTitle.currentView as? TextView)?.text?.toString()
        if (currentText != newTitle) {
            b.tsTitle.setText(newTitle)
        }
    }

    private fun toggleMode(b: ActivityLoginContentBinding) {
        isRegistrationMode = !isRegistrationMode
        if (::loginBackCallback.isInitialized) {
            loginBackCallback.isEnabled = isRegistrationMode
        }

        val transition = AutoTransition().apply {
            duration = 220
            interpolator = FastOutSlowInInterpolator()
        }
        TransitionManager.beginDelayedTransition(b.contentContainer, transition)

        if (isRegistrationMode) {
            val currentInput = b.etEmail.text?.toString()?.trim().orEmpty()
            val cleanInput = currentInput.removePrefix("@")
            if (currentInput.isNotEmpty() && !currentInput.contains("@") &&
                ValidationUtils.isValidUsernameFormat(cleanInput) &&
                b.etUsername.text.isNullOrBlank()
            ) {
                b.etUsername.setText(cleanInput)
                b.etEmail.setText("")
            }

            setTitleText(b, getString(R.string.login_title_register))
            b.tvSubtitle.setText(R.string.login_subtitle_register)
            b.tvSubtitle.visibility = View.VISIBLE
            b.tvMatchedUsernameBadge.visibility = View.GONE
            b.llSavedProfilesSection.visibility = View.GONE
            b.inputLayoutEmail.hint = getString(R.string.login_email_hint)

            b.flLoginAvatar.visibility = View.GONE
            b.flRegisterAvatar.visibility = View.VISIBLE

            b.inputLayoutUsername.visibility = View.VISIBLE
            b.inputLayoutName.visibility = View.VISIBLE
            b.btnRegisterSubmit.visibility = View.VISIBLE
            b.clBottomAvatars.visibility = View.VISIBLE

            b.llPasswordContainer.visibility = View.VISIBLE
            b.llPasswordContainer.translationY = 0f
            b.llPasswordContainer.alpha = 1f
            b.btnSubmitArrow.visibility = View.GONE

            b.btnToggleMode.visibility = View.VISIBLE
            b.btnToggleMode.setText(R.string.login_btn_have_account)
            updateToggleModeButtonStyle(b, isDarkThemeActive, isSecondary = true)

            avatarUri = null
            Glide.with(this).clear(b.ivRegisterAvatar)
            b.ivRegisterAvatar.setImageDrawable(null)
            clearPresetAvatarSelection()
            b.tvSelectPhoto.visibility = View.VISIBLE
            b.tvSelectPhoto.alpha = 1f
            hideError(b)
        } else {
            setTitleText(b, getDefaultLoginTitle())
            b.tvSubtitle.setText(R.string.login_subtitle_default)
            b.tvSubtitle.visibility = View.VISIBLE
            b.inputLayoutEmail.hint = getString(R.string.login_email_or_username_hint)

            b.flRegisterAvatar.visibility = View.GONE
            b.flLoginAvatar.visibility = View.VISIBLE

            b.inputLayoutUsername.visibility = View.GONE
            b.inputLayoutName.visibility = View.GONE
            b.btnRegisterSubmit.visibility = View.GONE
            b.clBottomAvatars.visibility = View.GONE
            b.tvSelectPhoto.visibility = View.GONE

            b.btnToggleMode.visibility = View.VISIBLE
            b.btnSubmitArrow.visibility = View.VISIBLE

            avatarUri = null
            Glide.with(this).clear(b.ivLoginAvatar)
            b.ivLoginAvatar.setImageDrawable(null)
            clearPresetAvatarSelection()
            hideError(b)

            val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            updateLoginMatchState(b, sp, b.etEmail.text?.toString()?.trim().orEmpty())
        }
    }

    private fun submitLogin(b: ActivityLoginContentBinding, sharedPreferences: android.content.SharedPreferences) {
        val query = b.etEmail.text?.toString()?.trim().orEmpty()
        val password = b.etPassword.text?.toString().orEmpty()

        if (query.isEmpty()) {
            showError(b, getString(R.string.login_error_enter_email_or_username))
            return
        }

        val passError = ValidationUtils.validatePassword(password)
        if (passError != null) {
            showError(b, passError)
            return
        }

        val account = findMatchingAccount(sharedPreferences, query)
        if (account == null) {
            showError(b, getString(R.string.login_error_account_not_found))
            return
        }

        if (AccountManager.verifyPassword(this, account.id, password)) {
            hideError(b)
            AccountManager.switchActiveAccount(this, account.id)

            LavaBackgroundState.onTransitionStart()
            startActivity(Intent(this, ChatListActivity::class.java))
            PrimeTransitions.applyOpenTransition(this)
            finishAffinity()
        } else {
            showError(b, getString(R.string.login_error_wrong_password))
        }
    }

    private fun submitRegistration(b: ActivityLoginContentBinding, sharedPreferences: android.content.SharedPreferences) {
        val email = AccountManager.normalizeEmail(b.etEmail.text?.toString())
        val username = AccountManager.normalizeUsername(b.etUsername.text?.toString())
        val name = b.etName.text?.toString()?.trim().orEmpty()
        val password = b.etPassword.text?.toString().orEmpty()

        val emailError = ValidationUtils.validateEmail(email, sharedPreferences)
        if (emailError != null) {
            showError(b, emailError)
            b.etEmail.requestFocus()
            return
        }

        val usernameError = ValidationUtils.validateUsername(username, sharedPreferences)
        if (usernameError != null) {
            showError(b, usernameError)
            b.etUsername.requestFocus()
            return
        }

        val nameError = ValidationUtils.validateName(name)
        if (nameError != null) {
            showError(b, nameError)
            b.etName.requestFocus()
            return
        }

        val passError = ValidationUtils.validatePassword(password)
        if (passError != null) {
            showError(b, passError)
            b.etPassword.requestFocus()
            return
        }

        hideError(b)

        var finalAvatarStr: String? = null
        if (avatarUri != null) {
            try {
                val timestamp = System.currentTimeMillis()
                val isGif = avatarUri.toString().lowercase().contains(".gif")
                val ext = if (isGif) ".gif" else ".jpg"
                val permFile = File(filesDir, "my_profile_avatar_${timestamp}$ext")

                contentResolver.openInputStream(avatarUri!!)?.use { input ->
                    FileOutputStream(permFile).use { output ->
                        input.copyTo(output)
                    }
                }
                finalAvatarStr = if (permFile.exists() && permFile.length() > 0) {
                    Uri.fromFile(permFile).toString()
                } else {
                    avatarUri.toString()
                }
            } catch (_: Exception) {
                finalAvatarStr = avatarUri.toString()
            }
        }

        AccountManager.createAccount(
            context = this,
            email = email,
            username = username,
            displayName = name,
            password = password,
            avatarUri = finalAvatarStr
        )

        LavaBackgroundState.onTransitionStart()
        startActivity(Intent(this, ChatListActivity::class.java))
        PrimeTransitions.applyOpenTransition(this)
        finishAffinity()
    }

    private fun triggerVibration() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }

            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(80L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(80L)
                }
            }
        } catch (_: Exception) {}
    }

    private fun showError(b: ActivityLoginContentBinding, message: String) {
        b.tvError.text = message
        if (b.tvError.visibility != View.VISIBLE) {
            b.tvError.visibility = View.VISIBLE
            b.tvError.alpha = 0f
            b.tvError.translationY = -8f
            b.tvError.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(180L)
                .setInterpolator(FastOutSlowInInterpolator())
                .start()
        }
        b.tvError.shake()
        triggerVibration()
    }

    private fun hideError(b: ActivityLoginContentBinding) {
        if (b.tvError.visibility == View.VISIBLE) {
            b.tvError.animate()
                .alpha(0f)
                .setDuration(150L)
                .withEndAction {
                    b.tvError.visibility = View.GONE
                }
                .start()
        }
    }

    private fun updateToggleModeButtonStyle(
        b: ActivityLoginContentBinding,
        darkTheme: Boolean,
        isSecondary: Boolean
    ) {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val onAccentColor = ColorAccentManager.getOnAccentColor(accentColor)
        if (isSecondary) {
            val strokeColor = if (darkTheme) AndroidColor.parseColor("#33FFFFFF") else AndroidColor.parseColor("#CBD5E1")
            val textColor = if (darkTheme) AndroidColor.parseColor("#E2E8F0") else AndroidColor.parseColor("#0F172A")
            b.btnToggleMode.backgroundTintList = ColorStateList.valueOf(AndroidColor.TRANSPARENT)
            b.btnToggleMode.strokeWidth = (1 * resources.displayMetrics.density).toInt().coerceAtLeast(1)
            b.btnToggleMode.strokeColor = ColorStateList.valueOf(strokeColor)
            b.btnToggleMode.setTextColor(textColor)
        } else {
            b.btnToggleMode.backgroundTintList = ColorStateList.valueOf(accentColor)
            b.btnToggleMode.strokeWidth = 0
            b.btnToggleMode.setTextColor(onAccentColor)
        }
    }

    private fun setupContrastColors(b: ActivityLoginContentBinding, darkTheme: Boolean) {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val onAccentColor = ColorAccentManager.getOnAccentColor(accentColor)
        val titleColor = if (darkTheme) AndroidColor.parseColor("#F1F5F9") else AndroidColor.parseColor("#0F172A")
        val subtitleColor = if (darkTheme) AndroidColor.parseColor("#94A3B8") else AndroidColor.parseColor("#64748B")
        val iconTint = if (darkTheme) AndroidColor.WHITE else AndroidColor.parseColor("#1E293B")
        val inputTextColor = if (darkTheme) AndroidColor.parseColor("#E2E8F0") else AndroidColor.parseColor("#0F172A")
        val hintColor = if (darkTheme) AndroidColor.parseColor("#94A3B8") else AndroidColor.parseColor("#64748B")
        val hintColorList = ColorStateList.valueOf(hintColor)
        val boxBgColor = if (darkTheme) AndroidColor.parseColor("#1AFFFFFF") else AndroidColor.parseColor("#140F172A")
        val defaultStrokeColor = if (darkTheme) AndroidColor.parseColor("#33FFFFFF") else AndroidColor.parseColor("#CBD5E1")
        val strokeColorList = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_focused),
                intArrayOf()
            ),
            intArrayOf(accentColor, defaultStrokeColor)
        )

        b.tvTitle.setTextColor(titleColor)
        b.tvSubtitle.setTextColor(subtitleColor)
        b.btnBack.setColorFilter(iconTint)

        b.tvMatchedUsernameBadge.setTextColor(titleColor)
        b.tvMatchedUsernameBadge.backgroundTintList = ColorStateList.valueOf(boxBgColor)

        b.etEmail.setTextColor(inputTextColor)
        b.etUsername.setTextColor(inputTextColor)
        b.etName.setTextColor(inputTextColor)
        b.etPassword.setTextColor(inputTextColor)

        b.etEmail.setHintTextColor(hintColor)
        b.etUsername.setHintTextColor(hintColor)
        b.etName.setHintTextColor(hintColor)
        b.etPassword.setHintTextColor(hintColor)

        listOf(b.inputLayoutEmail, b.inputLayoutUsername, b.inputLayoutName, b.inputLayoutPassword).forEach { til ->
            til.defaultHintTextColor = hintColorList
            til.setHintTextColor(hintColorList)
            til.boxBackgroundColor = boxBgColor
            til.setBoxStrokeColorStateList(strokeColorList)
        }
        b.inputLayoutUsername.setPrefixTextColor(ColorStateList.valueOf(accentColor))
        b.inputLayoutEmail.setEndIconTintList(ColorStateList.valueOf(hintColor))
        b.inputLayoutPassword.setEndIconTintList(ColorStateList.valueOf(iconTint))

        b.btnSubmitArrow.backgroundTintList = ColorStateList.valueOf(accentColor)
        b.btnSubmitArrow.imageTintList = ColorStateList.valueOf(onAccentColor)

        b.btnRegisterSubmit.setTextColor(onAccentColor)
        b.btnRegisterSubmit.backgroundTintList = ColorStateList.valueOf(accentColor)
        b.btnRegisterSubmit.strokeWidth = 0

        b.tvSelectPhoto.setTextColor(accentColor)
        b.tvAvatarsHint.setTextColor(accentColor)
        presetAvatarViews.forEach { (iv, _) -> iv.strokeColor = ColorStateList.valueOf(accentColor) }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        currentFocus?.let { focusedView ->
            imm.hideSoftInputFromWindow(focusedView.windowToken, 0)
            focusedView.clearFocus()
        }
    }

    private fun showKeyboard(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(view, 0)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val focused = currentFocus
            if (focused is EditText) {
                val outRect = Rect()
                focused.getGlobalVisibleRect(outRect)
                if (!outRect.contains(event.rawX.toInt(), event.rawY.toInt())) {
                    hideKeyboard()
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        binding?.root?.let { ViewCompat.requestApplyInsets(it) }
    }

    override fun onResume() {
        super.onResume()
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        LavaBackgroundState.onActivityResumed()
        binding?.let { b ->
            applyBlurIntensity(b.loginBlurCard, 20f)
            setBlurAutoUpdateSafe(b.loginBlurCard, true)
            ColorAccentManager.tintViewTree(b.root, ColorAccentManager.getCurrentAccentColor(this))
            setupContrastColors(b, isDarkThemeActive)
            updateToggleModeButtonStyle(b, isDarkThemeActive, isSecondary = isRegistrationMode || isPasswordState)
            b.root.alpha = 1f
        }
    }

    override fun onPause() {
        setBlurAutoUpdateSafe(binding?.loginBlurCard, false)
        super.onPause()
    }

    override fun onDestroy() {
        binding = null
        super.onDestroy()
    }
}
