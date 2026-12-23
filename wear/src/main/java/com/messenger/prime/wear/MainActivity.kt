package com.messenger.prime.wear

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnDefaults
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.itemsIndexed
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
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import java.util.Locale

private val QUICK_NOTE_CHIPS = listOf(
    "ОК",
    "Скоро буду",
    "Перезвонить позже"
)

private val ALL_TEMPLATES = listOf(
    "ОК",
    "Скоро буду",
    "В дороге",
    "Перезвонить позже",
    "Напишу вечером",
    "Купить продукты"
)

private data class WearCredit(
    val name: String,
    val role: String? = null,
    val avatarResId: Int? = null,
    val monogram: String? = null
)

private val CORE_CREATORS = listOf(
    WearCredit("Vaniahorosh", role = "Главный разработчик", avatarResId = R.drawable.credit_vaniahorosh),
    WearCredit("Иван", role = "Автор идеи", avatarResId = R.drawable.credit_ivan),
    WearCredit("Sora 2 / Vaniahorosh", role = "Автор визуализации", monogram = "S"),
    WearCredit("Gemini, Claude Code", role = "Помощник программиста", monogram = "AI")
)

private val OTHER_CREATORS = listOf(
    WearCredit("Григорий Хрюнов", avatarResId = R.drawable.credit_grigoriy_hryunov),
    WearCredit("Креветки с акулами и круто", avatarResId = R.drawable.credit_krevetka_kruto),
    WearCredit("Бочка регенератор", avatarResId = R.drawable.credit_bochka),
    WearCredit("Финский снайпер", avatarResId = R.drawable.credit_finnish_sniper),
    WearCredit("Тупейший сынище", avatarResId = R.drawable.credit_tupeyshiy),
    WearCredit("Умнейший сынище", avatarResId = R.drawable.credit_umneyshiy),
    WearCredit("Леха Тайлер", avatarResId = R.drawable.credit_leha_tyler),
    WearCredit("Сургута не существует", avatarResId = R.drawable.credit_surgut),
    WearCredit("Сырники", monogram = "С"),
    WearCredit("Игра на виолончели", avatarResId = R.drawable.credit_cello),
    WearCredit("Разгон ксеон", monogram = "Х"),
    WearCredit("Мужик Иволга", avatarResId = R.drawable.credit_muzhik_ivolga),
    WearCredit("Моя прайм эра", avatarResId = R.drawable.credit_prime_era),
    WearCredit("Ждун", avatarResId = R.drawable.credit_zhdun)
)

private enum class WearRoute(val depth: Int) {
    Chats(0),
    Notes(1),
    Templates(2),
    Settings(1),
    EditProfile(2),
    SettingsChats(2),
    SettingsAppearance(2),
    SettingsStorage(2),
    About(2)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_OPEN,
                R.anim.wear_open_enter,
                R.anim.wear_open_exit
            )
            overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_CLOSE,
                R.anim.wear_close_enter,
                R.anim.wear_close_exit
            )
        }
        setContent {
            val context = LocalContext.current
            var settings by remember { mutableStateOf(WearLiteStore.loadSettings(context)) }
            WearLiteTheme(accentId = settings.accentId) {
                WearLiteApp(
                    settings = settings,
                    onSettingsChanged = { settings = it }
                )
            }
        }
    }
}

/**
 * Computes a normalized 0..1 collapse progress from a TransformingLazyColumn scroll state
 * so hero avatars and logos smoothly tuck into a droplet badge under TimeText.
 */
@Composable
private fun rememberHeroCollapseProgress(columnState: TransformingLazyColumnState): Float {
    val progress by remember(columnState) {
        derivedStateOf {
            val anchorIndex = columnState.anchorItemIndex
            val offset = columnState.anchorItemScrollOffset
            when {
                anchorIndex > 0 -> 1f
                offset < 0 -> ((-offset) / 140f).coerceIn(0f, 1f)
                else -> 0f
            }
        }
    }
    return progress
}

/**
 * Floating M3E droplet ("капля") tucked right beneath TimeText as the hero scrolls away.
 */
@Composable
private fun TopDropletUnderClock(
    progress: Float,
    containerColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (progress <= 0.05f) return
    val eased = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    alpha = eased
                    scaleX = 0.55f + 0.45f * eased
                    scaleY = 0.45f + 0.55f * eased
                    translationY = -12f * (1f - eased)
                }
                .size(width = 36.dp, height = 28.dp)
                .clip(WearM3EShapes.droplet)
                .background(containerColor)
                .border(BorderStroke(1.dp, borderColor), WearM3EShapes.droplet),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

@Composable
private fun WearLiteApp(
    settings: WearLiteSettings,
    onSettingsChanged: (WearLiteSettings) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var route by remember { mutableStateOf(WearRoute.Chats) }
    var chats by remember { mutableStateOf(WearLiteStore.loadChats(context)) }
    var messages by remember { mutableStateOf(WearLiteStore.loadNotes(context)) }
    var voiceTargetIsProfile by remember { mutableStateOf(false) }

    val voiceUnavailableText = stringResource(R.string.wear_voice_unavailable)
    val sentText = stringResource(R.string.wear_sent)
    val profileSavedText = stringResource(R.string.wear_saved_profile)
    val clearedText = stringResource(R.string.wear_notes_cleared)
    val notesTitle = stringResource(R.string.wear_notes_name)
    val nicknamePrompt = stringResource(R.string.wear_profile_name_voice)

    fun pulse() {
        if (settings.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun saveQuickMessage(text: String) {
        messages = WearLiteStore.addNote(context, text)
        chats = WearLiteStore.loadChats(context)
        pulse()
        Toast.makeText(context, sentText, Toast.LENGTH_SHORT).show()
    }

    fun clearAllNotes() {
        messages = WearLiteStore.clearNotes(context)
        chats = WearLiteStore.loadChats(context)
        pulse()
        Toast.makeText(context, clearedText, Toast.LENGTH_SHORT).show()
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                if (voiceTargetIsProfile) {
                    onSettingsChanged(WearLiteStore.setDisplayName(context, spoken))
                    pulse()
                    Toast.makeText(context, profileSavedText, Toast.LENGTH_SHORT).show()
                } else {
                    saveQuickMessage(spoken)
                    route = WearRoute.Notes
                }
            }
        }
    }

    fun launchVoiceInput(forProfile: Boolean) {
        voiceTargetIsProfile = forProfile
        pulse()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (forProfile) nicknamePrompt else notesTitle
            )
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(context, voiceUnavailableText, Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(enabled = route != WearRoute.Chats) {
        route = when (route) {
            WearRoute.EditProfile,
            WearRoute.SettingsChats,
            WearRoute.SettingsAppearance,
            WearRoute.SettingsStorage,
            WearRoute.About -> WearRoute.Settings
            WearRoute.Templates -> WearRoute.Notes
            else -> WearRoute.Chats
        }
    }

    val notesCount = messages.count { it.isOutgoing }

    AppScaffold(timeText = { TimeText() }) {
        AnimatedContent(
            targetState = route,
            transitionSpec = {
                val isForward = targetState.depth >= initialState.depth
                val animSpec = tween<androidx.compose.ui.unit.IntOffset>(
                    durationMillis = 220,
                    easing = FastOutSlowInEasing
                )
                val floatSpec = tween<Float>(
                    durationMillis = 220,
                    easing = FastOutSlowInEasing
                )
                if (isForward) {
                    (slideInHorizontally(animationSpec = animSpec) { it / 3 } +
                        scaleIn(initialScale = 0.94f, animationSpec = floatSpec) +
                        fadeIn(animationSpec = floatSpec))
                        .togetherWith(
                            slideOutHorizontally(animationSpec = animSpec) { -it / 4 } +
                                scaleOut(targetScale = 0.96f, animationSpec = floatSpec) +
                                fadeOut(animationSpec = tween(durationMillis = 160))
                        )
                } else {
                    (slideInHorizontally(animationSpec = animSpec) { -it / 4 } +
                        scaleIn(initialScale = 0.96f, animationSpec = floatSpec) +
                        fadeIn(animationSpec = floatSpec))
                        .togetherWith(
                            slideOutHorizontally(animationSpec = animSpec) { it / 3 } +
                                scaleOut(targetScale = 0.94f, animationSpec = floatSpec) +
                                fadeOut(animationSpec = tween(durationMillis = 160))
                        )
                }
            },
            label = "wear_route_transition"
        ) { targetRoute ->
        when (targetRoute) {
            WearRoute.Chats -> {
                WearChatsListScreen(
                    chats = chats,
                    onOpenChat = { route = WearRoute.Notes },
                    onOpenSettings = { route = WearRoute.Settings },
                    onQuickVoice = { launchVoiceInput(forProfile = false) }
                )
            }

            WearRoute.Notes -> {
                WearNotesScreen(
                    messages = messages,
                    showTimestamps = settings.showTimestamps,
                    onQuickNote = ::saveQuickMessage,
                    onVoiceNote = { launchVoiceInput(forProfile = false) },
                    onOpenTemplates = { route = WearRoute.Templates },
                    onClearNotes = ::clearAllNotes,
                    onBack = { route = WearRoute.Chats }
                )
            }

            WearRoute.Templates -> {
                WearTemplatesScreen(
                    onPickTemplate = { template ->
                        saveQuickMessage(template)
                        route = WearRoute.Notes
                    },
                    onBack = { route = WearRoute.Notes }
                )
            }

            WearRoute.Settings -> {
                WearSettingsScreen(
                    settings = settings,
                    notesCount = notesCount,
                    onOpenEditProfile = { route = WearRoute.EditProfile },
                    onOpenChatsSettings = { route = WearRoute.SettingsChats },
                    onOpenAppearance = { route = WearRoute.SettingsAppearance },
                    onToggleHaptics = { enabled ->
                        onSettingsChanged(WearLiteStore.setHapticsEnabled(context, enabled))
                        if (enabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onOpenStorage = { route = WearRoute.SettingsStorage },
                    onOpenAbout = { route = WearRoute.About },
                    onBack = { route = WearRoute.Chats }
                )
            }

            WearRoute.EditProfile -> {
                WearEditProfileScreen(
                    settings = settings,
                    onDictateName = { launchVoiceInput(forProfile = true) },
                    onSelectStatus = { status ->
                        onSettingsChanged(WearLiteStore.setStatus(context, status))
                        pulse()
                    },
                    onSelectAvatarColor = { colorId ->
                        onSettingsChanged(WearLiteStore.setAvatarColorId(context, colorId))
                        pulse()
                    },
                    onBack = { route = WearRoute.Settings }
                )
            }

            WearRoute.SettingsChats -> {
                WearSettingsChatsScreen(
                    showTimestamps = settings.showTimestamps,
                    onToggleTimestamps = { enabled ->
                        onSettingsChanged(WearLiteStore.setShowTimestamps(context, enabled))
                        pulse()
                    },
                    onOpenTemplates = { route = WearRoute.Templates },
                    onBack = { route = WearRoute.Settings }
                )
            }

            WearRoute.SettingsAppearance -> {
                WearSettingsAppearanceScreen(
                    selectedAccentId = settings.accentId,
                    onSelectAccent = { accentId ->
                        onSettingsChanged(WearLiteStore.setAccentId(context, accentId))
                        pulse()
                    },
                    onBack = { route = WearRoute.Settings }
                )
            }

            WearRoute.SettingsStorage -> {
                val bytes = remember(messages) { WearLiteStore.getNotesStorageBytes(context) }
                WearSettingsStorageScreen(
                    notesCount = notesCount,
                    storageBytes = bytes,
                    onClearNotes = ::clearAllNotes,
                    onBack = { route = WearRoute.Settings }
                )
            }

            WearRoute.About -> {
                WearAboutScreen(onBack = { route = WearRoute.Settings })
            }
        }
        }
    }
}

private fun resolveAvatarColor(colorId: String): Color {
    return WEAR_ACCENT_OPTIONS.firstOrNull { it.id == colorId }?.color
        ?: Color(0xFF3CAEA3)
}

@Composable
private fun WearChatsListScreen(
    chats: List<LiteChat>,
    onOpenChat: (LiteChat) -> Unit,
    onOpenSettings: () -> Unit,
    onQuickVoice: () -> Unit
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
                onClick = onQuickVoice,
                modifier = Modifier.scrollable(
                    state = columnState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = overscrollEffect
                )
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_mic),
                    contentDescription = stringResource(R.string.wear_new_note),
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
                items(items = chats, key = { it.id }) { chat ->
                    FilledTonalButton(
                        onClick = { onOpenChat(chat) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                        icon = {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(WearM3EShapes.cookie7)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(
                                        id = if (chat.isNotes) R.drawable.ic_note else R.drawable.ic_chat
                                    ),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        },
                        secondaryLabel = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = chat.lastMessage,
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
                                            .padding(horizontal = 6.dp, vertical = 1.dp),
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = chat.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (chat.time.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = chat.time,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                FilledTonalButton(
                    onClick = onOpenSettings,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_settings),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                    }
                ) {
                    Text(
                        text = stringResource(R.string.wear_settings),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Settings screen with a huge M3E hero avatar that smoothly shrinks into a
 * droplet pill tucked right beneath TimeText as the user scrolls down.
 */
@Composable
private fun WearSettingsScreen(
    settings: WearLiteSettings,
    notesCount: Int,
    onOpenEditProfile: () -> Unit,
    onOpenChatsSettings: () -> Unit,
    onOpenAppearance: () -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onOpenStorage: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val overscrollEffect = rememberOverscrollEffect()
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current
    val collapseProgress = rememberHeroCollapseProgress(columnState)

    val infiniteTransition = rememberInfiniteTransition(label = "settings_hero_rot")
    val slowAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "settings_hero_angle"
    )

    val accentOption = WEAR_ACCENT_OPTIONS.firstOrNull { it.id == settings.accentId }
        ?: WEAR_ACCENT_OPTIONS.first()
    val accentName = stringResource(accentOption.labelRes)
    val avatarColor = resolveAvatarColor(settings.avatarColorId)
    val status = WearOnlineStatus.fromId(settings.statusId)
    val statusColor = Color(status.colorHex)
    val initial = settings.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "P"

    Box(modifier = Modifier.fillMaxSize()) {
        ScreenScaffold(
            scrollState = columnState,
            scrollIndicator = {
                if (!scrollCaptureInProgress) {
                    ScrollIndicator(state = columnState)
                }
            },
            edgeButton = {
                EdgeButton(
                    onClick = onBack,
                    modifier = Modifier.scrollable(
                        state = columnState,
                        orientation = Orientation.Vertical,
                        reverseDirection = true,
                        overscrollEffect = overscrollEffect
                    )
                ) {
                    Text(stringResource(R.string.wear_back))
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 10.dp)
                            .scale(1f - 0.18f * collapseProgress)
                            .alpha(1f - 0.65f * collapseProgress),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(94.dp)
                                .clickable(onClick = onOpenEditProfile),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(94.dp)
                                    .rotate(slowAngle)
                                    .clip(WearM3EShapes.cookie7)
                                    .background(avatarColor.copy(alpha = 0.24f))
                                    .border(BorderStroke(2.5.dp, avatarColor), WearM3EShapes.cookie7)
                            )
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = Color.White
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .border(BorderStroke(2.dp, Color.Black), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_edit),
                                    contentDescription = stringResource(R.string.wear_settings_edit_profile),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = settings.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .border(
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                    CircleShape
                                )
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(status.labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    FilledTonalButton(
                        onClick = onOpenEditProfile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_edit),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(ButtonDefaults.IconSize)
                            )
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.wear_settings_edit_profile),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                item {
                    FilledTonalButton(
                        onClick = onOpenChatsSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_chat),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(ButtonDefaults.IconSize)
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = stringResource(R.string.wear_settings_chats_sub),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    ) {
                        Text(stringResource(R.string.wear_settings_chats))
                    }
                }

                item {
                    FilledTonalButton(
                        onClick = onOpenAppearance,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_palette),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(ButtonDefaults.IconSize)
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = stringResource(R.string.wear_settings_appearance_sub, accentName),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    ) {
                        Text(stringResource(R.string.wear_settings_appearance))
                    }
                }

                item {
                    SwitchButton(
                        checked = settings.hapticsEnabled,
                        onCheckedChange = onToggleHaptics,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                        label = {
                            Text(
                                text = stringResource(R.string.wear_pref_haptics),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }

                item {
                    FilledTonalButton(
                        onClick = onOpenStorage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_storage),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(ButtonDefaults.IconSize)
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = stringResource(R.string.wear_settings_storage_sub, notesCount),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    ) {
                        Text(stringResource(R.string.wear_settings_storage))
                    }
                }

                item {
                    FilledTonalButton(
                        onClick = onOpenAbout,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_info),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(ButtonDefaults.IconSize)
                            )
                        }
                    ) {
                        Text(stringResource(R.string.wear_about))
                    }
                }
            }
        }

        // Droplet avatar badge emerging under TimeText while scrolling
        TopDropletUnderClock(
            progress = collapseProgress,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            borderColor = avatarColor.copy(alpha = 0.7f)
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = avatarColor
            )
        }
    }
}

@Composable
private fun WearEditProfileScreen(
    settings: WearLiteSettings,
    onDictateName: () -> Unit,
    onSelectStatus: (WearOnlineStatus) -> Unit,
    onSelectAvatarColor: (String) -> Unit,
    onBack: () -> Unit
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val overscrollEffect = rememberOverscrollEffect()
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current
    val avatarColor = resolveAvatarColor(settings.avatarColorId)
    val initial = settings.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "P"

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = {
            if (!scrollCaptureInProgress) {
                ScrollIndicator(state = columnState)
            }
        },
        edgeButton = {
            EdgeButton(
                onClick = onBack,
                modifier = Modifier.scrollable(
                    state = columnState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = overscrollEffect
                )
            ) {
                Text(stringResource(R.string.wear_back))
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(WearM3EShapes.cookie7)
                            .background(avatarColor.copy(alpha = 0.24f))
                            .border(BorderStroke(2.dp, avatarColor), WearM3EShapes.cookie7),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = settings.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            item {
                FilledTonalButton(
                    onClick = onDictateName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_mic),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                    }
                ) {
                    Text(
                        text = stringResource(R.string.wear_profile_name_voice),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
                        text = stringResource(R.string.wear_profile_status_section),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(items = WearOnlineStatus.entries, key = { it.id }) { statusOption ->
                val isSelected = statusOption.id == settings.statusId
                val dotColor = Color(statusOption.colorHex)
                FilledTonalButton(
                    onClick = { onSelectStatus(statusOption) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(
                                    width = if (isSelected) 2.dp else 0.dp,
                                    color = if (isSelected) Color.White else Color.Transparent,
                                    shape = CircleShape
                                )
                        )
                    }
                ) {
                    Text(
                        text = stringResource(statusOption.labelRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
                        text = stringResource(R.string.wear_profile_avatar_section),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(items = WEAR_ACCENT_OPTIONS, key = { "av_${it.id}" }) { option ->
                val isSelected = option.id == settings.avatarColorId
                FilledTonalButton(
                    onClick = { onSelectAvatarColor(option.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(WearM3EShapes.clover4)
                                .background(option.color)
                                .border(
                                    width = if (isSelected) 2.dp else 0.dp,
                                    color = if (isSelected) Color.White else Color.Transparent,
                                    shape = WearM3EShapes.clover4
                                )
                        )
                    }
                ) {
                    Text(
                        text = stringResource(option.labelRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun WearSettingsChatsScreen(
    showTimestamps: Boolean,
    onToggleTimestamps: (Boolean) -> Unit,
    onOpenTemplates: () -> Unit,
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
                onClick = onBack,
                modifier = Modifier.scrollable(
                    state = columnState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = overscrollEffect
                )
            ) {
                Text(stringResource(R.string.wear_back))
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
                    Text(stringResource(R.string.wear_settings_chats))
                }
            }
            item {
                SwitchButton(
                    checked = showTimestamps,
                    onCheckedChange = onToggleTimestamps,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    label = {
                        Text(
                            text = stringResource(R.string.wear_pref_timestamps),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
            item {
                FilledTonalButton(
                    onClick = onOpenTemplates,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_flash),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                    }
                ) {
                    Text(stringResource(R.string.wear_templates))
                }
            }
        }
    }
}

@Composable
private fun WearSettingsAppearanceScreen(
    selectedAccentId: String,
    onSelectAccent: (String) -> Unit,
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
                onClick = onBack,
                modifier = Modifier.scrollable(
                    state = columnState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = overscrollEffect
                )
            ) {
                Text(stringResource(R.string.wear_back))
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
                    Text(stringResource(R.string.wear_settings_appearance))
                }
            }
            items(items = WEAR_ACCENT_OPTIONS, key = { it.id }) { option ->
                val isSelected = option.id == selectedAccentId
                FilledTonalButton(
                    onClick = { onSelectAccent(option.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(WearM3EShapes.cookie6)
                                .background(option.color)
                                .border(
                                    width = if (isSelected) 2.dp else 0.dp,
                                    color = if (isSelected) Color.White else Color.Transparent,
                                    shape = WearM3EShapes.cookie6
                                )
                        )
                    }
                ) {
                    Text(
                        text = stringResource(option.labelRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun WearSettingsStorageScreen(
    notesCount: Int,
    storageBytes: Int,
    onClearNotes: () -> Unit,
    onBack: () -> Unit
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val overscrollEffect = rememberOverscrollEffect()
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current

    val formattedSize = if (storageBytes < 1024) {
        "$storageBytes B"
    } else {
        String.format(Locale.getDefault(), "%.1f KB", storageBytes / 1024f)
    }

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = {
            if (!scrollCaptureInProgress) {
                ScrollIndicator(state = columnState)
            }
        },
        edgeButton = {
            EdgeButton(
                onClick = onBack,
                modifier = Modifier.scrollable(
                    state = columnState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = overscrollEffect
                )
            ) {
                Text(stringResource(R.string.wear_back))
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
                    Text(stringResource(R.string.wear_settings_storage))
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.wear_notes_count, notesCount),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.wear_storage_used, formattedSize),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            item {
                FilledTonalButton(
                    onClick = onClearNotes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_delete),
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                    }
                ) {
                    Text(stringResource(R.string.wear_clear_notes))
                }
            }
        }
    }
}

@Composable
private fun WearNotesScreen(
    messages: List<LiteMessage>,
    showTimestamps: Boolean,
    onQuickNote: (String) -> Unit,
    onVoiceNote: () -> Unit,
    onOpenTemplates: () -> Unit,
    onClearNotes: () -> Unit,
    onBack: () -> Unit
) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val overscrollEffect = rememberOverscrollEffect()
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current
    val notesCount = messages.count { it.isOutgoing }

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = {
            if (!scrollCaptureInProgress) {
                ScrollIndicator(state = columnState)
            }
        },
        edgeButton = {
            EdgeButton(
                onClick = onVoiceNote,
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
                            text = stringResource(R.string.wear_notes_name),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.wear_notes_count, notesCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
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
                items(items = messages, key = { it.id }) { msg ->
                    LiteMessageBubble(
                        message = msg,
                        showTimestamp = showTimestamps
                    )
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

            items(items = QUICK_NOTE_CHIPS, key = { "chip_$it" }) { chip ->
                FilledTonalButton(
                    onClick = { onQuickNote(chip) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec)
                ) {
                    Text(
                        text = chip,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            item {
                FilledTonalButton(
                    onClick = onOpenTemplates,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_flash),
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                    }
                ) {
                    Text(stringResource(R.string.wear_all_templates))
                }
            }

            item {
                FilledTonalButton(
                    onClick = onClearNotes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_delete),
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                    }
                ) {
                    Text(stringResource(R.string.wear_clear_notes))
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
private fun WearTemplatesScreen(
    onPickTemplate: (String) -> Unit,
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
                onClick = onBack,
                modifier = Modifier.scrollable(
                    state = columnState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = overscrollEffect
                )
            ) {
                Text(stringResource(R.string.wear_back))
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
                        Text(stringResource(R.string.wear_templates))
                        Text(
                            text = stringResource(R.string.wear_templates_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(items = ALL_TEMPLATES, key = { "tpl_$it" }) { template ->
                FilledTonalButton(
                    onClick = { onPickTemplate(template) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_flash),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                    }
                ) {
                    Text(
                        text = template,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * About screen with real developer avatars inside rotating M3E shapes and
 * a Prime logo droplet that emerges beneath TimeText while scrolling.
 */
@Composable
private fun WearAboutScreen(onBack: () -> Unit) {
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val overscrollEffect = rememberOverscrollEffect()
    val scrollCaptureInProgress = LocalScrollCaptureInProgress.current
    val collapseProgress = rememberHeroCollapseProgress(columnState)

    val infiniteTransition = rememberInfiniteTransition(label = "about_rot")
    val slowAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 26000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "about_angle"
    )

    val m3eShapes = WearM3EShapes.rotatingCycle

    Box(modifier = Modifier.fillMaxSize()) {
        ScreenScaffold(
            scrollState = columnState,
            scrollIndicator = {
                if (!scrollCaptureInProgress) {
                    ScrollIndicator(state = columnState)
                }
            },
            edgeButton = {
                EdgeButton(
                    onClick = onBack,
                    modifier = Modifier.scrollable(
                        state = columnState,
                        orientation = Orientation.Vertical,
                        reverseDirection = true,
                        overscrollEffect = overscrollEffect
                    )
                ) {
                    Text(stringResource(R.string.wear_back))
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .scale(1f - 0.16f * collapseProgress)
                            .alpha(1f - 0.7f * collapseProgress),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(56.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .rotate(slowAngle)
                                    .clip(WearM3EShapes.cookie6)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .border(
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                                        WearM3EShapes.cookie6
                                    )
                            )
                            Icon(
                                painter = painterResource(id = R.drawable.ic_prime_logo_mark),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.wear_about_title),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.wear_about_version, BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.wear_about_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                item {
                    Text(
                        text = stringResource(R.string.wear_about_repo),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                item {
                    ListHeader(
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec)
                    ) {
                        Text(
                            text = stringResource(R.string.wear_about_core_creators),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                itemsIndexed(
                    items = CORE_CREATORS,
                    key = { _, p -> "core_${p.name}" }
                ) { idx, person ->
                    WearCreditCard(
                        person = person,
                        isCore = true,
                        shape = m3eShapes[idx % m3eShapes.size],
                        rotation = if (idx % 2 == 0) slowAngle else -slowAngle
                    )
                }

                item {
                    ListHeader(
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec)
                    ) {
                        Text(
                            text = stringResource(R.string.wear_about_other_creators),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                itemsIndexed(
                    items = OTHER_CREATORS,
                    key = { _, p -> "other_${p.name}" }
                ) { idx, person ->
                    WearCreditCard(
                        person = person,
                        isCore = false,
                        shape = m3eShapes[(idx + 2) % m3eShapes.size],
                        rotation = 0f
                    )
                }

                item {
                    Text(
                        text = stringResource(R.string.wear_about_sync_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Prime logo droplet badge emerging under TimeText while scrolling
        TopDropletUnderClock(
            progress = collapseProgress,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_prime_logo_mark),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun WearCreditCard(
    person: WearCredit,
    isCore: Boolean,
    shape: Shape,
    rotation: Float
) {
    val badgeBg = if (isCore) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val badgeTint = if (isCore) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val monogram = person.monogram ?: person.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val avatarSize = if (isCore) 40.dp else 30.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (isCore) MaterialTheme.colorScheme.surfaceContainer
                else MaterialTheme.colorScheme.surfaceContainerLow
            )
            .border(
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                RoundedCornerShape(18.dp)
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(avatarSize),
            contentAlignment = Alignment.Center
        ) {
            if (person.avatarResId != null) {
                Image(
                    painter = painterResource(id = person.avatarResId),
                    contentDescription = person.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(avatarSize)
                        .clip(shape)
                        .border(
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            shape
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(avatarSize)
                        .rotate(rotation)
                        .clip(shape)
                        .background(badgeBg)
                )
                Text(
                    text = monogram,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeTint
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (!person.role.isNullOrEmpty()) {
                Text(
                    text = person.role,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = person.name,
                style = if (isCore) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiteMessageBubble(
    message: LiteMessage,
    showTimestamp: Boolean
) {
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
    val shape = if (message.isOutgoing) {
        RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 14.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 4.dp, bottomEnd = 14.dp)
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
                .clip(shape)
                .background(containerColor)
                .border(
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    shape
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor
            )
            if (showTimestamp && message.time.isNotEmpty()) {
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
private fun WearAboutPreview() {
    WearLiteTheme {
        AppScaffold(timeText = { TimeText() }) {
            WearAboutScreen(onBack = {})
        }
    }
}
