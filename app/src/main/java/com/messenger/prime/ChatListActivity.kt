package com.messenger.prime

import android.Manifest

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import androidx.lifecycle.lifecycleScope
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.ColorDrawable
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.widget.EditText
import com.messenger.prime.events.ChatEvent
import android.text.Editable
import android.widget.LinearLayout
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.text.TextWatcher
import android.transition.AutoTransition
import android.transition.ChangeBounds
import android.transition.Fade
import android.transition.TransitionManager
import android.transition.TransitionSet
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import android.util.Log
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.messenger.prime.databinding.ActivityChatPersonContentBinding
import android.view.inputmethod.InputMethodManager
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.view.WindowManager
import android.widget.ImageView
import android.widget.ProgressBar
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.core.app.ActivityCompat
import androidx.core.app.ActivityOptionsCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.textfield.TextInputEditText
import com.messenger.prime.databinding.ActivityChatListContentBinding

import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.core.graphics.toColorInt
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.SimpleItemAnimator
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.signature.ObjectKey
import androidx.compose.ui.unit.IntOffset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun AnimatedSwipeableBottomSheet(
    isVisible: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.(dismissSheet: (onComplete: (() -> Unit)?) -> Unit) -> Unit
) {
    if (!isVisible) return

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val view = LocalView.current
        DisposableEffect(Unit) {
            val window = (view.parent as? DialogWindowProvider)?.window
            window?.let { win ->
                win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                win.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            }
            onDispose {
                onDismissRequest()
            }
        }

        val coroutineScope = rememberCoroutineScope()
        val offsetY = remember { Animatable(1000f) }
        var isClosing by remember { mutableStateOf(false) }

        val triggerDismiss: (onComplete: (() -> Unit)?) -> Unit = remember(onDismissRequest) {
            { onComplete ->
                if (!isClosing) {
                    isClosing = true
                    try {
                        onComplete?.invoke()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    onDismissRequest()
                }
            }
        }

        val context = LocalContext.current
        val areAnimDisabled = remember(context) { PrimeTransitions.areAnimationsDisabled(context) }

        LaunchedEffect(Unit) {
            if (areAnimDisabled) {
                offsetY.snapTo(0f)
            } else {
                offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                )
            }
        }

        val progress = (1f - (offsetY.value / 600f)).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f * progress))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { triggerDismiss(null) },
            contentAlignment = Alignment.BottomCenter
        ) {
            val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            BlurView(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, offsetY.value.toInt()) }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (offsetY.value > 120f) {
                                    triggerDismiss(null)
                                } else {
                                    coroutineScope.launch {
                                        offsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                coroutineScope.launch {
                                    offsetY.animateTo(0f)
                                }
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                coroutineScope.launch {
                                    val newOffset = (offsetY.value + dragAmount).coerceAtLeast(0f)
                                    offsetY.snapTo(newOffset)
                                }
                            }
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}, // prevent closing when clicking content
                blurRadius = 22.dp,
                tint = Color(getDefaultBlurOverlayColor(context)),
                shape = sheetShape
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 16.dp)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(ContextCompat.getColor(context, R.color.prime_text_secondary)).copy(alpha = 0.35f))
                    )

                    content { onComplete -> triggerDismiss(onComplete) }
                }
            }
        }
    }
}

@Composable
fun RadarAnimation(size: androidx.compose.ui.unit.Dp = 56.dp) {
    val context = LocalContext.current
    val accentColor = remember(context) { Color(ColorAccentManager.getCurrentAccentColor(context)) }
    val areAnimDisabled = remember(context) { PrimeTransitions.areAnimationsDisabled(context) }

    if (areAnimDisabled) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.08f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize(0.76f)
                    .border(1.dp, accentColor.copy(alpha = 0.32f), CircleShape)
            )
            Icon(
                painter = painterResource(id = R.drawable.ic_prime_statusbar),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(size * 0.38f)
            )
        }
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "peer_radar")
    val wave1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_wave_1"
    )
    val wave2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, delayMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_wave_2"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clipToBounds()
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.08f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(0.38f + wave1 * 0.62f)
                .alpha((1f - wave1) * 0.48f)
                .border(1.dp, accentColor, CircleShape)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(0.38f + wave2 * 0.62f)
                .alpha((1f - wave2) * 0.48f)
                .border(1.dp, accentColor, CircleShape)
        )
        Icon(
            painter = painterResource(id = R.drawable.ic_prime_statusbar),
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(size * 0.38f)
        )
    }
}

@Composable
private fun SignalStrengthBars(
    rssi: Short?,
    activeColor: Color,
    mutedColor: Color,
    modifier: Modifier = Modifier
) {
    val activeBars = when {
        rssi == null || rssi == Short.MIN_VALUE -> 1
        rssi >= -62 -> 3
        rssi >= -78 -> 2
        else -> 1
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(5.dp, 8.dp, 11.dp).forEachIndexed { index, barHeight ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(if (index < activeBars) activeColor else mutedColor)
            )
        }
    }
}



@Composable
fun CachedAvatarView(name: String, macAddress: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current

    val isGeneric = AvatarManager.isGenericIdentity(name) || name.startsWith("Собеседник #") || name == "Prime Собеседник"
    val avatarUriStr = remember(name, macAddress) {
        if (isGeneric) null else AvatarManager.getContactAvatarUriOrFile(context, name, name, macAddress)
    }

    var bitmap by remember(name, macAddress, avatarUriStr) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(name, macAddress, avatarUriStr) {
        if (isGeneric) {
            bitmap = null
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            val resolved = avatarUriStr ?: AvatarManager.getContactAvatarUriOrFile(context, name, name, macAddress)
            if (!resolved.isNullOrEmpty()) {
                try {
                    val (model, file) = parseAvatarModelAndFile(resolved)
                    if (file != null && file.exists() && file.length() > 0) {
                        BitmapFactory.decodeFile(file.absolutePath)?.let { bmp ->
                            bitmap = bmp.asImageBitmap()
                        }
                    } else if (model is Uri) {
                        context.contentResolver.openInputStream(model)?.use { stream ->
                            BitmapFactory.decodeStream(stream)?.let { bmp ->
                                bitmap = bmp.asImageBitmap()
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
        }
    }

    val avatarShape = RoundedCornerShape(12.dp)

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(avatarShape)
        )
    } else {
        val colors = listOf(0xFFF44336, 0xFFE91E63, 0xFF9C27B0, 0xFF673AB7, 0xFF3F51B5, 0xFF2196F3, 0xFF03A9F4, 0xFF00BCD4, 0xFF009688, 0xFF4CAF50, 0xFF8BC34A, 0xFFCDDC39, 0xFFFFEB3B, 0xFFFFC107, 0xFFFF9800, 0xFFFF5722)
        val hash = name.hashCode()
        val color = Color(colors[(if (hash == Int.MIN_VALUE) 0 else abs(hash)) % colors.size])
        val initial = if (name.isNotEmpty()) name.take(1).uppercase() else "P"

        Box(
            modifier = modifier.clip(avatarShape).background(color),
            contentAlignment = Alignment.Center
        ) {
            Text(text = initial, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
    }
}

class ChatListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatListContentBinding
    private lateinit var adapter: ChatListAdapter
    private var allChats: List<ChatModel> = ArrayList()


    private lateinit var connectivityManager: ConnectivityManager
    private var isNetworkConnected = true
    private var isInitialLoadCompleted = false
    private var reloadTriggeredInStart = false
    private var rootContainerView: FrameLayout? = null
    private var dialogComposeView: ComposeView? = null

    private val isContactDialogVisible = mutableStateOf(false)
    private val chatListState = mutableStateListOf<ChatModel>()
    private val typingExpireHandler = Handler(Looper.getMainLooper())
    private val typingExpireRunnable = Runnable { reloadChatsFromDb() }

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var isReceiverRegistered = false
    private val discoveredDevices = mutableStateListOf<BluetoothDevice>()
    private val pairedDevices = mutableStateListOf<BluetoothDevice>()
    private val isScanningState = mutableStateOf(false)
    private val deviceRssiMap = mutableStateMapOf<String, Short>()
    private val deviceNameMap = mutableStateMapOf<String, String>()
    private val searchTimeoutHandler = Handler(Looper.getMainLooper())
    private val searchTimeoutRunnable = Runnable { stopBluetoothScan() }
    private val discoveryHandler = Handler(Looper.getMainLooper())
    private val discoveryScanCancelled = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile
    private var activeProbeSocket: BluetoothSocket? = null
    private var pendingDiscoveryAfterDiscoverable = false

    private var topInsetPx: Int = 0
    private var bottomInsetPx: Int = 0
    private var lastNightModeMask: Int = -1
    private var mediaIslandController: ChatListMediaIslandController? = null
    private var lastAppliedComposeInsets: Pair<Int, Int>? = null
    private var lastEmptyVisibility: Int = -1
    private var lastEmptyText: String? = null

    private var startY = 0f
    private var initialIsAtTop = false
    private var isPulling = false
    private var isThresholdCrossed = false
    private val pullThreshold = 350f
    private var isTransitioning = false

    private val isIncomingConnectionDialogVisible = mutableStateOf(false)
    private var incomingSocket: BluetoothSocket? = null
    private var incomingDeviceName: String = ""
    private var incomingDeviceMac: String = ""
    
    private val isFoundDeviceDialogVisible = mutableStateOf(false)
    private var foundDeviceName: String = ""
    private var foundDeviceMac: String = ""

    var currentSearchQuery: String = ""
        private set

    fun performSearchQuery(queryRaw: String) {
        val query = queryRaw.trim().lowercase().replace('ё', 'е')
        currentSearchQuery = queryRaw.trim()

        if (query == "/blocktestme") {
            adapter.setSearchQuery(queryRaw.trim())
            adapter.setSearchActive(true)
            backCallback.isEnabled = true
            val testContact = ChatModel(
                id = "block_test_contact",
                name = "Тестирование активити блока",
                lastMessage = "Нажмите, чтобы протестировать",
                time = "сейчас",
                avatarUri = null,
                onlineStatus = OnlineStatus.ONLINE
            )
            adapter.updateList(listOf(testContact))
            updateEmptyState()
            return
        }

        if (query.isEmpty()) {
            adapter.setSearchQuery("")
            adapter.setSearchActive(false)
            backCallback.isEnabled = false
            val mainList = ArrayList(chatListState)
            allChats = mainList
            adapter.updateList(mainList)
            updateEmptyState()
        } else {
            adapter.setSearchQuery(queryRaw.trim())
            adapter.setSearchActive(true)
            backCallback.isEnabled = true
            
            val queryTokens = query.split("\\s+".toRegex()).filter { it.isNotEmpty() }

            val filteredSaved = chatListState.filter { chat ->
                val nameLower = chat.name.lowercase().replace('ё', 'е')
                val lastMsgLower = chat.lastMessage.lowercase().replace('ё', 'е')
                val idLower = chat.id.lowercase().replace('ё', 'е')

                queryTokens.all { token ->
                    nameLower.contains(token) || lastMsgLower.contains(token) || idLower.contains(token)
                }
            }

            val safeDiscoveredList = try {
                ArrayList(discoveredDevices)
            } catch (_: Exception) {
                emptyList<BluetoothDevice>()
            }

            val matchingDiscovered = safeDiscoveredList.filter { dev ->
                if (dev == null) return@filter false
                val devAddr = try { dev.address } catch (_: Exception) { null }
                if (devAddr.isNullOrEmpty()) return@filter false

                val savedName = AvatarManager.getContactDisplayName(this, devAddr, devAddr, null)
                val cachedName = deviceNameMap[devAddr]
                val sysName = try { @Suppress("MissingPermission") dev.name } catch (_: Exception) { null }
                val rawName = when {
                    !savedName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(savedName) && !AvatarManager.isGenericIdentity(savedName) -> savedName
                    !cachedName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(cachedName) -> cachedName
                    !sysName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(sysName) -> sysName
                    else -> ""
                }
                val devName = DeviceAnonymizer.sanitizeDisplayName(rawName, devAddr)
                val devNameLower = devName.lowercase().replace('ё', 'е')
                val macLower = devAddr.lowercase()

                val isDiscoveredMatch = queryTokens.all { token ->
                    devNameLower.contains(token) || macLower.contains(token)
                }

                isDiscoveredMatch && !filteredSaved.any { it.id.equals(devAddr, ignoreCase = true) }
            }.map { dev ->
                val devAddr = try { dev.address } catch (_: Exception) { "" } ?: ""
                val savedName = AvatarManager.getContactDisplayName(this, devAddr, devAddr, null)
                val cachedName = deviceNameMap[devAddr]
                val sysName = try { @Suppress("MissingPermission") dev.name } catch (_: Exception) { null }
                val rawName = when {
                    !savedName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(savedName) && !AvatarManager.isGenericIdentity(savedName) -> savedName
                    !cachedName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(cachedName) -> cachedName
                    !sysName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(sysName) -> sysName
                    else -> null
                }
                val finalName = if (rawName.isNullOrBlank() || BluetoothAdapter.checkBluetoothAddress(rawName)) "Prime Собеседник" else DeviceAnonymizer.sanitizeDisplayName(rawName, devAddr)
                ChatModel(
                    id = devAddr,
                    name = finalName,
                    lastMessage = "Найден поблизости (Bluetooth)",
                    time = "сейчас",
                    avatarUri = null,
                    onlineStatus = OnlineStatus.ONLINE
                )
            }

            val fullSearchResults = filteredSaved + matchingDiscovered
            allChats = fullSearchResults
            adapter.updateList(fullSearchResults)
            updateEmptyState()
        }
    }

    private fun updateBackCallbackState() {
        val hasSearch = ::binding.isInitialized && binding.layoutIslandHeader.btnHeaderSearchClear.visibility == View.VISIBLE
        val hasSelection = ::adapter.isInitialized && adapter.isSelectionMode
        backCallback.isEnabled = isContactDialogVisible.value || hasSearch || hasSelection
    }

    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (::adapter.isInitialized && adapter.isSelectionMode) {
                adapter.clearSelection()
                updateBackCallbackState()
                return
            }
            if (isContactDialogVisible.value) {
                isContactDialogVisible.value = false
                stopBluetoothScan()
                updateBackCallbackState()
                return
            }
            if (::binding.isInitialized && binding.layoutIslandHeader.btnHeaderSearchClear.visibility == View.VISIBLE) {
                binding.layoutIslandHeader.btnHeaderSearchClear.performClick()
                updateBackCallbackState()
                return
            }
            isEnabled = false
            onBackPressedDispatcher.onBackPressed()
        }
    }

    private val enableBluetoothLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            checkAndRequestPermissions()
        } else {
            PrimeNotification.show(this, "Необходимо включить Bluetooth для поиска")
        }
    }

    private val enableDiscoverableLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (pendingDiscoveryAfterDiscoverable) {
            pendingDiscoveryAfterDiscoverable = false
            performDiscovery()
        }
    }

    private fun getRequiredBluetoothPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
    }

    private fun showSettingsDialog() {
        PrimeBlurDialog.show(
            activity = this,
            title = "Требуется доступ к Bluetooth",
            message = "Для поиска собеседников поблизости приложению необходим доступ к Bluetooth. Пожалуйста, включите его в настройках.",
            positiveText = "Открыть настройки",
            negativeText = "Отмена",
            iconRes = R.drawable.ic_prime_statusbar,
            onPositive = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                val uri = Uri.fromParts("package", packageName, null)
                intent.data = uri
                startActivity(intent)
            }
        )
    }

    private val requestNotificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (!isGranted) {
            Log.w("ChatListActivity", "POST_NOTIFICATIONS permission denied")
        }
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private val requestBluetoothPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        val requiredPerms = getRequiredBluetoothPermissions()
        
        val allGranted = requiredPerms.all { perms ->
            permissions[perms] == true || ActivityCompat.checkSelfPermission(this, perms) == PackageManager.PERMISSION_GRANTED 
        }
        
        if (allGranted) {
            ensureDialogOverlayAttached()
            isContactDialogVisible.value = true
            backCallback.isEnabled = true
        } else {
            val permanentlyDenied = requiredPerms.any { perms ->
                ActivityCompat.checkSelfPermission(this, perms) != PackageManager.PERMISSION_GRANTED && 
                !ActivityCompat.shouldShowRequestPermissionRationale(this, perms)
            }
            if (permanentlyDenied) {
                showSettingsDialog()
            } else {
                PrimeNotification.show(this, "Необходимы разрешения для поиска устройств")
            }
        }
    }

    private var activeEmbeddedChatViewController: EmbeddedChatViewController? = null

    private val embeddedEditPhotoLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val data = result.data!!
            val caption = data.getStringExtra("EXTRA_CAPTION")
            val resultUris = data.getStringArrayListExtra(PhotoEditorActivity.EXTRA_RESULT_MEDIA_LIST)
            val resultIsVideo = data.getBooleanArrayExtra(PhotoEditorActivity.EXTRA_RESULT_MEDIA_IS_VIDEO)
            if (!resultUris.isNullOrEmpty()) {
                resultUris.forEachIndexed { index, uriStr ->
                    if (!uriStr.isNullOrBlank()) {
                        val editedUri = uriStr.toUri()
                        val mime = try { contentResolver.getType(editedUri) } catch (_: Exception) { null }
                        val looksLikeVideo = (resultIsVideo != null && index < resultIsVideo.size && resultIsVideo[index]) ||
                            mime?.startsWith("video/", ignoreCase = true) == true ||
                            uriStr.lowercase(Locale.US).let {
                                it.endsWith(".mp4") || it.endsWith(".mkv") || it.endsWith(".mov") || it.endsWith(".webm")
                            }
                        val itemCaption = if (index == 0) caption else null
                        if (looksLikeVideo) {
                            activeEmbeddedChatViewController?.sendVideoOrFileUri(editedUri, true, itemCaption)
                        } else {
                            activeEmbeddedChatViewController?.sendImageUri(editedUri, itemCaption)
                        }
                    }
                }
                return@registerForActivityResult
            }

            val editedUriStr = data.getStringExtra("EDITED_IMAGE_URI")
                ?: data.getStringExtra("EXTRA_IMAGE_URI")
                ?: data.getStringExtra("EDITED_MEDIA_URI")
            val isVideoResult = data.getBooleanExtra("IS_VIDEO_RESULT", false)
            if (!editedUriStr.isNullOrBlank()) {
                val editedUri = editedUriStr.toUri()
                val mime = try { contentResolver.getType(editedUri) } catch (_: Exception) { null }
                val looksLikeVideo = isVideoResult ||
                    mime?.startsWith("video/", ignoreCase = true) == true ||
                    editedUriStr.lowercase(Locale.US).let {
                        it.endsWith(".mp4") || it.endsWith(".mkv") || it.endsWith(".mov") || it.endsWith(".webm")
                    }
                if (looksLikeVideo) {
                    activeEmbeddedChatViewController?.sendVideoOrFileUri(editedUri, true, caption)
                } else {
                    activeEmbeddedChatViewController?.sendImageUri(editedUri, caption)
                }
            }
        }
    }

    private val pickEmbeddedImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val mime = try { contentResolver.getType(uri) } catch (_: Exception) { null }
            val isGif = uri.toString().lowercase(Locale.US).endsWith(".gif") ||
                "image/gif".equals(mime, ignoreCase = true)
            if (isGif) {
                activeEmbeddedChatViewController?.sendImageUri(uri)
            } else {
                val controller = activeEmbeddedChatViewController
                if (controller != null) {
                    val intent = Intent(this, PhotoEditorActivity::class.java).apply {
                        setDataAndType(uri, "image/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        putExtra("EXTRA_IMAGE_URI", uri.toString())
                        putExtra("EXTRA_CONTACT_NAME", controller.getTargetTitle())
                        putExtra("IS_HD_QUALITY", true)
                    }
                    val opts = ActivityOptionsCompat.makeCustomAnimation(this, 0, 0)
                    embeddedEditPhotoLauncher.launch(intent, opts)
                }
            }
        }
    }

    private val pickEmbeddedVideoLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val controller = activeEmbeddedChatViewController
            if (controller != null) {
                val intent = Intent(this, PhotoEditorActivity::class.java).apply {
                    setDataAndType(uri, "video/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    putExtra("EXTRA_IMAGE_URI", uri.toString())
                    putExtra("IS_VIDEO_MODE", true)
                    putExtra("EXTRA_CONTACT_NAME", controller.getTargetTitle())
                    putExtra("IS_HD_QUALITY", true)
                }
                val opts = ActivityOptionsCompat.makeCustomAnimation(this, 0, 0)
                embeddedEditPhotoLauncher.launch(intent, opts)
            } else {
                activeEmbeddedChatViewController?.sendVideoOrFileUri(uri, true)
            }
        }
    }

    private val pickEmbeddedFileLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            activeEmbeddedChatViewController?.sendVideoOrFileUri(uri, false)
        }
    }

    private fun onStartChatClicked() {
        val bluetoothManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter
        if (bluetoothAdapter == null) {
            PrimeNotification.show(this, "Bluetooth не поддерживается")
            return
        }
        if (bluetoothAdapter?.isEnabled != true) {
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            enableBluetoothLauncher.launch(enableBtIntent)
            return
        }
        checkAndRequestPermissions()
    }

    private fun checkAndRequestPermissions() {
        val requiredPerms = getRequiredBluetoothPermissions()
        val missingPerms = requiredPerms.filter { ActivityCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missingPerms.isNotEmpty()) {
            requestBluetoothPermissionLauncher.launch(requiredPerms)
        } else {
            ensureDialogOverlayAttached()
            isContactDialogVisible.value = true
            backCallback.isEnabled = true
        }
    }

    private val primeUuid = UUID.fromString("fa87c0d0-afac-11de-8a39-0800200c9a66")
    private val primeDevices = mutableStateSetOf<String>()
    private val pendingProbeDevices = mutableSetOf<String>() // MACs to RFCOMM-probe after discovery ends
    private var lastChatLaunchTime = 0L
    private var lastTargetAddress: String? = null

    @Synchronized
    private fun navigateToChatPerson(
        targetName: String,
        deviceAddress: String,
        useExistingSocket: Boolean = false,
        targetMessageId: String? = null
    ) {
        val matchingChatBeforeConnect = allChats.find {
            (deviceAddress.isNotEmpty() && it.id.equals(deviceAddress, ignoreCase = true)) ||
                (targetName.isNotEmpty() && it.name.equals(targetName, ignoreCase = true)) ||
                (targetName.isNotEmpty() && AvatarManager.getContactDisplayName(this, it.id, it.name, null).equals(targetName, ignoreCase = true))
        }
        val effectiveAddress = if (deviceAddress.isNotEmpty()) {
            deviceAddress
        } else {
            matchingChatBeforeConnect?.id?.takeIf { it.isNotEmpty() }
                ?: DeviceBindingManager.getSecureDeviceMac(this, targetName).orEmpty()
        }
        val isNotesTarget = effectiveAddress.equals("notes_chat_item", ignoreCase = true) ||
            targetName.equals("Заметки", ignoreCase = true) ||
            targetName.equals("notes_chat_item", ignoreCase = true) ||
            targetName.equals("Заметки (Избранное)", ignoreCase = true)

        val now = SystemClock.elapsedRealtime()
        val isSameChat = (effectiveAddress.isNotEmpty() && effectiveAddress.equals(lastTargetAddress, ignoreCase = true)) ||
                (effectiveAddress.isEmpty() && targetName.equals(lastTargetAddress, ignoreCase = true))
        val debounceTime = if (isSameChat) 350L else 150L
        if (now - lastChatLaunchTime < debounceTime) {
            Log.d("ChatListActivity", "navigateToChatPerson ignored due to debounce")
            return
        }
        lastChatLaunchTime = now
        lastTargetAddress = if (effectiveAddress.isNotEmpty()) effectiveAddress else targetName

        val savedName = if (isNotesTarget) "Заметки" else AvatarManager.getContactDisplayName(this, effectiveAddress, effectiveAddress, null)
        val resolvedTargetName = if (isNotesTarget) {
            "Заметки"
        } else if (!savedName.isNullOrEmpty() && !BluetoothAdapter.checkBluetoothAddress(savedName) && savedName != "Собеседник") {
            savedName
        } else if (targetName.isNotEmpty() && !BluetoothAdapter.checkBluetoothAddress(targetName) && targetName != "Собеседник") {
            targetName
        } else {
            DeviceAnonymizer.getAnonymizedName(targetName, effectiveAddress)
        }
        val finalDeviceAddress = if (isNotesTarget) "notes_chat_item" else effectiveAddress

        // 1. Immediately cancel Bluetooth discovery synchronously to free radio module!
        try {
            val bManager = getSystemService(BLUETOOTH_SERVICE) as? BluetoothManager
            val bAdapter = bManager?.adapter
            @Suppress("MissingPermission")
            bAdapter?.cancelDiscovery()
        } catch (e: Exception) {
            Log.w("ChatListActivity", "Failed to cancel discovery: ${e.message}")
        }

        // 2. Start Bluetooth service immediately
        PrimeBluetoothService.startService(this)

        // 3. Trigger forced connection in BluetoothConnectionManager immediately
        if (!isNotesTarget && BluetoothAdapter.checkBluetoothAddress(finalDeviceAddress)) {
            try {
                PrimeBluetoothService.allowReconnect(this, finalDeviceAddress)
                PrimeBluetoothService.allowReconnect(this, resolvedTargetName)
                BluetoothConnectionManager.getInstance().unblockMacAddress(finalDeviceAddress)
                val bManager = getSystemService(BLUETOOTH_SERVICE) as? BluetoothManager
                val bAdapter = bManager?.adapter
                if (bAdapter != null && bAdapter.isEnabled) {
                    val device = bAdapter.getRemoteDevice(finalDeviceAddress)
                    val currentUser = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE).getString("current_user", "") ?: ""
                    val myDisplayName = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE).getString("${currentUser}_name", currentUser) ?: currentUser

                    BluetoothConnectionManager.getInstance().connectToDevice(
                        bAdapter,
                        device,
                        UUID.fromString("fa87c0d0-afac-11de-8a39-0800200c9a66"),
                        myDisplayName,
                        resolvedTargetName,
                        true
                    )
                }
            } catch (e: Exception) {
                Log.e("ChatListActivity", "Failed to connectToDevice in navigateToChatPerson", e)
            }
        }

        // 4. Open ChatPersonActivity immediately
        runOnUiThread {
            stopBluetoothScan()
            isContactDialogVisible.value = false
            isIncomingConnectionDialogVisible.value = false
            isFoundDeviceDialogVisible.value = false

            val matchingChat = matchingChatBeforeConnect ?: allChats.find {
                (finalDeviceAddress.isNotEmpty() && it.id.equals(finalDeviceAddress, ignoreCase = true)) ||
                    it.name.equals(resolvedTargetName, ignoreCase = true)
            }
            val isOnline = matchingChat?.onlineStatus == OnlineStatus.ONLINE

            PrimeBluetoothService.allowReconnect(this@ChatListActivity, resolvedTargetName)
            ChatHistoryManager.clearDeletionStateForFreshChat(this@ChatListActivity, resolvedTargetName, finalDeviceAddress)
            val hasExistingHistory = isNotesTarget ||
                ChatHistoryManager.loadMessages(this@ChatListActivity, resolvedTargetName).isNotEmpty() ||
                (finalDeviceAddress.isNotEmpty() && ChatHistoryManager.loadMessages(this@ChatListActivity, finalDeviceAddress).isNotEmpty())
            adapter.activeChatId = if (finalDeviceAddress.isNotEmpty()) finalDeviceAddress else resolvedTargetName
            val chatIntent = Intent(this@ChatListActivity, ChatPersonActivity::class.java).apply {
                putExtra("EXTRA_CHAT_NAME", resolvedTargetName)
                putExtra("EXTRA_DEVICE_ADDRESS", finalDeviceAddress)
                if (isNotesTarget) {
                    putExtra("EXTRA_IS_NOTES", true)
                }
                putExtra("EXTRA_IS_ONLINE", isOnline)
                putExtra("EXTRA_AUTO_CONNECT", !isNotesTarget)
                putExtra("EXTRA_CLEAN_START", !hasExistingHistory)
                if (useExistingSocket) {
                    putExtra("EXTRA_USE_EXISTING_SOCKET", true)
                }
                if (!targetMessageId.isNullOrEmpty()) {
                    putExtra("EXTRA_TARGET_MESSAGE_ID", targetMessageId)
                }
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            PrimeTransitions.startActivityWithTransition(this@ChatListActivity, chatIntent)
        }
    }

    @Deprecated("Replaced by WindowManager Activity Embedding")
    private var embeddedChatController: EmbeddedChatViewController? = null

    @Deprecated("Replaced by WindowManager Activity Embedding")
    private fun getEmbeddedChatController(): EmbeddedChatViewController {
        if (embeddedChatController == null) {
            val controller = EmbeddedChatViewController(this, binding.fContainerDetailChat)
            embeddedChatController = controller
            activeEmbeddedChatViewController = controller
        } else {
            activeEmbeddedChatViewController = embeddedChatController
        }
        return embeddedChatController!!
    }

    class EmbeddedChatViewController(
        private val activity: ChatListActivity,
        private val container: FrameLayout
    ) : ChatAdapter.OnMessageActionListener, PrimeMusicManager.PlayerListener {

        private var binding: ActivityChatPersonContentBinding? = null
        private var chatAdapter: ChatAdapter? = null
        var activeTargetUsername: String? = null
            private set
        var activeDeviceAddress: String? = null
            private set

        private var isEditMode = false
        private var editingMessageId: String? = null
        private var replyingToMessage: ChatMessage? = null
        private var replyingToAttachmentIndex: Int = -1

        private var embeddedRetryCount = 0
        private val autoRetryHandler = Handler(Looper.getMainLooper())
        private val autoRetryRunnable = object : Runnable {
            override fun run() {
                val target = activeDeviceAddress ?: activeTargetUsername ?: return
                val isConn = BluetoothConnectionManager.getInstance().isConnected(target) ||
                    BluetoothSocketHolder.isConnectedWith(activeDeviceAddress, activeTargetUsername)
                if (!isConn && BluetoothAdapter.checkBluetoothAddress(target)) {
                    if (embeddedRetryCount < 3) {
                        embeddedRetryCount++
                        try {
                            val bManager = activity.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                            val bAdapter = bManager?.adapter
                            if (bAdapter != null && bAdapter.isEnabled) {
                                val device = bAdapter.getRemoteDevice(target)
                                val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                                val currentUser = sharedPrefs.getString("current_user", "") ?: ""
                                val myDisplayName = sharedPrefs.getString("${currentUser}_name", currentUser) ?: currentUser
                                val savedName = AvatarManager.getContactDisplayName(activity, target, activeTargetUsername, target)

                                BluetoothConnectionManager.getInstance().connectToDevice(
                                    bAdapter,
                                    device,
                                    UUID.fromString("fa87c0d0-afac-11de-8a39-0800200c9a66"),
                                    myDisplayName,
                                    savedName,
                                    true
                                )
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                        val nextDelay = if (embeddedRetryCount == 1) 3000L else if (embeddedRetryCount == 2) 8000L else 18000L
                        autoRetryHandler.postDelayed(this, nextDelay)
                    } else {
                        updateInputState(false)
                    }
                } else {
                    embeddedRetryCount = 0
                    updateInputState(isConn)
                }
            }
        }

        private val notifierListener = object : ChatListNotifier.ChatEventListener {
            override fun onEvent(event: ChatEvent) {
                val addr = activeDeviceAddress ?: activeTargetUsername ?: return
                when (event) {
                    is ChatEvent.ConnectionStateChanged -> {
                        if (event.deviceAddress.equals(addr, ignoreCase = true) || event.deviceAddress.equals(activeTargetUsername, ignoreCase = true)) {
                            updateInputState(event.isConnected)
                        }
                    }
                    is ChatEvent.MessageReceived -> {
                        if (event.deviceAddress.equals(addr, ignoreCase = true) || event.deviceAddress.equals(activeTargetUsername, ignoreCase = true)) {
                            reloadMessagesHistory()
                        }
                    }
                    is ChatEvent.MessageSent -> {
                        if (event.deviceAddress.equals(addr, ignoreCase = true) || event.deviceAddress.equals(activeTargetUsername, ignoreCase = true)) {
                            reloadMessagesHistory()
                        }
                    }
                    is ChatEvent.MessageStatusChanged -> {
                        if (event.deviceAddress.equals(addr, ignoreCase = true) || event.deviceAddress.equals(activeTargetUsername, ignoreCase = true)) {
                            reloadMessagesHistory()
                        }
                    }
                    is ChatEvent.ChatMetadataUpdated -> {
                        updateHeaderInfo()
                    }
                    is ChatEvent.ChatHistoryUpdated -> {
                        val isNotesTarget = (activeTargetUsername.equals("Заметки", ignoreCase = true) ||
                            activeTargetUsername.equals("notes_chat_item", ignoreCase = true)) &&
                            (event.targetKey.equals("Заметки", ignoreCase = true) ||
                                event.targetKey.equals("notes_chat_item", ignoreCase = true))
                        val isMatch = isNotesTarget ||
                            event.targetKey.equals(addr, ignoreCase = true) ||
                            event.targetKey.equals(activeTargetUsername, ignoreCase = true) ||
                            (!event.deviceAddress.isNullOrEmpty() && (event.deviceAddress.equals(addr, ignoreCase = true) || event.deviceAddress.equals(activeTargetUsername, ignoreCase = true)))
                        if (isMatch) {
                            reloadMessagesHistory()
                        }
                    }
                    is ChatEvent.GeneralUpdate -> {
                        val isConnected = BluetoothConnectionManager.getInstance().isConnected(addr) ||
                            BluetoothSocketHolder.isConnectedWith(activeDeviceAddress, activeTargetUsername)
                        updateInputState(isConnected)
                    }
                }
            }
        }

        private val connectionCallback = object : BluetoothConnectionManager.ConnectionCallback {
            override fun onStateChanged(deviceAddress: String?, state: BluetoothConnectionManager.ConnectionState?, deviceName: String?) {
                val targetUser = activeTargetUsername ?: return
                var isMatch = false
                if (deviceAddress != null) {
                    if (deviceAddress.equals(activeDeviceAddress, ignoreCase = true) || deviceAddress.equals(targetUser, ignoreCase = true)) {
                        isMatch = true
                    } else {
                        val remoteName = BluetoothConnectionManager.getInstance().getThreadRemoteUsername(deviceAddress)
                        if (remoteName != null && remoteName.equals(targetUser, ignoreCase = true)) {
                            isMatch = true
                        }
                    }
                }
                
                if (isMatch) {
                    val isConn = (state == BluetoothConnectionManager.ConnectionState.CONNECTED)
                    updateInputState(isConn)
                }
            }

            override fun onPacketReceived(deviceAddress: String?, type: Byte, payload: ByteArray?) {
                val targetUser = activeTargetUsername ?: return
                var isMatch = false
                if (deviceAddress != null) {
                    if (deviceAddress.equals(activeDeviceAddress, ignoreCase = true) || deviceAddress.equals(targetUser, ignoreCase = true)) {
                        isMatch = true
                    } else {
                        val remoteName = BluetoothConnectionManager.getInstance().getThreadRemoteUsername(deviceAddress)
                        if (remoteName != null && remoteName.equals(targetUser, ignoreCase = true)) {
                            isMatch = true
                            if (activeDeviceAddress == null || (activeDeviceAddress != null && !android.bluetooth.BluetoothAdapter.checkBluetoothAddress(activeDeviceAddress!!.uppercase(java.util.Locale.US)))) {
                                activeDeviceAddress = deviceAddress
                                DeviceBindingManager.saveDeviceSecurely(activity, targetUser, deviceAddress)
                            }
                        }
                    }
                }
                
                if (isMatch) {
                    if (type == 0x04.toByte()) {
                        val stateData = if (payload != null && payload.isNotEmpty()) String(payload, java.nio.charset.StandardCharsets.UTF_8) else "STATE:TYPING"
                        val action = stateData.removePrefix("STATE:")
                        val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                        val user = activeTargetUsername ?: ""
                        if (user.isNotEmpty()) {
                            if ("IDLE".equals(action, ignoreCase = true)) {
                                sharedPrefs.edit().putLong("typing_until_$user", 0L).apply()
                            } else {
                                val duration = if (action.startsWith("SENDING_", ignoreCase = true) || action.startsWith("SELECTING_", ignoreCase = true)) 10000L else 5000L
                                sharedPrefs.edit().putLong("typing_until_$user", System.currentTimeMillis() + duration).apply()
                            }
                        }
                        updateChatStatus(true, action)
                    } else if (type == 0x08.toByte()) {
                        var deletedByName = targetUser
                        var deletedByLogin: String? = null
                        if (payload != null && payload.isNotEmpty()) {
                            val data = String(payload, Charsets.UTF_8)
                            if (data.startsWith("DELETE_CHAT:")) {
                                data.substring(12).split(";").forEach { part ->
                                    when {
                                        part.startsWith("name=") -> deletedByName = part.substring(5)
                                        part.startsWith("login=") -> deletedByLogin = part.substring(6)
                                    }
                                }
                            }
                        }
                        val peerAddr = deviceAddress ?: activeDeviceAddress
                        if (!peerAddr.isNullOrEmpty()) {
                            ChatHistoryManager.setPendingDeleteSync(activity, peerAddr, false)
                            BluetoothConnectionManager.getInstance().blockMacAddress(peerAddr, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted by peer")
                            PrimeBluetoothService.cancelReconnect(activity, peerAddr)
                        }
                        PrimeBluetoothService.cancelReconnect(activity, targetUser)
                        if (!deletedByLogin.isNullOrEmpty()) {
                            PrimeBluetoothService.cancelReconnect(activity, deletedByLogin)
                            ChatHistoryManager.deleteHistoryCompletely(activity, deletedByLogin, peerAddr)
                            DeviceBindingManager.unbindDeviceSecurely(activity, deletedByLogin, peerAddr)
                        }
                        if (deletedByName.isNotEmpty()) {
                            PrimeBluetoothService.cancelReconnect(activity, deletedByName)
                            ChatHistoryManager.deleteHistoryCompletely(activity, deletedByName, peerAddr)
                        }
                        ChatHistoryManager.deleteHistoryCompletely(activity, targetUser, peerAddr)
                        DeviceBindingManager.unbindDeviceSecurely(activity, targetUser, peerAddr)
                        AvatarManager.clearContactAvatar(activity, targetUser, deletedByName, peerAddr)
                        BluetoothSocketHolder.removeConnection(peerAddr, targetUser)
                        if (!peerAddr.isNullOrEmpty()) {
                            BluetoothConnectionManager.getInstance().disconnect(peerAddr)
                        }
                        PrimeNotification.cancelNotificationForUser(activity, targetUser, peerAddr)
                        activity.runOnUiThread {
                            closeEmbeddedChat()
                            activity.reloadChatsFromDb()
                            PrimeNotification.show(activity, "Собеседник удалил этот чат")
                        }
                    } else if (type == 0x12.toByte()) {
                        activity.lifecycleScope.launch(Dispatchers.IO) {
                            com.messenger.prime.emoji.StickerManager.parseAndSaveStickerPackPayload(activity, payload)
                        }
                    } else if (type == 0x13.toByte()) {
                        val reqPackId = payload?.let { String(it, Charsets.UTF_8).trim() }.orEmpty()
                        if (reqPackId.isNotEmpty()) {
                            activity.lifecycleScope.launch(Dispatchers.IO) {
                                val packBytes = com.messenger.prime.emoji.StickerManager.buildStickerPackPayload(activity, reqPackId)
                                val sendAddr = deviceAddress ?: activeDeviceAddress ?: targetUser
                                if (packBytes != null && packBytes.isNotEmpty() && sendAddr.isNotEmpty()) {
                                    BluetoothConnectionManager.getInstance().sendPacket(sendAddr, 0x12.toByte(), packBytes)
                                }
                            }
                        }
                    } else if (type == 0x01.toByte() || type == 0x02.toByte() || type == 0x05.toByte() ||
                        type == 0x06.toByte() || type == 0x0A.toByte() ||
                        type == 0x0B.toByte() || type == 0x0D.toByte() || type == 0x0E.toByte() ||
                        type == 0x10.toByte()
                    ) {
                        reloadMessagesHistory()
                    }
                }
            }

            override fun onError(deviceAddress: String?, errorMessage: String?) {}

            override fun onSendProgress(deviceAddress: String?, progress: Int) {
                val addr = activeDeviceAddress ?: activeTargetUsername ?: return
                if (deviceAddress != null && (deviceAddress.equals(addr, ignoreCase = true) || deviceAddress.equals(activeTargetUsername, ignoreCase = true))) {
                    val b = binding ?: return
                    activity.runOnUiThread {
                        if (progress in 0..99) {
                            b.layoutActionIsland.visibility = View.VISIBLE
                            setBlurAutoUpdateSafe(b.layoutActionIsland, true)
                            if (b.layoutSendingProgress.visibility != View.VISIBLE) {
                                b.layoutSendingProgress.visibility = View.VISIBLE
                                b.layoutSendingProgress.alpha = 0f
                                b.layoutSendingProgress.animate().alpha(1f).setDuration(160).start()
                            }
                            b.pbSendingProgress.progress = progress
                            b.pbSendingProgressTrack.isWaveActive = true
                            b.pbSendingProgressTrack.setProgress(progress, true)
                            b.tvSendingProgressTitle.text = "Отправка файла"
                            b.tvSendingProgressPercent.text = "$progress%"
                        } else {
                            b.pbSendingProgressTrack.isWaveActive = false
                            if (b.layoutSendingProgress.visibility == View.VISIBLE) {
                                b.layoutSendingProgress.animate().alpha(0f).setDuration(160).withEndAction {
                                    b.layoutSendingProgress.visibility = View.GONE
                                    if (b.layoutPendingAttachment.visibility != View.VISIBLE) {
                                        b.layoutActionIsland.visibility = View.GONE
                                        setBlurAutoUpdateSafe(b.layoutActionIsland, false)
                                    }
                                }.start()
                            }
                        }
                    }
                }
            }
        }

        init {
            ChatListNotifier.addListener(notifierListener)
            BluetoothConnectionManager.getInstance().registerCallback(connectionCallback)
        }

        fun openChat(targetUsername: String, deviceAddress: String?) {
            val isSameOpenChat = binding != null &&
                container.visibility == View.VISIBLE &&
                this.activeTargetUsername == targetUsername &&
                this.activeDeviceAddress == deviceAddress
            this.activeTargetUsername = targetUsername
            this.activeDeviceAddress = deviceAddress
            PrimeApplication.currentActiveChatAddress = deviceAddress
            PrimeApplication.currentActiveChatName = targetUsername
            PrimeNotification.cancelNotificationForUser(activity, targetUsername, deviceAddress)
            BluetoothConnectionManager.getInstance().registerCallback(connectionCallback)

            embeddedRetryCount = 0
            autoRetryHandler.removeCallbacksAndMessages(null)
            autoRetryHandler.post(autoRetryRunnable)

            val wasBindingNull = binding == null
            if (wasBindingNull) {
                val inflater = LayoutInflater.from(activity)
                val view = inflater.inflate(R.layout.activity_chat_person_content, container, false)
                binding = ActivityChatPersonContentBinding.bind(view)
                container.removeAllViews()
                container.addView(view)
                setupEmbeddedView(binding!!)
            }
            container.visibility = View.VISIBLE
            activity.binding.blurRightPaneEmpty.visibility = View.GONE

            val b = binding ?: return
            applyEmbeddedChatBlurAppearance(b)
            setEmbeddedChatBlurAutoUpdate(true)
            b.btnCloseEmbeddedChat.visibility = View.VISIBLE
            b.btnCloseEmbeddedChat.setOnClickListener {
                closeEmbeddedChat()
            }
            val targetAddr = if (!deviceAddress.isNullOrEmpty()) deviceAddress else targetUsername

            // Apply accent theme and wallpaper
            val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
            b.btnSend.imageTintList = ColorStateList.valueOf(accentColor)
            b.btnAttach.imageTintList = ColorStateList.valueOf(accentColor)
            b.ivScrollToBottom.imageTintList = ColorStateList.valueOf(accentColor)
            b.pbSendingProgress.setIndicatorColor(accentColor)
            b.pbSendingProgress.setWaterColor(accentColor)
            b.pbSendingProgressTrack.progressTintList = ColorStateList.valueOf(accentColor)
            b.tvSendingProgressPercent.setTextColor(accentColor)
            b.vWallpaperBackground.setContactKey(targetUsername)
            b.vWallpaperBackground.updateThemeColors()
            if (!wasBindingNull && !isSameOpenChat) {
                b.vWallpaperBackground.startEntranceAnimation(60L)
            }
            ColorAccentManager.tintViewTree(b.root, accentColor)

            // Ensure bottom input bar is 100% visible
            b.layoutInput.visibility = View.VISIBLE
            b.bottomContainer.visibility = View.VISIBLE

            val savedName = AvatarManager.getContactDisplayName(activity, deviceAddress, targetUsername, targetUsername)
            val displayContactName = if (BluetoothAdapter.checkBluetoothAddress(savedName)) "Собеседник" else savedName

            val isNotes = NotesHelper.isNotesTarget(targetUsername) || NotesHelper.isNotesTarget(deviceAddress)
            val isConnected = if (isNotes) true else (BluetoothConnectionManager.getInstance().isConnected(targetAddr) ||
                BluetoothSocketHolder.isConnectedWith(deviceAddress, targetUsername))

            if (isNotes) {
                b.tvChatName.text = NotesHelper.NOTES_CANONICAL_NAME
                b.tvChatStatus.text = "Личное пространство"
                AvatarFrameHelper.applyPeerAvatarFrame(
                    b.avatarFrameChatHeader,
                    activity,
                    AvatarFrameHelper.DEFAULT_FRAME_KEY,
                    1.5f
                )
                val notesRadiusPx = getAvatarCornerRadiusPx(activity, (40 * activity.resources.displayMetrics.density).toInt()).toFloat()
                b.ivChatAvatar.shapeAppearanceModel = b.ivChatAvatar.shapeAppearanceModel.toBuilder()
                    .setAllCornerSizes(notesRadiusPx)
                    .build()
                b.ivChatAvatar.setImageResource(R.drawable.ic_book)
                updateInputState(true)
                b.layoutHeader.setOnClickListener { v ->
                    val menu = PrimePopupMenu.create(activity, v)
                    menu.addItem("Больше", R.drawable.ic_more) {
                        val intent = Intent(activity, PersonInformationActivity::class.java).apply {
                            putExtra("EXTRA_CHAT_NAME", NotesHelper.NOTES_CANONICAL_NAME)
                            putExtra("EXTRA_IS_NOTES", true)
                        }
                        PrimeTransitions.startActivityWithTransition(activity, intent)
                    }
                    menu.addItem("В начало", R.drawable.ic_arrow_up) {
                        b.rvMessages.smoothScrollToPosition(0)
                    }
                    menu.addItem("Поиск по чату", R.drawable.ic_search) {
                        activity.openHeaderSearch()
                    }
                    val pinnedList = ChatHistoryManager.getPinnedMessages(activity, targetUsername, deviceAddress)
                    if (!pinnedList.isNullOrEmpty()) {
                        menu.addItem("Показать закреп.", R.drawable.ic_pin) {
                            ChatHistoryManager.setPinnedBarHidden(activity, targetUsername, deviceAddress, false)
                        }
                    }
                    menu.show()
                }
                b.layoutHeader.setOnLongClickListener(null)
            } else {
                b.tvChatName.text = displayContactName
                updateInputState(isConnected)

                val avatarUri = AvatarManager.getContactAvatarUriOrFile(activity, targetUsername, savedName, deviceAddress)
                bindHeaderAvatar(b, targetUsername, deviceAddress, displayContactName, avatarUri, useSignature = false)

                b.layoutHeader.setOnClickListener {
                    val intent = Intent(activity, PersonInformationActivity::class.java).apply {
                        putExtra("EXTRA_CHAT_NAME", targetUsername)
                        if (!deviceAddress.isNullOrEmpty()) putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress)
                        if (!avatarUri.isNullOrEmpty()) putExtra("EXTRA_AVATAR_URI", avatarUri)
                        putExtra("EXTRA_IS_ONLINE", isConnected)
                    }
                    PrimeTransitions.startActivityWithTransition(activity, intent)
                }

                b.layoutHeader.setOnLongClickListener {
                    val menuOptions = arrayOf("Профиль", "Очистить историю", "Переподключить")
                    PrimeBlurDialog.showList(
                        activity = activity,
                        title = displayContactName,
                        items = menuOptions
                    ) { index, _ ->
                        when (index) {
                            0 -> b.layoutHeader.performClick()
                            1 -> showClearHistoryDialog()
                            2 -> {
                                embeddedRetryCount = 0
                                autoRetryHandler.removeCallbacksAndMessages(null)
                                autoRetryHandler.post(autoRetryRunnable)
                                PrimeNotification.show(activity, "Попытка переподключения...")
                            }
                        }
                    }
                    true
                }
            }

            val history = ChatHistoryManager.loadMessages(activity, targetUsername)
            val sp = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val currentUserId = sp.getString("current_user", "") ?: ""
            val myDisplayName = sp.getString("${currentUserId}_name", currentUserId) ?: "Пользователь"

            chatAdapter = ChatAdapter().apply {
                setLocalUsername(myDisplayName)
                setTargetUsername(targetUsername)
                setSourceChatInfo(targetUsername, deviceAddress)
                setConnectionActive(isConnected)
                setOnMessageActionListener(this@EmbeddedChatViewController)
                setOnStickerPackClickListener { pId, pName ->
                    showStickerPackBottomSheet(pId, pName)
                }
                setMessages(history)
            }
            b.rvMessages.setHasFixedSize(true)
            b.rvMessages.setItemViewCacheSize(20)
            (b.rvMessages.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
            b.rvMessages.layoutManager = LinearLayoutManager(activity).apply {
                stackFromEnd = true
                isItemPrefetchEnabled = true
                initialPrefetchItemCount = 6
            }
            b.rvMessages.adapter = chatAdapter
            if (history.isNotEmpty()) {
                b.rvMessages.scrollToPosition(history.size - 1)
            }

            // Scroll to bottom FAB & floating date listener
            b.rvMessages.clearOnScrollListeners()
            b.rvMessages.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                private var lastFloatingDateDayKey: Long = -1L
                private var lastFloatingDatePos: Int = RecyclerView.NO_POSITION

                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    super.onScrolled(recyclerView, dx, dy)
                    val layoutManager = recyclerView.layoutManager as? LinearLayoutManager ?: return
                    val lastVisible = layoutManager.findLastCompletelyVisibleItemPosition()
                    val firstVisible = layoutManager.findFirstVisibleItemPosition()
                    val totalItems = chatAdapter?.itemCount ?: 0

                    if (totalItems - lastVisible > 4) {
                        b.fabScrollToBottom.animate().cancel()
                        if (b.fabScrollToBottom.visibility != View.VISIBLE || b.fabScrollToBottom.alpha < 0.9f) {
                            b.fabScrollToBottom.visibility = View.VISIBLE
                            setBlurAutoUpdateSafe(b.fabScrollToBottom, true)
                            b.fabScrollToBottom.scaleX = 0.5f
                            b.fabScrollToBottom.scaleY = 0.5f
                            b.fabScrollToBottom.alpha = 0f
                            b.fabScrollToBottom.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(280).setInterpolator(android.view.animation.OvershootInterpolator(1.8f)).start()
                        }
                    } else {
                        b.fabScrollToBottom.animate().cancel()
                        if (b.fabScrollToBottom.visibility == View.VISIBLE) {
                            b.fabScrollToBottom.animate().alpha(0f).scaleX(0.5f).scaleY(0.5f).setDuration(200)
                                .withEndAction {
                                    b.fabScrollToBottom.visibility = View.GONE
                                    setBlurAutoUpdateSafe(b.fabScrollToBottom, false)
                                }.start()
                        }
                    }

                    if (firstVisible in 0 until totalItems) {
                        if (firstVisible != lastFloatingDatePos || b.tvFloatingDate.text.isNullOrEmpty()) {
                            lastFloatingDatePos = firstVisible
                            val ts = chatAdapter?.getMessageTimestamp(firstVisible) ?: 0L
                            if (ts > 0L) {
                                val dayKey = (ts + java.util.TimeZone.getDefault().getOffset(ts)) / 86_400_000L
                                if (dayKey != lastFloatingDateDayKey || b.tvFloatingDate.text.isNullOrEmpty()) {
                                    lastFloatingDateDayKey = dayKey
                                    b.tvFloatingDate.text = activity.formatSmartTime(ts)
                                }
                            }
                        }
                        if (lastFloatingDateDayKey > 0L) {
                            b.blurFloatingDate.animate().cancel()
                            if (b.blurFloatingDate.visibility != View.VISIBLE) {
                                b.blurFloatingDate.alpha = 0f
                                b.blurFloatingDate.visibility = View.VISIBLE
                                setBlurAutoUpdateSafe(b.blurFloatingDate, true)
                            }
                            if (b.blurFloatingDate.alpha < 0.99f) {
                                b.blurFloatingDate.animate().alpha(1f).setDuration(150).start()
                            }
                        }
                    }
                }

                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    super.onScrollStateChanged(recyclerView, newState)
                    val scrolling = newState != RecyclerView.SCROLL_STATE_IDLE
                    chatAdapter?.setScrolling(scrolling)
                    if (newState == RecyclerView.SCROLL_STATE_SETTLING) {
                        setEmbeddedChatBlurAutoUpdate(false)
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            try { Glide.with(activity).pauseRequests() } catch (_: Throwable) {}
                        }
                    } else if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                        setEmbeddedChatBlurAutoUpdate(true)
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            try { Glide.with(activity).resumeRequests() } catch (_: Throwable) {}
                        }
                        chatAdapter?.resumeVisibleVideoPreviews(recyclerView)
                    } else if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            try { Glide.with(activity).resumeRequests() } catch (_: Throwable) {}
                        }
                    }
                    if (newState == RecyclerView.SCROLL_STATE_IDLE && b.blurFloatingDate.visibility == View.VISIBLE) {
                        b.blurFloatingDate.animate()
                            .alpha(0f)
                            .setDuration(300)
                            .setStartDelay(1000)
                            .withEndAction {
                                b.blurFloatingDate.visibility = View.GONE
                                setBlurAutoUpdateSafe(b.blurFloatingDate, false)
                            }
                            .start()
                    }
                }
            })

            b.fabScrollToBottom.addM3EBounceEffect()
            b.fabScrollToBottom.setOnClickListener {
                val totalItems = chatAdapter?.itemCount ?: 0
                if (totalItems > 0) {
                    b.rvMessages.smoothScrollToPosition(totalItems - 1)
                }
            }

            // Typing listener
            b.etMessage.addTextChangedListener(object : TextWatcher {
                private var lastSent = 0L
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val isNotes = NotesHelper.isNotesTarget(activeTargetUsername) || NotesHelper.isNotesTarget(activeDeviceAddress)
                    val now = System.currentTimeMillis()
                    if (!isNotes && now - lastSent > 1500 && isConnected) {
                        lastSent = now
                        val payload = "STATE:TYPING".toByteArray(java.nio.charset.StandardCharsets.UTF_8)
                        BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x04.toByte(), payload)
                    }
                }
                override fun afterTextChanged(s: Editable?) {}
            })

            // Apply insets
            applyInsets()

            b.btnAttach.setOnClickListener {
                openAttachmentPanel()
            }

            b.btnSend.setOnClickListener {
                val text = b.etMessage.text.toString().trim()
                if (text.isEmpty()) return@setOnClickListener

                val isNotes = NotesHelper.isNotesTarget(activeTargetUsername) || NotesHelper.isNotesTarget(activeDeviceAddress)
                val currentConn = !isNotes && (BluetoothConnectionManager.getInstance().isConnected(targetAddr) ||
                    BluetoothSocketHolder.isConnectedWith(deviceAddress, targetUsername))

                if (isEditMode && editingMessageId != null) {
                    val editId = editingMessageId!!
                    chatAdapter?.updateMessageTextById(editId, text)
                    ChatHistoryManager.updateMessageText(activity, targetUsername, editId, text)
                    if (isNotes) {
                        ChatHistoryManager.updatePinnedMessageText(
                            activity,
                            targetUsername,
                            activeDeviceAddress,
                            editId,
                            NotesHelper.formatChecklistSummary(text)
                        )
                        ChatListNotifier.notifyChanged()
                    } else if (currentConn) {
                        val payloadStr = "$editId:::$text"
                        BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x05.toByte(), payloadStr.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
                    }

                    exitEditMode()
                    b.etMessage.setText("")
                    PrimeNotification.show(activity, if (isNotes) "Заметка изменена" else "Сообщение изменено")
                    return@setOnClickListener
                }

                sendTextMessage(text)
                b.etMessage.setText("")
            }

            b.btnCloseEditBar?.setOnClickListener { exitEditMode() }
            b.btnCloseReplyBar?.setOnClickListener { cancelReply() }
        }

        private fun sendTextMessage(text: String) {
            val b = binding ?: return
            val targetUser = activeTargetUsername ?: return
            val targetAddr = if (!activeDeviceAddress.isNullOrEmpty()) activeDeviceAddress!! else targetUser
            val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val currentUserId = sharedPrefs.getString("current_user", "") ?: ""
            val myDisplayName = sharedPrefs.getString("${currentUserId}_name", currentUserId) ?: "Пользователь"

            val isNotes = NotesHelper.isNotesTarget(activeTargetUsername) || NotesHelper.isNotesTarget(activeDeviceAddress)
            val currentConn = !isNotes && (BluetoothConnectionManager.getInstance().isConnected(targetAddr) ||
                BluetoothSocketHolder.isConnectedWith(activeDeviceAddress, activeTargetUsername))

            val timestamp = System.currentTimeMillis()
            val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
            val messageId = "${myDisplayName}_${timestamp}_${UUID.randomUUID().toString().substring(0, 4)}"

            val msg = ChatMessage(text, time, myDisplayName, true, null, timestamp, null, messageId)
            msg.messageStatus = if (isNotes) MessageStatus.NONE else if (currentConn) MessageStatus.SENT else MessageStatus.SENDING

            if (replyingToMessage != null) {
                msg.replyToMessageId = replyingToMessage?.messageId
                msg.replyToSender = replyingToMessage?.senderLogin
                msg.replyToText = if (replyingToAttachmentIndex >= 0) {
                    replyingToMessage?.getMediaItemSummary(replyingToAttachmentIndex)
                } else {
                    replyingToMessage?.text
                }
                msg.replyToAttachmentIndex = replyingToAttachmentIndex
                cancelReply()
            }

            ChatHistoryManager.saveMessage(activity, targetUser, msg)
            chatAdapter?.addMessage(msg)
            b.rvMessages.scrollToPosition((chatAdapter?.itemCount ?: 1) - 1)
            if (isNotes) {
                ChatListNotifier.notifyChanged()
            } else {
                var packetContent = "$messageId:::$text"
                if (msg.isReply) {
                    packetContent += MultiMediaLayoutHelper.buildReplyWireSuffix(
                        msg.replyToMessageId,
                        msg.replyToSender,
                        msg.replyToText,
                        msg.replyToAttachmentIndex
                    )
                }
                val payload = packetContent.toByteArray(java.nio.charset.StandardCharsets.UTF_8)
                if (currentConn) {
                    BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x01.toByte(), payload)
                }
            }
        }

        private var resetTypingRunnable: Runnable? = null

        fun updateChatStatus(isConnected: Boolean, activityState: String = "IDLE") {
            val b = binding ?: return
            activity.runOnUiThread {
                val user = activeTargetUsername ?: return@runOnUiThread
                val isNotes = NotesHelper.isNotesTarget(user) || NotesHelper.isNotesTarget(activeDeviceAddress)
                if (isNotes) {
                    b.tvChatStatus.text = "Личное пространство"
                    b.tvChatStatus.setTextColor(ContextCompat.getColor(activity, R.color.prime_brand))
                    return@runOnUiThread
                }

                val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)

                val typingUntil = sharedPrefs.getLong("typing_until_$user", 0L)
                val now = System.currentTimeMillis()
                val isCurrentlyTyping = (typingUntil > now) || "TYPING".equals(activityState, ignoreCase = true)

                val statusText = if (!isConnected) {
                    "не в сети"
                } else if ("RECORDING_VOICE".equals(activityState, ignoreCase = true) || "RECORDING_AUDIO".equals(activityState, ignoreCase = true)) {
                    "записывает голосовое..."
                } else if ("RECORDING_VIDEO_NOTE".equals(activityState, ignoreCase = true)) {
                    "записывает видеокружок..."
                } else if ("SENDING_VIDEO_NOTE".equals(activityState, ignoreCase = true)) {
                    "отправка видеокружка..."
                } else if ("SELECTING_MEDIA".equals(activityState, ignoreCase = true) || "SELECTING_FILE".equals(activityState, ignoreCase = true)) {
                    "выбирает файл или медиа..."
                } else if ("SENDING_MEDIA".equals(activityState, ignoreCase = true) || "SENDING_PHOTO".equals(activityState, ignoreCase = true) || "SENDING_VIDEO".equals(activityState, ignoreCase = true)) {
                    "отправка медиа..."
                } else if ("SENDING_FILE".equals(activityState, ignoreCase = true)) {
                    "отправка файла..."
                } else if ("VIEWING_PHOTO".equals(activityState, ignoreCase = true)) {
                    "смотрит фото"
                } else if ("VIEWING_VIDEO".equals(activityState, ignoreCase = true)) {
                    "смотрит видео"
                } else if ("VIEWING_FILE".equals(activityState, ignoreCase = true)) {
                    "смотрит файл"
                } else if ("READING_MODE".equals(activityState, ignoreCase = true)) {
                    "в режиме чтения"
                } else if ("LISTENING_MUSIC".equals(activityState, ignoreCase = true) || "LISTENING_AUDIO".equals(activityState, ignoreCase = true) || activityState.startsWith("LISTENING_TRACK", ignoreCase = true)) {
                    "слушает аудио..."
                } else if (isCurrentlyTyping) {
                    "печатает..."
                } else {
                    "в сети"
                }

                b.tvChatStatus.text = statusText
                b.tvChatStatus.setTextColor(
                    if (isConnected) {
                        if (statusText != "в сети" && statusText != "не в сети") ContextCompat.getColor(activity, R.color.prime_brand)
                        else ContextCompat.getColor(activity, R.color.prime_success)
                    } else ContextCompat.getColor(activity, R.color.prime_text_secondary)
                )

                if (isConnected) {
                    autoRetryHandler.removeCallbacks(autoRetryRunnable)
                } else {
                    autoRetryHandler.removeCallbacks(autoRetryRunnable)
                    autoRetryHandler.postDelayed(autoRetryRunnable, 3500)
                }

                if (isCurrentlyTyping || activityState != "IDLE") {
                    resetTypingRunnable?.let {
                        autoRetryHandler.postDelayed(it, 4500)
                    }
                }
            }
        }

        fun updateInputState(isConnected: Boolean) {
            val user = activeTargetUsername
            val isNotes = NotesHelper.isNotesTarget(user) || NotesHelper.isNotesTarget(activeDeviceAddress)
            val effectiveConnected = if (isNotes) true else isConnected
            updateChatStatus(effectiveConnected)
            val b = binding ?: return
            activity.runOnUiThread {
                val selectionActive = chatAdapter?.isMultiSelectionMode() == true
                if (selectionActive) {
                    b.layoutInput.visibility = View.GONE
                }
                b.etMessage.isEnabled = effectiveConnected
                b.etMessage.isFocusable = effectiveConnected
                b.etMessage.isFocusableInTouchMode = effectiveConnected
                if (effectiveConnected) {
                    b.etMessage.hint = if (isNotes) "Создать заметку..." else "Сообщение..."
                    b.etMessage.alpha = 1.0f
                } else {
                    b.etMessage.hint = "Не в сети"
                    b.etMessage.alpha = 0.5f
                }

                b.btnSend.isEnabled = effectiveConnected
                b.btnSend.alpha = if (effectiveConnected) 1.0f else 0.4f

                b.btnAttach.isEnabled = true
                b.btnAttach.isClickable = true
                b.btnAttach.alpha = if (effectiveConnected) 1.0f else 0.4f

                if (!effectiveConnected && attachmentDialog?.isShowing == true) {
                    attachmentDialog?.dismiss()
                }

                chatAdapter?.setConnectionActive(effectiveConnected)
            }
        }

        private fun bindHeaderAvatar(
            b: ActivityChatPersonContentBinding,
            user: String,
            devAddr: String?,
            displayContactName: String,
            avatarUri: String?,
            useSignature: Boolean
        ) {
            val peerFrameKey = AccountManager.getPeerAvatarFrame(activity, user, devAddr)
            AvatarFrameHelper.applyPeerAvatarFrame(b.avatarFrameChatHeader, activity, peerFrameKey, 1.5f)
            if (peerFrameKey != AvatarFrameHelper.DEFAULT_FRAME_KEY) {
                val sizePx = (40 * activity.resources.displayMetrics.density).toInt()
                AvatarFrameHelper.loadFullBleedAvatar(activity, avatarUri, b.ivChatAvatar, displayContactName, sizePx)
            } else {
                val radiusPx = getAvatarCornerRadiusPx(activity, (40 * activity.resources.displayMetrics.density).toInt()).toFloat()
                b.ivChatAvatar.shapeAppearanceModel = b.ivChatAvatar.shapeAppearanceModel.toBuilder()
                    .setAllCornerSizes(radiusPx)
                    .build()
                if (!avatarUri.isNullOrEmpty()) {
                    val (_, file) = parseAvatarModelAndFile(avatarUri)
                    val request = Glide.with(activity).load(if (file != null && file.exists()) file else avatarUri)
                    if (useSignature) {
                        val sig = if (file != null && file.exists()) file.lastModified().toString() else avatarUri
                        request.signature(ObjectKey(sig))
                    }
                    request.into(b.ivChatAvatar)
                } else {
                    b.ivChatAvatar.setImageResource(R.drawable.ic_person)
                }
            }
        }

        fun updateHeaderInfo() {
            val b = binding ?: return
            val user = activeTargetUsername ?: return
            val devAddr = activeDeviceAddress

            activity.runOnUiThread {
                val isNotes = user.equals("Заметки", ignoreCase = true) || user.equals("notes_chat_item", ignoreCase = true)
                if (isNotes) {
                    AvatarFrameHelper.applyPeerAvatarFrame(
                        b.avatarFrameChatHeader,
                        activity,
                        AvatarFrameHelper.DEFAULT_FRAME_KEY,
                        1.5f
                    )
                    return@runOnUiThread
                }
                val savedName = AvatarManager.getContactDisplayName(activity, devAddr, user, user)
                val displayContactName = if (BluetoothAdapter.checkBluetoothAddress(savedName)) "Собеседник" else savedName
                b.tvChatName.text = displayContactName

                val avatarUri = AvatarManager.getContactAvatarUriOrFile(activity, user, savedName, devAddr)
                bindHeaderAvatar(b, user, devAddr, displayContactName, avatarUri, useSignature = true)
            }
        }

        fun refreshBubbleAppearance(isAvatarChange: Boolean = false) {
            val adapter = chatAdapter ?: return
            activity.runOnUiThread {
                adapter.invalidateAppearanceCache(isAvatarChange)
                if (!isAvatarChange && adapter.itemCount > 0) {
                    adapter.notifyItemRangeChanged(0, adapter.itemCount, "APPEARANCE_UPDATE")
                }
            }
        }

        fun onResume() {
            updateHeaderInfo()
            if (container.visibility == View.VISIBLE) {
                binding?.let { applyEmbeddedChatBlurAppearance(it) }
                setEmbeddedChatBlurAutoUpdate(true)
            }
        }

        fun onPause() {
            binding?.avatarFrameChatHeader?.let { AvatarFrameHelper.stopFrameRotation(it) }
            setEmbeddedChatBlurAutoUpdate(false)
        }

        fun reloadMessagesHistory() {
            val user = activeTargetUsername ?: return
            val b = binding ?: return
            activity.runOnUiThread {
                val history = ChatHistoryManager.loadMessages(activity, user)
                chatAdapter?.setMessages(history)
                if (history.isNotEmpty()) {
                    b.rvMessages.scrollToPosition(history.size - 1)
                }
            }
        }

        fun getTargetTitle(): String {
            return binding?.tvChatName?.text?.toString()?.takeIf { it.isNotBlank() }
                ?: activeTargetUsername
                ?: "Чат"
        }

        fun sendImageUri(uri: Uri, caption: String? = null) {
            val targetUser = activeTargetUsername ?: return
            val targetAddr = if (!activeDeviceAddress.isNullOrEmpty()) activeDeviceAddress!! else targetUser
            val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val currentUserId = sharedPrefs.getString("current_user", "") ?: ""
            val myDisplayName = sharedPrefs.getString("${currentUserId}_name", currentUserId) ?: "Пользователь"

            activity.lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val isGif = uri.toString().lowercase(Locale.US).endsWith(".gif") ||
                        activity.contentResolver.getType(uri)?.equals("image/gif", ignoreCase = true) == true

                    val bytes = if (isGif) {
                        activity.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    } else {
                        activity.contentResolver.openInputStream(uri)?.use { isStream ->
                            val bitmap = BitmapFactory.decodeStream(isStream)
                            if (bitmap != null) {
                                val baos = ByteArrayOutputStream()
                                bitmap.compress(Bitmap.CompressFormat.JPEG, 75, baos)
                                val result = baos.toByteArray()
                                bitmap.recycle()
                                result
                            } else null
                        }
                    }

                    if (bytes != null && bytes.isNotEmpty()) {
                        val timestamp = System.currentTimeMillis()
                        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
                        val messageId = "${myDisplayName}_${timestamp}_${UUID.randomUUID()}"
                        val ext = if (isGif) ".gif" else ".jpg"

                        val file = ChatHistoryManager.saveBytesToAtomicFile(activity, "sent_photo_${timestamp}_$ext", bytes)
                        val photoPath = file?.absolutePath ?: uri.toString()

                        val cleanCaption = caption?.trim().orEmpty()
                        val isNotes = NotesHelper.isNotesTarget(targetUser) || NotesHelper.isNotesTarget(activeDeviceAddress)
                        val msg = ChatMessage(
                            cleanCaption.ifEmpty { "Фотография" },
                            time,
                            myDisplayName,
                            true,
                            null,
                            timestamp,
                            photoPath,
                            messageId
                        )
                        msg.messageType = ChatMessage.MessageType.IMAGE
                        msg.messageStatus = if (isNotes) MessageStatus.NONE else MessageStatus.SENT

                        ChatHistoryManager.saveMessage(activity, targetUser, msg)
                        if (isNotes) {
                            ChatListNotifier.notifyChanged()
                        } else {
                            val payloadStr = "$messageId:::$photoPath"
                            val payload = payloadStr.toByteArray(java.nio.charset.StandardCharsets.UTF_8)
                            BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x02.toByte(), payload)
                            if (cleanCaption.isNotEmpty()) {
                                val captionPayload = "${messageId}_cap:::$cleanCaption".toByteArray(java.nio.charset.StandardCharsets.UTF_8)
                                BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x01.toByte(), captionPayload)
                            }
                        }

                        activity.runOnUiThread {
                            chatAdapter?.addMessage(msg)
                            binding?.rvMessages?.scrollToPosition((chatAdapter?.itemCount ?: 1) - 1)
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        fun sendVideoOrFileUri(uri: Uri, isVideo: Boolean, caption: String? = null) {
            val targetUser = activeTargetUsername ?: return
            val targetAddr = if (!activeDeviceAddress.isNullOrEmpty()) activeDeviceAddress!! else targetUser
            val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val currentUserId = sharedPrefs.getString("current_user", "") ?: ""
            val myDisplayName = sharedPrefs.getString("${currentUserId}_name", currentUserId) ?: "Пользователь"

            activity.lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val bytes = activity.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null && bytes.isNotEmpty()) {
                        val timestamp = System.currentTimeMillis()
                        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
                        val messageId = "${myDisplayName}_${timestamp}_${UUID.randomUUID()}"
                        val prefix = if (isVideo) "rec_video_" else "rec_file_"

                        val file = ChatHistoryManager.saveBytesToAtomicFile(activity, "${prefix}${timestamp}.dat", bytes)
                        val filePath = file?.absolutePath ?: uri.toString()
                        val cleanCaption = caption?.trim().orEmpty()
                        val summaryText = cleanCaption.ifEmpty { if (isVideo) "Видеозапись" else "Файл" }
                        val isNotes = NotesHelper.isNotesTarget(targetUser) || NotesHelper.isNotesTarget(activeDeviceAddress)

                        val msg = ChatMessage(summaryText, time, myDisplayName, true, null, timestamp, filePath, messageId)
                        msg.messageType = if (isVideo) ChatMessage.MessageType.VIDEO else ChatMessage.MessageType.FILE
                        msg.messageStatus = if (isNotes) MessageStatus.NONE else MessageStatus.SENT

                        ChatHistoryManager.saveMessage(activity, targetUser, msg)
                        if (isNotes) {
                            ChatListNotifier.notifyChanged()
                        } else {
                            val payloadStr = "$messageId:::$filePath"
                            val payload = payloadStr.toByteArray(java.nio.charset.StandardCharsets.UTF_8)
                            BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x0E.toByte(), payload)
                            if (cleanCaption.isNotEmpty()) {
                                val captionPayload = "${messageId}_cap:::$cleanCaption".toByteArray(java.nio.charset.StandardCharsets.UTF_8)
                                BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x01.toByte(), captionPayload)
                            }
                        }

                        activity.runOnUiThread {
                            chatAdapter?.addMessage(msg)
                            binding?.rvMessages?.scrollToPosition((chatAdapter?.itemCount ?: 1) - 1)
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        fun sendMusicTrack(track: TrackItem, caption: String? = null) {
            val targetUser = activeTargetUsername ?: return
            val targetAddr = if (!activeDeviceAddress.isNullOrEmpty()) activeDeviceAddress!! else targetUser
            val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val currentUserId = sharedPrefs.getString("current_user", "") ?: ""
            val myDisplayName = sharedPrefs.getString("${currentUserId}_name", currentUserId) ?: "Пользователь"

            activity.lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val timestamp = System.currentTimeMillis()
                    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
                    val messageId = "${myDisplayName}_${timestamp}_${UUID.randomUUID()}"

                    val summaryText = if (!caption.isNullOrBlank()) caption else "${track.artist} - ${track.title}"
                    val isNotes = NotesHelper.isNotesTarget(targetUser) || NotesHelper.isNotesTarget(activeDeviceAddress)

                    val msg = ChatMessage(summaryText, time, myDisplayName, true, null, timestamp, track.path, messageId)
                    msg.messageType = ChatMessage.MessageType.MUSIC
                    msg.trackTitle = track.title
                    msg.artistName = track.artist
                    msg.audioDuration = track.durationStr
                    msg.messageStatus = if (isNotes) MessageStatus.NONE else MessageStatus.SENT

                    ChatHistoryManager.saveMessage(activity, targetUser, msg)
                    if (isNotes) {
                        ChatListNotifier.notifyChanged()
                    } else {
                        val payloadStr = "$messageId:::${track.path}:::MUSIC:::${track.title}:::${track.artist}:::${track.durationStr}"
                        val payload = payloadStr.toByteArray(java.nio.charset.StandardCharsets.UTF_8)
                        BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x0E.toByte(), payload)
                    }

                    activity.runOnUiThread {
                        chatAdapter?.addMessage(msg)
                        binding?.rvMessages?.scrollToPosition((chatAdapter?.itemCount ?: 1) - 1)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        private fun showStickerPackBottomSheet(packId: String?, packName: String?) {
            val fallbackPaths = chatAdapter?.messages
                ?.asSequence()
                ?.filter { m ->
                    m != null && m.isSticker && (
                        (!packId.isNullOrEmpty() && packId == m.stickerPackId) ||
                            (!packName.isNullOrEmpty() && packName == m.stickerPackName)
                        )
                }
                ?.mapNotNull { it.imagePath }
                ?.filter { it.isNotBlank() && java.io.File(it).exists() }
                ?.distinct()
                ?.toList()
                .orEmpty()

            val targetAddr = if (!activeDeviceAddress.isNullOrEmpty()) activeDeviceAddress!! else (activeTargetUsername ?: "")
            val isConn = (targetAddr.isNotEmpty() && BluetoothConnectionManager.getInstance().isConnected(targetAddr)) ||
                BluetoothSocketHolder.isConnectedWith(activeDeviceAddress, activeTargetUsername)
            if (!packId.isNullOrBlank() &&
                com.messenger.prime.emoji.StickerManager.getPackById(activity, packId) == null &&
                com.messenger.prime.emoji.StickerManager.getReceivedPackById(activity, packId) == null &&
                isConn &&
                targetAddr.isNotEmpty()
            ) {
                activity.lifecycleScope.launch(Dispatchers.IO) {
                    BluetoothConnectionManager.getInstance().sendPacket(
                        targetAddr,
                        0x13.toByte(),
                        packId.toByteArray(Charsets.UTF_8)
                    )
                }
            }

            val sheet = com.messenger.prime.emoji.StickerPackBottomSheet.newInstance(
                packId = packId,
                packName = packName,
                fallbackPaths = fallbackPaths
            ) { stickerPath, pId, pName ->
                sendStickerFromEmbedded(stickerPath, pId, pName)
            }
            if (!activity.isFinishing && !activity.isDestroyed && !activity.supportFragmentManager.isStateSaved) {
                sheet.show(activity.supportFragmentManager, "StickerPackBottomSheet")
            }
        }

        private fun sendStickerFromEmbedded(stickerPath: String, packId: String, packName: String) {
            val targetUser = activeTargetUsername ?: return
            val targetAddr = if (!activeDeviceAddress.isNullOrEmpty()) activeDeviceAddress!! else targetUser
            val sp = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val currentUserId = sp.getString("current_user", "") ?: ""
            val myDisplayName = sp.getString("${currentUserId}_name", currentUserId) ?: "Пользователь"

            com.messenger.prime.emoji.StickerManager.addRecentSticker(activity, stickerPath)
            val isVideoSticker = stickerPath.endsWith(".mp4", ignoreCase = true) || stickerPath.endsWith(".webm", ignoreCase = true)
            val caption = "STICKER:$packId:$packName"

            activity.lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val file = java.io.File(stickerPath)
                    if (!file.exists()) return@launch

                    val pack = com.messenger.prime.emoji.StickerManager.getPackById(activity, packId)
                        ?: com.messenger.prime.emoji.StickerManager.getReceivedPackById(activity, packId)
                    if (pack != null) {
                        val syncSp = activity.getSharedPreferences("PrimeStickerSync", Context.MODE_PRIVATE)
                        val peerKey = targetAddr.ifEmpty { targetUser }
                        val prefKey = "synced_${peerKey}_$packId"
                        val sig = com.messenger.prime.emoji.StickerManager.getPackSignature(pack)
                        if (sig != syncSp.getString(prefKey, null)) {
                            val packPayload = com.messenger.prime.emoji.StickerManager.buildStickerPackPayload(activity, packId)
                            if (packPayload != null && packPayload.isNotEmpty()) {
                                BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x12.toByte(), packPayload)
                                syncSp.edit().putString(prefKey, sig).apply()
                            }
                        }
                    }

                    val rawBytes = file.readBytes()
                    if (rawBytes.isEmpty()) return@launch

                    val timestamp = System.currentTimeMillis()
                    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
                    val messageId = "${myDisplayName}_${timestamp}_${UUID.randomUUID()}"

                    val isNotes = NotesHelper.isNotesTarget(targetUser) || NotesHelper.isNotesTarget(activeDeviceAddress)
                    val msg = ChatMessage(caption, time, myDisplayName, true, null, timestamp, file.absolutePath, messageId)
                    msg.messageType = ChatMessage.MessageType.STICKER
                    msg.stickerPackId = packId
                    msg.stickerPackName = packName
                    msg.fileName = file.name
                    msg.fileSize = rawBytes.size.toLong()
                    if (isVideoSticker) {
                        msg.videoDuration = "0:03"
                    }
                    msg.messageStatus = if (isNotes) MessageStatus.NONE else MessageStatus.SENT

                    ChatHistoryManager.saveMessage(activity, targetUser, msg)

                    if (isNotes) {
                        ChatListNotifier.notifyChanged()
                    } else if (isVideoSticker) {
                        val header = "$messageId:::${file.name}:::${rawBytes.size}:::$caption:::DURATION:::0:03:::IS_VIDEO:::1:::MSG_TYPE:::STICKER:::HEADER_END:::"
                        val headerBytes = header.toByteArray(Charsets.UTF_8)
                        val fullPayload = ByteArray(headerBytes.size + rawBytes.size)
                        System.arraycopy(headerBytes, 0, fullPayload, 0, headerBytes.size)
                        System.arraycopy(rawBytes, 0, fullPayload, headerBytes.size, rawBytes.size)
                        BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x0E.toByte(), fullPayload)
                    } else {
                        val captionBytes = caption.toByteArray(Charsets.UTF_8)
                        val magic = "|PRM|".toByteArray(Charsets.UTF_8)
                        val capLen = captionBytes.size
                        val finalPhotoBytes = ByteArray(rawBytes.size + capLen + 4 + magic.size)
                        System.arraycopy(rawBytes, 0, finalPhotoBytes, 0, rawBytes.size)
                        System.arraycopy(captionBytes, 0, finalPhotoBytes, rawBytes.size, capLen)
                        finalPhotoBytes[finalPhotoBytes.size - 9] = (capLen shr 24).toByte()
                        finalPhotoBytes[finalPhotoBytes.size - 8] = (capLen shr 16).toByte()
                        finalPhotoBytes[finalPhotoBytes.size - 7] = (capLen shr 8).toByte()
                        finalPhotoBytes[finalPhotoBytes.size - 6] = capLen.toByte()
                        System.arraycopy(magic, 0, finalPhotoBytes, finalPhotoBytes.size - 5, magic.size)

                        val headerBytes = "$messageId:::".toByteArray(Charsets.UTF_8)
                        val fullPayload = ByteArray(headerBytes.size + finalPhotoBytes.size)
                        System.arraycopy(headerBytes, 0, fullPayload, 0, headerBytes.size)
                        System.arraycopy(finalPhotoBytes, 0, fullPayload, headerBytes.size, finalPhotoBytes.size)
                        BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x02.toByte(), fullPayload)
                    }

                    activity.runOnUiThread {
                        chatAdapter?.addMessage(msg)
                        binding?.rvMessages?.scrollToPosition((chatAdapter?.itemCount ?: 1) - 1)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        fun closeEmbeddedChat() {
            setEmbeddedChatBlurAutoUpdate(false)
            binding?.avatarFrameChatHeader?.let { AvatarFrameHelper.stopFrameRotation(it, resetAngle = true) }
            val prevUser = activeTargetUsername
            val prevAddr = activeDeviceAddress
            activeTargetUsername = null
            activeDeviceAddress = null
            if (prevAddr != null && prevAddr.equals(PrimeApplication.currentActiveChatAddress, ignoreCase = true)) {
                PrimeApplication.currentActiveChatAddress = null
            }
            if (prevUser != null && prevUser.equals(PrimeApplication.currentActiveChatName, ignoreCase = true)) {
                PrimeApplication.currentActiveChatName = null
            }
            autoRetryHandler.removeCallbacksAndMessages(null)
            BluetoothConnectionManager.getInstance().unregisterCallback(connectionCallback)
            container.visibility = View.GONE
            activity.binding.fContainerDetailChat.visibility = View.GONE
            activity.binding.blurRightPaneEmpty.visibility = View.VISIBLE
            activity.binding.vRightPaneWallpaper.visibility = View.VISIBLE
            activity.binding.vRightPaneWallpaper.updateThemeColors()
            activity.binding.vRightPaneWallpaper.startEntranceAnimation(60L)
        }

        fun onDestroy() {
            binding?.avatarFrameChatHeader?.let { AvatarFrameHelper.stopFrameRotation(it) }
            val prevUser = activeTargetUsername
            val prevAddr = activeDeviceAddress
            if (prevAddr != null && prevAddr.equals(PrimeApplication.currentActiveChatAddress, ignoreCase = true)) {
                PrimeApplication.currentActiveChatAddress = null
            }
            if (prevUser != null && prevUser.equals(PrimeApplication.currentActiveChatName, ignoreCase = true)) {
                PrimeApplication.currentActiveChatName = null
            }
            ChatListNotifier.removeListener(notifierListener)
            PrimeMusicManager.removeListener(this)
            autoRetryHandler.removeCallbacksAndMessages(null)
            BluetoothConnectionManager.getInstance().unregisterCallback(connectionCallback)
            binding = null
            chatAdapter = null
        }

        private var attachmentDialog: BottomSheetDialog? = null

        fun openAttachmentPanel() {
            val isNotes = NotesHelper.isNotesTarget(activeTargetUsername) || NotesHelper.isNotesTarget(activeDeviceAddress)
            val targetAddr = if (!activeDeviceAddress.isNullOrEmpty()) activeDeviceAddress!! else (activeTargetUsername ?: "")
            val isConnected = isNotes ||
                (targetAddr.isNotEmpty() && BluetoothConnectionManager.getInstance().isConnected(targetAddr)) ||
                BluetoothSocketHolder.isConnectedWith(activeDeviceAddress, activeTargetUsername)
            if (!isConnected) {
                PrimeNotification.show(activity, "Действие недоступно: нет подключения к собеседнику")
                binding?.btnAttach?.alpha = 0.4f
                attachmentDialog?.dismiss()
                return
            }
            if (attachmentDialog == null) {
                initAttachmentPanel()
            }
            attachmentDialog?.show()
        }

        private fun initAttachmentPanel() {
            if (attachmentDialog != null) return

            val dialog = BottomSheetDialog(activity, R.style.Theme_Prime_BottomSheetDialog)
            val inflater = LayoutInflater.from(activity)
            val dialogView = inflater.inflate(R.layout.layout_attachment_panel, null)
            dialog.setContentView(dialogView)

            val layoutAttachmentPanel = dialogView.findViewById<View>(R.id.layoutAttachmentPanel)
            if (layoutAttachmentPanel != null) {
                val basePadBottom = (10 * activity.resources.displayMetrics.density).toInt()
                ViewCompat.setOnApplyWindowInsetsListener(layoutAttachmentPanel) { v, insets ->
                    val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                    val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
                    val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
                    val safeBottom = maxOf(sysBars.bottom, cutout.bottom, ime.bottom)
                    v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, basePadBottom + safeBottom)
                    insets
                }
                ViewCompat.requestApplyInsets(layoutAttachmentPanel)
            }

            dialog.setOnShowListener {
                val bottomSheetView = dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                if (bottomSheetView != null) {
                    bottomSheetView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    val lp = bottomSheetView.layoutParams
                    if (lp != null) {
                        lp.height = ViewGroup.LayoutParams.MATCH_PARENT
                        bottomSheetView.layoutParams = lp
                    }
                    val behavior = BottomSheetBehavior.from(bottomSheetView)
                    behavior.state = BottomSheetBehavior.STATE_EXPANDED
                    behavior.skipCollapsed = true
                    behavior.isFitToContents = false
                    behavior.expandedOffset = 0
                }
                if (layoutAttachmentPanel is eightbitlab.com.blurview.BlurView) {
                    val activityRoot = activity.window.decorView.findViewById<ViewGroup>(android.R.id.content)
                        ?: (activity.window.decorView as? ViewGroup)
                    if (activityRoot != null) {
                        layoutAttachmentPanel.setupBlur(
                            activityRoot,
                            18f,
                            getDefaultBlurOverlayColor(activity),
                            activity.window.decorView.background
                        )
                        layoutAttachmentPanel.post {
                            if (dialog.isShowing) {
                                setBlurAutoUpdateSafe(layoutAttachmentPanel, true)
                                layoutAttachmentPanel.invalidate()
                            }
                        }
                    }
                }
            }

            if (dialog.window != null) {
                dialog.window?.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                dialog.window?.setDimAmount(0.5f)
            }

            fun checkConn(): Boolean {
                val isNotes = NotesHelper.isNotesTarget(activeTargetUsername) || NotesHelper.isNotesTarget(activeDeviceAddress)
                if (isNotes) return true
                val targetAddr = if (!activeDeviceAddress.isNullOrEmpty()) activeDeviceAddress!! else (activeTargetUsername ?: "")
                val isConn = (targetAddr.isNotEmpty() && BluetoothConnectionManager.getInstance().isConnected(targetAddr)) ||
                    BluetoothSocketHolder.isConnectedWith(activeDeviceAddress, activeTargetUsername)
                if (!isConn) {
                    PrimeNotification.show(activity, "Действие недоступно: нет подключения к собеседнику")
                    dialog.dismiss()
                    return false
                }
                return true
            }

            val btnOpenSystemGallery = dialogView.findViewById<View>(R.id.btnOpenSystemGallery)
            btnOpenSystemGallery?.setOnClickListener {
                if (!checkConn()) return@setOnClickListener
                dialog.dismiss()
                activity.pickEmbeddedImageLauncher.launch("image/*")
            }

            val btnOpenSystemFiles = dialogView.findViewById<View>(R.id.btnOpenSystemFileManager)
            btnOpenSystemFiles?.setOnClickListener {
                if (!checkConn()) return@setOnClickListener
                dialog.dismiss()
                activity.pickEmbeddedFileLauncher.launch("*/*")
            }

            val layoutModePhoto = dialogView.findViewById<View>(R.id.layoutModePhoto)
            val layoutModeFiles = dialogView.findViewById<View>(R.id.layoutModeFiles)
            val layoutModeMusic = dialogView.findViewById<View>(R.id.layoutModeMusic)
            val layoutModeChecklist = dialogView.findViewById<View>(R.id.layoutModeChecklist)

            val layoutSectionPhoto = dialogView.findViewById<View>(R.id.layoutSectionPhoto)
            val layoutSectionFiles = dialogView.findViewById<View>(R.id.layoutSectionFiles)
            val layoutSectionMusic = dialogView.findViewById<View>(R.id.layoutSectionMusic)
            val layoutSectionChecklist = dialogView.findViewById<View>(R.id.layoutSectionChecklist)

            val tvGalleryEmpty = dialogView.findViewById<TextView>(R.id.tvGalleryEmpty)
            val tvFilesEmpty = dialogView.findViewById<TextView>(R.id.tvFilesEmpty)
            tvGalleryEmpty?.text = "Выберите фото через системную галерею"
            tvGalleryEmpty?.visibility = View.VISIBLE
            tvFilesEmpty?.text = "Откройте файловый менеджер"
            tvFilesEmpty?.visibility = View.VISIBLE

            val rvMusicGrid = dialogView.findViewById<RecyclerView>(R.id.rvMusicGrid)
            val btnMusicTabDevice = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnMusicTabDevice)
            val btnMusicTabSaved = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnMusicTabSaved)
            val btnOpenSystemAudioPicker = dialogView.findViewById<View>(R.id.btnOpenSystemAudioPicker)
            val tvMusicEmpty = dialogView.findViewById<TextView>(R.id.tvMusicEmpty)

            val vModePhotoBg = dialogView.findViewById<View>(R.id.vModePhotoBg)
            val vModeFilesBg = dialogView.findViewById<View>(R.id.vModeFilesBg)
            val vModeMusicBg = dialogView.findViewById<View>(R.id.vModeMusicBg)
            val vModeChecklistBg = dialogView.findViewById<View>(R.id.vModeChecklistBg)

            val tvModePhotoLabel = dialogView.findViewById<TextView>(R.id.tvModePhotoLabel)
            val tvModeFilesLabel = dialogView.findViewById<TextView>(R.id.tvModeFilesLabel)
            val tvModeMusicLabel = dialogView.findViewById<TextView>(R.id.tvModeMusicLabel)
            val tvModeChecklistLabel = dialogView.findViewById<TextView>(R.id.tvModeChecklistLabel)

            val ivModePhotoIcon = dialogView.findViewById<ImageView>(R.id.ivModePhotoIcon)
            val ivModeFilesIcon = dialogView.findViewById<ImageView>(R.id.ivModeFilesIcon)
            val ivModeMusicIcon = dialogView.findViewById<ImageView>(R.id.ivModeMusicIcon)
            val ivModeChecklistIcon = dialogView.findViewById<ImageView>(R.id.ivModeChecklistIcon)

            var activeMode = 0
            val layoutConfirmContainer = dialogView.findViewById<View>(R.id.layoutConfirmContainer)
            val tvConfirmBadgeCounter = dialogView.findViewById<TextView>(R.id.tvConfirmBadgeCounter)
            val btnConfirmAttachment = dialogView.findViewById<com.google.android.material.floatingactionbutton.FloatingActionButton>(R.id.btnConfirmAttachment)

            var musicCount = 0
            var checklistController: ChecklistComposerController? = null

            fun updateConfirmUi() {
                val count = when (activeMode) {
                    2 -> musicCount
                    3 -> checklistController?.getValidItemCount() ?: 0
                    else -> 0
                }
                if (count > 0) {
                    val accentCol = ColorAccentManager.getCurrentAccentColor(activity)
                    btnConfirmAttachment?.backgroundTintList = ColorStateList.valueOf(accentCol)
                    tvConfirmBadgeCounter?.setTextColor(accentCol)
                    tvConfirmBadgeCounter?.text = count.toString()
                    layoutConfirmContainer?.visibility = View.VISIBLE
                } else {
                    layoutConfirmContainer?.visibility = View.GONE
                }
            }

            checklistController = ChecklistComposerController(activity, dialogView) {
                if (activeMode == 3) updateConfirmUi()
            }

            fun switchMode(mode: Int) {
                activeMode = mode
                layoutSectionPhoto?.visibility = if (mode == 0) View.VISIBLE else View.GONE
                layoutSectionFiles?.visibility = if (mode == 1) View.VISIBLE else View.GONE
                layoutSectionMusic?.visibility = if (mode == 2) View.VISIBLE else View.GONE
                layoutSectionChecklist?.visibility = if (mode == 3) View.VISIBLE else View.GONE

                vModePhotoBg?.setBackgroundResource(if (mode == 0) R.drawable.bg_circular_mode_active else R.drawable.bg_circular_mode_idle)
                vModeFilesBg?.setBackgroundResource(if (mode == 1) R.drawable.bg_circular_mode_active else R.drawable.bg_circular_mode_idle)
                vModeMusicBg?.setBackgroundResource(if (mode == 2) R.drawable.bg_circular_mode_active else R.drawable.bg_circular_mode_idle)
                vModeChecklistBg?.setBackgroundResource(if (mode == 3) R.drawable.bg_circular_mode_active else R.drawable.bg_circular_mode_idle)

                val activeCol = ColorAccentManager.getCurrentAccentColor(activity)
                val idleCol = ContextCompat.getColor(activity, R.color.prime_text_secondary)

                tvModePhotoLabel?.setTextColor(if (mode == 0) activeCol else idleCol)
                tvModeFilesLabel?.setTextColor(if (mode == 1) activeCol else idleCol)
                tvModeMusicLabel?.setTextColor(if (mode == 2) activeCol else idleCol)
                tvModeChecklistLabel?.setTextColor(if (mode == 3) activeCol else idleCol)

                val whiteList = ColorStateList.valueOf(android.graphics.Color.WHITE)
                val idleList = ColorStateList.valueOf(idleCol)

                ivModePhotoIcon?.imageTintList = if (mode == 0) whiteList else idleList
                ivModeFilesIcon?.imageTintList = if (mode == 1) whiteList else idleList
                ivModeMusicIcon?.imageTintList = if (mode == 2) whiteList else idleList
                ivModeChecklistIcon?.imageTintList = if (mode == 3) whiteList else idleList

                if (mode == 3) {
                    checklistController.refreshStyleUi()
                }
                updateConfirmUi()
            }

            rvMusicGrid?.layoutManager = LinearLayoutManager(activity)
            val musicAdapter = MusicTrackAdapter(
                tracks = emptyList(),
                onTrackClick = { track ->
                    sendMusicTrack(track, null)
                    dialog.dismiss()
                },
                onSelectionChanged = { count ->
                    musicCount = count
                    updateConfirmUi()
                }
            )
            rvMusicGrid?.adapter = musicAdapter
            if (rvMusicGrid != null) {
                musicAdapter.attachDragSelect(rvMusicGrid)
            }

            btnConfirmAttachment?.setOnClickListener {
                if (!checkConn()) return@setOnClickListener
                if (activeMode == 3) {
                    val checklistText = checklistController.buildChecklistText()
                    if (checklistText.isNullOrEmpty()) {
                        PrimeNotification.show(activity, "Добавьте хотя бы один пункт")
                        return@setOnClickListener
                    }
                    sendTextMessage(checklistText)
                    checklistController.reset()
                    dialog.dismiss()
                    return@setOnClickListener
                }
                val selected = musicAdapter.getSelectedItems()
                if (selected.isNotEmpty()) {
                    selected.forEach { sendMusicTrack(it, null) }
                    musicAdapter.clearSelection()
                    dialog.dismiss()
                }
            }

            fun loadMusicTab(tab: Int) {
                val accentCol = ColorAccentManager.getCurrentAccentColor(activity)
                val accentList = ColorStateList.valueOf(accentCol)
                val searchBgList = ColorStateList.valueOf(ContextCompat.getColor(activity, R.color.prime_search_bg))

                if (tab == 0) {
                    btnMusicTabDevice?.backgroundTintList = accentList
                    btnMusicTabDevice?.setTextColor(android.graphics.Color.WHITE)
                    btnMusicTabSaved?.backgroundTintList = searchBgList
                    btnMusicTabSaved?.setTextColor(accentCol)

                    activity.lifecycleScope.launch(Dispatchers.IO) {
                        val tracks = PrimeMusicManager.getDeviceTracks(activity)
                        activity.runOnUiThread {
                            musicAdapter.updateTracks(tracks)
                            tvMusicEmpty?.visibility = if (tracks.isEmpty()) View.VISIBLE else View.GONE
                        }
                    }
                } else {
                    btnMusicTabSaved?.backgroundTintList = accentList
                    btnMusicTabSaved?.setTextColor(android.graphics.Color.WHITE)
                    btnMusicTabDevice?.backgroundTintList = searchBgList
                    btnMusicTabDevice?.setTextColor(accentCol)

                    activity.lifecycleScope.launch(Dispatchers.IO) {
                        val tracks = PrimeMusicManager.getSavedTracks(activity)
                        activity.runOnUiThread {
                            musicAdapter.updateTracks(tracks)
                            tvMusicEmpty?.visibility = if (tracks.isEmpty()) View.VISIBLE else View.GONE
                        }
                    }
                }
            }

            btnMusicTabDevice?.setOnClickListener { loadMusicTab(0) }
            btnMusicTabSaved?.setOnClickListener { loadMusicTab(1) }

            layoutModePhoto?.setOnClickListener { switchMode(0) }
            layoutModeFiles?.setOnClickListener { switchMode(1) }
            layoutModeMusic?.setOnClickListener {
                switchMode(2)
                loadMusicTab(0)
            }
            layoutModeChecklist?.setOnClickListener { switchMode(3) }

            btnOpenSystemAudioPicker?.setOnClickListener {
                if (!checkConn()) return@setOnClickListener
                dialog.dismiss()
                activity.pickEmbeddedFileLauncher.launch("audio/*")
            }

            dialog.setOnDismissListener {
                setBlurAutoUpdateSafe(layoutAttachmentPanel, false)
                musicAdapter.clearSelection()
                checklistController?.reset()
            }

            switchMode(0)

            attachmentDialog = dialog
        }

        fun applyInsets(topInset: Int = activity.topInsetPx, bottomInset: Int = activity.bottomInsetPx) {
            val b = binding ?: return
            activity.runOnUiThread {
                val density = activity.resources.displayMetrics.density

                val rootInsets = ViewCompat.getRootWindowInsets(activity.window.decorView)
                val systemBars = rootInsets?.getInsets(WindowInsetsCompat.Type.systemBars())
                val cutouts = rootInsets?.getInsets(WindowInsetsCompat.Type.displayCutout())
                val ime = rootInsets?.getInsets(WindowInsetsCompat.Type.ime())

                val statusBarTop = maxOf(
                    topInset,
                    systemBars?.top ?: 0,
                    cutouts?.top ?: 0,
                    activity.getSystemStatusBarHeight(activity)
                )

                val navBarBottom = maxOf(
                    bottomInset,
                    systemBars?.bottom ?: 0,
                    cutouts?.bottom ?: 0,
                    ime?.bottom ?: 0,
                    activity.getSystemNavigationBarHeight(activity)
                )

                val headerLp = b.layoutHeader.layoutParams as? ViewGroup.MarginLayoutParams
                if (headerLp != null) {
                    val targetHeaderTop = statusBarTop + (8 * density).toInt()
                    if (headerLp.topMargin != targetHeaderTop) {
                        headerLp.topMargin = targetHeaderTop
                        b.layoutHeader.layoutParams = headerLp
                    }
                }

                val bottomLp = b.bottomContainer.layoutParams as? ViewGroup.MarginLayoutParams
                if (bottomLp != null) {
                    val targetBottom = navBarBottom + (8 * density).toInt()
                    if (bottomLp.bottomMargin != targetBottom) {
                        bottomLp.bottomMargin = targetBottom
                        b.bottomContainer.layoutParams = bottomLp
                    }
                }

                val dateLp = b.blurFloatingDate.layoutParams as? ViewGroup.MarginLayoutParams
                if (dateLp != null) {
                    val targetDateTop = (8 * density).toInt()
                    if (dateLp.topMargin != targetDateTop) {
                        dateLp.topMargin = targetDateTop
                        b.blurFloatingDate.layoutParams = dateLp
                    }
                }

                val topPadding = statusBarTop + (72 * density).toInt()
                val bottomPadding = navBarBottom + (72 * density).toInt()
                if (b.rvMessages.paddingTop != topPadding || b.rvMessages.paddingBottom != bottomPadding) {
                    b.rvMessages.setPadding(
                        (8 * density).toInt(),
                        topPadding,
                        (8 * density).toInt(),
                        bottomPadding
                    )
                }
            }
        }

        private var isMusicIslandVisible = false

        private fun setupMusicIsland(b: ActivityChatPersonContentBinding) {
            b.tvMusicIslandTitle.isSelected = true

            b.btnMusicIslandPlayPause.setOnClickListener {
                PrimeMusicManager.togglePlayPause(activity)
            }

            b.btnMusicIslandClose.setOnClickListener {
                PrimeMusicManager.stopAndReleasePlayer(activity)
                hideMusicIsland(b)
            }

            b.layoutMusicIsland.setOnClickListener {
                val track = PrimeMusicManager.getCurrentTrack()
                if (track != null) {
                    PrimeMusicPlayerDialog(activity).show(null, PrimeMusicManager.getCurrentPlaylist(), PrimeMusicManager.activeSourceChat)
                }
            }

            PrimeMusicManager.addListener(this)
        }

        private fun showMusicIsland(b: ActivityChatPersonContentBinding) {
            if (isMusicIslandVisible) return
            isMusicIslandVisible = true

            b.layoutMusicIsland.visibility = View.VISIBLE
            setBlurAutoUpdateSafe(b.layoutMusicIsland, true)
            b.layoutMusicIsland.translationY = -80f
            b.layoutMusicIsland.alpha = 0f

            b.layoutMusicIsland.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(350)
                .setInterpolator(android.view.animation.OvershootInterpolator(1.1f))
                .start()
        }

        private fun hideMusicIsland(b: ActivityChatPersonContentBinding) {
            if (!isMusicIslandVisible) return
            isMusicIslandVisible = false

            b.layoutMusicIsland.animate()
                .translationY(-80f)
                .alpha(0f)
                .setDuration(280)
                .setInterpolator(android.view.animation.AccelerateInterpolator())
                .withEndAction {
                    b.layoutMusicIsland.visibility = View.GONE
                    setBlurAutoUpdateSafe(b.layoutMusicIsland, false)
                }
                .start()
        }

        override fun onTrackChanged(track: TrackItem?) {
            activity.runOnUiThread {
                val b = binding ?: return@runOnUiThread
                if (track != null) {
                    b.tvMusicIslandTitle.text = "${track.artist} - ${track.title}"
                    b.tvMusicIslandTime.text = "0:00"

                    showMusicIsland(b)
                } else {
                    hideMusicIsland(b)
                }
            }
        }

        override fun onPlaybackStateChanged(isPlaying: Boolean) {
            activity.runOnUiThread {
                val b = binding ?: return@runOnUiThread
                b.btnMusicIslandPlayPause.setImageResource(if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play)
            }
        }

        override fun onProgressUpdated(positionMs: Long, durationMs: Long) {
            activity.runOnUiThread {
                val b = binding ?: return@runOnUiThread
                if (isMusicIslandVisible) {
                    b.tvMusicIslandTime.text = PrimeMusicManager.formatDuration(positionMs)
                }
            }
        }

        private fun applyEmbeddedChatBlurAppearance(b: ActivityChatPersonContentBinding) {
            val sp = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val headerStyle = sp.getString("settings_chat_header_style", "block") ?: "block"
            val isNoBlock = headerStyle == "no_block"
            val topBarRadiusDp = sp.getInt("settings_top_bar_radius_dp", 24)
            val bottomBarRadiusDp = sp.getInt("settings_bottom_bar_radius_dp", 24)
            val density = activity.resources.displayMetrics.density
            val topRadiusPx = topBarRadiusDp * density
            val bottomRadiusPx = bottomBarRadiusDp * density
            val m3eChatShapesEnabled = sp.getBoolean("m3e_shapes_chat_enabled", true)

            val headerIslands = listOf(
                b.layoutHeaderBackIsland,
                b.layoutHeaderInfoIsland,
                b.layoutHeaderNotesIsland
            )
            for (island in headerIslands) {
                if (isNoBlock && (island == b.layoutHeaderBackIsland || island == b.layoutHeaderInfoIsland)) {
                    island.setBlurEnabled(false)
                    island.setOverlayColor(android.graphics.Color.TRANSPARENT)
                    island.background = null
                    island.elevation = 4f * density
                    island.outlineProvider = null
                    island.clipToOutline = false
                } else if (m3eChatShapesEnabled &&
                    (island == b.layoutHeaderBackIsland || island == b.layoutHeaderNotesIsland) &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    island.setBlurEnabled(true)
                    island.setOverlayColor(getDefaultBlurOverlayColor(activity))
                    island.setBackgroundResource(R.drawable.bg_floating_island)
                    applyBlurIntensity(island, 18f)
                    island.applyM3EShape(
                        if (island == b.layoutHeaderBackIsland) com.messenger.prime.shapes.M3EShapes.flower
                        else com.messenger.prime.shapes.M3EShapes.cookie6Sided
                    )
                } else {
                    island.setBlurEnabled(true)
                    island.setOverlayColor(getDefaultBlurOverlayColor(activity))
                    island.setBackgroundResource(R.drawable.bg_floating_island)
                    applyBlurIntensity(island, 18f)
                    island.elevation = 4f * density
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        island.outlineAmbientShadowColor = android.graphics.Color.BLACK
                        island.outlineSpotShadowColor = android.graphics.Color.BLACK
                    }
                    island.clipToOutline = true
                    island.outlineProvider = object : android.view.ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: android.graphics.Outline) {
                            if (view.width > 0 && view.height > 0) {
                                outline.setRoundRect(0, 0, view.width, view.height, topRadiusPx)
                            }
                        }
                    }
                    (island.background as? GradientDrawable)?.let { gd ->
                        (gd.mutate() as? GradientDrawable)?.cornerRadius = topRadiusPx
                    }
                    island.invalidateOutline()
                }
            }

            applyBlurIntensity(b.blurVideoRecord, 16f)

            val bodyBlurViews = listOf(
                b.blurInputEt,
                b.blurInputAttach,
                b.blurInputSend,
                b.layoutActionIsland,
                b.layoutPinnedMessageBar,
                b.layoutInChatSearchBar,
                b.layoutReplyBar,
                b.layoutEditBar,
                b.layoutMusicIsland,
                b.layoutVideoNoteIsland,
                b.layoutVideoSpeedMenuBlur,
                b.blurFloatingDate,
                b.blurPullIndicatorCard,
                b.layoutSwipeRightIndicator,
                b.layoutVideoCenterControls,
                b.blurEmojiPanel,
                b.layoutNotesEmptyState
            )
            for (bv in bodyBlurViews) {
                applyBlurIntensity(bv, if (bv == b.layoutActionIsland) 20f else 18f)
                if (m3eChatShapesEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (bv == b.blurInputAttach) {
                        bv.applyM3EShape(com.messenger.prime.shapes.M3EShapes.cookie6Sided)
                        continue
                    } else if (bv == b.blurInputSend) {
                        bv.applyM3EShape(com.messenger.prime.shapes.M3EShapes.verySunny)
                        continue
                    }
                }
                if (bv != b.blurEmojiPanel) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        bv.outlineAmbientShadowColor = android.graphics.Color.BLACK
                        bv.outlineSpotShadowColor = android.graphics.Color.BLACK
                    }
                    bv.clipToOutline = true
                    bv.outlineProvider = object : android.view.ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: android.graphics.Outline) {
                            if (view.width > 0 && view.height > 0) {
                                outline.setRoundRect(0, 0, view.width, view.height, bottomRadiusPx)
                            }
                        }
                    }
                    (bv.background as? GradientDrawable)?.let { gd ->
                        (gd.mutate() as? GradientDrawable)?.cornerRadius = bottomRadiusPx
                    }
                    bv.invalidateOutline()
                }
            }

            applyBlurIntensity(b.fabScrollToBottom, 18f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                b.fabScrollToBottom.outlineAmbientShadowColor = android.graphics.Color.BLACK
                b.fabScrollToBottom.outlineSpotShadowColor = android.graphics.Color.BLACK
            }
            b.fabScrollToBottom.clipToOutline = true
            b.fabScrollToBottom.outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    if (view.width > 0 && view.height > 0) {
                        val r = minOf(view.width, view.height) / 2f
                        outline.setRoundRect(0, 0, view.width, view.height, r)
                    }
                }
            }
            (b.fabScrollToBottom.background as? GradientDrawable)?.let { gd ->
                (gd.mutate() as? GradientDrawable)?.cornerRadius = 23f * density
            }
            b.fabScrollToBottom.invalidateOutline()
        }

        private fun setEmbeddedChatBlurAutoUpdate(enabled: Boolean) {
            val b = binding ?: return
            val sp = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val isNoBlock = (sp.getString("settings_chat_header_style", "block") ?: "block") == "no_block"
            val blurViews = listOf(
                b.layoutHeaderBackIsland,
                b.layoutHeaderInfoIsland,
                b.layoutHeaderNotesIsland,
                b.blurInputEt,
                b.blurInputAttach,
                b.blurInputSend,
                b.layoutActionIsland,
                b.layoutPinnedMessageBar,
                b.layoutInChatSearchBar,
                b.layoutReplyBar,
                b.layoutEditBar,
                b.layoutMusicIsland,
                b.layoutVideoNoteIsland,
                b.blurEmojiPanel,
                b.blurFloatingDate,
                b.fabScrollToBottom,
                b.layoutSwipeRightIndicator,
                b.layoutVideoCenterControls,
                b.layoutNotesEmptyState
            )
            for (bv in blurViews) {
                if (isNoBlock && (bv == b.layoutHeaderBackIsland || bv == b.layoutHeaderInfoIsland)) {
                    continue
                }
                setBlurAutoUpdateSafe(bv, enabled && bv.visibility == View.VISIBLE)
            }
            setBlurAutoUpdateSafe(
                b.blurPullIndicatorCard,
                enabled && b.layoutPullIndicator.visibility == View.VISIBLE
            )
        }

        private fun setupEmbeddedView(b: ActivityChatPersonContentBinding) {
            b.btnBack.visibility = View.GONE
            b.btnCloseEmbeddedChat.visibility = View.VISIBLE
            b.btnCloseEmbeddedChat.setOnClickListener {
                closeEmbeddedChat()
            }

            val rootTarget: ViewGroup = b.chatRoot
            val overlayColor = getDefaultBlurOverlayColor(activity)
            val windowBg = activity.window?.decorView?.background
                ?: ContextCompat.getDrawable(activity, R.color.prime_base)
            val sp = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val isNoBlock = (sp.getString("settings_chat_header_style", "block") ?: "block") == "no_block"

            val allBlurViews = listOf(
                b.layoutHeaderBackIsland,
                b.layoutHeaderInfoIsland,
                b.layoutHeaderNotesIsland,
                b.blurInputEt,
                b.blurInputAttach,
                b.blurInputSend,
                b.layoutMusicIsland,
                b.layoutVideoNoteIsland,
                b.layoutVideoSpeedMenuBlur,
                b.blurVideoRecord,
                b.layoutActionIsland,
                b.layoutPinnedMessageBar,
                b.layoutInChatSearchBar,
                b.layoutReplyBar,
                b.layoutEditBar,
                b.blurEmojiPanel,
                b.layoutNotesEmptyState,
                b.blurFloatingDate,
                b.fabScrollToBottom,
                b.blurPullIndicatorCard,
                b.layoutSwipeRightIndicator,
                b.layoutVideoCenterControls
            )
            for (bv in allBlurViews) {
                if (isNoBlock && (bv == b.layoutHeaderBackIsland || bv == b.layoutHeaderInfoIsland)) {
                    bv.setBlurEnabled(false)
                    bv.setOverlayColor(android.graphics.Color.TRANSPARENT)
                    bv.background = null
                } else {
                    val radius = when (bv) {
                        b.layoutActionIsland -> 20f
                        b.blurVideoRecord -> 16f
                        else -> 18f
                    }
                    bv.setupBlur(
                        rootView = rootTarget,
                        blurRadius = radius,
                        tintColor = overlayColor,
                        frameClearDrawable = windowBg
                    )
                }
            }
            applyEmbeddedChatBlurAppearance(b)

            // Ensure inner action buttons never draw an extra background inside BlurViews
            listOf(b.btnCloseEmbeddedChat, b.btnAttach, b.btnSend, b.btnVoiceVideoNote).forEach { btn ->
                btn.outlineProvider = null
                btn.clipToOutline = false
                btn.elevation = 0f
                btn.background = null
            }

            b.btnCancelSendingProgress.setOnClickListener {
                val target = activeDeviceAddress ?: activeTargetUsername ?: return@setOnClickListener
                BluetoothConnectionManager.getInstance().cancelCurrentMediaSend(target)
                b.layoutSendingProgress.visibility = View.GONE
                if (b.layoutPendingAttachment.visibility != View.VISIBLE) {
                    b.layoutActionIsland.visibility = View.GONE
                    setBlurAutoUpdateSafe(b.layoutActionIsland, false)
                }
            }

            setupMusicIsland(b)

            ViewCompat.setOnApplyWindowInsetsListener(b.chatRoot) { _, insets ->
                val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                applyInsets(systemBars.top, systemBars.bottom)
                insets
            }
            ViewCompat.requestApplyInsets(b.chatRoot)
            applyInsets()
        }

        private fun exitEditMode() {
            isEditMode = false
            editingMessageId = null
            binding?.layoutEditBar?.visibility = View.GONE
            setBlurAutoUpdateSafe(binding?.layoutEditBar, false)
        }

        private fun cancelReply() {
            replyingToMessage = null
            replyingToAttachmentIndex = -1
            binding?.ivReplyBarThumb?.visibility = View.GONE
            binding?.layoutReplyBar?.visibility = View.GONE
            setBlurAutoUpdateSafe(binding?.layoutReplyBar, false)
        }

        override fun onSelectMessage(message: ChatMessage?, position: Int) {}
        override fun onSelectionChanged(selectedCount: Int) {}
        override fun onExpandReactions(message: ChatMessage?, anchorView: View?, position: Int) {
            val isNotes = NotesHelper.isNotesTarget(activeTargetUsername) || NotesHelper.isNotesTarget(activeDeviceAddress)
            if (isNotes) return
            if (message != null && anchorView != null && chatAdapter != null) {
                chatAdapter?.showExpandedReactionsPopup(anchorView, message, position)
            }
        }

        override fun onEditMessage(message: ChatMessage?, position: Int) {
            if (message == null) return
            val initialText = if (message.isRichFormatted) NotesHelper.stripFormattingTags(message.text) else (message.text ?: "")
            isEditMode = true
            editingMessageId = message.messageId
            binding?.layoutEditBar?.visibility = View.VISIBLE
            setBlurAutoUpdateSafe(binding?.layoutEditBar, true)
            binding?.tvEditBarTitle?.text = initialText
            binding?.etMessage?.setText(initialText)
            binding?.etMessage?.setSelection(binding?.etMessage?.text?.length ?: 0)
        }

        override fun onDeleteMessage(message: ChatMessage?, position: Int) {
            if (message == null) return
            val msgId = message.messageId ?: return
            val user = activeTargetUsername ?: return
            val targetAddr = if (!activeDeviceAddress.isNullOrEmpty()) activeDeviceAddress!! else user
            val isNotes = NotesHelper.isNotesTarget(user) || NotesHelper.isNotesTarget(activeDeviceAddress)

            val currentHistory = ChatHistoryManager.loadMessages(activity, user).toMutableList()
            currentHistory.removeAll { it.messageId == msgId }
            ChatHistoryManager.saveHistoryList(activity, user, currentHistory)
            ChatHistoryManager.removePinnedMessage(activity, user, msgId)
            chatAdapter?.setMessages(currentHistory)

            if (isNotes) {
                ChatListNotifier.notifyChanged()
                PrimeNotification.show(activity, "Заметка удалена")
            } else {
                BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x0B.toByte(), msgId.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
                PrimeNotification.show(activity, "Сообщение удалено")
            }
        }

        override fun onQuickReaction(message: ChatMessage?, reaction: String?, position: Int) {
            if (message == null) return
            val user = activeTargetUsername ?: return
            val isNotes = NotesHelper.isNotesTarget(user) || NotesHelper.isNotesTarget(activeDeviceAddress)
            if (isNotes) return
            val targetAddr = if (!activeDeviceAddress.isNullOrEmpty()) activeDeviceAddress!! else user
            val msgId = message.messageId ?: return

            val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val currentUser = sharedPrefs.getString("current_user", "") ?: ""
            val myDisplayName = sharedPrefs.getString("${currentUser}_name", null)
                ?: sharedPrefs.getString("my_name", null)
                ?: sharedPrefs.getString("my_local_name", null)
                ?: currentUser.ifEmpty { "Пользователь" }

            val existingReaction = message.getReactionForUser(myDisplayName)
            val finalReaction = if (reaction != null && reaction.equals(existingReaction, ignoreCase = true)) null else reaction

            message.setReactionForUser(myDisplayName, finalReaction)
            chatAdapter?.updateMessageReactionById(msgId, finalReaction, myDisplayName)

            val currentHistory = ChatHistoryManager.loadMessages(activity, user).toMutableList()
            for (m in currentHistory) {
                if (m.messageId == msgId) {
                    m.setReactionForUser(myDisplayName, finalReaction)
                    break
                }
            }
            ChatHistoryManager.saveHistoryList(activity, user, currentHistory)
            if (!targetAddr.equals(user, ignoreCase = true)) {
                ChatHistoryManager.saveHistoryList(activity, targetAddr, currentHistory)
            }

            val rxPayload = "$msgId:::${finalReaction ?: "REMOVE"}:::$myDisplayName"
            BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x0D.toByte(), rxPayload.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
            ChatListNotifier.notifyChanged()
        }

        private fun showClearHistoryDialog() {
            val user = activeTargetUsername ?: return
            val targetAddr = if (!activeDeviceAddress.isNullOrEmpty()) activeDeviceAddress!! else user

            PrimeBlurDialog.show(
                activity = activity,
                title = "Очистить историю?",
                message = "Вы уверены, что хотите полностью удалить историю сообщений с $user?",
                positiveText = "Удалить",
                negativeText = "Отмена",
                isPositiveDanger = true,
                onPositive = {
                    ChatHistoryManager.deleteHistoryCompletely(activity, user, targetAddr)
                    chatAdapter?.setMessages(emptyList())
                    PrimeNotification.show(activity, "История сообщений очищена")
                }
            )
        }

        override fun onReplyMessage(message: ChatMessage?, position: Int) {
            if (message == null) return
            replyingToMessage = message
            replyingToAttachmentIndex = -1
            binding?.ivReplyBarThumb?.visibility = View.GONE
            binding?.layoutReplyBar?.visibility = View.VISIBLE
            setBlurAutoUpdateSafe(binding?.layoutReplyBar, true)
            binding?.tvReplyBarTitle?.text = message.senderLogin ?: "Собеседник"
            val text = if (message.isVideoNote || (message.text != null && (message.text.startsWith("VIDEO_NOTE:") || message.text.startsWith("vn_")))) {
                "Видеосообщение"
            } else {
                message.text ?: "Медиафайл"
            }
            binding?.tvReplyBarText?.text = text
        }

        override fun onReplyToAttachment(message: ChatMessage?, attachmentIndex: Int, position: Int) {
            if (message == null) return
            val items = message.mediaItems
            if (items == null || attachmentIndex < 0 || attachmentIndex >= items.size) {
                onReplyMessage(message, position)
                return
            }
            replyingToMessage = message
            replyingToAttachmentIndex = attachmentIndex
            binding?.layoutReplyBar?.visibility = View.VISIBLE
            setBlurAutoUpdateSafe(binding?.layoutReplyBar, true)
            binding?.tvReplyBarTitle?.text = message.senderLogin ?: "Собеседник"
            binding?.tvReplyBarText?.text = message.getMediaItemSummary(attachmentIndex)
            val thumbView = binding?.ivReplyBarThumb
            if (thumbView != null) {
                val mi = items[attachmentIndex]
                if (!mi.path.isNullOrEmpty()) {
                    thumbView.visibility = View.VISIBLE
                    val file = java.io.File(mi.path)
                    val uri = if (mi.path.startsWith("content://") || mi.path.startsWith("file://") || mi.path.startsWith("http")) {
                        Uri.parse(mi.path)
                    } else if (file.exists()) {
                        Uri.fromFile(file)
                    } else {
                        Uri.fromFile(java.io.File(activity.filesDir, mi.path))
                    }
                    if (mi.isVideo) {
                        com.bumptech.glide.Glide.with(activity).asBitmap().load(uri).frame(1000000L).override(96, 96).centerCrop().into(thumbView)
                    } else {
                        com.bumptech.glide.Glide.with(activity).load(uri).override(96, 96).centerCrop().into(thumbView)
                    }
                } else {
                    thumbView.visibility = View.GONE
                }
            }
        }

        override fun onReplyToSelectedText(message: ChatMessage?, selectedText: String?, position: Int) {
            if (!selectedText.isNullOrEmpty()) {
                val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clip = ClipData.newPlainText("Prime Message", selectedText)
                clipboard?.setPrimaryClip(clip)
                PrimeNotification.show(activity, "Текст скопирован в буфер обмена")
            } else {
                onReplyMessage(message, position)
            }
        }

        override fun onForwardMessage(message: ChatMessage?, position: Int) {
            if (message == null) return
            ForwardMessageBottomSheet.showForMessages(
                activity = activity,
                messages = listOf(message),
                currentChatName = activeTargetUsername,
                currentDeviceAddress = activeDeviceAddress
            ) { targets ->
                for (target in targets) {
                    forwardMessageToTarget(message, target.storageKey)
                }
            }
        }

        override fun onPinMessage(message: ChatMessage?, position: Int) {
            if (message == null) return
            val user = activeTargetUsername ?: return
            val isNotes = NotesHelper.isNotesTarget(user) || NotesHelper.isNotesTarget(activeDeviceAddress)
            val textPreview = if (!message.text.isNullOrBlank()) {
                if (isNotes) NotesHelper.formatChecklistSummary(message.text) else message.text
            } else if (!message.imagePath.isNullOrEmpty()) "Медиафайл" else "Сообщение"
            ChatHistoryManager.addPinnedMessage(activity, user, message.messageId, textPreview)
            PrimeNotification.show(activity, if (isNotes) "Заметка закреплена" else "Сообщение закреплено")
        }

        override fun onUnpinMessage(message: ChatMessage?, position: Int) {
            if (message == null) return
            val user = activeTargetUsername ?: return
            val isNotes = NotesHelper.isNotesTarget(user) || NotesHelper.isNotesTarget(activeDeviceAddress)
            var textPreview = if (isNotes) NotesHelper.formatChecklistSummary(message.text) else (message.text ?: "Сообщение")
            if (textPreview.length > 30) {
                textPreview = textPreview.substring(0, 30) + "..."
            }
            val dialogMsg = "Открепить сообщение «$textPreview» из верха чата?"
            PrimeBlurDialog.show(
                activity = activity,
                title = "Открепить сообщение?",
                message = dialogMsg,
                positiveText = "Открепить",
                negativeText = "Отмена",
                isPositiveDanger = true,
                onPositive = {
                    ChatHistoryManager.removePinnedMessage(activity, user, message.messageId)
                    PrimeNotification.show(activity, "Сообщение откреплено")
                }
            )
        }

        override fun onShowPinnedBar() {
            val user = activeTargetUsername ?: return
            ChatHistoryManager.setPinnedBarHidden(activity, user, activeDeviceAddress, false)
            PrimeNotification.show(activity, "Закрепленные сообщения восстановлены")
        }

        private fun forwardMessageToTarget(messageToForward: ChatMessage, targetName: String) {
            val timestamp = System.currentTimeMillis()
            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
            val sharedPrefs = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val currentUserId = sharedPrefs.getString("current_user", "") ?: ""
            val myDisplayName = sharedPrefs.getString("${currentUserId}_name", currentUserId) ?: "Пользователь"

            val isTargetNotes = NotesHelper.isNotesTarget(targetName)
            val isCurrentChat = targetName.equals(activeTargetUsername, ignoreCase = true) ||
                (isTargetNotes && NotesHelper.isNotesTarget(activeTargetUsername))
            val text = messageToForward.text ?: ""
            val msgId = "${myDisplayName}_${timestamp}_${UUID.randomUUID().toString().substring(0, 4)}"

            val fwdMsg = ChatMessage(text, timeStr, myDisplayName, true, null, timestamp, messageToForward.imagePath, msgId)
            fwdMsg.fileName = messageToForward.fileName
            fwdMsg.fileSize = messageToForward.fileSize
            fwdMsg.videoDuration = messageToForward.videoDuration
            fwdMsg.messageType = messageToForward.messageType
            fwdMsg.messageStatus = if (isTargetNotes) MessageStatus.NONE else MessageStatus.SENT

            ChatHistoryManager.saveMessage(activity, targetName, fwdMsg)

            if (isCurrentChat) {
                chatAdapter?.addMessage(fwdMsg)
                binding?.rvMessages?.scrollToPosition((chatAdapter?.itemCount ?: 1) - 1)
            }

            if (isTargetNotes) {
                ChatListNotifier.notifyChanged()
                PrimeNotification.show(activity, "Сохранено в Заметки")
                return
            }

            val targetAddr = sharedPrefs.getString("contact_address_$targetName", null) ?: targetName
            var packetContent = "$msgId:::$text"
            val typeByte: Byte = when (messageToForward.messageType) {
                ChatMessage.MessageType.IMAGE -> {
                    packetContent = "$msgId:::${messageToForward.imagePath}"
                    0x02.toByte()
                }
                ChatMessage.MessageType.FILE, ChatMessage.MessageType.VIDEO -> {
                    packetContent = "$msgId:::${messageToForward.imagePath}"
                    0x0E.toByte()
                }
                else -> 0x01.toByte()
            }

            BluetoothConnectionManager.getInstance().sendPacket(targetAddr, typeByte, packetContent.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
            PrimeNotification.show(activity, "Сообщение переслано в $targetName")
        }

        override fun onChecklistItemToggled(message: ChatMessage?, updatedText: String?, position: Int) {
            if (message == null || updatedText == null) return
            val user = activeTargetUsername ?: return
            val msgId = message.messageId ?: return
            val isNotes = NotesHelper.isNotesTarget(user) || NotesHelper.isNotesTarget(activeDeviceAddress)
            message.text = updatedText
            ChatHistoryManager.updateMessageText(activity, user, msgId, updatedText)
            if (isNotes) {
                ChatHistoryManager.updatePinnedMessageText(
                    activity,
                    user,
                    activeDeviceAddress,
                    msgId,
                    NotesHelper.formatChecklistSummary(updatedText)
                )
            }
            if (position in 0 until (chatAdapter?.itemCount ?: 0)) {
                chatAdapter?.notifyItemChanged(position)
            }
            ChatListNotifier.notifyChanged()
        }

        override fun onHashtagClicked(tag: String?) {
            if (tag.isNullOrBlank()) return
            val user = activeTargetUsername ?: return
            val list = chatAdapter?.messages.orEmpty()
            val matches = ChatSearchEngine.searchMessages(
                activity,
                user,
                activeDeviceAddress,
                list,
                ChatSearchEngine.ChatSearchFilter(query = tag.trim())
            )
            if (matches.isNotEmpty()) {
                val target = matches.last()
                onJumpToMessage(target.message.messageId, tag.trim(), -1)
                PrimeNotification.show(activity, "Найдено по $tag: ${matches.size}")
            } else {
                PrimeNotification.show(activity, "Заметок с $tag не найдено")
            }
        }

        override fun onJumpToMessage(messageId: String?) {
            onJumpToMessage(messageId, null, -1)
        }

        override fun onJumpToMessage(messageId: String?, quotedText: String?) {
            onJumpToMessage(messageId, quotedText, -1)
        }

        override fun onJumpToMessage(messageId: String?, quotedText: String?, attachmentIndex: Int) {
            if (messageId.isNullOrEmpty()) return
            val adapter = chatAdapter ?: return
            val rv = binding?.rvMessages ?: return
            val pos = adapter.findPositionByMessageId(messageId)
            if (pos >= 0) {
                val lm = rv.layoutManager as? LinearLayoutManager
                if (lm != null) {
                    lm.scrollToPositionWithOffset(pos, (80 * activity.resources.displayMetrics.density).toInt())
                } else {
                    rv.smoothScrollToPosition(pos)
                }
                rv.postDelayed({
                    if (attachmentIndex < 0) {
                        adapter.highlightMessageAtPosition(pos)
                    }
                    adapter.triggerHighlightAnimation(rv, messageId, quotedText, attachmentIndex)
                }, 180)
            }
        }

        override fun onCancelSending(message: ChatMessage?, position: Int) {
            val target = activeDeviceAddress ?: activeTargetUsername ?: return
            BluetoothConnectionManager.getInstance().cancelCurrentMediaSend(target)
            binding?.layoutSendingProgress?.visibility = View.GONE
            if (binding?.layoutPendingAttachment?.visibility != View.VISIBLE) {
                binding?.layoutActionIsland?.visibility = View.GONE
                setBlurAutoUpdateSafe(binding?.layoutActionIsland, false)
            }
        }

        override fun onRetryMessage(message: ChatMessage?, position: Int) {
            if (message == null || message.messageId == null) return
            val user = activeTargetUsername ?: return
            val targetAddr = if (!activeDeviceAddress.isNullOrEmpty()) activeDeviceAddress!! else user

            message.messageStatus = MessageStatus.SENDING
            chatAdapter?.updateMessageStatusById(message.messageId, MessageStatus.SENDING)
            ChatHistoryManager.updateMessageStatus(activity, user, message.messageId, MessageStatus.SENDING)

            if (!BluetoothConnectionManager.getInstance().isConnected(targetAddr)) {
                autoRetryHandler.post(autoRetryRunnable)
            } else if (!message.text.isNullOrEmpty()) {
                val payloadStr = "${message.messageId}:::${message.text}"
                val payload = payloadStr.toByteArray(java.nio.charset.StandardCharsets.UTF_8)
                BluetoothConnectionManager.getInstance().sendPacket(targetAddr, 0x01.toByte(), payload)
            }
        }

        fun onMessageReceived(targetUser: String) {
            if (targetUser.equals(activeTargetUsername, ignoreCase = true)) {
                val history = ChatHistoryManager.loadMessages(activity, targetUser)
                chatAdapter?.setMessages(history)
                binding?.rvMessages?.scrollToPosition(history.size - 1)

                val isNotes = targetUser.equals("Заметки", ignoreCase = true) || targetUser.equals("notes_chat_item", ignoreCase = true)
                if (isNotes) {
                    binding?.tvChatStatus?.text = "Личное пространство"
                    binding?.tvChatStatus?.setTextColor(ContextCompat.getColor(activity, R.color.prime_brand))
                } else {
                    val isConnected = BluetoothConnectionManager.getInstance().isConnected(activeDeviceAddress ?: activeTargetUsername)
                    binding?.tvChatStatus?.text = if (isConnected) "в сети" else "не в сети"
                    binding?.tvChatStatus?.setTextColor(
                        if (isConnected) ContextCompat.getColor(activity, R.color.prime_success)
                        else ContextCompat.getColor(activity, R.color.prime_text_secondary)
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun triggerPrimeFoundVibration() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as? Vibrator
            }

            if (vibrator?.hasVibrator() == true) {
                vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 120), -1))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun handlePrimeDeviceFound(device: BluetoothDevice, name: String?) {
        if (BluetoothConnectionManager.getInstance().isMacBlocked(device.address)) {
            Log.d("ChatListActivity", "handlePrimeDeviceFound: ignoring blocked/deleted MAC: ${device.address}")
            return
        }
        primeDevices.add(device.address)

        if (!name.isNullOrBlank() && !DeviceAnonymizer.isMacAddress(name)) {
            deviceNameMap[device.address] = DeviceAnonymizer.sanitizeDisplayName(name, device.address)
        }

        val knownContact = chatListState.find {
            it.id.equals(device.address, ignoreCase = true)
        }
        val savedName = AvatarManager.getContactDisplayName(this, device.address, device.address, null)
        val cachedName = deviceNameMap[device.address]

        val rawName = when {
            !savedName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(savedName) && !AvatarManager.isGenericIdentity(savedName) -> savedName
            knownContact != null && !knownContact.name.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(knownContact.name) -> knownContact.name
            !cachedName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(cachedName) -> cachedName
            !name.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(name) -> name
            else -> null
        }

        val finalName = if (rawName.isNullOrBlank() || BluetoothAdapter.checkBluetoothAddress(rawName)) "Prime Собеседник" else DeviceAnonymizer.sanitizeDisplayName(rawName, device.address)

        if (knownContact != null && finalName != "Prime Собеседник" && knownContact.name != finalName) {
            val idx = chatListState.indexOfFirst { it.id.equals(device.address, ignoreCase = true) }
            if (idx != -1) {
                chatListState[idx] = chatListState[idx].copy(name = finalName)
            }
        }

        runOnUiThread {
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                return@runOnUiThread
            }
            if (::adapter.isInitialized) {
                adapter.updateList(allChats)
            }
        }
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (device != null) {
                        if (BluetoothConnectionManager.getInstance().isMacBlocked(device.address)) {
                            return
                        }
                        val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                        if (rssi != Short.MIN_VALUE) {
                            deviceRssiMap[device.address] = rssi
                        }

                        val intentName = intent.getStringExtra(BluetoothDevice.EXTRA_NAME)
                        val sysName = try { device.name } catch (_: Exception) { null }
                        val devName = if (!intentName.isNullOrBlank()) intentName else sysName
                        
                        if (!devName.isNullOrBlank()) {
                            deviceNameMap[device.address] = DeviceAnonymizer.sanitizeDisplayName(devName, device.address)
                        }

                        if (!discoveredDevices.any { it.address == device.address }) {
                            discoveredDevices.add(device)
                        } else {
                            val idx = discoveredDevices.indexOfFirst { it.address == device.address }
                            if (idx != -1) {
                                discoveredDevices[idx] = device
                            }
                        }

                        // --- Strict Prime detection: only UUID match, saved chats, or "Prime" in name ---
                        val isSavedInChats = chatListState.any { it.id.equals(device.address, ignoreCase = true) }
                        val effectiveName = deviceNameMap[device.address] ?: devName
                        val cachedUuids = try { device.uuids } catch (_: Exception) { null }
                        val hasPrimeUuid = cachedUuids?.any {
                            it.uuid.toString().equals(primeUuid.toString(), ignoreCase = true)
                        } == true

                        // Only classify as Prime if: saved in chats, has Prime UUID, or name literally contains "Prime"
                        val isConfirmedPrime = isSavedInChats || hasPrimeUuid ||
                            effectiveName?.contains("Prime", ignoreCase = true) == true

                        if (isConfirmedPrime) {
                            handlePrimeDeviceFound(device, effectiveName)
                        } else {
                            // Queue allowed devices for RFCOMM probe AFTER discovery ends
                            val isAllowed = DeviceAnonymizer.isAllowedDeviceClass(device, effectiveName, isSavedInChats, hasPrimeUuid)
                            if (isAllowed && !primeDevices.contains(device.address)) {
                                // Do NOT probe now — discovery is active, RFCOMM will fail/block.
                                // Queue for probing after ACTION_DISCOVERY_FINISHED.
                                synchronized(pendingProbeDevices) {
                                    pendingProbeDevices.add(device.address)
                                }
                            }
                        }
                        // Do NOT call fetchUuidsWithSdp() here — it conflicts with active discovery!
                    }
                }
                BluetoothDevice.ACTION_NAME_CHANGED -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (device != null) {
                        val intentName = intent.getStringExtra(BluetoothDevice.EXTRA_NAME)
                        val sysName = try { device.name } catch (_: Exception) { null }
                        val devName = if (!intentName.isNullOrBlank()) intentName else sysName
                        
                        if (!devName.isNullOrBlank()) {
                            deviceNameMap[device.address] = DeviceAnonymizer.sanitizeDisplayName(devName, device.address)
                        }
                        val bestName = deviceNameMap[device.address] ?: devName
                        // Only if name contains "Prime" — strict check
                        if (bestName?.contains("Prime", ignoreCase = true) == true) {
                            handlePrimeDeviceFound(device, bestName)
                        }
                        val idx = discoveredDevices.indexOfFirst { it.address == device.address }
                        if (idx != -1) {
                            discoveredDevices[idx] = device
                        }
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val btAdapter = bluetoothAdapter
                    try {
                        btAdapter?.bondedDevices?.let { bonded ->
                            pairedDevices.clear()
                            pairedDevices.addAll(bonded)
                            for (dev in bonded) {
                                val intentName = intent.getStringExtra(BluetoothDevice.EXTRA_NAME)
                                val sysName = try { dev.name } catch (_: Exception) { null }
                                val devName = if (dev.address == intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)?.address && !intentName.isNullOrBlank()) intentName else sysName

                                if (!devName.isNullOrBlank()) {
                                    deviceNameMap[dev.address] = DeviceAnonymizer.sanitizeDisplayName(devName, dev.address)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                BluetoothDevice.ACTION_UUID -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val extraUuids = try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID, ParcelUuid::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID)
                        }
                    } catch (e: Exception) { null }

                    if (device != null) {
                        val uuidList = mutableListOf<String>()
                        val rawExtra = try { intent.extras?.get(BluetoothDevice.EXTRA_UUID) } catch (_: Exception) { null }
                        if (rawExtra is Array<*>) {
                            rawExtra.forEach { if (it != null) uuidList.add(it.toString()) }
                        } else if (rawExtra is ParcelUuid) {
                            uuidList.add(rawExtra.toString())
                        } else if (rawExtra is Iterable<*>) {
                            rawExtra.forEach { if (it != null) uuidList.add(it.toString()) }
                        }
                        extraUuids?.forEach { uuidList.add(it.toString()) }
                        try {
                            device.uuids?.forEach { uuidList.add(it.uuid.toString()) }
                        } catch (e: Exception) {}

                        val isSaved = chatListState.any { it.id.equals(device.address, ignoreCase = true) }
                        val matchesPrime = uuidList.any { 
                            it.replace("-", "").equals(primeUuid.toString().replace("-", ""), ignoreCase = true)
                        }
                        if (matchesPrime || isSaved) {
                            val effectiveName = deviceNameMap[device.address] ?: device.name
                            handlePrimeDeviceFound(device, effectiveName)
                            synchronized(pendingProbeDevices) {
                                pendingProbeDevices.remove(device.address)
                            }
                        } else if (uuidList.isNotEmpty()) {
                            synchronized(pendingProbeDevices) {
                                pendingProbeDevices.remove(device.address)
                            }
                        }
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    isScanningState.value = true
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    // Discovery ended — now it's safe to do SDP queries and RFCOMM probes
                    searchTimeoutHandler.removeCallbacks(searchTimeoutRunnable)
                    if (discoveryScanCancelled.get()) {
                        isScanningState.value = false
                        return
                    }

                    // 1) Staggered SDP queries for unverified discovered devices
                    val devicesToSdp = discoveredDevices.filter { !primeDevices.contains(it.address) }
                    devicesToSdp.forEachIndexed { index, dev ->
                        discoveryHandler.postDelayed({
                            if (!discoveryScanCancelled.get()) {
                                try { dev.fetchUuidsWithSdp() } catch (_: Exception) {}
                            }
                        }, index * 300L)
                    }

                    val sdpDelay = devicesToSdp.size * 300L

                    // 2) RFCOMM probe queued phone/computer devices (after SDP has time to respond)
                    val probeSnapshot: List<String>
                    synchronized(pendingProbeDevices) {
                        probeSnapshot = pendingProbeDevices.toList()
                        pendingProbeDevices.clear()
                    }

                    if (probeSnapshot.isNotEmpty()) {
                        discoveryHandler.postDelayed({
                            if (discoveryScanCancelled.get()) {
                                isScanningState.value = false
                                return@postDelayed
                            }
                            Thread {
                                try {
                                    for (mac in probeSnapshot) {
                                        if (discoveryScanCancelled.get() || isDestroyed || isFinishing) break
                                        if (primeDevices.contains(mac)) continue
                                        val dev = discoveredDevices.find { it.address == mac }
                                            ?: pairedDevices.find { it.address == mac }
                                            ?: continue
                                        var sock: BluetoothSocket? = null
                                        try {
                                            sock = dev.createInsecureRfcommSocketToServiceRecord(primeUuid)
                                            activeProbeSocket = sock
                                            if (discoveryScanCancelled.get()) {
                                                try { sock.close() } catch (_: Exception) {}
                                                break
                                            }
                                            sock.connect()
                                            try { sock.close() } catch (_: Exception) {}
                                            val name = deviceNameMap[mac] ?: try { dev.name } catch (_: Exception) { null }
                                            runOnUiThread {
                                                if (!discoveryScanCancelled.get()) {
                                                    handlePrimeDeviceFound(dev, name)
                                                }
                                            }
                                        } catch (_: Exception) {
                                            try { sock?.close() } catch (_: Exception) {}
                                        } finally {
                                            if (activeProbeSocket === sock) {
                                                activeProbeSocket = null
                                            }
                                        }
                                        if (discoveryScanCancelled.get()) break
                                        try { Thread.sleep(350) } catch (_: InterruptedException) { break }
                                    }
                                } finally {
                                    runOnUiThread { isScanningState.value = false }
                                }
                            }.start()
                        }, (sdpDelay + 1000L).coerceAtMost(6000L))
                    } else {
                        discoveryHandler.postDelayed({
                            isScanningState.value = false
                        }, (sdpDelay + 500L).coerceAtMost(8000L))
                    }
                }
            }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            runOnUiThread {
                isNetworkConnected = true
                refreshUserUi()
            }
        }

        override fun onLost(network: Network) {
            runOnUiThread {
                isNetworkConnected = false
            }
        }
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "my_name" || key == "my_avatar" || key == "my_local_name" || key == "my_local_avatar" || key == "current_user" || key?.endsWith("_name") == true || key?.endsWith("_avatar") == true) {
            runOnUiThread { refreshUserUi() }
        }
        if (key == "persisted_chats" || key?.startsWith("contact_") == true || key?.startsWith("chat_") == true) {
            runOnUiThread { reloadChatsFromDb() }
        }
    }



    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (isTransitioning) return true
        if (!::binding.isInitialized) return super.dispatchTouchEvent(event)

        val config = resources.configuration
        val isFoldableOrTablet = config.smallestScreenWidthDp >= 600
        if (isFoldableOrTablet) {
            return super.dispatchTouchEvent(event)
        }

        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val navStyle = sharedPrefs.getString("navigation_style", "island") ?: "island"
        val isPullToSettingsEnabled = sharedPrefs.getBoolean("island_pull_to_settings_enabled", true)

        if (navStyle != "island" || !isPullToSettingsEnabled) {
            return super.dispatchTouchEvent(event)
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startY = event.y
                initialIsAtTop = !binding.recyclerViewChats.canScrollVertically(-1)
                isPulling = false
                isThresholdCrossed = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = event.y - startY

                if (initialIsAtTop && dy > 10f && !adapter.isSearchActive) {
                    isPulling = true
                    val pullDist = dy * 0.42f
                    val progress = (dy / pullThreshold).coerceIn(0f, 1.2f)
                    
                    if (progress >= 1.0f && !isThresholdCrossed) {
                        isThresholdCrossed = true
                        binding.recyclerViewChats.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    } else if (progress < 1.0f) {
                        isThresholdCrossed = false
                    }
                    
                    binding.layoutIslandHeader.root.translationY = pullDist
                    binding.recyclerViewChats.translationY = pullDist
                    binding.layoutCategoryChips.translationY = pullDist
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isPulling) {
                    if (isThresholdCrossed && !isTransitioning) {
                        isTransitioning = true
                        val intent = Intent(this, SettingsActivity::class.java)
                        PrimeTransitions.startActivityWithTransition(this, intent)
                        
                        binding.recyclerViewChats.postDelayed({
                            resetPullUiInstant()
                            isTransitioning = false
                        }, 500)
                    } else {
                        cancelPullToProfile()
                    }
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun cancelPullToProfile() {
        if (!::binding.isInitialized) return
        val decelerate = DecelerateInterpolator()
        binding.layoutIslandHeader.root.animate()
            .translationY(0f)
            .setDuration(280)
            .setInterpolator(decelerate)
            .start()
        binding.layoutCategoryChips.animate()
            .translationY(0f)
            .setDuration(280)
            .setInterpolator(decelerate)
            .start()
        binding.recyclerViewChats.animate()
            .translationY(0f)
            .setDuration(280)
            .setInterpolator(decelerate)
            .withEndAction {
                isPulling = false
                isThresholdCrossed = false
            }
            .start()
    }

    private fun resetPullUiInstant() {
        if (!::binding.isInitialized) return
        binding.layoutIslandHeader.root.animate().cancel()
        binding.layoutCategoryChips.animate().cancel()
        binding.recyclerViewChats.animate().cancel()
        binding.layoutIslandHeader.root.translationY = 0f
        binding.layoutCategoryChips.translationY = 0f
        binding.recyclerViewChats.translationY = 0f
        isPulling = false
        isThresholdCrossed = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        PrimeTransitions.setupActivityTransitions(this)

        val isDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        setupEdgeToEdge(isDarkIcons = !isDark)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        checkNotificationPermission()

        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        sharedPrefs.registerOnSharedPreferenceChangeListener(prefListener)

        val currentUser = sharedPrefs.getString("current_user", "") ?: ""
        val savedName = sharedPrefs.getString("my_name", null)
            ?: sharedPrefs.getString("my_local_name", null)
            ?: sharedPrefs.getString("current_user_name", null)
            ?: sharedPrefs.getString("${currentUser}_name", "Мой профиль") ?: "Мой профиль"

        chatListState.clear()
        allChats = ArrayList()

        adapter = ChatListAdapter(
            chatList = allChats,
            onChatClick = { chat ->
                if (chat.id == "ai_prime_chat") {
                    val intent = Intent(this, AiChatActivity::class.java)
                    startActivity(intent)
                    PrimeTransitions.applyOpenTransition(this)
                    return@ChatListAdapter
                }
                if (chat.id == "block_test_contact") {
                    val parts = (chat.lastMessage ?: "").split(" ")
                    if (parts.size >= 4) {
                        val reason = parts.subList(1, parts.size - 2).joinToString(" ")
                        val value = parts[parts.size - 2].toLongOrNull() ?: 0
                        val unit = parts[parts.size - 1]

                        val expiry = if (value <= 0) -1L else System.currentTimeMillis() + calculateMillis(value, unit)
                        sharedPrefs.edit().apply {
                            putString("ban_reason", reason)
                            putLong("ban_value", value)
                            putString("ban_unit", unit)
                            putLong("ban_expiry", expiry)
                            apply()
                        }

                        val intent = Intent(this, BanActivity::class.java).apply {
                            putExtra("EXTRA_USER_NAME", savedName)
                            putExtra("EXTRA_REASON", reason)
                            putExtra("EXTRA_VALUE", value)
                            putExtra("EXTRA_UNIT", unit)
                        }
                        startActivity(intent)
                        PrimeTransitions.applyOpenTransition(this)
                    }
                } else {
                    try { 
                        @Suppress("MissingPermission")
                        bluetoothAdapter?.cancelDiscovery() 
                    } catch (e: Exception) {}
                    navigateToChatPerson(chat.name, chat.id)
                }
            },
            onDeleteClick = { chat, _ ->
                deleteContact(chat)
            },
            onFindPeerClick = {
                onStartChatClicked()
            }
        )

        adapter.onSelectionChanged = { selectedIds ->
            if (::binding.isInitialized) {
                val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                val navStyle = sp.getString("navigation_style", "island") ?: "island"
                val density = resources.displayMetrics.density

                val smoothEase = androidx.core.view.animation.PathInterpolatorCompat.create(0.2f, 0f, 0f, 1f)

                if (selectedIds.isEmpty()) {
                    if (navStyle == "island") {
                        val selView = binding.layoutIslandHeader.layoutHeaderSelectionMode
                        if (selView.visibility == View.VISIBLE) {
                            setHeaderNormalContentVisibility(View.VISIBLE)
                            selView.animate().cancel()
                            selView.animate()
                                .alpha(0f)
                                .scaleX(0.98f)
                                .scaleY(0.98f)
                                .setDuration(150L)
                                .setInterpolator(smoothEase)
                                .withEndAction {
                                    selView.visibility = View.GONE
                                    selView.alpha = 1f
                                    selView.scaleX = 1f
                                    selView.scaleY = 1f
                                }
                                .start()
                        }
                    } else {
                        // "Панель" mode: Hide top selection header and shift contacts list back up
                        binding.layoutBottomSelectionMode.visibility = View.GONE
                        if (binding.layoutIslandHeader.root.visibility == View.VISIBLE) {
                            binding.layoutIslandHeader.root.animate()
                                .translationY(-80f * density)
                                .alpha(0f)
                                .setDuration(180L)
                                .setInterpolator(smoothEase)
                                .withEndAction {
                                    binding.layoutIslandHeader.root.visibility = View.GONE
                                    binding.layoutIslandHeader.layoutHeaderSelectionMode.visibility = View.GONE
                                    setHeaderNormalContentVisibility(View.VISIBLE)
                                    binding.layoutIslandHeader.root.translationY = 0f
                                    binding.layoutIslandHeader.root.alpha = 1f
                                }
                                .start()
                        }
                        binding.recyclerViewChats.animate().translationY(0f).setDuration(180L).setInterpolator(smoothEase).start()
                        binding.layoutCategoryChips.animate().translationY(0f).setDuration(180L).setInterpolator(smoothEase).start()
                    }
                    updateBackCallbackState()
                } else {
                    applySelectionModeStyling()
                    val hasOnlySystem = selectedIds.all { isSystemChat(it) }
                    val archiveEnabled = ArchiveManager.isArchiveEnabled(this)
                    val nonSystemVis = if (hasOnlySystem) View.GONE else View.VISIBLE
                    val archiveVis = if (archiveEnabled) View.VISIBLE else View.GONE
                    binding.layoutIslandHeader.btnHeaderSelectionPin.visibility = nonSystemVis
                    binding.layoutIslandHeader.btnHeaderSelectionMute.visibility = nonSystemVis
                    binding.layoutIslandHeader.btnHeaderSelectionDelete.visibility = nonSystemVis
                    binding.layoutIslandHeader.btnHeaderSelectionArchive.visibility = archiveVis
                    binding.btnBottomSelectionPin.visibility = nonSystemVis
                    binding.btnBottomSelectionMute.visibility = nonSystemVis
                    binding.btnBottomSelectionDelete.visibility = nonSystemVis
                    binding.btnBottomSelectionArchive.visibility = archiveVis
                    if (navStyle == "island") {
                        val selView = binding.layoutIslandHeader.layoutHeaderSelectionMode
                        if (selView.visibility != View.VISIBLE) {
                            setHeaderNormalContentVisibility(View.INVISIBLE)
                            selView.animate().cancel()
                            selView.alpha = 0f
                            selView.scaleX = 0.97f
                            selView.scaleY = 0.97f
                            selView.visibility = View.VISIBLE
                            binding.layoutIslandHeader.tsHeaderSelectionCount.setText(selectedIds.size.toString())
                            selView.animate()
                                .alpha(1f)
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(170L)
                                .setInterpolator(smoothEase)
                                .start()
                        } else {
                            binding.layoutIslandHeader.tsHeaderSelectionCount.setText(selectedIds.size.toString())
                        }
                    } else {
                        // "Панель" mode: Display selection header AT THE TOP and shift contacts list down
                        binding.layoutBottomSelectionMode.visibility = View.GONE
                        setHeaderNormalContentVisibility(View.INVISIBLE)
                        val isHeaderAlreadyVisible = binding.layoutIslandHeader.root.visibility == View.VISIBLE &&
                                binding.layoutIslandHeader.layoutHeaderSelectionMode.visibility == View.VISIBLE

                        if (!isHeaderAlreadyVisible) {
                            binding.layoutIslandHeader.root.translationY = -80f * density
                            binding.layoutIslandHeader.root.alpha = 0f
                            binding.layoutIslandHeader.root.visibility = View.VISIBLE
                            binding.layoutIslandHeader.layoutHeaderSelectionMode.visibility = View.VISIBLE
                            binding.layoutIslandHeader.tsHeaderSelectionCount.setText(selectedIds.size.toString())

                            binding.layoutIslandHeader.root.animate()
                                .translationY(0f)
                                .alpha(1f)
                                .setDuration(180L)
                                .setInterpolator(smoothEase)
                                .start()

                            // Shift contacts list cleanly under the selection header
                            val headerH = binding.layoutIslandHeader.root.height.takeIf { it > 0 } ?: (56 * density).toInt()
                            val shiftY = headerH + (8f * density)
                            binding.recyclerViewChats.animate().translationY(shiftY).setDuration(180L).setInterpolator(smoothEase).start()
                            if (binding.layoutCategoryChips.visibility == View.VISIBLE) {
                                binding.layoutCategoryChips.animate().translationY(shiftY).setDuration(180L).setInterpolator(smoothEase).start()
                            }
                        } else {
                            binding.layoutIslandHeader.tsHeaderSelectionCount.setText(selectedIds.size.toString())
                        }
                    }
                    updateBackCallbackState()
                }
            }
        }

        val rootContainer = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        rootContainerView = rootContainer
        binding = ActivityChatListContentBinding.inflate(layoutInflater, rootContainer, false)
        rootContainer.addView(binding.root)
        setContentView(rootContainer)

        topInsetPx = getSystemStatusBarHeight(this)

        binding.recyclerViewChats.layoutManager = LinearLayoutManager(this).apply {
            isItemPrefetchEnabled = true
            initialPrefetchItemCount = 8
        }
        binding.recyclerViewChats.setHasFixedSize(true)
        binding.recyclerViewChats.setItemViewCacheSize(20)
        binding.recyclerViewChats.adapter = adapter
        (binding.recyclerViewChats.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false

        binding.recyclerViewChats.addOnScrollListener(object : androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: androidx.recyclerview.widget.RecyclerView, newState: Int) {
                super.onScrollStateChanged(recyclerView, newState)
                if (newState == androidx.recyclerview.widget.RecyclerView.SCROLL_STATE_SETTLING) {
                    setBlurAutoUpdateSafe(binding.layoutIslandHeader.islandHeaderItem, false)
                    setBlurAutoUpdateSafe(binding.layoutChatListMediaIsland, false)
                    setBlurAutoUpdateSafe(cachedNavBarView ?: findViewById(R.id.blurBottomNav), false)
                    if (!isFinishing && !isDestroyed) {
                        try { Glide.with(this@ChatListActivity).pauseRequests() } catch (_: Throwable) {}
                    }
                } else if (newState == androidx.recyclerview.widget.RecyclerView.SCROLL_STATE_IDLE) {
                    setBlurAutoUpdateSafe(binding.layoutIslandHeader.islandHeaderItem, true)
                    if (binding.layoutChatListMediaIsland.visibility == View.VISIBLE) {
                        setBlurAutoUpdateSafe(binding.layoutChatListMediaIsland, true)
                    }
                    val navView = cachedNavBarView ?: findViewById<View>(R.id.blurBottomNav)
                    if (navView?.visibility == View.VISIBLE) {
                        setBlurAutoUpdateSafe(navView, true)
                    }
                    if (!isFinishing && !isDestroyed) {
                        try { Glide.with(this@ChatListActivity).resumeRequests() } catch (_: Throwable) {}
                    }
                } else if (newState == androidx.recyclerview.widget.RecyclerView.SCROLL_STATE_DRAGGING) {
                    if (!isFinishing && !isDestroyed) {
                        try { Glide.with(this@ChatListActivity).resumeRequests() } catch (_: Throwable) {}
                    }
                }
            }

            override fun onScrolled(recyclerView: androidx.recyclerview.widget.RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                val navView = cachedNavBarView ?: findViewById<View>(R.id.blurBottomNav)?.also {
                    cachedNavBarView = it
                } ?: return
                val navStyle = cachedNavStyle ?: getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                    .getString("navigation_style", "island")?.also {
                        cachedNavStyle = it
                    } ?: "bottom_bar"
                if (navStyle != "bottom_bar") return
                if (PrimeBottomNavHelper.isRailMode(navView)) {
                    if (navView.translationY != 0f) navView.translationY = 0f
                    return
                }

                if (dy > 12) {
                    navView.animate().cancel()
                    navView.animate()
                        .translationY(navView.height.toFloat() + (32 * resources.displayMetrics.density))
                        .setDuration(220)
                        .setInterpolator(android.view.animation.AccelerateInterpolator())
                        .start()
                } else if (dy < -12) {
                    navView.animate().cancel()
                    navView.animate()
                        .translationY(0f)
                        .setDuration(220)
                        .setInterpolator(android.view.animation.DecelerateInterpolator())
                        .start()
                }
            }
        })

        setupIslandHeaderView()
        setupSwipeToDelete()

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            binding.root.setPadding(cutout.left, 0, cutout.right, 0)

            val newTopInset = maxOf(sysBars.top, cutout.top).takeIf { it > 0 } ?: getSystemStatusBarHeight(this@ChatListActivity)
            val newBottomInset = maxOf(sysBars.bottom, cutout.bottom)
            if (lastAppliedComposeInsets != (newTopInset to newBottomInset)) {
                lastAppliedComposeInsets = newTopInset to newBottomInset
                this@ChatListActivity.topInsetPx = newTopInset
                this@ChatListActivity.bottomInsetPx = newBottomInset

                val topMargin = newTopInset + (8 * resources.displayMetrics.density).toInt()
                val lp = binding.layoutIslandHeader.root.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
                if (lp != null && lp.topMargin != topMargin) {
                    lp.topMargin = topMargin
                    binding.layoutIslandHeader.root.layoutParams = lp
                }

                updateNavigationStyleUi()
                updateEmptyState()
            }
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)

        binding.root.post {
            if (!isFinishing && !isDestroyed) {
                WinterThemeManager.attachOrUpdateOverlay(this@ChatListActivity)
                try { PrimeBluetoothService.startService(applicationContext) } catch (_: Exception) {}
                UpdateChecker.checkForUpdates(this@ChatListActivity)
            }
        }
        lifecycleScope.launch(Dispatchers.IO) {
            try { PrimeCompanionServer.start(applicationContext) } catch (_: Exception) {}
        }

        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        isNetworkConnected = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        connectivityManager.registerNetworkCallback(NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), networkCallback)
        onBackPressedDispatcher.addCallback(this, backCallback)
        window.decorView.post {
            if (!isFinishing && !isDestroyed) {
                SplitDividerManager.attach(this, isPrimaryPane = true)
            }
        }
    }

    private fun ensureDialogOverlayAttached() {
        val container = rootContainerView ?: return
        if (dialogComposeView != null) return
        val cv = ComposeView(this).apply {
            setViewCompositionStrategy(androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                ChatListDialogsOverlay()
            }
        }
        dialogComposeView = cv
        container.addView(
            cv,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
    }

    @Composable
    private fun ChatListDialogsOverlay() {
        val isDialogVisible by isContactDialogVisible
        val isNameEditVisible by isNameEditDialogVisible
        val isIncomingDialogVisible by isIncomingConnectionDialogVisible
        val isFoundDialogVisible by isFoundDeviceDialogVisible

        val context = LocalContext.current
        val accentColorInt = ColorAccentManager.getCurrentAccentColor(context)
        val accentColor = remember(accentColorInt) { Color(accentColorInt) }
        val onAccentColor = remember(accentColorInt) { Color(ColorAccentManager.getOnAccentColor(accentColorInt)) }
        val textPrimary = Color(ContextCompat.getColor(context, R.color.prime_text_primary))
        val textSecondary = Color(ContextCompat.getColor(context, R.color.prime_text_secondary))
        val surfaceColor = Color(ContextCompat.getColor(context, R.color.prime_surface))
        val subtleSurface = Color(ContextCompat.getColor(context, R.color.prime_search_bg))
        val dividerColor = Color(ContextCompat.getColor(context, R.color.prime_divider))
        val dangerColor = Color(ContextCompat.getColor(context, R.color.prime_danger))
        val islandStroke = Color(ContextCompat.getColor(context, R.color.chat_island_stroke))
        val blurOverlay = Color(getDefaultBlurOverlayColor(context))

        Box(modifier = Modifier.fillMaxSize()) {
                LaunchedEffect(isDialogVisible) {
                    if (isDialogVisible) {
                        startUnifiedSearchAndDiscoverable()
                    } else {
                        stopBluetoothScan()
                    }
                }

                AnimatedSwipeableBottomSheet(
                    isVisible = isDialogVisible,
                    onDismissRequest = { isContactDialogVisible.value = false }
                ) { dismissSheet ->
                    val versionName = try {
                        packageManager.getPackageInfo(packageName, 0).versionName ?: "Beta 0.45"
                    } catch (_: Exception) {
                        "Beta 0.45"
                    }

                    Text(
                        text = "Поиск собеседника",
                        color = textPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Bluetooth рядом • Prime $versionName",
                        color = textSecondary,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    
                    val pairedSnapshot = pairedDevices.toList()
                    val discoveredSnapshot = discoveredDevices.toList()
                    val primeSnapshot = primeDevices.toSet()
                    val chatSnapshot = chatListState.toList()
                    val nameMapSnapshot = deviceNameMap.toMap()
                    val rssiMapSnapshot = deviceRssiMap.toMap()

                    val (rawAllDevices, primeOnlyDevices, allPrimeList, otherDevices) = androidx.compose.runtime.remember(
                        pairedSnapshot,
                        discoveredSnapshot,
                        primeSnapshot,
                        chatSnapshot,
                        nameMapSnapshot,
                        rssiMapSnapshot
                    ) {
                        val merged = (pairedSnapshot.map { it to true } + discoveredSnapshot.map { it to false })
                            .distinctBy { it.first.address }

                        val primeFlagged = merged.mapNotNull { entry ->
                            val (device, _) = entry
                            val devAddr = device.address
                            val knownContact = chatSnapshot.find { it.id.equals(devAddr, ignoreCase = true) }
                            val savedName = AvatarManager.getContactDisplayName(this@ChatListActivity, devAddr, devAddr, null)
                            val cachedName = nameMapSnapshot[devAddr]
                            val sysName = try { @Suppress("MissingPermission") device.name } catch (_: Exception) { null }
                            val name = when {
                                !savedName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(savedName) && !AvatarManager.isGenericIdentity(savedName) -> savedName
                                knownContact != null && !knownContact.name.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(knownContact.name) -> knownContact.name
                                !cachedName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(cachedName) -> cachedName
                                !sysName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(sysName) -> sysName
                                else -> null
                            }
                            val devUuids = try { @Suppress("MissingPermission") device.uuids } catch (_: Exception) { null }
                            val hasPrimeUuid = devUuids?.any { it.uuid.toString().equals(primeUuid.toString(), ignoreCase = true) } == true
                            val isSavedInChats = knownContact != null
                            val isPrime = (name?.contains("Prime", ignoreCase = true) == true) ||
                                primeSnapshot.contains(devAddr) ||
                                hasPrimeUuid || isSavedInChats

                            if (!isPrime) {
                                val lowerName = name?.lowercase() ?: ""
                                val isUnwantedDevice = !DeviceAnonymizer.isAllowedDeviceClass(device, name, isSavedInChats, hasPrimeUuid) ||
                                    lowerName.contains("buds") ||
                                    lowerName.contains("headphone") ||
                                    lowerName.contains("earphone") ||
                                    lowerName.contains("airpods") ||
                                    lowerName.contains("audio") ||
                                    lowerName.contains("speaker") ||
                                    lowerName.contains("jbl") ||
                                    lowerName.contains("sony") ||
                                    lowerName.contains("bose") ||
                                    lowerName.contains("wh-") ||
                                    lowerName.contains("wi-") ||
                                    lowerName.contains("tws")
                                if (isUnwantedDevice) return@mapNotNull null
                            }
                            Triple(entry, isPrime, rssiMapSnapshot[devAddr]?.toInt() ?: -100)
                        }

                        val raw = primeFlagged.map { it.first }
                        val primes = primeFlagged.filter { it.second }.map { it.first }
                        val pairedPrime = primeFlagged.filter { it.second && it.first.second }
                            .sortedByDescending { it.third }
                            .map { it.first }
                        val discoveredPrime = primeFlagged.filter { it.second && !it.first.second }
                            .sortedByDescending { it.third }
                            .map { it.first }
                        val combinedPrime = discoveredPrime + pairedPrime
                        val others = primeFlagged.filter { !it.second }
                            .sortedByDescending { it.third }
                            .map { it.first }

                        listOf(raw, primes, combinedPrime, others)
                    }

                    if (isScanningState.value) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(subtleSurface)
                                .border(BorderStroke(1.dp, dividerColor), RoundedCornerShape(20.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadarAnimation(size = 56.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (primeOnlyDevices.isEmpty()) "Поиск поблизости" else "Найдено Prime: ${primeOnlyDevices.size}",
                                    color = textPrimary,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (primeOnlyDevices.isEmpty()) "Устройства Prime появятся первыми" else "Сканирование Bluetooth активно",
                                    color = textSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { stopBluetoothScan() },
                                modifier = Modifier.height(40.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = dangerColor),
                                border = BorderStroke(1.dp, dangerColor.copy(alpha = 0.35f))
                            ) {
                                Text("Стоп", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            }
                        }
                    } else {
                        Button(
                            onClick = { startUnifiedSearchAndDiscoverable() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = onAccentColor
                            )
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_search),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Найти собеседников", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 1. Horizontal Prime peers section (nearest RSSI first)
                    if (allPrimeList.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Prime рядом",
                                color = textPrimary,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${allPrimeList.size}",
                                color = accentColor,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(accentColor.copy(alpha = 0.12f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(allPrimeList, key = { "prime_row_" + it.first.address }) { (device, isPaired) ->
                                val devMac = device.address
                                val knownContact = chatListState.find { it.id.equals(devMac, ignoreCase = true) }
                                val savedName = AvatarManager.getContactDisplayName(this@ChatListActivity, devMac, devMac, null)
                                val cachedName = deviceNameMap[devMac]
                                val sysName = try { @Suppress("MissingPermission") device.name } catch (_: Exception) { null }

                                val rawName = when {
                                    !savedName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(savedName) && !AvatarManager.isGenericIdentity(savedName) -> savedName
                                    knownContact != null && !knownContact.name.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(knownContact.name) -> knownContact.name
                                    !cachedName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(cachedName) -> cachedName
                                    !sysName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(sysName) -> sysName
                                    else -> null
                                }

                                val devName = if (rawName.isNullOrBlank() || BluetoothAdapter.checkBluetoothAddress(rawName)) "Prime Собеседник" else DeviceAnonymizer.sanitizeDisplayName(rawName, devMac)
                                val rssi = deviceRssiMap[devMac]

                                val proximityText = if (!isPaired) {
                                    if (rssi != null && rssi != Short.MIN_VALUE) {
                                        when {
                                            rssi >= -62 -> "Очень близко"
                                            rssi >= -78 -> "Рядом"
                                            else -> "В радиусе"
                                        }
                                    } else "Новый"
                                } else "Сопряжён"

                                Card(
                                    modifier = Modifier
                                        .width(136.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable {
                                            dismissSheet {
                                                isContactDialogVisible.value = false
                                                stopBluetoothScan()
                                                navigateToChatPerson(devName, devMac, useExistingSocket = false)
                                            }
                                        },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = surfaceColor),
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(contentAlignment = Alignment.BottomEnd) {
                                            CachedAvatarView(
                                                name = devName,
                                                macAddress = devMac,
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(accentColor)
                                                    .border(2.dp, surfaceColor, CircleShape)
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Text(
                                            text = devName,
                                            color = textPrimary,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (!isPaired && rssi != null && rssi != Short.MIN_VALUE) {
                                                SignalStrengthBars(
                                                    rssi = rssi,
                                                    activeColor = accentColor,
                                                    mutedColor = dividerColor
                                                )
                                            }
                                            Text(
                                                text = proximityText,
                                                color = if (!isPaired && rssi != null && rssi >= -62) accentColor else textSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        Button(
                                            onClick = {
                                                dismissSheet {
                                                    isContactDialogVisible.value = false
                                                    stopBluetoothScan()
                                                    navigateToChatPerson(devName, devMac, useExistingSocket = false)
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = accentColor,
                                                contentColor = onAccentColor
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(34.dp)
                                        ) {
                                            Text("Написать", fontWeight = FontWeight.Medium, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Vertical list for other discovered non-audio devices (sorted by RSSI)
                    if (otherDevices.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Другие устройства",
                                color = textSecondary,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${otherDevices.size}",
                                color = textSecondary,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(subtleSurface)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(otherDevices, key = { "other_dev_" + it.first.address }) { (device, isPaired) ->
                                val devMac = device.address
                                val knownContact = chatListState.find { it.id.equals(devMac, ignoreCase = true) }
                                val savedName = AvatarManager.getContactDisplayName(this@ChatListActivity, devMac, devMac, null)
                                val cachedName = deviceNameMap[devMac]
                                val sysName = try { @Suppress("MissingPermission") device.name } catch (_: Exception) { null }

                                val rawName = when {
                                    !savedName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(savedName) && !AvatarManager.isGenericIdentity(savedName) -> savedName
                                    knownContact != null && !knownContact.name.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(knownContact.name) -> knownContact.name
                                    !cachedName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(cachedName) -> cachedName
                                    !sysName.isNullOrBlank() && !BluetoothAdapter.checkBluetoothAddress(sysName) -> sysName
                                    else -> null
                                }

                                val devName = DeviceAnonymizer.sanitizeDisplayName(rawName, devMac)
                                val rssi = deviceRssiMap[devMac]

                                val statusSubText = if (isPaired) {
                                    "Ранее сопряжено"
                                } else if (rssi != null && rssi != Short.MIN_VALUE) {
                                    when {
                                        rssi >= -62 -> "Очень близко • $rssi dBm"
                                        rssi >= -78 -> "Рядом • $rssi dBm"
                                        else -> "В радиусе • $rssi dBm"
                                    }
                                } else {
                                    "Устройство поблизости"
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(surfaceColor)
                                        .border(BorderStroke(1.dp, dividerColor), RoundedCornerShape(16.dp))
                                        .clickable {
                                            dismissSheet {
                                                isContactDialogVisible.value = false
                                                stopBluetoothScan()
                                                navigateToChatPerson(devName, devMac, useExistingSocket = false)
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CachedAvatarView(
                                        name = devName,
                                        macAddress = devMac,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = devName,
                                            color = textPrimary,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(top = 2.dp)
                                        ) {
                                            if (!isPaired && rssi != null && rssi != Short.MIN_VALUE) {
                                                SignalStrengthBars(
                                                    rssi = rssi,
                                                    activeColor = accentColor.copy(alpha = 0.85f),
                                                    mutedColor = dividerColor
                                                )
                                            }
                                            Text(
                                                text = statusSubText,
                                                color = textSecondary,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            dismissSheet {
                                                isContactDialogVisible.value = false
                                                stopBluetoothScan()
                                                navigateToChatPerson(devName, devMac, useExistingSocket = false)
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = subtleSurface,
                                            contentColor = textPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        elevation = ButtonDefaults.buttonElevation(
                                            defaultElevation = 0.dp,
                                            pressedElevation = 0.dp
                                        ),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text("Открыть", fontWeight = FontWeight.Medium, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    if (allPrimeList.isEmpty() && otherDevices.isEmpty() && !isScanningState.value) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(subtleSurface)
                                .padding(horizontal = 20.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_search),
                                contentDescription = null,
                                tint = textSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Поблизости никого не найдено",
                                color = textPrimary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Убедитесь, что Bluetooth включён на обоих устройствах",
                                color = textSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                if (isIncomingDialogVisible) {
                    Dialog(
                        onDismissRequest = {
                            isIncomingConnectionDialogVisible.value = false
                            try { incomingSocket?.close() } catch (e: Exception) {}
                        },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        val view = LocalView.current
                        DisposableEffect(Unit) {
                            val window = (view.parent as? DialogWindowProvider)?.window
                            window?.setDimAmount(0.35f)
                            onDispose {}
                        }

                        val animOffsetYDp = remember { androidx.compose.animation.core.Animatable(16f) }
                        val animAlpha = remember { androidx.compose.animation.core.Animatable(0f) }
                        LaunchedEffect(Unit) {
                            launch { animOffsetYDp.animateTo(0f, tween(200, easing = FastOutSlowInEasing)) }
                            launch { animAlpha.animateTo(1f, tween(180, easing = FastOutSlowInEasing)) }
                        }

                        val dialogShape = RoundedCornerShape(24.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationY = animOffsetYDp.value.dp.toPx()
                                    alpha = animAlpha.value
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    isIncomingConnectionDialogVisible.value = false
                                    try { incomingSocket?.close() } catch (e: Exception) {}
                                    incomingSocket = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            BlurView(
                                modifier = Modifier
                                    .padding(24.dp)
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {},
                                blurRadius = 20.dp,
                                tint = blurOverlay,
                                shape = dialogShape
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CachedAvatarView(
                                        name = incomingDeviceName,
                                        macAddress = incomingDeviceMac,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "Входящее подключение",
                                        color = textPrimary,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Пользователь $incomingDeviceName хочет начать чат.",
                                        color = textSecondary,
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(20.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                isIncomingConnectionDialogVisible.value = false
                                                try { incomingSocket?.close() } catch (e: Exception) {}
                                                incomingSocket = null
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = textPrimary),
                                            border = BorderStroke(1.dp, islandStroke)
                                        ) {
                                            Text("Отклонить", fontWeight = FontWeight.Medium)
                                        }
                                        Button(
                                            onClick = {
                                                isIncomingConnectionDialogVisible.value = false
                                                val socket = incomingSocket
                                                incomingSocket = null
                                                if (socket != null && socket.isConnected) {
                                                    val remoteDevice = try { socket.remoteDevice } catch (e: Exception) { null }
                                                    if (remoteDevice != null) {
                                                        BluetoothConnectionManager.getInstance().onSocketConnected(socket, remoteDevice)
                                                    } else {
                                                        BluetoothSocketHolder.registerConnection(incomingDeviceMac, incomingDeviceName, socket, null)
                                                    }
                                                    navigateToChatPerson(incomingDeviceName, incomingDeviceMac, useExistingSocket = true)
                                                }
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor)
                                        ) {
                                            Text("Принять", fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isFoundDialogVisible) {
                    Dialog(
                        onDismissRequest = { isFoundDeviceDialogVisible.value = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        val view = LocalView.current
                        DisposableEffect(Unit) {
                            val window = (view.parent as? DialogWindowProvider)?.window
                            window?.setDimAmount(0.35f)
                            onDispose {}
                        }

                        val animOffsetYDp = remember { androidx.compose.animation.core.Animatable(16f) }
                        val animAlpha = remember { androidx.compose.animation.core.Animatable(0f) }
                        LaunchedEffect(Unit) {
                            launch { animOffsetYDp.animateTo(0f, tween(200, easing = FastOutSlowInEasing)) }
                            launch { animAlpha.animateTo(1f, tween(180, easing = FastOutSlowInEasing)) }
                        }

                        val dialogShape = RoundedCornerShape(24.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationY = animOffsetYDp.value.dp.toPx()
                                    alpha = animAlpha.value
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { isFoundDeviceDialogVisible.value = false },
                            contentAlignment = Alignment.Center
                        ) {
                            BlurView(
                                modifier = Modifier
                                    .padding(24.dp)
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {},
                                blurRadius = 20.dp,
                                tint = blurOverlay,
                                shape = dialogShape
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CachedAvatarView(
                                        name = foundDeviceName,
                                        macAddress = foundDeviceMac,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "Собеседник найден",
                                        color = textPrimary,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Поблизости найден пользователь $foundDeviceName.\nХотите подключиться к нему?",
                                        color = textSecondary,
                                        fontSize = 14.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(20.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        OutlinedButton(
                                            onClick = { isFoundDeviceDialogVisible.value = false },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = textPrimary),
                                            border = BorderStroke(1.dp, islandStroke)
                                        ) {
                                            Text("Отмена", fontWeight = FontWeight.Medium)
                                        }
                                        Button(
                                            onClick = {
                                                isFoundDeviceDialogVisible.value = false
                                                isContactDialogVisible.value = false
                                                navigateToChatPerson(foundDeviceName, foundDeviceMac, useExistingSocket = false)
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor)
                                        ) {
                                            Text("Подключиться", fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isNameEditVisible) {
                    Dialog(
                        onDismissRequest = { isNameEditDialogVisible.value = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        val view = LocalView.current
                        DisposableEffect(Unit) {
                            val window = (view.parent as? DialogWindowProvider)?.window
                            window?.setDimAmount(0.35f)
                            onDispose {}
                        }

                        val animOffsetYDp = remember { androidx.compose.animation.core.Animatable(16f) }
                        val animAlpha = remember { androidx.compose.animation.core.Animatable(0f) }
                        LaunchedEffect(Unit) {
                            launch { animOffsetYDp.animateTo(0f, tween(200, easing = FastOutSlowInEasing)) }
                            launch { animAlpha.animateTo(1f, tween(180, easing = FastOutSlowInEasing)) }
                        }

                        val dialogShape = RoundedCornerShape(24.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationY = animOffsetYDp.value.dp.toPx()
                                    alpha = animAlpha.value
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { isNameEditDialogVisible.value = false },
                            contentAlignment = Alignment.Center
                        ) {
                        val sharedPrefs = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
                        val currentUser = sharedPrefs.getString("current_user", "") ?: ""
                        val currentName = sharedPrefs.getString("${currentUser}_name", "Пользователь") ?: "Пользователь"

                        var nameInput by remember { mutableStateOf(currentName) }
                        val focusManager = LocalFocusManager.current

                        BlurView(
                            modifier = Modifier
                                .padding(24.dp)
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    focusManager.clearFocus()
                                },
                            blurRadius = 20.dp,
                            tint = blurOverlay,
                            shape = dialogShape
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                            Text(
                                text = "Изменить имя",
                                color = textPrimary,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Medium
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { if (it.length <= 16) nameInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                    }
                                ),
                                textStyle = TextStyle(color = textPrimary, fontSize = 16.sp),
                                label = { Text("Новое имя") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = accentColor,
                                    unfocusedBorderColor = islandStroke,
                                    cursorColor = accentColor,
                                    focusedLabelColor = accentColor,
                                    unfocusedLabelColor = textSecondary,
                                    focusedTextColor = textPrimary,
                                    unfocusedTextColor = textPrimary
                                )
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { isNameEditDialogVisible.value = false },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = textPrimary
                                    ),
                                    border = BorderStroke(1.dp, islandStroke)
                                ) {
                                    Text("Отмена", fontWeight = FontWeight.Medium)
                                }

                                Button(
                                    onClick = {
                                        if (nameInput.isNotBlank()) {
                                            val newName = nameInput.trim()
                                            sharedPrefs.edit {
                                                putString("my_name", newName)
                                                putString("my_local_name", newName)
                                                putString("current_user_name", newName)
                                                if (currentUser.isNotEmpty()) {
                                                    putString("${currentUser}_name", newName)
                                                }
                                            }
                                            runOnUiThread {
                                                refreshUserUi()
                                                sendBroadcast(Intent("com.messenger.prime.NAME_CHANGED").setPackage(packageName))
                                            }
                                            Thread {
                                                try {
                                                    BluetoothSocketHolder.notifyProfileChanged(applicationContext)
                                                } catch (e: Exception) {
                                                    e.printStackTrace()
                                                }
                                            }.start()
                                            isNameEditDialogVisible.value = false
                                        }
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accentColor,
                                        contentColor = onAccentColor
                                    )
                                ) {
                                    Text(
                                        text = "Сохранить",
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 15.sp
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

    private fun calculateMillis(value: Long, unit: String): Long {
        val seconds = when (unit.uppercase()) {
            "S", "SECOND" -> value
            "M", "MIN", "MINUTE" -> value * 60
            "H", "HOUR" -> value * 3600
            "D", "DAYS" -> value * 86400
            "MO", "MOUNTH" -> value * 2592000
            "Y", "YEAR" -> value * 31536000
            else -> value
        }
        return seconds * 1000
    }

    @SuppressLint("InternalInsetResource", "Discouraged")
    fun getSystemStatusBarHeight(context: Context): Int {
        val resourceId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) context.resources.getDimensionPixelSize(resourceId) else (24 * context.resources.displayMetrics.density).toInt()
    }

    @SuppressLint("InternalInsetResource", "Discouraged")
    fun getSystemNavigationBarHeight(context: Context): Int {
        val resourceId = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (resourceId > 0) context.resources.getDimensionPixelSize(resourceId) else (48 * context.resources.displayMetrics.density).toInt()
    }

    private fun showScrollTopHintOnce(sharedPrefs: android.content.SharedPreferences) {
        // Text popup removed per user request
    }

    private val onChatListChanged = {
        runOnUiThread {
            if (::adapter.isInitialized) {
                val nextActive = PrimeApplication.currentActiveChatAddress ?: PrimeApplication.currentActiveChatName
                if (adapter.activeChatId != nextActive) {
                    adapter.activeChatId = nextActive
                }
            }
            reloadChatsFromDb()
        }
    }

    private val avatarChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "com.messenger.prime.STOP_ALL_SEARCH", "com.messenger.prime.DISCONNECT_REQUESTED" -> {
                    runOnUiThread {
                        stopBluetoothScan()
                        isScanningState.value = false
                        isContactDialogVisible.value = false
                        isIncomingConnectionDialogVisible.value = false
                        isFoundDeviceDialogVisible.value = false
                        reloadChatsFromDb()
                        if (::adapter.isInitialized && adapter.itemCount > 0) {
                            adapter.notifyItemRangeChanged(0, adapter.itemCount)
                        }
                    }
                }
                "com.messenger.prime.CHAT_DELETED" -> {
                    val delAddr = intent.getStringExtra("EXTRA_ADDRESS")
                    val delName = intent.getStringExtra("EXTRA_NAME")
                    val delLogin = intent.getStringExtra("EXTRA_LOGIN")
                    val delLocalName = intent.getStringExtra("EXTRA_LOCAL_NAME")
                    val delResolvedMac = intent.getStringExtra("EXTRA_RESOLVED_MAC")
                    val fromPeer = intent.getBooleanExtra("EXTRA_FROM_PEER", false)
                    activeEmbeddedChatViewController?.let { ctrl ->
                        val activeAddr = ctrl.activeDeviceAddress
                        val activeUser = ctrl.activeTargetUsername
                        val matchesEmbedded = if (!delAddr.isNullOrEmpty() || !delName.isNullOrEmpty() || !delLogin.isNullOrEmpty() || !delLocalName.isNullOrEmpty() || !delResolvedMac.isNullOrEmpty()) {
                            (!activeAddr.isNullOrEmpty() && (
                                activeAddr.equals(delAddr, ignoreCase = true) ||
                                activeAddr.equals(delName, ignoreCase = true) ||
                                activeAddr.equals(delResolvedMac, ignoreCase = true)
                            )) ||
                            (!activeUser.isNullOrEmpty() && (
                                activeUser.equals(delName, ignoreCase = true) ||
                                activeUser.equals(delLogin, ignoreCase = true) ||
                                activeUser.equals(delLocalName, ignoreCase = true) ||
                                activeUser.equals(delAddr, ignoreCase = true) ||
                                activeUser.equals(delResolvedMac, ignoreCase = true)
                            ))
                        } else {
                            activeUser != null && !ChatHistoryManager.hasChat(this@ChatListActivity, activeAddr ?: activeUser)
                        }
                        if (matchesEmbedded) {
                            runOnUiThread {
                                ctrl.closeEmbeddedChat()
                                if (fromPeer) {
                                    PrimeNotification.show(this@ChatListActivity, "Собеседник удалил этот чат")
                                }
                            }
                        }
                    }
                    reloadChatsFromDb()
                    ChatListNotifier.notifyChanged()
                }
                "com.messenger.prime.AVATAR_CHANGED", "com.messenger.prime.NAME_CHANGED", "com.messenger.prime.CHAT_METADATA_UPDATED", "com.messenger.prime.ACCENT_CHANGED", "com.messenger.prime.THEME_CHANGED", ChatBubbleStyleManager.ACTION_BUBBLE_RADIUS_CHANGED, ChatBubbleStyleManager.ACTION_BUBBLE_STYLE_CHANGED, "com.messenger.prime.AVATAR_RADIUS_CHANGED", AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED, "com.messenger.prime.ANIMATIONS_TOGGLED" -> {
                    val isAvatarChange = intent?.action == "com.messenger.prime.AVATAR_CHANGED"
                    runOnUiThread {
                        refreshUserUi()
                        embeddedChatController?.updateHeaderInfo()
                        embeddedChatController?.refreshBubbleAppearance(isAvatarChange)
                        if (::adapter.isInitialized && adapter.itemCount > 0) {
                            adapter.notifyItemRangeChanged(0, adapter.itemCount)
                        }
                    }
                }
                "com.messenger.prime.NAV_STYLE_CHANGED" -> {
                    lastNavSetupSignature = null
                    cachedNavStyle = null
                    cachedNavBarView = null
                    runOnUiThread { updateNavigationStyleUi() }
                }
                ArchiveManager.ACTION_ARCHIVE_CHANGED -> {
                    runOnUiThread { reloadChatsFromDb() }
                }
            }
        }
    }

    private val globalBtCallback = object : BluetoothConnectionManager.ConnectionCallback {
        override fun onStateChanged(deviceAddress: String?, state: BluetoothConnectionManager.ConnectionState?, deviceName: String?) {
            runOnUiThread { reloadChatsFromDb() }
        }
        override fun onError(deviceAddress: String?, errorMessage: String?) {}
        override fun onSendProgress(deviceAddress: String?, progress: Int) {}
        override fun onPacketReceived(deviceAddress: String?, type: Byte, payload: ByteArray?) {}
    }

    private val transferListener = object : TransferListener {
        override fun onTransferUpdated(transfers: List<ActiveTransfer>) {
            val currentUser = DownloadsManager.getCurrentUser(this@ChatListActivity)
            val hasActiveTransfers = transfers.any { it.userLogin == currentUser || currentUser.isEmpty() }
            runOnUiThread {
                if (::binding.isInitialized) {
                    DownloadsIconAnimator.updateAnimationState(binding.layoutIslandHeader.btnHeaderDownloads, hasActiveTransfers)
                }
                val navView = findViewById<View>(R.id.blurBottomNav)
                if (navView != null) {
                    val ivNavHubIcon = navView.findViewById<ImageView>(R.id.ivNavHubIcon)
                    DownloadsIconAnimator.updateAnimationState(ivNavHubIcon, hasActiveTransfers)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ChatListNotifier.subscribe(onChatListChanged)
        TransferManager.registerListener(transferListener)
        BluetoothConnectionManager.getInstance().registerCallback(globalBtCallback)
        try {
            val filter = IntentFilter().apply {
                addAction("com.messenger.prime.STOP_ALL_SEARCH")
                addAction("com.messenger.prime.DISCONNECT_REQUESTED")
                addAction("com.messenger.prime.CHAT_DELETED")
                addAction("com.messenger.prime.AVATAR_CHANGED")
                addAction("com.messenger.prime.NAME_CHANGED")
                addAction("com.messenger.prime.CHAT_METADATA_UPDATED")
                addAction("com.messenger.prime.NAV_STYLE_CHANGED")
                addAction(ArchiveManager.ACTION_ARCHIVE_CHANGED)
                addAction("com.messenger.prime.ACCENT_CHANGED")
                addAction("com.messenger.prime.THEME_CHANGED")
                addAction(ChatBubbleStyleManager.ACTION_BUBBLE_RADIUS_CHANGED)
                addAction(ChatBubbleStyleManager.ACTION_BUBBLE_STYLE_CHANGED)
                addAction("com.messenger.prime.AVATAR_RADIUS_CHANGED")
                addAction(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED)
                addAction("com.messenger.prime.ANIMATIONS_TOGGLED")
            }
            ContextCompat.registerReceiver(this, avatarChangedReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {}
        reloadTriggeredInStart = true
        reloadChatsFromDb()
        updateNavigationStyleUi()
    }

    override fun onPause() {
        super.onPause()
        islandHubTickerRunnable?.let { binding.layoutIslandHeader.pillHeaderHubUpdate.removeCallbacks(it) }
        islandHubTickerRunnable = null
        UpdateChecker.unregisterStateListener(hubUpdateStateListener)
        embeddedChatController?.onPause()
        mediaIslandController?.onPause()
        if (::binding.isInitialized) {
            setBlurAutoUpdateSafe(binding.layoutIslandHeader.islandHeaderItem, false)
            setBlurAutoUpdateSafe(binding.layoutBottomSelectionMode, false)
            setBlurAutoUpdateSafe(binding.blurRightPaneEmpty, false)
            setBlurAutoUpdateSafe(findViewById(R.id.blurBottomNav), false)
        }
        if (isContactDialogVisible.value) {
            isContactDialogVisible.value = false
        }
        stopBluetoothScan()
    }

    override fun onStop() {
        super.onStop()
        if (isContactDialogVisible.value) {
            isContactDialogVisible.value = false
        }
        TransferManager.unregisterListener(transferListener)
        BluetoothConnectionManager.getInstance().unregisterCallback(globalBtCallback)
        try {
            unregisterReceiver(avatarChangedReceiver)
        } catch (_: Exception) {}
        stopBluetoothScan()
        typingExpireHandler.removeCallbacks(typingExpireRunnable)
        ChatListNotifier.unsubscribe(onChatListChanged)
    }

    private fun handleIncomingChatIntent(incomingIntent: Intent?) {
        if (incomingIntent == null) return
        if (PluginRuntime.handleIncomingPluginIntent(this, incomingIntent)) return
        if (incomingIntent.getBooleanExtra("EXTRA_ACTION_SCAN", false)) {
            incomingIntent.removeExtra("EXTRA_ACTION_SCAN")
            onStartChatClicked()
        }
        val chatName = incomingIntent.getStringExtra("EXTRA_CHAT_NAME")
        val deviceAddress = incomingIntent.getStringExtra("EXTRA_DEVICE_ADDRESS")
        val targetMessageId = incomingIntent.getStringExtra("EXTRA_TARGET_MESSAGE_ID")
        if (!chatName.isNullOrEmpty() || !deviceAddress.isNullOrEmpty()) {
            incomingIntent.removeExtra("EXTRA_CHAT_NAME")
            incomingIntent.removeExtra("EXTRA_DEVICE_ADDRESS")
            incomingIntent.removeExtra("EXTRA_TARGET_MESSAGE_ID")

            if (deviceAddress == "ai_prime_chat" || chatName == "Prime AI") {
                val aiIntent = Intent(this, AiChatActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                startActivity(aiIntent)
                PrimeTransitions.applyOpenTransition(this)
            } else if (deviceAddress == "notes_chat_item" || chatName.equals("Заметки", ignoreCase = true)) {
                if (::adapter.isInitialized) {
                    adapter.activeChatId = "notes_chat_item"
                }
                val notesIntent = Intent(this, ChatPersonActivity::class.java).apply {
                    putExtra("EXTRA_CHAT_NAME", "Заметки")
                    putExtra("EXTRA_DEVICE_ADDRESS", "notes_chat_item")
                    putExtra("EXTRA_IS_NOTES", true)
                    if (!targetMessageId.isNullOrEmpty()) {
                        putExtra("EXTRA_TARGET_MESSAGE_ID", targetMessageId)
                    }
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                PrimeTransitions.startActivityWithTransition(this, notesIntent)
            } else {
                navigateToChatPerson(
                    targetName = chatName ?: deviceAddress.orEmpty(),
                    deviceAddress = deviceAddress.orEmpty(),
                    targetMessageId = targetMessageId
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        reloadChatsFromDb()
        updateNavigationStyleUi()
        handleIncomingChatIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        if (::binding.isInitialized) {
            setBlurAutoUpdateSafe(binding.layoutIslandHeader.islandHeaderItem, true)
            setBlurAutoUpdateSafe(binding.layoutBottomSelectionMode, true)
            setBlurAutoUpdateSafe(binding.blurRightPaneEmpty, true)
            setBlurAutoUpdateSafe(findViewById(R.id.blurBottomNav), true)
        }
        adapter.activeChatId = PrimeApplication.currentActiveChatAddress ?: PrimeApplication.currentActiveChatName
        refreshUserUi()
        embeddedChatController?.onResume()
        if (reloadTriggeredInStart) {
            reloadTriggeredInStart = false
        } else {
            reloadChatsFromDb()
        }
        updateNavigationStyleUi()
        UpdateChecker.registerStateListener(hubUpdateStateListener)
        mediaIslandController?.onResume()
        handleIncomingChatIntent(intent)
        isPulling = false; isThresholdCrossed = false
        if (bluetoothAdapter?.isEnabled == true) {
            BluetoothConnectionManager.getInstance().startServer(bluetoothAdapter, primeUuid)
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this)
        if (::binding.isInitialized) {
            val nightMask = newConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
            val nightChanged = lastNightModeMask != -1 && lastNightModeMask != nightMask
            lastNightModeMask = nightMask
            if (nightChanged) {
                lastCategoryChipsSignature = null
                lastNavSetupSignature = null
                refreshUserUi()
                binding.vRightPaneWallpaper.updateThemeColors()
            }
            updateNavigationStyleUi()
        }
    }

    private fun scheduleTypingExpiration() {
        typingExpireHandler.removeCallbacks(typingExpireRunnable)
        val now = System.currentTimeMillis()
        val nextExpiry = chatListState
            .filter { it.typingUntil > now }
            .minOfOrNull { it.typingUntil }
        if (nextExpiry != null) {
            val delay = (nextExpiry - now + 100L).coerceAtLeast(100L)
            typingExpireHandler.postDelayed(typingExpireRunnable, delay)
        }
    }

    private var reloadJob: Job? = null

    private fun reloadChatsFromDb() {
        reloadJob?.cancel()
        reloadJob = lifecycleScope.launch(Dispatchers.IO) {
            val chats = loadContacts()
            withContext(Dispatchers.Main) {
                isInitialLoadCompleted = true
                chatListState.clear()
                chatListState.addAll(chats)
                allChats = ArrayList(chatListState)
                if (::adapter.isInitialized) {
                    if (adapter.isSearchActive && currentSearchQuery.isNotEmpty()) {
                        performSearchQuery(currentSearchQuery)
                    } else {
                        applyCategoryFilter()
                    }
                }
                updateEmptyState()
                scheduleTypingExpiration()
            }
        }
    }

    private fun refreshUserUi() {
        if (!::binding.isInitialized) return
        val name = AvatarManager.getMyDisplayName(this)
        val avatar = AvatarManager.getMyAvatarUri(this)

        var loaded = false
        if (!avatar.isNullOrEmpty()) {
            try {
                loadAvatarIntoView(this, avatar, binding.layoutIslandHeader.ivHeaderAvatar, name)
                binding.layoutIslandHeader.tvHeaderInitials.visibility = View.GONE
                binding.layoutIslandHeader.ivHeaderAvatar.visibility = View.VISIBLE
                loaded = true
            } catch (_: Exception) {}
        }

        if (!loaded) {
            val initial = if (name.isNotEmpty()) name.take(1).uppercase() else "П"
            binding.layoutIslandHeader.tvHeaderInitials.text = initial
            binding.layoutIslandHeader.tvHeaderInitials.visibility = View.VISIBLE
            binding.layoutIslandHeader.ivHeaderAvatar.visibility = View.INVISIBLE
            val avatarBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = getAvatarCornerRadiusPx(this@ChatListActivity, (48 * resources.displayMetrics.density).toInt()).toFloat()
                setColor(ColorAccentManager.getAvatarColor(name))
            }
            binding.layoutIslandHeader.tvHeaderInitials.background = avatarBg
        }
    }



    private fun updateFoldableDualPaneLayout() {
        if (!::binding.isInitialized) return
        
        // WindowManager Activity Embedding natively handles the split layout now.
        // We just need to ensure the chat list takes the full space of its container.
        val leftPane = binding.layoutLeftPaneChats
        val leftLp = leftPane.layoutParams as? android.widget.LinearLayout.LayoutParams
        if (leftLp != null && (leftLp.width != 0 || leftLp.weight != 1f)) {
            leftLp.width = 0
            leftLp.weight = 1f
            leftPane.layoutParams = leftLp
        }
        
        if (binding.vPaneDivider.visibility != View.GONE) {
            binding.vPaneDivider.visibility = View.GONE
        }
        if (binding.layoutRightPaneDetail.visibility != View.GONE) {
            binding.layoutRightPaneDetail.visibility = View.GONE
        }
    }

    private var lastCategoryChipsSignature: String? = null
    private var lastNavSetupSignature: String? = null
    private var cachedNavBarView: View? = null
    private var cachedNavStyle: String? = null

    private fun applyPanelHorizontalMargins(navStyle: String, navView: View) {
        val density = resources.displayMetrics.density
        val isRail = navStyle == "bottom_bar" && PrimeBottomNavHelper.isRailMode(navView)
        val railEdgePx = if (isRail) PrimeBottomNavHelper.getRailRightEdgePx(navView, ignoreVisibility = true) else 0
        val defaultEdgePx = (16 * density).toInt()

        fun applyStartMargin(view: View, targetMargin: Int) {
            val mlp = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
            if (mlp.marginStart != targetMargin) {
                mlp.marginStart = targetMargin
                view.layoutParams = mlp
            }
        }

        // item_chat.xml already includes 16dp horizontal margins, so align RecyclerView start to rail right edge (exact 16dp gap on both sides)
        applyStartMargin(binding.recyclerViewChats, railEdgePx)
        (binding.layoutEmptyState.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams)?.let { emptyLp ->
            var changed = false
            if (emptyLp.width != 0) {
                emptyLp.width = 0
                changed = true
            }
            if (emptyLp.startToStart != androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID) {
                emptyLp.startToStart = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
                changed = true
            }
            if (emptyLp.endToEnd != androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID) {
                emptyLp.endToEnd = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
                changed = true
            }
            if (emptyLp.topToBottom != androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET) {
                emptyLp.topToBottom = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
                changed = true
            }
            if (emptyLp.topToTop != androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID) {
                emptyLp.topToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
                changed = true
            }
            if (emptyLp.marginStart != railEdgePx) {
                emptyLp.marginStart = railEdgePx
                changed = true
            }
            if (changed) {
                binding.layoutEmptyState.layoutParams = emptyLp
            }
        }
        applyStartMargin(binding.layoutCategoryChips, defaultEdgePx + railEdgePx)
        applyStartMargin(binding.layoutChatListMediaIsland, defaultEdgePx + railEdgePx)
        applyStartMargin(binding.layoutBottomSelectionMode, defaultEdgePx + railEdgePx)
        applyStartMargin(binding.layoutIslandHeader.root, defaultEdgePx + railEdgePx)
    }

    private fun updateNavigationStyleUi() {
        if (!::binding.isInitialized) return
        if (lastNightModeMask == -1) {
            lastNightModeMask = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        }
        updateFoldableDualPaneLayout()
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val navStyle = sharedPrefs.getString("navigation_style", "island") ?: "island"
        cachedNavStyle = navStyle
        val navView = findViewById<View>(R.id.blurBottomNav) ?: return
        cachedNavBarView = navView

        val density = resources.displayMetrics.density
        val isRail = navStyle == "bottom_bar" && PrimeBottomNavHelper.isRailMode(navView)

        if (navStyle == "bottom_bar") {
            if (binding.layoutIslandHeader.root.visibility != View.GONE && !adapter.isSelectionMode) {
                binding.layoutIslandHeader.root.visibility = View.GONE
            }
            if (navView.visibility != View.VISIBLE) {
                navView.visibility = View.VISIBLE
                navView.bringToFront()
            }

            if (!isRail) {
                val navLp = navView.layoutParams as? ViewGroup.MarginLayoutParams
                if (navLp != null) {
                    val targetMargin = bottomInsetPx + (12 * density).toInt()
                    if (navLp.bottomMargin != targetMargin) {
                        navLp.bottomMargin = targetMargin
                        navView.layoutParams = navLp
                    }
                }
            }

            val accent = ColorAccentManager.getCurrentAccentColor(this)
            val isDark = SettingsSupport.isDarkThemeActive(this)
            val showLabels = sharedPrefs.getBoolean("nav_show_labels", false)
            val orderStr = sharedPrefs.getString("nav_buttons_order", "chats,ai,hub,profile") ?: "chats,ai,hub,profile"
            val visChats = sharedPrefs.getBoolean("nav_button_chats_visible", true)
            val visAi = sharedPrefs.getBoolean("nav_button_ai_visible", true)
            val visHub = if (sharedPrefs.contains("nav_button_hub_visible")) {
                sharedPrefs.getBoolean("nav_button_hub_visible", true)
            } else {
                sharedPrefs.getBoolean("nav_button_search_visible", true) ||
                    sharedPrefs.getBoolean("nav_button_downloads_visible", true)
            }
            val myAvatar = AvatarManager.getMyAvatarUri(this) ?: ""
            val myName = AvatarManager.getMyDisplayName(this)
            val navSig = "$navStyle|$isRail|$accent|$isDark|$showLabels|$orderStr|$visChats|$visAi|$visHub|$myAvatar|$myName"
            if (lastNavSetupSignature != navSig) {
                lastNavSetupSignature = navSig
                setupBottomNav()
            }
            applyPanelHorizontalMargins(navStyle, navView)
            setupCategoryChips()
        } else {
            if (binding.layoutIslandHeader.root.visibility != View.VISIBLE) {
                binding.layoutIslandHeader.root.visibility = View.VISIBLE
            }
            if (!adapter.isSelectionMode) {
                setHeaderNormalContentVisibility(View.VISIBLE)
            }
            if (navView.visibility != View.GONE) {
                navView.visibility = View.GONE
            }
            applyPanelHorizontalMargins(navStyle, navView)
            setupCategoryChips()
        }
        applyBlurIntensity(binding.layoutIslandHeader.islandHeaderItem, 18f)
        applyBlurIntensity(binding.layoutBottomSelectionMode, 18f)
        applyBlurIntensity(binding.blurRightPaneEmpty, 18f)
        (navView as? eightbitlab.com.blurview.BlurView)?.let { applyBlurIntensity(it, 20f) }
        updateIslandHubUpdateBadge()
    }

    private val hubUpdateStateListener = object : UpdateChecker.UpdateStateListener {
        override fun onUpdateStateChanged(state: UpdateChecker.UpdateSessionState) {
            if (!::binding.isInitialized || isFinishing || isDestroyed) return
            updateIslandHubUpdateBadge()
            updateNavigationStyleUi()
        }
    }

    private var islandHubTickerRunnable: Runnable? = null

    private fun updateIslandHubUpdateBadge() {
        if (!::binding.isInitialized) return
        val versionBadge = UpdateChecker.getAvailableVersionBadge()
        val hasUpdate = versionBadge.isNotEmpty()
        val header = binding.layoutIslandHeader
        val pill = header.pillHeaderHubUpdate
        val labelTv = header.tvHeaderHubLabel
        val hubText = getString(R.string.nav_hub)

        islandHubTickerRunnable?.let { pill.removeCallbacks(it) }
        islandHubTickerRunnable = null
        labelTv.animate().cancel()
        labelTv.translationY = 0f
        labelTv.alpha = 1f

        pill.visibility = View.VISIBLE
        header.tvHeaderHubVersion.visibility = View.GONE

        if (hasUpdate) {
            val yellow = android.graphics.Color.parseColor("#EAB308")
            val onYellow = android.graphics.Color.parseColor("#1A1400")
            val density = resources.displayMetrics.density
            val disableAnims = PrimeTransitions.areAnimationsDisabled(this)
            pill.setCardBackgroundColor(yellow)
            header.btnHeaderDownloads.imageTintList = android.content.res.ColorStateList.valueOf(onYellow)
            labelTv.setTextColor(onYellow)
            labelTv.text = hubText

            var showingVersion = false
            val ticker = object : Runnable {
                override fun run() {
                    if (!pill.isAttachedToWindow || isFinishing || isDestroyed) {
                        islandHubTickerRunnable = null
                        return
                    }
                    val latestBadge = UpdateChecker.getAvailableVersionBadge()
                    if (latestBadge.isEmpty()) {
                        islandHubTickerRunnable = null
                        return
                    }
                    showingVersion = !showingVersion
                    val nextText = if (showingVersion) latestBadge else hubText
                    if (disableAnims) {
                        labelTv.text = nextText
                        labelTv.requestLayout()
                    } else {
                        val shift = 14f * density
                        labelTv.animate().cancel()
                        labelTv.animate()
                            .translationY(-shift)
                            .alpha(0f)
                            .setDuration(180L)
                            .withEndAction {
                                labelTv.text = nextText
                                labelTv.translationY = shift
                                labelTv.alpha = 0f
                                labelTv.requestLayout()
                                labelTv.animate()
                                    .translationY(0f)
                                    .alpha(1f)
                                    .setDuration(220L)
                                    .setInterpolator(androidx.interpolator.view.animation.FastOutSlowInInterpolator())
                                    .start()
                            }
                            .start()
                    }
                    pill.postDelayed(this, 3000L)
                }
            }
            islandHubTickerRunnable = ticker
            pill.postDelayed(ticker, 3000L)
        } else {
            val primaryText = androidx.core.content.ContextCompat.getColor(this, R.color.prime_text_primary)
            pill.setCardBackgroundColor(android.graphics.Color.TRANSPARENT)
            header.btnHeaderDownloads.imageTintList = android.content.res.ColorStateList.valueOf(primaryText)
            labelTv.setTextColor(primaryText)
            labelTv.text = hubText
        }
    }

    private var activeCategoryFilter: String = "ALL"

    private fun getAlphaColor(color: Int, alphaRatio: Float): Int {
        val alpha = (alphaRatio * 255).toInt().coerceIn(0, 255)
        return android.graphics.Color.argb(alpha, android.graphics.Color.red(color), android.graphics.Color.green(color), android.graphics.Color.blue(color))
    }

    private fun getCategoryIconRes(name: String): Int {
        val lower = name.lowercase(java.util.Locale.getDefault())
        return when {
            lower.contains("замет") || lower.contains("note") -> R.drawable.ic_book
            lower.contains("избран") || lower.contains("fav") || lower.contains("star") -> R.drawable.ic_heart
            lower.contains("ai") || lower.contains("ии") || lower.contains("бот") -> R.drawable.ic_prime_ai
            lower.contains("раб") || lower.contains("work") || lower.contains("офис") -> R.drawable.ic_file
            lower.contains("семь") || lower.contains("дом") -> R.drawable.ic_person
            lower.contains("муз") || lower.contains("аудио") -> R.drawable.ic_music
            lower.contains("видео") || lower.contains("фильм") -> R.drawable.ic_video
            else -> R.drawable.ic_file
        }
    }

    private fun setupCategoryChips() {
        if (!::binding.isInitialized) return
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val enabled = sharedPrefs.getBoolean("category_chips_enabled", true)
        val navStyle = sharedPrefs.getString("navigation_style", "island") ?: "island"
        val density = resources.displayMetrics.density

        val targetChipsVis = if (enabled) View.VISIBLE else View.GONE
        if (binding.layoutCategoryChips.visibility != targetChipsVis) {
            binding.layoutCategoryChips.visibility = targetChipsVis
        }

        val effectiveTopInset = if (topInsetPx > 0) topInsetPx else getSystemStatusBarHeight(this)
        val chipsLp = binding.layoutCategoryChips.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        if (chipsLp != null) {
            val targetTopToTop: Int
            val targetTopToBottom: Int
            val targetTopMargin: Int
            if (navStyle == "island") {
                targetTopToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
                targetTopToBottom = R.id.layoutIslandHeader
                targetTopMargin = (8 * density).toInt()
            } else {
                targetTopToBottom = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
                targetTopToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
                targetTopMargin = effectiveTopInset + (8 * density).toInt()
            }
            if (chipsLp.topToTop != targetTopToTop || chipsLp.topToBottom != targetTopToBottom || chipsLp.topMargin != targetTopMargin) {
                chipsLp.topToTop = targetTopToTop
                chipsLp.topToBottom = targetTopToBottom
                chipsLp.topMargin = targetTopMargin
                binding.layoutCategoryChips.layoutParams = chipsLp
            }
        }

        val mediaIslandVisible = binding.layoutChatListMediaIsland.visibility == View.VISIBLE
        val mediaLp = binding.layoutChatListMediaIsland.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        if (mediaLp != null) {
            val targetMediaTopToTop: Int
            val targetMediaTopToBottom: Int
            val targetMediaTopMargin: Int
            if (enabled) {
                targetMediaTopToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
                targetMediaTopToBottom = R.id.layoutCategoryChips
                targetMediaTopMargin = (8 * density).toInt()
            } else if (navStyle == "island") {
                targetMediaTopToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
                targetMediaTopToBottom = R.id.layoutIslandHeader
                targetMediaTopMargin = (8 * density).toInt()
            } else {
                targetMediaTopToBottom = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
                targetMediaTopToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
                targetMediaTopMargin = effectiveTopInset + (8 * density).toInt()
            }
            if (mediaLp.topToTop != targetMediaTopToTop || mediaLp.topToBottom != targetMediaTopToBottom || mediaLp.topMargin != targetMediaTopMargin) {
                mediaLp.topToTop = targetMediaTopToTop
                mediaLp.topToBottom = targetMediaTopToBottom
                mediaLp.topMargin = targetMediaTopMargin
                binding.layoutChatListMediaIsland.layoutParams = mediaLp
            }
        }

        val rvLp = binding.recyclerViewChats.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        if (rvLp != null) {
            val targetRvTopToTop: Int
            val targetRvTopToBottom: Int
            if (mediaIslandVisible) {
                targetRvTopToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
                targetRvTopToBottom = R.id.layoutChatListMediaIsland
            } else if (enabled) {
                targetRvTopToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
                targetRvTopToBottom = R.id.layoutCategoryChips
            } else if (navStyle == "island") {
                targetRvTopToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
                targetRvTopToBottom = R.id.layoutIslandHeader
            } else {
                targetRvTopToBottom = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
                targetRvTopToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
            }
            if (rvLp.topToTop != targetRvTopToTop || rvLp.topToBottom != targetRvTopToBottom) {
                rvLp.topToTop = targetRvTopToTop
                rvLp.topToBottom = targetRvTopToBottom
                binding.recyclerViewChats.layoutParams = rvLp
            }
        }

        val computedTopPadding = if (mediaIslandVisible || enabled) {
            (4 * density).toInt()
        } else {
            if (navStyle == "island") (4 * density).toInt() else effectiveTopInset + (10 * density).toInt()
        }
        val isRail = navStyle == "bottom_bar" && PrimeBottomNavHelper.isRailMode(findViewById(R.id.blurBottomNav))
        val bottomPadding = bottomInsetPx + (if (navStyle == "bottom_bar" && !isRail) (88 * density).toInt() else (16 * density).toInt())

        if (binding.recyclerViewChats.paddingTop != computedTopPadding || binding.recyclerViewChats.paddingBottom != bottomPadding) {
            binding.recyclerViewChats.setPadding(
                binding.recyclerViewChats.paddingLeft,
                computedTopPadding,
                binding.recyclerViewChats.paddingRight,
                bottomPadding
            )
        }

        if (!enabled) return

        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isNight = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val customCatsJson = sharedPrefs.getString("custom_categories_json", "[]") ?: "[]"
        val signature = "$accentColor|$isNight|$customCatsJson"
        if (lastCategoryChipsSignature == signature && binding.chipGroupCategories.childCount > 0) {
            updateChipsVisuals()
            return
        }
        lastCategoryChipsSignature = signature

        binding.chipGroupCategories.removeAllViews()

        val textPrimaryColor = if (isNight) android.graphics.Color.WHITE else android.graphics.Color.parseColor("#0F172A")
        val textSecondaryColor = if (isNight) android.graphics.Color.parseColor("#94A3B8") else android.graphics.Color.parseColor("#64748B")
        val activeBgColor = ColorStateList.valueOf(getAlphaColor(accentColor, 0.15f))
        val inactiveBgColor = ColorStateList.valueOf(if (isNight) android.graphics.Color.parseColor("#1E293B") else android.graphics.Color.parseColor("#F1F5F9"))

        val chipAll = com.google.android.material.chip.Chip(this).apply {
            id = View.generateViewId()
            text = "Все"
            isCheckable = true
            isChecked = (activeCategoryFilter == "ALL")
            chipIcon = ContextCompat.getDrawable(this@ChatListActivity, R.drawable.ic_nav_chats)
            isChipIconVisible = true
            chipIconTint = ColorStateList.valueOf(if (isChecked) accentColor else textSecondaryColor)
            setChipBackgroundColor(if (isChecked) activeBgColor else inactiveBgColor)
            setTextColor(if (isChecked) accentColor else textPrimaryColor)
            chipCornerRadius = 18 * density
            chipStrokeWidth = if (isChecked) (1.5f * density) else 0f
            chipStrokeColor = ColorStateList.valueOf(accentColor)
        }
        binding.chipGroupCategories.addView(chipAll)

        val customCategoriesList = mutableListOf<Pair<String, List<String>>>()
        try {
            val array = org.json.JSONArray(customCatsJson)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val catName = obj.optString("name", "")
                val chatsArr = obj.optJSONArray("chats")
                val chatsList = mutableListOf<String>()
                if (chatsArr != null) {
                    for (j in 0 until chatsArr.length()) {
                        chatsList.add(chatsArr.optString(j))
                    }
                }
                if (catName.isNotEmpty()) {
                    customCategoriesList.add(Pair(catName, chatsList))
                }
            }
        } catch (_: Exception) {}

        for (cat in customCategoriesList) {
            val chipCustom = com.google.android.material.chip.Chip(this).apply {
                id = View.generateViewId()
                text = cat.first
                isCheckable = true
                isChecked = (activeCategoryFilter == cat.first)
                val iconRes = getCategoryIconRes(cat.first)
                chipIcon = ContextCompat.getDrawable(this@ChatListActivity, iconRes)
                isChipIconVisible = true
                chipIconTint = ColorStateList.valueOf(if (isChecked) accentColor else textSecondaryColor)
                setChipBackgroundColor(if (isChecked) activeBgColor else inactiveBgColor)
                setTextColor(if (isChecked) accentColor else textPrimaryColor)
                chipCornerRadius = 18 * density
                chipStrokeWidth = if (isChecked) (1.5f * density) else 0f
                chipStrokeColor = ColorStateList.valueOf(accentColor)
            }
            binding.chipGroupCategories.addView(chipCustom)
        }

        binding.chipGroupCategories.setOnCheckedStateChangeListener { group, checkedIds ->
            if (checkedIds.isEmpty()) return@setOnCheckedStateChangeListener
            val selectedChip = group.findViewById<com.google.android.material.chip.Chip>(checkedIds.first())
            val selectedTitle = selectedChip?.text?.toString() ?: "Все"
            activeCategoryFilter = if (selectedTitle == "Все") "ALL" else selectedTitle
            updateChipsVisuals()
            applyCategoryFilter()
        }
        updateChipsVisuals()
    }

    private fun updateChipsVisuals() {
        if (!::binding.isInitialized) return
        val group = binding.chipGroupCategories
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isNight = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val textPrimaryColor = if (isNight) android.graphics.Color.WHITE else android.graphics.Color.parseColor("#0F172A")
        val textSecondaryColor = if (isNight) android.graphics.Color.parseColor("#94A3B8") else android.graphics.Color.parseColor("#64748B")
        val activeBgColor = ColorStateList.valueOf(getAlphaColor(accentColor, 0.15f))
        val inactiveBgColor = ColorStateList.valueOf(if (isNight) android.graphics.Color.parseColor("#1E293B") else android.graphics.Color.parseColor("#F1F5F9"))
        val density = resources.displayMetrics.density

        for (i in 0 until group.childCount) {
            val chip = group.getChildAt(i) as? com.google.android.material.chip.Chip ?: continue
            val chipTitle = chip.text?.toString() ?: ""
            val isChecked = (activeCategoryFilter == "ALL" && chipTitle == "Все") || (activeCategoryFilter == chipTitle)
            
            chip.isChecked = isChecked
            chip.chipIconTint = ColorStateList.valueOf(if (isChecked) accentColor else textSecondaryColor)
            chip.setChipBackgroundColor(if (isChecked) activeBgColor else inactiveBgColor)
            chip.setTextColor(if (isChecked) accentColor else textPrimaryColor)
            chip.chipStrokeWidth = if (isChecked) (1.5f * density) else 0f
            chip.chipStrokeColor = ColorStateList.valueOf(accentColor)
        }
    }

    private fun applyCategoryFilter() {
        if (!::adapter.isInitialized) return
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val customCatsJson = sharedPrefs.getString("custom_categories_json", "[]") ?: "[]"

        val filtered = if (activeCategoryFilter == "ALL") {
            allChats
        } else {
            var targetChats = listOf<String>()
            try {
                val array = org.json.JSONArray(customCatsJson)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val catName = obj.optString("name", "")
                    if (catName.equals(activeCategoryFilter, ignoreCase = true)) {
                        val chatsArr = obj.optJSONArray("chats")
                        if (chatsArr != null) {
                            val list = mutableListOf<String>()
                            for (j in 0 until chatsArr.length()) {
                                list.add(chatsArr.optString(j))
                            }
                            targetChats = list
                        }
                        break
                    }
                }
            } catch (_: Exception) {}

            allChats.filter { chat ->
                targetChats.any { target ->
                    chat.name.equals(target, ignoreCase = true) || chat.id.equals(target, ignoreCase = true)
                }
            }
        }
        adapter.updateList(filtered)
        updateEmptyState()
    }

    private fun setupBottomNav() {
        if (!::binding.isInitialized) return
        val blurTarget = (binding.root as? ViewGroup)
            ?: window.decorView.findViewById<ViewGroup>(android.R.id.content)
        val navView = PrimeBottomNavHelper.setup(
            activity = this,
            activeTab = PrimeBottomNavHelper.NavTab.CHATS,
            blurTargetRoot = blurTarget,
            hideOnTabletOrEmbedded = false,
            onBeforeNavigate = {
                if (isContactDialogVisible.value) {
                    isContactDialogVisible.value = false
                    stopBluetoothScan()
                }
            },
            onSameTabReselect = {
                binding.recyclerViewChats.smoothScrollToPosition(0)
            }
        ) ?: return

        ViewCompat.setOnApplyWindowInsetsListener(navView) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            PrimeBottomNavHelper.applyWindowInsetsMargins(v, systemBars, cutout, parentAlreadyAppliesCutout = true)
            if (::binding.isInitialized) {
                val navStyle = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                    .getString("navigation_style", "island") ?: "island"
                applyPanelHorizontalMargins(navStyle, v)
            }
            insets
        }
        ViewCompat.requestApplyInsets(navView)

        val hapticTap = { view: View ->
            try {
                view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            } catch (_: Exception) {}
        }

        val openArchiveOnLongPress = View.OnLongClickListener { v ->
            if (!ArchiveManager.isArchiveEnabled(this)) return@OnLongClickListener false
            hapticTap(v)
            if (isContactDialogVisible.value) {
                isContactDialogVisible.value = false
                stopBluetoothScan()
            }
            PrimeTransitions.startActivityWithTransition(this, Intent(this, ArchiveActivity::class.java))
            true
        }

        navView.setOnLongClickListener(null)
        navView.isLongClickable = false
        navView.findViewById<View>(R.id.btnNavChats)?.setOnLongClickListener(openArchiveOnLongPress)
        listOf(R.id.btnNavAi, R.id.btnNavHub, R.id.btnNavProfile).forEach { id ->
            navView.findViewById<View>(id)?.apply {
                setOnLongClickListener(null)
                isLongClickable = false
            }
        }
    }

    private fun openHeaderSearch() {
        backCallback.isEnabled = true
        val header = binding.layoutIslandHeader

        header.tvHeaderTitle.animate().cancel()
        header.etHeaderSearch.animate().cancel()
        header.layoutHeaderNormalButtons.animate().cancel()
        header.btnHeaderSearchClear.animate().cancel()

        header.tvHeaderTitle.visibility = View.GONE
        header.layoutHeaderNormalButtons.visibility = View.GONE

        header.etHeaderSearch.alpha = 0f
        header.etHeaderSearch.visibility = View.VISIBLE
        header.etHeaderSearch.animate()
            .alpha(1f)
            .setDuration(180)
            .start()

        header.btnHeaderSearchClear.alpha = 0f
        val transition = TransitionSet().apply {
            addTransition(Fade())
            addTransition(ChangeBounds())
            interpolator = FastOutSlowInInterpolator()
            duration = 200
        }
        TransitionManager.beginDelayedTransition(binding.root as ViewGroup, transition)
        header.btnHeaderSearchClear.visibility = View.VISIBLE
        header.btnHeaderSearchClear.animate()
            .alpha(1f)
            .setDuration(180)
            .start()

        header.etHeaderSearch.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        @Suppress("DEPRECATION")
        imm?.showSoftInput(header.etHeaderSearch, InputMethodManager.SHOW_IMPLICIT)
        updateBackCallbackState()
    }

    private fun closeHeaderSearch() {
        stopBluetoothScan()
        val header = binding.layoutIslandHeader

        header.tvHeaderTitle.animate().cancel()
        header.etHeaderSearch.animate().cancel()
        header.layoutHeaderNormalButtons.animate().cancel()
        header.btnHeaderSearchClear.animate().cancel()

        header.etHeaderSearch.text?.clear()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(header.etHeaderSearch.windowToken, 0)
        header.etHeaderSearch.clearFocus()

        header.etHeaderSearch.visibility = View.GONE
        val transition = TransitionSet().apply {
            addTransition(Fade())
            addTransition(ChangeBounds())
            interpolator = FastOutSlowInInterpolator()
            duration = 200
        }
        TransitionManager.beginDelayedTransition(binding.root as ViewGroup, transition)
        header.btnHeaderSearchClear.visibility = View.GONE

        header.tvHeaderTitle.alpha = 0f
        header.tvHeaderTitle.visibility = View.VISIBLE
        header.tvHeaderTitle.animate()
            .alpha(1f)
            .setDuration(180)
            .start()

        header.layoutHeaderNormalButtons.alpha = 0f
        header.layoutHeaderNormalButtons.visibility = View.VISIBLE
        header.layoutHeaderNormalButtons.animate()
            .alpha(1f)
            .setDuration(180)
            .start()

        performSearchQuery("")
        updateBackCallbackState()
    }

    private fun setupIslandHeaderView() {
        if (!::binding.isInitialized) return

        val blurTarget = (binding.root as? ViewGroup)
            ?: window.decorView.findViewById<ViewGroup>(android.R.id.content)
            ?: (window.decorView as ViewGroup)
        val overlayColor = getDefaultBlurOverlayColor(this)
        val windowBg = window.decorView.background
        binding.layoutIslandHeader.islandHeaderItem.setupBlur(blurTarget, 18f, overlayColor, windowBg)
        binding.layoutBottomSelectionMode.setupBlur(blurTarget, 18f, overlayColor, windowBg)
        binding.blurRightPaneEmpty.setupBlurTarget(
            blurTarget = binding.rightPaneBlurTarget,
            blurRadius = 18f,
            tintColor = overlayColor,
            frameClearDrawable = windowBg
        )

        binding.layoutIslandHeader.btnHeaderDownloads.setOnClickListener { SearchHubActivity.openWithPermissionCheck(this, initialTab = "files") }
        binding.layoutIslandHeader.pillHeaderHubUpdate.setOnClickListener { SearchHubActivity.openWithPermissionCheck(this, initialTab = "files") }
        binding.layoutIslandHeader.btnHeaderSearch.visibility = View.GONE
        binding.layoutIslandHeader.btnHeaderSearch.setOnClickListener(null)
        binding.layoutIslandHeader.btnHeaderSearchClear.setOnClickListener { closeHeaderSearch() }
        binding.layoutIslandHeader.tvHeaderTitle.setOnLongClickListener { v ->
            if (!ArchiveManager.isArchiveEnabled(this)) return@setOnLongClickListener false
            try { v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP) } catch (_: Exception) {}
            PrimeTransitions.startActivityWithTransition(this, Intent(this, ArchiveActivity::class.java))
            true
        }

        binding.layoutIslandHeader.etHeaderSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                performSearchQuery(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.layoutIslandHeader.etHeaderSearch.setOnEditorActionListener { _, actionId, event ->
            val isSubmit = actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH ||
                actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE ||
                (event != null && event.keyCode == android.view.KeyEvent.KEYCODE_ENTER && event.action == android.view.KeyEvent.ACTION_DOWN)
            if (isSubmit) {
                val query = binding.layoutIslandHeader.etHeaderSearch.text?.toString()?.trim().orEmpty()
                if (query.startsWith("/") && PluginRuntime.hasMatchingCommand(this, query)) {
                    closeHeaderSearch()
                    PluginRuntime.dispatchCommandAsync(this, query) { res ->
                        if (res != null && !isFinishing && !isDestroyed) {
                            val txt = if (res.success) res.output else res.error
                            if (txt.isNotBlank()) {
                                PrimeNotification.show(this, txt.take(140))
                            }
                        }
                    }
                    return@setOnEditorActionListener true
                } else if (query.isNotBlank()) {
                    PluginRuntime.dispatchSearch(this, query, "ChatListActivity")
                }
            }
            false
        }

        if (mediaIslandController == null) {
            mediaIslandController = ChatListMediaIslandController(
                activity = this,
                binding = binding,
                onNavigateToSource = { source -> openActiveMediaSourceChat(source) },
                onVisibilityChanged = { setupCategoryChips() }
            ).also { it.attach() }
        }

        binding.layoutIslandHeader.ivHeaderAvatar.setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            PrimeTransitions.startActivityWithTransition(this, intent)
        }
        binding.layoutIslandHeader.tvHeaderInitials.setOnClickListener {
            binding.layoutIslandHeader.ivHeaderAvatar.performClick()
        }
        binding.layoutIslandHeader.ivHeaderAvatar.setOnLongClickListener {
            showLogoutDialog()
            true
        }

        binding.layoutIslandHeader.tsHeaderSelectionCount.setFactory {
            val accentColor = ColorAccentManager.getCurrentAccentColor(this)
            val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
            android.widget.TextView(this).apply {
                setTextColor(onAccent)
                textSize = 14f
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                fontFeatureSettings = "tnum"
                includeFontPadding = false
                gravity = android.view.Gravity.CENTER
            }
        }
        binding.layoutIslandHeader.tsHeaderSelectionCount.inAnimation = android.view.animation.AnimationUtils.loadAnimation(this, R.anim.slide_in_bottom)
        binding.layoutIslandHeader.tsHeaderSelectionCount.outAnimation = android.view.animation.AnimationUtils.loadAnimation(this, R.anim.slide_out_top)

        binding.layoutIslandHeader.btnHeaderSelectionCancel.setOnClickListener {
            adapter.clearSelection()
        }

        binding.layoutIslandHeader.btnHeaderSelectionPin.setOnClickListener {
            val selected = adapter.selectedItems.filter { !isSystemChat(it) }
            if (selected.isEmpty()) {
                PrimeNotification.show(this, "Служебные чаты нельзя закрепить")
                adapter.clearSelection()
                return@setOnClickListener
            }
            val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val editor = sp.edit()
            var anyPinned = false
            selected.forEach { id ->
                val isPinned = sp.getBoolean("is_pinned_$id", false)
                if (isPinned) anyPinned = true
            }
            selected.forEachIndexed { index, id ->
                val setPinned = !anyPinned
                editor.putBoolean("is_pinned_$id", setPinned)
                if (setPinned) {
                    editor.putInt("pinned_order_$id", index)
                } else {
                    editor.remove("pinned_order_$id")
                }
            }
            editor.apply()
            PrimeNotification.show(this, if (!anyPinned) "Чаты закреплены" else "Чаты откреплены")
            adapter.clearSelection()
            val newChats = loadContacts()
            chatListState.clear()
            chatListState.addAll(newChats)
            allChats = ArrayList(chatListState)
            adapter.updateList(allChats)
            updateEmptyState()
        }

        binding.layoutIslandHeader.btnHeaderSelectionMute.setOnClickListener {
            val selected = adapter.selectedItems.filter { !isSystemChat(it) }
            if (selected.isEmpty()) {
                PrimeNotification.show(this, "Уведомления для служебного чата изменить нельзя")
                adapter.clearSelection()
                return@setOnClickListener
            }
            val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val editor = sp.edit()
            val now = System.currentTimeMillis()
            var anyMuted = false
            selected.forEach { id ->
                val chat = allChats.find { it.id == id }
                val isIdMuted = sp.getLong("mute_until_$id", 0L) > now
                val isNameMuted = chat != null && !chat.name.isNullOrBlank() && sp.getLong("mute_until_${chat.name}", 0L) > now
                if (isIdMuted || isNameMuted) anyMuted = true
            }
            val newMuteValue = if (anyMuted) 0L else Long.MAX_VALUE
            selected.forEach { id ->
                val chat = allChats.find { it.id == id }
                editor.putLong("mute_until_$id", newMuteValue)
                if (BluetoothAdapter.checkBluetoothAddress(id.uppercase(Locale.US))) {
                    editor.putLong("mute_until_${id.uppercase(Locale.US)}", newMuteValue)
                }
                if (chat != null && !chat.name.isNullOrBlank()) {
                    editor.putLong("mute_until_${chat.name}", newMuteValue)
                }
                if (!anyMuted) {
                    PrimeNotification.cancelNotificationForUser(this, chat?.name, id)
                }
            }
            editor.apply()
            PrimeNotification.show(this, if (!anyMuted) "Уведомления отключены" else "Уведомления включены")

            val initialChats = loadContacts()
            chatListState.clear()
            chatListState.addAll(initialChats)
            allChats = ArrayList(chatListState)
            adapter.updateList(allChats)
            adapter.clearSelection()
            updateBackCallbackState()
        }

        binding.layoutIslandHeader.btnHeaderSelectionDelete.setOnClickListener {
            val selected = adapter.selectedItems.filter { !isSystemChat(it) }
            if (selected.isEmpty()) {
                PrimeNotification.show(this, "Служебный чат нельзя удалить")
                adapter.clearSelection()
                return@setOnClickListener
            }
            PrimeBlurDialog.show(
                activity = this,
                title = "Удалить чаты",
                message = "Удалить выбранные чаты (${selected.size}) и их историю безвозвратно?",
                positiveText = "Удалить",
                negativeText = "Отмена",
                isPositiveDanger = true,
                onPositive = {
                    selected.forEach { id ->
                        val chat = allChats.find { it.id == id }
                        if (chat != null) deleteContact(chat)
                    }
                    adapter.clearSelection()
                    updateBackCallbackState()
                }
            )
        }

        binding.layoutIslandHeader.btnHeaderSelectionArchive.setOnClickListener {
            if (!ArchiveManager.isArchiveEnabled(this)) return@setOnClickListener
            val toArchive = adapter.selectedItems.toList()
            if (toArchive.isNotEmpty()) {
                ArchiveManager.archiveItems(this, toArchive)
                PrimeNotification.show(this, "Отправлено в архив: ${toArchive.size}")
                adapter.clearSelection()
                updateBackCallbackState()
                reloadChatsFromDb()
            }
        }

        binding.layoutIslandHeader.btnHeaderSelectionMore.setOnClickListener { view ->
            val menu = PrimePopupMenu.create(this, view)
            if (ArchiveManager.isArchiveEnabled(this)) {
                menu.addItem("В архив", R.drawable.ic_book) {
                    val toArchive = adapter.selectedItems.toList()
                    if (toArchive.isNotEmpty()) {
                        ArchiveManager.archiveItems(this, toArchive)
                        PrimeNotification.show(this, "Отправлено в архив: ${toArchive.size}")
                        adapter.clearSelection()
                        updateBackCallbackState()
                        reloadChatsFromDb()
                    }
                }
            }
            val nonSystemSelected = adapter.selectedItems.filter { !isSystemChat(it) }
            if (nonSystemSelected.isNotEmpty()) {
                menu.addItem("Прочитать всё", R.drawable.ic_done_all) {
                    nonSystemSelected.forEach { id ->
                        ChatHistoryManager.markIncomingMessagesAsRead(this, id, id)
                    }
                    PrimeNotification.show(this, "Помечено как прочитанное")
                    adapter.clearSelection()
                    updateBackCallbackState()
                    reloadChatsFromDb()
                }
            }
            menu.show()
        }

        setupBottomSelectionView()
    }

    private fun openActiveMediaSourceChat(source: ActiveMediaSource) {
        val resolution = ActiveMediaNavigationHelper.resolveDestination(
            source = source,
            chats = allChats,
            displayNameLookup = { id, name -> AvatarManager.getContactDisplayName(this, id, name, null) },
            boundMacLookup = { name -> DeviceBindingManager.getSecureDeviceMac(this, name) }
        )
        when (resolution) {
            is ActiveMediaNavigationTarget.Notes -> {
                if (::adapter.isInitialized) {
                    adapter.activeChatId = "notes_chat_item"
                }
                val notesIntent = Intent(this, ChatPersonActivity::class.java).apply {
                    putExtra("EXTRA_CHAT_NAME", "Заметки")
                    putExtra("EXTRA_DEVICE_ADDRESS", "notes_chat_item")
                    putExtra("EXTRA_IS_NOTES", true)
                    if (!resolution.messageId.isNullOrEmpty()) {
                        putExtra("EXTRA_TARGET_MESSAGE_ID", resolution.messageId)
                    }
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                PrimeTransitions.startActivityWithTransition(this, notesIntent)
            }
            is ActiveMediaNavigationTarget.AiChat -> {
                val aiIntent = Intent(this, AiChatActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                startActivity(aiIntent)
                PrimeTransitions.applyOpenTransition(this)
            }
            is ActiveMediaNavigationTarget.PeerChat -> {
                navigateToChatPerson(
                    targetName = resolution.targetName,
                    deviceAddress = resolution.deviceAddress,
                    targetMessageId = resolution.messageId
                )
            }
            ActiveMediaNavigationTarget.MusicDialogFallback -> {
                if (PrimeMusicManager.getCurrentTrack() != null) {
                    PrimeMusicPlayerDialog(this).show(null, PrimeMusicManager.getCurrentPlaylist())
                }
            }
        }
    }

    private fun isSystemChat(id: String): Boolean {
        if (id == "ai_prime_chat" || id == "notes_chat_item") return true
        val chat = allChats.find { it.id == id }
        if (chat != null && (chat.name.equals("Заметки", ignoreCase = true) || chat.name.equals("Prime AI", ignoreCase = true))) return true
        return false
    }

    private fun setHeaderNormalContentVisibility(visibility: Int) {
        if (!::binding.isInitialized) return
        binding.layoutIslandHeader.layoutHeaderAvatarContainer.visibility = visibility
        binding.layoutIslandHeader.layoutHeaderCenterContainer.visibility = visibility
        binding.layoutIslandHeader.layoutHeaderActionsContainer.visibility = visibility
    }

    private fun applySelectionModeStyling() {
        if (!::binding.isInitialized) return
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val isDark = SettingsSupport.isDarkThemeActive(this)
        val density = resources.displayMetrics.density

        val islandSurface = if (isDark) android.graphics.Color.parseColor("#131C2E") else android.graphics.Color.parseColor("#F3F6FA")
        var readableAccent = ColorUtils.setAlphaComponent(accentColor, 255)
        if (ColorUtils.calculateContrast(readableAccent, islandSurface) < 4.5) {
            val pole = if (isDark) android.graphics.Color.WHITE else android.graphics.Color.parseColor("#0F172A")
            var ratio = 0.14f
            while (ratio <= 0.9f) {
                readableAccent = ColorUtils.blendARGB(readableAccent, pole, ratio)
                if (ColorUtils.calculateContrast(readableAccent, islandSurface) >= 4.5) break
                ratio += 0.08f
            }
        }
        val onAccentColor = ColorAccentManager.getOnAccentColor(readableAccent)

        val primaryInk = ContextCompat.getColor(this, R.color.prime_text_primary)
        val primaryInkList = ColorStateList.valueOf(primaryInk)
        val dangerColor = ContextCompat.getColor(this, R.color.prime_danger)
        val dangerList = ColorStateList.valueOf(dangerColor)

        val selectionOverlayBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 28f * density
            setColor(ColorUtils.setAlphaComponent(readableAccent, if (isDark) 52 else 28))
        }

        val countPillBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 16f * density
            setColor(readableAccent)
        }

        val makeDangerPillDrawable = {
            val shape = GradientDrawable().apply {
                this.shape = GradientDrawable.RECTANGLE
                cornerRadius = 18f * density
                setColor(ColorUtils.setAlphaComponent(dangerColor, if (isDark) 44 else 24))
            }
            android.graphics.drawable.InsetDrawable(
                shape,
                (4 * density).toInt(),
                (6 * density).toInt(),
                (4 * density).toInt(),
                (6 * density).toInt()
            )
        }

        binding.layoutIslandHeader.layoutHeaderSelectionMode.background = selectionOverlayBg
        binding.layoutIslandHeader.pillHeaderSelectionCount.background = countPillBg
        binding.layoutIslandHeader.btnHeaderSelectionCancel.imageTintList = primaryInkList
        binding.layoutIslandHeader.btnHeaderSelectionPin.imageTintList = primaryInkList
        binding.layoutIslandHeader.btnHeaderSelectionMute.imageTintList = primaryInkList
        binding.layoutIslandHeader.btnHeaderSelectionArchive.imageTintList = primaryInkList
        binding.layoutIslandHeader.btnHeaderSelectionMore.imageTintList = primaryInkList
        binding.layoutIslandHeader.btnHeaderSelectionDelete.imageTintList = dangerList
        binding.layoutIslandHeader.btnHeaderSelectionDelete.background = makeDangerPillDrawable()
        (binding.layoutIslandHeader.tsHeaderSelectionCount.currentView as? android.widget.TextView)?.setTextColor(onAccentColor)
        (binding.layoutIslandHeader.tsHeaderSelectionCount.nextView as? android.widget.TextView)?.setTextColor(onAccentColor)

        binding.pillBottomSelectionCount.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 16f * density
            setColor(readableAccent)
        }
        binding.btnBottomSelectionCancel.imageTintList = primaryInkList
        binding.btnBottomSelectionPin.imageTintList = primaryInkList
        binding.btnBottomSelectionMute.imageTintList = primaryInkList
        binding.btnBottomSelectionArchive.imageTintList = primaryInkList
        binding.btnBottomSelectionMore.imageTintList = primaryInkList
        binding.btnBottomSelectionDelete.imageTintList = dangerList
        binding.btnBottomSelectionDelete.background = makeDangerPillDrawable()
        (binding.tsBottomSelectionCount.currentView as? android.widget.TextView)?.setTextColor(onAccentColor)
        (binding.tsBottomSelectionCount.nextView as? android.widget.TextView)?.setTextColor(onAccentColor)
    }

    private fun setupBottomSelectionView() {
        if (!::binding.isInitialized) return

        binding.tsBottomSelectionCount.setFactory {
            val accentColor = ColorAccentManager.getCurrentAccentColor(this)
            val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
            android.widget.TextView(this).apply {
                setTextColor(onAccent)
                textSize = 14f
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                fontFeatureSettings = "tnum"
                includeFontPadding = false
                gravity = android.view.Gravity.CENTER
            }
        }
        binding.tsBottomSelectionCount.inAnimation = android.view.animation.AnimationUtils.loadAnimation(this, R.anim.slide_in_bottom)
        binding.tsBottomSelectionCount.outAnimation = android.view.animation.AnimationUtils.loadAnimation(this, R.anim.slide_out_top)

        binding.btnBottomSelectionCancel.setOnClickListener {
            adapter.clearSelection()
        }

        binding.btnBottomSelectionPin.setOnClickListener {
            val selected = adapter.selectedItems.filter { !isSystemChat(it) }
            if (selected.isEmpty()) {
                PrimeNotification.show(this, "Служебные чаты нельзя закрепить")
                adapter.clearSelection()
                return@setOnClickListener
            }
            PrimeNotification.show(this, "Закрепление скоро появится")
            adapter.clearSelection()
        }

        binding.btnBottomSelectionMute.setOnClickListener {
            val selected = adapter.selectedItems.filter { !isSystemChat(it) }
            if (selected.isEmpty()) {
                PrimeNotification.show(this, "Уведомления для служебного чата изменить нельзя")
                adapter.clearSelection()
                return@setOnClickListener
            }
            val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
            val editor = sp.edit()
            val now = System.currentTimeMillis()
            var anyMuted = false
            selected.forEach { id ->
                val chat = allChats.find { it.id == id }
                val isIdMuted = sp.getLong("mute_until_$id", 0L) > now
                val isNameMuted = chat != null && !chat.name.isNullOrBlank() && sp.getLong("mute_until_${chat.name}", 0L) > now
                if (isIdMuted || isNameMuted) anyMuted = true
            }
            val newMuteValue = if (anyMuted) 0L else Long.MAX_VALUE
            selected.forEach { id ->
                val chat = allChats.find { it.id == id }
                editor.putLong("mute_until_$id", newMuteValue)
                if (BluetoothAdapter.checkBluetoothAddress(id.uppercase(Locale.US))) {
                    editor.putLong("mute_until_${id.uppercase(Locale.US)}", newMuteValue)
                }
                if (chat != null && !chat.name.isNullOrBlank()) {
                    editor.putLong("mute_until_${chat.name}", newMuteValue)
                }
                if (!anyMuted) {
                    PrimeNotification.cancelNotificationForUser(this, chat?.name, id)
                }
            }
            editor.apply()
            PrimeNotification.show(this, if (!anyMuted) "Уведомления отключены" else "Уведомления включены")

            val initialChats = loadContacts()
            chatListState.clear()
            chatListState.addAll(initialChats)
            allChats = ArrayList(chatListState)
            adapter.updateList(allChats)
            adapter.clearSelection()
            updateBackCallbackState()
        }

        binding.btnBottomSelectionDelete.setOnClickListener {
            val selected = adapter.selectedItems.filter { !isSystemChat(it) }
            if (selected.isEmpty()) {
                PrimeNotification.show(this, "Служебный чат нельзя удалить")
                adapter.clearSelection()
                return@setOnClickListener
            }
            PrimeBlurDialog.show(
                activity = this,
                title = "Удалить чаты",
                message = "Удалить выбранные чаты (${selected.size}) и их историю безвозвратно?",
                positiveText = "Удалить",
                negativeText = "Отмена",
                isPositiveDanger = true,
                onPositive = {
                    selected.forEach { id ->
                        val chat = allChats.find { it.id == id }
                        if (chat != null) deleteContact(chat)
                    }
                    adapter.clearSelection()
                    updateBackCallbackState()
                }
            )
        }

        binding.btnBottomSelectionArchive.setOnClickListener {
            if (!ArchiveManager.isArchiveEnabled(this)) return@setOnClickListener
            val toArchive = adapter.selectedItems.toList()
            if (toArchive.isNotEmpty()) {
                ArchiveManager.archiveItems(this, toArchive)
                PrimeNotification.show(this, "Отправлено в архив: ${toArchive.size}")
                adapter.clearSelection()
                updateBackCallbackState()
                reloadChatsFromDb()
            }
        }

        binding.btnBottomSelectionMore.setOnClickListener { view ->
            val menu = PrimePopupMenu.create(this, view)
            if (ArchiveManager.isArchiveEnabled(this)) {
                menu.addItem("В архив", R.drawable.ic_book) {
                    val toArchive = adapter.selectedItems.toList()
                    if (toArchive.isNotEmpty()) {
                        ArchiveManager.archiveItems(this, toArchive)
                        PrimeNotification.show(this, "Отправлено в архив: ${toArchive.size}")
                        adapter.clearSelection()
                        updateBackCallbackState()
                        reloadChatsFromDb()
                    }
                }
            }
            val nonSystemSelected = adapter.selectedItems.filter { !isSystemChat(it) }
            if (nonSystemSelected.isNotEmpty()) {
                menu.addItem("Прочитать всё", R.drawable.ic_done_all) {
                    nonSystemSelected.forEach { id ->
                        ChatHistoryManager.markIncomingMessagesAsRead(this, id, id)
                    }
                    PrimeNotification.show(this, "Помечено как прочитанное")
                    adapter.clearSelection()
                    updateBackCallbackState()
                    reloadChatsFromDb()
                }
            }
            menu.show()
        }
    }

    private fun showLogoutDialog() {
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

    private fun deleteContact(contact: ChatModel) {
        if (contact.id == "ai_prime_chat") {
            PrimeNotification.show(this, "AI Чат нельзя удалить из списка")
            return
        }
        if (contact.id == NotesHelper.NOTES_DEVICE_ID ||
            contact.name.equals(NotesHelper.NOTES_CANONICAL_NAME, ignoreCase = true)
        ) {
            PrimeNotification.show(this, "Заметки нельзя удалить")
            return
        }
        val targetName = contact.name
        val targetId = contact.id
        
        // Pause background auto-reconnects during undo window without tearing down socket yet
        PrimeBluetoothService.cancelReconnect(this, targetId)
        PrimeBluetoothService.cancelReconnect(this, targetName)
        if (activeEmbeddedChatViewController?.let { it.activeTargetUsername == targetName || it.activeDeviceAddress == targetId } == true) {
            activeEmbeddedChatViewController?.closeEmbeddedChat()
        }

        // Remove from UI immediately for responsiveness
        allChats = allChats.filter { !it.id.equals(targetId, ignoreCase = true) }
        val iterator = chatListState.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().id.equals(targetId, ignoreCase = true)) {
                iterator.remove()
            }
        }
        
        if (::adapter.isInitialized) {
            adapter.updateList(allChats)
        }
        updateEmptyState()
        binding.recyclerViewChats.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)

        // Save state immediately so it's gone across app restarts
        saveContacts()

        var isCancelled = false
        PrimeNotification.show(this, "Удаление чата с $targetName...", onUndo = {
            isCancelled = true
            // Restore chat and re-allow reconnects
            PrimeBluetoothService.allowReconnect(this, targetId)
            PrimeBluetoothService.allowReconnect(this, targetName)
            BluetoothConnectionManager.getInstance().unblockMacAddress(targetId)
            allChats = (allChats + contact).sortedByDescending { it.time }
            chatListState.add(contact)
            chatListState.sortByDescending { it.time }
            if (::adapter.isInitialized) {
                adapter.updateList(allChats)
            }
            updateEmptyState()
            saveContacts()
        })

        // Execute actual deletion in background with delay to allow undo
        Thread {
            try {
                Thread.sleep(5000) // 5 seconds for undo
            } catch (e: Exception) {}
            
            if (isCancelled) return@Thread
            
            val resolvedMac = DeviceBindingManager.getSecureDeviceMac(applicationContext, targetName) ?: ""
            var delivered = false
            try {
                val currentUser = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE).getString("current_user", "") ?: ""
                val myDisplayName = AvatarManager.getMyDisplayName(this)
                val payload = "DELETE_CHAT:login=$currentUser;name=$myDisplayName".toByteArray(Charsets.UTF_8)

                delivered = BluetoothSocketHolder.sendPacketAndWait(targetId, targetName, 8.toByte(), payload, 1200L)
                if (!delivered && resolvedMac.isNotEmpty() && !resolvedMac.equals(targetId, ignoreCase = true)) {
                    delivered = BluetoothSocketHolder.sendPacketAndWait(resolvedMac, targetName, 8.toByte(), payload, 1200L)
                }
                if (!delivered) {
                    delivered = BluetoothConnectionManager.getInstance().sendPacketAndWait(targetId, 8.toByte(), payload, 1200L)
                }
                if (!delivered && resolvedMac.isNotEmpty() && !resolvedMac.equals(targetId, ignoreCase = true)) {
                    delivered = BluetoothConnectionManager.getInstance().sendPacketAndWait(resolvedMac, 8.toByte(), payload, 1200L)
                }
                if (!delivered && targetName.isNotEmpty()) {
                    delivered = BluetoothConnectionManager.getInstance().sendPacketAndWait(targetName, 8.toByte(), payload, 1200L)
                }
                if (targetId.equals("PrimeDesktop", ignoreCase = true) || AvatarManager.isDesktopContact(this, targetName, targetId)) {
                    PrimeCompanionServer.broadcastPacket(8.toByte(), payload)
                    delivered = true
                }
                if (delivered) {
                    Thread.sleep(300L)
                } else {
                    if (targetId.isNotEmpty()) ChatHistoryManager.setPendingDeleteSync(applicationContext, targetId, true)
                    if (targetName.isNotEmpty()) ChatHistoryManager.setPendingDeleteSync(applicationContext, targetName, true)
                    if (resolvedMac.isNotEmpty()) ChatHistoryManager.setPendingDeleteSync(applicationContext, resolvedMac, true)
                }
            } catch (e: Exception) {
                Log.e("ChatListActivity", "Error sending deletion packet", e)
                if (targetId.isNotEmpty()) ChatHistoryManager.setPendingDeleteSync(applicationContext, targetId, true)
                if (targetName.isNotEmpty()) ChatHistoryManager.setPendingDeleteSync(applicationContext, targetName, true)
                if (resolvedMac.isNotEmpty()) ChatHistoryManager.setPendingDeleteSync(applicationContext, resolvedMac, true)
            } finally {
                PrimeBluetoothService.cancelReconnect(this, targetId)
                if (targetName.isNotEmpty()) PrimeBluetoothService.cancelReconnect(this, targetName)
                if (resolvedMac.isNotEmpty()) PrimeBluetoothService.cancelReconnect(this, resolvedMac)
                BluetoothConnectionManager.getInstance().blockMacAddress(targetId, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted from list")
                if (resolvedMac.isNotEmpty() && !resolvedMac.equals(targetId, ignoreCase = true)) {
                    BluetoothConnectionManager.getInstance().blockMacAddress(resolvedMac, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted from list")
                }
                BluetoothConnectionManager.getInstance().disconnect(targetId)
                if (resolvedMac.isNotEmpty() && !resolvedMac.equals(targetId, ignoreCase = true)) {
                    BluetoothConnectionManager.getInstance().disconnect(resolvedMac)
                }
                BluetoothSocketHolder.removeConnection(contact.id, contact.name)
                if (resolvedMac.isNotEmpty() && !resolvedMac.equals(contact.id, ignoreCase = true)) {
                    BluetoothSocketHolder.removeConnection(resolvedMac, contact.name)
                }
            }
            
            try {
                DeviceBindingManager.unbindDeviceSecurely(this, targetName, targetId)
                if (resolvedMac.isNotEmpty() && !resolvedMac.equals(targetId, ignoreCase = true)) {
                    DeviceBindingManager.unbindDeviceSecurely(this, targetName, resolvedMac)
                }
            } catch (e: Exception) {
                Log.w("ChatListActivity", "unbindDeviceSecurely failed: ${e.message}")
            }
            
            try {
                val bManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                val bAdapter = bManager.adapter
                val macToUnbond = when {
                    BluetoothAdapter.checkBluetoothAddress(contact.id) -> contact.id
                    BluetoothAdapter.checkBluetoothAddress(resolvedMac) -> resolvedMac
                    else -> null
                }
                if (bAdapter != null && bAdapter.isEnabled && macToUnbond != null) {
                    val device = bAdapter.getRemoteDevice(macToUnbond)
                    val removeBondMethod = device.javaClass.getMethod("removeBond")
                    removeBondMethod.invoke(device)
                }
            } catch (e: Exception) {
                Log.w("ChatListActivity", "Remove bond ignored: ${e.message}")
            }
            
            AvatarManager.clearContactAvatar(this, targetName, targetName, targetId)
            ChatHistoryManager.deleteHistoryCompletely(this, targetName, targetId)
            if (resolvedMac.isNotEmpty() && !resolvedMac.equals(targetId, ignoreCase = true)) {
                ChatHistoryManager.deleteHistoryCompletely(this, targetName, resolvedMac)
            }
            PrimeNotification.cancelNotificationForUser(this, targetName, targetId)
            val chatDeletedIntent = Intent("com.messenger.prime.CHAT_DELETED").apply {
                `package` = packageName
                putExtra("EXTRA_ADDRESS", targetId)
                putExtra("EXTRA_NAME", targetName)
                putExtra("EXTRA_LOCAL_NAME", targetName)
                if (resolvedMac.isNotEmpty()) putExtra("EXTRA_RESOLVED_MAC", resolvedMac)
            }
            sendBroadcast(chatDeletedIntent)
        }.start()
    }

    private val isNameEditDialogVisible = mutableStateOf(false)

    private fun setupSwipeToDelete() {
        val swipeHandler = object : androidx.recyclerview.widget.ItemTouchHelper.SimpleCallback(
            androidx.recyclerview.widget.ItemTouchHelper.UP or androidx.recyclerview.widget.ItemTouchHelper.DOWN,
            androidx.recyclerview.widget.ItemTouchHelper.LEFT
        ) {
            override fun isLongPressDragEnabled(): Boolean = adapter.isSelectionMode

            override fun getMovementFlags(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder): Int {
                if (viewHolder.itemViewType != 0) return makeMovementFlags(0, 0)
                val position = viewHolder.bindingAdapterPosition
                val currentList = adapter.getChatList()
                val action = ArchiveManager.getChatLeftSwipeAction(this@ChatListActivity)
                val swipeFlags = if (action == "none") {
                    0
                } else {
                    androidx.recyclerview.widget.ItemTouchHelper.LEFT
                }
                if (position in currentList.indices) {
                    val item = currentList[position]
                    if (item.id == "ai_prime_chat") return makeMovementFlags(0, 0)
                    if (item.id == NotesHelper.NOTES_DEVICE_ID || item.name.equals(NotesHelper.NOTES_CANONICAL_NAME, ignoreCase = true)) {
                        val notesSwipeFlags = if (action == "archive" || action == "mute") {
                            androidx.recyclerview.widget.ItemTouchHelper.LEFT
                        } else {
                            0
                        }
                        return makeMovementFlags(0, notesSwipeFlags)
                    }
                    if (item.isPinned) {
                        return makeMovementFlags(
                            androidx.recyclerview.widget.ItemTouchHelper.UP or androidx.recyclerview.widget.ItemTouchHelper.DOWN,
                            swipeFlags
                        )
                    }
                }
                return makeMovementFlags(0, swipeFlags)
            }

            override fun onMove(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
                val fromPos = viewHolder.bindingAdapterPosition
                val toPos = target.bindingAdapterPosition
                val currentList = adapter.getChatList()
                if (fromPos in currentList.indices && toPos in currentList.indices) {
                    val fromItem = currentList[fromPos]
                    val toItem = currentList[toPos]
                    if (fromItem.isPinned && toItem.isPinned) {
                        adapter.swapItems(fromPos, toPos)
                        
                        val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                        val editor = sp.edit()
                        val updatedList = adapter.getChatList()
                        updatedList.forEachIndexed { index, chat ->
                            if (chat.isPinned) {
                                editor.putInt("pinned_order_${chat.id}", index)
                                editor.putInt("pinned_order_${chat.name}", index)
                            }
                        }
                        editor.apply()
                        return true
                    }
                }
                return false
            }
            override fun getSwipeDirs(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder): Int {
                if (viewHolder.itemViewType != 0) return 0
                val position = viewHolder.bindingAdapterPosition
                val currentList = adapter.getChatList()
                if (position >= 0 && position < currentList.size) {
                    val item = currentList[position]
                    if (item.id == "ai_prime_chat") return 0
                    if (item.id == NotesHelper.NOTES_DEVICE_ID || item.name.equals(NotesHelper.NOTES_CANONICAL_NAME, ignoreCase = true)) {
                        val action = ArchiveManager.getChatLeftSwipeAction(this@ChatListActivity)
                        if (action != "archive" && action != "mute") return 0
                    }
                }
                return super.getSwipeDirs(recyclerView, viewHolder)
            }
            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                if (viewHolder is ChatListAdapter.ChatViewHolder) {
                    viewHolder.resetReveal()
                }
            }
            override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(viewHolder, actionState)
                if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && viewHolder is ChatListAdapter.ChatViewHolder) {
                    if (viewHolder.isRevealed) viewHolder.resetReveal()
                }
            }
            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.bindingAdapterPosition
                val currentList = adapter.getChatList()
                if (position >= 0 && position < currentList.size) {
                    val target = currentList[position]
                    val action = ArchiveManager.getChatLeftSwipeAction(this@ChatListActivity)
                    val isNotes = target.id == NotesHelper.NOTES_DEVICE_ID ||
                        target.name.equals(NotesHelper.NOTES_CANONICAL_NAME, ignoreCase = true)
                    if (target.id == "ai_prime_chat") {
                        viewHolder.itemView.translationX = 0f
                        adapter.notifyItemChanged(position)
                    } else {
                        when (action) {
                            "archive" -> {
                                if (ArchiveManager.isArchiveEnabled(this@ChatListActivity)) {
                                    ArchiveManager.archiveItems(this@ChatListActivity, listOf(target.id, target.name))
                                    PrimeNotification.show(this@ChatListActivity, "«${target.name}» отправлен в архив")
                                    reloadChatsFromDb()
                                } else {
                                    PrimeNotification.show(this@ChatListActivity, "Архив отключён в настройках")
                                    viewHolder.itemView.translationX = 0f
                                    adapter.notifyItemChanged(position)
                                }
                            }
                            "pin" -> {
                                if (isNotes) {
                                    PrimeNotification.show(this@ChatListActivity, "Заметки закреплены вверху списка")
                                    viewHolder.itemView.translationX = 0f
                                    adapter.notifyItemChanged(position)
                                } else {
                                    val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                                    val nextPinned = !sp.getBoolean("is_pinned_${target.id}", false)
                                    sp.edit().apply {
                                        putBoolean("is_pinned_${target.id}", nextPinned)
                                        if (nextPinned) putInt("pinned_order_${target.id}", 0) else remove("pinned_order_${target.id}")
                                    }.apply()
                                    PrimeNotification.show(
                                        this@ChatListActivity,
                                        if (nextPinned) "«${target.name}» закреплён" else "«${target.name}» откреплён"
                                    )
                                    viewHolder.itemView.translationX = 0f
                                    adapter.notifyItemChanged(position)
                                    reloadChatsFromDb()
                                }
                            }
                            "mute" -> {
                                val sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                                val now = System.currentTimeMillis()
                                val isMuted = sp.getLong("mute_until_${target.id}", 0L) > now ||
                                    (!target.name.isNullOrBlank() && sp.getLong("mute_until_${target.name}", 0L) > now)
                                val nextMute = if (isMuted) 0L else Long.MAX_VALUE
                                sp.edit().apply {
                                    putLong("mute_until_${target.id}", nextMute)
                                    if (!target.name.isNullOrBlank()) putLong("mute_until_${target.name}", nextMute)
                                }.apply()
                                if (!isMuted) {
                                    PrimeNotification.cancelNotificationForUser(this@ChatListActivity, target.name, target.id)
                                }
                                PrimeNotification.show(
                                    this@ChatListActivity,
                                    if (!isMuted) "Уведомления для «${target.name}» отключены" else "Уведомления включены"
                                )
                                viewHolder.itemView.translationX = 0f
                                adapter.notifyItemChanged(position)
                                reloadChatsFromDb()
                            }
                            "none" -> {
                                viewHolder.itemView.translationX = 0f
                                adapter.notifyItemChanged(position)
                            }
                            else -> {
                                if (isNotes) {
                                    PrimeNotification.show(this@ChatListActivity, "Заметки нельзя удалить")
                                    viewHolder.itemView.translationX = 0f
                                    adapter.notifyItemChanged(position)
                                } else {
                                    deleteContact(target)
                                }
                            }
                        }
                    }
                } else {
                    adapter.notifyItemChanged(position)
                }
            }
            override fun onChildDraw(c: android.graphics.Canvas, recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder, dX: Float, dY: Float, actionState: Int, isCurrentlyActive: Boolean) {
                val itemView = viewHolder.itemView
                val itemHeight = itemView.bottom - itemView.top

                if (dX < 0f) {
                    val visualAction = ArchiveManager.getChatLeftSwipeAction(this@ChatListActivity)
                    val position = viewHolder.bindingAdapterPosition
                    val currentList = adapter.getChatList()
                    val isNotes = position in currentList.indices && (
                        currentList[position].id == NotesHelper.NOTES_DEVICE_ID ||
                            currentList[position].name.equals(NotesHelper.NOTES_CANONICAL_NAME, ignoreCase = true)
                        )
                    if (isNotes && visualAction != "archive" && visualAction != "mute") {
                        super.onChildDraw(c, recyclerView, viewHolder, 0f, dY, actionState, isCurrentlyActive)
                        return
                    }

                    val paint = android.graphics.Paint()
                    val cornerRadius = 24.dpToPx()
                    val bgColor: Int
                    val iconRes: Int
                    when (visualAction) {
                        "archive" -> {
                            bgColor = ArchiveManager.resolveAccentColor(this@ChatListActivity)
                            iconRes = R.drawable.ic_archive
                        }
                        "pin" -> {
                            bgColor = ColorAccentManager.getCurrentAccentColor(this@ChatListActivity)
                            iconRes = R.drawable.ic_pin
                        }
                        "mute" -> {
                            bgColor = 0xFFF59E0B.toInt()
                            iconRes = R.drawable.ic_notifications_off
                        }
                        else -> {
                            bgColor = androidx.core.content.ContextCompat.getColor(this@ChatListActivity, R.color.prime_danger)
                            iconRes = R.drawable.ic_cancel
                        }
                    }

                    paint.color = bgColor
                    val background = android.graphics.RectF(itemView.right.toFloat() + dX, itemView.top.toFloat() + 6.dpToPx(), itemView.right.toFloat(), itemView.bottom.toFloat() - 6.dpToPx())
                    c.drawRoundRect(background, cornerRadius, cornerRadius, paint)

                    val icon = androidx.core.content.ContextCompat.getDrawable(this@ChatListActivity, iconRes)?.mutate()
                    icon?.let {
                        val iconMargin = (itemHeight - it.intrinsicHeight) / 2
                        val iconTop = itemView.top + iconMargin
                        val iconBottom = iconTop + it.intrinsicHeight
                        val iconRight = itemView.right - iconMargin
                        val iconLeft = iconRight - it.intrinsicWidth
                        it.setBounds(iconLeft, iconTop, iconRight, iconBottom)
                        it.setTint(android.graphics.Color.WHITE)
                        it.draw(c)
                    }
                }
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
            }
        }
        androidx.recyclerview.widget.ItemTouchHelper(swipeHandler).attachToRecyclerView(binding.recyclerViewChats)
    }

    private fun Int.dpToPx(): Float = (this * resources.displayMetrics.density)
    private fun updateEmptyState() {
        if (!::binding.isInitialized) return
        runOnUiThread {
            val isSearch = ::adapter.isInitialized && adapter.isSearchActive
            val isTeto = ColorAccentManager.isTetoTheme(this)
            val targetEmptyVis = if (isSearch) {
                if (allChats.isEmpty()) View.VISIBLE else View.GONE
            } else {
                if (isInitialLoadCompleted && chatListState.isEmpty()) View.VISIBLE else View.GONE
            }
            val targetEmptyText = if (isSearch) {
                if (currentSearchQuery.isEmpty()) "Начните вводить текст для поиска" else "По запросу «$currentSearchQuery» ничего не найдено"
            } else {
                if (isTeto) "0401 UTAU • Чатов пока нет" else "Нет активных чатов"
            }
            val visibilityChanged = binding.layoutEmptyState.visibility != targetEmptyVis
            if (visibilityChanged) {
                TransitionManager.beginDelayedTransition(binding.root, AutoTransition().setDuration(200))
            }
            val ivEmpty = binding.root.findViewById<ImageView>(R.id.ivEmptyState)
            if (isTeto) {
                ivEmpty?.visibility = View.VISIBLE
                ivEmpty?.setImageResource(R.drawable.ic_teto_empty_chat)
            } else {
                ivEmpty?.visibility = View.GONE
            }

            if (lastEmptyText != targetEmptyText) {
                lastEmptyText = targetEmptyText
                binding.tvEmptyState.text = targetEmptyText
            }

            if (isSearch) {
                binding.btnEmptyFindPeer.visibility = View.GONE
            } else {
                val accentColor = ColorAccentManager.getCurrentAccentColor(this)
                val isDark = SettingsSupport.isDarkThemeActive(this)
                binding.btnEmptyFindPeer.backgroundTintList = ColorStateList.valueOf(
                    androidx.core.graphics.ColorUtils.setAlphaComponent(accentColor, if (isDark) 52 else 26)
                )
                binding.btnEmptyFindPeer.setTextColor(accentColor)
                binding.btnEmptyFindPeer.iconTint = ColorStateList.valueOf(accentColor)
                binding.btnEmptyFindPeer.setOnClickListener { onStartChatClicked() }
                binding.btnEmptyFindPeer.visibility = View.VISIBLE
            }
            if (binding.layoutEmptyState.visibility != targetEmptyVis) {
                binding.layoutEmptyState.visibility = targetEmptyVis
            }
            lastEmptyVisibility = targetEmptyVis
        }
    }
    private fun saveContacts() {
        val array = JSONArray()
        chatListState.filter { it.id != "ai_prime_chat" }.forEach { chat ->
            val obj = JSONObject().apply {
                put("id", chat.id)
                put("name", chat.name)
                put("lastMessage", chat.lastMessage)
                put("time", chat.time)
                put("avatarUri", chat.avatarUri)
                put("onlineStatus", chat.onlineStatus.name)
                put("messageStatus", chat.messageStatus.name)
                put("unreadCount", chat.unreadCount)
                put("isMuted", chat.isMuted)
                put("typingUntil", chat.typingUntil)
                put("activityState", chat.activityState)
            }
            array.put(obj)
        }
        ChatHistoryManager.savePersistedChatsJson(this, array.toString())
    }
    private fun formatSmartTime(timestamp: Long): String {
        if (timestamp <= 0) return "сейчас"
        val nowCal = java.util.Calendar.getInstance()
        val msgCal = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }

        val isToday = nowCal.get(java.util.Calendar.YEAR) == msgCal.get(java.util.Calendar.YEAR) &&
                nowCal.get(java.util.Calendar.DAY_OF_YEAR) == msgCal.get(java.util.Calendar.DAY_OF_YEAR)

        if (isToday) {
            return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
        }

        val yestCal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
        val isYesterday = yestCal.get(java.util.Calendar.YEAR) == msgCal.get(java.util.Calendar.YEAR) &&
                yestCal.get(java.util.Calendar.DAY_OF_YEAR) == msgCal.get(java.util.Calendar.DAY_OF_YEAR)

        if (isYesterday) {
            return "Вчера"
        }

        val isSameYear = nowCal.get(java.util.Calendar.YEAR) == msgCal.get(java.util.Calendar.YEAR)
        return if (isSameYear) {
            SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(timestamp))
        } else {
            SimpleDateFormat("dd.MM.yy", Locale.getDefault()).format(Date(timestamp))
        }
    }

    private fun loadContacts(): List<ChatModel> {
        val sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
        val currentUser = sharedPrefs.getString("current_user", "") ?: ""
        val myName = sharedPrefs.getString("${currentUser}_name", currentUser) ?: currentUser

        val json = ChatHistoryManager.getPersistedChatsJson(this)
        val tempList = ArrayList<Pair<ChatModel, Long>>()
        if (!json.isNullOrEmpty() && json != "[]") {
            try {
                val array = JSONArray(json)
                val now = System.currentTimeMillis()
                for (i in 0 until array.length()) {
                    try {
                        val item = array.opt(i)
                        if (item is JSONObject) {
                            val idStr = item.optString("id", System.currentTimeMillis().toString() + i).trim()
                            if (idStr.isEmpty() || idStr == "ai_prime_chat") continue
                            val nameStr = item.optString("name", "Контакт").trim()

                            val finalName = AvatarManager.getContactDisplayName(this@ChatListActivity, idStr, idStr, nameStr)

                            val isForgotten = ChatHistoryManager.isDeviceForgotten(this@ChatListActivity, idStr) ||
                                              ChatHistoryManager.isDeviceForgotten(this@ChatListActivity, finalName) ||
                                              (nameStr.isNotEmpty() && ChatHistoryManager.isDeviceForgotten(this@ChatListActivity, nameStr))
                            if (isForgotten) continue

                            if (myName.isNotEmpty() && (finalName.equals(myName, ignoreCase = true) || idStr.equals(currentUser, ignoreCase = true))) {
                                continue
                            }

                            val hasHistory = try {
                                ChatHistoryManager.hasHistory(this@ChatListActivity, finalName) ||
                                ChatHistoryManager.hasHistory(this@ChatListActivity, idStr)
                            } catch (_: Exception) {
                                false
                            }

                            val isUnknownName = finalName.isBlank() || 
                                                finalName.equals("Неизвестное", ignoreCase = true) || 
                                                finalName.equals("Unknown", ignoreCase = true) || 
                                                finalName.equals("null", ignoreCase = true) ||
                                                finalName.equals("1", ignoreCase = true) ||
                                                finalName.equals("Контакт", ignoreCase = true)
                            val hasNoMessages = item.optString("lastMessage", "").isBlank() && !hasHistory
                            val isMacAddress = BluetoothAdapter.checkBluetoothAddress(idStr.uppercase(Locale.US))
                            if (isUnknownName && hasNoMessages && !isMacAddress) {
                                continue
                            }

                            val rawAvatar = if (item.isNull("avatarUri")) null else item.optString("avatarUri")
                            val activityUntil = item.optLong("typingUntil", 0L)
                            val isActivityActive = activityUntil > now
                            val rawActState = item.optString("activityState", "IDLE")
                            val actState = if (!isActivityActive) "IDLE" else rawActState
                            val isTyping = actState != "IDLE"

                            val resolvedAvatar = AvatarManager.getContactAvatarUriOrFile(this@ChatListActivity, idStr, finalName, idStr)
                            val finalAvatar = if (!resolvedAvatar.isNullOrEmpty()) resolvedAvatar else (if (rawAvatar.isNullOrEmpty()) null else rawAvatar)

                            val savedStatusStr = item.optString("onlineStatus", "OFFLINE")
                            val isBtConnected = (idStr.isNotEmpty() && BluetoothConnectionManager.getInstance().isConnected(idStr)) ||
                                                (finalName.isNotEmpty() && BluetoothConnectionManager.getInstance().isConnected(finalName)) ||
                                                BluetoothSocketHolder.isConnectedWith(idStr, finalName)

                            val realOnlineStatus = if ("ONLINE".equals(savedStatusStr, ignoreCase = true) || isBtConnected) {
                                OnlineStatus.ONLINE
                            } else {
                                OnlineStatus.OFFLINE
                            }

                            val finalLastMsg = item.optString("lastMessage", "")
                            val finalTime = item.optString("time", "сейчас")
                            val finalMessageStatus = try { MessageStatus.valueOf(item.optString("messageStatus", "NONE")) } catch(e: Exception) { MessageStatus.NONE }
                            var lastTimestamp = item.optLong("timestamp", 0L)

                            if (lastTimestamp == 0L) {
                                val messages = try { ChatHistoryManager.loadMessages(this@ChatListActivity, finalName) } catch (_: Exception) { emptyList() }
                                if (messages.isNotEmpty()) {
                                    lastTimestamp = messages.last().timestamp
                                }
                            }

                            val finalUnreadCount = item.optInt("unreadCount", 0)

                            val rawMediaPreview = if (item.isNull("mediaPreviewPath")) null else item.optString("mediaPreviewPath")
                            val resolvedMediaPreview = if (!rawMediaPreview.isNullOrEmpty() && File(rawMediaPreview).exists()) {
                                rawMediaPreview
                            } else {
                                ChatHistoryManager.getLastMediaPreviewPath(this@ChatListActivity, finalName, idStr)
                            }

                            val isMuted = sharedPrefs.getLong("mute_until_$idStr", 0L) > now || sharedPrefs.getLong("mute_until_$nameStr", 0L) > now
                            val isPinned = sharedPrefs.getBoolean("is_pinned_$idStr", false) || sharedPrefs.getBoolean("is_pinned_$nameStr", false)
                            val pinOrder = if (sharedPrefs.contains("pinned_order_$idStr")) sharedPrefs.getInt("pinned_order_$idStr", 0) else sharedPrefs.getInt("pinned_order_$nameStr", 0)

                            val draftText = ChatHistoryManager.getDraft(this@ChatListActivity, finalName)
                            val displayLastMsg = if (!draftText.isNullOrBlank()) "Черновик: $draftText" else finalLastMsg

                            val chat = ChatModel(
                                idStr,
                                finalName,
                                displayLastMsg,
                                finalTime,
                                if (finalAvatar.isNullOrEmpty()) null else finalAvatar,
                                if (resolvedMediaPreview.isNullOrEmpty()) null else resolvedMediaPreview,
                                realOnlineStatus,
                                finalMessageStatus,
                                finalUnreadCount,
                                isMuted,
                                isPinned,
                                pinOrder,
                                isTyping,
                                activityUntil,
                                actState
                            )
                            tempList.add(Pair(chat, lastTimestamp))
                        }
                    } catch (e: Exception) { e.printStackTrace() }
                }
            } catch (e: Exception) { e.printStackTrace() }
        }

        val dedupMap = LinkedHashMap<String, Pair<ChatModel, Long>>()
        for (pair in tempList) {
            val chat = pair.first
            val ts = pair.second

            val isMac = BluetoothAdapter.checkBluetoothAddress(chat.id.uppercase(Locale.US))
            val mappedMac = if (!isMac) DeviceBindingManager.getSecureDeviceMac(this, chat.id) else chat.id.uppercase(Locale.US)

            // Strictly key on unique ID/MAC to prevent merging chats across different users
            val key = when {
                !mappedMac.isNullOrEmpty() -> mappedMac.uppercase(Locale.US)
                isMac -> chat.id.uppercase(Locale.US)
                chat.id.isNotBlank() -> chat.id.lowercase(Locale.US)
                else -> chat.name.lowercase(Locale.US)
            }

            val existing = dedupMap[key]
            if (existing == null) {
                dedupMap[key] = pair
            } else {
                val oldChat = existing.first
                val oldTs = existing.second

                val isOldNameMacOrGeneric = BluetoothAdapter.checkBluetoothAddress(oldChat.name) || AvatarManager.isGenericIdentity(oldChat.name)
                val isNewNameMacOrGeneric = BluetoothAdapter.checkBluetoothAddress(chat.name) || AvatarManager.isGenericIdentity(chat.name)

                val bestName = when {
                    isOldNameMacOrGeneric && !isNewNameMacOrGeneric -> chat.name
                    !isOldNameMacOrGeneric -> oldChat.name
                    else -> chat.name
                }

                val isOldMac = BluetoothAdapter.checkBluetoothAddress(oldChat.id.uppercase(Locale.US))
                val isNewMac = BluetoothAdapter.checkBluetoothAddress(chat.id.uppercase(Locale.US))
                val bestId = when {
                    isOldMac -> oldChat.id
                    isNewMac -> chat.id
                    "PrimeDesktop".equals(oldChat.id, ignoreCase = true) -> oldChat.id
                    "PrimeDesktop".equals(chat.id, ignoreCase = true) -> chat.id
                    else -> if (oldChat.id.isNotEmpty()) oldChat.id else chat.id
                }

                val bestLastMsg = if (ts >= oldTs && chat.lastMessage.isNotEmpty()) chat.lastMessage else if (oldChat.lastMessage.isNotEmpty()) oldChat.lastMessage else chat.lastMessage
                val bestTime = if (ts >= oldTs && chat.time.isNotEmpty()) chat.time else oldChat.time
                val bestAvatar = oldChat.avatarUri ?: chat.avatarUri
                val bestMediaPreview = if (ts >= oldTs) chat.mediaPreviewPath else oldChat.mediaPreviewPath
                val bestOnline = if (ts >= oldTs) chat.onlineStatus else oldChat.onlineStatus
                val bestMsgStatus = if (ts >= oldTs) chat.messageStatus else oldChat.messageStatus
                val bestUnread = maxOf(oldChat.unreadCount, chat.unreadCount)
                val bestMuted = oldChat.isMuted || chat.isMuted
                val bestTyping = oldChat.isTyping || chat.isTyping
                val bestTypingUntil = maxOf(oldChat.typingUntil, chat.typingUntil)
                val bestActState = if (chat.activityState != "IDLE") chat.activityState else oldChat.activityState

                val bestPinned = chat.isPinned || oldChat.isPinned
                val bestPinOrder = minOf(oldChat.pinOrder, chat.pinOrder)

                val merged = ChatModel(
                    bestId,
                    bestName,
                    bestLastMsg,
                    bestTime,
                    bestAvatar,
                    bestMediaPreview,
                    bestOnline,
                    bestMsgStatus,
                    bestUnread,
                    bestMuted,
                    bestPinned,
                    bestPinOrder,
                    bestTyping,
                    bestTypingUntil,
                    bestActState
                )
                dedupMap[key] = Pair(merged, maxOf(ts, oldTs))
            }
        }

        val deduplicatedList = dedupMap.values.toList()
            .sortedWith(compareByDescending<Pair<ChatModel, Long>> { it.first.isPinned }
                .thenBy { it.first.pinOrder }
                .thenByDescending { it.first.isTyping }
                .thenByDescending { it.second })
            .map { it.first }

        val resultList = deduplicatedList
            .filter { !ArchiveManager.isArchived(this, it.id, it.name) }
            .toMutableList()
        val sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE)
        val navStyle = sp.getString("navigation_style", "island") ?: "island"
        val aiContactEnabled = sp.getBoolean("ai_chat_contact_enabled", true)

        if (navStyle == "island" && aiContactEnabled && !ArchiveManager.isArchived(this, "ai_prime_chat", "AI Prime Chat")) {
            val aiContact = ChatModel(
                id = "ai_prime_chat",
                name = "AI Prime Chat",
                lastMessage = "Ваш персональный нейро-ассистент",
                time = "онлайн",
                avatarUri = null,
                onlineStatus = OnlineStatus.ONLINE
            )
            resultList.add(0, aiContact)
        }

        val notesChatEnabled = sp.getBoolean("notes_chat_enabled", true)
        resultList.removeAll { it.name.equals("Заметки", ignoreCase = true) || it.id.equals("notes_chat_item", ignoreCase = true) }
        if (notesChatEnabled && !ArchiveManager.isArchived(this, NotesHelper.NOTES_DEVICE_ID, NotesHelper.NOTES_CANONICAL_NAME)) {
            val notesHistory = ChatHistoryManager.loadMessages(this, NotesHelper.NOTES_CANONICAL_NAME)
            val lastMsg = notesHistory?.lastOrNull()
            val formattedPreview = lastMsg?.let { NotesHelper.formatNotePreview(it) }?.takeIf { it.isNotBlank() }
            val lastMsgText = formattedPreview ?: "Ваши личные мысли, задачи и файлы"
            val lastTime = lastMsg?.time ?: ""
            val notesMuted = sp.getLong("mute_until_${NotesHelper.NOTES_DEVICE_ID}", 0L) > System.currentTimeMillis() ||
                sp.getLong("mute_until_${NotesHelper.NOTES_CANONICAL_NAME}", 0L) > System.currentTimeMillis()
            val notesContact = ChatModel(
                id = NotesHelper.NOTES_DEVICE_ID,
                name = NotesHelper.NOTES_CANONICAL_NAME,
                lastMessage = lastMsgText,
                time = lastTime,
                avatarUri = "android.resource://${packageName}/drawable/ic_book",
                isPinned = true,
                pinOrder = -100,
                isMuted = notesMuted
            )
            resultList.add(0, notesContact)
        }

        return resultList
    }
    private fun showNameEditDialog() {
        ensureDialogOverlayAttached()
        isNameEditDialogVisible.value = true
    }
    @SuppressLint("MissingPermission")
    private fun startUnifiedSearchAndDiscoverable() {
        val bluetoothManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter
        if (bluetoothAdapter == null) {
            PrimeNotification.show(this, "Bluetooth не поддерживается устройством")
            return
        }
        if (bluetoothAdapter?.isEnabled != true) {
            try {
                val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                enableBluetoothLauncher.launch(enableBtIntent)
            } catch (e: Exception) {
                PrimeNotification.show(this, "Необходимо включить Bluetooth для поиска")
            }
            return
        }

        val requiredPerms = getRequiredBluetoothPermissions()
        val missingPerms = requiredPerms.filter { ActivityCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missingPerms.isNotEmpty()) {
            requestBluetoothPermissionLauncher.launch(requiredPerms)
            return
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            val locationManager = getSystemService(LOCATION_SERVICE) as? LocationManager
            val isGpsEnabled = locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                               locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
            if (!isGpsEnabled) {
                PrimeNotification.show(this, "Включите геолокацию в шторке для поиска устройств поблизости")
            }
        }

        // Request discoverability if not currently discoverable, then start discovery once.
        if (bluetoothAdapter?.scanMode != BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE) {
            try {
                pendingDiscoveryAfterDiscoverable = true
                val discoverableIntent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                    putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
                }
                enableDiscoverableLauncher.launch(discoverableIntent)
            } catch (e: Exception) {
                pendingDiscoveryAfterDiscoverable = false
                e.printStackTrace()
                performDiscovery()
            }
        } else {
            pendingDiscoveryAfterDiscoverable = false
            performDiscovery()
        }
    }



    @SuppressLint("MissingPermission")
    private fun performDiscovery() {
        val btAdapter = bluetoothAdapter ?: return
        if (!btAdapter.isEnabled) return

        discoveryScanCancelled.set(false)
        discoveryHandler.removeCallbacksAndMessages(null)
        try { activeProbeSocket?.close() } catch (_: Exception) {}
        activeProbeSocket = null

        primeDevices.clear()
        pairedDevices.clear()
        synchronized(pendingProbeDevices) { pendingProbeDevices.clear() }
        try {
            btAdapter.bondedDevices?.let { bonded ->
                pairedDevices.addAll(bonded)
                for (dev in bonded) {
                    val devAddr = dev.address
                    if (BluetoothConnectionManager.getInstance().isMacBlocked(devAddr)) continue
                    val devName = try { dev.name } catch (_: Exception) { null }
                    
                    if (!devName.isNullOrBlank()) {
                        deviceNameMap[devAddr] = DeviceAnonymizer.sanitizeDisplayName(devName, devAddr)
                    }
                    
                    val devUuids = try { dev.uuids } catch (_: Exception) { null }
                    val hasPrimeUuid = devUuids?.any { it.uuid.toString().equals(primeUuid.toString(), ignoreCase = true) } == true
                    val isSavedInChats = chatListState.any { 
                        it.id.equals(devAddr, ignoreCase = true)
                    }

                    if (isSavedInChats || devName?.contains("Prime", ignoreCase = true) == true || hasPrimeUuid) {
                        handlePrimeDeviceFound(dev, devName)
                    }
                    // Do NOT call fetchUuidsWithSdp() here — discovery is about to start,
                    // SDP and inquiry can't run simultaneously on most BT chipsets.
                    // UUIDs from bonded devices are already cached in dev.uuids.
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        discoveredDevices.clear()
        deviceRssiMap.clear()
        isScanningState.value = true

        searchTimeoutHandler.removeCallbacks(searchTimeoutRunnable)
        searchTimeoutHandler.postDelayed(searchTimeoutRunnable, 30000L)

        if (!isReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothDevice.ACTION_NAME_CHANGED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_UUID)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            }
            ContextCompat.registerReceiver(this, bluetoothReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
            isReceiverRegistered = true
        }

        try {
            if (btAdapter.isDiscovering) {
                btAdapter.cancelDiscovery()
            }
            btAdapter.startDiscovery()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        BluetoothConnectionManager.getInstance().startServer(btAdapter, primeUuid)
    }

    @SuppressLint("MissingPermission")
    private fun stopBluetoothScan() {
        discoveryScanCancelled.set(true)
        pendingDiscoveryAfterDiscoverable = false
        discoveryHandler.removeCallbacksAndMessages(null)
        searchTimeoutHandler.removeCallbacks(searchTimeoutRunnable)
        isScanningState.value = false
        synchronized(pendingProbeDevices) { pendingProbeDevices.clear() }
        try { activeProbeSocket?.close() } catch (_: Exception) {}
        activeProbeSocket = null
        try { bluetoothAdapter?.cancelDiscovery() } catch (e: Exception) {}

        if (isReceiverRegistered) {
            try { unregisterReceiver(bluetoothReceiver) } catch (e: Exception) {}
            isReceiverRegistered = false
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaIslandController?.onDestroy()
        mediaIslandController = null
        stopBluetoothScan()
        discoveryHandler.removeCallbacksAndMessages(null)
        // Clean up

        embeddedChatController?.onDestroy()
        embeddedChatController = null
        activeEmbeddedChatViewController = null
        typingExpireHandler.removeCallbacksAndMessages(null)
        searchTimeoutHandler.removeCallbacksAndMessages(null)
        ChatListNotifier.unsubscribe(onChatListChanged)
        TransferManager.unregisterListener(transferListener)
        try {
            BluetoothConnectionManager.getInstance().unregisterCallback(globalBtCallback)
        } catch (_: Exception) {}
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {}
        try {
            getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(prefListener)
        } catch (_: Exception) {}
    }
    override fun finish() {
        super.finish()
        PrimeTransitions.applyCloseTransition(this)
    }
}
