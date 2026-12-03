package com.messenger.prime.emoji

import android.app.Dialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.messenger.prime.ColorAccentManager
import com.messenger.prime.PrimeNotification
import com.messenger.prime.R
import java.io.File

class StickerPackBottomSheet : BottomSheetDialogFragment() {

    private var packId: String? = null
    private var packName: String? = null
    private var fallbackStickerPaths: ArrayList<String>? = null
    private var onStickerSelected: ((path: String, packId: String, packName: String) -> Unit)? = null

    companion object {
        @JvmStatic
        @JvmOverloads
        fun newInstance(
            packId: String?,
            packName: String?,
            fallbackPaths: List<String>? = null,
            onStickerSelected: (path: String, packId: String, packName: String) -> Unit
        ): StickerPackBottomSheet {
            return StickerPackBottomSheet().apply {
                this.packId = packId
                this.packName = packName
                this.fallbackStickerPaths = fallbackPaths?.let { ArrayList(it) }
                this.onStickerSelected = onStickerSelected
            }
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        if (dialog is BottomSheetDialog) {
            dialog.dismissWithAnimation = true
        }
        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setContent {
                val context = LocalContext.current
                val view = LocalView.current
                val isDark = isSystemInDarkTheme()

                val panelBg = if (isDark) Color(0xFF1E293B) else Color(0xFFFFFFFF)
                val textPrimary = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
                val textSecondary = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
                val searchBg = if (isDark) Color(0x33000000) else Color(0x14000000)
                val outlineCol = if (isDark) Color(0x24FFFFFF) else Color(0x1A0F172A)
                val accentColorInt = remember { ColorAccentManager.getCurrentAccentColor(context) }
                val onAccentColorInt = remember(accentColorInt) { ColorAccentManager.getOnAccentColor(accentColorInt) }
                val accentColor = Color(accentColorInt)
                val onAccentColor = Color(onAccentColorInt)

                var refreshTick by remember { mutableIntStateOf(0) }
                var installedTick by remember { mutableIntStateOf(0) }

                DisposableEffect(context, packId) {
                    val receiver = object : BroadcastReceiver() {
                        override fun onReceive(ctx: Context?, intent: Intent?) {
                            val receivedId = intent?.getStringExtra(StickerManager.EXTRA_PACK_ID)
                            if (receivedId == null || packId.isNullOrEmpty() || receivedId == packId) {
                                refreshTick++
                            }
                        }
                    }
                    val filter = IntentFilter(StickerManager.ACTION_STICKER_PACK_RECEIVED)
                    ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                    onDispose {
                        try {
                            context.unregisterReceiver(receiver)
                        } catch (_: Throwable) {}
                    }
                }

                val pack = remember(packId, packName, fallbackStickerPaths, refreshTick, installedTick) {
                    StickerManager.resolvePackForViewer(
                        context = context,
                        packId = packId,
                        packName = packName,
                        fallbackPaths = fallbackStickerPaths
                    )
                }

                val resolvedPackId = pack?.id ?: packId
                val isInstalled = remember(resolvedPackId, refreshTick, installedTick) {
                    StickerManager.isPackInstalledByUser(context, resolvedPackId)
                }

                var previewStickerPath by remember { mutableStateOf<String?>(null) }
                val stickerBounds = remember { mutableMapOf<String, Rect>() }
                var gridOffsetInWindow by remember { mutableStateOf(Offset.Zero) }

                fun performFeedback() {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(panelBg)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(textSecondary.copy(alpha = 0.4f))
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                val coverPath = pack?.coverPath ?: pack?.stickerPaths?.firstOrNull()
                                if (!coverPath.isNullOrEmpty() && File(coverPath).exists()) {
                                    StickerSheetThumbnail(
                                        path = coverPath,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(searchBg)
                                            .padding(4.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                }

                                Column {
                                    Text(
                                        text = pack?.name ?: (packName?.ifBlank { null } ?: "Стикерпак"),
                                        style = TextStyle(
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = textPrimary
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Автор: ${pack?.author ?: "Собеседник"} • ${pack?.stickerPaths?.size ?: 0} стикеров",
                                        style = TextStyle(fontSize = 12.sp, color = textSecondary)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { dismiss() },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(searchBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_close),
                                        contentDescription = "Закрыть",
                                        tint = textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        if (pack != null && pack.stickerPaths.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            if (!isInstalled) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(accentColor)
                                        .clickable {
                                            performFeedback()
                                            if (StickerManager.getReceivedPackById(context, pack.id) == null) {
                                                StickerManager.saveReceivedPack(context, pack)
                                            }
                                            val installed = StickerManager.installReceivedPackToUserPacks(context, pack.id)
                                            if (installed != null) {
                                                installedTick++
                                                PrimeNotification.show(context, "Стикерпак добавлен")
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_add),
                                            contentDescription = null,
                                            tint = onAccentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Добавить стикерпак",
                                            style = TextStyle(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = onAccentColor
                                            )
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(searchBg)
                                        .border(1.dp, outlineCol, RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_done),
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Добавлен в ваши стикеры",
                                            style = TextStyle(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = textSecondary
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        if (pack != null && pack.stickerPaths.isNotEmpty()) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 340.dp)
                                    .onGloballyPositioned { coordinates ->
                                        gridOffsetInWindow = coordinates.positionInWindow()
                                    }
                                    .pointerInput(pack.stickerPaths) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { offset ->
                                                val winPos = offset + gridOffsetInWindow
                                                val hit = stickerBounds.entries.firstOrNull { it.value.contains(winPos) }?.key
                                                if (hit != null) {
                                                    previewStickerPath = hit
                                                    performFeedback()
                                                }
                                            },
                                            onDrag = { change, _ ->
                                                val winPos = change.position + gridOffsetInWindow
                                                val hit = stickerBounds.entries.firstOrNull { it.value.contains(winPos) }?.key
                                                if (hit != null && hit != previewStickerPath) {
                                                    previewStickerPath = hit
                                                    performFeedback()
                                                }
                                            },
                                            onDragEnd = {
                                                previewStickerPath = null
                                            },
                                            onDragCancel = {
                                                previewStickerPath = null
                                            }
                                        )
                                    },
                                contentPadding = PaddingValues(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(pack.stickerPaths, key = { it }) { path ->
                                    Box(
                                        modifier = Modifier
                                            .size(76.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(searchBg)
                                            .onGloballyPositioned { coordinates ->
                                                stickerBounds[path] = coordinates.boundsInWindow()
                                            }
                                            .clickable {
                                                onStickerSelected?.invoke(path, pack.id, pack.name)
                                                dismiss()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        StickerSheetThumbnail(
                                            path = path,
                                            modifier = Modifier.fillMaxSize().padding(4.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Стикерпак загружается или недоступен",
                                    style = TextStyle(fontSize = 13.sp, color = textSecondary)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    if (previewStickerPath != null) {
                        Dialog(
                            onDismissRequest = { previewStickerPath = null },
                            properties = DialogProperties(
                                usePlatformDefaultWidth = false,
                                decorFitsSystemWindows = false
                            )
                        ) {
                            val dialogView = LocalView.current
                            DisposableEffect(dialogView) {
                                val window = (dialogView.parent as? DialogWindowProvider)?.window
                                if (window != null) {
                                    window.setLayout(
                                        WindowManager.LayoutParams.MATCH_PARENT,
                                        WindowManager.LayoutParams.MATCH_PARENT
                                    )
                                    window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                                    window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                                    window.addFlags(
                                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                                            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                                    )
                                }
                                onDispose {}
                            }

                            val previewContext = LocalContext.current
                            val previewShape = RoundedCornerShape(24.dp)
                            val previewOverlay = Color(com.messenger.prime.getDefaultBlurOverlayColor(previewContext))

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.32f)),
                                contentAlignment = Alignment.Center
                            ) {
                                com.messenger.prime.BlurView(
                                    modifier = Modifier.size(260.dp),
                                    blurRadius = 20.dp,
                                    tint = previewOverlay,
                                    shape = previewShape
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        previewStickerPath?.let { path ->
                                            StickerSheetThumbnail(
                                                path = path,
                                                modifier = Modifier.fillMaxSize(),
                                                targetSize = 512
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StickerSheetThumbnail(
    path: String,
    modifier: Modifier = Modifier,
    targetSize: Int = 180
) {
    val cached = remember(path) { StickerBitmapCache.get(path) }
    var bitmap by remember(path) { mutableStateOf(cached) }

    LaunchedEffect(path, targetSize) {
        if (bitmap == null || targetSize > 200) {
            bitmap = StickerBitmapCache.loadOptimized(path, targetSize)
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Стикер",
            modifier = modifier,
            contentScale = ContentScale.Fit
        )
    } else {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        }
    }
}
