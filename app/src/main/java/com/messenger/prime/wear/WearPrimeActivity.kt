package com.messenger.prime.wear

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.messenger.prime.WinterSnowBackground
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnDefaults
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.ScrollIndicator
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import com.messenger.prime.ChatListActivity
import com.messenger.prime.ChatListNotifier
import com.messenger.prime.ColorAccentManager
import com.messenger.prime.HiActivity
import com.messenger.prime.R
import com.messenger.prime.events.ChatEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val WEAR_QUICK_REPLIES = listOf(
    "ОК",
    "Да",
    "Нет",
    "Скоро буду",
    "Позже",
    "Спасибо"
)

class WearPrimeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        ColorAccentManager.applyAccentToActivity(this)
        super.onCreate(savedInstanceState)

        setContent {
            WearPrimeTheme {
                WearPrimeRoot(
                    onOpenFullApp = { isLoggedIn ->
                        val intent = if (isLoggedIn) {
                            Intent(this, ChatListActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            }
                        } else {
                            Intent(this, HiActivity::class.java)
                        }
                        startActivity(intent)
                    }
                )
            }
        }
    }
}

@Composable
private fun WearPrimeRoot(
    onOpenFullApp: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isLoggedIn by remember { mutableStateOf(WearChatRepository.isLoggedIn(context)) }
    var chats by remember { mutableStateOf<List<WearChatSummary>>(emptyList()) }
    var selectedChat by remember { mutableStateOf<WearChatSummary?>(null) }
    var messages by remember { mutableStateOf<List<WearChatMessage>>(emptyList()) }
    var refreshTick by remember { mutableIntStateOf(0) }

    val voiceUnavailableText = stringResource(R.string.wear_voice_unavailable)
    val sentText = stringResource(R.string.wear_sent)
    val notConnectedText = stringResource(R.string.wear_not_connected)
    val sendFailedText = stringResource(R.string.wear_send_failed)

    fun sendReply(chat: WearChatSummary, text: String) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                WearChatRepository.sendTextReply(context, chat, text)
            }
            val toastMessage = when (result) {
                WearSendResult.Sent -> sentText
                WearSendResult.NotConnected -> notConnectedText
                WearSendResult.Failed -> sendFailedText
            }
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
            if (result == WearSendResult.Sent) {
                refreshTick++
            }
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            val chat = selectedChat
            if (!spoken.isNullOrEmpty() && chat != null) {
                sendReply(chat, spoken)
            }
        }
    }

    DisposableEffect(Unit) {
        val listener = object : ChatListNotifier.ChatEventListener {
            override fun onEvent(event: ChatEvent) {
                refreshTick++
            }
        }
        ChatListNotifier.addListener(listener)
        onDispose {
            ChatListNotifier.removeListener(listener)
        }
    }

    LaunchedEffect(refreshTick) {
        val loggedIn = withContext(Dispatchers.IO) {
            WearChatRepository.isLoggedIn(context)
        }
        isLoggedIn = loggedIn
        if (!loggedIn) {
            chats = emptyList()
            selectedChat = null
            messages = emptyList()
            return@LaunchedEffect
        }

        val loadedChats = withContext(Dispatchers.IO) {
            WearChatRepository.loadChats(context)
        }
        chats = loadedChats

        val current = selectedChat
        if (current != null) {
            val updatedChat = loadedChats.firstOrNull {
                it.id.equals(current.id, ignoreCase = true) ||
                    it.name.equals(current.name, ignoreCase = true)
            } ?: current
            selectedChat = updatedChat
            messages = withContext(Dispatchers.IO) {
                WearChatRepository.loadMessages(context, updatedChat)
            }
        }
    }

    BackHandler(enabled = selectedChat != null) {
        selectedChat = null
        refreshTick++
    }

    AppScaffold(
        timeText = { TimeText() }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            WinterSnowBackground(
                modifier = Modifier.fillMaxSize(),
                subtle = true
            )
            val activeChat = selectedChat
            when {
            !isLoggedIn -> {
                WearLoginPromptScreen(
                    onOpenFullApp = { onOpenFullApp(false) }
                )
            }

            activeChat != null -> {
                WearChatScreen(
                    chat = activeChat,
                    messages = messages,
                    onQuickReply = { reply -> sendReply(activeChat, reply) },
                    onVoiceReply = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                            )
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                            putExtra(RecognizerIntent.EXTRA_PROMPT, activeChat.name)
                        }
                        try {
                            voiceLauncher.launch(intent)
                        } catch (_: Exception) {
                            Toast.makeText(context, voiceUnavailableText, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onBack = {
                        selectedChat = null
                        refreshTick++
                    }
                )
            }

            else -> {
                WearChatListScreen(
                    chats = chats,
                    onSelectChat = { chat ->
                        selectedChat = chat
                        scope.launch(Dispatchers.IO) {
                            if (chat.unreadCount > 0) {
                                WearChatRepository.markChatRead(context, chat)
                            }
                            val loaded = WearChatRepository.loadMessages(context, chat)
                            withContext(Dispatchers.Main) {
                                messages = loaded
                            }
                        }
                    },
                    onRefresh = { refreshTick++ },
                    onOpenFullApp = { onOpenFullApp(true) }
                )
            }
            }
        }
    }
}

@Composable
private fun WearLoginPromptScreen(
    onOpenFullApp: () -> Unit
) {
    val columnState = rememberTransformingLazyColumnState()
    val overscrollEffect = rememberOverscrollEffect()
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = {
            if (!scrollCaptureInProgress) {
                ScrollIndicator(state = columnState)
            }
        },
        edgeButton = {
            EdgeButton(
                onClick = onOpenFullApp,
                modifier = Modifier.scrollable(
                    state = columnState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = overscrollEffect
                )
            ) {
                Text(stringResource(R.string.wear_open_full_app))
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            contentPadding = contentPadding,
            state = columnState,
            flingBehavior = TransformingLazyColumnDefaults.snapFlingBehavior(columnState),
            rotaryScrollableBehavior = RotaryScrollableDefaults.snapBehavior(columnState)
        ) {
            item {
                ListHeader {
                    Text(
                        text = stringResource(R.string.wear_login_title),
                        textAlign = TextAlign.Center
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.wear_login_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun WearChatListScreen(
    chats: List<WearChatSummary>,
    onSelectChat: (WearChatSummary) -> Unit,
    onRefresh: () -> Unit,
    onOpenFullApp: () -> Unit
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val overscrollEffect = rememberOverscrollEffect()
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = {
            if (!scrollCaptureInProgress) {
                ScrollIndicator(state = columnState)
            }
        },
        edgeButton = {
            EdgeButton(
                onClick = onOpenFullApp,
                modifier = Modifier.scrollable(
                    state = columnState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = overscrollEffect
                )
            ) {
                Text(stringResource(R.string.wear_open_full_app))
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            contentPadding = contentPadding,
            state = columnState,
            flingBehavior = TransformingLazyColumnDefaults.snapFlingBehavior(columnState),
            rotaryScrollableBehavior = RotaryScrollableDefaults.snapBehavior(columnState)
        ) {
            item {
                ListHeader(
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec)
                ) {
                    Text(
                        text = stringResource(R.string.wear_title_chats),
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (chats.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.wear_empty_chats),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                }
            } else {
                items(
                    items = chats,
                    key = { "${it.id}_${it.name}" }
                ) { chat ->
                    FilledTonalButton(
                        onClick = { onSelectChat(chat) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                        icon = {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (chat.isConnected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = chat.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (chat.isConnected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        },
                        secondaryLabel = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = chat.lastMessage.ifEmpty { chat.time },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (chat.unreadCount > 0) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(),
                                            style = MaterialTheme.typography.numeralExtraSmall,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    ) {
                        Text(
                            text = chat.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item {
                FilledTonalButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_refresh),
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                    }
                ) {
                    Text(stringResource(R.string.wear_refresh))
                }
            }
        }
    }
}

@Composable
private fun WearChatScreen(
    chat: WearChatSummary,
    messages: List<WearChatMessage>,
    onQuickReply: (String) -> Unit,
    onVoiceReply: () -> Unit,
    onBack: () -> Unit
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val overscrollEffect = rememberOverscrollEffect()
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = {
            if (!scrollCaptureInProgress) {
                ScrollIndicator(state = columnState)
            }
        },
        edgeButton = {
            EdgeButton(
                onClick = onVoiceReply,
                modifier = Modifier.scrollable(
                    state = columnState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = overscrollEffect
                )
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_mic),
                    contentDescription = stringResource(R.string.wear_reply_voice),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            contentPadding = contentPadding,
            state = columnState,
            flingBehavior = TransformingLazyColumnDefaults.snapFlingBehavior(columnState),
            rotaryScrollableBehavior = RotaryScrollableDefaults.snapBehavior(columnState)
        ) {
            item {
                ListHeader(
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = chat.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(
                                if (chat.isConnected) R.string.wear_status_online else R.string.wear_status_offline
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (chat.isConnected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            if (messages.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.wear_empty_messages),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            } else {
                items(
                    items = messages,
                    key = { it.id }
                ) { message ->
                    WearMessageBubble(message = message)
                }
            }

            item {
                ListHeader(
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec)
                ) {
                    Text(
                        text = stringResource(R.string.wear_quick_replies),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(
                items = WEAR_QUICK_REPLIES,
                key = { "quick_$it" }
            ) { reply ->
                FilledTonalButton(
                    onClick = { onQuickReply(reply) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec)
                ) {
                    Text(
                        text = reply,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            item {
                Button(
                    onClick = onBack,
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_back),
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                    }
                ) {
                    Text(stringResource(R.string.wear_back))
                }
            }
        }
    }
}

@Composable
private fun WearMessageBubble(message: WearChatMessage) {
    val containerColor = if (message.isOutgoing) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (message.isOutgoing) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val alignment = if (message.isOutgoing) Alignment.End else Alignment.Start

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = alignment
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(containerColor)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor
            )
            if (message.time.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = message.time,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.72f)
                )
            }
        }
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
private fun WearChatListPreview() {
    WearPrimeTheme {
        AppScaffold(timeText = { TimeText() }) {
            WearChatListScreen(
                chats = listOf(
                    WearChatSummary(
                        id = "1",
                        name = "Алексей",
                        lastMessage = "Буду через 10 минут",
                        time = "14:22",
                        timestamp = 2L,
                        unreadCount = 2,
                        isConnected = true,
                        isPinned = true
                    ),
                    WearChatSummary(
                        id = "2",
                        name = "Prime Desktop",
                        lastMessage = "Файл отправлен",
                        time = "13:05",
                        timestamp = 1L,
                        unreadCount = 0,
                        isConnected = false,
                        isPinned = false
                    )
                ),
                onSelectChat = {},
                onRefresh = {},
                onOpenFullApp = {}
            )
        }
    }
}

@WearPreviewDevices
@Composable
private fun WearChatDetailPreview() {
    WearPrimeTheme {
        AppScaffold(timeText = { TimeText() }) {
            WearChatScreen(
                chat = WearChatSummary(
                    id = "1",
                    name = "Алексей",
                    lastMessage = "Привет!",
                    time = "14:22",
                    timestamp = 2L,
                    unreadCount = 0,
                    isConnected = true,
                    isPinned = false
                ),
                messages = listOf(
                    WearChatMessage("m1", "Привет, ты где?", "14:20", false, 1L, true),
                    WearChatMessage("m2", "Уже выхожу", "14:22", true, 2L, true)
                ),
                onQuickReply = {},
                onVoiceReply = {},
                onBack = {}
            )
        }
    }
}
