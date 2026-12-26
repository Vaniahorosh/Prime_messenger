package com.messenger.prime

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.TextWatcher
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.imageview.ShapeableImageView
import eightbitlab.com.blurview.BlurView
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ForwardMessageBottomSheet(
    private val activity: Activity,
    private val messagesToForward: List<ChatMessage>,
    private val previewTitleOverride: String? = null,
    private val previewDetailOverride: String? = null,
    private val currentChatName: String? = null,
    private val currentDeviceAddress: String? = null,
    private val onTargetsConfirmed: (List<ForwardTarget>) -> Unit
) {

    data class ForwardTarget(
        val storageKey: String,
        val displayName: String,
        val rawName: String,
        val avatarUri: String?,
        val isOnline: Boolean,
        val isNotes: Boolean,
        val isDesktop: Boolean,
        val isCurrentChat: Boolean,
        val subtitle: String
    )

    companion object {
        @JvmStatic
        @JvmOverloads
        fun showForMessages(
            activity: Activity,
            messages: List<ChatMessage>,
            currentChatName: String? = null,
            currentDeviceAddress: String? = null,
            previewTitleOverride: String? = null,
            previewDetailOverride: String? = null,
            onTargetsConfirmed: (List<ForwardTarget>) -> Unit
        ) {
            if (activity.isFinishing || activity.isDestroyed || messages.isEmpty()) return
            ForwardMessageBottomSheet(
                activity = activity,
                messagesToForward = messages,
                previewTitleOverride = previewTitleOverride,
                previewDetailOverride = previewDetailOverride,
                currentChatName = currentChatName,
                currentDeviceAddress = currentDeviceAddress,
                onTargetsConfirmed = onTargetsConfirmed
            ).show()
        }

        fun buildTargetsList(
            context: Context,
            currentChatName: String? = null,
            currentDeviceAddress: String? = null
        ): List<ForwardTarget> {
            val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val targets = mutableListOf<ForwardTarget>()
            val seenKeys = HashSet<String>()

            val isCurrentNotes = currentChatName.equals("Заметки", ignoreCase = true) ||
                currentChatName.equals("notes_chat_item", ignoreCase = true) ||
                currentDeviceAddress.equals("notes_chat_item", ignoreCase = true)

            fun matchesCurrent(id: String, name: String): Boolean {
                if (isCurrentNotes) return false
                if (!currentDeviceAddress.isNullOrBlank() &&
                    (currentDeviceAddress.equals(id, ignoreCase = true) || currentDeviceAddress.equals(name, ignoreCase = true))) {
                    return true
                }
                if (!currentChatName.isNullOrBlank() &&
                    (currentChatName.equals(id, ignoreCase = true) || currentChatName.equals(name, ignoreCase = true))) {
                    return true
                }
                return false
            }

            // 1. Add "Заметки" (Saved Messages) if enabled
            val notesEnabled = sp.getBoolean("notes_chat_enabled", true)
            if (notesEnabled) {
                seenKeys.add("заметки")
                seenKeys.add("notes_chat_item")
                targets.add(
                    ForwardTarget(
                        storageKey = "Заметки",
                        displayName = "Заметки",
                        rawName = "Заметки",
                        avatarUri = null,
                        isOnline = false,
                        isNotes = true,
                        isDesktop = false,
                        isCurrentChat = isCurrentNotes,
                        subtitle = if (isCurrentNotes) "Личное пространство • Текущий чат" else "Личное пространство"
                    )
                )
            }

            // 2. Load persisted chats
            try {
                val jsonChats = ChatHistoryManager.getPersistedChatsJson(context)
                val chatArray = JSONArray(jsonChats)
                for (i in 0 until chatArray.length()) {
                    val obj = chatArray.getJSONObject(i)
                    val id = obj.optString("id", "").trim()
                    val name = obj.optString("name", "").trim()
                    if (id == "ai_prime_chat" || name.equals("Prime AI", ignoreCase = true) || name.equals("AI Prime Chat", ignoreCase = true)) {
                        continue
                    }
                    if (id == "notes_chat_item" || name.equals("Заметки", ignoreCase = true)) {
                        continue
                    }
                    val key = id.ifBlank { name }
                    if (key.isBlank()) continue
                    val canonicalKey = ChatHistoryManager.getStorageKey(context, key).ifBlank { key }
                    if (!seenKeys.add(key.lowercase(Locale.US)) || !seenKeys.add(canonicalKey.lowercase(Locale.US))) {
                        continue
                    }

                    val resolvedName = AvatarManager.getContactDisplayName(context, id.ifBlank { null }, id.ifBlank { null }, name.ifBlank { id })
                    val cleanName = if (BluetoothAdapter.checkBluetoothAddress(resolvedName)) {
                        ChatHistoryManager.getDisplayNameForAddress(context, id)
                    } else {
                        resolvedName
                    }

                    val isConnected = BluetoothConnectionManager.getInstance().isConnected(key) ||
                        BluetoothSocketHolder.isConnectedWith(id.ifBlank { null }, cleanName)
                    val isDesktop = AvatarManager.isDesktopContact(context, id.ifBlank { null }, cleanName)
                    val avatarUri = obj.optString("avatarUri", "").ifBlank { null }
                        ?: AvatarManager.getContactAvatarUriOrFile(context, id.ifBlank { null }, cleanName, id.ifBlank { null })
                    val isCurr = matchesCurrent(id, name) || matchesCurrent(canonicalKey, cleanName)

                    val subtitle = buildStatusSubtitle(context, key, cleanName, isConnected, isCurr)

                    targets.add(
                        ForwardTarget(
                            storageKey = key,
                            displayName = cleanName,
                            rawName = name.ifBlank { cleanName },
                            avatarUri = avatarUri,
                            isOnline = isConnected,
                            isNotes = false,
                            isDesktop = isDesktop,
                            isCurrentChat = isCurr,
                            subtitle = subtitle
                        )
                    )
                }
            } catch (_: Exception) {}

            // 3. Ensure current chat is included if not already in persisted_chats
            if (!isCurrentNotes) {
                val currKey = currentDeviceAddress?.ifBlank { null } ?: currentChatName?.ifBlank { null }
                if (!currKey.isNullOrBlank()) {
                    val canonicalCurr = ChatHistoryManager.getStorageKey(context, currKey).ifBlank { currKey }
                    if (seenKeys.add(currKey.lowercase(Locale.US)) && seenKeys.add(canonicalCurr.lowercase(Locale.US))) {
                        val display = AvatarManager.getContactDisplayName(
                            context,
                            currentDeviceAddress,
                            currentDeviceAddress,
                            currentChatName ?: currKey
                        )
                        val isConnected = BluetoothConnectionManager.getInstance().isConnected(currKey) ||
                            BluetoothSocketHolder.isConnectedWith(currentDeviceAddress, display)
                        val isDesktop = AvatarManager.isDesktopContact(context, currentDeviceAddress, display)
                        val avatarUri = AvatarManager.getContactAvatarUriOrFile(context, display, display, currentDeviceAddress)
                        targets.add(
                            ForwardTarget(
                                storageKey = currKey,
                                displayName = display,
                                rawName = currentChatName ?: display,
                                avatarUri = avatarUri,
                                isOnline = isConnected,
                                isNotes = false,
                                isDesktop = isDesktop,
                                isCurrentChat = true,
                                subtitle = buildStatusSubtitle(context, currKey, display, isConnected, true)
                            )
                        )
                    }
                }
            }

            // Sort: Current chat & Notes near top, then online chats, preserving recency order otherwise
            return targets.sortedWith(
                compareByDescending<ForwardTarget> { it.isNotes }
                    .thenByDescending { it.isCurrentChat }
                    .thenByDescending { it.isOnline }
            )
        }

        private fun buildStatusSubtitle(
            context: Context,
            key: String,
            name: String,
            isOnline: Boolean,
            isCurrent: Boolean
        ): String {
            if (isOnline) {
                return if (isCurrent) "В сети • Текущий чат" else "В сети"
            }
            val sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val lastSeen1 = sp.getLong("last_seen_$key", 0L)
            val lastSeen2 = sp.getLong("last_seen_$name", 0L)
            val lastSeen = maxOf(lastSeen1, lastSeen2)
            val base = if (lastSeen > 0L) {
                val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(lastSeen))
                "был(а) в $time"
            } else {
                "не в сети"
            }
            return if (isCurrent) "$base • Текущий чат" else base
        }
    }

    private var dialog: BottomSheetDialog? = null
    private var adapter: ForwardTargetsAdapter? = null
    private val allTargets = buildTargetsList(activity, currentChatName, currentDeviceAddress)
    private val selectedKeys = LinkedHashSet<String>()

    fun show() {
        if (allTargets.isEmpty()) {
            PrimeNotification.show(activity, "Нет доступных чатов для пересылки")
            return
        }

        val view = LayoutInflater.from(activity).inflate(R.layout.bottom_sheet_forward_message, null, false)
        val d = BottomSheetDialog(activity, R.style.Theme_Prime_BottomSheetDialog)
        d.dismissWithAnimation = true
        d.setContentView(view)
        (view.parent as? View)?.setBackgroundColor(Color.TRANSPARENT)

        d.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.35f)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        val blurView = view.findViewById<BlurView>(R.id.blurForwardSheet)
        d.setOnShowListener {
            val bottomSheetView = d.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            if (bottomSheetView != null) {
                bottomSheetView.setBackgroundColor(Color.TRANSPARENT)
                val behavior = BottomSheetBehavior.from(bottomSheetView)
                behavior.state = BottomSheetBehavior.STATE_EXPANDED
                behavior.skipCollapsed = true
                behavior.isFitToContents = true
            }
            blurView?.post {
                if (d.isShowing) {
                    setBlurAutoUpdateSafe(blurView, true)
                    blurView.invalidate()
                }
            }
        }

        val blurTarget = activity.window.decorView.findViewById<ViewGroup>(android.R.id.content)
            ?: (activity.window.decorView as ViewGroup)
        val overlayColor = getDefaultBlurOverlayColor(activity)
        blurView?.setupBlur(blurTarget, 20f, overlayColor, activity.window.decorView.background)
        setBlurAutoUpdateSafe(blurView, true)

        val contentLayout = view.findViewById<View>(R.id.layoutForwardContent)
        val density = activity.resources.displayMetrics.density
        val baseBottomPad = (16 * density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(contentLayout) { v, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val bottomInset = maxOf(sysBars.bottom, ime.bottom, cutout.bottom)
            v.updatePadding(bottom = baseBottomPad + bottomInset)
            insets
        }
        ViewCompat.requestApplyInsets(contentLayout)

        val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
        val onAccentColor = ColorAccentManager.getOnAccentColor(accentColor)

        val flHeaderBadge = view.findViewById<FrameLayout>(R.id.flForwardHeaderBadge)
        val ivHeaderIcon = view.findViewById<ImageView>(R.id.ivForwardHeaderIcon)
        val tvTitle = view.findViewById<TextView>(R.id.tvForwardTitle)
        val tvSubtitle = view.findViewById<TextView>(R.id.tvForwardSubtitle)
        val btnClose = view.findViewById<ImageButton>(R.id.btnForwardClose)
        val btnConfirm = view.findViewById<MaterialButton>(R.id.btnForwardConfirm)

        flHeaderBadge.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ColorUtils.setAlphaComponent(accentColor, 34))
        }
        ivHeaderIcon.imageTintList = ColorStateList.valueOf(accentColor)

        tvTitle.text = if (messagesToForward.size == 1) "Переслать" else "Переслать (${messagesToForward.size})"
        tvSubtitle.text = "Выберите получателей"

        btnClose.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            d.dismiss()
        }

        bindPreviewCard(view, accentColor)

        val rvTargets = view.findViewById<RecyclerView>(R.id.rvForwardTargets)
        val tvEmpty = view.findViewById<TextView>(R.id.tvForwardEmpty)
        val etSearch = view.findViewById<EditText>(R.id.etForwardSearch)
        val btnClearSearch = view.findViewById<ImageButton>(R.id.btnForwardSearchClear)

        fun updateConfirmButton(animatePulse: Boolean = false) {
            val count = selectedKeys.size
            if (count == 0) {
                btnConfirm.isEnabled = false
                btnConfirm.text = "Выберите чат"
                btnConfirm.alpha = 0.55f
                btnConfirm.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(activity, R.color.prime_search_bg))
                val secColor = ContextCompat.getColor(activity, R.color.prime_text_secondary)
                btnConfirm.setTextColor(secColor)
                btnConfirm.iconTint = ColorStateList.valueOf(secColor)
            } else {
                btnConfirm.isEnabled = true
                btnConfirm.alpha = 1f
                btnConfirm.backgroundTintList = ColorStateList.valueOf(accentColor)
                btnConfirm.setTextColor(onAccentColor)
                btnConfirm.iconTint = ColorStateList.valueOf(onAccentColor)
                btnConfirm.text = if (count == 1) {
                    val target = allTargets.firstOrNull { selectedKeys.contains(it.storageKey) }
                    if (target != null) "Отправить в «${target.displayName}»" else "Переслать (1)"
                } else {
                    "Переслать в $count чата"
                }
                if (animatePulse && !PrimeTransitions.areAnimationsDisabled(activity)) {
                    btnConfirm.animate().cancel()
                    btnConfirm.scaleX = 0.97f
                    btnConfirm.scaleY = 0.97f
                    btnConfirm.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(180L)
                        .setInterpolator(FastOutSlowInInterpolator())
                        .start()
                }
            }
        }

        val targetsAdapter = ForwardTargetsAdapter(
            accentColor = accentColor,
            onAccentColor = onAccentColor,
            selectedKeys = selectedKeys,
            onToggle = { target ->
                val wasSelected = selectedKeys.contains(target.storageKey)
                if (wasSelected) {
                    selectedKeys.remove(target.storageKey)
                } else {
                    selectedKeys.add(target.storageKey)
                }
                updateConfirmButton(animatePulse = !wasSelected)
            }
        )
        adapter = targetsAdapter
        targetsAdapter.submitList(allTargets)

        rvTargets.layoutManager = LinearLayoutManager(activity)
        rvTargets.adapter = targetsAdapter

        updateConfirmButton(false)

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString()?.trim().orEmpty()
                btnClearSearch.visibility = if (q.isEmpty()) View.GONE else View.VISIBLE
                val filtered = if (q.isEmpty()) {
                    allTargets
                } else {
                    allTargets.filter {
                        it.displayName.contains(q, ignoreCase = true) ||
                            it.rawName.contains(q, ignoreCase = true) ||
                            it.subtitle.contains(q, ignoreCase = true)
                    }
                }
                targetsAdapter.submitList(filtered)
                if (filtered.isEmpty()) {
                    tvEmpty.visibility = View.VISIBLE
                    rvTargets.visibility = View.GONE
                } else {
                    tvEmpty.visibility = View.GONE
                    rvTargets.visibility = View.VISIBLE
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnClearSearch.setOnClickListener {
            etSearch.setText("")
        }

        btnConfirm.setOnClickListener {
            if (selectedKeys.isEmpty()) return@setOnClickListener
            val haptic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            it.performHapticFeedback(haptic)
            val chosenTargets = allTargets.filter { target -> selectedKeys.contains(target.storageKey) }
            d.dismiss()
            onTargetsConfirmed(chosenTargets)
        }

        d.setOnDismissListener {
            for (i in 0 until rvTargets.childCount) {
                rvTargets.getChildAt(i)
                    ?.findViewById<AvatarFrameLayout>(R.id.avatarFrameForward)
                    ?.let { AvatarFrameHelper.stopFrameRotation(it) }
            }
            setBlurAutoUpdateSafe(blurView, false)
            dialog = null
            adapter = null
        }

        dialog = d
        d.show()
    }

    private fun bindPreviewCard(root: View, accentColor: Int) {
        val ivThumb = root.findViewById<ShapeableImageView>(R.id.ivForwardPreviewThumb)
        val flIconBox = root.findViewById<FrameLayout>(R.id.flForwardPreviewIconBox)
        val ivIcon = root.findViewById<ImageView>(R.id.ivForwardPreviewIcon)
        val tvTitle = root.findViewById<TextView>(R.id.tvForwardPreviewTitle)
        val tvDetail = root.findViewById<TextView>(R.id.tvForwardPreviewDetail)

        val first = messagesToForward.first()
        val count = messagesToForward.size

        val firstPath = first.imagePath ?: ""
        val firstMediaPath = if (firstPath.startsWith("MULTI:")) {
            first.getMediaItems().firstOrNull()?.path
        } else {
            firstPath.ifBlank { null }
        }
        val pathLower = (firstMediaPath ?: first.fileName ?: "").lowercase(Locale.US)
        val isVisual = firstMediaPath != null && (
            first.messageType == ChatMessage.MessageType.IMAGE ||
                first.messageType == ChatMessage.MessageType.VIDEO ||
                pathLower.endsWith(".jpg") || pathLower.endsWith(".jpeg") || pathLower.endsWith(".png") ||
                pathLower.endsWith(".webp") || pathLower.endsWith(".gif") ||
                pathLower.endsWith(".mp4") || pathLower.endsWith(".mkv") || pathLower.endsWith(".mov")
            )

        if (isVisual && firstMediaPath != null) {
            val (_, file) = parseAvatarModelAndFile(firstMediaPath)
            val model: Any = file?.takeIf { it.exists() } ?: firstMediaPath
            ivThumb.visibility = View.VISIBLE
            flIconBox.visibility = View.GONE
            try {
                Glide.with(root.context)
                    .load(model)
                    .centerCrop()
                    .placeholder(R.drawable.ic_photo)
                    .error(R.drawable.ic_photo)
                    .into(ivThumb)
            } catch (_: Exception) {
                ivThumb.setImageResource(R.drawable.ic_photo)
            }
        } else {
            ivThumb.visibility = View.GONE
            flIconBox.visibility = View.VISIBLE
            flIconBox.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 12f * activity.resources.displayMetrics.density
                setColor(ColorUtils.setAlphaComponent(accentColor, 26))
            }
            val iconRes = when {
                first.messageType == ChatMessage.MessageType.MUSIC || pathLower.endsWith(".mp3") || pathLower.endsWith(".m4a") || pathLower.endsWith(".flac") -> R.drawable.ic_music
                first.messageType == ChatMessage.MessageType.FILE || first.fileName != null -> R.drawable.ic_file
                first.messageType == ChatMessage.MessageType.VIDEO -> R.drawable.ic_video
                pathLower.endsWith(".gif") -> R.drawable.ic_gif
                else -> R.drawable.ic_forward
            }
            ivIcon.setImageResource(iconRes)
            ivIcon.imageTintList = ColorStateList.valueOf(accentColor)
        }

        val computedTitle = previewTitleOverride?.takeIf { it.isNotBlank() } ?: run {
            if (count == 1) {
                val titleFromTrack = first.trackTitle?.takeIf { it.isNotBlank() }
                val titleFromFile = first.fileName?.takeIf { it.isNotBlank() }
                val summary = ChatMessage.getSummaryDescription(first).ifBlank { "Сообщение" }
                titleFromTrack ?: titleFromFile ?: summary
            } else {
                val allMedia = messagesToForward.all {
                    it.messageType == ChatMessage.MessageType.IMAGE || it.messageType == ChatMessage.MessageType.VIDEO
                }
                val allFiles = messagesToForward.all { it.messageType == ChatMessage.MessageType.FILE }
                val allMusic = messagesToForward.all { it.messageType == ChatMessage.MessageType.MUSIC }
                when {
                    allMedia -> "Выбрано медиа: $count"
                    allFiles -> "Выбрано файлов: $count"
                    allMusic -> "Выбрано аудио: $count"
                    else -> "Выбрано сообщений: $count"
                }
            }
        }

        val computedDetail = previewDetailOverride?.takeIf { it.isNotBlank() } ?: run {
            val sender = first.senderLogin?.takeIf { it.isNotBlank() }
            if (sender != null && count == 1) {
                "От: $sender"
            } else if (count > 1) {
                "Будет отправлено по отдельности ($count)"
            } else {
                "Готово к пересылке"
            }
        }

        tvTitle.text = computedTitle
        tvDetail.text = computedDetail
    }

    private class ForwardTargetsAdapter(
        private val accentColor: Int,
        private val onAccentColor: Int,
        private val selectedKeys: Set<String>,
        private val onToggle: (ForwardTarget) -> Unit
    ) : RecyclerView.Adapter<ForwardTargetsAdapter.ViewHolder>() {

        private var items: List<ForwardTarget> = emptyList()

        fun submitList(newItems: List<ForwardTarget>) {
            items = newItems
            notifyDataSetChanged()
        }

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val card: MaterialCardView = view.findViewById(R.id.cardForwardTarget)
            val avatarFrame: AvatarFrameLayout? = view.findViewById(R.id.avatarFrameForward)
            val ivAvatar: ShapeableImageView = view.findViewById(R.id.ivForwardAvatar)
            val flNotesAvatar: FrameLayout = view.findViewById(R.id.flForwardNotesAvatar)
            val ivNotesIcon: ImageView = view.findViewById(R.id.ivForwardNotesIcon)
            val viewOnlineDot: View = view.findViewById(R.id.viewForwardOnlineDot)
            val tvName: TextView = view.findViewById(R.id.tvForwardTargetName)
            val tvSubtitle: TextView = view.findViewById(R.id.tvForwardTargetSubtitle)
            val flCheck: FrameLayout = view.findViewById(R.id.flForwardCheck)
            val ivCheckIcon: ImageView = view.findViewById(R.id.ivForwardCheckIcon)
        }

        override fun onViewDetachedFromWindow(holder: ViewHolder) {
            super.onViewDetachedFromWindow(holder)
            holder.avatarFrame?.let { AvatarFrameHelper.stopFrameRotation(it) }
        }

        override fun onViewRecycled(holder: ViewHolder) {
            super.onViewRecycled(holder)
            holder.avatarFrame?.let { AvatarFrameHelper.stopFrameRotation(it) }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_forward_target, parent, false)
            return ViewHolder(v)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            onBindViewHolder(holder, position, mutableListOf())
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int, payloads: MutableList<Any>) {
            val target = items[position]
            val context = holder.itemView.context
            val isSelected = selectedKeys.contains(target.storageKey)

            if (payloads.contains("SELECTION_ONLY")) {
                applySelectionVisual(holder, isSelected, animate = true)
                return
            }

            if (target.isNotes) {
                holder.avatarFrame?.let {
                    AvatarFrameHelper.applyPeerAvatarFrame(it, context, AvatarFrameHelper.DEFAULT_FRAME_KEY, 1.5f)
                }
                holder.ivAvatar.visibility = View.GONE
                holder.flNotesAvatar.visibility = View.VISIBLE
                holder.flNotesAvatar.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 14f * context.resources.displayMetrics.density
                    setColor(ColorUtils.setAlphaComponent(accentColor, 30))
                }
                holder.ivNotesIcon.imageTintList = ColorStateList.valueOf(accentColor)
                holder.viewOnlineDot.visibility = View.GONE
                holder.tvName.text = target.displayName
            } else {
                holder.flNotesAvatar.visibility = View.GONE
                holder.ivAvatar.visibility = View.VISIBLE
                val peerFrameKey = AccountManager.getPeerAvatarFrame(context, target.rawName, target.storageKey)
                holder.avatarFrame?.let {
                    AvatarFrameHelper.applyPeerAvatarFrame(it, context, peerFrameKey, 1.5f)
                }
                if (peerFrameKey != AvatarFrameHelper.DEFAULT_FRAME_KEY) {
                    val sizePx = (46 * context.resources.displayMetrics.density).toInt()
                    AvatarFrameHelper.loadFullBleedAvatar(context, target.avatarUri, holder.ivAvatar, target.displayName, sizePx)
                } else {
                    loadAvatarIntoView(context, target.avatarUri, holder.ivAvatar, target.displayName)
                }
                holder.viewOnlineDot.visibility = if (target.isOnline) View.VISIBLE else View.GONE
                holder.tvName.text = AvatarManager.formatNameWithDesktopIcon(
                    context,
                    target.displayName,
                    target.isDesktop,
                    accentColor
                )
            }

            holder.tvSubtitle.text = target.subtitle
            holder.tvSubtitle.setTextColor(
                if (target.isOnline) ContextCompat.getColor(context, R.color.prime_success)
                else ContextCompat.getColor(context, R.color.prime_text_secondary)
            )

            applySelectionVisual(holder, isSelected, animate = false)

            holder.card.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onToggle(target)
                notifyItemChanged(holder.bindingAdapterPosition, "SELECTION_ONLY")
            }
        }

        private fun applySelectionVisual(holder: ViewHolder, isSelected: Boolean, animate: Boolean) {
            val context = holder.itemView.context
            val density = context.resources.displayMetrics.density
            val animationsOff = PrimeTransitions.areAnimationsDisabled(context)

            if (isSelected) {
                holder.card.setCardBackgroundColor(ColorUtils.setAlphaComponent(accentColor, 26))
                holder.card.strokeColor = ColorUtils.setAlphaComponent(accentColor, 160)
                holder.card.strokeWidth = (1.5f * density).toInt()

                holder.flCheck.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(accentColor)
                }
                holder.ivCheckIcon.imageTintList = ColorStateList.valueOf(onAccentColor)
                holder.ivCheckIcon.visibility = View.VISIBLE

                if (animate && !animationsOff) {
                    holder.flCheck.animate().cancel()
                    holder.flCheck.scaleX = 0.72f
                    holder.flCheck.scaleY = 0.72f
                    holder.flCheck.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(200L)
                        .setInterpolator(OvershootInterpolator(1.7f))
                        .start()
                } else {
                    holder.flCheck.scaleX = 1f
                    holder.flCheck.scaleY = 1f
                }
            } else {
                holder.card.setCardBackgroundColor(Color.TRANSPARENT)
                holder.card.strokeColor = Color.TRANSPARENT
                holder.card.strokeWidth = 0

                holder.flCheck.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.TRANSPARENT)
                    setStroke(
                        (1.5f * density).toInt().coerceAtLeast(1),
                        ContextCompat.getColor(context, R.color.prime_divider)
                    )
                }
                holder.ivCheckIcon.visibility = View.GONE
                holder.flCheck.scaleX = 1f
                holder.flCheck.scaleY = 1f
            }
        }
    }
}
