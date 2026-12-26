package com.messenger.prime

import android.Manifest
import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import eightbitlab.com.blurview.BlurView
import java.util.Locale
import java.util.concurrent.Executors

class PhotoPickerBottomSheet(
    private val activity: Activity,
    private val title: String = "Выбор фото",
    private val allowGif: Boolean = true,
    private val allowVideo: Boolean = false,
    private val showPresets: Boolean = false,
    private val onMediaSelected: (uri: Uri, isGif: Boolean) -> Unit,
    private val onOpenSystemPicker: () -> Unit,
    private val onPresetSelected: ((presetUri: Uri) -> Unit)? = null,
    private val onRequestPermission: (() -> Unit)? = null,
    private val onDismissWithoutSelection: (() -> Unit)? = null
) {

    data class PickerMediaItem(
        val uri: Uri,
        val isGif: Boolean,
        val isVideo: Boolean = false,
        val durationMs: Long = 0L,
        val dateAdded: Long = 0L
    )

    private var dialog: BottomSheetDialog? = null
    private var rootView: View? = null
    private var adapter: PickerGridAdapter? = null
    private var madeSelection = false
    private val ioExecutor = Executors.newSingleThreadExecutor()

    companion object {
        fun hasGalleryReadAccess(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
            } else {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            }
        }

        fun isPartialAccessOnly(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
            val fullGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
            val partialGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
            return !fullGranted && partialGranted
        }

        fun getRequiredImagePermissions(): Array<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
            } else {
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }

        fun getRequiredMediaPermissions(includeVideo: Boolean): Array<String> {
            if (!includeVideo) return getRequiredImagePermissions()
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                arrayOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
            } else {
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
    }

    fun show() {
        val view = LayoutInflater.from(activity).inflate(R.layout.bottom_sheet_photo_picker, null, false)
        rootView = view
        madeSelection = false

        val d = BottomSheetDialog(activity, R.style.Theme_Prime_BottomSheetDialog)
        d.dismissWithAnimation = true
        d.setContentView(view)
        (view.parent as? View)?.setBackgroundColor(Color.TRANSPARENT)

        d.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.35f)
        }

        val blurView = view.findViewById<BlurView>(R.id.blurPhotoPicker)
        d.setOnShowListener {
            val bottomSheetView = d.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            if (bottomSheetView != null) {
                bottomSheetView.setBackgroundColor(Color.TRANSPARENT)
                val behavior = BottomSheetBehavior.from(bottomSheetView)
                behavior.state = BottomSheetBehavior.STATE_EXPANDED
                behavior.skipCollapsed = true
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

        val contentLayout = view.findViewById<View>(R.id.layoutPhotoPickerContent)
        val density = activity.resources.displayMetrics.density
        val baseBottomPad = (16 * density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(contentLayout) { v, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val bottomInset = maxOf(sysBars.bottom, cutout.bottom)
            v.updatePadding(bottom = baseBottomPad + bottomInset)
            insets
        }
        ViewCompat.requestApplyInsets(contentLayout)

        val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
        val accentTint = ColorStateList.valueOf(accentColor)

        view.findViewById<TextView>(R.id.tvPickerTitle)?.text = title

        val btnSystemGallery = view.findViewById<MaterialButton>(R.id.btnPickerSystemGallery)
        btnSystemGallery?.setTextColor(accentColor)
        btnSystemGallery?.iconTint = accentTint
        btnSystemGallery?.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            madeSelection = true
            d.dismiss()
            onOpenSystemPicker()
        }

        val btnEmptySystem = view.findViewById<MaterialButton>(R.id.btnPickerEmptySystem)
        btnEmptySystem?.setTextColor(accentColor)
        btnEmptySystem?.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            madeSelection = true
            d.dismiss()
            onOpenSystemPicker()
        }

        val layoutPresets = view.findViewById<View>(R.id.layoutPresetAvatars)
        if (showPresets) {
            layoutPresets?.visibility = View.VISIBLE
            val presetPairs = listOf(
                R.id.ivPresetAvatar1 to "android.resource://${activity.packageName}/drawable/avatar_1",
                R.id.ivPresetAvatar2 to "android.resource://${activity.packageName}/drawable/avatar_2",
                R.id.ivPresetAvatar3 to "android.resource://${activity.packageName}/drawable/avatar_3",
                R.id.ivPresetAvatar4 to "android.resource://${activity.packageName}/drawable/avatar_4",
                R.id.ivPresetAvatar5 to "android.resource://${activity.packageName}/drawable/avatar_5"
            )
            presetPairs.forEach { (id, uriStr) ->
                view.findViewById<View>(id)?.setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    madeSelection = true
                    val presetUri = Uri.parse(uriStr)
                    d.dismiss()
                    if (onPresetSelected != null) {
                        onPresetSelected.invoke(presetUri)
                    } else {
                        onMediaSelected(presetUri, false)
                    }
                }
            }
        } else {
            layoutPresets?.visibility = View.GONE
        }

        val gridContainer = view.findViewById<View>(R.id.layoutPickerGridContainer)
        val screenHeight = activity.resources.displayMetrics.heightPixels
        val gridHeight = (screenHeight * 0.42f).toInt().coerceIn((240 * density).toInt(), (380 * density).toInt())
        gridContainer?.layoutParams = gridContainer?.layoutParams?.apply { height = gridHeight }

        val rvMedia = view.findViewById<RecyclerView>(R.id.rvPickerMedia)
        val widthDp = activity.resources.configuration.screenWidthDp
        val spanCount = when {
            widthDp >= 720 -> 5
            widthDp >= 480 -> 4
            else -> 3
        }
        rvMedia?.layoutManager = GridLayoutManager(activity, spanCount)
        rvMedia?.setHasFixedSize(true)
        rvMedia?.setItemViewCacheSize(24)
        (rvMedia?.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        val gridAdapter = PickerGridAdapter { item ->
            madeSelection = true
            d.dismiss()
            onMediaSelected(item.uri, item.isGif)
        }
        adapter = gridAdapter
        rvMedia?.adapter = gridAdapter

        d.setOnDismissListener {
            setBlurAutoUpdateSafe(blurView, false)
            ioExecutor.shutdownNow()
            dialog = null
            rootView = null
            if (!madeSelection) {
                onDismissWithoutSelection?.invoke()
            }
        }

        dialog = d
        refreshMedia()
        d.show()
    }

    fun refreshMedia() {
        val view = rootView ?: return
        val hasAccess = hasGalleryReadAccess(activity)
        val partialOnly = isPartialAccessOnly(activity)

        val banner = view.findViewById<View>(R.id.layoutPickerAccessBanner)
        val tvHint = view.findViewById<TextView>(R.id.tvPickerAccessHint)
        val btnGrant = view.findViewById<MaterialButton>(R.id.btnPickerGrantAccess)
        val tvSubtitle = view.findViewById<TextView>(R.id.tvPickerSubtitle)
        val layoutEmpty = view.findViewById<View>(R.id.layoutPickerEmpty)
        val tvEmpty = view.findViewById<TextView>(R.id.tvPickerEmpty)
        val rvMedia = view.findViewById<RecyclerView>(R.id.rvPickerMedia)

        val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
        btnGrant?.setTextColor(accentColor)

        if (!hasAccess) {
            banner?.visibility = if (onRequestPermission != null) View.VISIBLE else View.GONE
            tvHint?.text = "Разрешите доступ для показа недавних фото"
            btnGrant?.text = "Разрешить"
            btnGrant?.setOnClickListener {
                onRequestPermission?.invoke()
            }
            tvSubtitle?.text = "Можно выбрать фото в системной галерее"
            rvMedia?.visibility = View.GONE
            layoutEmpty?.visibility = View.VISIBLE
            tvEmpty?.text = "Нет доступа к ленте фото"
            return
        }

        if (partialOnly && onRequestPermission != null) {
            banner?.visibility = View.VISIBLE
            tvHint?.text = "Показаны только выбранные фото"
            btnGrant?.text = "Выбрать ещё"
            btnGrant?.setOnClickListener {
                onRequestPermission.invoke()
            }
        } else {
            banner?.visibility = View.GONE
        }

        if (ioExecutor.isShutdown) return
        ioExecutor.execute {
            val loaded = queryRecentImages()
            activity.runOnUiThread {
                if (dialog == null || rootView == null) return@runOnUiThread
                adapter?.setItems(loaded)
                if (loaded.isEmpty()) {
                    rvMedia?.visibility = View.GONE
                    layoutEmpty?.visibility = View.VISIBLE
                    tvEmpty?.text = if (allowVideo) "Медиафайлы не найдены" else "Фотографии не найдены"
                    tvSubtitle?.text = "Откройте системную галерею"
                } else {
                    rvMedia?.visibility = View.VISIBLE
                    layoutEmpty?.visibility = View.GONE
                    tvSubtitle?.text = when {
                        allowVideo -> "Недавние фото, видео и GIF • ${loaded.size}"
                        allowGif -> "Недавние фото и GIF • ${loaded.size}"
                        else -> "Недавние фото • ${loaded.size}"
                    }
                }
            }
        }
    }

    private fun queryRecentImages(): List<PickerMediaItem> {
        val result = mutableListOf<PickerMediaItem>()
        val imgUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val imgProjection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED
        )
        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        try {
            activity.contentResolver.query(imgUri, imgProjection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val mimeCol = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
                val nameCol = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
                var count = 0
                while (cursor.moveToNext() && count < 90) {
                    val id = cursor.getLong(idCol)
                    val mime = if (mimeCol != -1) cursor.getString(mimeCol) ?: "" else ""
                    val name = if (nameCol != -1) cursor.getString(nameCol) ?: "" else ""
                    val dateAdded = if (dateCol != -1) cursor.getLong(dateCol) else 0L
                    val isGif = mime.equals("image/gif", ignoreCase = true) ||
                        name.lowercase(Locale.ROOT).endsWith(".gif")
                    if (!allowGif && isGif) continue

                    val itemUri = ContentUris.withAppendedId(imgUri, id)
                    result.add(PickerMediaItem(itemUri, isGif = isGif, isVideo = false, dateAdded = dateAdded))
                    count++
                }
            }
        } catch (_: Exception) {}

        if (allowVideo) {
            val vidUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            val vidProjection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.DATE_ADDED
            )
            try {
                activity.contentResolver.query(vidUri, vidProjection, null, null, sortOrder)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                    val dateCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                    var count = 0
                    while (cursor.moveToNext() && count < 60) {
                        val id = cursor.getLong(idCol)
                        val durMs = if (durCol != -1) cursor.getLong(durCol) else 0L
                        val dateAdded = if (dateCol != -1) cursor.getLong(dateCol) else 0L
                        val itemUri = ContentUris.withAppendedId(vidUri, id)
                        result.add(PickerMediaItem(itemUri, isGif = false, isVideo = true, durationMs = durMs, dateAdded = dateAdded))
                        count++
                    }
                }
            } catch (_: Exception) {}
            result.sortByDescending { it.dateAdded }
            if (result.size > 110) {
                return result.subList(0, 110)
            }
        }
        return result
    }

    fun dismiss() {
        dialog?.dismiss()
    }

    private class PickerGridAdapter(
        private val onClick: (PickerMediaItem) -> Unit
    ) : RecyclerView.Adapter<PickerGridAdapter.ViewHolder>() {

        private var items: List<PickerMediaItem> = emptyList()

        init {
            setHasStableIds(true)
        }

        fun setItems(newItems: List<PickerMediaItem>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun getItemId(position: Int): Long {
            if (position !in items.indices) return RecyclerView.NO_ID
            val key = items[position].uri.toString()
            var h = -0x340d631b7bdddcdbL
            for (i in key.indices) {
                h = h xor key[i].code.toLong()
                h *= 0x100000001b3L
            }
            return if (h == RecyclerView.NO_ID) 1L else h
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_photo_picker_media, parent, false)
            return ViewHolder(v)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.tvGifBadge.visibility = if (item.isGif) View.VISIBLE else View.GONE
            if (item.isVideo) {
                val totalSec = (item.durationMs / 1000L).coerceAtLeast(0L)
                val mins = totalSec / 60L
                val secs = totalSec % 60L
                holder.tvVideoBadge.text = String.format(Locale.US, "%d:%02d", mins, secs)
                holder.tvVideoBadge.visibility = View.VISIBLE
            } else {
                holder.tvVideoBadge.visibility = View.GONE
            }
            val prevUri = holder.ivThumb.getTag(R.id.tag_media_path_key)
            if (prevUri != item.uri || holder.ivThumb.drawable == null) {
                holder.ivThumb.setTag(R.id.tag_media_path_key, item.uri)
                Glide.with(holder.ivThumb.context)
                    .load(item.uri)
                    .override(240, 240)
                    .centerCrop()
                    .dontAnimate()
                    .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                    .into(holder.ivThumb)
            }
            holder.itemView.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick(item)
            }
        }

        override fun getItemCount(): Int = items.size

        class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val ivThumb: ImageView = itemView.findViewById(R.id.ivPickerThumb)
            val tvGifBadge: TextView = itemView.findViewById(R.id.tvPickerGifBadge)
            val tvVideoBadge: TextView = itemView.findViewById(R.id.tvPickerVideoBadge)
        }
    }
}
