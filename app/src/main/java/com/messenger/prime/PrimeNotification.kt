package com.messenger.prime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.support.v4.media.session.MediaSessionCompat
import android.util.Log
import java.util.Locale
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextSwitcher
import android.widget.TextView
import android.graphics.drawable.GradientDrawable
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.IconCompat
import eightbitlab.com.blurview.BlurView as EightBitBlurView
import java.io.File
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Кастомная система уведомлений ("островков"), заменяющая Toast,
 * а также централизованный менеджер системных push-уведомлений.
 */
object PrimeNotification {

    class MediaReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                "ACTION_PLAY_PAUSE" -> PrimeMusicManager.togglePlayPause(context)
                "ACTION_NEXT" -> PrimeMusicManager.playNextTrack(context)
                "ACTION_PREV" -> PrimeMusicManager.playPreviousTrack(context)
                "ACTION_VIDEO_NOTE_PLAY_PAUSE" -> VideoNoteMediaSessionManager.handleNotificationAction("ACTION_VIDEO_NOTE_PLAY_PAUSE")
                "ACTION_VIDEO_NOTE_STOP" -> VideoNoteMediaSessionManager.handleNotificationAction("ACTION_VIDEO_NOTE_STOP")
            }
        }
    }

    private const val DURATION = 3000L // 3 секунды
    private const val TAG = "PrimeNotification"

    private fun decodeSampledBitmap(path: String, maxDim: Int): android.graphics.Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(path, options)
        } catch (_: Throwable) {
            null
        }
    }

    private var activeNotificationRef: WeakReference<View>? = null
    private var activeTimerAnimator: ValueAnimator? = null

    private fun resolveNotificationIconAndTint(
        context: Context,
        message: String,
        customIconRes: Int = 0,
        customIconTint: Int? = null
    ): Pair<Int, Int> {
        val brandColor = ColorAccentManager.getCurrentAccentColor(context)
        val errorColor = ContextCompat.getColor(context, R.color.prime_danger)
        val warningColor = ContextCompat.getColor(context, R.color.prime_warning)
        val aiColor = brandColor

        if (customIconRes != 0) {
            val tint = customIconTint ?: brandColor
            return Pair(customIconRes, tint)
        }

        val msgLower = message.lowercase(Locale.ROOT)

        return when {
            // Удаление / Очистка
            msgLower.contains("удал") || msgLower.contains("очищ") -> Pair(R.drawable.ic_trash, errorColor)

            // Ошибки / Сбои / Отмена
            msgLower.contains("ошибк") || msgLower.contains("не удалос") || msgLower.contains("не найден") ||
            msgLower.contains("отменен") || msgLower.contains("отключен") || msgLower.contains("сбой") -> Pair(R.drawable.ic_error, errorColor)

            // Предупреждения / Лимиты / Ограничения / Разрешения
            msgLower.contains("необходим") || msgLower.contains("включит") || msgLower.contains("требуют") ||
            msgLower.contains("нельзя") || msgLower.contains("не поддерж") || msgLower.contains("превышен") ||
            msgLower.contains("лимит") || msgLower.contains("максимум") || msgLower.contains("пуст") ||
            msgLower.contains("сначала") || msgLower.contains("внимание") -> Pair(R.drawable.ic_error, warningColor)

            // Копирование
            msgLower.contains("скопиров") || msgLower.contains("буфер") -> Pair(R.drawable.ic_copy, brandColor)

            // Редактирование / Изменение
            msgLower.contains("измен") || msgLower.contains("обновл") || msgLower.contains("редакт") -> Pair(R.drawable.ic_edit, brandColor)

            // Открепление (проверяем ДО закрепления)
            msgLower.contains("откреп") -> Pair(R.drawable.ic_unpin, brandColor)

            // Закрепление
            msgLower.contains("закреп") -> Pair(R.drawable.ic_pin, brandColor)

            // Прочитано
            msgLower.contains("прочитан") -> Pair(R.drawable.ic_done_all, brandColor)

            // Уведомления отключены / Звук выключен
            msgLower.contains("отключ") || msgLower.contains("выключ") -> Pair(R.drawable.ic_notifications_off, warningColor)

            // Уведомления включены
            msgLower.contains("уведомлен") -> Pair(R.drawable.ic_notifications, brandColor)

            // Переподключение / Загрузка / Поиск
            msgLower.contains("попытк") || msgLower.contains("загрузк") || msgLower.contains("поиск") -> Pair(R.drawable.ic_refresh, brandColor)

            // Пересылка
            msgLower.contains("пересла") || msgLower.contains("пересылк") -> Pair(R.drawable.ic_forward, brandColor)

            // AI / Плагины / Модели
            msgLower.contains("ai") || msgLower.contains("плагин") || msgLower.contains("модель") || msgLower.contains("⚡") -> Pair(R.drawable.ic_prime_ai, aiColor)

            // Режим читателя
            msgLower.contains("читател") -> Pair(R.drawable.ic_book, brandColor)

            // Сеть / Bluetooth / Устройства
            msgLower.contains("сети") || msgLower.contains("bluetooth") || msgLower.contains("устройств") -> Pair(R.drawable.ic_nav_devices, brandColor)

            // Обои / Темы / Цвет / Качество / Аватар
            msgLower.contains("обои") || msgLower.contains("цвет") || msgLower.contains("тем") ||
            msgLower.contains("акцент") || msgLower.contains("качеств") || msgLower.contains("аватар") ||
            msgLower.contains("фото") || msgLower.contains("gif") -> Pair(R.drawable.ic_live_fon, brandColor)

            // По умолчанию (Успех / Готово)
            else -> Pair(R.drawable.ic_done, brandColor)
        }
    }

    private fun findActivity(context: Context?): Activity? {
        var ctx = context
        while (ctx is android.content.ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    @JvmStatic
    fun show(context: Context?, message: String, onUndo: (() -> Unit)?) {
        show(context, message, 0, null, onUndo)
    }

    @JvmStatic
    @JvmOverloads
    fun show(
        context: Context?,
        message: String,
        iconRes: Int = 0,
        iconTint: Int? = null,
        onUndo: (() -> Unit)? = null,
        durationMs: Long = 3200L
    ) {
        val activity = findActivity(context)
        if (activity != null) {
            showInternal(activity, message, iconRes, iconTint, onUndo, durationMs)
        } else if (context != null) {
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun showInternal(
        activity: Activity?,
        message: String,
        customIconRes: Int,
        customIconTint: Int?,
        onUndo: (() -> Unit)?,
        durationMs: Long = 3200L
    ) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) return
        activity.runOnUiThread {
            try {
                val rootLayout = activity.findViewById<ViewGroup>(android.R.id.content) ?: return@runOnUiThread

                // Снимаем предыдущее активное уведомление без наложения
                activeTimerAnimator?.cancel()
                activeTimerAnimator = null
                activeNotificationRef?.get()?.let { oldView ->
                    setBlurAutoUpdateSafe(oldView, false)
                    (oldView.parent as? ViewGroup)?.removeView(oldView)
                }
                activeNotificationRef = null

                val inflater = LayoutInflater.from(activity)
                val notificationView = inflater.inflate(R.layout.layout_prime_notification, rootLayout, false)

                val textView = notificationView.findViewById<TextView>(R.id.tvNotificationText)
                val ivIcon = notificationView.findViewById<ImageView>(R.id.ivNotificationIcon)
                val layoutIconContainer = notificationView.findViewById<FrameLayout>(R.id.layoutIconContainer)
                val layoutTimer = notificationView.findViewById<View>(R.id.layoutTimer)
                val pbTimer = notificationView.findViewById<ProgressBar>(R.id.pbTimer)
                val tsSeconds = notificationView.findViewById<TextSwitcher>(R.id.tsTimerSeconds)
                val btnUndo = notificationView.findViewById<View>(R.id.btnUndo)

                textView.text = message

                // Динамическая иконка и подложка M3E в зависимости от ситуации
                val (resolvedIconRes, resolvedTint) = resolveNotificationIconAndTint(activity, message, customIconRes, customIconTint)
                ivIcon.setImageResource(resolvedIconRes)
                ivIcon.setColorFilter(resolvedTint)

                val iconBgDrawable = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(ColorUtils.setAlphaComponent(resolvedTint, 38))
                }
                layoutIconContainer.background = iconBgDrawable

                // --- НАСТРОЙКА BlurView ---
                val blurView = notificationView as? EightBitBlurView
                if (blurView != null) {
                    try {
                        val isDark = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                        val overlayColor = getDefaultBlurOverlayColor(activity)
                        val windowBg = activity.window?.decorView?.background
                        blurView.setupBlur(rootLayout, 18f, overlayColor, windowBg)
                    } catch (e: Exception) {
                        Log.w(TAG, "BlurView setup failed, falling back to static background", e)
                    }
                }

                // Настройка параметров отображения
                val density = activity.resources.displayMetrics.density
                val bottomContainer = activity.findViewById<View>(R.id.bottomContainer)
                val inputView = activity.findViewById<View>(R.id.layoutInput)
                val bottomNav = activity.findViewById<View>(R.id.blurBottomNav)
                val bottomSelection = activity.findViewById<View>(R.id.layoutBottomSelectionMode)

                var imeHeight = 0
                var sysNavBarHeight = 0
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val insets = rootLayout.rootWindowInsets
                    if (insets != null) {
                        imeHeight = insets.getInsets(android.view.WindowInsets.Type.ime()).bottom
                        sysNavBarHeight = insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom
                    }
                }

                val inputBottomOffset = if (imeHeight > 0) {
                    imeHeight + (16 * density).toInt()
                } else if (bottomContainer != null && bottomContainer.visibility == View.VISIBLE) {
                    val containerParams = bottomContainer.layoutParams as? ViewGroup.MarginLayoutParams
                    val bottomMargin = containerParams?.bottomMargin ?: 0
                    val containerHeight = if (bottomContainer.height > 0) {
                        bottomContainer.height
                    } else if (inputView != null && inputView.visibility == View.VISIBLE) {
                        if (inputView.height > 0) inputView.height else (64 * density).toInt()
                    } else {
                        (68 * density).toInt()
                    }
                    containerHeight + bottomMargin + (12 * density).toInt() + sysNavBarHeight
                } else if (inputView != null && inputView.visibility == View.VISIBLE) {
                    val inputHeight = if (inputView.height > 0) inputView.height else (64 * density).toInt()
                    inputHeight + (16 * density).toInt() + sysNavBarHeight
                } else if (bottomSelection != null && bottomSelection.visibility == View.VISIBLE) {
                    val height = if (bottomSelection.height > 0) bottomSelection.height else (72 * density).toInt()
                    val params2 = bottomSelection.layoutParams as? ViewGroup.MarginLayoutParams
                    height + (params2?.bottomMargin ?: 0) + (12 * density).toInt() + sysNavBarHeight
                } else if (bottomNav != null && bottomNav.visibility == View.VISIBLE && !PrimeBottomNavHelper.isRailMode(bottomNav)) {
                    val height = if (bottomNav.height > 0) bottomNav.height else (72 * density).toInt()
                    val params2 = bottomNav.layoutParams as? ViewGroup.MarginLayoutParams
                    height + (params2?.bottomMargin ?: 0) + (12 * density).toInt() + sysNavBarHeight
                } else {
                    (30 * density).toInt() + sysNavBarHeight
                }

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                params.bottomMargin = inputBottomOffset
                notificationView.layoutParams = params

                rootLayout.addView(notificationView)
                activeNotificationRef = WeakReference(notificationView)

                // Тактильный отклик
                try {
                    notificationView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                } catch (_: Exception) {}

                // --- ПЛАВНАЯ СОВРЕМЕННАЯ АНИМАЦИЯ ПОЯВЛЕНИЯ ---
                notificationView.alpha = 0f
                notificationView.scaleX = 0.96f
                notificationView.scaleY = 0.96f
                notificationView.translationY = 24f * density
                notificationView.animate()
                    .alpha(1f)
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .translationY(0f)
                    .setDuration(180)
                    .setInterpolator(androidx.interpolator.view.animation.FastOutSlowInInterpolator())
                    .start()

                // --- ЛОГИКА UNDO И ТАЙМЕРА ---
                val textColorPrimary = ContextCompat.getColor(activity, R.color.prime_text_primary)
                tsSeconds.setFactory {
                    TextView(activity).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        gravity = Gravity.CENTER
                        setTextColor(textColorPrimary)
                        textSize = 12f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        fontFeatureSettings = "tnum"
                    }
                }

                var lastSecond = -1
                var isCancelled = false
                val customDuration = if (onUndo != null) DURATION else durationMs.coerceAtLeast(1500L)

                val timerAnimator = ValueAnimator.ofInt(1000, 0).apply {
                    duration = customDuration
                    interpolator = LinearInterpolator()
                    addUpdateListener { animator ->
                        val progress = animator.animatedValue as Int
                        pbTimer.progress = progress

                        val secondsLeft = ceil(progress.toDouble() * customDuration / 1000000.0).toInt().coerceAtLeast(1)
                        if (secondsLeft != lastSecond) {
                            lastSecond = secondsLeft
                            tsSeconds.setText(secondsLeft.toString())
                        }
                    }
                }
                activeTimerAnimator = timerAnimator

                timerAnimator.addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationCancel(animation: Animator) {
                        isCancelled = true
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        if (!isCancelled) {
                            dismiss(notificationView, 0f, 1f)
                        }
                    }
                })
                timerAnimator.start()

                if (onUndo != null) {
                    ivIcon.visibility = View.GONE
                    layoutTimer.visibility = View.VISIBLE
                    btnUndo.visibility = View.VISIBLE
                    btnUndo.setOnClickListener {
                        isCancelled = true
                        timerAnimator.cancel()
                        try {
                            onUndo.invoke()
                        } catch (e: Exception) {
                            Log.e(TAG, "Error in onUndo callback", e)
                        }
                        dismiss(notificationView, 1f, 0f)
                    }
                } else {
                    ivIcon.visibility = View.VISIBLE
                    layoutTimer.visibility = View.GONE
                    btnUndo.visibility = View.GONE
                }

                // --- ЛОГИКА СВАЙПА ---
                var startX = 0f
                var startY = 0f
                var isDragging = false
                val screenWidth = activity.resources.displayMetrics.widthPixels.toFloat()

                notificationView.setOnTouchListener { v, event ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = event.rawX
                            startY = event.rawY
                            false // Разрешаем обработку кликов дочерним элементам (например, btnUndo)
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = event.rawX - startX
                            val dy = event.rawY - startY
                            if (abs(dx) > 10f || abs(dy) > 10f) {
                                isDragging = true
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                                v.translationX = dx
                                v.translationY = if (dy > 0) dy else dy * 0.1f
                                v.alpha = (1f - (abs(dx) / (screenWidth * 0.8f))).coerceIn(0f, 1f)
                            }
                            isDragging
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (isDragging) {
                                val dx = event.rawX - startX
                                val dy = event.rawY - startY

                                if (abs(dx) > screenWidth / 4 || dy > 150f) {
                                    isCancelled = true
                                    timerAnimator.cancel()
                                    dismiss(v, dx, dy)
                                } else {
                                    v.animate()
                                        .translationX(0f)
                                        .translationY(0f)
                                        .alpha(1f)
                                        .setDuration(200)
                                        .start()
                                }
                                isDragging = false
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to show PrimeNotification", e)
            }
        }
    }

    private fun dismiss(view: View, directionX: Float, directionY: Float) {
        if (activeNotificationRef?.get() == view) {
            activeNotificationRef = null
        }
        setBlurAutoUpdateSafe(view, false)
        val animator = view.animate()
            .alpha(0f)
            .setDuration(250)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                val parent = view.parent as? ViewGroup
                parent?.removeView(view)
            }

        if (abs(directionX) > abs(directionY)) {
            animator.translationX(if (directionX >= 0) 800f else -800f)
        } else {
            animator.translationY(800f)
        }
        animator.start()
    }

    // =========================================================================
    //                    СИСТЕМНЫЕ СООБЩЕНИЯ (SYSTEM NOTIFICATIONS)
    // =========================================================================

    private val recentNotificationMsgIds = LinkedHashSet<String>()

    private fun markMessageNotifiedIfNew(messageId: String?): Boolean {
        if (messageId.isNullOrEmpty()) return true
        synchronized(recentNotificationMsgIds) {
            if (recentNotificationMsgIds.contains(messageId)) return false
            if (recentNotificationMsgIds.size >= 100) {
                val first = recentNotificationMsgIds.iterator().next()
                recentNotificationMsgIds.remove(first)
            }
            recentNotificationMsgIds.add(messageId)
            return true
        }
    }

    private fun isChatMutedInternal(
        context: Context,
        sp: android.content.SharedPreferences,
        senderName: String,
        deviceAddress: String?,
        displaySenderName: String
    ): Boolean {
        val now = System.currentTimeMillis()
        val keys = linkedSetOf(senderName, senderName.lowercase(Locale.ROOT), displaySenderName)
        if (!deviceAddress.isNullOrEmpty()) {
            keys.add(deviceAddress)
            keys.add(deviceAddress.uppercase(Locale.US))
            keys.add(deviceAddress.lowercase(Locale.ROOT))
        }
        for (key in keys) {
            if (sp.getLong("mute_until_$key", 0L) > now) {
                return true
            }
        }
        // Fallback: check persisted_chats id/name in case chat was muted by id while notification uses display name (or vice versa)
        try {
            val json = ChatHistoryManager.getPersistedChatsJson(context)
            if (json.isNotEmpty() && json != "[]") {
                val array = org.json.JSONArray(json)
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    val name = obj.optString("name", "")
                    val matches = (!deviceAddress.isNullOrEmpty() && (id.equals(deviceAddress, true) || name.equals(deviceAddress, true))) ||
                        id.equals(senderName, true) || name.equals(senderName, true) ||
                        name.equals(displaySenderName, true)
                    if (matches) {
                        if ((id.isNotEmpty() && sp.getLong("mute_until_$id", 0L) > now) ||
                            (name.isNotEmpty() && sp.getLong("mute_until_$name", 0L) > now)
                        ) {
                            return true
                        }
                    }
                }
            }
        } catch (_: Throwable) {}
        return false
    }

    @JvmStatic
    @JvmOverloads
    fun postMessageNotification(
        context: Context?,
        senderName: String?,
        messageText: String?,
        deviceAddress: String? = null,
        mediaPath: String? = null,
        messageId: String? = null
    ) {
        if (context == null || senderName.isNullOrEmpty()) return

        // Подавляем системные уведомления, если активен чат с данным собеседником
        if (PrimeApplication.isChatActive(deviceAddress, senderName) ||
            ChatPersonActivity.isForegroundWithAddress(deviceAddress) ||
            ChatPersonActivity.isForegroundWithAddress(senderName)) {
            return
        }

        if (!markMessageNotifiedIfNew(messageId)) {
            return
        }

        val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)

        // Отображаемое имя контакта
        var displaySenderName = senderName
        if (!deviceAddress.isNullOrEmpty()) {
            var savedName = sp.getString("contact_name_$deviceAddress", null)
            if (savedName.isNullOrEmpty()) {
                savedName = sp.getString("${deviceAddress}_name", null)
            }
            if (!savedName.isNullOrEmpty() && !BluetoothAdapter.checkBluetoothAddress(savedName)) {
                displaySenderName = savedName
            }
        }
        if (displaySenderName.isNullOrEmpty() || BluetoothAdapter.checkBluetoothAddress(displaySenderName)) {
            displaySenderName = "Prime Собеседник"
        }

        val isChatMuted = isChatMutedInternal(context, sp, senderName, deviceAddress, displaySenderName)

        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val targetChannelId = if (isChatMuted) {
                PrimeApplication.CHANNEL_MESSAGES_SILENT_ID
            } else {
                PrimeApplication.CHANNEL_MESSAGES_ID
            }

            // Создаем канал только если он ещё не создан (без перезаписи настроек пользователя на каждом сообщении)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(targetChannelId) == null) {
                val channel = if (isChatMuted) {
                    NotificationChannel(
                        PrimeApplication.CHANNEL_MESSAGES_SILENT_ID,
                        "Тихие сообщения Prime",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "Уведомления чатов с отключённым звуком"
                        setSound(null, null)
                        enableVibration(false)
                        enableLights(false)
                        setShowBadge(true)
                    }
                } else {
                    NotificationChannel(
                        PrimeApplication.CHANNEL_MESSAGES_ID,
                        "Сообщения Prime",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Уведомления о новых сообщениях и событиях чата"
                        enableVibration(true)
                        vibrationPattern = longArrayOf(0, 250, 250, 250)
                        enableLights(true)
                        setShowBadge(true)
                        setSound(
                            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                            AudioAttributes.Builder()
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                                .build()
                        )
                    }
                }
                nm.createNotificationChannel(channel)
            }

            // Выбираем целевую Activity (планшеты/фолды -> ChatListActivity, телефоны -> ChatPersonActivity)
            val isFoldableOrTablet = context.resources.configuration.smallestScreenWidthDp >= 600
            val targetActivityClass = if (isFoldableOrTablet) ChatListActivity::class.java else ChatPersonActivity::class.java

            val chatIntent = Intent(context, targetActivityClass).apply {
                putExtra("EXTRA_CHAT_NAME", senderName)
                if (!deviceAddress.isNullOrEmpty()) {
                    putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress)
                }
                putExtra("EXTRA_USE_EXISTING_SOCKET", true)
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }

            val keyStr = if (!deviceAddress.isNullOrEmpty()) deviceAddress.uppercase(Locale.US) else senderName
            val notificationId = 10000 + Math.abs(keyStr.hashCode() % 80000)

            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                chatIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            // Построение Person и MessagingStyle с сохранением предыдущих непрочитанных сообщений
            val personBuilder = Person.Builder()
                .setName(displaySenderName)
                .setKey(keyStr)

            val avatarFile = getAvatarFileFor(context, senderName, deviceAddress)
            if (avatarFile != null && avatarFile.exists()) {
                try {
                    val bmp = decodeSampledBitmap(avatarFile.absolutePath, 256)
                    if (bmp != null) {
                        personBuilder.setIcon(IconCompat.createWithBitmap(bmp))
                    }
                } catch (_: Throwable) {}
            }
            val senderPerson = personBuilder.build()
            val mePerson = Person.Builder().setName("Вы").build()

            val displayMessageText = when {
                messageText == "Голосовое сообщение" -> "🎤 Голосовое сообщение"
                !messageText.isNullOrEmpty() -> messageText
                else -> "Новое сообщение"
            }

            val existingStyle = try {
                nm.activeNotifications
                    ?.firstOrNull { it.id == notificationId }
                    ?.notification
                    ?.let { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(it) }
            } catch (_: Throwable) {
                null
            }

            val messagingStyle = NotificationCompat.MessagingStyle(mePerson)
                .setConversationTitle(displaySenderName)

            val prevMessages = existingStyle?.messages
            if (prevMessages != null && prevMessages.isNotEmpty()) {
                val startIndex = (prevMessages.size - 5).coerceAtLeast(0)
                for (i in startIndex until prevMessages.size) {
                    messagingStyle.addMessage(prevMessages[i])
                }
            }
            messagingStyle.addMessage(
                displayMessageText,
                System.currentTimeMillis(),
                senderPerson
            )

            // 1. Прямой ответ (Direct Reply) с быстрыми ответами для часов (Wear OS)
            val quickReplyChoices = arrayOf<CharSequence>(
                "ОК",
                "Да",
                "Нет",
                "Скоро буду",
                "Позже",
                "Спасибо"
            )
            val remoteInput = RemoteInput.Builder(NotificationActionReceiver.KEY_TEXT_REPLY)
                .setLabel("Ответить...")
                .setChoices(quickReplyChoices)
                .build()

            val replyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_REPLY
                putExtra("EXTRA_CHAT_NAME", senderName)
                if (!deviceAddress.isNullOrEmpty()) {
                    putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress)
                }
                putExtra("EXTRA_NOTIFICATION_ID", notificationId)
            }

            val replyPendingIntent = PendingIntent.getBroadcast(
                context,
                notificationId + 1,
                replyIntent,
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val replyAction = NotificationCompat.Action.Builder(
                R.drawable.ic_undo,
                "Ответить",
                replyPendingIntent
            ).addRemoteInput(remoteInput).build()

            // 2. Отметить как прочитанное
            val markReadIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_MARK_READ
                putExtra("EXTRA_CHAT_NAME", senderName)
                if (!deviceAddress.isNullOrEmpty()) {
                    putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress)
                }
                putExtra("EXTRA_NOTIFICATION_ID", notificationId)
            }

            val markReadPendingIntent = PendingIntent.getBroadcast(
                context,
                notificationId + 2,
                markReadIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val markReadAction = NotificationCompat.Action.Builder(
                R.drawable.ic_done_all,
                "Прочитано",
                markReadPendingIntent
            ).build()

            val builder = NotificationCompat.Builder(context, targetChannelId)
                .setSmallIcon(R.drawable.ic_prime_statusbar)
                .setStyle(messagingStyle)
                .setPriority(if (isChatMuted) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setContentIntent(pendingIntent)
                .addAction(replyAction)
                .addAction(markReadAction)
                .setAutoCancel(true)
                .setSilent(isChatMuted)

            if (isChatMuted) {
                builder.setDefaults(0)
                    .setSound(null)
                    .setVibrate(null)
            } else {
                builder.setDefaults(NotificationCompat.DEFAULT_ALL)
            }

            // Показываем BigPictureStyle только если текущее сообщение само содержит mediaPath
            if (!mediaPath.isNullOrEmpty() && File(mediaPath).exists()) {
                try {
                    val mediaBmp = decodeSampledBitmap(mediaPath, 1024)
                    if (mediaBmp != null) {
                        val hasPreviousUnread = prevMessages != null && prevMessages.isNotEmpty()
                        if (!hasPreviousUnread) {
                            val bigPictureStyle = NotificationCompat.BigPictureStyle()
                                .bigPicture(mediaBmp)
                                .bigLargeIcon(null as android.graphics.Bitmap?)
                                .setBigContentTitle(displaySenderName)
                                .setSummaryText(displayMessageText)
                            builder.setStyle(bigPictureStyle)
                        }
                        val iconBmp = decodeSampledBitmap(mediaPath, 256) ?: mediaBmp
                        builder.setLargeIcon(iconBmp)
                    }
                } catch (_: Throwable) {}
            } else if (avatarFile != null && avatarFile.exists()) {
                try {
                    val bmp = decodeSampledBitmap(avatarFile.absolutePath, 256)
                    if (bmp != null) {
                        builder.setLargeIcon(bmp)
                    }
                } catch (_: Throwable) {}
            }

            nm.notify(notificationId, builder.build())
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to post message notification", e)
        }
    }

    @JvmStatic
    @JvmOverloads
    fun cancelNotificationForUser(context: Context?, senderName: String?, deviceAddress: String? = null) {
        if (context == null) return
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val keysToCancel = mutableSetOf<String>()
            if (!deviceAddress.isNullOrEmpty()) {
                keysToCancel.add(deviceAddress)
                keysToCancel.add(deviceAddress.uppercase(Locale.US))
            }
            if (!senderName.isNullOrEmpty()) keysToCancel.add(senderName)

            for (key in keysToCancel) {
                val notificationId = 10000 + Math.abs(key.hashCode() % 80000)
                nm.cancel(notificationId)
                val rawId = Math.abs(key.hashCode())
                nm.cancel(rawId)
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to cancel notification for user", e)
        }
    }

    private fun getAvatarFileFor(context: Context, senderName: String?, deviceAddress: String?): File? {
        val filesDir = context.filesDir ?: return null
        val candidates = arrayOf(
            if (deviceAddress != null) File(filesDir, "rec_avatar_${deviceAddress}.jpg") else null,
            if (deviceAddress != null) File(filesDir, "rec_avatar_${deviceAddress}.gif") else null,
            if (senderName != null) File(filesDir, "rec_avatar_${senderName}.jpg") else null,
            if (senderName != null) File(filesDir, "rec_avatar_${senderName}.gif") else null
        )
        for (f in candidates) {
            if (f != null && f.exists() && f.length() > 0) return f
        }
        return null
    }

    // =========================================================================
    //                    МУЗЫКАЛЬНЫЙ ПЛЕЕР (MEDIA NOTIFICATION)
    // =========================================================================

    private const val MUSIC_NOTIFICATION_ID = 2001
    private const val MUSIC_CHANNEL_ID = "prime_music_playback_channel"

    @JvmStatic
    fun createMediaNotification(context: Context, track: TrackItem, isPlaying: Boolean, sessionToken: MediaSessionCompat.Token?): android.app.Notification {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                MUSIC_CHANNEL_ID,
                "Воспроизведение музыки",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Уведомление плеера Prime Messenger"
                setSound(null, null)
                enableVibration(false)
            }
            notificationManager?.createNotificationChannel(channel)
        }

        val sourceChat = PrimeMusicManager.activeSourceChat
        val openIntent = Intent(context, ChatListActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (sourceChat != null) {
                if (sourceChat.isNotes) {
                    putExtra("EXTRA_CHAT_NAME", "Заметки")
                    putExtra("EXTRA_DEVICE_ADDRESS", "notes_chat_item")
                } else {
                    if (sourceChat.chatName.isNotEmpty()) putExtra("EXTRA_CHAT_NAME", sourceChat.chatName)
                    if (sourceChat.deviceAddress.isNotEmpty()) putExtra("EXTRA_DEVICE_ADDRESS", sourceChat.deviceAddress)
                }
                if (!sourceChat.messageId.isNullOrEmpty()) {
                    putExtra("EXTRA_TARGET_MESSAGE_ID", sourceChat.messageId)
                }
            }
        }
        val pendingOpenIntent = PendingIntent.getActivity(
            context,
            2001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIntent = PendingIntent.getBroadcast(
            context, 1, Intent("ACTION_PLAY_PAUSE").setPackage(context.packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val prevIntent = PendingIntent.getBroadcast(
            context, 2, Intent("ACTION_PREV").setPackage(context.packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nextIntent = PendingIntent.getBroadcast(
            context, 3, Intent("ACTION_NEXT").setPackage(context.packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val mediaStyle = androidx.media.app.NotificationCompat.MediaStyle().setShowActionsInCompactView(0, 1, 2)
        if (sessionToken != null) {
            mediaStyle.setMediaSession(sessionToken)
        }

        val builder = NotificationCompat.Builder(context, MUSIC_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_music)
            .setContentTitle(track.title)
            .setContentText(track.artist)
            .setSubText(track.durationStr)
            .setOngoing(isPlaying)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(pendingOpenIntent)
            .addAction(R.drawable.ic_skip_previous, "Previous", prevIntent)
            .addAction(if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play, "Play/Pause", playPauseIntent)
            .addAction(R.drawable.ic_skip_next, "Next", nextIntent)
            .setStyle(mediaStyle)

        if (!track.coverPath.isNullOrEmpty()) {
            try {
                val bitmap = decodeSampledBitmap(track.coverPath, 256)
                if (bitmap != null) {
                    builder.setLargeIcon(bitmap)
                }
            } catch (_: Exception) {}
        }

        return builder.build()
    }

    private const val UPLOAD_CHANNEL_ID = "prime_upload_progress_channel"

    fun showSendingProgressNotification(
        context: Context,
        chatName: String?,
        deviceAddress: String?,
        progress: Int,
        messageType: String? = null
    ) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            if (progress < 0 || progress >= 100) {
                nm.cancel(PrimeBluetoothService.PROGRESS_NOTIFICATION_ID)
                return
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    UPLOAD_CHANNEL_ID,
                    "Прогресс отправки файлов",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Уведомление о передаче файлов и сообщений"
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }

            val cancelIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_CANCEL_UPLOAD
                if (!chatName.isNullOrEmpty()) putExtra("EXTRA_CHAT_NAME", chatName)
                if (!deviceAddress.isNullOrEmpty()) putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress)
                putExtra("EXTRA_NOTIFICATION_ID", PrimeBluetoothService.PROGRESS_NOTIFICATION_ID)
            }

            val cancelPendingIntent = PendingIntent.getBroadcast(
                context,
                1002,
                cancelIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val displayPeerName = if (!chatName.isNullOrEmpty()) chatName else "Собеседнику"
            val titleText = when (messageType?.lowercase(Locale.ROOT)) {
                "видеокружок", "video_note" -> "Отправка видеосообщения..."
                "фотография", "photo", "image" -> "Отправка фотографии..."
                "видео", "video" -> "Отправка видео..."
                else -> "Отправка файла..."
            }

            val builder = NotificationCompat.Builder(context, UPLOAD_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_upload)
                .setContentTitle(titleText)
                .setContentText("$progress% ($displayPeerName)")
                .setProgress(100, progress, false)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setDefaults(0)
                .setSound(null)
                .setVibrate(null)
                .addAction(R.drawable.ic_cancel, "Отменить", cancelPendingIntent)

            nm.notify(PrimeBluetoothService.PROGRESS_NOTIFICATION_ID, builder.build())
        } catch (e: Throwable) {
            Log.e("PrimeNotification", "Failed to show sending progress notification", e)
        }
    }

    fun cancelSendingProgressNotification(context: Context) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(PrimeBluetoothService.PROGRESS_NOTIFICATION_ID)
        } catch (_: Throwable) {}
    }
}
