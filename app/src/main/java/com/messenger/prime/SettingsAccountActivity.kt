package com.messenger.prime

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.google.android.material.textfield.TextInputLayout
import com.messenger.prime.databinding.ActivitySettingsAccountBinding
import com.messenger.prime.shapes.M3EShapes
import java.util.concurrent.Executors

class SettingsAccountActivity : BaseSettingsDetailActivity() {

    private lateinit var b: ActivitySettingsAccountBinding
    private var currentAccountId = ""
    private var currentNameInDB = ""
    private var currentUsernameInDB = ""
    private var currentStatusInDB = ""
    private var currentEmailInDB = ""
    private var currentPassInDB = ""
    private var isProgrammaticUpdate = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySettingsAccountBinding.inflate(layoutInflater)
        setContentView(b.root)

        setupDetailHeroChrome(
            rootView = b.root,
            heroStage = b.layoutAccountHeroStage,
            heroOverlay = b.layoutAccountHeroOverlay,
            scrollView = b.scrollAccountSettings,
            title = getString(R.string.settings_account_title),
            subtitle = null,
            heroHeightFraction = 0.30f,
            heroMinDp = 216,
            heroMaxDp = 268,
            imeHeroHeightFraction = 0.17f,
            imeHeroMinDp = 144,
            imeHeroMaxDp = 180,
            animatedCards = listOf(b.cardAccountForm, b.cardAccountProfiles, b.cardAccountSession)
        )

        applyAccentStyling()
        loadAccountStateIntoForm(forceResetFields = true)
        setupHeroBadgeActions()
        setupEditingListeners()
        setupProfilesSection()
        setupSessionActions()
        ColorAccentManager.tintViewTree(b.root, ColorAccentManager.getCurrentAccentColor(this))
    }

    override fun onResume() {
        super.onResume()
        val latestAccountId = AccountManager.getCurrentAccountId(this)
        loadAccountStateIntoForm(forceResetFields = latestAccountId != currentAccountId)
        setupProfilesSection()
    }

    private fun applyAccentStyling() {
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val dividerColor = ContextCompat.getColor(this, R.color.prime_divider)
        val dangerColor = ContextCompat.getColor(this, R.color.prime_danger)

        SettingsSupport.applyM3EBadgeIcon(b.ivIconAccountCard, accentColor, M3EShapes.circle, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconProfilesCard, accentColor, M3EShapes.cookie6Sided, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconSessionLogout, dangerColor, M3EShapes.square, isDark)

        b.tvTitleAccountCard.setTextColor(accentColor)
        b.tvTitleProfilesCard.setTextColor(accentColor)

        b.btnSaveAccount.backgroundTintList = ColorStateList.valueOf(accentColor)
        b.btnSaveAccount.setTextColor(ColorAccentManager.getOnAccentColor(accentColor))

        b.btnAddProfile.strokeColor = ColorStateList.valueOf(dividerColor)
        b.btnAddProfile.setTextColor(accentColor)
        b.btnAddProfile.iconTint = ColorStateList.valueOf(accentColor)

        b.inputLayoutUsername.setPrefixTextColor(ColorStateList.valueOf(accentColor))

        val strokeStates = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_focused),
                intArrayOf()
            ),
            intArrayOf(accentColor, dividerColor)
        )
        listOf(
            b.inputLayoutName,
            b.inputLayoutUsername,
            b.inputLayoutStatus,
            b.inputLayoutEmail,
            b.inputLayoutPassword
        ).forEach { til ->
            til.setBoxStrokeColorStateList(strokeStates)
        }

        b.layoutHeroUsernameBadge.outlineProvider = ViewOutlineProvider.BACKGROUND
        b.layoutHeroUsernameBadge.clipToOutline = true
        b.cardAccountSession.addBounceTouchEffect()
    }

    private fun loadAccountStateIntoForm(forceResetFields: Boolean) {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = AccountManager.getCurrentAccountId(this)
        val defaultMe = getString(R.string.settings_default_me)

        val dbPass = sharedPrefs.getString(currentUser, "") ?: ""
        val dbName = sharedPrefs.getString("${currentUser}_name", null)
            ?: sharedPrefs.getString("my_name", null)
            ?: sharedPrefs.getString("my_local_name", null)
            ?: sharedPrefs.getString("current_user_name", null)
            ?: defaultMe
        val dbUsername = AccountManager.normalizeUsername(
            sharedPrefs.getString("${currentUser}_username", null)
                ?: sharedPrefs.getString("my_username", null)
                ?: if (!currentUser.startsWith("prime_")) currentUser else ""
        )
        val dbStatus = AccountManager.getMyStatus(this)
        val dbEmail = AccountManager.normalizeEmail(
            sharedPrefs.getString("${currentUser}_email", null)
                ?: sharedPrefs.getString("my_email", null)
        )

        currentAccountId = currentUser
        currentNameInDB = dbName
        currentUsernameInDB = dbUsername
        currentStatusInDB = dbStatus
        currentEmailInDB = dbEmail
        currentPassInDB = dbPass

        updateDetailSubtitle(b.root, currentNameInDB)

        if (forceResetFields) {
            isProgrammaticUpdate = true
            b.etSettingsName.setText(currentNameInDB)
            b.etSettingsUsername.setText(currentUsernameInDB)
            b.etSettingsStatus.setText(currentStatusInDB)
            b.etSettingsEmail.setText(currentEmailInDB)
            b.etSettingsPassword.setText(currentPassInDB)
            clearFieldErrors()
            isProgrammaticUpdate = false
        }

        val previewName = b.etSettingsName.text?.toString()?.trim().orEmpty()
        val previewUsername = AccountManager.normalizeUsername(b.etSettingsUsername.text?.toString())
        val previewStatus = b.etSettingsStatus.text?.toString()?.trim().orEmpty()
        bindHeroAccountPreview(previewName, previewUsername, previewStatus)
        checkAccountChanges()
    }

    private fun bindHeroAccountPreview(displayName: String, username: String, status: String = "") {
        val safeName = displayName.ifBlank { currentNameInDB.ifBlank { getString(R.string.settings_default_me) } }
        b.tvHeroAccountName.text = safeName

        val cleanUsername = AccountManager.normalizeUsername(username)
        if (cleanUsername.isNotEmpty()) {
            b.tvHeroUsername.text = "@$cleanUsername"
            b.tvHeroUsername.setTextColor(ContextCompat.getColor(this, R.color.prime_text_primary))
            b.ivHeroUsernameCopy.visibility = View.VISIBLE
            b.layoutHeroUsernameBadge.isClickable = true
        } else {
            b.tvHeroUsername.setText(R.string.settings_account_username_not_set)
            b.tvHeroUsername.setTextColor(ContextCompat.getColor(this, R.color.prime_text_secondary))
            b.ivHeroUsernameCopy.visibility = View.GONE
            b.layoutHeroUsernameBadge.isClickable = false
        }

        val displayStatus = status.ifBlank { currentStatusInDB }
        if (displayStatus.isNotBlank()) {
            b.tvHeroStatus.text = displayStatus
            b.tvHeroStatus.visibility = View.VISIBLE
        } else {
            b.tvHeroStatus.visibility = View.GONE
        }

        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val coverUri = sharedPrefs.getString("${currentAccountId}_cover", null)?.takeIf { it.isNotBlank() }
            ?: sharedPrefs.getString("my_profile_cover", null)?.takeIf { it.isNotBlank() }
        if (!coverUri.isNullOrEmpty()) {
            b.ivHeroCover.visibility = View.VISIBLE
            loadAvatarIntoView(this, coverUri, b.ivHeroCover, safeName)
        } else {
            b.ivHeroCover.visibility = View.GONE
        }

        val avatarUri = AvatarManager.getMyAvatarUri(this)
        val avatarSizePx = (72 * resources.displayMetrics.density).toInt()
        val radiusPx = getAvatarCornerRadiusPx(this, avatarSizePx)

        if (!avatarUri.isNullOrEmpty()) {
            b.ivHeroAvatar.visibility = View.VISIBLE
            b.tvHeroAvatarInitials.visibility = View.GONE
            loadAvatarIntoView(this, avatarUri, b.ivHeroAvatar, safeName)
        } else {
            b.ivHeroAvatar.visibility = View.GONE
            b.tvHeroAvatarInitials.visibility = View.VISIBLE
            b.tvHeroAvatarInitials.text = safeName.take(1).uppercase()
            b.tvHeroAvatarInitials.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = radiusPx.toFloat()
                setColor(ColorAccentManager.getAvatarColor(safeName))
            }
        }
    }

    private fun setupHeroBadgeActions() {
        b.layoutHeroUsernameBadge.setOnClickListener {
            val cleanUsername = AccountManager.normalizeUsername(b.etSettingsUsername.text?.toString())
                .ifBlank { currentUsernameInDB }
            if (cleanUsername.isEmpty()) return@setOnClickListener
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("username", "@$cleanUsername"))
            PrimeNotification.show(this, getString(R.string.settings_account_username_copied, cleanUsername))
        }
    }

    private fun clearFieldErrors() {
        b.inputLayoutName.error = null
        b.inputLayoutUsername.error = null
        b.inputLayoutEmail.error = null
        b.inputLayoutPassword.error = null
    }

    private fun setupEditingListeners() {
        val textWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (isProgrammaticUpdate) return
                clearFieldErrors()
                checkAccountChanges()
                val liveName = b.etSettingsName.text?.toString()?.trim().orEmpty()
                val liveUsername = AccountManager.normalizeUsername(b.etSettingsUsername.text?.toString())
                val liveStatus = b.etSettingsStatus.text?.toString()?.trim().orEmpty()
                bindHeroAccountPreview(liveName, liveUsername, liveStatus)
            }
            override fun afterTextChanged(s: Editable?) {}
        }
        b.etSettingsName.addTextChangedListener(textWatcher)
        b.etSettingsUsername.addTextChangedListener(textWatcher)
        b.etSettingsStatus.addTextChangedListener(textWatcher)
        b.etSettingsEmail.addTextChangedListener(textWatcher)
        b.etSettingsPassword.addTextChangedListener(textWatcher)

        b.etSettingsName.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                b.etSettingsUsername.requestFocus()
                true
            } else false
        }

        b.etSettingsUsername.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                b.etSettingsStatus.requestFocus()
                true
            } else false
        }

        b.etSettingsStatus.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                b.etSettingsEmail.requestFocus()
                true
            } else false
        }

        b.etSettingsEmail.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                b.etSettingsPassword.requestFocus()
                true
            } else false
        }

        b.etSettingsPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                if (b.btnSaveAccount.visibility == View.VISIBLE) {
                    b.btnSaveAccount.performClick()
                } else {
                    clearInputFocus()
                }
                true
            } else false
        }

        b.btnSaveAccount.setOnClickListener {
            val newName = b.etSettingsName.text?.toString()?.trim().orEmpty()
            val newUsername = AccountManager.normalizeUsername(b.etSettingsUsername.text?.toString())
            val newStatus = b.etSettingsStatus.text?.toString()?.trim().orEmpty()
            val newEmail = AccountManager.normalizeEmail(b.etSettingsEmail.text?.toString())
            val newPass = b.etSettingsPassword.text?.toString().orEmpty()
            val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)

            val errorName = ValidationUtils.validateName(newName)
            val errorUsername = ValidationUtils.validateUsername(newUsername, sharedPrefs, currentAccountId)
            val errorEmail = if (newEmail.isNotBlank() || currentEmailInDB.isNotBlank()) {
                ValidationUtils.validateEmail(newEmail, sharedPrefs, currentAccountId)
            } else {
                null
            }
            val errorPass = ValidationUtils.validatePassword(newPass)

            if (errorName != null || errorUsername != null || errorEmail != null || errorPass != null) {
                val firstInvalid: TextInputLayout? = listOfNotNull(
                    errorName?.let {
                        b.inputLayoutName.error = it
                        b.inputLayoutName.shake()
                        b.inputLayoutName
                    },
                    errorUsername?.let {
                        b.inputLayoutUsername.error = it
                        b.inputLayoutUsername.shake()
                        b.inputLayoutUsername
                    },
                    errorEmail?.let {
                        b.inputLayoutEmail.error = it
                        b.inputLayoutEmail.shake()
                        b.inputLayoutEmail
                    },
                    errorPass?.let {
                        b.inputLayoutPassword.error = it
                        b.inputLayoutPassword.shake()
                        b.inputLayoutPassword
                    }
                ).firstOrNull()
                firstInvalid?.editText?.requestFocus()
                return@setOnClickListener
            }

            AccountManager.updateAccountCredentials(
                context = this,
                accountId = currentAccountId,
                newEmail = newEmail,
                newUsername = newUsername,
                newDisplayName = newName,
                newPassword = newPass,
                newStatus = newStatus
            )

            currentNameInDB = newName
            currentUsernameInDB = newUsername
            currentStatusInDB = newStatus
            currentEmailInDB = newEmail
            currentPassInDB = newPass

            isProgrammaticUpdate = true
            if (b.etSettingsName.text?.toString() != newName) b.etSettingsName.setText(newName)
            if (b.etSettingsUsername.text?.toString() != newUsername) b.etSettingsUsername.setText(newUsername)
            if (b.etSettingsStatus.text?.toString() != newStatus) b.etSettingsStatus.setText(newStatus)
            if (b.etSettingsEmail.text?.toString() != newEmail) b.etSettingsEmail.setText(newEmail)
            isProgrammaticUpdate = false

            updateDetailSubtitle(b.root, newName)
            bindHeroAccountPreview(newName, newUsername, newStatus)
            setupProfilesSection()

            Executors.newSingleThreadExecutor().execute {
                SettingsSupport.sendProfileUpdateOverBluetooth(applicationContext)
            }

            PrimeNotification.show(this, getString(R.string.settings_account_updated_short))
            clearInputFocus()
            checkAccountChanges()
        }

        checkAccountChanges()
    }

    private fun clearInputFocus() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val focused = currentFocus ?: b.etSettingsName
        imm.hideSoftInputFromWindow(focused.windowToken, 0)
        b.etSettingsName.clearFocus()
        b.etSettingsUsername.clearFocus()
        b.etSettingsStatus.clearFocus()
        b.etSettingsEmail.clearFocus()
        b.etSettingsPassword.clearFocus()
    }

    private fun checkAccountChanges() {
        val newName = b.etSettingsName.text?.toString()?.trim().orEmpty()
        val newUsername = AccountManager.normalizeUsername(b.etSettingsUsername.text?.toString())
        val newStatus = b.etSettingsStatus.text?.toString()?.trim().orEmpty()
        val newEmail = AccountManager.normalizeEmail(b.etSettingsEmail.text?.toString())
        val newPass = b.etSettingsPassword.text?.toString().orEmpty()

        val nameChanged = newName != currentNameInDB
        val usernameChanged = newUsername != currentUsernameInDB
        val statusChanged = newStatus != currentStatusInDB
        val emailChanged = newEmail != currentEmailInDB
        val passChanged = newPass != currentPassInDB

        val show = (nameChanged || usernameChanged || statusChanged || emailChanged || passChanged) &&
            newUsername.isNotEmpty() &&
            newName.isNotEmpty()
        b.btnSaveAccount.visibility = if (show) View.VISIBLE else View.GONE
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val v = currentFocus
            if (v is EditText) {
                val outRect = Rect()
                v.getGlobalVisibleRect(outRect)
                if (!outRect.contains(event.rawX.toInt(), event.rawY.toInt())) {
                    v.clearFocus()
                    val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.hideSoftInputFromWindow(v.windowToken, 0)
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun setupProfilesSection() {
        b.containerProfilesList.removeAllViews()
        val savedAccounts = AccountManager.getSavedAccounts(this)
        val density = resources.displayMetrics.density
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)

        b.btnAddProfile.setOnClickListener {
            val intent = Intent(this, LoginActivity::class.java).apply {
                putExtra("IS_ADDING_NEW_ACCOUNT", true)
            }
            startActivity(intent)
            PrimeTransitions.applyOpenTransition(this)
        }

        if (savedAccounts.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = getString(R.string.settings_account_profiles_empty)
                setTextColor(ContextCompat.getColor(context, R.color.prime_text_secondary))
                textSize = 13f
                setPadding(0, (8 * density).toInt(), 0, (8 * density).toInt())
            }
            b.containerProfilesList.addView(emptyTv)
            return
        }

        savedAccounts.forEach { account ->
            val row = layoutInflater.inflate(R.layout.item_settings_profile_row, b.containerProfilesList, false)
            row.outlineProvider = ViewOutlineProvider.BACKGROUND
            row.clipToOutline = true

            val ivAvatar = row.findViewById<com.google.android.material.imageview.ShapeableImageView>(R.id.ivProfileRowAvatar)
            val tvInitials = row.findViewById<TextView>(R.id.tvProfileRowInitials)
            val tvName = row.findViewById<TextView>(R.id.tvProfileRowName)
            val tvEmail = row.findViewById<TextView>(R.id.tvProfileRowEmail)
            val tvActiveBadge = row.findViewById<TextView>(R.id.tvProfileActiveBadge)
            val btnDelete = row.findViewById<ImageView>(R.id.btnDeleteProfile)

            tvName.text = account.displayName
            val subText = buildString {
                if (account.username.isNotBlank()) append("@${account.username}")
                if (account.email.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(account.email)
                }
                if (isEmpty()) append(account.id)
            }
            tvEmail.text = subText

            val radiusPx = getAvatarCornerRadiusPx(this, (48 * density).toInt())
            if (!account.avatarUri.isNullOrEmpty()) {
                ivAvatar.visibility = View.VISIBLE
                tvInitials.visibility = View.GONE
                loadAvatarIntoView(this, account.avatarUri, ivAvatar, account.displayName)
            } else {
                ivAvatar.visibility = View.GONE
                tvInitials.visibility = View.VISIBLE
                tvInitials.text = account.displayName.take(1).uppercase()
                tvInitials.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = radiusPx.toFloat()
                    setColor(ColorAccentManager.getAvatarColor(account.displayName))
                }
            }

            if (account.isActive) {
                tvActiveBadge.visibility = View.VISIBLE
                tvActiveBadge.backgroundTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, if (isDark) 48 else 28))
                tvActiveBadge.setTextColor(accentColor)
                btnDelete.visibility = View.GONE
                row.backgroundTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accentColor, if (isDark) 32 else 16))
                row.isClickable = false
                row.isFocusable = false
            } else {
                tvActiveBadge.visibility = View.GONE
                btnDelete.visibility = View.VISIBLE
                row.backgroundTintList = null
                row.setOnClickListener {
                    if (AccountManager.switchActiveAccount(this, account.id, notifyBroadcasts = true)) {
                        PrimeNotification.show(this, getString(R.string.settings_account_switched_format, account.displayName))
                        val intent = Intent(this, ChatListActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        startActivity(intent)
                        PrimeTransitions.applyOpenTransition(this)
                        finishAffinity()
                    }
                }
                btnDelete.setOnClickListener {
                    PrimeBlurDialog.show(
                        activity = this,
                        title = getString(R.string.settings_account_remove_profile_title),
                        message = getString(R.string.settings_account_remove_profile_msg, account.displayName),
                        positiveText = getString(R.string.action_delete),
                        negativeText = getString(R.string.common_no),
                        isPositiveDanger = true,
                        onPositive = {
                            AccountManager.removeAccount(this, account.id)
                            PrimeNotification.show(this, getString(R.string.settings_account_removed_short))
                            setupProfilesSection()
                        }
                    )
                }
            }

            b.containerProfilesList.addView(row)
        }
    }

    private fun setupSessionActions() {
        b.rowAccountLogout.setOnClickListener {
            PrimeBlurDialog.show(
                activity = this,
                title = getString(R.string.settings_logout_prompt_title),
                message = getString(R.string.settings_logout_prompt_msg),
                positiveText = getString(R.string.common_yes),
                negativeText = getString(R.string.common_no),
                isPositiveDanger = true,
                onPositive = {
                    try {
                        BluetoothConnectionManager.getInstance().broadcastPacket(9.toByte(), "DISCONNECT".toByteArray(Charsets.UTF_8))
                        BluetoothConnectionManager.getInstance().disconnect()
                        BluetoothSocketHolder.clearSocket()
                        PrimeBluetoothService.stopService(this)
                    } catch (_: Exception) {}
                    AccountManager.signOutCurrentSession(this)
                    startActivity(Intent(this, LoginActivity::class.java))
                    PrimeTransitions.applyOpenTransition(this)
                    finishAffinity()
                }
            )
        }
    }
}
