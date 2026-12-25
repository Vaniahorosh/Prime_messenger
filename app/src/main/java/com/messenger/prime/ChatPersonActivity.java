package com.messenger.prime;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.app.NotificationChannel;
import android.view.inputmethod.InputMethodManager;
import java.util.Calendar;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.webkit.MimeTypeMap;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.WindowManager;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import android.net.Uri;
import android.os.Environment;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.Vibrator;
import android.os.VibrationEffect;
import android.view.ViewConfiguration;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import android.view.inputmethod.EditorInfo;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.bumptech.glide.signature.ObjectKey;

import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

import eightbitlab.com.blurview.BlurAlgorithm;
import eightbitlab.com.blurview.BlurView;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;

import android.util.Log;
import android.util.LruCache;
import android.util.Size;
import android.media.ThumbnailUtils;
import android.view.GestureDetector;
import android.view.Gravity;

import android.view.HapticFeedbackConstants;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;

import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.content.ContentUris;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.provider.MediaStore;

import androidx.appcompat.app.AlertDialog;
import androidx.core.app.RemoteInput;
import androidx.core.content.FileProvider;
import androidx.core.content.pm.PackageInfoCompat;
import androidx.core.util.Pair;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import java.util.concurrent.Executors;
import android.view.LayoutInflater;

import androidx.activity.BackEventCompat;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.app.ActivityOptionsCompat;
import androidx.appcompat.app.AppCompatActivity;
import androidx.compose.ui.platform.ComposeView;
import androidx.core.app.NotificationCompat;
import androidx.core.app.Person;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.drawable.IconCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.io.OutputStream;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.imageview.ShapeableImageView;
import androidx.core.view.WindowCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsAnimationCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.graphics.Insets;
import androidx.recyclerview.widget.SimpleItemAnimator;

import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.UUID;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.json.JSONArray;
import org.json.JSONObject;

import kotlin.Unit;

public class ChatPersonActivity extends AppCompatActivity implements BluetoothConnectionManager.ConnectionCallback, PrimeMusicManager.PlayerListener {

    private static final String TAG = "ChatPersonActivity";
    private static final UUID UUID_CHAT = UUID.fromString("fa87c0d0-afac-11de-8a39-0800200c9a66");
    private static final ThreadLocal<SimpleDateFormat> TIME_FORMATTER =
            ThreadLocal.withInitial(() -> new SimpleDateFormat("HH:mm", Locale.getDefault()));
    private static final ThreadLocal<SimpleDateFormat> DATE_TIME_FORMATTER =
            ThreadLocal.withInitial(() -> new SimpleDateFormat("d MMM в HH:mm", Locale.getDefault()));

    private static final int MESSAGE_READ = 1;
    private static final int MESSAGE_WRITE = 2;
    private static final int MESSAGE_TOAST = 3;
    private static final int HANDSHAKE_SUCCESS = 4;
    private static final int MESSAGE_READ_PHOTO = 5;
    private static final int MESSAGE_READ_FILE = 6;
    private static final int MESSAGE_TYPING = 7;
    private static final int MESSAGE_EDIT_RECEIVED = 8;
    private static final int MESSAGE_CHAT_DELETED = 9;
    private static final int MESSAGE_READ_RECEIPT = 10;
    private static final int MESSAGE_DISCONNECTED = 11;
    private static final int MESSAGE_DELETE_SINGLE = 12;
    private static final int MESSAGE_PRESENCE_UPDATED = 13;
    private static final int MESSAGE_REACTION_RECEIVED = 14;
    private static final int MESSAGE_SEND_PROGRESS = 16;
    private static final int MESSAGE_SEND_CANCELLED = 17;

    private static final byte TYPE_TEXT = 0x01;
    private static final byte TYPE_PHOTO = 0x02;
    private static final byte TYPE_PING = 0x03;
    private static final byte TYPE_TYPING = 0x04;
    private static final byte TYPE_EDIT = 0x05;
    private static final byte TYPE_ACK = 0x06;
    private static final byte TYPE_AVATAR = 0x07;
    private static final byte TYPE_CHAT_DELETED = 0x08;
    private static final byte TYPE_DISCONNECT = 0x09;
    private static final byte TYPE_READ_RECEIPT = 0x0A;
    private static final byte TYPE_DELETE_MSG = 0x0B;
    private static final byte TYPE_PRESENCE = 0x0C;
    private static final byte TYPE_REACTION = 0x0D;
    private static final byte TYPE_FILE = 0x0E;
    private kotlin.jvm.functions.Function2<Byte, byte[], kotlin.Unit> companionPacketListener;
    private static final byte TYPE_PROFILE_UPDATE = 0x0F;
    private static final byte TYPE_SYNC_DELETIONS = 0x10;
    private static final byte TYPE_COVER = 0x11;
    private static final byte TYPE_STICKER_PACK = 0x12;
    private static final byte TYPE_STICKER_PACK_REQ = 0x13;

    private static class PendingMessage {
        byte type;
        byte[] payload;

        PendingMessage(byte type, byte[] payload) {
            this.type = type;
            this.payload = payload;
        }
    }

    private final Queue<PendingMessage> pendingMessageQueue = new ConcurrentLinkedQueue<>();
    private volatile String pendingReadReceiptMsgId = null;
    private static final ExecutorService ioExecutor = Executors.newCachedThreadPool();
    public static volatile String activeSendingMessageId = null;
    public static volatile String activeSendingTargetUsername = null;

    private void runOnIoThread(Runnable runnable) {
        if (ioExecutor != null && !ioExecutor.isShutdown()) {
            try {
                ioExecutor.execute(runnable);
            } catch (Exception ignored) {}
        }
    }

    private String targetUsername;
    private String deviceAddress;
    private String pendingTargetMessageId;
    private boolean isOnlineExpected;
    private boolean isCleanStartRequested;
    private String localUsername;

    private boolean isCleanChatStart() {
        if (isCleanStartRequested) return true;
        if (chatAdapter != null) {
            return chatAdapter.getItemCount() == 0;
        }
        String key = (targetUsername != null && !targetUsername.isEmpty()) ? targetUsername : deviceAddress;
        return key == null || key.isEmpty() || ChatHistoryManager.loadMessages(this, key).isEmpty();
    }

    private BluetoothAdapter bluetoothAdapter;

    private static final Set<String> processedIncomingMsgIds = Collections.newSetFromMap(
            new LinkedHashMap<String, Boolean>(200, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Entry<String, Boolean> eldest) {
                    return size() > 300;
                }
            }
    );

    private boolean isDuplicatePacket(String msgId) {
        if (msgId == null || msgId.trim().isEmpty()) return false;
        if (!processedIncomingMsgIds.add(msgId.trim())) {
            Log.w(TAG, "DDoS Guard: Duplicate packet dropped for msgId: " + msgId);
            return true;
        }
        return false;
    }

    private TextView tvChatStatus;
    private eightbitlab.com.blurview.BlurView layoutMusicIsland;
    private View layoutVersionInfo;
    private TextView tvVersionInfoText;
    private ImageButton btnVersionInfoClose;
    private ImageView ivHeaderVersionBadge;
    private View layoutMusicSection;
    private boolean isVersionInfoDismissed = false;
    private TextView tvMusicIslandTitle, tvMusicIslandTime;
    private ProgressBar pbMusicIslandProgress;
    private ImageView btnMusicIslandPlayPause;
    private ImageButton btnMusicIslandClose;
    private TextView tvChatName;
    private View blurFloatingDate;
    private TextView tvFloatingDate;
    private long lastFloatingDateDayKey = -1L;
    private RecyclerView rvMessages;
    private EditText etMessage;
    private ChatAdapter chatAdapter;
    private Handler handler;

    private View layoutHeaderNormal;
    private View layoutHeaderSelection;
    private ImageButton btnCancelSelection;
    private TextView tvSelectionCounter;
    private ImageButton btnMultiReply;
    private ImageButton btnMultiSave;
    private ImageButton btnMultiShare;
    private ImageButton btnMultiForward;
    private ImageButton btnMultiCopy;
    private ImageButton btnMultiDelete;
    private boolean isMultiSelectionActive = false;

    private NotesHelper.NotesFilter activeNotesFilter = NotesHelper.NotesFilter.ALL;
    private final List<ChatMessage> allNotesMessages = new ArrayList<>();
    private final java.util.Map<NotesHelper.NotesFilter, TextView> notesFilterChipViews = new java.util.LinkedHashMap<>();
    private final java.util.Map<NotesHelper.NotesFilter, eightbitlab.com.blurview.BlurView> notesFilterBlurViews = new java.util.LinkedHashMap<>();
    private View layoutNotesEmptyState;
    private ImageView ivNotesEmptyIcon;
    private TextView tvNotesEmptyTitle;
    private TextView tvNotesEmptySubtitle;
    private View layoutNotesEmptyActions;
    private com.google.android.material.button.MaterialButton btnNotesEmptyResetFilter;

    private View layoutInput;
    private ImageButton btnAttach;
    private ImageButton btnSend;
    private ImageButton btnFormat;
    private ImageButton btnVoiceVideoNote;
    private boolean isVideoNoteMode = false;
    private ImageButton btnCancelEdit;
    private ImageButton btnCloseEditBar;
    private View layoutEditBar;
    private View layoutActionIsland;

    private View layoutPullIndicator;
    private ProgressBar pbPullProgress;
    private TextView tvPullStatus;
    private ImageView ivPullCheck;
    private boolean isPullToOpenActive = false;
    private boolean stage1HapticTriggered = false;
    private float pullStartY = 0f;
    private float pullStartX = 0f;

    private View layoutReplyBar;
    private ImageView ivReplyBarThumb;
    private TextView tvReplyBarTitle;
    private TextView tvReplyBarText;
    private ImageButton btnCloseReplyBar;
    private ChatMessage replyingToMessage = null;
    private String replyingToText = null;
    private int replyingToAttachmentIndex = -1;

    // Attachment Panel & Pending Attachment Views
    private BottomSheetDialog attachmentDialog;
    private View btnConfirmAttachment;
    private View layoutConfirmContainer;
    private View hsvAttachmentTabs;
    private TextView tvConfirmBadgeCounter;
    private int lastConfirmCount = -1;
    private View layoutAttachmentPanel;
    private LinearLayout layoutPendingAttachment;
    private View btnPendingMediaMode;
    private ImageView ivPendingMediaModeIcon;
    private TextView tvPendingMediaModeLabel;
    private RecyclerView rvPendingCards;
    private PendingCardsAdapter pendingCardsAdapter;
    private int lastSwipedAttachmentIndex = -1;
    private String lastSwipedAttachmentMsgId = null;
    private boolean swipeReplyTriggered = false;
    private LinearLayout layoutSendingProgress;
    private com.messenger.prime.PrimeWaterLoadingView pbSendingProgress;
    private com.messenger.prime.WavyLinearProgressView pbSendingProgressTrack;
    private TextView tvSendingProgressTitle;
    private TextView tvSendingProgressPercent;
    private ImageButton btnCancelSendingProgress;
    private eightbitlab.com.blurview.BlurView fabScrollToBottom;
    private View btnCancelPending;
    private String currentSendingMessageId = null;
    private final Handler sendingProgressWatchdogHandler = new Handler(Looper.getMainLooper());
    private final Runnable sendingProgressWatchdogRunnable = () -> {
        if (isFinishing() || isDestroyed()) return;
        String activeId = currentSendingMessageId != null ? currentSendingMessageId : activeSendingMessageId;
        if (activeId == null) {
            hideSendingProgressUi();
            return;
        }
        ChatMessage m = chatAdapter != null ? chatAdapter.findMessageById(activeId) : null;
        if (m == null || m.getMessageStatus() == MessageStatus.SENT || m.getMessageStatus() == MessageStatus.READ || !isConnectionActive()) {
            hideSendingProgressUi();
        }
    };
    private String currentSendingTitle = "Отправка файла";

    // Attachment Panel Modes UI
    private LinearLayout layoutModePhoto, layoutModeFiles, layoutModeMusic, layoutModeChecklist;
    private FrameLayout vModePhotoBg, vModeFilesBg, vModeMusicBg, vModeChecklistBg;
    private ImageView ivModePhotoIcon, ivModeFilesIcon, ivModeMusicIcon, ivModeChecklistIcon;
    private TextView tvModePhotoLabel, tvModeFilesLabel, tvModeMusicLabel, tvModeChecklistLabel;

    // Attachment Panel Content Sections UI
    private FrameLayout layoutSectionsContainer;
    private View layoutSectionPhoto, layoutSectionFiles, layoutSectionMusic, layoutSectionChecklist;
    
    private RecyclerView rvMusicGrid;
    private TextView tvMusicEmpty;
    private View btnMusicTabDevice, btnMusicTabSaved;
    private MusicTrackAdapter musicAdapter;
    private List<com.messenger.prime.TrackItem> currentMusicList = new ArrayList<>();
    private boolean showingSavedMusic = false;
    private RecyclerView rvGalleryGrid, rvFilesGrid;
    private TextView tvGalleryEmpty, tvFilesEmpty;

    // Attachment State
    private boolean isAttachmentPanelOpen = false;
    private float attachmentExpandProgress = 0f;
    private int attachmentStatusBarTopPx = 0;
    private int attachmentBottomInsetPx = 0;
    private int attachmentBaseSectionsHeightPx = 0;
    private boolean attachmentSheetCallbackRegistered = false;
    private View layoutAttachmentBottomBar = null;
    private View btnOpenSystemGalleryRef = null;
    private View btnOpenSystemFileManagerRef = null;
    private PrimeVideoMessageRecorder videoMessageRecorder;
    private OnBackPressedCallback chatBackCallback;
    private com.messenger.prime.emoji.PrimeEmojiPanelHelper emojiPanelHelper;
    private String pendingStickerPackId = null;

    // Smooth IME & Emoji Panel synchronization state
    private boolean hasAppliedWindowInsets = false;
    private int lastSystemBarsBottomInset = 0;
    private int lastImeBottomInset = 0;
    private boolean isImeAnimating = false;
    private boolean imeAnimPrepared = false;
    private WindowInsetsAnimationCompat activeImeAnimation = null;
    private int imeStartTotalBottom = 0;
    private int imeEndTotalBottom = 0;
    private int imeTotalDelta = 0;
    private int imeRvCloseShift = 0;
    private boolean imeWasNearBottom = false;
    private boolean imeWasStrictBottom = false;
    private int imeAnchorPos = RecyclerView.NO_POSITION;
    private int imeAnchorDecoratedTop = 0;

    private boolean isEmojiPanelAnimating = false;
    private boolean panelWasNearBottom = false;
    private boolean panelWasStrictBottom = false;
    private int panelAnchorPos = RecyclerView.NO_POSITION;
    private int panelAnchorDecoratedTop = 0;
    private int panelRvCloseShift = 0;
    private float latestPanelCloseProgress = 0f;
    private androidx.core.view.OneShotPreDrawListener panelClosePreDrawListener = null;
    private ValueAnimator handoffDropAnimator = null;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickMultipleStickersLauncher =
            registerForActivityResult(new ActivityResultContracts.PickMultipleVisualMedia(), uris -> {
                if (uris != null && !uris.isEmpty() && pendingStickerPackId != null) {
                    final String packId = pendingStickerPackId;
                    runOnIoThread(() -> {
                        int count = com.messenger.prime.emoji.StickerManager.INSTANCE.addMultipleStickersToPack(
                                ChatPersonActivity.this, packId, uris
                        );
                        if (count > 0) {
                            runOnUiThread(() -> {
                                PrimeNotification.show(ChatPersonActivity.this, "Добавлено стикеров: " + count);
                            });
                        }
                    });
                }
                pendingStickerPackId = null;
            });

    private void sendSticker(String stickerPath, String packId, String packName) {
        if (stickerPath == null || stickerPath.isEmpty()) return;
        com.messenger.prime.emoji.StickerManager.INSTANCE.addRecentSticker(ChatPersonActivity.this, stickerPath);
        syncStickerPackWithPeerIfNeeded(packId);
        boolean isVideoSticker = stickerPath.endsWith(".mp4") || stickerPath.endsWith(".webm");
        String caption = "STICKER:" + (packId != null ? packId : "") + ":" + (packName != null ? packName : "");
        try {
            File stickerFile = new File(stickerPath);
            Uri stickerUri = androidx.core.content.FileProvider.getUriForFile(
                    ChatPersonActivity.this,
                    getPackageName() + ".fileprovider",
                    stickerFile
            );
            if (isVideoSticker) {
                PendingAttachmentItem item = new PendingAttachmentItem(
                        stickerUri, stickerPath, stickerFile.getName(), stickerFile.length(),
                        true, false, ChatMessage.MessageType.STICKER, null, "0:03"
                );
                sendVideoOrFile(item, caption);
            } else {
                sendPhoto(stickerUri, caption);
            }
        } catch (Exception e) {
            File f = new File(stickerPath);
            Uri fileUri = Uri.fromFile(f);
            if (isVideoSticker) {
                PendingAttachmentItem item = new PendingAttachmentItem(
                        fileUri, stickerPath, f.getName(), f.length(),
                        true, false, ChatMessage.MessageType.STICKER, null, "0:03"
                );
                sendVideoOrFile(item, caption);
            } else {
                sendPhoto(fileUri, caption);
            }
        }
    }

    private void syncStickerPackWithPeerIfNeeded(String packId) {
        if (packId == null || packId.trim().isEmpty()) return;
        runOnIoThread(() -> {
            try {
                if (!isConnectionActive()) return;
                com.messenger.prime.emoji.StickerPack pack =
                        com.messenger.prime.emoji.StickerManager.INSTANCE.getPackById(ChatPersonActivity.this, packId);
                if (pack == null) {
                    pack = com.messenger.prime.emoji.StickerManager.INSTANCE.getReceivedPackById(ChatPersonActivity.this, packId);
                }
                if (pack == null) return;

                String peerKey = (deviceAddress != null && !deviceAddress.isEmpty()) ? deviceAddress : targetUsername;
                if (peerKey == null || peerKey.isEmpty()) return;

                String sig = com.messenger.prime.emoji.StickerManager.INSTANCE.getPackSignature(pack);
                SharedPreferences sp = getSharedPreferences("PrimeStickerSync", Context.MODE_PRIVATE);
                String prefKey = "synced_" + peerKey + "_" + packId;
                if (sig.equals(sp.getString(prefKey, null))) {
                    return;
                }

                byte[] packPayload = com.messenger.prime.emoji.StickerManager.INSTANCE.buildStickerPackPayload(ChatPersonActivity.this, packId);
                if (packPayload != null && packPayload.length > 0) {
                    sendPacket(TYPE_STICKER_PACK, packPayload);
                    sp.edit().putString(prefKey, sig).apply();
                }
            } catch (Exception e) {
                Log.w(TAG, "Failed to sync sticker pack with peer", e);
            }
        });
    }

    private void showStickerPackBottomSheet(String packId, String packName) {
        ArrayList<String> fallbackPaths = new ArrayList<>();
        if (chatAdapter != null && chatAdapter.getMessages() != null) {
            for (ChatMessage m : chatAdapter.getMessages()) {
                if (m == null || !m.isSticker()) continue;
                boolean sameId = packId != null && !packId.isEmpty() && packId.equals(m.getStickerPackId());
                boolean sameName = packName != null && !packName.isEmpty() && packName.equals(m.getStickerPackName());
                if (sameId || sameName) {
                    String p = m.getImagePath();
                    if (p != null && !p.isEmpty() && new File(p).exists() && !fallbackPaths.contains(p)) {
                        fallbackPaths.add(p);
                    }
                }
            }
        }

        if (packId != null && !packId.trim().isEmpty()) {
            boolean hasUserPack = com.messenger.prime.emoji.StickerManager.INSTANCE.getPackById(this, packId) != null;
            boolean hasReceivedPack = com.messenger.prime.emoji.StickerManager.INSTANCE.getReceivedPackById(this, packId) != null;
            if (!hasUserPack && !hasReceivedPack && isConnectionActive()) {
                runOnIoThread(() -> sendPacket(TYPE_STICKER_PACK_REQ, packId.getBytes(StandardCharsets.UTF_8)));
            }
        }

        com.messenger.prime.emoji.StickerPackBottomSheet sheet =
                com.messenger.prime.emoji.StickerPackBottomSheet.Companion.newInstance(
                        packId, packName, fallbackPaths,
                        (path, pId, pName) -> {
                            sendSticker(path, pId, pName);
                            return kotlin.Unit.INSTANCE;
                        }
                );
        if (!isFinishing() && !isDestroyed() && !getSupportFragmentManager().isStateSaved()) {
            sheet.show(getSupportFragmentManager(), "StickerPackBottomSheet");
        }
    }

    private int predictiveBackTarget = 0; // 0: none, 1: emoji, 2: search, 3: edit, 4: multiSelection

    private boolean isInChatSearchVisible() {
        View searchBar = findViewById(R.id.layoutInChatSearchBar);
        return searchBar != null && searchBar.getVisibility() == View.VISIBLE;
    }

    private void updateBackCallbackState() {
        if (chatBackCallback != null) {
            boolean hasActiveMode = (videoMessageRecorder != null && videoMessageRecorder.isRecordingOrPreviewing())
                    || isMultiSelectionActive
                    || isAttachmentPanelOpen
                    || (emojiPanelHelper != null && emojiPanelHelper.isBackInterceptable())
                    || isInChatSearchVisible()
                    || isEditMode;
            chatBackCallback.setEnabled(hasActiveMode);
        }
    }

    public boolean hasActiveBackIntercept() {
        return chatBackCallback != null && chatBackCallback.isEnabled();
    }
    // Slidr removed, using Predictive Back
    private com.messenger.prime.VideoNoteIslandManager videoNoteIslandManager;
    private com.messenger.prime.FloatingPipManager floatingPipManager;
    private com.messenger.prime.VideoNoteMediaSessionManager videoNoteMediaSessionManager;
    private int currentAttachmentMode = 0; // 0: Photo, 1: Files, 2: Music, 3: Checklist
    private PendingAttachment currentPendingAttachment = null;
    private GalleryGridAdapter galleryAdapter;
    private FileGridAdapter filesAdapter;
    private ChecklistComposerController checklistComposerController;
    private DragSelectRecyclerTouchHelper galleryDragSelectHelper;
    private DragSelectRecyclerTouchHelper filesDragSelectHelper;
    private DragSelectRecyclerTouchHelper musicDragSelectHelper;
    private DragSelectRecyclerTouchHelper chatDragSelectHelper;

    private boolean isEditMode = false;
    private String editingMessageId = null;
    private ChatMessage editingOriginalMessage = null;
    private final List<String> editingOriginalAttachmentKeys = new ArrayList<>();
    private String editingOriginalMultiStyle = null;
    private boolean isOpeningSubActivity = false;

    private Uri cameraPhotoUri = null;
    private Uri cameraVideoUri = null;

    private final ActivityResultLauncher<Intent> cameraPhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    if (cameraPhotoUri != null) {
                        setPendingAttachmentFromUri(cameraPhotoUri, false, "Фото с камеры");
                    } else if (result.getData() != null && result.getData().getData() != null) {
                        setPendingAttachmentFromUri(result.getData().getData(), false, "Фото с камеры");
                    }
                }
            });

    private final ActivityResultLauncher<Intent> cameraVideoLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    if (cameraVideoUri != null) {
                        setPendingAttachmentFromUri(cameraVideoUri, true, "Видео с камеры");
                    } else if (result.getData() != null && result.getData().getData() != null) {
                        setPendingAttachmentFromUri(result.getData().getData(), true, "Видео с камеры");
                    }
                }
            });

    private final ActivityResultLauncher<Intent> richEditorLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String formattedText = result.getData().getStringExtra(RichEditorActivity.RESULT_CONTENT);
                    boolean sendImmediately = result.getData().getBooleanExtra("EXTRA_SEND_IMMEDIATELY", false);
                    if (formattedText != null) {
                        if (sendImmediately) {
                            if (!formattedText.trim().isEmpty()) {
                                if (isEditMode && editingMessageId != null) {
                                    if (!isNotesChat()) {
                                        String payloadStr = editingMessageId + ":::" + formattedText;
                                        byte[] payloadBytes = payloadStr.getBytes(StandardCharsets.UTF_8);
                                        if (isConnectionActive()) {
                                            sendPacket(TYPE_EDIT, payloadBytes);
                                        } else {
                                            pendingMessageQueue.add(new PendingMessage(TYPE_EDIT, payloadBytes));
                                        }
                                    }
                                    chatAdapter.updateMessageTextById(editingMessageId, formattedText);
                                    syncNotesMessageTextInMemory(editingMessageId, formattedText);
                                    ChatHistoryManager.updateMessageText(ChatPersonActivity.this, targetUsername, editingMessageId, formattedText);
                                    ChatHistoryManager.updatePinnedMessageText(
                                            ChatPersonActivity.this,
                                            targetUsername,
                                            deviceAddress,
                                            editingMessageId,
                                            isNotesChat() ? NotesHelper.formatChecklistSummary(formattedText) : formattedText
                                    );
                                    setupPinnedMessageBar();
                                    ChatMessage newLast = getLastEffectiveChatMessage();
                                    if (newLast != null && Objects.equals(editingMessageId, newLast.getMessageId())) {
                                        saveLastMessageToChatList(isNotesChat() ? NotesHelper.formatNotePreview(newLast) : formattedText);
                                    }
                                    exitEditMode();
                                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, isNotesChat() ? "Заметка изменена" : "Сообщение изменено", null);
                                } else {
                                    sendText(formattedText);
                                }
                            }
                            if (etMessage != null) etMessage.setText("");
                        } else {
                            if (etMessage != null) {
                                etMessage.setText(formattedText);
                                etMessage.setSelection(etMessage.getText().length());
                            }
                        }
                        updateActionButtonsVisibility(false);
                        if (etMessage != null) {
                            etMessage.post(() -> {
                                if (!isFinishing() && !isDestroyed()) {
                                    updateFormatButtonVisibility(false);
                                }
                            });
                        }
                    }
                }
            });

    private final ActivityResultLauncher<Intent> keyMomentsLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String messageId = result.getData().getStringExtra(ChatKeyMomentsActivity.EXTRA_RESULT_MESSAGE_ID);
                    String highlightQuery = result.getData().getStringExtra(ChatKeyMomentsActivity.EXTRA_RESULT_HIGHLIGHT_QUERY);
                    if (messageId != null && !messageId.isEmpty()) {
                        if (rvMessages != null) {
                            rvMessages.post(() -> jumpToTargetMessage(messageId, highlightQuery));
                        } else {
                            jumpToTargetMessage(messageId, highlightQuery);
                        }
                    }
                }
            });

    private void openKeyMomentsPopup(String initialQuery) {
        if (isMultiSelectionActive || (chatAdapter != null && chatAdapter.isMultiSelectionMode())) {
            return;
        }
        View root = findViewById(R.id.chatRoot);
        ChatKeyMomentsActivity.captureBackdrop(root);
        String chatKey = isNotesChat() ? "Заметки" : targetUsername;
        Intent intent = ChatKeyMomentsActivity.createLaunchIntent(this, chatKey, deviceAddress, initialQuery);
        setOpeningSubActivity(true);
        keyMomentsLauncher.launch(intent);
    }

    private boolean isChatDeleted = false;
    private boolean isManuallyDisconnected = false;
    private boolean isReaderMode() {
        if (targetUsername == null) return false;
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        return sp.getBoolean("reader_mode_" + targetUsername, false) || sp.getBoolean("reader_mode_" + deviceAddress, false);
    }
    private boolean isRemoteUserOnline = false;
    private boolean skipInitialResumeReload = true;
    private boolean needsHistoryReloadOnResume = false;
    private boolean isHistorySyncReceiverRegistered = false;
    private boolean isChatDeletedReceiverRegistered = false;
    private Boolean lastTargetSendButton = null;
    private Boolean lastTargetFormatVisible = null;
    private long actionButtonsTransitionUntilMs = 0L;
    private String currentActivityState = "IDLE";
    private String myLocalActivityState = "IDLE";
    private int remoteVersionCode = -1;
    private boolean isRemoteDesktop = false;
    private boolean remoteHasVideoNotesSupport = true;
    private final Set<String> remoteFeatures = Collections.synchronizedSet(new java.util.HashSet<>());

    private static final Object PERSISTED_CHATS_LOCK = new Object();
    private static final ExecutorService persistedChatsExecutor = Executors.newSingleThreadExecutor();
    private volatile String cachedPartnerInfoOpenMode = "drag";
    private volatile boolean cachedPartnerInfoEnabled = true;
    private volatile String cachedHeaderStyle = "block";
    private volatile long lastPersistedActivityStateAtMs = 0L;
    private volatile String lastPersistedActivityStateValue = null;

    public void setOpeningSubActivity(boolean openingSubActivity) {
        this.isOpeningSubActivity = openingSubActivity;
    }
    private Boolean pendingRoleAsServer = null;
    private String remoteAvatarUri = null;

    private final Handler senderTypingHandler = new Handler(Looper.getMainLooper());
    private final Runnable stopSenderTypingRunnable = () -> {
        if ("TYPING".equalsIgnoreCase(myLocalActivityState)) {
            sendActivityState("IDLE");
        }
    };

    private long lastTypingSentTime = 0;
    private final Handler typingResetHandler = new Handler(Looper.getMainLooper());
    private final Runnable resetTypingRunnable = () -> {
        currentActivityState = "IDLE";
        saveActivityStateToChatList(targetUsername, "IDLE");
        if (isRemoteUserOnline) {
            setStatusWithAnimation("В сети", R.color.prime_success);
            checkAndUpdateVersionInfoIsland();
        } else {
            updateOfflineLastSeenStatus();
        }
    };

    private int connectionRetryCount = 0;
    private final Handler autoRetryHandler = new Handler(Looper.getMainLooper());
    private final Runnable autoRetryRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isFinishing() && !isDestroyed() && !isManuallyDisconnected && !isReaderMode() && !isConnectionActive() && !isChatDeleted) {
                connectionRetryCount++;
                Log.d(TAG, "Auto-retrying connection attempt " + connectionRetryCount + "...");
                startPrimeConnection();
            }
        }
    };

    private final Handler connectTimeoutHandler = new Handler(Looper.getMainLooper());
    private final Runnable connectTimeoutRunnable = new Runnable() {
        @Override
        public void run() {
            if (isConnectionActive()) return;
            if (!isConnectionActive()) {
                stopAnimatingStatus();
                updateOfflineLastSeenStatus();
                setOnlineStatusIndicator(false);
                updateInputVisibility(false);
                handleDisconnectionUiAndAutoReconnect();
            }
        }
    };

    private final Handler dateHideHandler = new Handler(Looper.getMainLooper());
    private final Runnable hideDateRunnable = () -> {
        View dateTarget = (blurFloatingDate != null) ? blurFloatingDate : tvFloatingDate;
        if (dateTarget != null) {
            dateTarget.animate()
                    .alpha(0f)
                    .setDuration(220)
                    .withEndAction(() -> {
                        dateTarget.setVisibility(View.GONE);
                        BlurViewKt.setBlurAutoUpdateSafe(dateTarget, false);
                    })
                    .start();
        }
    };

    private static String sanitizeMsgIdPrefix(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "u";
        String cleaned = raw.trim().replace(":::", "_").replaceAll("\\s+", "_");
        return cleaned.length() > 32 ? cleaned.substring(0, 32) : cleaned;
    }

    public static class ParsedMessagePayload {
        public String msgId = null;
        public String realText = "";
        public String replyToId = null;
        public String replyToSender = null;
        public String replyToText = null;
        public int replyToAttachmentIndex = -1;

        public static ParsedMessagePayload parse(String data) {
            ParsedMessagePayload p = new ParsedMessagePayload();
            if (data == null || data.isEmpty()) return p;

            String body = data;
            int sep = data.indexOf(":::");
            if (sep > 0 && sep <= 192) {
                String candidateId = data.substring(0, sep);
                boolean hasLineBreak = false;
                boolean hasWhitespace = false;
                for (int i = 0; i < candidateId.length(); i++) {
                    char ch = candidateId.charAt(i);
                    if (ch == '\n' || ch == '\r') {
                        hasLineBreak = true;
                        break;
                    }
                    if (Character.isWhitespace(ch)) {
                        hasWhitespace = true;
                    }
                }
                boolean looksLikeTimestampId = false;
                if (hasWhitespace && !hasLineBreak) {
                    int runDigits = 0;
                    for (int i = 0; i < candidateId.length(); i++) {
                        char ch = candidateId.charAt(i);
                        if (ch == '_') {
                            runDigits = 0;
                            int j = i + 1;
                            while (j < candidateId.length() && Character.isDigit(candidateId.charAt(j))) {
                                runDigits++;
                                j++;
                            }
                            if (runDigits >= 10 && (j == candidateId.length() || candidateId.charAt(j) == '_')) {
                                looksLikeTimestampId = true;
                                break;
                            }
                        }
                    }
                }
                if (!hasLineBreak && (!hasWhitespace || looksLikeTimestampId)) {
                    p.msgId = candidateId;
                    body = data.substring(sep + 3);
                }
            }

            int replySep = body.indexOf(":::REPLY:::");
            if (replySep != -1) {
                String replyPayload = body.substring(replySep + 11);
                p.realText = body.substring(0, replySep);
                MultiMediaLayoutHelper.ReplyWireParts rp = MultiMediaLayoutHelper.parseReplyWirePayload(replyPayload);
                p.replyToId = rp.replyToId;
                p.replyToSender = rp.replyToSender;
                p.replyToText = rp.replyToText;
                p.replyToAttachmentIndex = rp.replyToAttachmentIndex;
            } else {
                p.realText = body;
            }

            return p;
        }
    }

    private int pendingAttachmentModeToOpen = -1;
    private int editingPendingIndex = -1;
    private String editingOriginalUriStr = null;

    @SuppressLint("InlinedApi")
    private final ActivityResultLauncher<String[]> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                boolean connectGranted = Objects.equals(result.getOrDefault(Manifest.permission.BLUETOOTH_CONNECT, false), Boolean.TRUE);
                if (connectGranted || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    if (pendingRoleAsServer != null) {
                        pendingRoleAsServer = null;
                        startPrimeConnection();
                    }
                }
                loadGalleryMediaAsync();
                loadFilesAsync();
                if (musicAdapter != null) {
                    loadMusicTracksAsync();
                }
                if (pendingAttachmentModeToOpen != -1 && attachmentDialog != null && attachmentDialog.isShowing()) {
                    int mode = pendingAttachmentModeToOpen;
                    pendingAttachmentModeToOpen = -1;
                    if (mode == 3
                            || (mode == 1 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                            || (mode == 2 && hasAudioReadAccess())
                            || ((mode == 0 || mode == 1) && hasGalleryReadAccess())) {
                        switchAttachmentMode(mode);
                    }
                } else {
                    pendingAttachmentModeToOpen = -1;
                }
            });

    private boolean hasGalleryReadAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
                    || ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
                    || ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
                    || ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED;
        } else {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }
    }

    private boolean hasAudioReadAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED;
        } else {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }
    }

    private boolean ensureAttachmentTabPermission(int mode) {
        if (mode == 3) return true;
        if (mode == 1 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        if (mode == 2) {
            if (hasAudioReadAccess()) return true;
            pendingAttachmentModeToOpen = 2;
            String perm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ? Manifest.permission.READ_MEDIA_AUDIO
                    : Manifest.permission.READ_EXTERNAL_STORAGE;
            requestPermissionLauncher.launch(new String[]{perm});
            return false;
        }
        if (hasGalleryReadAccess()) return true;
        pendingAttachmentModeToOpen = mode;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            requestPermissionLauncher.launch(new String[]{
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            });
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissionLauncher.launch(new String[]{
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO
            });
        } else {
            requestPermissionLauncher.launch(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE});
        }
        return false;
    }

    private void hideSoftKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            View focusView = getCurrentFocus();
            if (focusView != null) {
                imm.hideSoftInputFromWindow(focusView.getWindowToken(), 0);
                focusView.clearFocus();
            } else if (etMessage != null) {
                imm.hideSoftInputFromWindow(etMessage.getWindowToken(), 0);
                etMessage.clearFocus();
            }
        }
    }

    private final ActivityResultLauncher<PickVisualMediaRequest> pickSystemGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.PickMultipleVisualMedia(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    for (Uri u : uris) {
                        try {
                            getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        } catch (Throwable ignored) {}
                    }
                    setPendingAttachmentFromUris(uris);
                }
            });

    private final ActivityResultLauncher<String> pickSystemFileLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    try {
                        getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (Throwable ignored) {}
                    setPendingAttachmentFromUri(uri, isVideoMimeOrPath(uri, getPathFromUri(uri)), "Файл из менеджера");
                }
            });

    public void sendActivityState(String stateStr) {
        if (stateStr != null) myLocalActivityState = stateStr;
        if (isNotesChat()) return;
        sendPacket(TYPE_TYPING, ("STATE:" + stateStr).getBytes(StandardCharsets.UTF_8));
    }

    private final ActivityResultLauncher<Intent> editPhotoLauncher = 
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() == RESULT_CANCELED && data != null) {
                    ArrayList<String> syncUris = data.getStringArrayListExtra(PhotoEditorActivity.EXTRA_SYNC_SELECTED_URIS);
                    if (syncUris != null && galleryAdapter != null) {
                        galleryAdapter.syncSelectedUris(syncUris);
                    }
                    editingPendingIndex = -1;
                    editingOriginalUriStr = null;
                    return;
                }
                if (result.getResultCode() == RESULT_OK && data != null) {
                    String caption = data.getStringExtra("EXTRA_CAPTION");
                    if (caption != null && !caption.trim().isEmpty() && etMessage != null) {
                        etMessage.setText(caption.trim());
                    }

                    ArrayList<String> resultUris = data.getStringArrayListExtra(PhotoEditorActivity.EXTRA_RESULT_MEDIA_LIST);
                    boolean[] resultIsVideo = data.getBooleanArrayExtra(PhotoEditorActivity.EXTRA_RESULT_MEDIA_IS_VIDEO);

                    if (resultUris != null && !resultUris.isEmpty() && (editingPendingIndex < 0 || resultUris.size() > 1)) {
                        PendingAttachment pending = new PendingAttachment();
                        if (currentPendingAttachment != null && currentPendingAttachment.items != null) {
                            for (PendingAttachmentItem existing : currentPendingAttachment.items) {
                                if (existing.messageType != ChatMessage.MessageType.IMAGE
                                        && existing.messageType != ChatMessage.MessageType.VIDEO) {
                                    pending.items.add(existing);
                                }
                            }
                            pending.multiMediaStyle = currentPendingAttachment.multiMediaStyle;
                        }
                        for (int i = 0; i < resultUris.size(); i++) {
                            String uriStr = resultUris.get(i);
                            if (uriStr == null || uriStr.isEmpty()) continue;
                            Uri u = Uri.parse(uriStr);
                            String path = getPathFromUri(u);
                            if (path == null || path.isEmpty()) path = uriStr;
                            boolean isVid = (resultIsVideo != null && i < resultIsVideo.length)
                                    ? resultIsVideo[i]
                                    : isVideoMimeOrPath(u, path);
                            String dispName = isVid ? "Видео" : "Фотография";
                            ChatMessage.MessageType msgType = isVid ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE;
                            String durStr = isVid ? getVideoDurationFromUri(u, path) : null;
                            pending.items.add(new PendingAttachmentItem(
                                    u, path, dispName, getFileSizeFromUri(u),
                                    isVid, false, msgType, null, durStr
                            ));
                        }
                        if (!pending.items.isEmpty()) {
                            currentPendingAttachment = pending;
                            showPendingAttachmentBar(pending);
                        }
                        if (galleryAdapter != null) {
                            galleryAdapter.clearSelection();
                        }
                        if (attachmentDialog != null && attachmentDialog.isShowing()) {
                            closeAttachmentPanel();
                        }
                        editingPendingIndex = -1;
                        editingOriginalUriStr = null;
                        return;
                    }

                    String editedUriStr = data.getStringExtra("EDITED_IMAGE_URI");
                    if (editedUriStr == null || editedUriStr.isEmpty()) {
                        editedUriStr = data.getStringExtra("EXTRA_IMAGE_URI");
                    }
                    if (editedUriStr == null || editedUriStr.isEmpty()) {
                        editedUriStr = data.getStringExtra("EDITED_MEDIA_URI");
                    }
                    if (editedUriStr != null && !editedUriStr.isEmpty()) {
                        Uri editedUri = Uri.parse(editedUriStr);
                        String path = getPathFromUri(editedUri);
                        if (path == null || path.isEmpty()) path = editedUriStr;
                        boolean isVideoResult = data.getBooleanExtra("IS_VIDEO_RESULT", false)
                                || isVideoMimeOrPath(editedUri, path);

                        if (currentPendingAttachment != null && currentPendingAttachment.items != null && !currentPendingAttachment.items.isEmpty()) {
                            PendingAttachmentItem targetItem = null;
                            if (editingPendingIndex >= 0 && editingPendingIndex < currentPendingAttachment.items.size()) {
                                PendingAttachmentItem candidate = currentPendingAttachment.items.get(editingPendingIndex);
                                if (candidate.messageType == ChatMessage.MessageType.IMAGE
                                        || candidate.messageType == ChatMessage.MessageType.VIDEO) {
                                    targetItem = candidate;
                                }
                            }
                            if (targetItem == null && editingOriginalUriStr != null) {
                                for (PendingAttachmentItem item : currentPendingAttachment.items) {
                                    String itemUriStr = item.uri != null ? item.uri.toString() : null;
                                    String itemOrigStr = item.originalUri != null ? item.originalUri.toString() : null;
                                    if (editingOriginalUriStr.equals(itemUriStr)
                                            || editingOriginalUriStr.equals(itemOrigStr)
                                            || editingOriginalUriStr.equals(item.path)
                                            || editingOriginalUriStr.equals(item.originalPath)) {
                                        targetItem = item;
                                        break;
                                    }
                                }
                            }
                            if (targetItem != null) {
                                targetItem.uri = editedUri;
                                targetItem.path = path;
                                targetItem.thumbnail = null;
                                targetItem.size = getFileSizeFromUri(editedUri);
                                targetItem.isVideo = isVideoResult;
                                targetItem.messageType = isVideoResult ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE;
                                targetItem.durationStr = isVideoResult ? getVideoDurationFromUri(editedUri, path) : null;
                                showPendingAttachmentBar(currentPendingAttachment);
                            } else {
                                String dispName = isVideoResult ? "Видео" : "Фотография";
                                ChatMessage.MessageType msgType = isVideoResult ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE;
                                String durStr = isVideoResult ? getVideoDurationFromUri(editedUri, path) : null;
                                PendingAttachmentItem item = new PendingAttachmentItem(
                                        editedUri, path, dispName, getFileSizeFromUri(editedUri),
                                        isVideoResult, false, msgType, null, durStr
                                );
                                currentPendingAttachment.items.add(item);
                                showPendingAttachmentBar(currentPendingAttachment);
                            }
                        } else {
                            PendingAttachment pending = new PendingAttachment();
                            String dispName = isVideoResult ? "Видео" : "Фотография";
                            ChatMessage.MessageType msgType = isVideoResult ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE;
                            String durStr = isVideoResult ? getVideoDurationFromUri(editedUri, path) : null;
                            PendingAttachmentItem item = new PendingAttachmentItem(
                                    editedUri, path, dispName, getFileSizeFromUri(editedUri),
                                    isVideoResult, false, msgType, null, durStr
                            );
                            pending.items.add(item);
                            currentPendingAttachment = pending;
                            showPendingAttachmentBar(pending);
                        }
                        if (attachmentDialog != null && attachmentDialog.isShowing()) {
                            closeAttachmentPanel();
                        }
                    }
                }
                editingPendingIndex = -1;
                editingOriginalUriStr = null;
            });

    private void refreshCachedChatPreferences(SharedPreferences sp) {
        if (sp == null) return;
        String openMode = sp.getString("settings_partner_info_open_mode", "drag");
        cachedPartnerInfoOpenMode = openMode != null ? openMode : "drag";
        cachedPartnerInfoEnabled = "swipe".equals(cachedPartnerInfoOpenMode) || sp.getBoolean("settings_partner_info_enabled", true);
        String headerStyle = sp.getString("settings_chat_header_style", "block");
        cachedHeaderStyle = headerStyle != null ? headerStyle : "block";
    }

    private final SharedPreferences.OnSharedPreferenceChangeListener profileChangeListener = (sharedPreferences, key) -> {
        try {
            if (key != null && (key.equals("settings_partner_info_open_mode")
                    || key.equals("settings_partner_info_enabled")
                    || key.equals("settings_chat_header_style"))) {
                refreshCachedChatPreferences(sharedPreferences);
            }
            String currentUser = sharedPreferences.getString("current_user", "");
            if (key != null && (key.equals("my_name") || key.equals("my_avatar") || key.equals("my_profile_cover") || key.equals("my_local_name") || key.equals("my_local_avatar") || key.equals("current_user_name") || key.equals(currentUser + "_name") || key.equals(currentUser + "_avatar") || key.equals(currentUser + "_cover"))) {
                reloadLocalProfileFromSettings();
                if (isConnectionActive()) {
                    long now = System.currentTimeMillis();
                    String myPresence = isActivityForeground ? "ONLINE" : ("OFFLINE:" + now);
                    String handshake = AccountManager.buildHandshakePayload(
                            getApplicationContext(),
                            "HANDSHAKE:",
                            myPresence,
                            localUsername,
                            false,
                            isCleanChatStart()
                    );
                    sendPacket(TYPE_TEXT, handshake.getBytes(StandardCharsets.UTF_8));
                    sendLocalAvatar(true);
                    sendLocalCover(true);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        try {
            super.onCreate(savedInstanceState);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                setShowWhenLocked(false);
                setTurnScreenOn(false);
            }

            WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
            // Deprecated below 30
            getWindow().setStatusBarColor(Color.TRANSPARENT);
            getWindow().setNavigationBarColor(Color.TRANSPARENT);

            boolean isDarkTheme = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            if (controller != null) {
                controller.setAppearanceLightStatusBars(!isDarkTheme);
                controller.setAppearanceLightNavigationBars(!isDarkTheme);
            }


            Configuration cfg = getResources().getConfiguration();
            boolean isMultiPaneSupported = cfg.smallestScreenWidthDp >= 600 && cfg.screenWidthDp >= 600;
            boolean alreadyRedirected = getIntent().getBooleanExtra("EXTRA_EMBEDDING_REDIRECTED", false);
            if (isMultiPaneSupported && !alreadyRedirected) {
                boolean isEmbedded = false;
                try {
                    isEmbedded = androidx.window.embedding.ActivityEmbeddingController.getInstance(this).isActivityEmbedded(this);
                } catch (Exception ignored) {}

                if (!isEmbedded) {
                    Intent chatListIntent = new Intent(this, ChatListActivity.class);
                    chatListIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(chatListIntent);

                    Intent selfIntent = new Intent(getIntent());
                    selfIntent.putExtra("EXTRA_EMBEDDING_REDIRECTED", true);
                    startActivity(selfIntent);
                    finish();
                    return;
                }
            }

            setContentView(R.layout.activity_chat_person_content);
            PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this);
            SplitDividerManager.attach(this, false);

        try {
        } catch (Exception ignored) {}

        chatBackCallback = new OnBackPressedCallback(false) {
            private final FastOutSlowInInterpolator backInterpolator = new FastOutSlowInInterpolator();

            @Override
            public void handleOnBackStarted(@NonNull BackEventCompat backEvent) {
                if (videoMessageRecorder != null && videoMessageRecorder.isRecordingOrPreviewing()) {
                    predictiveBackTarget = 0;
                } else if (emojiPanelHelper != null && emojiPanelHelper.isPanelOpen()) {
                    predictiveBackTarget = 1;
                    emojiPanelHelper.handleOnBackStarted();
                } else if (isInChatSearchVisible()) {
                    predictiveBackTarget = 2;
                    View searchBar = findViewById(R.id.layoutInChatSearchBar);
                    if (searchBar != null) searchBar.animate().cancel();
                } else if (isMultiSelectionActive) {
                    predictiveBackTarget = 4;
                    if (layoutHeaderSelection != null) layoutHeaderSelection.animate().cancel();
                    View backIsland = findViewById(R.id.layoutHeaderBackIsland);
                    if (backIsland != null) backIsland.animate().cancel();
                } else if (isAttachmentPanelOpen) {
                    predictiveBackTarget = 0;
                } else if (isEditMode) {
                    predictiveBackTarget = 3;
                    if (layoutEditBar != null) layoutEditBar.animate().cancel();
                } else {
                    predictiveBackTarget = 0;
                }
            }

            @Override
            public void handleOnBackProgressed(@NonNull BackEventCompat backEvent) {
                float progress = Math.max(0f, Math.min(1f, backEvent.getProgress()));
                if (predictiveBackTarget == 1) {
                    if (emojiPanelHelper != null && emojiPanelHelper.isPanelOpen()) {
                        emojiPanelHelper.handleOnBackProgressed(progress);
                    }
                    return;
                }
                if (PrimeTransitions.areAnimationsDisabled(ChatPersonActivity.this)) return;
                float density = getResources().getDisplayMetrics().density;
                float eased = backInterpolator.getInterpolation(progress);

                if (predictiveBackTarget == 2) {
                    View searchBar = findViewById(R.id.layoutInChatSearchBar);
                    if (searchBar != null && searchBar.getVisibility() == View.VISIBLE) {
                        searchBar.setTranslationY(-14f * density * eased);
                        searchBar.setAlpha(1f - 0.55f * eased);
                    }
                } else if (predictiveBackTarget == 3) {
                    if (layoutEditBar != null && layoutEditBar.getVisibility() == View.VISIBLE) {
                        layoutEditBar.setTranslationY(18f * density * eased);
                        layoutEditBar.setAlpha(1f - 0.55f * eased);
                    }
                } else if (predictiveBackTarget == 4) {
                    if (layoutHeaderSelection != null) {
                        layoutHeaderSelection.setAlpha(1f - 0.5f * eased);
                        layoutHeaderSelection.setTranslationY(6f * density * eased);
                    }
                    View backIsland = findViewById(R.id.layoutHeaderBackIsland);
                    if (backIsland != null) {
                        float fullOffset = -(backIsland.getWidth() > 0 ? (backIsland.getWidth() + 16f * density) : 64f * density);
                        backIsland.setVisibility(View.VISIBLE);
                        backIsland.setAlpha(0.5f * eased);
                        backIsland.setTranslationX(fullOffset * (1f - 0.5f * eased));
                    }
                }
            }

            @Override
            public void handleOnBackCancelled() {
                int target = predictiveBackTarget;
                predictiveBackTarget = 0;

                if (target == 1) {
                    if (emojiPanelHelper != null && emojiPanelHelper.isPanelOpen()) {
                        emojiPanelHelper.handleOnBackCancelled();
                    }
                    return;
                }
                if (target == 2) {
                    View searchBar = findViewById(R.id.layoutInChatSearchBar);
                    if (searchBar != null && searchBar.getVisibility() == View.VISIBLE) {
                        searchBar.animate()
                                .translationY(0f)
                                .alpha(1f)
                                .setDuration(170L)
                                .setInterpolator(backInterpolator)
                                .start();
                    }
                } else if (target == 3) {
                    if (layoutEditBar != null && layoutEditBar.getVisibility() == View.VISIBLE) {
                        layoutEditBar.animate()
                                .translationY(0f)
                                .alpha(1f)
                                .setDuration(170L)
                                .setInterpolator(backInterpolator)
                                .start();
                    }
                } else if (target == 4) {
                    if (layoutHeaderSelection != null) {
                        layoutHeaderSelection.animate()
                                .alpha(1f)
                                .translationY(0f)
                                .setDuration(170L)
                                .setInterpolator(backInterpolator)
                                .start();
                    }
                    View backIsland = findViewById(R.id.layoutHeaderBackIsland);
                    if (backIsland != null) {
                        float density = getResources().getDisplayMetrics().density;
                        float fullOffset = -(backIsland.getWidth() > 0 ? (backIsland.getWidth() + 16f * density) : 64f * density);
                        backIsland.animate()
                                .alpha(0f)
                                .translationX(fullOffset)
                                .setDuration(150L)
                                .setInterpolator(backInterpolator)
                                .withEndAction(() -> {
                                    if (isMultiSelectionActive) {
                                        backIsland.setVisibility(View.GONE);
                                        backIsland.setTranslationX(0f);
                                        backIsland.setAlpha(1f);
                                    }
                                })
                                .start();
                    }
                }
            }

            @Override
            public void handleOnBackPressed() {
                predictiveBackTarget = 0;
                if (videoMessageRecorder != null && videoMessageRecorder.isRecordingOrPreviewing()) {
                    videoMessageRecorder.cancelRecording();
                } else if (emojiPanelHelper != null && emojiPanelHelper.isBackInterceptable()) {
                    emojiPanelHelper.closePanel(false);
                } else if (isInChatSearchVisible()) {
                    hideInChatSearchBar();
                } else if (isMultiSelectionActive) {
                    exitMultiSelectionMode();
                } else if (isAttachmentPanelOpen) {
                    closeAttachmentPanel();
                } else if (isEditMode) {
                    exitEditMode();
                }
                updateBackCallbackState();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, chatBackCallback);
        
        UIExtensionsKt.setupEdgeToEdge(this, !isDarkTheme);
        setupChatBlurViews();
        setupMaterial3ExpressiveDesign();
        setupInChatSearchBar();

        View chatRoot = findViewById(R.id.chatRoot);
        if (chatRoot != null) {
            float initDensity = getResources().getDisplayMetrics().density;
            int initTop = getStatusBarHeight();
            View initHeader = findViewById(R.id.layoutHeader);
            if (initHeader != null && initHeader.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) initHeader.getLayoutParams();
                lp.topMargin = initTop + (int) (8 * initDensity);
                initHeader.setLayoutParams(lp);
            }
            View initPullIndicator = findViewById(R.id.layoutPullIndicator);
            if (initPullIndicator != null && initPullIndicator.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) initPullIndicator.getLayoutParams();
                lp.topMargin = initTop + (int) (64 * initDensity);
                initPullIndicator.setLayoutParams(lp);
            }

            ViewCompat.setOnApplyWindowInsetsListener(chatRoot, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                Insets cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout());
                Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
                float density = getResources().getDisplayMetrics().density;
                int statusBarTop = Math.max(systemBars.top > 0 ? systemBars.top : getStatusBarHeight(), cutout.top);

                hasAppliedWindowInsets = true;
                lastSystemBarsBottomInset = systemBars.bottom;
                lastImeBottomInset = ime.bottom;

                if (v.getPaddingLeft() != cutout.left || v.getPaddingRight() != cutout.right) {
                    v.setPadding(cutout.left, 0, cutout.right, 0);
                }
                applyAdaptiveTabletChatLayout(v);

                View layoutHeader = findViewById(R.id.layoutHeader);
                if (layoutHeader != null) {
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) layoutHeader.getLayoutParams();
                    int targetTop = statusBarTop + (int) (8 * density);
                    if (lp != null && lp.topMargin != targetTop) {
                        lp.topMargin = targetTop;
                        layoutHeader.setLayoutParams(lp);
                    }
                }

                View pullIndicator = findViewById(R.id.layoutPullIndicator);
                if (pullIndicator != null) {
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) pullIndicator.getLayoutParams();
                    int targetPullTop = statusBarTop + (int) (64 * density);
                    if (lp != null && lp.topMargin != targetPullTop) {
                        lp.topMargin = targetPullTop;
                        pullIndicator.setLayoutParams(lp);
                    }
                }

                int panelSpace = (emojiPanelHelper != null) ? emojiPanelHelper.getOccupyingHeightWithMargin() : 0;
                int targetBottom = Math.max(systemBars.bottom, ime.bottom - panelSpace);
                setBottomContainerMarginPx(targetBottom);

                if (emojiPanelHelper != null) {
                    emojiPanelHelper.onImeInsetsChanged(ime.bottom);
                }

                View floatingDateView = findViewById(R.id.blurFloatingDate);
                if (floatingDateView != null) {
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) floatingDateView.getLayoutParams();
                    int targetDateTop = (int) (8 * density);
                    if (lp != null && lp.topMargin != targetDateTop) {
                        lp.topMargin = targetDateTop;
                        floatingDateView.setLayoutParams(lp);
                    }
                }

                int postTotalBottom = targetBottom + panelSpace;
                boolean deferPaddingForImeOpen = imeAnimPrepared && postTotalBottom > imeStartTotalBottom;

                if (!deferPaddingForImeOpen && !isEmojiPanelAnimating) {
                    updateMessageListPadding();
                    if (imeAnimPrepared && postTotalBottom < imeStartTotalBottom && imeWasNearBottom
                            && rvMessages != null && chatAdapter != null && chatAdapter.getItemCount() > 0) {
                        rvMessages.scrollToPosition(chatAdapter.getItemCount() - 1);
                    }
                }

                if (deferPaddingForImeOpen) {
                    v.post(() -> {
                        if (imeAnimPrepared && !isImeAnimating) {
                            imeAnimPrepared = false;
                            updateMessageListPadding();
                        }
                    });
                } else if (!imeAnimPrepared && !isImeAnimating && ime.bottom > 0
                        && emojiPanelHelper != null && emojiPanelHelper.isHandoffToKeyboardPending()) {
                    emojiPanelHelper.completeHandoffToKeyboard(ime.bottom);
                }

                return insets;
            });

            ViewCompat.setWindowInsetsAnimationCallback(chatRoot,
                    new WindowInsetsAnimationCompat.Callback(WindowInsetsAnimationCompat.Callback.DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
                        @Override
                        public void onPrepare(@NonNull WindowInsetsAnimationCompat animation) {
                            if ((animation.getTypeMask() & WindowInsetsCompat.Type.ime()) == 0) {
                                return;
                            }
                            cancelPanelClosePreDraw();
                            if (handoffDropAnimator != null) {
                                handoffDropAnimator.cancel();
                                handoffDropAnimator = null;
                            }
                            isEmojiPanelAnimating = false;
                            imeAnimPrepared = true;
                            int panelSpace = (emojiPanelHelper != null) ? emojiPanelHelper.getOccupyingHeightWithMargin() : 0;
                            View bc = findViewById(R.id.bottomContainer);
                            int visualOffset = (bc != null) ? Math.round(bc.getTranslationY()) : 0;
                            imeStartTotalBottom = (getBottomContainerMarginPx() + panelSpace) - visualOffset;

                            imeWasNearBottom = isMessageListNearBottom();
                            imeWasStrictBottom = isMessageListStrictBottom();
                            int[] anchor = captureRvAnchorSnapshot();
                            imeAnchorPos = anchor[0];
                            imeAnchorDecoratedTop = anchor[1];
                        }

                        @NonNull
                        @Override
                        public WindowInsetsAnimationCompat.BoundsCompat onStart(
                                @NonNull WindowInsetsAnimationCompat animation,
                                @NonNull WindowInsetsAnimationCompat.BoundsCompat bounds) {
                            if ((animation.getTypeMask() & WindowInsetsCompat.Type.ime()) == 0) {
                                return bounds;
                            }
                            imeAnimPrepared = false;
                            activeImeAnimation = animation;
                            int panelSpace = (emojiPanelHelper != null) ? emojiPanelHelper.getOccupyingHeightWithMargin() : 0;
                            imeEndTotalBottom = getBottomContainerMarginPx() + panelSpace;
                            imeTotalDelta = imeEndTotalBottom - imeStartTotalBottom;

                            if (imeTotalDelta == 0) {
                                isImeAnimating = false;
                                return bounds;
                            }

                            isImeAnimating = true;
                            if (imeTotalDelta > 0) {
                                setBottomViewsTranslationY((float) imeTotalDelta);
                                if (rvMessages != null) {
                                    rvMessages.setTranslationY(0f);
                                }
                            } else {
                                setBottomViewsTranslationY((float) imeTotalDelta);
                                imeRvCloseShift = computePostCloseRvShift(
                                        imeAnchorPos,
                                        imeAnchorDecoratedTop,
                                        imeWasNearBottom,
                                        -imeTotalDelta
                                );
                                if (rvMessages != null) {
                                    rvMessages.setTranslationY((float) -imeRvCloseShift);
                                }
                            }
                            return bounds;
                        }

                        @NonNull
                        @Override
                        public WindowInsetsCompat onProgress(
                                @NonNull WindowInsetsCompat insets,
                                @NonNull List<WindowInsetsAnimationCompat> runningAnimations) {
                            boolean hasIme = false;
                            for (WindowInsetsAnimationCompat anim : runningAnimations) {
                                if ((anim.getTypeMask() & WindowInsetsCompat.Type.ime()) != 0) {
                                    hasIme = true;
                                    break;
                                }
                            }
                            if (!hasIme || !isImeAnimating || imeTotalDelta == 0) {
                                return insets;
                            }

                            Insets sb = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
                            int sbBottom = sb.bottom > 0 ? sb.bottom : lastSystemBarsBottomInset;
                            int panelSpace = (emojiPanelHelper != null) ? emojiPanelHelper.getOccupyingHeightWithMargin() : 0;
                            int currentBottomMargin = Math.max(sbBottom, ime.bottom - panelSpace);
                            int currentTotalBottom = currentBottomMargin + panelSpace;

                            float containerTy = (float) (imeEndTotalBottom - currentTotalBottom);
                            setBottomViewsTranslationY(containerTy);

                            if (rvMessages != null) {
                                if (imeTotalDelta > 0) {
                                    float shiftedUp = Math.max(0f, (float) (currentTotalBottom - imeStartTotalBottom));
                                    rvMessages.setTranslationY(-shiftedUp);
                                } else {
                                    float progress = Math.max(0f, Math.min(1f,
                                            (float) (currentTotalBottom - imeStartTotalBottom) / (float) imeTotalDelta));
                                    rvMessages.setTranslationY((float) -imeRvCloseShift * (1f - progress));
                                }
                            }
                            return insets;
                        }

                        @Override
                        public void onEnd(@NonNull WindowInsetsAnimationCompat animation) {
                            if ((animation.getTypeMask() & WindowInsetsCompat.Type.ime()) == 0) {
                                return;
                            }
                            if (activeImeAnimation != null && activeImeAnimation != animation) {
                                return;
                            }
                            activeImeAnimation = null;
                            imeAnimPrepared = false;

                            if (isImeAnimating && imeTotalDelta != 0) {
                                isImeAnimating = false;
                                setBottomViewsTranslationY(0f);

                                if (imeTotalDelta > 0) {
                                    int[] endAnchor = captureRvAnchorSnapshot();
                                    if (rvMessages != null) {
                                        rvMessages.setTranslationY(0f);
                                    }
                                    if (!isEmojiPanelAnimating) {
                                        updateMessageListPadding();
                                        restoreRvAnchorAfterOpening(imeWasStrictBottom, endAnchor[0], endAnchor[1]);
                                    }
                                } else {
                                    if (rvMessages != null) {
                                        rvMessages.setTranslationY(0f);
                                    }
                                    if (!isEmojiPanelAnimating) {
                                        updateMessageListPadding();
                                    }
                                }
                            } else {
                                isImeAnimating = false;
                            }

                            if (emojiPanelHelper != null && emojiPanelHelper.isHandoffToKeyboardPending()) {
                                emojiPanelHelper.completeHandoffToKeyboard(lastImeBottomInset);
                            }
                        }
                    });
            ViewCompat.requestApplyInsets(chatRoot);
        }

        tvChatName = findViewById(R.id.tvChatName);
        tvChatStatus = findViewById(R.id.tvChatStatus);

        layoutHeaderNormal = findViewById(R.id.layoutHeaderNormal);
        layoutHeaderSelection = findViewById(R.id.layoutHeaderSelection);
        btnCancelSelection = findViewById(R.id.btnCancelSelection);
        tvSelectionCounter = findViewById(R.id.tvSelectionCounter);
        btnMultiReply = findViewById(R.id.btnMultiReply);
        btnMultiSave = findViewById(R.id.btnMultiSave);
        btnMultiShare = findViewById(R.id.btnMultiShare);
        btnMultiForward = findViewById(R.id.btnMultiForward);
        btnMultiCopy = findViewById(R.id.btnMultiCopy);
        btnMultiDelete = findViewById(R.id.btnMultiDelete);

        refreshCachedChatPreferences(getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE));

        if (btnCancelSelection != null) {
            btnCancelSelection.setOnClickListener(v -> exitMultiSelectionMode());
        }
        if (btnMultiReply != null) {
            btnMultiReply.setOnClickListener(v -> performMultiReply());
        }
        if (btnMultiSave != null) {
            btnMultiSave.setOnClickListener(v -> performMultiSave());
        }
        if (btnMultiShare != null) {
            btnMultiShare.setOnClickListener(v -> performMultiShare());
        }
        if (btnMultiCopy != null) {
            btnMultiCopy.setOnClickListener(v -> performMultiCopy());
        }
        if (btnMultiForward != null) {
            btnMultiForward.setOnClickListener(v -> performMultiForward());
        }
        if (btnMultiDelete != null) {
            btnMultiDelete.setOnClickListener(v -> performMultiDelete());
        }
        
        layoutMusicIsland = findViewById(R.id.layoutMusicIsland);
        layoutVersionInfo = findViewById(R.id.layoutVersionInfo);
        tvVersionInfoText = findViewById(R.id.tvVersionInfoText);
        btnVersionInfoClose = findViewById(R.id.btnVersionInfoClose);
        layoutMusicSection = findViewById(R.id.layoutMusicSection);

        tvMusicIslandTitle = findViewById(R.id.tvMusicIslandTitle);
        tvMusicIslandTime = findViewById(R.id.tvMusicIslandTime);
        pbMusicIslandProgress = findViewById(R.id.pbMusicIslandProgress);
        btnMusicIslandPlayPause = findViewById(R.id.btnMusicIslandPlayPause);
        btnMusicIslandClose = findViewById(R.id.btnMusicIslandClose);

        if (layoutMusicIsland != null) {
            layoutMusicIsland.setOnClickListener(v -> {
                if (layoutMusicSection != null && layoutMusicSection.getVisibility() == View.VISIBLE) {
                    com.messenger.prime.TrackItem currentTrack = PrimeMusicManager.INSTANCE.getCurrentTrack();
                    java.util.List<com.messenger.prime.TrackItem> playlist = PrimeMusicManager.INSTANCE.getCurrentPlaylist();
                    if (currentTrack != null) {
                        PrimeMusicPlayerDialog dialog = new PrimeMusicPlayerDialog(this);
                        dialog.show(null, playlist, PrimeMusicManager.INSTANCE.getActiveSourceChat());
                    }
                }
            });
        }

        ivHeaderVersionBadge = findViewById(R.id.ivHeaderVersionBadge);
        if (ivHeaderVersionBadge != null) {
            ivHeaderVersionBadge.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (ColorAccentManager.isTetoTheme(this) && (remoteVersionCode <= 0 || remoteVersionCode == getAppVersionCode(this))) {
                    TetoVoiceSynthesizer.playTetoSound(this);
                    PrimeNotification.show(this, "🥖 Касане Тето хранит атмосферу этого чата! (0401 UTAU)");
                    return;
                }
                int myVer = getAppVersionCode(this);
                if (remoteVersionCode > 0 && remoteVersionCode < myVer) {
                    PrimeNotification.show(this, "У собеседника устаревшая версия клиента. Попросите обновить приложение!");
                } else if (remoteVersionCode > myVer) {
                    PrimeNotification.show(this, "Пользователь использует более новую версию клиента");
                }
            });
        }

        if (btnVersionInfoClose != null) {
            btnVersionInfoClose.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                isVersionInfoDismissed = true;
                if (remoteVersionCode > 0) {
                    SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                    SharedPreferences.Editor ed = sp.edit();
                    if (targetUsername != null && !targetUsername.isEmpty()) {
                        ed.putBoolean("version_banner_dismissed_" + targetUsername + "_" + remoteVersionCode, true);
                    }
                    if (deviceAddress != null && !deviceAddress.isEmpty()) {
                        ed.putBoolean("version_banner_dismissed_" + deviceAddress + "_" + remoteVersionCode, true);
                    }
                    ed.apply();
                }
                if (layoutVersionInfo != null) layoutVersionInfo.setVisibility(View.GONE);
                updateIslandVisibility();
                updateHeaderVersionBadge();
            });
        }

        if (btnMusicIslandClose != null) {
            btnMusicIslandClose.setOnClickListener(v -> {
                PrimeMusicManager.INSTANCE.stopAndReleasePlayer(this);
                if (layoutMusicSection != null) layoutMusicSection.setVisibility(View.GONE);
                updateIslandVisibility();
            });
        }

        if (btnMusicIslandPlayPause != null) {
            btnMusicIslandPlayPause.setOnClickListener(v -> {
                PrimeMusicManager.INSTANCE.togglePlayPause(this);
            });
        }
        
        PrimeMusicManager.INSTANCE.addListener(this);
        updateMusicIslandUI(PrimeMusicManager.INSTANCE.getCurrentTrack());
        
        blurFloatingDate = findViewById(R.id.blurFloatingDate);
        tvFloatingDate = findViewById(R.id.tvFloatingDate);
        if (blurFloatingDate != null) {
            blurFloatingDate.bringToFront();
        }
        rvMessages = findViewById(R.id.rvMessages);
        
        rvMessages.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (!isImeAnimating && !isEmojiPanelAnimating && bottom < oldBottom
                    && chatAdapter != null && chatAdapter.getItemCount() > 0 && isMessageListNearBottom()) {
                final int lastIdx = chatAdapter.getItemCount() - 1;
                if (lastIdx >= 0 && rvMessages != null) {
                    rvMessages.post(() -> {
                        if (!isImeAnimating && !isEmojiPanelAnimating && chatAdapter != null && lastIdx < chatAdapter.getItemCount()) {
                            rvMessages.scrollToPosition(lastIdx);
                        }
                    });
                }
            }
        });

        View bottomContainerView = findViewById(R.id.bottomContainer);
        if (bottomContainerView != null) {
            bottomContainerView.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if ((bottom - top) != (oldBottom - oldTop) && !isImeAnimating && !isEmojiPanelAnimating) {
                    updateMessageListPadding();
                }
            });
        }

        rvMessages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                if (chatAdapter == null) return;
                LinearLayoutManager lm = (LinearLayoutManager) recyclerView.getLayoutManager();
                if (lm == null) return;

                int firstVisible = lm.findFirstVisibleItemPosition();
                int lastVisible = lm.findLastVisibleItemPosition();
                int startIdx = Math.max(0, firstVisible);
                for (int i = startIdx; i <= lastVisible && i < chatAdapter.getItemCount(); i++) {
                    ChatMessage msg = chatAdapter.getMessageAt(i);
                    if (msg != null && msg.isFirstUnread()) {
                        msg.setFirstUnread(false);
                        final int itemIdx = i;
                        recyclerView.post(() -> {
                            if (chatAdapter != null && itemIdx >= 0 && itemIdx < chatAdapter.getItemCount()) {
                                chatAdapter.notifyItemChanged(itemIdx);
                            }
                        });

                        if (msg.getMessageId() != null) {
                            sendPacket(TYPE_READ_RECEIPT, msg.getMessageId().getBytes(StandardCharsets.UTF_8));
                        }
                    }
                }
            }
        });

        etMessage = findViewById(R.id.etMessage);
        String draftText = ChatHistoryManager.getDraft(this, targetUsername);
        if (draftText != null && !draftText.isEmpty() && etMessage != null) {
            etMessage.setText(draftText);
            etMessage.setSelection(draftText.length());
        }
        btnSend = findViewById(R.id.btnSend);
        btnFormat = findViewById(R.id.btnFormat);
        if (btnFormat != null) {
            btnFormat.setVisibility(View.GONE);
            btnFormat.setAlpha(0f);
            btnFormat.setScaleX(0.8f);
            btnFormat.setScaleY(0.8f);
            btnFormat.setRotation(0f);
            btnFormat.setOnClickListener(v -> {
                if (!isConnectionActive()) {
                    PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                    return;
                }
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                openRichEditor(etMessage != null ? etMessage.getText().toString() : "");
            });
            btnFormat.setOnLongClickListener(v -> {
                if (isNotesChat()) {
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    openAttachmentPanelForMode(3);
                    return true;
                }
                return false;
            });
        }
        btnVoiceVideoNote = findViewById(R.id.btnVoiceVideoNote);

        SharedPreferences spMediaRecord = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        isVideoNoteMode = spMediaRecord.getBoolean("chat_media_record_mode_is_video", false);

        View layoutVoiceRecordBar = findViewById(R.id.layoutVoiceRecordBar);
        TextView tvVoiceRecordTimer = findViewById(R.id.tvVoiceRecordTimer);
        VoiceMessageItemView voiceRecordWaveform = findViewById(R.id.voiceRecordWaveform);
        ImageButton btnVoiceRecordCancel = findViewById(R.id.btnVoiceRecordCancel);
        ImageButton btnVoiceRecordSend = findViewById(R.id.btnVoiceRecordSend);
        View btnAttach = findViewById(R.id.btnAttach);

        if (btnVoiceVideoNote != null && layoutVoiceRecordBar != null) {
            btnVoiceVideoNote.setImageResource(isVideoNoteMode ? R.drawable.ic_camera : ColorAccentManager.getMicIconRes(this));

            final PrimeVoiceRecorderController voiceController = new PrimeVoiceRecorderController(
                this,
                this,
                layoutVoiceRecordBar,
                etMessage,
                tvVoiceRecordTimer,
                voiceRecordWaveform,
                btnVoiceRecordCancel,
                btnVoiceRecordSend,
                btnAttach,
                new PrimeVoiceRecorderController.VoiceRecordListener() {
                    @Override
                    public void onVoiceRecorded(@NonNull File file, @NonNull List<Integer> amplitudes) {
                        sendVoiceMessage(file.getAbsolutePath(), amplitudes);
                    }

                    @Override
                    public void onRecordingStateChanged(boolean isRecording) {
                        if (videoNoteIslandManager != null) {
                            videoNoteIslandManager.setRecordingActive(isRecording);
                        }
                        if (isRecording) {
                            closeAttachmentPanel();
                            sendActivityState("RECORDING_VOICE");
                        } else {
                            sendActivityState("IDLE");
                        }
                    }
                }
            );

            PrimeMediaPlaybackService.observePlaybackState(this, (msgId, state) -> {
                runOnUiThread(() -> {
                    if (chatAdapter != null) {
                        chatAdapter.updateVoicePlaybackState(msgId, state);
                    }
                    if (videoNoteIslandManager != null) {
                        boolean isVideoPlaying = chatAdapter != null && chatAdapter.getCurrentlyPlayingPosition() != -1;
                        if (!isVideoPlaying) {
                            if (state instanceof PrimeMediaPlaybackService.PlaybackState.Playing) {
                                PrimeMediaPlaybackService.PlaybackState.Playing playing = (PrimeMediaPlaybackService.PlaybackState.Playing) state;
                                int durMs = (int) playing.getDurationMs();
                                int curMs = (int) (playing.getProgress() * durMs);
                                videoNoteIslandManager.showIsland("Голосовое сообщение", durMs);
                                videoNoteIslandManager.updatePlayPauseIcon(true);
                                videoNoteIslandManager.updateProgressUI(curMs, durMs);
                            } else if (state instanceof PrimeMediaPlaybackService.PlaybackState.Paused) {
                                PrimeMediaPlaybackService.PlaybackState.Paused paused = (PrimeMediaPlaybackService.PlaybackState.Paused) state;
                                int durMs = (int) paused.getDurationMs();
                                int curMs = (int) (paused.getProgress() * durMs);
                                videoNoteIslandManager.showIsland("Голосовое сообщение", durMs);
                                videoNoteIslandManager.updatePlayPauseIcon(false);
                                videoNoteIslandManager.updateProgressUI(curMs, durMs);
                            } else if (state instanceof PrimeMediaPlaybackService.PlaybackState.Idle) {
                                videoNoteIslandManager.hideIsland();
                            }
                        }
                    }
                });
            });

            final Handler recordHandler = new Handler(Looper.getMainLooper());
            final float touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
            final float[] startX = new float[1];
            final float[] startY = new float[1];
            final long[] downTime = new long[1];
            final boolean[] isLongPressTriggered = new boolean[1];
            final boolean[] isVoiceLocked = new boolean[1];

            final Runnable longPressRunnable = new Runnable() {
                @Override
                public void run() {
                    if (!isConnectionActive()) {
                        PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                        return;
                    }
                    isLongPressTriggered[0] = true;
                    btnVoiceVideoNote.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    Log.d("VoiceDebug", "Long press triggered. isVideoNoteMode: " + isVideoNoteMode);
                    closeAttachmentPanel();

                    if (isVideoNoteMode) {
                        if (videoMessageRecorder != null) {
                            videoMessageRecorder.startVideoRecordingIfPermitted();
                        }
                    } else {
                        voiceController.startRecordingProcess();
                    }
                }
            };

            btnVoiceVideoNote.setOnTouchListener((v, event) -> {
                v.getParent().requestDisallowInterceptTouchEvent(true);

                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        Log.d("VoiceDebug", "ACTION_DOWN on btnVoiceVideoNote");
                        startX[0] = event.getRawX();
                        startY[0] = event.getRawY();
                        downTime[0] = System.currentTimeMillis();
                        isLongPressTriggered[0] = false;
                        isVoiceLocked[0] = false;

                        if (!isConnectionActive()) {
                            PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                            return false;
                        }

                        PrimePredictiveBack.setGestureLocked(true);
                        recordHandler.postDelayed(longPressRunnable, 180);
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - startX[0];
                        float dy = event.getRawY() - startY[0];
                        float dist = (float) Math.hypot(dx, dy);

                        if (!isLongPressTriggered[0]) {
                            if (dist > touchSlop) {
                                recordHandler.removeCallbacks(longPressRunnable);
                            }
                        } else {
                            if (isVideoNoteMode) {
                                if (videoMessageRecorder != null) {
                                    videoMessageRecorder.handleVideoMove(startX[0], startY[0], event.getRawX(), event.getRawY());
                                }
                            } else {
                                if (dy < -180f) {
                                    isVoiceLocked[0] = true;
                                    Log.d("VoiceDebug", "Voice recording locked (Hands-free)");
                                }
                                if (dx < -200f) {
                                    voiceController.cancelRecording();
                                }
                            }
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                        Log.d("VoiceDebug", "ACTION_UP on btnVoiceVideoNote");
                        recordHandler.removeCallbacks(longPressRunnable);

                        long duration = System.currentTimeMillis() - downTime[0];
                        float releaseDist = (float) Math.hypot(event.getRawX() - startX[0], event.getRawY() - startY[0]);

                        if (!isLongPressTriggered[0]) {
                            if (duration < 250 && releaseDist <= touchSlop) {
                                Log.d("VoiceDebug", "Short tap detected -> toggling mode");
                                btnVoiceVideoNote.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                                
                                btnVoiceVideoNote.setScaleX(0.8f);
                                btnVoiceVideoNote.setScaleY(0.8f);
                                btnVoiceVideoNote.animate().scaleX(1.0f).scaleY(1.0f).setDuration(150).start();

                                toggleVoiceVideoNoteMode();
                            }
                            PrimePredictiveBack.setGestureLocked(false);
                        } else {
                            if (isVideoNoteMode) {
                                if (videoMessageRecorder != null) {
                                    videoMessageRecorder.handleVideoUp();
                                }
                                PrimePredictiveBack.setGestureLocked(false);
                            } else {
                                if (!isVoiceLocked[0]) {
                                    voiceController.stopAndSendRecording();
                                    PrimePredictiveBack.setGestureLocked(false);
                                } else {
                                    Log.d("VoiceDebug", "ACTION_UP ignored: hands-free mode active");
                                }
                            }
                        }
                        isLongPressTriggered[0] = false;
                        return true;

                    case MotionEvent.ACTION_CANCEL:
                        Log.d("VoiceDebug", "ACTION_CANCEL on btnVoiceVideoNote");
                        recordHandler.removeCallbacks(longPressRunnable);
                        PrimePredictiveBack.setGestureLocked(false);
                        if (isLongPressTriggered[0]) {
                            if (isVideoNoteMode) {
                                if (videoMessageRecorder != null) {
                                    videoMessageRecorder.cancelRecording();
                                }
                            } else {
                                voiceController.cancelRecording();
                            }
                        }
                        isLongPressTriggered[0] = false;
                        return true;

                    default:
                        return false;
                }
            });
        }
        try {
            initVideoMessageRecorder();
        } catch (Throwable t) {
            Log.e(TAG, "Failed to initialize video message recorder", t);
        }
        updateActionButtonsVisibility(false);
        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageView ivChatAvatar = findViewById(R.id.ivChatAvatar);
        View layoutHeader = findViewById(R.id.layoutHeader);
        View layoutHeaderNormal = findViewById(R.id.layoutHeaderNormal);
        
        View.OnClickListener openPartnerInfoListener = v -> {
            if (isNotesChat()) {
                showNotesMenu(v);
            } else {
                openPersonInformationActivity();
            }
        };
        View.OnLongClickListener searchDialogListener = v -> {
            showSearchDialog();
            return true;
        };

        if (ivChatAvatar != null) {
            ViewCompat.setTransitionName(ivChatAvatar, "transition_avatar");
            ivChatAvatar.setOnClickListener(v -> showAvatarMenu(ivChatAvatar));
            ivChatAvatar.setOnLongClickListener(v -> { showAvatarMenu(ivChatAvatar); return true; });
        }
        if (tvChatName != null) {
            ViewCompat.setTransitionName(tvChatName, "transition_name");
            tvChatName.setOnClickListener(openPartnerInfoListener);
            tvChatName.setOnLongClickListener(searchDialogListener);
        }
        if (tvChatStatus != null) {
            tvChatStatus.setOnClickListener(openPartnerInfoListener);
            tvChatStatus.setOnLongClickListener(searchDialogListener);
        }
        if (layoutHeaderNormal != null) {
            layoutHeaderNormal.setOnClickListener(openPartnerInfoListener);
            layoutHeaderNormal.setOnLongClickListener(searchDialogListener);
        }
        if (layoutHeader != null) {
            layoutHeader.setOnClickListener(openPartnerInfoListener);
            layoutHeader.setOnLongClickListener(searchDialogListener);
        }
        
        layoutInput = findViewById(R.id.layoutInput);
        btnAttach = findViewById(R.id.btnAttach);
        if (btnAttach != null) {
            if (btnAttach instanceof ImageButton) {
                ((ImageButton) btnAttach).setImageResource(ColorAccentManager.getAttachIconRes(this));
            }
            btnAttach.setEnabled(true);
            btnAttach.setClickable(true);
            boolean activeOnStart = isConnectionActive();
            btnAttach.setAlpha(activeOnStart ? 1.0f : 0.4f);
            btnAttach.setOnLongClickListener(v -> {
                if (ColorAccentManager.isTetoTheme(ChatPersonActivity.this)) {
                    TetoVoiceSynthesizer.playTetoSound(ChatPersonActivity.this);
                    PrimeNotification.show(ChatPersonActivity.this, "🥖 Французский багет Касане Тето! (UTAU 0401)");
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    return true;
                }
                return false;
            });
            btnAttach.setOnClickListener(v -> {
                if (!isConnectionActive()) {
                    PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                    v.setAlpha(0.4f);
                    closeAttachmentPanel();
                    return;
                }
                hideSoftKeyboard();
                toggleAttachmentPanel();
            });
        }

        ImageButton btnEmojiToggle = findViewById(R.id.btnEmojiToggle);
        View blurEmojiPanel = findViewById(R.id.blurEmojiPanel);
        ComposeView composeEmojiPanel = findViewById(R.id.composeEmojiPanel);
        if (btnEmojiToggle != null && composeEmojiPanel != null && etMessage != null) {
            emojiPanelHelper = new com.messenger.prime.emoji.PrimeEmojiPanelHelper(
                    this,
                    blurEmojiPanel != null ? blurEmojiPanel : composeEmojiPanel,
                    composeEmojiPanel,
                    btnEmojiToggle,
                    etMessage,
                    (stickerPath, packId, packName) -> {
                        sendSticker(stickerPath, packId, packName);
                        updateBackCallbackState();
                        return kotlin.Unit.INSTANCE;
                    },
                    packId -> {
                        pendingStickerPackId = packId;
                        pickMultipleStickersLauncher.launch(
                                new PickVisualMediaRequest.Builder()
                                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageAndVideo.INSTANCE)
                                        .build()
                        );
                        return kotlin.Unit.INSTANCE;
                    },
                    gifItem -> {
                        sendGifFromUrl(gifItem);
                        return kotlin.Unit.INSTANCE;
                    },
                    () -> {
                        if (!isConnectionActive()) {
                            PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                            return kotlin.Unit.INSTANCE;
                        }
                        hideSoftKeyboard();
                        if (emojiPanelHelper != null && emojiPanelHelper.isPanelOpen()) {
                            emojiPanelHelper.closePanel(false);
                        }
                        pickSystemFileLauncher.launch("image/gif");
                        return kotlin.Unit.INSTANCE;
                    }
            );
            emojiPanelHelper.setAnimationHost(new com.messenger.prime.emoji.PrimeEmojiPanelHelper.PanelAnimationHost() {
                @Override
                public boolean isAnimationsDisabled() {
                    return PrimeTransitions.areAnimationsDisabled(ChatPersonActivity.this);
                }

                @Override
                public int getSystemBarsBottomInset() {
                    return lastSystemBarsBottomInset;
                }

                @Override
                public int getBottomMarginPx() {
                    return getBottomContainerMarginPx();
                }

                @Override
                public void setBottomMarginPx(int marginPx) {
                    setBottomContainerMarginPx(marginPx);
                }

                @Override
                public void onPanelOpenAnimationStart(int deltaPx) {
                    cancelPanelClosePreDraw();
                    if (handoffDropAnimator != null) {
                        handoffDropAnimator.cancel();
                        handoffDropAnimator = null;
                    }
                    isEmojiPanelAnimating = true;
                    panelWasNearBottom = isMessageListNearBottom();
                    panelWasStrictBottom = isMessageListStrictBottom();
                    int[] anchor = captureRvAnchorSnapshot();
                    panelAnchorPos = anchor[0];
                    panelAnchorDecoratedTop = anchor[1];
                }

                @Override
                public void onPanelOpenAnimationProgress(int deltaPx, float progress) {
                    float containerTy = (float) deltaPx * (1f - progress);
                    setBottomViewsTranslationY(containerTy);
                    if (rvMessages != null) {
                        rvMessages.setTranslationY((float) -deltaPx * progress);
                    }
                }

                @Override
                public void onPanelOpenAnimationEnd() {
                    cancelPanelClosePreDraw();
                    isEmojiPanelAnimating = false;
                    setBottomViewsTranslationY(0f);
                    int[] endAnchor = captureRvAnchorSnapshot();
                    if (rvMessages != null) {
                        rvMessages.setTranslationY(0f);
                    }
                    updateMessageListPadding();
                    restoreRvAnchorAfterOpening(panelWasStrictBottom, endAnchor[0], endAnchor[1]);
                }

                @Override
                public void onPanelCloseAnimationStart(int panelSpacePx) {
                    cancelPanelClosePreDraw();
                    if (handoffDropAnimator != null) {
                        handoffDropAnimator.cancel();
                        handoffDropAnimator = null;
                    }
                    isEmojiPanelAnimating = true;
                    latestPanelCloseProgress = 0f;
                    panelWasNearBottom = isMessageListNearBottom();
                    panelWasStrictBottom = isMessageListStrictBottom();
                    int[] anchor = captureRvAnchorSnapshot();
                    panelAnchorPos = anchor[0];
                    panelAnchorDecoratedTop = anchor[1];
                    panelRvCloseShift = -1;

                    updateMessageListPadding();
                    if (panelWasNearBottom && rvMessages != null && chatAdapter != null && chatAdapter.getItemCount() > 0) {
                        rvMessages.scrollToPosition(chatAdapter.getItemCount() - 1);
                    }
                    if (rvMessages != null) {
                        panelClosePreDrawListener = androidx.core.view.OneShotPreDrawListener.add(rvMessages, () -> {
                            panelClosePreDrawListener = null;
                            if (!isEmojiPanelAnimating) return;
                            if (panelRvCloseShift < 0) {
                                panelRvCloseShift = computePostCloseRvShift(
                                        panelAnchorPos,
                                        panelAnchorDecoratedTop,
                                        panelWasNearBottom,
                                        panelSpacePx
                                );
                            }
                            rvMessages.setTranslationY((float) -panelRvCloseShift * (1f - latestPanelCloseProgress));
                        });
                    }
                }

                @Override
                public void onPanelCloseAnimationProgress(int panelSpacePx, float progress) {
                    latestPanelCloseProgress = progress;
                    setBottomViewsTranslationY((float) panelSpacePx * progress);
                    if (rvMessages != null && panelRvCloseShift >= 0) {
                        rvMessages.setTranslationY((float) -panelRvCloseShift * (1f - progress));
                    }
                }

                @Override
                public void onPanelCloseAnimationEnd() {
                    cancelPanelClosePreDraw();
                    isEmojiPanelAnimating = false;
                    panelRvCloseShift = 0;
                    latestPanelCloseProgress = 0f;
                    setBottomViewsTranslationY(0f);
                    if (rvMessages != null) {
                        rvMessages.setTranslationY(0f);
                    }
                    updateMessageListPadding();
                }

                @Override
                public void onPanelCloseAnimationCancelled() {
                    cancelPanelClosePreDraw();
                    isEmojiPanelAnimating = false;
                    panelRvCloseShift = 0;
                    latestPanelCloseProgress = 0f;
                    setBottomViewsTranslationY(0f);
                    if (rvMessages != null) {
                        rvMessages.setTranslationY(0f);
                    }
                    updateMessageListPadding();
                    restoreRvAnchorAfterOpening(panelWasStrictBottom, panelAnchorPos, panelAnchorDecoratedTop);
                }

                @Override
                public void onPanelResized(int newPanelHeightPx, boolean isFinished) {
                    boolean nearBottom = isMessageListNearBottom();
                    int oldPad = rvMessages != null ? rvMessages.getPaddingBottom() : 0;
                    updateMessageListPadding();
                    int newPad = rvMessages != null ? rvMessages.getPaddingBottom() : 0;
                    int dPad = newPad - oldPad;
                    if (dPad != 0 && nearBottom && rvMessages != null && chatAdapter != null && chatAdapter.getItemCount() > 0) {
                        rvMessages.scrollToPosition(chatAdapter.getItemCount() - 1);
                    }
                }

                @Override
                public void onHandoffToKeyboardCompleted(int currentImeBottom, int removedPanelSpacePx) {
                    int sbBottom = lastSystemBarsBottomInset;
                    int preBottom = Math.max(sbBottom, currentImeBottom - removedPanelSpacePx) + removedPanelSpacePx;
                    int postBottom = Math.max(sbBottom, currentImeBottom);
                    int dropDelta = preBottom - postBottom;

                    if (dropDelta > 2 && !PrimeTransitions.areAnimationsDisabled(ChatPersonActivity.this)) {
                        cancelPanelClosePreDraw();
                        if (handoffDropAnimator != null) {
                            handoffDropAnimator.cancel();
                            handoffDropAnimator = null;
                        }
                        final boolean nearBottom = isMessageListNearBottom();
                        final int[] preAnchor = captureRvAnchorSnapshot();
                        isEmojiPanelAnimating = true;
                        setBottomContainerMarginPx(postBottom);
                        updateMessageListPadding();
                        if (nearBottom && rvMessages != null && chatAdapter != null && chatAdapter.getItemCount() > 0) {
                            rvMessages.scrollToPosition(chatAdapter.getItemCount() - 1);
                        }
                        final View bottomContainer = findViewById(R.id.bottomContainer);
                        Runnable startAnim = () -> {
                            panelClosePreDrawListener = null;
                            if (!isEmojiPanelAnimating) return;
                            final int rvShift = computePostCloseRvShift(preAnchor[0], preAnchor[1], nearBottom, dropDelta);
                            setBottomViewsTranslationY((float) -dropDelta);
                            if (rvMessages != null) {
                                rvMessages.setTranslationY((float) -rvShift);
                            }
                            ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
                            va.setDuration(150);
                            va.setInterpolator(new FastOutSlowInInterpolator());
                            va.addUpdateListener(anim -> {
                                float p = anim.getAnimatedFraction();
                                setBottomViewsTranslationY((float) -dropDelta * (1f - p));
                                if (rvMessages != null) {
                                    rvMessages.setTranslationY((float) -rvShift * (1f - p));
                                }
                            });
                            va.addListener(new AnimatorListenerAdapter() {
                                @Override
                                public void onAnimationEnd(Animator animation) {
                                    isEmojiPanelAnimating = false;
                                    handoffDropAnimator = null;
                                    setBottomViewsTranslationY(0f);
                                    if (rvMessages != null) {
                                        rvMessages.setTranslationY(0f);
                                    }
                                    updateMessageListPadding();
                                }
                            });
                            handoffDropAnimator = va;
                            va.start();
                        };
                        if (bottomContainer != null) {
                            panelClosePreDrawListener = androidx.core.view.OneShotPreDrawListener.add(bottomContainer, startAnim);
                        } else {
                            startAnim.run();
                        }
                    } else {
                        boolean nearBottom = isMessageListNearBottom();
                        setBottomContainerMarginPx(postBottom);
                        updateMessageListPadding();
                        if (nearBottom && rvMessages != null && chatAdapter != null && chatAdapter.getItemCount() > 0) {
                            rvMessages.scrollToPosition(chatAdapter.getItemCount() - 1);
                        }
                    }
                }
            });
            emojiPanelHelper.setOnPanelStateChanged(isOpen -> {
                updateBackCallbackState();
                return kotlin.Unit.INSTANCE;
            });
            emojiPanelHelper.setConnectionAvailable(isConnectionActive());
        }

        btnCancelEdit = findViewById(R.id.btnCancelEdit);
        btnCloseEditBar = findViewById(R.id.btnCloseEditBar);
        layoutEditBar = findViewById(R.id.layoutEditBar);
        layoutActionIsland = findViewById(R.id.layoutActionIsland);
        layoutReplyBar = findViewById(R.id.layoutReplyBar);
        ivReplyBarThumb = findViewById(R.id.ivReplyBarThumb);
        tvReplyBarTitle = findViewById(R.id.tvReplyBarTitle);
        tvReplyBarText = findViewById(R.id.tvReplyBarText);
        btnCloseReplyBar = findViewById(R.id.btnCloseReplyBar);

        layoutPendingAttachment = findViewById(R.id.layoutPendingAttachment);
        btnPendingMediaMode = findViewById(R.id.btnPendingMediaMode);
        ivPendingMediaModeIcon = findViewById(R.id.ivPendingMediaModeIcon);
        tvPendingMediaModeLabel = findViewById(R.id.tvPendingMediaModeLabel);
        rvPendingCards = findViewById(R.id.rvPendingCards);
        btnCancelPending = findViewById(R.id.btnCancelPending);

        if (btnPendingMediaMode != null) {
            btnPendingMediaMode.setOnClickListener(v -> {
                if (currentPendingAttachment == null || currentPendingAttachment.items == null) return;
                int count = currentPendingAttachment.items.size();
                if (count < 2 || !areAllMediaPendingItems(currentPendingAttachment.items)) return;
                showMediaSendModePopup(
                        btnPendingMediaMode,
                        count,
                        currentPendingAttachment.getEffectiveMediaStyle(),
                        chosenStyle -> {
                            currentPendingAttachment.multiMediaStyle = chosenStyle;
                            updatePendingMediaModeButton(currentPendingAttachment);
                        },
                        false
                );
            });
        }

        if (rvPendingCards != null) {
            rvPendingCards.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
            RecyclerView.ItemAnimator pendingAnimator = rvPendingCards.getItemAnimator();
            if (pendingAnimator instanceof SimpleItemAnimator) {
                ((SimpleItemAnimator) pendingAnimator).setSupportsChangeAnimations(false);
            }
            pendingCardsAdapter = new PendingCardsAdapter();
            rvPendingCards.setAdapter(pendingCardsAdapter);
        }

        if (btnCancelPending != null) {
            btnCancelPending.setOnClickListener(v -> clearPendingAttachment());
        }

        layoutSendingProgress = findViewById(R.id.layoutSendingProgress);
        pbSendingProgress = findViewById(R.id.pbSendingProgress);
        pbSendingProgressTrack = findViewById(R.id.pbSendingProgressTrack);
        tvSendingProgressTitle = findViewById(R.id.tvSendingProgressTitle);
        tvSendingProgressPercent = findViewById(R.id.tvSendingProgressPercent);
        btnCancelSendingProgress = findViewById(R.id.btnCancelSendingProgress);
        if (btnCancelSendingProgress != null) {
            btnCancelSendingProgress.setOnClickListener(v -> cancelCurrentFileSending());
        }
        fabScrollToBottom = findViewById(R.id.fabScrollToBottom);

        if (fabScrollToBottom != null) {
            fabScrollToBottom.setOnClickListener(v -> {
                if (rvMessages != null && chatAdapter != null && chatAdapter.getItemCount() > 0) {
                    rvMessages.smoothScrollToPosition(chatAdapter.getItemCount() - 1);
                }
            });
        }

        getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                .registerOnSharedPreferenceChangeListener(profileChangeListener);

        if (btnCancelEdit != null) {
            btnCancelEdit.setOnClickListener(v -> exitEditMode());
        }
        if (btnCloseEditBar != null) {
            btnCloseEditBar.setOnClickListener(v -> exitEditMode());
        }
        if (btnCloseReplyBar != null) {
            btnCloseReplyBar.setOnClickListener(v -> cancelReplyMode());
        }
        if (layoutReplyBar != null) {
            layoutReplyBar.setOnClickListener(v -> {
                if (replyingToMessage != null && replyingToMessage.getMessageId() != null) {
                    jumpToTargetMessage(replyingToMessage.getMessageId(), replyingToText, replyingToAttachmentIndex);
                }
            });
        }
        if (layoutEditBar != null) {
            layoutEditBar.setOnClickListener(v -> {
                if (editingMessageId != null) {
                    jumpToTargetMessage(editingMessageId, null);
                }
            });
        }

        setupSwipeToDismiss(layoutReplyBar, this::cancelReplyMode);
        setupSwipeToDismiss(layoutEditBar, this::exitEditMode);

        ImageButton btnCloseEmbeddedChat = findViewById(R.id.btnCloseEmbeddedChat);
        boolean isEmbeddedChat = false;
        try {
            isEmbeddedChat = androidx.window.embedding.ActivityEmbeddingController.getInstance(this).isActivityEmbedded(this);
        } catch (Exception ignored) {}

        View.OnClickListener backClickListener = v -> {
            if (chatBackCallback != null && chatBackCallback.isEnabled()) {
                getOnBackPressedDispatcher().onBackPressed();
            } else {
                PrimeTransitions.finishWithSwipeBack(this);
            }
        };
        if (isEmbeddedChat && btnCloseEmbeddedChat != null) {
            btnBack.setVisibility(View.GONE);
            btnCloseEmbeddedChat.setVisibility(View.VISIBLE);
            btnCloseEmbeddedChat.setOnClickListener(backClickListener);
        } else {
            btnBack.setVisibility(View.VISIBLE);
            if (btnCloseEmbeddedChat != null) btnCloseEmbeddedChat.setVisibility(View.GONE);
            btnBack.setOnClickListener(backClickListener);
        }
        if (ivChatAvatar != null) {
            ViewCompat.setTransitionName(ivChatAvatar, "transition_avatar");
            ivChatAvatar.setOnClickListener(v -> showAvatarMenu(ivChatAvatar));
            ivChatAvatar.setOnLongClickListener(v -> { showAvatarMenu(ivChatAvatar); return true; });
        }

        // Получение данных из Intent
        Intent intent = getIntent();
        targetUsername = intent.getStringExtra("EXTRA_CHAT_NAME");
        deviceAddress = intent.getStringExtra("EXTRA_DEVICE_ADDRESS");
        pendingTargetMessageId = intent.getStringExtra("EXTRA_TARGET_MESSAGE_ID");
        isOnlineExpected = intent.getBooleanExtra("EXTRA_IS_ONLINE", false);
        isCleanStartRequested = intent.getBooleanExtra("EXTRA_CLEAN_START", false);
        String avatarUri = intent.getStringExtra("EXTRA_AVATAR_URI");
        if (avatarUri != null && !avatarUri.isEmpty()) {
            remoteAvatarUri = avatarUri;
        }
        SharedPreferences sharedPreferences = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        String myName = sharedPreferences.getString("my_name", null);
        if (myName == null || myName.isEmpty()) myName = sharedPreferences.getString("my_local_name", null);
        if (myName == null || myName.isEmpty()) myName = sharedPreferences.getString("current_user_name", null);

        if (isNotesChat()) {
            targetUsername = "Заметки";
            deviceAddress = "notes_chat_item";
        } else {
            String resolvedName = AvatarManager.getContactDisplayName(this, deviceAddress, targetUsername, targetUsername);
            if (resolvedName != null && !resolvedName.isEmpty() && !isValidMacAddress(resolvedName) && !"Собеседник".equals(resolvedName)) {
                targetUsername = resolvedName;
            } else if (targetUsername == null || targetUsername.isEmpty() || targetUsername.equals("Собеседник")) {
                if (deviceAddress != null && !deviceAddress.isEmpty()) {
                    targetUsername = deviceAddress;
                }
            }
        }
        tvChatName.setText(formatDisplayName(targetUsername));
        PluginRuntime.dispatchChatOpen(
                this,
                deviceAddress != null ? deviceAddress : "",
                targetUsername != null ? targetUsername : ""
        );
        MaterialShapesWallpaperView initWallpaper = findViewById(R.id.vWallpaperBackground);
        if (initWallpaper != null) {
            initWallpaper.setContactKey(targetUsername);
            if (savedInstanceState != null) {
                initWallpaper.skipEntranceAnimation();
            }
        }
        setupPinnedMessageBar();

        boolean isCurrentlyConnected = isConnectionActive();
        if (isNotesChat()) {
            setupNotesUi();
            updateInputVisibility(true);
            stopAnimatingStatus();
        } else if (isCurrentlyConnected) {
            setupNotesUi();
            isRemoteUserOnline = true;
            updateInputVisibility(true);
            stopAnimatingStatus();
            setStatusWithAnimation("В сети", R.color.prime_success);
            checkAndUpdateVersionInfoIsland();
        } else {
            setupNotesUi();
            isRemoteUserOnline = false;
            startAnimatingStatus("Определение подключения...", R.color.prime_accent);
            updateInputVisibility(false);
        }

        if (!isNotesChat()) {
            saveLastMessageToChatList(null, null, false, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
        }

        try {
            IntentFilter syncFilter = new IntentFilter();
            syncFilter.addAction("com.messenger.prime.MSG_DELETED");
            syncFilter.addAction("com.messenger.prime.CHAT_HISTORY_UPDATED");
            ContextCompat.registerReceiver(this, historySyncReceiver, syncFilter, ContextCompat.RECEIVER_NOT_EXPORTED);
            isHistorySyncReceiverRegistered = true;
        } catch (Exception ignored) {}

        try {
            IntentFilter deleteFilter = new IntentFilter("com.messenger.prime.CHAT_DELETED");
            ContextCompat.registerReceiver(this, chatDeletedReceiver, deleteFilter, ContextCompat.RECEIVER_NOT_EXPORTED);
            isChatDeletedReceiverRegistered = true;
        } catch (Exception ignored) {}

        String currentUser = sharedPreferences.getString("current_user", "");
        String myDisplayName = sharedPreferences.getString("my_name", null);
        if (myDisplayName == null || myDisplayName.isEmpty()) {
            myDisplayName = sharedPreferences.getString("my_local_name", null);
        }
        if (myDisplayName == null || myDisplayName.isEmpty()) {
            myDisplayName = sharedPreferences.getString("current_user_name", null);
        }
        if (myDisplayName == null || myDisplayName.isEmpty()) {
            myDisplayName = sharedPreferences.getString(currentUser + "_name", currentUser);
        }
        localUsername = (myDisplayName != null && !myDisplayName.isEmpty()) ? myDisplayName : "Пользователь";

        String contactAvatar = AvatarManager.getContactAvatarUriOrFile(this, targetUsername, targetUsername, deviceAddress);
        if (contactAvatar == null || contactAvatar.isEmpty()) {
            contactAvatar = avatarUri;
        }
        updateAvatarUi(contactAvatar, targetUsername);

        // Настройка списка
        chatAdapter = new ChatAdapter();
        chatAdapter.setLocalUsername(localUsername);
        chatAdapter.setTargetUsername(targetUsername);
        chatAdapter.setSourceChatInfo(targetUsername, deviceAddress);
        chatAdapter.setOnStickerPackClickListener(this::showStickerPackBottomSheet);
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        layoutManager.setItemPrefetchEnabled(true);
        layoutManager.setInitialPrefetchItemCount(6);
        rvMessages.setLayoutManager(layoutManager);
        rvMessages.setAdapter(chatAdapter);

        try {
            initVideoNotePlaybackManagers();
        } catch (Throwable t) {
            Log.e(TAG, "Failed to initialize video note playback managers", t);
        }
        
        RecyclerView.ItemAnimator animator = rvMessages.getItemAnimator();
        if (animator instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) animator).setSupportsChangeAnimations(false);
        }
        if (animator != null) {
            animator.setAddDuration(150);
            animator.setRemoveDuration(150);
        }

        rvMessages.setHasFixedSize(true);
        rvMessages.setItemViewCacheSize(25);
        RecyclerView.RecycledViewPool chatViewPool = new RecyclerView.RecycledViewPool();
        chatViewPool.setMaxRecycledViews(0, 15);
        chatViewPool.setMaxRecycledViews(1, 30);
        chatViewPool.setMaxRecycledViews(2, 30);
        chatViewPool.setMaxRecycledViews(3, 15);
        rvMessages.setRecycledViewPool(chatViewPool);
        rvMessages.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            @Override
            public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    lastSwipedAttachmentIndex = -1;
                    lastSwipedAttachmentMsgId = null;
                    swipeReplyTriggered = false;
                    View child = rv.findChildViewUnder(e.getX(), e.getY());
                    if (child != null && chatAdapter != null) {
                        RecyclerView.ViewHolder vh = rv.getChildViewHolder(child);
                        int pos = vh.getBindingAdapterPosition();
                        ChatMessage msg = (pos != RecyclerView.NO_POSITION) ? chatAdapter.getMessageAt(pos) : null;
                        if (msg != null && msg.isMultiMedia() && msg.isGridMediaLayout()) {
                            lastSwipedAttachmentIndex = chatAdapter.resolveAttachmentIndexAtScreenPoint(vh, e.getRawX(), e.getRawY());
                            lastSwipedAttachmentMsgId = msg.getMessageId();
                        }
                    }
                }
                return false;
            }
        });

        ItemTouchHelper.SimpleCallback swipeToReplyCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            private boolean hapticTriggered = false;

            @Override
            public int getSwipeDirs(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
                if (!isConnectionActive()) {
                    return 0;
                }
                if ("swipe".equals(cachedPartnerInfoOpenMode)) {
                    return 0;
                }
                int pos = viewHolder.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && chatAdapter != null) {
                    ChatMessage msg = chatAdapter.getMessageAt(pos);
                    // Disable swipe-to-reply on collage messages so horizontal paging never conflicts or breaks
                    if (msg != null && msg.isMultiMedia() && !msg.isGridMediaLayout()) {
                        return 0;
                    }
                }
                return super.getSwipeDirs(recyclerView, viewHolder);
            }

            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                if (chatAdapter != null) {
                    chatAdapter.notifyItemChanged(viewHolder.getBindingAdapterPosition());
                }
            }

            @Override
            public float getSwipeThreshold(@NonNull RecyclerView.ViewHolder viewHolder) {
                return 0.99f;
            }

            @Override
            public float getSwipeEscapeVelocity(float defaultValue) {
                return defaultValue * 10f;
            }

            @Override
            public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView,
                                    @NonNull RecyclerView.ViewHolder viewHolder,
                                    float dX, float dY, int actionState, boolean isCurrentlyActive) {

                if (!isConnectionActive()) {
                    return;
                }

                float density = recyclerView.getContext().getResources().getDisplayMetrics().density;
                float threshold = -65f * density;
                float maxDrag = -120f * density;

                float clampedDx = Math.max(maxDrag, Math.min(0f, dX));

                View itemView = viewHolder.itemView;
                View bubble = itemView.findViewById(R.id.layoutIncomingBubble);
                if (bubble == null) bubble = itemView.findViewById(R.id.layoutOutgoingBubble);
                if (bubble == null) bubble = itemView;

                ChatAnimationHelper.drawSwipeToReplyIndicator(c, itemView, clampedDx, threshold, hapticTriggered);
                bubble.setTranslationX(clampedDx);

                if (isCurrentlyActive) {
                    swipeReplyTriggered = false;
                }

                if (clampedDx <= threshold && !hapticTriggered) {
                    hapticTriggered = true;
                    recyclerView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                } else if (clampedDx > threshold) {
                    hapticTriggered = false;
                }

                if (!isCurrentlyActive && clampedDx <= threshold && !swipeReplyTriggered) {
                    swipeReplyTriggered = true;
                    int pos = viewHolder.getBindingAdapterPosition();
                    if (pos != RecyclerView.NO_POSITION && chatAdapter != null) {
                        ChatMessage msg = chatAdapter.getMessageAt(pos);
                        if (msg != null) {
                            boolean matchesSwipedMsg = msg.getMessageId() != null && msg.getMessageId().equals(lastSwipedAttachmentMsgId);
                            if (matchesSwipedMsg && lastSwipedAttachmentIndex >= 0 && msg.isMultiMedia() && msg.isGridMediaLayout()) {
                                enterReplyModeForAttachment(msg, lastSwipedAttachmentIndex);
                            } else {
                                enterReplyMode(msg);
                            }
                        }
                    }
                    lastSwipedAttachmentIndex = -1;
                    lastSwipedAttachmentMsgId = null;
                }

                if (!isCurrentlyActive) {
                    if (PrimeTransitions.areAnimationsDisabled(ChatPersonActivity.this)) {
                        bubble.setTranslationX(0f);
                    } else {
                        bubble.animate()
                                .translationX(0f)
                                .setDuration(170)
                                .setInterpolator(new FastOutSlowInInterpolator())
                                .start();
                    }
                }
            }
        };

        new ItemTouchHelper(swipeToReplyCallback).attachToRecyclerView(rvMessages);
        setupPullToOpenPersonInfo();

        rvMessages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            private int lastFloatingDatePos = RecyclerView.NO_POSITION;

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                boolean scrolling = newState != RecyclerView.SCROLL_STATE_IDLE;
                if (newState == RecyclerView.SCROLL_STATE_SETTLING) {
                    setChatBlurAutoUpdate(false);
                    if (!isFinishing() && !isDestroyed()) {
                        try {
                            com.bumptech.glide.Glide.with(ChatPersonActivity.this).pauseRequests();
                        } catch (Throwable ignored) {}
                    }
                } else if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    setChatBlurAutoUpdate(true);
                    if (!isFinishing() && !isDestroyed()) {
                        try {
                            com.bumptech.glide.Glide.with(ChatPersonActivity.this).resumeRequests();
                        } catch (Throwable ignored) {}
                    }
                } else if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    if (!isFinishing() && !isDestroyed()) {
                        try {
                            com.bumptech.glide.Glide.with(ChatPersonActivity.this).resumeRequests();
                        } catch (Throwable ignored) {}
                    }
                }
                if (chatAdapter != null) {
                    chatAdapter.setScrolling(scrolling);
                    if (!scrolling) {
                        chatAdapter.resumeVisibleVideoPreviews(recyclerView);
                    }
                }
            }

            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                LinearLayoutManager lm = (LinearLayoutManager) recyclerView.getLayoutManager();
                if (lm != null) {
                    int totalCount = chatAdapter != null ? chatAdapter.getItemCount() : 0;
                    int lastVisible = lm.findLastVisibleItemPosition();
                    boolean isNearBottom = (totalCount - 1 - lastVisible) <= 3;

                    if (fabScrollToBottom != null) {
                        boolean shouldShowFab = !isNearBottom && totalCount > 5;
                        Object tag = fabScrollToBottom.getTag();
                        boolean currentlyTargetVisible = Boolean.TRUE.equals(tag);
                        if (shouldShowFab && (!currentlyTargetVisible || fabScrollToBottom.getVisibility() != View.VISIBLE)) {
                            fabScrollToBottom.setTag(Boolean.TRUE);
                            fabScrollToBottom.animate().cancel();
                            if (fabScrollToBottom.getVisibility() != View.VISIBLE) {
                                fabScrollToBottom.setAlpha(0f);
                                fabScrollToBottom.setScaleX(0.85f);
                                fabScrollToBottom.setScaleY(0.85f);
                                fabScrollToBottom.setVisibility(View.VISIBLE);
                            }
                            BlurViewKt.setBlurAutoUpdateSafe(fabScrollToBottom, true);
                            if (PrimeTransitions.areAnimationsDisabled(ChatPersonActivity.this)) {
                                fabScrollToBottom.setAlpha(1f);
                                fabScrollToBottom.setScaleX(1f);
                                fabScrollToBottom.setScaleY(1f);
                            } else {
                                fabScrollToBottom.animate()
                                        .alpha(1f)
                                        .scaleX(1f)
                                        .scaleY(1f)
                                        .setDuration(150)
                                        .setInterpolator(new FastOutSlowInInterpolator())
                                        .start();
                            }
                        } else if (!shouldShowFab && (currentlyTargetVisible || fabScrollToBottom.getVisibility() == View.VISIBLE)) {
                            fabScrollToBottom.setTag(Boolean.FALSE);
                            if (fabScrollToBottom.getVisibility() == View.VISIBLE) {
                                fabScrollToBottom.animate().cancel();
                                if (PrimeTransitions.areAnimationsDisabled(ChatPersonActivity.this)) {
                                    fabScrollToBottom.setVisibility(View.GONE);
                                    BlurViewKt.setBlurAutoUpdateSafe(fabScrollToBottom, false);
                                } else {
                                    fabScrollToBottom.animate()
                                            .alpha(0f)
                                            .scaleX(0.85f)
                                            .scaleY(0.85f)
                                            .setDuration(140)
                                            .setInterpolator(new AccelerateInterpolator())
                                            .withEndAction(() -> {
                                                if (Boolean.FALSE.equals(fabScrollToBottom.getTag())) {
                                                    fabScrollToBottom.setVisibility(View.GONE);
                                                    BlurViewKt.setBlurAutoUpdateSafe(fabScrollToBottom, false);
                                                }
                                            })
                                            .start();
                                }
                            }
                        }
                    }

                    if (tvFloatingDate != null && blurFloatingDate != null && chatAdapter != null) {
                        int firstPos = lm.findFirstVisibleItemPosition();
                        if (firstPos != RecyclerView.NO_POSITION && firstPos < chatAdapter.getItemCount()) {
                            if (firstPos != lastFloatingDatePos || tvFloatingDate.getText().length() == 0) {
                                lastFloatingDatePos = firstPos;
                                long ts = chatAdapter.getMessageTimestamp(firstPos);
                                if (ts > 0) {
                                    long dayKey = (ts + java.util.TimeZone.getDefault().getOffset(ts)) / 86_400_000L;
                                    if (dayKey != lastFloatingDateDayKey || tvFloatingDate.getText().length() == 0) {
                                        lastFloatingDateDayKey = dayKey;
                                        String dateStr = ChatAdapter.getDateHeaderString(ts);
                                        if (!dateStr.equals(tvFloatingDate.getText().toString())) {
                                            tvFloatingDate.setText(dateStr);
                                        }
                                    }
                                }
                            }
                            if (lastFloatingDateDayKey > 0) {
                                if (blurFloatingDate.getVisibility() != View.VISIBLE) {
                                    blurFloatingDate.animate().cancel();
                                    blurFloatingDate.setVisibility(View.VISIBLE);
                                    BlurViewKt.setBlurAutoUpdateSafe(blurFloatingDate, true);
                                    blurFloatingDate.bringToFront();
                                    if (PrimeTransitions.areAnimationsDisabled(ChatPersonActivity.this)) {
                                        blurFloatingDate.setAlpha(1f);
                                    } else {
                                        blurFloatingDate.setAlpha(0f);
                                        blurFloatingDate.animate().alpha(1f).setDuration(140).start();
                                    }
                                }
                                dateHideHandler.removeCallbacks(hideDateRunnable);
                                dateHideHandler.postDelayed(hideDateRunnable, 2000);
                            }
                        }
                    }
                }
            }
        });

        if (blurFloatingDate != null) {
            blurFloatingDate.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (rvMessages != null && chatAdapter != null) {
                    LinearLayoutManager lm = (LinearLayoutManager) rvMessages.getLayoutManager();
                    if (lm != null) {
                        int firstPos = lm.findFirstVisibleItemPosition();
                        if (firstPos == RecyclerView.NO_POSITION) {
                            firstPos = 0;
                        }
                        int targetPos = chatAdapter.findDateSectionStartPosition(firstPos);
                        if (targetPos >= 0 && targetPos < chatAdapter.getItemCount()) {
                            lm.scrollToPositionWithOffset(targetPos, (int) (8 * getResources().getDisplayMetrics().density));

                            long ts = chatAdapter.getMessageTimestamp(targetPos);
                            if (ts > 0 && tvFloatingDate != null) {
                                tvFloatingDate.setText(ChatAdapter.getDateHeaderString(ts));
                                if (blurFloatingDate.getVisibility() != View.VISIBLE) {
                                    blurFloatingDate.setVisibility(View.VISIBLE);
                                    blurFloatingDate.setAlpha(0f);
                                    BlurViewKt.setBlurAutoUpdateSafe(blurFloatingDate, true);
                                }
                                blurFloatingDate.bringToFront();
                                blurFloatingDate.animate().alpha(1f).setDuration(150).start();
                                dateHideHandler.removeCallbacks(hideDateRunnable);
                                dateHideHandler.postDelayed(hideDateRunnable, 2200);
                            }
                        }
                    }
                }
            });
        }

        // Загружаем сохраненную историю (из памяти мгновенно, иначе в фоне чтобы не задерживать открытие экрана)
        List<ChatMessage> cachedHistory = ChatHistoryManager.loadMessagesFromCacheOnly(this, targetUsername);
        if (cachedHistory != null) {
            applyInitialChatHistory(cachedHistory);
        } else {
            final String initialTarget = targetUsername;
            runOnIoThread(() -> {
                List<ChatMessage> loaded = ChatHistoryManager.loadMessages(ChatPersonActivity.this, initialTarget);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed() && Objects.equals(initialTarget, targetUsername)
                            && chatAdapter != null && chatAdapter.getItemCount() == 0) {
                        applyInitialChatHistory(loaded);
                    }
                });
            });
        }

        chatAdapter.setOnMessageActionListener(new ChatAdapter.OnMessageActionListener() {
            @Override
            public void onEditMessage(ChatMessage message, int position) {
                if (message == null) return;
                showEditMessageDialog(message, position);
            }

            @Override
            public void onDeleteMessage(ChatMessage message, int position) {
                if (message == null) return;
                
                if (!isConnectionActive()) {
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Действие недоступно без подключения", null);
                    return;
                }

                String textPreview = message.getText();
                if (textPreview != null && textPreview.length() > 30) {
                    textPreview = textPreview.substring(0, 30) + "...";
                }
                String dialogMsg = (textPreview != null && !textPreview.isEmpty())
                        ? "Удалить сообщение «" + textPreview + "»?"
                        : "Вы действительно хотите удалить это сообщение?";

                PrimeBlurDialog.showConfirmation(
                        ChatPersonActivity.this,
                        "Удалить сообщение?",
                        dialogMsg,
                        "Удалить",
                        "Отмена",
                        true,
                        () -> {
                            String msgId = message.getMessageId();
                            if (!isNotesChat()) {
                                sendPacket(TYPE_DELETE_MSG, msgId.getBytes(StandardCharsets.UTF_8));
                            }

                            Intent deleteMsgIntent = new Intent("com.messenger.prime.MSG_DELETED").setPackage(getPackageName());
                            deleteMsgIntent.putExtra("messageId", msgId);
                            if (targetUsername != null) deleteMsgIntent.putExtra("EXTRA_CHAT_NAME", targetUsername);
                            if (deviceAddress != null) deleteMsgIntent.putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress);
                            sendBroadcast(deleteMsgIntent);

                            removeNotesMessageFromMemoryById(msgId);
                            ChatHistoryManager.removePinnedMessage(ChatPersonActivity.this, targetUsername, deviceAddress, msgId);
                            setupPinnedMessageBar();

                            chatAdapter.deleteMessageByIdAnimated(rvMessages, msgId, () -> {
                                ChatHistoryManager.deleteSingleMessage(ChatPersonActivity.this, targetUsername, msgId);
                                ChatMessage newLast = getLastEffectiveChatMessage();
                                if (newLast != null) {
                                    String summary = isNotesChat()
                                            ? NotesHelper.formatNotePreview(newLast)
                                            : ChatMessage.getSummaryDescription(newLast);
                                    saveLastMessageToChatList(summary != null ? summary : "");
                                } else {
                                    saveLastMessageToChatList(""); // Clear last message
                                }
                                updateNotesEmptyState();
                            });

                            PrimeNotification.INSTANCE.show(ChatPersonActivity.this, isNotesChat() ? "Заметка удалена" : "Сообщение удалено", null);
                        }
                );
            }

            @Override
            public void onQuickReaction(ChatMessage message, String reaction, int position) {
                if (isNotesChat()) return;
                if (!isConnectionActive()) {
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Действие недоступно без подключения", null);
                    return;
                }
                applyAndSendReaction(message, reaction);
                if (reaction != null && rvMessages != null) {
                    RecyclerView.ViewHolder holder = rvMessages.findViewHolderForAdapterPosition(position);
                    if (holder != null && holder.itemView != null) {
                        View targetView = holder.itemView.findViewById(R.id.layoutIncomingBubble);
                        if (targetView == null) targetView = holder.itemView.findViewById(R.id.layoutOutgoingBubble);
                        if (targetView == null) targetView = holder.itemView;
                        ChatAnimationHelper.spawnReactionBurst(targetView, reaction);
                        ChatAnimationHelper.animateBubbleSpring(targetView);
                    }
                }
            }

            @Override
            public void onReplyMessage(ChatMessage message, int position) {
                if (!isConnectionActive()) {
                    return;
                }
                enterReplyMode(message);
            }

            @Override
            public void onReplyToAttachment(ChatMessage message, int attachmentIndex, int position) {
                if (!isConnectionActive()) {
                    return;
                }
                enterReplyModeForAttachment(message, attachmentIndex);
            }

            @Override
            public void onReplyToSelectedText(ChatMessage message, String selectedText, int position) {
                if (!isConnectionActive()) {
                    return;
                }
                enterReplyModeForSelectedText(message, selectedText);
            }

            @Override
            public void onForwardMessage(ChatMessage message, int position) {
                showForwardDialog(message);
            }

            @Override
            public void onPinMessage(ChatMessage message, int position) {
                if (message == null) return;
                String textPreview = message.getText();
                if (textPreview == null || textPreview.trim().isEmpty()) {
                    textPreview = (message.getImagePath() != null && !message.getImagePath().isEmpty()) ? "Медиафайл" : "Сообщение";
                }
                ChatHistoryManager.setPinnedBarHidden(ChatPersonActivity.this, targetUsername, deviceAddress, false);
                String pinPreview = isNotesChat() ? NotesHelper.formatChecklistSummary(textPreview) : textPreview;
                ChatHistoryManager.addPinnedMessage(ChatPersonActivity.this, targetUsername, deviceAddress, message.getMessageId(), pinPreview);
                setupPinnedMessageBar();
                if (isNotesChat() && activeNotesFilter == NotesHelper.NotesFilter.PINNED) {
                    applyNotesFilter();
                }
                PrimeNotification.INSTANCE.show(ChatPersonActivity.this, isNotesChat() ? "Заметка закреплена" : "Сообщение закреплено", null);
            }

            @Override
            public void onShowPinnedBar() {
                ChatHistoryManager.setPinnedBarHidden(ChatPersonActivity.this, targetUsername, deviceAddress, false);
                setupPinnedMessageBar();
                PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Закрепленные сообщения восстановлены", null);
            }

            @Override
            public void onUnpinMessage(ChatMessage message, int position) {
                if (message == null) return;
                String textPreview = message.getText();
                if (textPreview != null && textPreview.length() > 30) {
                    textPreview = textPreview.substring(0, 30) + "...";
                }
                String dialogMsg = (textPreview != null && !textPreview.isEmpty()) ?
                        "Открепить сообщение «" + textPreview + "» из верха чата?" : "Вы действительно хотите открепить это сообщение?";

                PrimeBlurDialog.showConfirmation(
                        ChatPersonActivity.this,
                        "Открепить сообщение?",
                        dialogMsg,
                        "Открепить",
                        "Отмена",
                        true,
                        () -> {
                            ChatHistoryManager.removePinnedMessage(ChatPersonActivity.this, targetUsername, deviceAddress, message.getMessageId());
                            setupPinnedMessageBar();
                            if (isNotesChat() && activeNotesFilter == NotesHelper.NotesFilter.PINNED) {
                                applyNotesFilter();
                            }
                            PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Сообщение откреплено", null);
                        }
                );
            }

            @Override
            public void onSelectMessage(ChatMessage message, int position) {
                enterMultiSelectionMode();
            }

            @Override
            public void onSelectionChanged(int selectedCount) {
                if (selectedCount == 0) {
                    exitMultiSelectionMode();
                } else {
                    if (!isMultiSelectionActive) {
                        enterMultiSelectionMode();
                    }
                    animateSelectionCounterUpdate(selectedCount);
                    checkAndUpdateMultiDeleteButton();
                }
            }

            @Override
            public boolean onStartMessageDragSelection(int position) {
                if (chatDragSelectHelper != null) {
                    chatDragSelectHelper.startDragSelection(position);
                    return true;
                }
                return false;
            }

            @Override
            public void onExpandReactions(ChatMessage message, View anchorView, int position) {
                if (isNotesChat()) return;
                if (chatAdapter != null) {
                    chatAdapter.showExpandedReactionsPopup(anchorView, message, position);
                }
            }

            @Override
            public void onCancelSending(ChatMessage message, int position) {
                cancelCurrentFileSending();
            }

            @Override
            public void onRetryMessage(ChatMessage message, int position) {
                if (message == null || message.getMessageId() == null) return;
                message.setMessageStatus(MessageStatus.SENDING);
                chatAdapter.updateMessageStatusById(message.getMessageId(), MessageStatus.SENDING);
                ChatHistoryManager.updateMessageStatus(ChatPersonActivity.this, targetUsername, message.getMessageId(), MessageStatus.SENDING);
                flushPendingMessages();
                if (!isConnectionActive()) {
                    startPrimeConnection();
                }
            }

            @Override
            public void onSaveAttachment(ChatMessage message, int attachmentIndex) {
                saveMediaAttachment(message, attachmentIndex);
            }

            @Override
            public void onShareAttachment(ChatMessage message, int attachmentIndex) {
                shareMediaAttachment(message, attachmentIndex);
            }

            @Override
            public void onJumpToMessage(String messageId) {
                onJumpToMessage(messageId, null, -1);
            }

            @Override
            public void onJumpToMessage(String messageId, String quotedText) {
                onJumpToMessage(messageId, quotedText, -1);
            }

            @Override
            public void onJumpToMessage(String messageId, String quotedText, int attachmentIndex) {
                jumpToTargetMessage(messageId, quotedText, attachmentIndex);
            }

            @Override
            public void onChecklistItemToggled(ChatMessage message, String updatedText, int position) {
                if (message == null || updatedText == null) return;
                String msgId = message.getMessageId();
                message.setText(updatedText);
                syncNotesMessageTextInMemory(msgId, updatedText);
                if (msgId != null) {
                    ChatHistoryManager.updateMessageText(ChatPersonActivity.this, targetUsername, msgId, updatedText);
                    ChatHistoryManager.updatePinnedMessageText(
                            ChatPersonActivity.this,
                            targetUsername,
                            deviceAddress,
                            msgId,
                            NotesHelper.formatChecklistSummary(updatedText)
                    );
                    setupPinnedMessageBar();
                }
                if (chatAdapter != null && position >= 0 && position < chatAdapter.getItemCount()) {
                    chatAdapter.notifyItemChanged(position);
                }
                ChatMessage lastMsg = getLastEffectiveChatMessage();
                if (lastMsg != null && Objects.equals(msgId, lastMsg.getMessageId())) {
                    saveLastMessageToChatList(NotesHelper.formatNotePreview(message), MessageStatus.NONE, false, "ONLINE");
                }
            }

            @Override
            public void onHashtagClicked(String tag) {
                if (tag == null || tag.trim().isEmpty()) return;
                showInChatSearchBar();
                EditText etSearch = findViewById(R.id.etInChatSearch);
                if (etSearch != null) {
                    etSearch.setText(tag.trim());
                    etSearch.setSelection(etSearch.getText().length());
                }
            }
        });

        // Handler для связи потоков с UI
        handler = new Handler(Looper.getMainLooper()) {
            @Override
            public void handleMessage(@NonNull Message msg) {
                switch (msg.what) {
                    case MESSAGE_READ:
                        byte[] readBuf = (byte[]) msg.obj;
                        String data = new String(readBuf, 0, msg.arg1, StandardCharsets.UTF_8);
                        ParsedMessagePayload parsed = ParsedMessagePayload.parse(data);

                        long timestamp = System.currentTimeMillis();
                        String time = TIME_FORMATTER.get().format(new Date(timestamp));
                        ChatMessage incomingMessage = new ChatMessage(parsed.realText, time, targetUsername, false, null, timestamp, null, parsed.msgId);
                        if (parsed.replyToId != null) {
                            incomingMessage.setReplyToMessageId(parsed.replyToId);
                            incomingMessage.setReplyToSender(parsed.replyToSender);
                            incomingMessage.setReplyToText(parsed.replyToText);
                            incomingMessage.setReplyToAttachmentIndex(parsed.replyToAttachmentIndex);
                        }
                        addMessageToUI(incomingMessage);
                        saveLastMessageToChatList(parsed.realText, MessageStatus.READ, false, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                        typingResetHandler.removeCallbacks(resetTypingRunnable);
                        resetTypingRunnable.run();
                        break;
                    case MESSAGE_READ_PHOTO:
                        byte[] fullPayload = (byte[]) msg.obj;
                        if (fullPayload != null && fullPayload.length > 0) {
                            runOnIoThread(() -> {
                                try {
                                    String metaCheck = new String(fullPayload, 0, Math.min(fullPayload.length, 300), StandardCharsets.UTF_8);
                                    if (metaCheck.contains(":::MULTI:")) {
                                        long photoTs = System.currentTimeMillis();
                                        String photoTime = TIME_FORMATTER.get().format(new Date(photoTs));
                                        ChatMessage multiMsg = parseMultiMediaPayload(ChatPersonActivity.this, fullPayload, targetUsername, photoTs, photoTime);
                                        if (multiMsg != null) {
                                            runOnUiThread(() -> {
                                                if (isFinishing() || isDestroyed()) return;
                                                if (multiMsg.isEdited()) {
                                                    applyIncomingEditedMessage(multiMsg);
                                                } else {
                                                    addMessageToUI(multiMsg);
                                                }
                                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                                resetTypingRunnable.run();
                                            });
                                            return;
                                        }
                                    }

                                    String photoMsgId = null;
                                    String captionText = null;
                                    byte[] photoBytes = fullPayload;

                                    int sepIdx = -1;
                                    for (int i = 0; i < Math.min(fullPayload.length, 120); i++) {
                                        if (fullPayload[i] == ':' && i + 2 < fullPayload.length && fullPayload[i+1] == ':' && fullPayload[i+2] == ':') {
                                            sepIdx = i;
                                            break;
                                        }
                                    }
                                    if (sepIdx != -1) {
                                        photoMsgId = new String(fullPayload, 0, sepIdx, StandardCharsets.UTF_8);
                                        photoBytes = new byte[fullPayload.length - (sepIdx + 3)];
                                        System.arraycopy(fullPayload, sepIdx + 3, photoBytes, 0, photoBytes.length);
                                    }

                                    boolean isEditedPhotoPacket = false;
                                    byte[] editTagBytes = "EDIT_MSG:::".getBytes(StandardCharsets.UTF_8);
                                    if (photoBytes.length >= editTagBytes.length) {
                                        boolean isEditPrefix = true;
                                        for (int i = 0; i < editTagBytes.length; i++) {
                                            if (photoBytes[i] != editTagBytes[i]) {
                                                isEditPrefix = false;
                                                break;
                                            }
                                        }
                                        if (isEditPrefix) {
                                            isEditedPhotoPacket = true;
                                            byte[] trimmedPhoto = new byte[photoBytes.length - editTagBytes.length];
                                            System.arraycopy(photoBytes, editTagBytes.length, trimmedPhoto, 0, trimmedPhoto.length);
                                            photoBytes = trimmedPhoto;
                                        }
                                    }

                                    if (photoBytes.length > 9) {
                                        byte[] magic = "|PRM|".getBytes(StandardCharsets.UTF_8);
                                        boolean hasMagic = true;
                                        for (int i = 0; i < 5; i++) {
                                            if (photoBytes[photoBytes.length - 5 + i] != magic[i]) {
                                                hasMagic = false;
                                                break;
                                            }
                                        }
                                        if (hasMagic) {
                                            int capLen = ((photoBytes[photoBytes.length - 9] & 0xFF) << 24) |
                                                         ((photoBytes[photoBytes.length - 8] & 0xFF) << 16) |
                                                         ((photoBytes[photoBytes.length - 7] & 0xFF) << 8) |
                                                         (photoBytes[photoBytes.length - 6] & 0xFF);
                                            if (capLen > 0 && capLen < photoBytes.length - 9) {
                                                captionText = new String(photoBytes, photoBytes.length - 9 - capLen, capLen, StandardCharsets.UTF_8);
                                                byte[] cleanPhoto = new byte[photoBytes.length - 9 - capLen];
                                                System.arraycopy(photoBytes, 0, cleanPhoto, 0, cleanPhoto.length);
                                                photoBytes = cleanPhoto;
                                            }
                                        }
                                    }

                                    String ext = detectImageExtension(photoBytes);
                                    boolean isReceivedGif = ".gif".equals(ext);
                                    boolean isStickerCaption = captionText != null && captionText.startsWith("STICKER:");

                                    String savedPhotoPath = null;
                                    if (photoBytes.length > 0) {
                                        String filePrefix = isStickerCaption ? "rec_sticker_" : "rec_photo_";
                                        File photoFile = ChatHistoryManager.saveBytesToAtomicFile(ChatPersonActivity.this, filePrefix + (photoMsgId != null ? photoMsgId : System.currentTimeMillis()) + ext, photoBytes);
                                        if (photoFile != null) {
                                            savedPhotoPath = photoFile.getAbsolutePath();
                                        }
                                    }

                                    Bitmap photoBitmap = isReceivedGif ? null : decodeSampledBitmapFromByteArray(photoBytes, 512, 512);
                                    long photoTs = System.currentTimeMillis();
                                    String photoTime = TIME_FORMATTER.get().format(new Date(photoTs));
                                    ChatMessage photoMsg = new ChatMessage(captionText, photoTime, targetUsername, false, photoBitmap, photoTs, savedPhotoPath, photoMsgId);
                                    photoMsg.setEdited(isEditedPhotoPacket);
                                    if (captionText != null && captionText.startsWith("STICKER:")) {
                                        photoMsg.setMessageType(ChatMessage.MessageType.STICKER);
                                        String[] parts = captionText.split(":", 3);
                                        if (parts.length > 1) photoMsg.setStickerPackId(parts[1]);
                                        if (parts.length > 2) photoMsg.setStickerPackName(parts[2]);
                                    } else {
                                        photoMsg.setMessageType(ChatMessage.MessageType.IMAGE);
                                    }
                                    photoMsg.refreshSmartMessageType();

                                    runOnUiThread(() -> {
                                        if (isFinishing() || isDestroyed()) return;
                                        if (photoMsg.isEdited()) {
                                            applyIncomingEditedMessage(photoMsg);
                                        } else {
                                            addMessageToUI(photoMsg);
                                        }
                                        typingResetHandler.removeCallbacks(resetTypingRunnable);
                                        resetTypingRunnable.run();
                                    });
                                } catch (Throwable e) {
                                    Log.e(TAG, "Error processing received photo message", e);
                                }
                            });
                        }
                        break;
                    case MESSAGE_READ_FILE:
                        byte[] fileBuf = (byte[]) msg.obj;
                        if (fileBuf != null && fileBuf.length > 0) {
                            runOnIoThread(() -> {
                                try {
                                    ChatMessage fileMsg = parseFileMessageBytes(fileBuf, targetUsername);
                                    if (fileMsg != null) {
                                        runOnUiThread(() -> {
                                            if (isFinishing() || isDestroyed()) return;
                                            if (fileMsg.isEdited()) {
                                                applyIncomingEditedMessage(fileMsg);
                                            } else {
                                                addMessageToUI(fileMsg);
                                            }
                                            typingResetHandler.removeCallbacks(resetTypingRunnable);
                                            resetTypingRunnable.run();
                                        });
                                    }
                                } catch (Throwable e) {
                                    Log.e(TAG, "Error processing received file message", e);
                                }
                            });
                        }
                        break;
                    case MESSAGE_SEND_PROGRESS:
                        int sendProg = msg.arg1;
                        String targetMsgId = (msg.obj instanceof String) ? (String) msg.obj : currentSendingMessageId;
                        if (chatAdapter != null && targetMsgId != null) {
                            chatAdapter.updateMessageSendingProgress(targetMsgId, sendProg);
                            showSendingProgressUi(sendProg);
                            if (sendProg >= 100 || sendProg < 0) {
                                String msgIdFinished = targetMsgId;
                                if (sendProg >= 100) {
                                    chatAdapter.updateMessageStatusById(msgIdFinished, MessageStatus.SENT);
                                    ChatHistoryManager.updateMessageStatus(ChatPersonActivity.this, targetUsername, msgIdFinished, MessageStatus.SENT);
                                }
                                if (Objects.equals(currentSendingMessageId, msgIdFinished)) {
                                    currentSendingMessageId = null;
                                }
                                hideSendingProgressUi();
                                saveActivityStateToChatList(targetUsername, "IDLE");
                                sendActivityState("IDLE");
                                ChatMessage sentMsg = chatAdapter.findMessageById(msgIdFinished);
                                String summaryStr = "Медиафайл";
                                if (sentMsg != null) {
                                    summaryStr = ChatMessage.getSummaryDescription(sentMsg);
                                }
                                saveLastMessageToChatList(summaryStr, MessageStatus.SENT, false, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                            }
                        }
                        break;
                    case MESSAGE_SEND_CANCELLED:
                        cancelCurrentFileSending();
                        break;
                    case MESSAGE_WRITE:
                        break;
                    case MESSAGE_TOAST:
                        String toastStr = msg.getData().getString("toast");
                        if (toastStr != null) {
                            PrimeNotification.INSTANCE.show(ChatPersonActivity.this, toastStr, null);
                        }
                        break;
                    case HANDSHAKE_SUCCESS:
                        connectTimeoutHandler.removeCallbacks(connectTimeoutRunnable);
                        setOnlineStatusIndicator(true);
                        if (isRemoteUserOnline) {
                            setStatusWithAnimation("В сети", R.color.prime_success);
                            saveLastSeenTimestamp();
                        } else {
                            updateOfflineLastSeenStatus();
                        }
                        checkAndUpdateVersionInfoIsland();
                        if (!"IDLE".equals(myLocalActivityState)) {
                            sendActivityState(myLocalActivityState);
                        }
                        updateInputVisibility(true);
                        sendLocalAvatar();
                        sendLocalCover();
                        flushPendingMessages();
                        sendReadReceiptsForUnreadMessages();
                        syncDeletionsWithPeer();
                        break;
                    case MESSAGE_TYPING:
                        String stateStr = (msg.obj instanceof String) ? (String) msg.obj : null;
                        if (!isConnectionActive()) {
                            stopAnimatingStatus();
                            updateOfflineLastSeenStatus();
                            setOnlineStatusIndicator(false);
                            break;
                        }
                        if (stateStr != null && stateStr.startsWith("STATE:")) {
                            String action = stateStr.substring(6);
                            currentActivityState = action;

                            if ("SELECTING_MEDIA".equalsIgnoreCase(action) || "SELECTING_FILE".equalsIgnoreCase(action)) {
                                startAnimatingStatus("Выбирает файл или медиа", R.color.prime_success);
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                typingResetHandler.postDelayed(resetTypingRunnable, 6000);
                                saveActivityStateToChatList(targetUsername, action);
                            } else if ("SENDING_PHOTO".equalsIgnoreCase(action) || "SENDING_VIDEO".equalsIgnoreCase(action) || "SENDING_MEDIA".equalsIgnoreCase(action)) {
                                startAnimatingStatus("Отправка медиа", R.color.prime_success);
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                typingResetHandler.postDelayed(resetTypingRunnable, 10000);
                                saveActivityStateToChatList(targetUsername, "SENDING_MEDIA");
                            } else if ("SENDING_FILE".equalsIgnoreCase(action)) {
                                startAnimatingStatus("Отправка файла", R.color.prime_success);
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                typingResetHandler.postDelayed(resetTypingRunnable, 10000);
                                saveActivityStateToChatList(targetUsername, "SENDING_FILE");
                            } else if ("RECORDING_VIDEO_NOTE".equalsIgnoreCase(action)) {
                                startAnimatingStatus("Записывает видеокружок...", R.color.prime_brand);
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                typingResetHandler.postDelayed(resetTypingRunnable, 10000);
                                saveActivityStateToChatList(targetUsername, "RECORDING_VIDEO_NOTE");
                            } else if ("SENDING_VIDEO_NOTE".equalsIgnoreCase(action)) {
                                startAnimatingStatus("Отправка видеокружка...", R.color.prime_brand);
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                typingResetHandler.postDelayed(resetTypingRunnable, 10000);
                                saveActivityStateToChatList(targetUsername, "SENDING_VIDEO_NOTE");
                            } else if ("RECORDING_VOICE".equalsIgnoreCase(action) || "RECORDING_AUDIO".equalsIgnoreCase(action)) {
                                startAnimatingStatus("Записывает голосовое...", R.color.prime_brand);
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                typingResetHandler.postDelayed(resetTypingRunnable, 10000);
                                saveActivityStateToChatList(targetUsername, "RECORDING_VOICE");
                            } else if ("VIEWING_PHOTO".equalsIgnoreCase(action)) {
                                stopAnimatingStatus();
                                setStatusWithAnimation("Смотрит фото", R.color.prime_brand);
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                typingResetHandler.postDelayed(resetTypingRunnable, 6000);
                                saveActivityStateToChatList(targetUsername, action);
                            } else if ("VIEWING_VIDEO".equalsIgnoreCase(action)) {
                                stopAnimatingStatus();
                                setStatusWithAnimation("Смотрит видео", R.color.prime_brand);
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                typingResetHandler.postDelayed(resetTypingRunnable, 6000);
                                saveActivityStateToChatList(targetUsername, action);
                            } else if ("VIEWING_FILE".equalsIgnoreCase(action)) {
                                stopAnimatingStatus();
                                setStatusWithAnimation("Смотрит файл", R.color.prime_brand);
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                typingResetHandler.postDelayed(resetTypingRunnable, 6000);
                                saveActivityStateToChatList(targetUsername, action);
                            } else if ("READING_MODE".equalsIgnoreCase(action)) {
                                stopAnimatingStatus();
                                setStatusWithAnimation("В режиме чтения", R.color.prime_brand);
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                typingResetHandler.postDelayed(resetTypingRunnable, 6000);
                                saveActivityStateToChatList(targetUsername, action);
                            } else if ("LISTENING_MUSIC".equalsIgnoreCase(action) || "LISTENING_AUDIO".equalsIgnoreCase(action) || action.toUpperCase(java.util.Locale.US).startsWith("LISTENING_TRACK")) {
                                stopAnimatingStatus();
                                setStatusWithAnimation("Слушает аудио...", R.color.prime_brand);
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                typingResetHandler.postDelayed(resetTypingRunnable, 6000);
                                saveActivityStateToChatList(targetUsername, "LISTENING_AUDIO");
                            } else if ("IDLE".equalsIgnoreCase(action)) {
                                currentActivityState = "IDLE";
                                stopAnimatingStatus();
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                saveActivityStateToChatList(targetUsername, "IDLE");
                                resetTypingRunnable.run();
                            } else if ("TYPING".equalsIgnoreCase(action)) {
                                startAnimatingStatus("Печатает", R.color.prime_success);
                                typingResetHandler.removeCallbacks(resetTypingRunnable);
                                typingResetHandler.postDelayed(resetTypingRunnable, 4500);
                                saveActivityStateToChatList(targetUsername, "TYPING");
                            }
                        } else {
                            startAnimatingStatus("Печатает", R.color.prime_success);
                            typingResetHandler.removeCallbacks(resetTypingRunnable);
                            typingResetHandler.postDelayed(resetTypingRunnable, 4500);
                            saveActivityStateToChatList(targetUsername, "TYPING");
                        }
                        break;
                    case MESSAGE_EDIT_RECEIVED:
                        String editData = (String) msg.obj;
                        if (editData != null) {
                            int editSep = editData.indexOf(":::");
                            if (editSep != -1) {
                                try {
                                    String editMsgId = editData.substring(0, editSep).trim();
                                    String updatedText = editData.substring(editSep + 3);
                                    final String clearAttTag = ":::EDIT_CLEAR_ATT:::";
                                    boolean clearAttachments = updatedText.endsWith(clearAttTag);
                                    if (clearAttachments) {
                                        updatedText = updatedText.substring(0, updatedText.length() - clearAttTag.length());
                                    }

                                    if (clearAttachments) {
                                        ChatMessage existing = chatAdapter != null ? chatAdapter.findMessageById(editMsgId) : null;
                                        long nowTs = existing != null ? existing.getTimestamp() : System.currentTimeMillis();
                                        String timeStr = existing != null ? existing.getTime() : TIME_FORMATTER.get().format(new Date(nowTs));
                                        String senderStr = existing != null ? existing.getSenderLogin() : targetUsername;
                                        boolean outgoingFlag = existing != null && existing.isOutgoing();
                                        ChatMessage cleared = new ChatMessage(updatedText, timeStr, senderStr, outgoingFlag, null, nowTs, null, editMsgId);
                                        cleared.setEdited(true);
                                        cleared.setMessageType(ChatMessage.MessageType.TEXT);
                                        cleared.setMediaItems(new ArrayList<>());
                                        cleared.setMultiMediaStyle(null);
                                        cleared.setFileName(null);
                                        cleared.setFileSize(0L);
                                        cleared.setVideoDuration(null);
                                        cleared.setAudioDuration(null);
                                        cleared.setTrackTitle(null);
                                        cleared.setArtistName(null);
                                        cleared.setStickerPackId(null);
                                        cleared.setStickerPackName(null);
                                        cleared.setWaveformChunks(null);
                                        applyIncomingEditedMessage(cleared);
                                    } else {
                                        if (chatAdapter != null) {
                                            chatAdapter.updateMessageTextById(editMsgId, updatedText);
                                            ChatMessage newLast = chatAdapter.getLastMessage();
                                            if (newLast != null) {
                                                saveLastMessageToChatList(ChatMessage.getSummaryDescription(newLast));
                                            }
                                        }

                                        ChatHistoryManager.updateMessageText(ChatPersonActivity.this, targetUsername, editMsgId, updatedText);
                                        ChatHistoryManager.updatePinnedMessageText(ChatPersonActivity.this, targetUsername, deviceAddress, editMsgId, updatedText);
                                        setupPinnedMessageBar();
                                        ChatListNotifier.INSTANCE.notifyChanged();
                                    }
                                } catch (Exception e) {
                                    Log.e(TAG, "Failed to parse edit message", e);
                                }
                            }
                        }
                        break;
                    case MESSAGE_CHAT_DELETED:
                        boolean wasAlreadyHandled = isChatDeleted;
                        isChatDeleted = true;
                        String deletedByName = targetUsername;
                        String deletedByLogin = null;
                        if (msg.obj instanceof byte[]) {
                            String rawPayload = new String((byte[]) msg.obj, StandardCharsets.UTF_8);
                            if (rawPayload.startsWith("DELETE_CHAT:")) {
                                for (String p : rawPayload.substring(12).split(";")) {
                                    if (p.startsWith("name=")) deletedByName = p.substring(5);
                                    else if (p.startsWith("login=")) deletedByLogin = p.substring(6);
                                }
                            }
                        } else if (msg.obj instanceof String) {
                            String s = (String) msg.obj;
                            if (s.startsWith("DELETE_CHAT:")) {
                                for (String p : s.substring(12).split(";")) {
                                    if (p.startsWith("name=")) deletedByName = p.substring(5);
                                    else if (p.startsWith("login=")) deletedByLogin = p.substring(6);
                                }
                            } else if (!s.isEmpty()) {
                                deletedByName = s;
                            }
                        }
                        if (!wasAlreadyHandled) {
                            PrimeNotification.INSTANCE.show(ChatPersonActivity.this, deletedByName + " полностью удалил(а) переписку!", null);
                        }

                        String resolvedAddr = resolveTargetAddress();
                        if (resolvedAddr != null && !resolvedAddr.isEmpty()) {
                            ChatHistoryManager.setPendingDeleteSync(ChatPersonActivity.this, resolvedAddr, false);
                            BluetoothConnectionManager.getInstance().blockMacAddress(resolvedAddr, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted");
                            PrimeBluetoothService.cancelReconnect(ChatPersonActivity.this, resolvedAddr);
                            BluetoothConnectionManager.getInstance().disconnect(resolvedAddr);
                        }
                        if (deviceAddress != null && !deviceAddress.isEmpty()) {
                            ChatHistoryManager.setPendingDeleteSync(ChatPersonActivity.this, deviceAddress, false);
                            BluetoothConnectionManager.getInstance().blockMacAddress(deviceAddress, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted");
                            PrimeBluetoothService.cancelReconnect(ChatPersonActivity.this, deviceAddress);
                            BluetoothConnectionManager.getInstance().disconnect(deviceAddress);
                        }
                        ChatHistoryManager.setPendingDeleteSync(ChatPersonActivity.this, targetUsername, false);
                        PrimeBluetoothService.cancelReconnect(ChatPersonActivity.this, targetUsername);

                        BluetoothSocketHolder.removeConnection(deviceAddress, targetUsername);
                        DeviceBindingManager.unbindDeviceSecurely(ChatPersonActivity.this, targetUsername, deviceAddress);
                        AvatarManager.clearContactAvatar(ChatPersonActivity.this, targetUsername, deletedByName, deviceAddress);
                        if (deletedByLogin != null && !deletedByLogin.isEmpty()) {
                            ChatHistoryManager.deleteHistoryCompletely(ChatPersonActivity.this, deletedByLogin, deviceAddress);
                            deleteChatFromChatListEx(deletedByLogin);
                        }
                        ChatHistoryManager.deleteHistoryCompletely(ChatPersonActivity.this, deletedByName, deviceAddress);
                        ChatHistoryManager.deleteHistoryCompletely(ChatPersonActivity.this, targetUsername, deviceAddress);
                        deleteChatFromChatListEx(deletedByName);
                        deleteChatFromChatListEx(targetUsername);
                        PrimeNotification.cancelNotificationForUser(ChatPersonActivity.this, targetUsername, deviceAddress);

                        Intent chatDeletedIntent = new Intent("com.messenger.prime.CHAT_DELETED").setPackage(getPackageName());
                        if (deviceAddress != null) chatDeletedIntent.putExtra("EXTRA_ADDRESS", deviceAddress);
                        if (targetUsername != null) chatDeletedIntent.putExtra("EXTRA_NAME", targetUsername);
                        if (deletedByLogin != null) chatDeletedIntent.putExtra("EXTRA_LOGIN", deletedByLogin);
                        if (deletedByName != null) chatDeletedIntent.putExtra("EXTRA_LOCAL_NAME", deletedByName);
                        chatDeletedIntent.putExtra("EXTRA_FROM_PEER", true);
                        sendBroadcast(chatDeletedIntent);

                        new Handler(Looper.getMainLooper()).postDelayed(ChatPersonActivity.this::finish, 500L);
                        break;
                    case MESSAGE_READ_RECEIPT:
                        byte[] receiptBuf = (byte[]) msg.obj;
                        if (receiptBuf != null && msg.arg1 > 0) {
                            String receiptData = new String(receiptBuf, 0, msg.arg1, StandardCharsets.UTF_8);
                            chatAdapter.markOutgoingMessagesAsReadUpTo(receiptData);
                            ChatHistoryManager.markOutgoingMessagesAsRead(ChatPersonActivity.this, targetUsername, receiptData);
                        }
                        saveLastMessageToChatList(null, MessageStatus.READ, false, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                        break;
                    case MESSAGE_DISCONNECTED:
                        isRemoteUserOnline = false;
                        saveLastMessageToChatList(null, MessageStatus.NONE, false, "OFFLINE");
                        handleDisconnectionUiAndAutoReconnect();
                        break;
                    case MESSAGE_PRESENCE_UPDATED:
                        String pData = (String) msg.obj;
                        if (pData != null) {
                            if (pData.startsWith("ONLINE")) {
                                isRemoteUserOnline = true;
                                saveLastSeenTimestamp();
                                setStatusWithAnimation("В сети", R.color.prime_success);
                                checkAndUpdateVersionInfoIsland();
                                saveLastMessageToChatList(null, null, false, "ONLINE");
                            } else if (pData.startsWith("OFFLINE:")) {
                                isRemoteUserOnline = false;
                                try {
                                    long ts = Long.parseLong(pData.substring(8));
                                    saveCustomLastSeenTimestamp(ts);
                                    updateOfflineLastSeenStatus(ts);
                                } catch (Exception e) {
                                    updateOfflineLastSeenStatus();
                                }
                                saveLastMessageToChatList(null, null, false, "OFFLINE");
                            }
                        }
                        break;
                    case MESSAGE_DELETE_SINGLE:
                        String deletedMsgId = (String) msg.obj;
                        if (deletedMsgId != null && chatAdapter != null) {
                            Intent deleteMsgIntent = new Intent("com.messenger.prime.MSG_DELETED").setPackage(getPackageName());
                            deleteMsgIntent.putExtra("messageId", deletedMsgId);
                            if (targetUsername != null) deleteMsgIntent.putExtra("EXTRA_CHAT_NAME", targetUsername);
                            if (deviceAddress != null) deleteMsgIntent.putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress);
                            sendBroadcast(deleteMsgIntent);

                            chatAdapter.deleteMessageByIdAnimated(rvMessages, deletedMsgId, () -> {
                                ChatMessage newLast = chatAdapter.getLastMessage();
                                if (newLast != null) {
                                    String text = newLast.getText();
                                    if (text == null || text.isEmpty()) {
                                        text = (newLast.getImagePath() != null && !newLast.getImagePath().isEmpty()) ? "Фотография" : "";
                                    }
                                    saveLastMessageToChatList(text);
                                } else {
                                    saveLastMessageToChatList("");
                                }
                            });
                        }
                        break;
                    case MESSAGE_REACTION_RECEIVED:
                        String rxData = (String) msg.obj;
                        if (rxData != null && rxData.contains(":::")) {
                            String[] rxParts = rxData.split(":::");
                            if (rxParts.length >= 2) {
                                String rxMsgId = rxParts[0];
                                String reactionStr = rxParts[1];
                                String authorLogin = rxParts.length >= 3 ? rxParts[2] : targetUsername;
                                String finalReaction = "REMOVE".equalsIgnoreCase(reactionStr) ? null : reactionStr;
                                
                                chatAdapter.updateMessageReactionById(rxMsgId, finalReaction, authorLogin);
                                
                                List<ChatMessage> history = ChatHistoryManager.loadMessages(ChatPersonActivity.this, targetUsername);
                                for (ChatMessage m : history) {
                                    if (rxMsgId.equals(m.getMessageId())) {
                                        m.setReactionForUser(authorLogin, finalReaction);
                                        ChatHistoryManager.saveMessage(ChatPersonActivity.this, targetUsername, m);
                                        break;
                                    }
                                }
                            }
                        }
                        break;
                }
            }
        };

        if (btnSend != null) {
            btnSend.setOnClickListener(v -> {
                String preText = etMessage != null ? etMessage.getText().toString().trim() : "";
                boolean isPluginCommand = currentPendingAttachment == null
                        && !isEditMode
                        && !preText.isEmpty()
                        && PluginRuntime.hasMatchingCommand(ChatPersonActivity.this, preText);

                if (!isConnectionActive() && !isPluginCommand) {
                    PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                    return;
                }
                ChatAnimationHelper.animateBubbleSpring(btnSend);
                btnSend.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (ColorAccentManager.isTetoTheme(ChatPersonActivity.this) && ColorAccentManager.isTetoSoundEnabled(ChatPersonActivity.this)) {
                    TetoVoiceSynthesizer.playTetoMicroChime();
                }
                String text = preText;

                if (isEditMode && editingMessageId != null) {
                    commitEditedMessage(text);
                    updateActionButtonsVisibility(true);
                    return;
                }

                if (currentPendingAttachment != null && currentPendingAttachment.items != null && !currentPendingAttachment.items.isEmpty()) {
                    List<PendingAttachmentItem> sendItems = new ArrayList<>(currentPendingAttachment.items);
                    String sendStyle = currentPendingAttachment.getEffectiveMediaStyle();
                    clearPendingAttachment();
                    etMessage.setText("");

                    boolean allMedia = areAllMediaPendingItems(sendItems);

                    if (sendItems.size() > 1 && allMedia) {
                        sendMultiMedia(sendItems, text, sendStyle);
                    } else {
                        for (PendingAttachmentItem item : sendItems) {
                            if (item == null) continue;
                            if (item.messageType == ChatMessage.MessageType.IMAGE) {
                                Uri targetUri = item.uri;
                                if (targetUri == null && item.path != null && !item.path.trim().isEmpty()) {
                                    try {
                                        String p = item.path.trim();
                                        if (p.startsWith("content://") || p.startsWith("file://")) {
                                            targetUri = Uri.parse(p);
                                        } else {
                                            targetUri = Uri.fromFile(new File(p));
                                        }
                                    } catch (Exception ignored) {}
                                }
                                if (targetUri != null) {
                                    sendPhoto(targetUri, text);
                                }
                            } else {
                                if (item.size > 2 * 1024 * 1024 * 1024L) {
                                    PrimeNotification.INSTANCE.show(this, "Превышен лимит размера файла (до 2 ГБ)", null);
                                    continue;
                                }
                                sendVideoOrFile(item, text);
                            }
                        }
                    }
                    closeAttachmentPanel();
                    updateActionButtonsVisibility(true);
                    return;
                }

                if (isPluginCommand) {
                    etMessage.setText("");
                    String addr = deviceAddress != null ? deviceAddress : "";
                    String name = targetUsername != null ? targetUsername : "";
                    PluginRuntime.dispatchCommandAsync(ChatPersonActivity.this, text, addr, name, res -> {
                        if (res == null) return kotlin.Unit.INSTANCE;
                        if (!res.getSuccess()) {
                            String err = res.getError().isEmpty() ? "Ошибка команды плагина" : res.getError();
                            PrimeNotification.INSTANCE.show(ChatPersonActivity.this, err, null);
                            return kotlin.Unit.INSTANCE;
                        }
                        String reply = res.getReplyText();
                        String insert = res.getInsertText();
                        String out = res.getOutput();
                        if (reply != null && !reply.trim().isEmpty()) {
                            if (isConnectionActive()) {
                                sendText(reply.trim());
                            } else {
                                etMessage.setText(reply.trim());
                                etMessage.setSelection(etMessage.getText().length());
                                PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Результат вставлен в поле ввода", null);
                            }
                        } else if (insert != null && !insert.trim().isEmpty()) {
                            etMessage.setText(insert.trim());
                            etMessage.setSelection(etMessage.getText().length());
                        } else if (out != null && !out.trim().isEmpty()) {
                            if (out.length() > 140 || out.contains("\n")) {
                                PrimeBlurDialog.show(
                                        ChatPersonActivity.this,
                                        text.split("\\s+")[0],
                                        out,
                                        "Понятно",
                                        null
                                );
                            } else {
                                PrimeNotification.INSTANCE.show(ChatPersonActivity.this, out, null);
                            }
                        }
                        updateActionButtonsVisibility(true);
                        return kotlin.Unit.INSTANCE;
                    });
                } else if (!text.isEmpty()) {
                    if (PluginRuntime.hasOutgoingMessageHooks(ChatPersonActivity.this)) {
                        etMessage.setText("");
                        String addr = deviceAddress != null ? deviceAddress : "";
                        String name = targetUsername != null ? targetUsername : "";
                        PluginRuntime.processOutgoingMessageAsync(ChatPersonActivity.this, text, addr, name, (finalText, cancelled) -> {
                            if (!Boolean.TRUE.equals(cancelled) && finalText != null && !finalText.trim().isEmpty()) {
                                sendText(finalText);
                            }
                            updateActionButtonsVisibility(true);
                            return kotlin.Unit.INSTANCE;
                        });
                    } else {
                        sendText(text);
                        etMessage.setText("");
                    }
                }
                updateActionButtonsVisibility(true);
            });

            btnSend.setOnLongClickListener(v -> {
                if (!isConnectionActive()) return false;
                if (currentPendingAttachment != null
                        && currentPendingAttachment.items != null
                        && currentPendingAttachment.items.size() >= 2
                        && areAllMediaPendingItems(currentPendingAttachment.items)) {
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    showMediaSendModePopup(
                            btnSend,
                            currentPendingAttachment.items.size(),
                            currentPendingAttachment.getEffectiveMediaStyle(),
                            chosenStyle -> {
                                if (currentPendingAttachment == null || currentPendingAttachment.items == null || currentPendingAttachment.items.isEmpty()) return;
                                if (isEditMode && editingMessageId != null) {
                                    currentPendingAttachment.multiMediaStyle = MultiMediaLayoutHelper.resolveMultiLayoutStyle(chosenStyle, currentPendingAttachment.items.size());
                                    showPendingAttachmentBar(currentPendingAttachment);
                                    return;
                                }
                                List<PendingAttachmentItem> sendItems = new ArrayList<>(currentPendingAttachment.items);
                                String caption = etMessage != null && etMessage.getText() != null ? etMessage.getText().toString().trim() : "";
                                clearPendingAttachment();
                                if (etMessage != null) etMessage.setText("");
                                sendMultiMedia(sendItems, caption, chosenStyle);
                                closeAttachmentPanel();
                                updateActionButtonsVisibility(true);
                            },
                            !isEditMode
                    );
                    return true;
                }
                return false;
            });
        }

        etMessage.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateActionButtonsVisibility(true);
                senderTypingHandler.removeCallbacks(stopSenderTypingRunnable);
                boolean hasText = s != null && !s.toString().trim().isEmpty();
                if (!hasText) {
                    if ("TYPING".equalsIgnoreCase(myLocalActivityState)) {
                        sendActivityState("IDLE");
                    }
                } else {
                    long now = System.currentTimeMillis();
                    if (now - lastTypingSentTime > 1500 && isConnectionActive()) {
                        lastTypingSentTime = now;
                        sendActivityState("TYPING");
                    }
                    senderTypingHandler.postDelayed(stopSenderTypingRunnable, 2500);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (etMessage != null) {
                    etMessage.post(() -> {
                        if (!isFinishing() && !isDestroyed()) {
                            updateFormatButtonVisibility(true);
                        }
                    });
                }
            }
        });

        etMessage.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (!isFinishing() && !isDestroyed()) {
                boolean firstLayout = (oldTop == 0 && oldBottom == 0);
                updateFormatButtonVisibility(!firstLayout);
            }
        });

        // Настройка Bluetooth
        BluetoothManager bluetoothManager = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        bluetoothAdapter = bluetoothManager.getAdapter();
        if (bluetoothAdapter == null) {
            PrimeNotification.show(this, "Bluetooth не поддерживается (Эмулятор)");
            setupMockMode();
            return;
        }

        boolean useExistingSocket = intent.getBooleanExtra("EXTRA_USE_EXISTING_SOCKET", false);

        if (isConnectionActive()) {
            BluetoothSocketHolder.setActiveDeviceAddress(deviceAddress);
            BluetoothSocketHolder.setActiveTargetUsername(targetUsername);

            setOnlineStatusIndicator(true);
            updateInputVisibility(true);
            sendLocalAvatar();
            sendLocalCover();
            flushPendingMessages();
        } else {
            updateInputVisibility(false);
            checkPermissionsAndStartRole(false);
        }

        applyChatUiCornerRadius();
        saveLastMessageToChatList(null);
        } catch (Throwable e) {
            Log.e("LockScreenLaunch", "Crash in onCreate of ChatPersonActivity", e);
            finish();
        }
    }

    private void applyChatUiCornerRadius() {
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        String headerStyle = sp.getString("settings_chat_header_style", "block");
        boolean isNoBlock = "no_block".equals(headerStyle);

        int topBarRadiusDp = sp.getInt("settings_top_bar_radius_dp", 24);
        int bottomBarRadiusDp = sp.getInt("settings_bottom_bar_radius_dp", 24);

        float density = getResources().getDisplayMetrics().density;
        final float topRadiusPx = topBarRadiusDp * density;
        final float bottomRadiusPx = bottomBarRadiusDp * density;

        eightbitlab.com.blurview.BlurView layoutHeaderBack = findViewById(R.id.layoutHeaderBackIsland);
        eightbitlab.com.blurview.BlurView layoutHeaderInfo = findViewById(R.id.layoutHeaderInfoIsland);
        eightbitlab.com.blurview.BlurView layoutHeaderNotes = findViewById(R.id.layoutHeaderNotesIsland);

        boolean m3eChatShapesEnabled = sp.getBoolean("m3e_shapes_chat_enabled", true);

        eightbitlab.com.blurview.BlurView[] headerIslands = new eightbitlab.com.blurview.BlurView[]{ layoutHeaderBack, layoutHeaderInfo, layoutHeaderNotes };
        for (eightbitlab.com.blurview.BlurView island : headerIslands) {
            if (island != null) {
                if (isNoBlock) {
                    island.setBlurEnabled(false);
                    island.setOverlayColor(Color.TRANSPARENT);
                    island.setBackground(null);
                    island.setElevation(4f * density);
                    island.setOutlineProvider(null);
                    island.setClipToOutline(false);
                } else if (m3eChatShapesEnabled && (island == layoutHeaderBack || island == layoutHeaderNotes) && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    island.setBlurEnabled(true);
                    int overlayColor = BlurViewKt.getDefaultBlurOverlayColor(this);
                    island.setOverlayColor(overlayColor);
                    island.setBackgroundResource(R.drawable.bg_floating_island);
                    BlurViewKt.applyBlurIntensity(island, 18f);
                    BlurViewKt.applyM3EShape(island, island == layoutHeaderBack ? com.messenger.prime.shapes.M3EShapes.INSTANCE.getFlower() : com.messenger.prime.shapes.M3EShapes.INSTANCE.getCookie6Sided());
                } else {
                    island.setBlurEnabled(true);
                    int overlayColor = BlurViewKt.getDefaultBlurOverlayColor(this);
                    island.setOverlayColor(overlayColor);
                    island.setBackgroundResource(R.drawable.bg_floating_island);
                    BlurViewKt.applyBlurIntensity(island, 18f);
                    island.setElevation(4f * density);
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                        island.setOutlineAmbientShadowColor(Color.BLACK);
                        island.setOutlineSpotShadowColor(Color.BLACK);
                    }
                    island.setClipToOutline(true);
                    island.setOutlineProvider(new android.view.ViewOutlineProvider() {
                        @Override
                        public void getOutline(View view, android.graphics.Outline outline) {
                            if (view.getWidth() > 0 && view.getHeight() > 0) {
                                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), topRadiusPx);
                            }
                        }
                    });
                    island.invalidateOutline();
                    updateViewBackgroundCorners(island, topRadiusPx);
                }
            }
        }

        eightbitlab.com.blurview.BlurView blurInputAttach = findViewById(R.id.blurInputAttach);
        eightbitlab.com.blurview.BlurView blurInputSend = findViewById(R.id.blurInputSend);

        eightbitlab.com.blurview.BlurView blurVideoRecord = findViewById(R.id.blurVideoRecord);
        if (blurVideoRecord != null) {
            BlurViewKt.applyBlurIntensity(blurVideoRecord, 16f);
        }

        eightbitlab.com.blurview.BlurView[] blurViews = new eightbitlab.com.blurview.BlurView[] {
            findViewById(R.id.blurInputEt),
            blurInputAttach,
            blurInputSend,
            findViewById(R.id.layoutActionIsland),
            findViewById(R.id.layoutPinnedMessageBar),
            findViewById(R.id.layoutInChatSearchBar),
            findViewById(R.id.layoutReplyBar),
            findViewById(R.id.layoutEditBar),
            findViewById(R.id.layoutMusicIsland),
            findViewById(R.id.layoutVideoNoteIsland),
            findViewById(R.id.layoutVideoSpeedMenuBlur),
            findViewById(R.id.blurFloatingDate),
            findViewById(R.id.blurPullIndicatorCard),
            findViewById(R.id.layoutSwipeRightIndicator),
            findViewById(R.id.layoutVideoCenterControls)
        };

        for (eightbitlab.com.blurview.BlurView bv : blurViews) {
            if (bv != null) {
                BlurViewKt.applyBlurIntensity(bv, 18f);
                if (m3eChatShapesEnabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    if (bv == blurInputAttach) {
                        BlurViewKt.applyM3EShape(bv, com.messenger.prime.shapes.M3EShapes.INSTANCE.getCookie6Sided());
                        continue;
                    } else if (bv == blurInputSend) {
                        BlurViewKt.applyM3EShape(bv, com.messenger.prime.shapes.M3EShapes.INSTANCE.getVerySunny());
                        continue;
                    }
                }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    bv.setOutlineAmbientShadowColor(Color.BLACK);
                    bv.setOutlineSpotShadowColor(Color.BLACK);
                }
                bv.setClipToOutline(true);
                bv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, android.graphics.Outline outline) {
                        if (view.getWidth() > 0 && view.getHeight() > 0) {
                            outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), bottomRadiusPx);
                        }
                    }
                });
                bv.invalidateOutline();
                updateViewBackgroundCorners(bv, bottomRadiusPx);
            }
        }

        eightbitlab.com.blurview.BlurView fabScrollBlur = findViewById(R.id.fabScrollToBottom);
        if (fabScrollBlur != null) {
            BlurViewKt.applyBlurIntensity(fabScrollBlur, 18f);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                fabScrollBlur.setOutlineAmbientShadowColor(Color.BLACK);
                fabScrollBlur.setOutlineSpotShadowColor(Color.BLACK);
            }
            fabScrollBlur.setClipToOutline(true);
            fabScrollBlur.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View view, android.graphics.Outline outline) {
                    if (view.getWidth() > 0 && view.getHeight() > 0) {
                        float r = Math.min(view.getWidth(), view.getHeight()) / 2f;
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
                    }
                }
            });
            fabScrollBlur.invalidateOutline();
            updateViewBackgroundCorners(fabScrollBlur, 23f * density);
        }

        if (isNotesChat()) {
            refreshNotesFilterChips();
        }
        applyAttachmentPanelAppearance();
    }

    private void updateViewBackgroundCorners(View view, float radiusPx) {
        if (view == null) return;
        android.graphics.drawable.Drawable bg = view.getBackground();
        if (bg == null) return;
        if (bg instanceof android.graphics.drawable.GradientDrawable) {
            ((android.graphics.drawable.GradientDrawable) bg).setCornerRadius(radiusPx);
        } else if (bg instanceof android.graphics.drawable.RippleDrawable) {
            android.graphics.drawable.RippleDrawable ripple = (android.graphics.drawable.RippleDrawable) bg;
            for (int i = 0; i < ripple.getNumberOfLayers(); i++) {
                android.graphics.drawable.Drawable layer = ripple.getDrawable(i);
                if (layer instanceof android.graphics.drawable.GradientDrawable) {
                    ((android.graphics.drawable.GradientDrawable) layer).setCornerRadius(radiusPx);
                }
            }
        }
    }

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                sendPresenceUpdate(false);
            } else if (Intent.ACTION_SCREEN_ON.equals(action) || Intent.ACTION_USER_PRESENT.equals(action)) {
                sendPresenceUpdate(true);
            } else if ("com.messenger.prime.DISCONNECT_REQUESTED".equals(action)) {
                isManuallyDisconnected = true;
                disconnectCurrentChat();
            } else if ("com.messenger.prime.AVATAR_CHANGED".equals(action) || AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED.equals(action) || "com.messenger.prime.ANIMATIONS_TOGGLED".equals(action) || "com.messenger.prime.NAME_CHANGED".equals(action) || "com.messenger.prime.ACCENT_CHANGED".equals(action) || "com.messenger.prime.THEME_CHANGED".equals(action) || ChatBubbleStyleManager.ACTION_BUBBLE_RADIUS_CHANGED.equals(action) || ChatBubbleStyleManager.ACTION_BUBBLE_STYLE_CHANGED.equals(action) || "com.messenger.prime.AVATAR_RADIUS_CHANGED".equals(action) || "com.messenger.prime.WALLPAPER_CHANGED".equals(action) || "com.messenger.prime.CHAT_UI_RADIUS_CHANGED".equals(action) || "com.messenger.prime.NAV_STYLE_CHANGED".equals(action)) {
                boolean isAvatarChange = "com.messenger.prime.AVATAR_CHANGED".equals(action);
                boolean isAvatarFrameChange = AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED.equals(action);
                boolean isNameChange = "com.messenger.prime.NAME_CHANGED".equals(action);
                boolean isAppearanceChange = !isAvatarChange && !isAvatarFrameChange && !isNameChange;

                if (isAppearanceChange) {
                    applyChatUiCornerRadius();
                }
                reloadLocalProfileFromSettings();
                if (isNotesChat()) {
                    String updatedName = NotesHelper.NOTES_CANONICAL_NAME;
                    targetUsername = updatedName;
                    if (tvChatName != null) tvChatName.setText(formatDisplayName(targetUsername));
                } else {
                    String updatedName = AvatarManager.getContactDisplayName(ChatPersonActivity.this, targetUsername, deviceAddress, targetUsername);
                    if (!updatedName.isEmpty()) {
                        targetUsername = updatedName;
                        if (tvChatName != null) tvChatName.setText(formatDisplayName(targetUsername));
                    }
                }
                if (isAvatarChange || isAvatarFrameChange || isAppearanceChange) {
                    String contactAvatar = AvatarManager.getContactAvatarUriOrFile(ChatPersonActivity.this, targetUsername, targetUsername, deviceAddress);
                    if (contactAvatar == null) contactAvatar = remoteAvatarUri;
                    updateAvatarUi(contactAvatar, targetUsername);
                }

                if (isNotesChat() && !isMultiSelectionModeActive()) {
                    View layoutHeaderInfo = findViewById(R.id.layoutHeaderInfoIsland);
                    if (layoutHeaderInfo != null) {
                        layoutHeaderInfo.setVisibility(View.GONE);
                    }
                }
                if (isAppearanceChange) {
                    MaterialShapesWallpaperView wallpaperView = findViewById(R.id.vWallpaperBackground);
                    if (wallpaperView != null) {
                        wallpaperView.setContactKey(targetUsername);
                        wallpaperView.refreshWallpaper();
                    }
                    applyAccentToChatUi();
                }
                if (chatAdapter != null) {
                    chatAdapter.invalidateAppearanceCache(isAvatarChange);
                    if (isAppearanceChange && chatAdapter.getItemCount() > 0) {
                        chatAdapter.notifyItemRangeChanged(0, chatAdapter.getItemCount(), "APPEARANCE_UPDATE");
                    }
                }
            } else if (BluetoothDevice.ACTION_FOUND.equals(action) || BluetoothDevice.ACTION_UUID.equals(action)) {
                BluetoothDevice dev = null;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    dev = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);
                } else {
                    @SuppressWarnings("deprecation")
                    BluetoothDevice d = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                    dev = d;
                }
                if (dev != null && !isConnectionActive()) {
                    String devAddr = dev.getAddress();
                    String devName = dev.getName();
                    if (isValidMacAddress(devAddr) && devName != null && (devName.equalsIgnoreCase(targetUsername) || devName.toLowerCase(Locale.ROOT).contains(targetUsername.toLowerCase(Locale.ROOT)) || devName.contains("Prime"))) {
                        Log.d(TAG, "Discovery found target device: " + devName + " [" + devAddr + "], initiating auto-connection...");
                        getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                                .edit()
                                .putString(targetUsername + "_mac", devAddr)
                                .putString(devAddr + "_name", targetUsername)
                                .apply();
                        ChatPersonActivity.this.deviceAddress = devAddr;
                        startPrimeConnection(true);
                    }
                }
            }
        }
    };

    private void sendPresenceUpdate(boolean isOnline) {
        if (isConnectionActive()) {
            long now = System.currentTimeMillis();
            String payloadStr = isOnline ? "ONLINE" : ("OFFLINE:" + now);
            sendPacket(TYPE_PRESENCE, payloadStr.getBytes(StandardCharsets.UTF_8));
        }
    }

    private void reloadMessagesFromHistory() {
        final String keyToLoad = ChatHistoryManager.getStorageKey(this, (targetUsername != null && !targetUsername.isEmpty()) ? targetUsername : deviceAddress);
        runOnIoThread(() -> {
            List<ChatMessage> updatedHistory = ChatHistoryManager.loadMessages(ChatPersonActivity.this, keyToLoad);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (chatAdapter != null && updatedHistory != null) {
                    int oldSize = chatAdapter.getItemCount();
                    android.os.Parcelable scrollState = (rvMessages != null && rvMessages.getLayoutManager() != null)
                            ? rvMessages.getLayoutManager().onSaveInstanceState()
                            : null;

                    if (isNotesChat()) {
                        allNotesMessages.clear();
                        allNotesMessages.addAll(updatedHistory);
                        applyNotesFilter();
                    } else {
                        chatAdapter.setMessages(updatedHistory);
                    }

                    ChatMessage newLast = updatedHistory.isEmpty() ? null : updatedHistory.get(updatedHistory.size() - 1);
                    String lastSummary = newLast != null
                            ? (isNotesChat() ? NotesHelper.formatNotePreview(newLast) : ChatMessage.getSummaryDescription(newLast))
                            : "";
                    saveLastMessageToChatList(lastSummary != null ? lastSummary : "");

                    if (rvMessages != null && !updatedHistory.isEmpty()) {
                        if (pendingTargetMessageId != null && !pendingTargetMessageId.isEmpty()) {
                            final String msgIdToJump = pendingTargetMessageId;
                            pendingTargetMessageId = null;
                            rvMessages.post(() -> jumpToTargetMessage(msgIdToJump, null));
                        } else if (oldSize == 0) {
                            rvMessages.post(() -> {
                                if (chatAdapter != null && chatAdapter.getItemCount() > 0 && rvMessages != null) {
                                    rvMessages.scrollToPosition(chatAdapter.getItemCount() - 1);
                                }
                            });
                        } else if (scrollState != null && rvMessages.getLayoutManager() != null) {
                            rvMessages.getLayoutManager().onRestoreInstanceState(scrollState);
                        }
                    }
                    sendReadReceiptsForUnreadMessages();
                }
            });
        });
    }

    private boolean isMatchingHistorySyncIntent(Intent intent) {
        if (intent == null) return false;
        String extraName = intent.getStringExtra("EXTRA_CHAT_NAME");
        String extraAddr = intent.getStringExtra("EXTRA_DEVICE_ADDRESS");
        boolean hasTargetExtras = (extraName != null && !extraName.isEmpty()) || (extraAddr != null && !extraAddr.isEmpty());
        if (!hasTargetExtras) {
            return true;
        }
        if (isNotesChat()) {
            return "Заметки".equalsIgnoreCase(extraName) ||
                    "notes_chat_item".equalsIgnoreCase(extraName) ||
                    "Заметки".equalsIgnoreCase(extraAddr) ||
                    "notes_chat_item".equalsIgnoreCase(extraAddr);
        }
        if (targetUsername != null && !targetUsername.isEmpty()) {
            if (targetUsername.equalsIgnoreCase(extraName) || targetUsername.equalsIgnoreCase(extraAddr)) {
                return true;
            }
        }
        if (deviceAddress != null && !deviceAddress.isEmpty()) {
            if (deviceAddress.equalsIgnoreCase(extraAddr) || deviceAddress.equalsIgnoreCase(extraName)) {
                return true;
            }
        }
        String myCanonical = ChatHistoryManager.getStorageKey(this,
                (targetUsername != null && !targetUsername.isEmpty()) ? targetUsername : deviceAddress);
        if (myCanonical != null && !myCanonical.isEmpty()) {
            String otherNameKey = (extraName != null && !extraName.isEmpty()) ? ChatHistoryManager.getStorageKey(this, extraName) : "";
            String otherAddrKey = (extraAddr != null && !extraAddr.isEmpty()) ? ChatHistoryManager.getStorageKey(this, extraAddr) : "";
            return myCanonical.equalsIgnoreCase(otherNameKey) || myCanonical.equalsIgnoreCase(otherAddrKey);
        }
        return false;
    }

    private final BroadcastReceiver historySyncReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null || isFinishing() || isDestroyed()) return;
            if (!isMatchingHistorySyncIntent(intent)) return;

            String action = intent.getAction();
            if ("com.messenger.prime.MSG_DELETED".equals(action)) {
                String deletedId = intent.getStringExtra("messageId");
                if (!isActivityForeground) {
                    needsHistoryReloadOnResume = true;
                    return;
                }
                if (deletedId != null && !deletedId.isEmpty() && chatAdapter != null && chatAdapter.findPositionByMessageId(deletedId) != -1) {
                    removeNotesMessageFromMemoryById(deletedId);
                    chatAdapter.deleteMessageByIdAnimated(rvMessages, deletedId, () -> {
                        if (chatAdapter != null) {
                            ChatMessage newLast = getLastEffectiveChatMessage();
                            String summary = newLast != null
                                    ? (isNotesChat() ? NotesHelper.formatNotePreview(newLast) : ChatMessage.getSummaryDescription(newLast))
                                    : "";
                            saveLastMessageToChatList(summary != null ? summary : "");
                            updateNotesEmptyState();
                        }
                    });
                } else {
                    reloadMessagesFromHistory();
                }
            } else if ("com.messenger.prime.CHAT_HISTORY_UPDATED".equals(action)) {
                if (!isActivityForeground) {
                    needsHistoryReloadOnResume = true;
                } else {
                    reloadMessagesFromHistory();
                }
            }
        }
    };

    private final BroadcastReceiver chatDeletedReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !"com.messenger.prime.CHAT_DELETED".equals(intent.getAction())) return;
            String delAddr = intent.getStringExtra("EXTRA_ADDRESS");
            String delName = intent.getStringExtra("EXTRA_NAME");
            String delLogin = intent.getStringExtra("EXTRA_LOGIN");
            String delLocalName = intent.getStringExtra("EXTRA_LOCAL_NAME");
            String delResolvedMac = intent.getStringExtra("EXTRA_RESOLVED_MAC");
            boolean fromPeer = intent.getBooleanExtra("EXTRA_FROM_PEER", false);
            boolean hasSpecificTarget = (delAddr != null && !delAddr.isEmpty()) ||
                    (delName != null && !delName.isEmpty()) ||
                    (delLogin != null && !delLogin.isEmpty()) ||
                    (delLocalName != null && !delLocalName.isEmpty()) ||
                    (delResolvedMac != null && !delResolvedMac.isEmpty());
            boolean isThisChat = !hasSpecificTarget ||
                    (deviceAddress != null && !deviceAddress.isEmpty() && (
                            deviceAddress.equalsIgnoreCase(delAddr) ||
                            deviceAddress.equalsIgnoreCase(delName) ||
                            deviceAddress.equalsIgnoreCase(delResolvedMac))) ||
                    (targetUsername != null && !targetUsername.isEmpty() && (
                            targetUsername.equalsIgnoreCase(delName) ||
                            targetUsername.equalsIgnoreCase(delLogin) ||
                            targetUsername.equalsIgnoreCase(delLocalName) ||
                            targetUsername.equalsIgnoreCase(delAddr)));
            if (!isThisChat && !isNotesChat() && targetUsername != null && !ChatHistoryManager.hasChat(ChatPersonActivity.this, deviceAddress != null && !deviceAddress.isEmpty() ? deviceAddress : targetUsername)) {
                isThisChat = true;
            }
            if (isThisChat) {
                boolean wasDeleted = isChatDeleted;
                isChatDeleted = true;
                closeAttachmentPanel();
                if (fromPeer && !wasDeleted) {
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Собеседник удалил этот чат", null);
                }
                if (!isFinishing() && !isDestroyed()) {
                    finish();
                }
            }
        }
    };

    @Override
    protected void onNewIntent(Intent intent) {
        try {
            super.onNewIntent(intent);
            setIntent(intent);
            if (intent != null) {
                // Save draft of current conversation before switching
                if (!isChatDeleted && etMessage != null && targetUsername != null && !targetUsername.isEmpty()) {
                    ChatHistoryManager.saveDraft(this, targetUsername, etMessage.getText().toString());
                }
                if (videoMessageRecorder != null && videoMessageRecorder.isRecordingOrPreviewing()) {
                    videoMessageRecorder.cancelRecording();
                }
                if (isMultiSelectionActive) {
                    exitMultiSelectionMode();
                }
                if (isEditMode) {
                    exitEditMode();
                }
                cancelReplyMode();
                if (isAttachmentPanelOpen && attachmentDialog != null && attachmentDialog.isShowing()) {
                    attachmentDialog.dismiss();
                }

                String prevTarget = this.targetUsername;
                String prevAddress = this.deviceAddress;

                String newTarget = intent.getStringExtra("EXTRA_CHAT_NAME");
                String newAddress = intent.getStringExtra("EXTRA_DEVICE_ADDRESS");
                boolean isNotesIntent = intent.getBooleanExtra("EXTRA_IS_NOTES", false)
                        || isNotesName(newTarget)
                        || "notes_chat_item".equalsIgnoreCase(newAddress);
                pendingTargetMessageId = intent.getStringExtra("EXTRA_TARGET_MESSAGE_ID");
                isCleanStartRequested = intent.getBooleanExtra("EXTRA_CLEAN_START", false);

                if (isNotesIntent) {
                    this.targetUsername = NotesHelper.NOTES_CANONICAL_NAME;
                    this.deviceAddress = NotesHelper.NOTES_DEVICE_ID;
                    this.activeNotesFilter = NotesHelper.NotesFilter.ALL;
                } else {
                    if (newTarget != null && !newTarget.isEmpty()) {
                        this.targetUsername = newTarget;
                    }
                    if (newAddress != null && !newAddress.isEmpty()) {
                        this.deviceAddress = newAddress;
                    } else if (newTarget != null && !newTarget.isEmpty() && !Objects.equals(prevTarget, newTarget)) {
                        this.deviceAddress = null;
                    }
                }

                activeChatPersonAddress = this.deviceAddress;
                activeChatPersonName = this.targetUsername;
                PrimeApplication.currentActiveChatAddress = this.deviceAddress;
                PrimeApplication.currentActiveChatName = this.targetUsername;

                BluetoothSocketHolder.setActiveDeviceAddress(this.deviceAddress);
                BluetoothSocketHolder.setActiveTargetUsername(this.targetUsername);

                SharedPreferences sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                if (!isNotesIntent) {
                    String resolvedName = (this.deviceAddress != null && !this.deviceAddress.isEmpty()) ?
                        sharedPrefs.getString("contact_name_" + this.deviceAddress, this.targetUsername) : this.targetUsername;
                    if (resolvedName != null && !resolvedName.isEmpty()) {
                        this.targetUsername = resolvedName;
                    }
                }

                if (chatAdapter != null) {
                    chatAdapter.setTargetUsername(this.targetUsername);
                    chatAdapter.setSourceChatInfo(this.targetUsername, this.deviceAddress);
                }

                setupNotesUi();
                setupInChatSearchFilterChips();

                if (tvChatName != null) {
                    tvChatName.setText(formatDisplayName(this.targetUsername));
                }

                String contactAvatar = AvatarManager.getContactAvatarUriOrFile(this, this.targetUsername, this.targetUsername, this.deviceAddress);
                if (contactAvatar == null) contactAvatar = remoteAvatarUri;
                updateAvatarUi(contactAvatar, this.targetUsername);

                boolean chatSwitched = !Objects.equals(prevTarget, this.targetUsername) || !Objects.equals(prevAddress, this.deviceAddress);
                MaterialShapesWallpaperView vWallpaper = findViewById(R.id.vWallpaperBackground);
                if (vWallpaper != null) {
                    vWallpaper.setContactKey(this.targetUsername);
                    vWallpaper.refreshWallpaper();
                    if (chatSwitched) {
                        vWallpaper.startEntranceAnimation(60L);
                    }
                }

                setupPinnedMessageBar();

                String draftText = ChatHistoryManager.getDraft(this, this.targetUsername);
                if (etMessage != null) {
                    etMessage.setText(draftText != null ? draftText : "");
                    if (draftText != null && !draftText.isEmpty()) {
                        etMessage.setSelection(draftText.length());
                    }
                }

                ImageButton btnClose = findViewById(R.id.btnCloseEmbeddedChat);
                ImageButton btnB = findViewById(R.id.btnBack);
                boolean isEmb = false;
                try {
                    isEmb = androidx.window.embedding.ActivityEmbeddingController.getInstance(this).isActivityEmbedded(this);
                } catch (Exception ignored) {}
                if (isEmb && btnClose != null && btnB != null) {
                    btnB.setVisibility(View.GONE);
                    btnClose.setVisibility(View.VISIBLE);
                    btnClose.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
                }

                reloadMessagesFromHistory();
                sendReadReceiptsForUnreadMessages();

                SharedPreferences spMediaRecord = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                isVideoNoteMode = spMediaRecord.getBoolean("chat_media_record_mode_is_video", false);
                if (btnVoiceVideoNote != null) {
                    btnVoiceVideoNote.setImageResource(isVideoNoteMode ? R.drawable.ic_camera : ColorAccentManager.getMicIconRes(this));
                }
                updateActionButtonsVisibility(false);

                if (isNotesChat() || isConnectionActive()) {
                    isRemoteUserOnline = true;
                    stopAnimatingStatus();
                    if (!isNotesChat()) {
                        setStatusWithAnimation("В сети", R.color.prime_success);
                    }
                    updateInputVisibility(true);
                } else {
                    updateInputVisibility(false);
                    updateOfflineLastSeenStatus();
                }

                try {
                    String json = ChatHistoryManager.getPersistedChatsJson(this);
                    JSONArray array = new JSONArray(json);
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject obj = array.getJSONObject(i);
                        String name = obj.optString("name", "");
                        String id = obj.optString("id", "");
                        if ((targetUsername != null && targetUsername.equalsIgnoreCase(name)) ||
                            (deviceAddress != null && deviceAddress.equalsIgnoreCase(id))) {
                            obj.put("unreadCount", 0);
                        }
                    }
                    sharedPrefs.edit().putString(ChatHistoryManager.getPersistedChatsKey(this), array.toString()).apply();
                    ChatListNotifier.INSTANCE.notifyChanged();
                } catch (Exception ignored) {}
            }
        } catch (Throwable e) {
            Log.e("LockScreenLaunch", "Crash in onNewIntent of ChatPersonActivity", e);
        }
    }

    private void applyAccentToChatUi() {
        int accentColor = ColorAccentManager.getCurrentAccentColor(this);
        ColorStateList colorStateList = ColorStateList.valueOf(accentColor);

        if (btnSend != null) btnSend.setImageTintList(colorStateList);
        if (btnVoiceVideoNote != null) btnVoiceVideoNote.setImageTintList(colorStateList);
        if (btnAttach != null) btnAttach.setImageTintList(colorStateList);

        ProgressBar pbIsland = findViewById(R.id.pbVideoIslandProgress);
        if (pbIsland != null) {
            pbIsland.setProgressTintList(colorStateList);
        }

        if (pbSendingProgress != null) {
            pbSendingProgress.setIndicatorColor(accentColor);
            pbSendingProgress.setWaterColor(accentColor);
        }
        if (pbSendingProgressTrack != null) {
            pbSendingProgressTrack.setProgressTintList(colorStateList);
        }
        if (tvSendingProgressPercent != null) {
            tvSendingProgressPercent.setTextColor(accentColor);
        }

        TextView tvIslandSpeed = findViewById(R.id.btnVideoIslandSpeed);
        if (tvIslandSpeed != null) tvIslandSpeed.setTextColor(accentColor);

        ImageButton btnIslandSend = findViewById(R.id.btnVideoRecordSend);
        if (btnIslandSend != null) btnIslandSend.setImageTintList(colorStateList);

        // Pinned, Reply, Edit bars dynamic accent
        TextView tvPinnedTitle = findViewById(R.id.tvPinnedMessageTitle);
        if (tvPinnedTitle != null) tvPinnedTitle.setTextColor(accentColor);
        ImageView ivPinnedIcon = findViewById(R.id.ivPinnedMessageIcon);
        if (ivPinnedIcon != null) ivPinnedIcon.setImageTintList(colorStateList);

        TextView tvReplyTitle = findViewById(R.id.tvReplyBarTitle);
        if (tvReplyTitle != null) tvReplyTitle.setTextColor(accentColor);
        ImageView ivReplyIcon = findViewById(R.id.ivReplyBarIcon);
        if (ivReplyIcon != null) ivReplyIcon.setImageTintList(colorStateList);

        TextView tvEditTitle = findViewById(R.id.tvEditBarTitle);
        if (tvEditTitle != null) tvEditTitle.setTextColor(accentColor);
        ImageView ivEditIcon = findViewById(R.id.ivEditIcon);
        if (ivEditIcon != null) ivEditIcon.setImageTintList(colorStateList);

        // Scroll down floating blur button icon
        ImageView ivScrollDown = findViewById(R.id.ivScrollToBottom);
        if (ivScrollDown != null) ivScrollDown.setImageTintList(colorStateList);

        // Input island buttons
        ImageButton btnEmoji = findViewById(R.id.btnEmojiToggle);
        if (btnEmoji != null) btnEmoji.setImageTintList(colorStateList);
        ImageButton btnFormat = findViewById(R.id.btnFormat);
        if (btnFormat != null) btnFormat.setImageTintList(colorStateList);
        ImageButton btnVoiceSend = findViewById(R.id.btnVoiceRecordSend);
        if (btnVoiceSend != null) btnVoiceSend.setImageTintList(colorStateList);

        // In-chat search bar panel icons and filter chips
        ImageView ivSearch = findViewById(R.id.ivInChatSearchIcon);
        if (ivSearch != null) ivSearch.setImageTintList(colorStateList);
        ImageButton btnSearchMoments = findViewById(R.id.btnInChatSearchMoments);
        if (btnSearchMoments != null) btnSearchMoments.setImageTintList(colorStateList);
        refreshInChatSearchFilterChips();
        if (isNotesChat()) {
            refreshNotesFilterChips();
            styleNotesEmptyState();
        }

        // Music playback island
        TextView tvMusicTime = findViewById(R.id.tvMusicIslandTime);
        if (tvMusicTime != null) tvMusicTime.setTextColor(accentColor);
        ProgressBar pbMusic = findViewById(R.id.pbMusicIslandProgress);
        if (pbMusic != null) pbMusic.setProgressTintList(colorStateList);

        // Video record panels (sliders & buttons)
        com.google.android.material.slider.RangeSlider sliderTrim = findViewById(R.id.sliderVideoTrim);
        if (sliderTrim != null) {
            sliderTrim.setThumbTintList(colorStateList);
            sliderTrim.setTrackActiveTintList(colorStateList);
        }
        com.google.android.material.slider.Slider sliderZoom = findViewById(R.id.sliderVideoZoom);
        if (sliderZoom != null) {
            sliderZoom.setThumbTintList(colorStateList);
            sliderZoom.setTrackActiveTintList(colorStateList);
        }
        ImageButton btnVideoFinish = findViewById(R.id.btnVideoRecordFinishLocked);
        if (btnVideoFinish != null) btnVideoFinish.setImageTintList(colorStateList);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isNotesChat() && !isCleanStartRequested && (
                isChatDeleted ||
                (targetUsername != null && ChatHistoryManager.isChatDeletedTombstone(this, targetUsername)) ||
                (deviceAddress != null && !deviceAddress.isEmpty() && ChatHistoryManager.isChatDeletedTombstone(this, deviceAddress))
        )) {
            isChatDeleted = true;
            closeAttachmentPanel();
            finish();
            return;
        }
        setChatBlurAutoUpdate(true);
        refreshCachedChatPreferences(getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE));
        boolean wasSubActivity = isOpeningSubActivity;
        boolean isInitialResume = skipInitialResumeReload;
        skipInitialResumeReload = false;
        isOpeningSubActivity = false;

        if (!wasSubActivity) {
            if (chatAdapter != null) {
                chatAdapter.invalidateAppearanceCache(false);
            }
            applyAccentToChatUi();
            applyChatUiCornerRadius();
        }
        PrimeMusicManager.INSTANCE.addListener(this);
        updateMusicIslandUI(PrimeMusicManager.INSTANCE.getCurrentTrack());
        isActivityForeground = true;
        activeChatPersonAddress = deviceAddress;
        activeChatPersonName = targetUsername;
        PrimeApplication.currentActiveChatAddress = deviceAddress;
        PrimeApplication.currentActiveChatName = targetUsername;
        if (!isInitialResume && !wasSubActivity) {
            setupPinnedMessageBar();
        }

        if (companionPacketListener == null) {
            companionPacketListener = (type, payload) -> {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        boolean isDesktop = isRemoteDesktop
                                || "PrimeDesktop".equalsIgnoreCase(deviceAddress)
                                || "PrimeDesktop".equalsIgnoreCase(targetUsername)
                                || (deviceAddress != null && (deviceAddress.contains(".") || deviceAddress.startsWith("ip_")))
                                || AvatarManager.isDesktopContact(ChatPersonActivity.this, targetUsername, deviceAddress);
                        if (isDesktop) {
                            isRemoteDesktop = true;
                            ensureOnlineStateAndInputVisible();
                            processReceivedPacket(type, payload);
                        }
                    }
                });
                return kotlin.Unit.INSTANCE;
            };
        }
        PrimeCompanionServer.addPacketListener(companionPacketListener);

        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            filter.addAction("com.messenger.prime.DISCONNECT_REQUESTED");
            filter.addAction("com.messenger.prime.AVATAR_CHANGED");
            filter.addAction(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED);
            filter.addAction("com.messenger.prime.ANIMATIONS_TOGGLED");
            filter.addAction("com.messenger.prime.NAME_CHANGED");
            filter.addAction("com.messenger.prime.ACCENT_CHANGED");
            filter.addAction("com.messenger.prime.THEME_CHANGED");
            filter.addAction(ChatBubbleStyleManager.ACTION_BUBBLE_RADIUS_CHANGED);
            filter.addAction(ChatBubbleStyleManager.ACTION_BUBBLE_STYLE_CHANGED);
            filter.addAction("com.messenger.prime.AVATAR_RADIUS_CHANGED");
            filter.addAction("com.messenger.prime.WALLPAPER_CHANGED");
            ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
        } catch (Exception ignored) {}

        if (wasSubActivity) {
            sendActivityState("IDLE");
        } else {
            sendPresenceUpdate(true);
        }

        BluetoothConnectionManager.getInstance().setCallback(this);

        connectionCheckHandler.removeCallbacks(connectionCheckRunnable);
        connectionCheckHandler.post(connectionCheckRunnable);

        if (!isInitialResume && !wasSubActivity) {
            reloadLocalProfileFromSettings();
        }

        if (!wasSubActivity) {
            MaterialShapesWallpaperView vWallpaper = findViewById(R.id.vWallpaperBackground);
            if (vWallpaper != null) {
                vWallpaper.setContactKey(targetUsername);
                vWallpaper.refreshWallpaper();
            }
        }

        boolean connectedNow = isConnectionActive();
        if (isNotesChat()) {
            updateInputVisibility(true);
            setOnlineStatusIndicator(false);
        } else if (connectedNow) {
            saveLastSeenTimestamp();
            updateInputVisibility(true);
            sendLocalAvatar(false);
            sendLocalCover(false);
            setOnlineStatusIndicator(true);
        } else {
            updateOfflineLastSeenStatus();
            updateInputVisibility(false);
            if (!isManuallyDisconnected && !isReaderMode()) {
                autoRetryHandler.removeCallbacks(autoRetryRunnable);
                startPrimeConnection(true);
            }
            setOnlineStatusIndicator(false);
        }

        if ((!isInitialResume && !wasSubActivity) || needsHistoryReloadOnResume) {
            needsHistoryReloadOnResume = false;
            reloadMessagesFromHistory();
        }
        updateActionButtonsVisibility(false);
        ChatHistoryManager.clearUnreadCountInPersistedChats(this, targetUsername);
        if (deviceAddress != null) {
            ChatHistoryManager.clearUnreadCountInPersistedChats(this, deviceAddress);
        }
        PrimeNotification.cancelNotificationForUser(this, targetUsername, deviceAddress);
        PrimeNotification.INSTANCE.cancelSendingProgressNotification(this);
        AvatarFrameLayout headerFrame = findViewById(R.id.avatarFrameChatHeader);
        if (headerFrame != null && !isNotesChat()) {
            String peerFrame = AccountManager.getPeerAvatarFrame(this, targetUsername, deviceAddress);
            AvatarFrameHelper.applyPeerAvatarFrame(headerFrame, this, peerFrame, 1.5f);
        }
        ChatListNotifier.INSTANCE.notifyChanged();
        maybeClaimBackgroundVideoNote();
    }

    private void reloadLocalProfileFromSettings() {
        try {
            SharedPreferences sharedPreferences = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
            String currentUser = sharedPreferences.getString("current_user", "");
            String myDisplayName = sharedPreferences.getString("my_local_name", null);
            if (myDisplayName == null || myDisplayName.isEmpty()) {
                myDisplayName = sharedPreferences.getString("current_user_name", null);
            }
            if (myDisplayName == null || myDisplayName.isEmpty()) {
                myDisplayName = sharedPreferences.getString(currentUser + "_name", currentUser);
            }
            localUsername = (myDisplayName != null && !myDisplayName.isEmpty()) ? myDisplayName : "Пользователь";
            if (chatAdapter != null) {
                chatAdapter.setLocalUsername(localUsername);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to reload local profile from settings", e);
        }
    }

    @Override
    @SuppressLint("MissingPermission")
    protected void onPause() {
        setChatBlurAutoUpdate(false);
        super.onPause();
        AvatarFrameLayout headerFrame = findViewById(R.id.avatarFrameChatHeader);
        if (headerFrame != null) {
            AvatarFrameHelper.stopFrameRotation(headerFrame, false);
        }
        if (videoMessageRecorder != null) {
            videoMessageRecorder.cancelRecording();
        }
        isActivityForeground = false;
        activeChatPersonAddress = null;
        activeChatPersonName = null;
        if (Objects.equals(PrimeApplication.currentActiveChatAddress, deviceAddress) ||
            Objects.equals(PrimeApplication.currentActiveChatName, targetUsername)) {
            PrimeApplication.currentActiveChatAddress = null;
            PrimeApplication.currentActiveChatName = null;
        }
        if (bluetoothAdapter != null) {
            try {
                bluetoothAdapter.cancelDiscovery();
            } catch (Exception ignored) {}
        }
        try {
            unregisterReceiver(screenReceiver);
        } catch (Exception ignored) {}

        if (companionPacketListener != null) {
            PrimeCompanionServer.removePacketListener(companionPacketListener);
        }

        senderTypingHandler.removeCallbacks(stopSenderTypingRunnable);
        autoRetryHandler.removeCallbacks(autoRetryRunnable);
        connectionCheckHandler.removeCallbacks(connectionCheckRunnable);
        if ("TYPING".equalsIgnoreCase(myLocalActivityState)) {
            sendActivityState("IDLE");
        }

        if (!isOpeningSubActivity) {
            sendPresenceUpdate(false);
        }

        if (!isChatDeleted) {
            if (etMessage != null) {
                ChatHistoryManager.saveDraft(this, targetUsername, etMessage.getText().toString());
            }
            saveLastMessageToChatList(null);
        }
        BluetoothConnectionManager.getInstance().removeCallback(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        BluetoothConnectionManager.getInstance().removeCallback(this);
        lastSeenHandler.removeCallbacks(lastSeenRunnable);
    }

    private void updateEmbeddedCloseButton() {
        ImageButton btnClose = findViewById(R.id.btnCloseEmbeddedChat);
        ImageButton btnB = findViewById(R.id.btnBack);
        boolean isEmb = false;
        try {
            isEmb = androidx.window.embedding.ActivityEmbeddingController.getInstance(this).isActivityEmbedded(this);
        } catch (Exception ignored) {}
        if (isEmb && btnClose != null) {
            if (btnB != null) btnB.setVisibility(View.GONE);
            btnClose.setVisibility(View.VISIBLE);
            btnClose.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        } else {
            if (btnB != null) {
                btnB.setVisibility(View.VISIBLE);
                btnB.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
            }
            if (btnClose != null) btnClose.setVisibility(View.GONE);
        }
    }

    private int getPhotoGridSpanCount() {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        if (widthDp >= 720) return 5;
        if (widthDp >= 480) return 4;
        return 3;
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        PrimeTransitions.enforceOpaqueWindowIfSplitOrTablet(this);
        updateEmbeddedCloseButton();
        int photoSpan = getPhotoGridSpanCount();
        if (rvGalleryGrid != null && rvGalleryGrid.getLayoutManager() instanceof GridLayoutManager) {
            GridLayoutManager gm = (GridLayoutManager) rvGalleryGrid.getLayoutManager();
            if (gm.getSpanCount() != photoSpan) gm.setSpanCount(photoSpan);
        }
        if (rvFilesGrid != null && rvFilesGrid.getLayoutManager() instanceof GridLayoutManager) {
            GridLayoutManager gm = (GridLayoutManager) rvFilesGrid.getLayoutManager();
            if (gm.getSpanCount() != photoSpan) gm.setSpanCount(photoSpan);
        }
        if (attachmentDialog != null && attachmentDialog.isShowing()) {
            applyAttachmentPanelAppearance();
        }
        View chatRoot = findViewById(R.id.chatRoot);
        if (chatRoot != null) {
            applyAdaptiveTabletChatLayout(chatRoot);
            chatRoot.post(() -> {
                applyAdaptiveTabletChatLayout(chatRoot);
                updateMessageListPadding();
            });
        }
    }

    private void applyAdaptiveTabletChatLayout(@androidx.annotation.Nullable View chatRoot) {
        if (chatRoot == null) return;
        float density = getResources().getDisplayMetrics().density;
        int rawWidth = chatRoot.getWidth() > 0 ? chatRoot.getWidth() : getResources().getDisplayMetrics().widthPixels;
        int availWidth = Math.max(0, rawWidth - chatRoot.getPaddingLeft() - chatRoot.getPaddingRight());
        boolean isWideStandalone = availWidth >= (int) (840f * density) && !PrimeTransitions.isEmbedded(this);
        int maxChromeWidth = isWideStandalone ? (int) (820f * density) : androidx.constraintlayout.widget.ConstraintSet.UNSET;

        int[] chromeIds = new int[]{
                R.id.layoutHeader,
                R.id.layoutTopBannersStack,
                R.id.layoutActionIsland,
                R.id.bottomContainer
        };
        for (int id : chromeIds) {
            View target = findViewById(id);
            if (target != null && target.getLayoutParams() instanceof androidx.constraintlayout.widget.ConstraintLayout.LayoutParams) {
                androidx.constraintlayout.widget.ConstraintLayout.LayoutParams lp =
                        (androidx.constraintlayout.widget.ConstraintLayout.LayoutParams) target.getLayoutParams();
                if (lp.matchConstraintMaxWidth != maxChromeWidth) {
                    lp.matchConstraintMaxWidth = maxChromeWidth;
                    target.setLayoutParams(lp);
                }
            }
        }

        if (rvMessages != null) {
            int baseSidePad = (int) (8f * density);
            int extraSidePad = isWideStandalone ? Math.max(0, (availWidth - (int) (840f * density)) / 2) : 0;
            int targetSidePad = baseSidePad + extraSidePad;
            if (rvMessages.getPaddingLeft() != targetSidePad || rvMessages.getPaddingRight() != targetSidePad) {
                rvMessages.setPadding(
                        targetSidePad,
                        rvMessages.getPaddingTop(),
                        targetSidePad,
                        rvMessages.getPaddingBottom()
                );
            }
        }
    }

    private void setChatBlurAutoUpdate(boolean enabled) {
        boolean isNoBlock = "no_block".equals(cachedHeaderStyle);
        int[] blurIds = new int[]{
                R.id.layoutHeaderBackIsland,
                R.id.layoutHeaderInfoIsland,
                R.id.layoutHeaderNotesIsland,
                R.id.blurInputEt,
                R.id.blurInputAttach,
                R.id.blurInputSend,
                R.id.layoutActionIsland,
                R.id.layoutPinnedMessageBar,
                R.id.layoutInChatSearchBar,
                R.id.layoutReplyBar,
                R.id.layoutEditBar,
                R.id.layoutMusicIsland,
                R.id.layoutVideoNoteIsland,
                R.id.blurEmojiPanel,
                R.id.blurFloatingDate,
                R.id.fabScrollToBottom,
                R.id.layoutSwipeRightIndicator,
                R.id.layoutVideoCenterControls
        };
        for (int id : blurIds) {
            if (isNoBlock && (id == R.id.layoutHeaderBackIsland || id == R.id.layoutHeaderInfoIsland)) {
                continue;
            }
            View v = findViewById(id);
            if (v != null) {
                BlurViewKt.setBlurAutoUpdateSafe(v, enabled && v.getVisibility() == View.VISIBLE);
            }
        }
        View hsvFilterBar = findViewById(R.id.hsvNotesFilterBar);
        boolean notesChipsVisible = enabled && isNotesChat() && hsvFilterBar != null && hsvFilterBar.getVisibility() == View.VISIBLE;
        for (eightbitlab.com.blurview.BlurView chipBlur : notesFilterBlurViews.values()) {
            if (chipBlur != null) {
                BlurViewKt.setBlurAutoUpdateSafe(chipBlur, notesChipsVisible);
            }
        }
        View pullCard = findViewById(R.id.blurPullIndicatorCard);
        if (pullCard != null) {
            boolean pullVisible = enabled && layoutPullIndicator != null && layoutPullIndicator.getVisibility() == View.VISIBLE;
            BlurViewKt.setBlurAutoUpdateSafe(pullCard, pullVisible);
        }
    }

    private final Handler lastSeenHandler = new Handler(Looper.getMainLooper());
    private final Runnable lastSeenRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isConnectionActive()) {
                updateOfflineLastSeenStatus();
                lastSeenHandler.postDelayed(this, 30000);
            }
        }
    };

    private void saveLastSeenTimestamp() {
        if (targetUsername == null || targetUsername.isEmpty()) return;
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        sp.edit().putLong("last_seen_" + targetUsername, System.currentTimeMillis()).apply();
    }

    private void saveCustomLastSeenTimestamp(long ts) {
        if (targetUsername == null || targetUsername.isEmpty()) return;
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        sp.edit().putLong("last_seen_" + targetUsername, ts).apply();
    }

    private void updateOfflineLastSeenStatus() {
        if (isNotesChat()) {
            setStatusWithAnimation("Личное пространство", R.color.prime_brand);
            return;
        }
        if (targetUsername == null || targetUsername.isEmpty()) return;
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        long lastSeenTs = sp.getLong("last_seen_" + targetUsername, 0L);
        updateOfflineLastSeenStatus(lastSeenTs);
    }

    private void updateOfflineLastSeenStatus(long ts) {
        if (isNotesChat()) {
            setStatusWithAnimation("Личное пространство", R.color.prime_brand);
            return;
        }
        if (targetUsername == null || targetUsername.isEmpty()) return;
        String lastSeenStr = formatLastSeen(ts);
        setStatusWithAnimation(lastSeenStr, R.color.prime_text_secondary);
    }

    public static String formatLastSeen(long timestamp) {
        if (timestamp <= 0) return "Не в сети";
        long now = System.currentTimeMillis();
        long diffMs = now - timestamp;
        if (diffMs < 0) diffMs = 0;
        
        long diffMin = diffMs / (1000 * 60);
        long diffHours = diffMin / 60;

        if (diffMin < 1) {
            return "Был(а) в сети только что";
        } else if (diffMin < 60) {
            return "Был(а) в сети " + diffMin + " мин. назад";
        } else if (diffHours < 24) {
            return "Был(а) в сети " + diffHours + " ч. назад";
        } else {
            return "Был(а) в сети " + DATE_TIME_FORMATTER.get().format(new Date(timestamp));
        }
    }

    private void applyAndSendReaction(ChatMessage message, String reaction) {
        if (message == null || message.getMessageId() == null) return;

        String msgId = message.getMessageId();

        // If local user already placed this exact reaction, toggle it off
        String existingReaction = message.getReactionForUser(localUsername);
        if (reaction != null && reaction.equalsIgnoreCase(existingReaction)) {
            reaction = null;
        }

        message.setReactionForUser(localUsername, reaction);
        chatAdapter.updateMessageReactionById(msgId, reaction, localUsername);

        if (isConnectionActive()) {
            String payloadStr = msgId + ":::" + (reaction != null ? reaction : "REMOVE") + ":::" + localUsername;
            sendPacket(TYPE_REACTION, payloadStr.getBytes(StandardCharsets.UTF_8));
        }

        ChatHistoryManager.saveMessage(this, targetUsername, message);
    }

    private void updateConnectionStateInAdapter() {
        if (chatAdapter != null) {
            boolean active = isConnectionActive();
            chatAdapter.setConnectionActive(active);
        }
    }

    private void disconnectCurrentChat() {
        isManuallyDisconnected = true;
        autoRetryHandler.removeCallbacks(autoRetryRunnable);
        connectTimeoutHandler.removeCallbacks(connectTimeoutRunnable);

        try {
            sendPacket(TYPE_DISCONNECT, "DISCONNECT".getBytes(StandardCharsets.UTF_8));
            Thread.sleep(80);
        } catch (Exception ignored) {}

        BluetoothConnectionManager.getInstance().disconnect(resolveTargetAddress());

        hideSoftKeyboard();
        closeAttachmentPanel();
        clearPendingAttachment();

        saveLastMessageToChatList(null, MessageStatus.NONE, false, "OFFLINE");
        updateInputVisibility(false);
        stopAnimatingStatus();
        updateOfflineLastSeenStatus();
        setOnlineStatusIndicator(false);
        updateConnectionStateInAdapter();

        PrimeNotification.INSTANCE.show(this, "Соединение отключено", null);
    }

    private void enterEditMode(ChatMessage message, int position) {
        if (message == null || message.getMessageId() == null) return;
        if (message.isSticker() || message.isVoiceMessage() || message.isVideoNote()
                || message.getMessageType() == ChatMessage.MessageType.VOICE) {
            PrimeNotification.INSTANCE.show(this, "Этот тип сообщения нельзя редактировать", null);
            return;
        }
        closeAttachmentPanel();
        if (message.isRichFormatted()) {
            isEditMode = true;
            updateBackCallbackState();
            editingMessageId = message.getMessageId();
            editingOriginalMessage = message;
            editingOriginalAttachmentKeys.clear();
            editingOriginalMultiStyle = null;
            openRichEditor(message.getText());
            return;
        }
        clearPendingAttachment();
        isEditMode = true;
        updateBackCallbackState();
        editingMessageId = message.getMessageId();
        editingOriginalMessage = message;
        sendActivityState("TYPING");

        PendingAttachment initialPending = buildPendingAttachmentFromMessage(message);
        editingOriginalAttachmentKeys.clear();
        if (initialPending != null && initialPending.items != null && !initialPending.items.isEmpty()) {
            editingOriginalAttachmentKeys.addAll(buildAttachmentSnapshotKeys(initialPending.items));
            editingOriginalMultiStyle = initialPending.items.size() > 1 ? initialPending.getEffectiveMediaStyle() : null;
            this.currentPendingAttachment = initialPending;
            showPendingAttachmentBar(initialPending);
        } else {
            editingOriginalMultiStyle = null;
        }

        String editableText = ChatAdapter.hasDisplayableMessageText(message) ? message.getText() : "";
        if (editableText == null) editableText = "";

        if (etMessage != null) {
            etMessage.setText(editableText);
            etMessage.setSelection(etMessage.getText().length());
            etMessage.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(etMessage, InputMethodManager.SHOW_IMPLICIT);
            }
        }

        if (btnCancelEdit != null) btnCancelEdit.setVisibility(View.GONE);
        if (btnAttach != null) btnAttach.setVisibility(View.VISIBLE);

        if (layoutEditBar != null) {
            TextView tvEditBarTitle = findViewById(R.id.tvEditBarTitle);
            if (tvEditBarTitle != null) {
                if (!editableText.isEmpty()) {
                    tvEditBarTitle.setText(editableText);
                } else if (message.hasAttachment()) {
                    tvEditBarTitle.setText("Редактирование: " + ChatMessage.getSummaryDescription(message));
                } else {
                    tvEditBarTitle.setText("Редактирование сообщения");
                }
            }
            ChatAnimationHelper.animateReplyBarShow(layoutEditBar, tvEditBarTitle, null, btnCloseEditBar);
        }
        updateActionButtonsVisibility(true);
        updateActionIslandVisibility();
    }

    private void exitEditMode() {
        isEditMode = false;
        updateBackCallbackState();
        editingMessageId = null;
        editingOriginalMessage = null;
        editingOriginalAttachmentKeys.clear();
        editingOriginalMultiStyle = null;
        sendActivityState("IDLE");
        clearPendingAttachment();

        if (layoutEditBar != null) {
            ChatAnimationHelper.animateReplyBarHide(layoutEditBar, () -> {
                updateActionIslandVisibility();
                View bc = findViewById(R.id.bottomContainer);
                if (bc != null) bc.post(ChatPersonActivity.this::updateMessageListPadding);
            });
        }

        if (btnCancelEdit != null) btnCancelEdit.setVisibility(View.GONE);
        if (btnAttach != null) btnAttach.setVisibility(View.VISIBLE);

        if (etMessage != null) {
            etMessage.setText("");
        }
        updateActionButtonsVisibility(true);
        updateActionIslandVisibility();
        View bc = findViewById(R.id.bottomContainer);
        if (bc != null) bc.post(this::updateMessageListPadding);
    }

    private PendingAttachment buildPendingAttachmentFromMessage(ChatMessage message) {
        if (message == null || !message.hasAttachment()) return null;
        PendingAttachment pending = new PendingAttachment();
        if (message.isMultiMedia()) {
            List<ChatMessage.MediaItem> mediaList = message.getMediaItems();
            if (mediaList != null) {
                for (ChatMessage.MediaItem mi : mediaList) {
                    if (mi == null || mi.path == null || mi.path.trim().isEmpty()) continue;
                    String path = mi.path.trim();
                    Uri uri = parseMediaOrFileUri(path);
                    long size = resolveLocalFileSize(path, uri);
                    String name = extractDisplayNameFromPath(path, mi.isVideo ? "Видео" : "Фотография");
                    ChatMessage.MessageType mType = mi.isVideo ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE;
                    pending.items.add(new PendingAttachmentItem(uri, path, name, size, mi.isVideo, false, mType, null, mi.durationStr));
                }
            }
            pending.multiMediaStyle = message.getMultiMediaStyle();
        } else {
            String path = message.getImagePath() != null ? message.getImagePath().trim() : "";
            ChatMessage.MessageType detectedType = message.getMessageType();
            if (detectedType == null || detectedType == ChatMessage.MessageType.TEXT) {
                detectedType = ChatMessage.detectSmartMessageType(path, message.getFileName(), null, message.getText(), message.getImageBitmap(), null);
            }
            Uri uri = !path.isEmpty() ? parseMediaOrFileUri(path) : null;
            long size = message.getFileSize() > 0 ? message.getFileSize() : resolveLocalFileSize(path, uri);
            if (detectedType == ChatMessage.MessageType.MUSIC) {
                String musicName = message.getFileName();
                if (musicName == null || musicName.trim().isEmpty()) {
                    String artist = message.getArtistName();
                    String track = message.getTrackTitle();
                    if (artist != null && !artist.isEmpty() && track != null && !track.isEmpty()) {
                        musicName = artist + " - " + track;
                    } else if (track != null && !track.isEmpty()) {
                        musicName = track;
                    } else {
                        musicName = extractDisplayNameFromPath(path, "Аудиозапись");
                    }
                }
                String dur = message.getAudioDuration() != null ? message.getAudioDuration() : "00:00";
                pending.items.add(new PendingAttachmentItem(uri, path, musicName, size, false, true, ChatMessage.MessageType.MUSIC, null, dur));
            } else if (detectedType == ChatMessage.MessageType.FILE) {
                String fileName = (message.getFileName() != null && !message.getFileName().trim().isEmpty())
                        ? message.getFileName().trim()
                        : extractDisplayNameFromPath(path, "Файл");
                pending.items.add(new PendingAttachmentItem(uri, path, fileName, size, false, true, ChatMessage.MessageType.FILE, null, null));
            } else if (detectedType == ChatMessage.MessageType.VIDEO) {
                String vidName = (message.getFileName() != null && !message.getFileName().trim().isEmpty())
                        ? message.getFileName().trim()
                        : extractDisplayNameFromPath(path, "Видео");
                String dur = message.getVideoDuration() != null ? message.getVideoDuration() : "00:00";
                pending.items.add(new PendingAttachmentItem(uri, path, vidName, size, true, false, ChatMessage.MessageType.VIDEO, message.getImageBitmap(), dur));
            } else if (!path.isEmpty() || message.getImageBitmap() != null) {
                String imgName = (message.getFileName() != null && !message.getFileName().trim().isEmpty())
                        ? message.getFileName().trim()
                        : extractDisplayNameFromPath(path, "Фотография");
                pending.items.add(new PendingAttachmentItem(uri, path, imgName, size, false, false, ChatMessage.MessageType.IMAGE, message.getImageBitmap(), null));
            }
        }
        return pending.items.isEmpty() ? null : pending;
    }

    private Uri parseMediaOrFileUri(String path) {
        if (path == null || path.trim().isEmpty()) return null;
        String clean = path.trim();
        if (clean.startsWith("content://") || clean.startsWith("file://") || clean.startsWith("http://") || clean.startsWith("https://")) {
            return Uri.parse(clean);
        }
        return Uri.fromFile(new File(clean));
    }

    private long resolveLocalFileSize(String path, Uri uri) {
        if (path != null && !path.trim().isEmpty() && !path.startsWith("content://")) {
            String clean = path.startsWith("file://") ? path.substring(7) : path;
            File f = new File(clean);
            if (f.exists() && f.isFile()) return f.length();
        }
        return uri != null ? getFileSizeFromUri(uri) : 0L;
    }

    private String extractDisplayNameFromPath(String path, String fallback) {
        if (path == null || path.trim().isEmpty()) return fallback;
        String clean = path.trim();
        int q = clean.indexOf('?');
        if (q != -1) clean = clean.substring(0, q);
        int slash = clean.lastIndexOf('/');
        if (slash != -1 && slash + 1 < clean.length()) {
            return clean.substring(slash + 1);
        }
        return fallback;
    }

    private List<String> buildAttachmentSnapshotKeys(List<PendingAttachmentItem> items) {
        List<String> keys = new ArrayList<>();
        if (items == null) return keys;
        for (PendingAttachmentItem item : items) {
            if (item == null) continue;
            String p = item.path != null && !item.path.isEmpty()
                    ? item.path
                    : (item.uri != null ? item.uri.toString() : "");
            keys.add((item.messageType != null ? item.messageType.name() : "")
                    + "|" + p + "|" + item.size + "|" + (item.durationStr != null ? item.durationStr : ""));
        }
        return keys;
    }

    private String copyPendingItemToLocalFile(PendingAttachmentItem item, long timestamp, int index, String prefix) {
        if (item == null) return null;
        String existingPath = getCleanFilePath(item.path, item.uri);
        if (existingPath != null && !existingPath.startsWith("content://")) {
            File f = new File(existingPath);
            if (f.exists() && f.isFile() && f.length() > 0) {
                return f.getAbsolutePath();
            }
        }
        String rawName = item.name != null && !item.name.trim().isEmpty() ? item.name.trim() : "attachment";
        String safeFileName = rawName.replaceAll("[\\\\/:*?\"<>|]", "_");
        File outFile = new File(getFilesDir(), prefix + timestamp + "_" + index + "_" + safeFileName);
        try (InputStream is = openPendingInputStream(item)) {
            if (is != null) {
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[16384];
                    int len;
                    while ((len = is.read(buf)) > 0) {
                        fos.write(buf, 0, len);
                    }
                    fos.flush();
                }
                if (outFile.exists() && outFile.length() > 0) {
                    return outFile.getAbsolutePath();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to materialize attachment for edit", e);
        }
        return item.path != null ? item.path : (item.uri != null ? item.uri.toString() : null);
    }

    private void commitEditedMessage(String text) {
        if (!isEditMode || editingMessageId == null) return;
        boolean hasPending = currentPendingAttachment != null
                && currentPendingAttachment.items != null
                && !currentPendingAttachment.items.isEmpty();

        if (text.isEmpty() && !hasPending) {
            PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Добавьте текст или вложение", null);
            return;
        }

        List<PendingAttachmentItem> snapshotItems = hasPending ? new ArrayList<>(currentPendingAttachment.items) : new ArrayList<>();
        List<String> currentKeys = buildAttachmentSnapshotKeys(snapshotItems);
        String currentStyle = (hasPending && snapshotItems.size() > 1) ? currentPendingAttachment.getEffectiveMediaStyle() : null;
        boolean attachmentsUnchanged = currentKeys.equals(editingOriginalAttachmentKeys)
                && Objects.equals(currentStyle, editingOriginalMultiStyle);

        final String editId = editingMessageId;
        final ChatMessage orig = editingOriginalMessage;
        final boolean isNotes = isNotesChat();

        if (attachmentsUnchanged) {
            if (!isNotes) {
                String payloadStr = editId + ":::" + text;
                byte[] payloadBytes = payloadStr.getBytes(StandardCharsets.UTF_8);
                if (isConnectionActive()) {
                    sendPacket(TYPE_EDIT, payloadBytes);
                } else {
                    pendingMessageQueue.add(new PendingMessage(TYPE_EDIT, payloadBytes));
                }
            }

            if (chatAdapter != null) {
                chatAdapter.updateMessageTextById(editId, text);
            }
            syncNotesMessageTextInMemory(editId, text);
            ChatHistoryManager.updateMessageText(ChatPersonActivity.this, targetUsername, editId, text);
            ChatMessage newLast = getLastEffectiveChatMessage();
            String pinText = isNotes ? NotesHelper.formatChecklistSummary(text)
                    : (newLast != null && Objects.equals(editId, newLast.getMessageId())
                        ? ChatMessage.getSummaryDescription(newLast)
                        : (!text.isEmpty() ? text : (orig != null ? ChatMessage.getSummaryDescription(orig) : "")));
            ChatHistoryManager.updatePinnedMessageText(
                    ChatPersonActivity.this,
                    targetUsername,
                    deviceAddress,
                    editId,
                    pinText
            );
            setupPinnedMessageBar();
            if (newLast != null && Objects.equals(editId, newLast.getMessageId())) {
                saveLastMessageToChatList(isNotes ? NotesHelper.formatNotePreview(newLast) : ChatMessage.getSummaryDescription(newLast));
            }
            if (etMessage != null) etMessage.setText("");
            exitEditMode();
            PrimeNotification.INSTANCE.show(ChatPersonActivity.this, isNotes ? "Заметка изменена" : "Сообщение изменено", null);
            return;
        }

        if (!hasPending) {
            long ts = orig != null ? orig.getTimestamp() : System.currentTimeMillis();
            String timeStr = orig != null && orig.getTime() != null ? orig.getTime() : TIME_FORMATTER.get().format(new Date(ts));
            String sender = orig != null && orig.getSenderLogin() != null ? orig.getSenderLogin() : localUsername;
            boolean outgoing = orig == null || orig.isOutgoing();
            ChatMessage cleared = new ChatMessage(text, timeStr, sender, outgoing, null, ts, null, editId);
            if (orig != null) {
                cleared.setMessageStatus(orig.getMessageStatus());
                cleared.setReplyToMessageId(orig.getReplyToMessageId());
                cleared.setReplyToSender(orig.getReplyToSender());
                cleared.setReplyToText(orig.getReplyToText());
                cleared.setReplyToAttachmentIndex(orig.getReplyToAttachmentIndex());
            } else {
                cleared.setMessageStatus(isNotes ? MessageStatus.NONE : MessageStatus.SENT);
            }
            cleared.setEdited(true);
            cleared.setMessageType(ChatMessage.MessageType.TEXT);
            cleared.setMediaItems(new ArrayList<>());
            cleared.setMultiMediaStyle(null);
            cleared.setFileName(null);
            cleared.setFileSize(0L);
            cleared.setVideoDuration(null);
            cleared.setAudioDuration(null);
            cleared.setTrackTitle(null);
            cleared.setArtistName(null);
            cleared.setStickerPackId(null);
            cleared.setStickerPackName(null);
            cleared.setWaveformChunks(null);

            if (!isNotes) {
                String payloadStr = supportsEditAttachments()
                        ? (editId + ":::" + text + ":::EDIT_CLEAR_ATT:::")
                        : (editId + ":::" + text);
                byte[] payloadBytes = payloadStr.getBytes(StandardCharsets.UTF_8);
                if (isConnectionActive()) {
                    sendPacket(TYPE_EDIT, payloadBytes);
                } else {
                    pendingMessageQueue.add(new PendingMessage(TYPE_EDIT, payloadBytes));
                }
            }

            if (chatAdapter != null) {
                chatAdapter.updateEditedMessage(cleared);
            }
            upsertNotesMessageInMemory(cleared);
            ChatHistoryManager.updateEditedMessage(ChatPersonActivity.this, targetUsername, cleared);
            ChatHistoryManager.updatePinnedMessageText(
                    ChatPersonActivity.this,
                    targetUsername,
                    deviceAddress,
                    editId,
                    isNotes ? NotesHelper.formatChecklistSummary(text) : text
            );
            setupPinnedMessageBar();
            ChatMessage newLast = getLastEffectiveChatMessage();
            if (newLast != null && Objects.equals(editId, newLast.getMessageId())) {
                saveLastMessageToChatList(isNotes ? NotesHelper.formatNotePreview(newLast) : ChatMessage.getSummaryDescription(newLast));
            }
            if (etMessage != null) etMessage.setText("");
            exitEditMode();
            PrimeNotification.INSTANCE.show(ChatPersonActivity.this, isNotes ? "Заметка изменена" : "Сообщение изменено", null);
            return;
        }

        final String chosenMultiStyle = MultiMediaLayoutHelper.resolveMultiLayoutStyle(currentStyle, snapshotItems.size());
        final boolean canSyncRemoteAttachments = !isNotes && supportsEditAttachments();
        if (etMessage != null) etMessage.setText("");
        exitEditMode();
        closeAttachmentPanel();

        runOnIoThread(() -> {
            try {
                long nowTs = System.currentTimeMillis();
                long msgTs = orig != null ? orig.getTimestamp() : nowTs;
                String msgTime = orig != null && orig.getTime() != null ? orig.getTime() : TIME_FORMATTER.get().format(new Date(msgTs));
                String sender = orig != null && orig.getSenderLogin() != null ? orig.getSenderLogin() : localUsername;
                boolean outgoing = orig == null || orig.isOutgoing();

                ChatMessage updatedMsg;
                if (snapshotItems.size() > 1 && areAllMediaPendingItems(snapshotItems)) {
                    List<ChatMessage.MediaItem> chatMediaList = new ArrayList<>();
                    List<byte[]> photoByteList = new ArrayList<>();
                    StringBuilder sizesSb = new StringBuilder();

                    for (int i = 0; i < snapshotItems.size(); i++) {
                        PendingAttachmentItem item = snapshotItems.get(i);
                        if (item == null) continue;
                        String localPath = copyPendingItemToLocalFile(item, nowTs, i, "edit_media_");
                        String durStr = item.durationStr != null ? item.durationStr : "00:00";
                        chatMediaList.add(new ChatMessage.MediaItem(localPath, item.isVideo, durStr));

                        if (canSyncRemoteAttachments) {
                            byte[] b = getBytesFromPending(item);
                            if (b == null) b = new byte[0];
                            photoByteList.add(b);
                            if (sizesSb.length() > 0) sizesSb.append(",");
                            sizesSb.append(item.isVideo ? "1" : "0")
                                    .append("|").append(b.length)
                                    .append("|").append(durStr)
                                    .append("|").append(item.isVideo ? "mp4" : "jpg");
                        }
                    }

                    updatedMsg = new ChatMessage(text, msgTime, sender, outgoing, null, msgTs, null, editId);
                    updatedMsg.setMediaItems(chatMediaList);
                    updatedMsg.setMultiMediaStyle(chosenMultiStyle);
                    updatedMsg.setEdited(true);
                    updatedMsg.refreshSmartMessageType();

                    if (canSyncRemoteAttachments && !chatMediaList.isEmpty()) {
                        StringBuilder headerSb = new StringBuilder();
                        headerSb.append(editId)
                                .append(":::MULTI:")
                                .append(chatMediaList.size())
                                .append(":::")
                                .append(text)
                                .append(":::SIZES:")
                                .append(sizesSb);
                        if (supportsAdaptiveGridLayout()) {
                            headerSb.append(":::LAYOUT:::").append(chosenMultiStyle);
                        }
                        headerSb.append(":::EDIT_MSG:::1:::HEADER_END:::");
                        byte[] headerBytes = headerSb.toString().getBytes(StandardCharsets.UTF_8);
                        int totalLen = headerBytes.length;
                        for (byte[] b : photoByteList) totalLen += b.length;
                        byte[] fullPayload = new byte[totalLen];
                        System.arraycopy(headerBytes, 0, fullPayload, 0, headerBytes.length);
                        int pos = headerBytes.length;
                        for (byte[] b : photoByteList) {
                            System.arraycopy(b, 0, fullPayload, pos, b.length);
                            pos += b.length;
                        }
                        if (isConnectionActive()) {
                            sendPacket(TYPE_PHOTO, fullPayload);
                        } else {
                            pendingMessageQueue.add(new PendingMessage(TYPE_PHOTO, fullPayload));
                        }
                    }
                } else {
                    PendingAttachmentItem item = snapshotItems.get(0);
                    if (item == null) return;
                    if (item.messageType == ChatMessage.MessageType.IMAGE) {
                        byte[] photoBytes = null;
                        Uri targetUri = item.uri != null ? item.uri : parseMediaOrFileUri(item.path);
                        if (targetUri != null) {
                            String uriStr = targetUri.toString().toLowerCase(Locale.US);
                            String mime = tryGetMimeType(targetUri);
                            if (uriStr.endsWith(".gif") || "image/gif".equalsIgnoreCase(mime)
                                    || uriStr.endsWith(".png") || "image/png".equalsIgnoreCase(mime)
                                    || uriStr.endsWith(".webp") || "image/webp".equalsIgnoreCase(mime)) {
                                try (InputStream is = openInputStreamFromUri(targetUri);
                                     ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                                    if (is != null) {
                                        byte[] buf = new byte[8192];
                                        int len;
                                        while ((len = is.read(buf)) != -1) baos.write(buf, 0, len);
                                        photoBytes = baos.toByteArray();
                                    }
                                } catch (Exception ignored) {}
                            }
                        }
                        if (photoBytes == null || photoBytes.length == 0) {
                            photoBytes = getBytesFromPending(item);
                        }
                        if (photoBytes == null) photoBytes = new byte[0];

                        String ext = detectImageExtension(photoBytes);
                        File photoFile = photoBytes.length > 0
                                ? ChatHistoryManager.saveBytesToAtomicFile(ChatPersonActivity.this, "sent_photo_edit_" + nowTs + ext, photoBytes)
                                : null;
                        String savedPath = photoFile != null ? photoFile.getAbsolutePath() : copyPendingItemToLocalFile(item, nowTs, 0, "edit_photo_");
                        Bitmap previewBmp = (!".gif".equals(ext) && photoBytes.length > 0)
                                ? decodeSampledBitmapFromByteArray(photoBytes, 512, 512)
                                : item.thumbnail;

                        updatedMsg = new ChatMessage(text, msgTime, sender, outgoing, previewBmp, msgTs, savedPath, editId);
                        updatedMsg.setMessageType(ChatMessage.MessageType.IMAGE);
                        updatedMsg.setFileName(item.name);
                        updatedMsg.setFileSize(photoBytes.length > 0 ? photoBytes.length : item.size);
                        updatedMsg.setEdited(true);
                        updatedMsg.refreshSmartMessageType();

                        if (canSyncRemoteAttachments && photoBytes.length > 0) {
                            byte[] finalPhotoBytes;
                            if (!text.isEmpty()) {
                                byte[] captionBytes = text.getBytes(StandardCharsets.UTF_8);
                                byte[] magic = "|PRM|".getBytes(StandardCharsets.UTF_8);
                                int capLen = captionBytes.length;
                                finalPhotoBytes = new byte[photoBytes.length + capLen + 4 + magic.length];
                                System.arraycopy(photoBytes, 0, finalPhotoBytes, 0, photoBytes.length);
                                System.arraycopy(captionBytes, 0, finalPhotoBytes, photoBytes.length, capLen);
                                finalPhotoBytes[finalPhotoBytes.length - 9] = (byte) (capLen >> 24);
                                finalPhotoBytes[finalPhotoBytes.length - 8] = (byte) (capLen >> 16);
                                finalPhotoBytes[finalPhotoBytes.length - 7] = (byte) (capLen >> 8);
                                finalPhotoBytes[finalPhotoBytes.length - 6] = (byte) capLen;
                                System.arraycopy(magic, 0, finalPhotoBytes, finalPhotoBytes.length - 5, magic.length);
                            } else {
                                finalPhotoBytes = photoBytes;
                            }
                            byte[] headerBytes = (editId + ":::EDIT_MSG:::").getBytes(StandardCharsets.UTF_8);
                            byte[] fullPayload = new byte[headerBytes.length + finalPhotoBytes.length];
                            System.arraycopy(headerBytes, 0, fullPayload, 0, headerBytes.length);
                            System.arraycopy(finalPhotoBytes, 0, fullPayload, headerBytes.length, finalPhotoBytes.length);
                            if (isConnectionActive()) {
                                sendPacket(TYPE_PHOTO, fullPayload);
                            } else {
                                pendingMessageQueue.add(new PendingMessage(TYPE_PHOTO, fullPayload));
                            }
                        }
                    } else {
                        ChatMessage.MessageType type = item.messageType != null
                                ? item.messageType
                                : ChatMessage.detectSmartMessageType(item.path, item.name, tryGetMimeType(item.uri), text, null, null);
                        boolean isVideo = type == ChatMessage.MessageType.VIDEO;
                        boolean isMusic = type == ChatMessage.MessageType.MUSIC;
                        String fileName = item.name != null && !item.name.trim().isEmpty()
                                ? item.name.trim()
                                : (isMusic ? "audio.mp3" : (isVideo ? "video.mp4" : "file.bin"));
                        String localSavedPath = copyPendingItemToLocalFile(item, nowTs, 0, isMusic ? "edit_music_" : (isVideo ? "edit_video_" : "edit_file_"));
                        long fileSizeBytes = resolveLocalFileSize(localSavedPath, item.uri);
                        if (fileSizeBytes <= 0) fileSizeBytes = item.size;
                        String durStr = item.durationStr != null ? item.durationStr : "00:00";

                        updatedMsg = new ChatMessage(text, msgTime, sender, outgoing, item.thumbnail, msgTs, localSavedPath, editId);
                        updatedMsg.setMessageType(type);
                        updatedMsg.setFileName(fileName);
                        updatedMsg.setFileSize(fileSizeBytes);
                        if (isVideo) updatedMsg.setVideoDuration(durStr);
                        if (isMusic) {
                            updatedMsg.setAudioDuration(durStr);
                            if (fileName.contains(" - ")) {
                                String[] mParts = fileName.split(" - ", 2);
                                updatedMsg.setArtistName(mParts[0].trim());
                                updatedMsg.setTrackTitle(mParts[1].trim());
                            } else {
                                updatedMsg.setTrackTitle(fileName);
                            }
                        }
                        updatedMsg.setEdited(true);
                        updatedMsg.refreshSmartMessageType();

                        if (canSyncRemoteAttachments) {
                            String header = editId + ":::" + fileName + ":::" + fileSizeBytes + ":::" + text
                                    + ":::DURATION:::" + durStr
                                    + ":::IS_VIDEO:::" + (isVideo ? "1" : "0")
                                    + ":::MSG_TYPE:::" + type.name()
                                    + ":::EDIT_MSG:::1:::HEADER_END:::";
                            byte[] headerBytes = header.getBytes(StandardCharsets.UTF_8);
                            if (isConnectionActive() && localSavedPath != null && new File(localSavedPath).exists()) {
                                String targetAddr = resolveTargetAddress();
                                boolean sentViaSocketHolder = BluetoothSocketHolder.streamFilePacket(targetAddr, targetUsername, TYPE_FILE, headerBytes, new File(localSavedPath));
                                if (!sentViaSocketHolder) {
                                    BluetoothConnectionManager.getInstance().streamFilePacket(targetUsername, TYPE_FILE, headerBytes, new File(localSavedPath));
                                }
                            } else {
                                byte[] fileBytes = getBytesFromPending(item);
                                byte[] fullPayload = new byte[headerBytes.length + fileBytes.length];
                                System.arraycopy(headerBytes, 0, fullPayload, 0, headerBytes.length);
                                if (fileBytes.length > 0) {
                                    System.arraycopy(fileBytes, 0, fullPayload, headerBytes.length, fileBytes.length);
                                }
                                if (isConnectionActive()) {
                                    sendPacket(TYPE_FILE, fullPayload);
                                } else {
                                    pendingMessageQueue.add(new PendingMessage(TYPE_FILE, fullPayload));
                                }
                            }
                        }
                    }
                }

                if (orig != null) {
                    updatedMsg.setMessageStatus(orig.getMessageStatus());
                    updatedMsg.setReplyToMessageId(orig.getReplyToMessageId());
                    updatedMsg.setReplyToSender(orig.getReplyToSender());
                    updatedMsg.setReplyToText(orig.getReplyToText());
                    updatedMsg.setReplyToAttachmentIndex(orig.getReplyToAttachmentIndex());
                } else {
                    updatedMsg.setMessageStatus(isNotes ? MessageStatus.NONE : MessageStatus.SENT);
                }

                if (!isNotes && !canSyncRemoteAttachments && (orig == null || !Objects.equals(orig.getText(), text))) {
                    byte[] payloadBytes = (editId + ":::" + text).getBytes(StandardCharsets.UTF_8);
                    if (isConnectionActive()) {
                        sendPacket(TYPE_EDIT, payloadBytes);
                    } else {
                        pendingMessageQueue.add(new PendingMessage(TYPE_EDIT, payloadBytes));
                    }
                }

                final ChatMessage finalUpdated = updatedMsg;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (chatAdapter != null) {
                        chatAdapter.updateEditedMessage(finalUpdated);
                    }
                    upsertNotesMessageInMemory(finalUpdated);
                    ChatHistoryManager.updateEditedMessage(ChatPersonActivity.this, targetUsername, finalUpdated);
                    String summary = isNotes ? NotesHelper.formatNotePreview(finalUpdated) : ChatMessage.getSummaryDescription(finalUpdated);
                    ChatHistoryManager.updatePinnedMessageText(ChatPersonActivity.this, targetUsername, deviceAddress, editId, summary);
                    setupPinnedMessageBar();
                    ChatMessage newLast = getLastEffectiveChatMessage();
                    if (newLast != null && Objects.equals(editId, newLast.getMessageId())) {
                        saveLastMessageToChatList(summary);
                    }
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, isNotes ? "Заметка изменена" : "Сообщение изменено", null);
                });
            } catch (Throwable t) {
                Log.e(TAG, "Failed to commit edited message with attachment", t);
                runOnUiThread(() -> PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Не удалось обновить вложение", null));
            }
        });
    }

    private void applyIncomingEditedMessage(ChatMessage editedMessage) {
        if (editedMessage == null || editedMessage.getMessageId() == null) return;
        editedMessage.setEdited(true);
        editedMessage.refreshSmartMessageType();

        if (chatAdapter != null) {
            ChatMessage existing = chatAdapter.findMessageById(editedMessage.getMessageId());
            if (existing != null) {
                editedMessage.setTimestamp(existing.getTimestamp());
                editedMessage.setMessageStatus(existing.getMessageStatus());
                chatAdapter.updateEditedMessage(editedMessage);
            } else {
                addMessageToUI(editedMessage);
                return;
            }
        }

        upsertNotesMessageInMemory(editedMessage);
        ChatHistoryManager.updateEditedMessage(ChatPersonActivity.this, targetUsername, editedMessage);
        String summary = isNotesChat()
                ? NotesHelper.formatNotePreview(editedMessage)
                : ChatMessage.getSummaryDescription(editedMessage);
        ChatHistoryManager.updatePinnedMessageText(
                ChatPersonActivity.this,
                targetUsername,
                deviceAddress,
                editedMessage.getMessageId(),
                summary
        );
        setupPinnedMessageBar();
        ChatMessage newLast = getLastEffectiveChatMessage();
        if (newLast != null && Objects.equals(editedMessage.getMessageId(), newLast.getMessageId())) {
            saveLastMessageToChatList(summary);
        }
        ChatListNotifier.INSTANCE.notifyChanged();
    }

    private void enterReplyMode(ChatMessage message) {
        if (message == null) return;
        closeAttachmentPanel();
        replyingToMessage = message;
        replyingToText = null;
        replyingToAttachmentIndex = -1;

        if (isEditMode) {
            exitEditMode();
        }

        if (ivReplyBarThumb != null) {
            ivReplyBarThumb.setVisibility(View.GONE);
        }

        if (layoutReplyBar != null) {
            ChatAnimationHelper.animateReplyBarShow(layoutReplyBar, tvReplyBarTitle, tvReplyBarText, btnCloseReplyBar);
        }

        if (tvReplyBarTitle != null) {
            String sender = message.getSenderLogin();
            tvReplyBarTitle.setText("Ответ: " + (sender != null && !sender.isEmpty() ? sender : "Пользователю"));
        }

        if (tvReplyBarText != null) {
            String text = message.getText();
            if (message.isVideoNote() || (text != null && (text.startsWith("VIDEO_NOTE:") || text.startsWith("vn_")))) {
                text = "Видеосообщение";
            }
            tvReplyBarText.setText(text != null && !text.isEmpty() ? text : "Сообщение");
        }

        if (etMessage != null) {
            etMessage.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(etMessage, InputMethodManager.SHOW_IMPLICIT);
            }
        }
        updateActionIslandVisibility();
    }

    private void enterReplyModeForAttachment(ChatMessage message, int attachmentIndex) {
        if (message == null) return;
        List<ChatMessage.MediaItem> items = message.getMediaItems();
        if (items == null || attachmentIndex < 0 || attachmentIndex >= items.size()) {
            enterReplyMode(message);
            return;
        }
        closeAttachmentPanel();
        replyingToMessage = message;
        replyingToAttachmentIndex = attachmentIndex;
        replyingToText = message.getMediaItemSummary(attachmentIndex);

        if (isEditMode) {
            exitEditMode();
        }

        if (ivReplyBarThumb != null) {
            ChatMessage.MediaItem mi = items.get(attachmentIndex);
            if (mi.path != null && !mi.path.isEmpty()) {
                ivReplyBarThumb.setVisibility(View.VISIBLE);
                try {
                    File f = new File(mi.path);
                    if (!f.exists() && !mi.path.contains("://")) {
                        f = new File(getFilesDir(), mi.path);
                    }
                    Uri uri = mi.path.startsWith("content://") || mi.path.startsWith("file://") || mi.path.startsWith("http")
                            ? Uri.parse(mi.path)
                            : Uri.fromFile(f);
                    if (mi.isVideo) {
                        Glide.with(this).asBitmap().load(uri).frame(1000000L).override(96, 96).centerCrop().into(ivReplyBarThumb);
                    } else {
                        Glide.with(this).load(uri).override(96, 96).centerCrop().into(ivReplyBarThumb);
                    }
                } catch (Exception e) {
                    ivReplyBarThumb.setImageResource(mi.isVideo ? R.drawable.ic_video : R.drawable.ic_photo);
                }
            } else {
                ivReplyBarThumb.setVisibility(View.GONE);
            }
        }

        if (layoutReplyBar != null) {
            ChatAnimationHelper.animateReplyBarShow(layoutReplyBar, tvReplyBarTitle, tvReplyBarText, btnCloseReplyBar);
        }

        if (tvReplyBarTitle != null) {
            String sender = message.getSenderLogin();
            tvReplyBarTitle.setText("Ответ: " + (sender != null && !sender.isEmpty() ? sender : "Пользователю"));
        }

        if (tvReplyBarText != null) {
            tvReplyBarText.setText(replyingToText != null && !replyingToText.isEmpty() ? replyingToText : "Вложение");
        }

        if (etMessage != null) {
            etMessage.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(etMessage, InputMethodManager.SHOW_IMPLICIT);
            }
        }
        updateActionIslandVisibility();
    }

    private void enterReplyModeForSelectedText(ChatMessage message, String selectedText) {
        if (message == null || selectedText == null || selectedText.trim().isEmpty()) return;
        closeAttachmentPanel();
        replyingToMessage = message;
        replyingToText = selectedText.trim();
        replyingToAttachmentIndex = -1;

        if (isEditMode) {
            exitEditMode();
        }

        if (ivReplyBarThumb != null) {
            ivReplyBarThumb.setVisibility(View.GONE);
        }

        if (layoutReplyBar != null) {
            ChatAnimationHelper.animateReplyBarShow(layoutReplyBar, tvReplyBarTitle, tvReplyBarText, btnCloseReplyBar);
        }

        if (tvReplyBarTitle != null) {
            String sender = message.getSenderLogin();
            tvReplyBarTitle.setText("Ответ: " + (sender != null && !sender.isEmpty() ? sender : "Пользователю"));
        }

        if (tvReplyBarText != null) {
            tvReplyBarText.setText("\"" + replyingToText + "\"");
        }

        if (etMessage != null) {
            etMessage.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(etMessage, InputMethodManager.SHOW_IMPLICIT);
            }
        }
        updateActionIslandVisibility();
    }

    private void cancelReplyMode() {
        replyingToMessage = null;
        replyingToText = null;
        replyingToAttachmentIndex = -1;
        if (ivReplyBarThumb != null) {
            ivReplyBarThumb.setVisibility(View.GONE);
        }
        if (layoutReplyBar != null) {
            ChatAnimationHelper.animateReplyBarHide(layoutReplyBar, () -> {
                updateActionIslandVisibility();
                View bc = findViewById(R.id.bottomContainer);
                if (bc != null) bc.post(ChatPersonActivity.this::updateMessageListPadding);
            });
        } else {
            updateActionIslandVisibility();
            View bc = findViewById(R.id.bottomContainer);
            if (bc != null) bc.post(this::updateMessageListPadding);
        }
    }

    private void checkAndUpdateMultiDeleteButton() {
        if (chatAdapter == null) return;
        if (btnMultiDelete != null) {
            btnMultiDelete.setVisibility(chatAdapter.hasIncomingSelection() ? View.GONE : View.VISIBLE);
        }
        if (btnMultiReply != null) {
            boolean canReply = isConnectionActive() && chatAdapter.getSingleSelectionTarget() != null;
            btnMultiReply.setVisibility(canReply ? View.VISIBLE : View.GONE);
        }
        List<ChatMessage> selectedForActions = chatAdapter.getSelectedMessagesForActions();
        boolean hasSavable = false;
        boolean hasShareable = false;
        for (ChatMessage m : selectedForActions) {
            if (m == null || m.isSticker()) continue;
            if (m.isMultiMedia() && m.getMediaItems() != null) {
                for (ChatMessage.MediaItem mi : m.getMediaItems()) {
                    if (mi != null && mi.path != null && !mi.path.isEmpty()) {
                        hasSavable = true;
                        hasShareable = true;
                        break;
                    }
                }
            } else if (m.getImagePath() != null && !m.getImagePath().isEmpty()) {
                ChatMessage.MessageType mt = m.getMessageType();
                if (mt == ChatMessage.MessageType.IMAGE || mt == ChatMessage.MessageType.VIDEO || m.isVideoNote()) {
                    hasSavable = true;
                }
                hasShareable = true;
            }
            if (hasSavable && hasShareable) break;
        }
        if (btnMultiSave != null) {
            btnMultiSave.setVisibility(hasSavable ? View.VISIBLE : View.GONE);
        }
        if (btnMultiShare != null) {
            btnMultiShare.setVisibility(hasShareable ? View.VISIBLE : View.GONE);
        }
    }

    private boolean isMultiSelectionModeActive() {
        return isMultiSelectionActive || (chatAdapter != null && chatAdapter.isMultiSelectionMode());
    }

    private void animateInputVisibility(boolean show) {
        if (layoutInput == null) return;
        if (show && isMultiSelectionModeActive()) {
            show = false;
        }
        layoutInput.animate().setListener(null).cancel();
        if (PrimeTransitions.areAnimationsDisabled(this)) {
            if (!show) hideSoftKeyboard();
            layoutInput.setVisibility(show ? View.VISIBLE : View.GONE);
            layoutInput.setTranslationY(0f);
            layoutInput.setAlpha(1f);
            if (show) {
                updateActionButtonsVisibility(false);
            }
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        if (show) {
            if (layoutInput.getVisibility() != View.VISIBLE) {
                layoutInput.setTranslationY(24f * density);
                layoutInput.setAlpha(0f);
            }
            layoutInput.setVisibility(View.VISIBLE);
            updateActionButtonsVisibility(false);
            layoutInput.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(160)
                    .setInterpolator(new FastOutSlowInInterpolator())
                    .withEndAction(() -> {
                        if (isMultiSelectionModeActive()) {
                            layoutInput.setVisibility(View.GONE);
                            layoutInput.setTranslationY(0f);
                        }
                    })
                    .start();
        } else {
            hideSoftKeyboard();
            if (layoutInput.getVisibility() != View.VISIBLE) {
                layoutInput.setVisibility(View.GONE);
                layoutInput.setTranslationY(0f);
                layoutInput.setAlpha(1f);
                return;
            }
            layoutInput.animate()
                    .translationY(24f * density)
                    .alpha(0f)
                    .setDuration(140)
                    .setInterpolator(new AccelerateInterpolator())
                    .withEndAction(() -> {
                        if (isMultiSelectionModeActive()) {
                            layoutInput.setVisibility(View.GONE);
                        }
                        layoutInput.setTranslationY(0f);
                        layoutInput.setAlpha(1f);
                    })
                    .start();
        }
    }

    private void enterMultiSelectionMode() {
        if (isMultiSelectionActive) return;
        isMultiSelectionActive = true;
        updateBackCallbackState();
        if (emojiPanelHelper != null && emojiPanelHelper.isPanelOpen()) {
            emojiPanelHelper.closePanel(false);
        }
        closeAttachmentPanel();
        if (layoutReplyBar != null && layoutReplyBar.getVisibility() == View.VISIBLE) {
            layoutReplyBar.setVisibility(View.GONE);
            BlurViewKt.setBlurAutoUpdateSafe(layoutReplyBar, false);
        }
        if (layoutEditBar != null && layoutEditBar.getVisibility() == View.VISIBLE) {
            layoutEditBar.setVisibility(View.GONE);
            BlurViewKt.setBlurAutoUpdateSafe(layoutEditBar, false);
        }
        if (isNotesChat()) {
            View layoutHeaderNotes = findViewById(R.id.layoutHeaderNotesIsland);
            View spacerHeaderNotes = findViewById(R.id.spacerHeaderNotes);
            View layoutHeaderInfo = findViewById(R.id.layoutHeaderInfoIsland);
            if (layoutHeaderNotes != null) layoutHeaderNotes.setVisibility(View.GONE);
            if (spacerHeaderNotes != null) spacerHeaderNotes.setVisibility(View.GONE);
            if (layoutHeaderInfo != null) layoutHeaderInfo.setVisibility(View.VISIBLE);
        }
        if (tvSelectionCounter != null && chatAdapter != null) {
            tvSelectionCounter.setText(String.valueOf(Math.max(1, chatAdapter.getSelectedItemsCount())));
        }
        animateHeaderBackIsland(true);
        animateHeaderFlip(true);
        checkAndUpdateMultiDeleteButton();
        animateInputVisibility(false);
    }

    private void exitMultiSelectionMode() {
        if (!isMultiSelectionActive) return;
        isMultiSelectionActive = false;
        updateBackCallbackState();
        if (chatAdapter != null) {
            chatAdapter.clearSelection();
        }
        if (replyingToMessage != null && layoutReplyBar != null) {
            layoutReplyBar.setVisibility(View.VISIBLE);
            BlurViewKt.setBlurAutoUpdateSafe(layoutReplyBar, true);
        }
        if (isEditMode && layoutEditBar != null) {
            layoutEditBar.setVisibility(View.VISIBLE);
            BlurViewKt.setBlurAutoUpdateSafe(layoutEditBar, true);
        }
        animateHeaderBackIsland(false);
        if (isNotesChat()) {
            View layoutHeaderInfo = findViewById(R.id.layoutHeaderInfoIsland);
            View layoutHeaderNotes = findViewById(R.id.layoutHeaderNotesIsland);
            View spacerHeaderNotes = findViewById(R.id.spacerHeaderNotes);
            View selectionView = findViewById(R.id.layoutHeaderSelection);
            View normalView = findViewById(R.id.layoutHeaderNormal);
            if (selectionView != null) selectionView.setVisibility(View.GONE);
            if (normalView != null) normalView.setVisibility(View.VISIBLE);
            if (layoutHeaderInfo != null) layoutHeaderInfo.setVisibility(View.GONE);
            if (spacerHeaderNotes != null) spacerHeaderNotes.setVisibility(View.VISIBLE);
            if (layoutHeaderNotes != null) layoutHeaderNotes.setVisibility(View.VISIBLE);
        } else {
            animateHeaderFlip(false);
        }
        animateInputVisibility(true);
    }

    private void animateHeaderBackIsland(boolean enteringSelection) {
        View layoutHeaderBackIsland = findViewById(R.id.layoutHeaderBackIsland);
        if (layoutHeaderBackIsland == null) return;

        layoutHeaderBackIsland.animate().cancel();
        if (PrimeTransitions.areAnimationsDisabled(this)) {
            layoutHeaderBackIsland.setVisibility(enteringSelection ? View.GONE : View.VISIBLE);
            layoutHeaderBackIsland.setTranslationX(0f);
            layoutHeaderBackIsland.setAlpha(1f);
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        float targetOffset = -(layoutHeaderBackIsland.getWidth() > 0 ? (layoutHeaderBackIsland.getWidth() + 16f * density) : 64f * density);

        if (enteringSelection) {
            layoutHeaderBackIsland.animate()
                    .translationX(targetOffset)
                    .alpha(0f)
                    .setDuration(140)
                    .setInterpolator(new AccelerateInterpolator())
                    .withEndAction(() -> {
                        layoutHeaderBackIsland.setVisibility(View.GONE);
                        layoutHeaderBackIsland.setTranslationX(0f);
                    })
                    .start();
        } else {
            layoutHeaderBackIsland.setVisibility(View.VISIBLE);
            layoutHeaderBackIsland.setTranslationX(targetOffset);
            layoutHeaderBackIsland.setAlpha(0f);
            layoutHeaderBackIsland.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(160)
                    .setInterpolator(new FastOutSlowInInterpolator())
                    .start();
        }
    }

    private void animateHeaderFlip(boolean enteringSelection) {
        View normalView = findViewById(R.id.layoutHeaderNormal);
        View selectionView = findViewById(R.id.layoutHeaderSelection);
        if (normalView == null || selectionView == null) return;

        View hideView = enteringSelection ? normalView : selectionView;
        View showView = enteringSelection ? selectionView : normalView;

        hideView.animate().cancel();
        showView.animate().cancel();

        if (PrimeTransitions.areAnimationsDisabled(this)) {
            hideView.setVisibility(View.GONE);
            hideView.setAlpha(1f);
            hideView.setTranslationY(0f);
            showView.setVisibility(View.VISIBLE);
            showView.setAlpha(1f);
            showView.setTranslationY(0f);
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        float shift = (enteringSelection ? -6f : 6f) * density;

        hideView.animate()
                .alpha(0f)
                .translationY(shift)
                .setDuration(110)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    hideView.setVisibility(View.GONE);
                    hideView.setAlpha(1f);
                    hideView.setTranslationY(0f);

                    showView.setVisibility(View.VISIBLE);
                    showView.setAlpha(0f);
                    showView.setTranslationY(-shift);
                    showView.animate()
                            .alpha(1f)
                            .translationY(0f)
                            .setDuration(140)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .start();
                })
                .start();
    }

    private void animateSelectionCounterUpdate(int newCount) {
        TextView tvCounter = findViewById(R.id.tvSelectionCounter);
        if (tvCounter == null) return;

        String text = String.valueOf(newCount);
        if (text.equals(tvCounter.getText().toString())) return;

        tvCounter.animate().cancel();
        if (PrimeTransitions.areAnimationsDisabled(this)) {
            tvCounter.setText(text);
            tvCounter.setTranslationY(0f);
            tvCounter.setAlpha(1f);
            return;
        }
        float shift = 10f * getResources().getDisplayMetrics().density;
        tvCounter.animate()
                .translationY(-shift)
                .alpha(0f)
                .setDuration(90)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    if (tvCounter == null) return;
                    tvCounter.setText(text);
                    tvCounter.setTranslationY(shift);
                    tvCounter.animate()
                            .translationY(0f)
                            .alpha(1f)
                            .setDuration(120)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .start();
                })
                .start();
    }

    private void performMultiReply() {
        if (chatAdapter == null || !isConnectionActive()) return;
        ChatAdapter.SingleSelectionTarget target = chatAdapter.getSingleSelectionTarget();
        if (target == null || target.message == null) return;
        exitMultiSelectionMode();
        if (target.attachmentIndex >= 0) {
            enterReplyModeForAttachment(target.message, target.attachmentIndex);
        } else {
            enterReplyMode(target.message);
        }
    }

    private void performMultiCopy() {
        if (chatAdapter == null) return;
        List<ChatMessage> selected = chatAdapter.getSelectedMessagesForActions();
        if (selected.isEmpty()) return;

        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) {
            exitMultiSelectionMode();
            return;
        }

        StringBuilder sb = new StringBuilder();
        Uri singleImageUri = null;
        int imageCandidates = 0;

        for (ChatMessage m : selected) {
            if (m == null) continue;
            String text = m.getText();
            if (text != null && !text.trim().isEmpty()
                    && !"Фото".equals(text)
                    && !"Файл".equals(text)
                    && !text.startsWith("VIDEO_NOTE:")
                    && !text.startsWith("STICKER:")) {
                if (sb.length() > 0) sb.append("\n\n");
                sb.append(text.trim());
            } else if ((m.getMessageType() == ChatMessage.MessageType.IMAGE || m.getMessageType() == ChatMessage.MessageType.STICKER)
                    && m.getImagePath() != null && !m.getImagePath().isEmpty()) {
                Uri contentUri = resolveShareableContentUri(m.getImagePath(), m.getFileName());
                if (contentUri != null) {
                    singleImageUri = contentUri;
                    imageCandidates++;
                }
            }
        }

        if (sb.length() > 0) {
            ClipData clip = ClipData.newPlainText("selected_messages", sb.toString());
            clipboard.setPrimaryClip(clip);
            int itemCount = chatAdapter.getSelectedItemsCount();
            PrimeNotification.INSTANCE.show(this, "Скопировано: " + Math.max(selected.size(), itemCount), null);
        } else if (imageCandidates == 1 && singleImageUri != null) {
            ClipData clip = ClipData.newUri(getContentResolver(), "prime_media", singleImageUri);
            clipboard.setPrimaryClip(clip);
            PrimeNotification.INSTANCE.show(this, "Изображение скопировано", null);
        } else {
            StringBuilder fallback = new StringBuilder();
            for (ChatMessage m : selected) {
                if (m == null) continue;
                String desc = ChatMessage.getSummaryDescription(m);
                if (desc != null && !desc.isEmpty()) {
                    if (fallback.length() > 0) fallback.append("\n");
                    fallback.append(desc);
                }
            }
            if (fallback.length() > 0) {
                clipboard.setPrimaryClip(ClipData.newPlainText("selected_messages", fallback.toString()));
                PrimeNotification.INSTANCE.show(this, "Скопировано: " + selected.size(), null);
            }
        }
        exitMultiSelectionMode();
    }

    private void performMultiSave() {
        if (chatAdapter == null) return;
        List<ChatMessage> selected = chatAdapter.getSelectedMessagesForActions();
        if (selected.isEmpty()) return;
        saveSelectedMediaToGallery(selected);
        exitMultiSelectionMode();
    }

    private void performMultiShare() {
        if (chatAdapter == null) return;
        List<ChatMessage> selected = chatAdapter.getSelectedMessagesForActions();
        if (selected.isEmpty()) return;
        shareSelectedMedia(selected);
        exitMultiSelectionMode();
    }

    private void saveMediaAttachment(ChatMessage message, int attachmentIndex) {
        if (message == null) return;
        List<ChatMessage.MediaItem> items = message.getMediaItems();
        if (attachmentIndex >= 0 && message.isMultiMedia() && items != null && attachmentIndex < items.size()) {
            ChatMessage.MediaItem mi = items.get(attachmentIndex);
            ChatMessage single = new ChatMessage("", message.getTime(), message.getSenderLogin(), message.isOutgoing(), null, message.getTimestamp(), mi.path, message.getMessageId());
            single.setMessageType(mi.isVideo ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE);
            single.setVideoDuration(mi.durationStr);
            saveSelectedMediaToGallery(java.util.Collections.singletonList(single));
        } else {
            saveSelectedMediaToGallery(java.util.Collections.singletonList(message));
        }
    }

    private void shareMediaAttachment(ChatMessage message, int attachmentIndex) {
        if (message == null) return;
        List<ChatMessage.MediaItem> items = message.getMediaItems();
        if (attachmentIndex >= 0 && message.isMultiMedia() && items != null && attachmentIndex < items.size()) {
            ChatMessage.MediaItem mi = items.get(attachmentIndex);
            ChatMessage single = new ChatMessage("", message.getTime(), message.getSenderLogin(), message.isOutgoing(), null, message.getTimestamp(), mi.path, message.getMessageId());
            single.setMessageType(mi.isVideo ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE);
            single.setVideoDuration(mi.durationStr);
            shareSelectedMedia(java.util.Collections.singletonList(single));
        } else {
            shareSelectedMedia(java.util.Collections.singletonList(message));
        }
    }

    private File resolveMediaFileForAction(String rawPath) {
        if (rawPath == null || rawPath.trim().isEmpty()) return null;
        String clean = rawPath.trim();
        if (clean.startsWith("file://")) {
            String parsed = Uri.parse(clean).getPath();
            if (parsed != null) clean = parsed;
        }
        File direct = new File(clean);
        if (direct.exists()) return direct;
        File inFiles = new File(getFilesDir(), clean);
        if (inFiles.exists()) return inFiles;
        File inVideoNotes = new File(new File(getFilesDir(), "video_notes"), direct.getName());
        if (inVideoNotes.exists()) return inVideoNotes;
        return null;
    }

    private Uri resolveMediaUriForAction(String rawPath) {
        if (rawPath == null || rawPath.trim().isEmpty()) return null;
        String clean = rawPath.trim();
        if (clean.startsWith("content://")) {
            return Uri.parse(clean);
        }
        File file = resolveMediaFileForAction(clean);
        return file != null ? Uri.fromFile(file) : null;
    }

    private Uri resolveShareableContentUri(String rawPath, String fallbackFileName) {
        if (rawPath == null || rawPath.trim().isEmpty()) return null;
        String clean = rawPath.trim();
        if (clean.startsWith("content://")) {
            return Uri.parse(clean);
        }
        File file = resolveMediaFileForAction(clean);
        if (file == null || !file.exists()) return null;
        try {
            return FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
        } catch (IllegalArgumentException rootErr) {
            try {
                String safeName = (fallbackFileName != null && !fallbackFileName.trim().isEmpty()
                        ? fallbackFileName.trim()
                        : file.getName()).replaceAll("[\\\\/:*?\"<>|]", "_");
                File cacheCopy = new File(getCacheDir(), "share_" + System.currentTimeMillis() + "_" + safeName);
                try (InputStream is = new FileInputStream(file);
                     FileOutputStream fos = new FileOutputStream(cacheCopy)) {
                    byte[] buf = new byte[8192];
                    int len;
                    while ((len = is.read(buf)) > 0) {
                        fos.write(buf, 0, len);
                    }
                    fos.flush();
                }
                return FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", cacheCopy);
            } catch (Exception ignored) {
                return null;
            }
        }
    }

    private String inferMimeTypeForShare(String rawPath, boolean isVideo, ChatMessage.MessageType msgType) {
        if (isVideo || msgType == ChatMessage.MessageType.VIDEO) return "video/mp4";
        if (msgType == ChatMessage.MessageType.MUSIC || msgType == ChatMessage.MessageType.VOICE) return "audio/*";
        if (rawPath != null) {
            String lower = rawPath.toLowerCase(Locale.US);
            if (lower.endsWith(".gif")) return "image/gif";
            if (lower.endsWith(".png")) return "image/png";
            if (lower.endsWith(".webp")) return "image/webp";
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
            int dot = lower.lastIndexOf('.');
            if (dot >= 0 && dot < lower.length() - 1) {
                String ext = lower.substring(dot + 1);
                String mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
                if (mime != null && !mime.isEmpty()) return mime;
            }
        }
        return msgType == ChatMessage.MessageType.IMAGE ? "image/*" : "*/*";
    }

    private void saveSelectedMediaToGallery(List<ChatMessage> targets) {
        if (targets == null || targets.isEmpty()) return;
        final List<ChatMessage> snapshot = new ArrayList<>(targets);
        for (ChatMessage m : snapshot) {
            if (m != null && m.isFile() && ChatFileHelper.isFileLocallyAvailable(this, m.getImagePath())) {
                ChatFileHelper.saveFileToPublicDownloads(
                        this,
                        m.getImagePath(),
                        m.getFileName(),
                        savedName -> {
                            PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Сохранено в Загрузки/Prime: " + savedName, null);
                            if (chatAdapter != null && chatAdapter.getItemCount() > 0) {
                                chatAdapter.notifyItemRangeChanged(0, chatAdapter.getItemCount(), "APPEARANCE_UPDATE");
                            }
                            return kotlin.Unit.INSTANCE;
                        },
                        errMsg -> {
                            PrimeNotification.INSTANCE.show(ChatPersonActivity.this, errMsg, null);
                            return kotlin.Unit.INSTANCE;
                        }
                );
            }
        }
        runOnIoThread(() -> {
            int total = 0;
            int saved = 0;
            boolean hadFileOnly = false;
            for (ChatMessage m : snapshot) {
                if (m == null || m.isSticker()) continue;
                if (m.isFile()) {
                    hadFileOnly = true;
                    continue;
                }
                if (m.isMultiMedia() && m.getMediaItems() != null) {
                    for (ChatMessage.MediaItem mi : m.getMediaItems()) {
                        if (mi == null || mi.path == null || mi.path.isEmpty()) continue;
                        Uri u = resolveMediaUriForAction(mi.path);
                        if (u != null) {
                            total++;
                            if (MediaSaveUtils.INSTANCE.saveToGallery(ChatPersonActivity.this, u, mi.isVideo)) {
                                saved++;
                            }
                        }
                    }
                } else if (m.getImagePath() != null && !m.getImagePath().isEmpty()) {
                    ChatMessage.MessageType mt = m.getMessageType();
                    if (mt == ChatMessage.MessageType.IMAGE || mt == ChatMessage.MessageType.VIDEO || m.isVideoNote()) {
                        Uri u = resolveMediaUriForAction(m.getImagePath());
                        if (u != null) {
                            total++;
                            boolean isVid = (mt == ChatMessage.MessageType.VIDEO || m.isVideoNote());
                            if (MediaSaveUtils.INSTANCE.saveToGallery(ChatPersonActivity.this, u, isVid)) {
                                saved++;
                            }
                        }
                    }
                }
            }
            if (total == 0 && hadFileOnly) return;
            final int finalTotal = total;
            final int finalSaved = saved;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (finalSaved > 0) {
                    String msg = finalTotal == 1
                            ? "Сохранено в галерею"
                            : "Сохранено в галерею: " + finalSaved + " из " + finalTotal;
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, msg, null);
                } else {
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Не удалось сохранить медиафайл", null);
                }
            });
        });
    }

    private void shareSelectedMedia(List<ChatMessage> targets) {
        if (targets == null || targets.isEmpty()) return;
        final List<ChatMessage> snapshot = new ArrayList<>(targets);
        runOnIoThread(() -> {
            ArrayList<Uri> uris = new ArrayList<>();
            String commonMime = null;
            for (ChatMessage m : snapshot) {
                if (m == null || m.isSticker()) continue;
                if (m.isMultiMedia() && m.getMediaItems() != null) {
                    for (ChatMessage.MediaItem mi : m.getMediaItems()) {
                        if (mi == null || mi.path == null || mi.path.isEmpty()) continue;
                        Uri u = resolveShareableContentUri(mi.path, null);
                        if (u != null) {
                            uris.add(u);
                            String itemMime = inferMimeTypeForShare(mi.path, mi.isVideo, mi.isVideo ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE);
                            commonMime = commonMime == null ? itemMime : (commonMime.equals(itemMime) ? commonMime : "*/*");
                        }
                    }
                } else if (m.getImagePath() != null && !m.getImagePath().isEmpty()) {
                    Uri u = resolveShareableContentUri(m.getImagePath(), m.getFileName());
                    if (u != null) {
                        uris.add(u);
                        boolean isVid = m.getMessageType() == ChatMessage.MessageType.VIDEO || m.isVideoNote();
                        String itemMime = inferMimeTypeForShare(m.getImagePath(), isVid, m.getMessageType());
                        commonMime = commonMime == null ? itemMime : (commonMime.equals(itemMime) ? commonMime : "*/*");
                    }
                }
            }
            final String resolvedMime = commonMime != null ? commonMime : "*/*";
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (uris.isEmpty()) {
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Файл недоступен для отправки", null);
                    return;
                }
                Intent shareIntent;
                if (uris.size() == 1) {
                    shareIntent = new Intent(Intent.ACTION_SEND);
                    shareIntent.setType(resolvedMime);
                    shareIntent.putExtra(Intent.EXTRA_STREAM, uris.get(0));
                } else {
                    shareIntent = new Intent(Intent.ACTION_SEND_MULTIPLE);
                    shareIntent.setType(resolvedMime);
                    shareIntent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
                }
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                setOpeningSubActivity(true);
                try {
                    startActivity(Intent.createChooser(shareIntent, "Поделиться"));
                } catch (Exception e) {
                    setOpeningSubActivity(false);
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Нет приложения для отправки", null);
                }
            });
        });
    }

    private void performMultiForward() {
        if (chatAdapter == null) return;
        List<ChatMessage> selected = chatAdapter.getSelectedMessagesForActions();
        if (selected.isEmpty()) return;

        showForwardDialogForMultiple(selected);
    }

    private void showForwardDialogForMultiple(List<ChatMessage> messagesToForward) {
        if (messagesToForward == null || messagesToForward.isEmpty()) return;

        ForwardMessageBottomSheet.showForMessages(
                this,
                messagesToForward,
                targetUsername,
                deviceAddress,
                null,
                null,
                targets -> {
                    for (ForwardMessageBottomSheet.ForwardTarget target : targets) {
                        for (ChatMessage m : messagesToForward) {
                            forwardMessageToTarget(m, target.getStorageKey());
                        }
                    }
                    String msg = targets.size() == 1
                            ? "Переслано в «" + targets.get(0).getDisplayName() + "»: " + messagesToForward.size()
                            : "Переслано в " + targets.size() + " чата: " + messagesToForward.size();
                    PrimeNotification.INSTANCE.show(this, msg, null);
                    exitMultiSelectionMode();
                    return kotlin.Unit.INSTANCE;
                }
        );
    }

    private void performMultiDelete() {
        if (chatAdapter == null) return;
        List<ChatMessage> selected = chatAdapter.getSelectedMessages();
        if (selected.isEmpty()) return;

        final List<ChatMessage> fullDeleteMessages = new ArrayList<>();
        final List<ChatMessage> partialTrimMessages = new ArrayList<>();
        int selectedAttachmentCount = 0;

        for (ChatMessage m : selected) {
            if (m == null || m.getMessageId() == null) continue;
            String msgId = m.getMessageId();
            Set<Integer> attSet = chatAdapter.getSelectedAttachmentIndices(msgId);
            if (!attSet.isEmpty() && m.isMultiMedia()) {
                List<ChatMessage.MediaItem> allItems = m.getMediaItems();
                int[] remainingIndices = MultiMediaLayoutHelper.computeRemainingIndices(allItems.size(), attSet);
                if (remainingIndices.length == 0) {
                    fullDeleteMessages.add(m);
                } else {
                    partialTrimMessages.add(m);
                    selectedAttachmentCount += attSet.size();
                }
            } else {
                fullDeleteMessages.add(m);
            }
        }

        boolean onlyAttachments = fullDeleteMessages.isEmpty() && !partialTrimMessages.isEmpty();
        int count = onlyAttachments ? selectedAttachmentCount : Math.max(selected.size(), chatAdapter.getSelectedItemsCount());
        String dialogTitle = onlyAttachments ? "Удалить выбранные медиа?" : "Удалить выбранные сообщения?";
        String dialogBody = onlyAttachments
                ? "Вы уверены, что хотите удалить " + count + " " + (count == 1 ? "вложение" : "вложений") + "?"
                : "Вы уверены, что хотите удалить " + count + " " + (count == 1 ? "элемент" : "элементов") + "?";

        PrimeBlurDialog.show(
                this,
                dialogTitle,
                dialogBody,
                "Удалить",
                "Отмена",
                null,
                true,
                null,
                () -> {
                    for (ChatMessage m : partialTrimMessages) {
                        String msgId = m.getMessageId();
                        Set<Integer> attSet = chatAdapter.getSelectedAttachmentIndices(msgId);
                        List<ChatMessage.MediaItem> allItems = m.getMediaItems();
                        int[] keep = MultiMediaLayoutHelper.computeRemainingIndices(allItems.size(), attSet);
                        List<ChatMessage.MediaItem> remaining = new ArrayList<>(keep.length);
                        for (int idx : keep) {
                            remaining.add(allItems.get(idx));
                        }
                        String prevStyle = m.getMultiMediaStyle();
                        m.setMediaItems(remaining);
                        if (remaining.size() >= 2) {
                            m.setMultiMediaStyle(MultiMediaLayoutHelper.resolveMultiLayoutStyle(prevStyle, remaining.size()));
                        } else {
                            m.setMultiMediaStyle(null);
                        }
                        ChatHistoryManager.saveMessage(ChatPersonActivity.this, targetUsername, m);
                        int pos = chatAdapter.findPositionByMessageId(msgId);
                        if (pos != -1) {
                            chatAdapter.notifyItemChanged(pos);
                        }
                    }

                    List<String> idsToDelete = new ArrayList<>();
                    for (ChatMessage m : fullDeleteMessages) {
                        if (m != null && m.getMessageId() != null) {
                            String msgId = m.getMessageId();
                            idsToDelete.add(msgId);
                            if (!isNotesChat()) {
                                sendPacket(TYPE_DELETE_MSG, msgId.getBytes(StandardCharsets.UTF_8));
                            }
                            removeNotesMessageFromMemoryById(msgId);
                            ChatHistoryManager.removePinnedMessage(ChatPersonActivity.this, targetUsername, deviceAddress, msgId);
                            ChatHistoryManager.deleteSingleMessage(ChatPersonActivity.this, targetUsername, msgId);

                            Intent deleteMsgIntent = new Intent("com.messenger.prime.MSG_DELETED").setPackage(getPackageName());
                            deleteMsgIntent.putExtra("messageId", msgId);
                            if (targetUsername != null) deleteMsgIntent.putExtra("EXTRA_CHAT_NAME", targetUsername);
                            if (deviceAddress != null) deleteMsgIntent.putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress);
                            sendBroadcast(deleteMsgIntent);
                        }
                    }
                    setupPinnedMessageBar();

                    if (!idsToDelete.isEmpty()) {
                        chatAdapter.deleteMessagesByIds(rvMessages, idsToDelete, () -> {
                            ChatMessage newLast = getLastEffectiveChatMessage();
                            String summary = newLast != null
                                    ? (isNotesChat() ? NotesHelper.formatNotePreview(newLast) : ChatMessage.getSummaryDescription(newLast))
                                    : "";
                            saveLastMessageToChatList(summary != null ? summary : "");
                            updateNotesEmptyState();
                            exitMultiSelectionMode();
                        });
                    } else {
                        ChatMessage newLast = getLastEffectiveChatMessage();
                        String summary = newLast != null
                                ? (isNotesChat() ? NotesHelper.formatNotePreview(newLast) : ChatMessage.getSummaryDescription(newLast))
                                : "";
                        saveLastMessageToChatList(summary != null ? summary : "");
                        updateNotesEmptyState();
                        exitMultiSelectionMode();
                    }
                    return kotlin.Unit.INSTANCE;
                },
                null
        );
    }

    private void showForwardDialog(ChatMessage messageToForward) {
        if (messageToForward == null) return;

        ForwardMessageBottomSheet.showForMessages(
                this,
                java.util.Collections.singletonList(messageToForward),
                targetUsername,
                deviceAddress,
                null,
                null,
                targets -> {
                    for (ForwardMessageBottomSheet.ForwardTarget target : targets) {
                        forwardMessageToTarget(messageToForward, target.getStorageKey());
                    }
                    if (targets.size() > 1) {
                        PrimeNotification.INSTANCE.show(this, "Переслано в " + targets.size() + " чата", null);
                    } else if (targets.size() == 1) {
                        PrimeNotification.INSTANCE.show(this, "Переслано в «" + targets.get(0).getDisplayName() + "»", null);
                    }
                    return kotlin.Unit.INSTANCE;
                }
        );
    }

    private void forwardMessageToTarget(ChatMessage messageToForward, String targetName) {
        if (messageToForward == null || targetName == null || targetName.isEmpty()) return;

        long timestamp = System.currentTimeMillis();
        String timeStr = TIME_FORMATTER.get().format(new Date(timestamp));
        SharedPreferences sharedPrefs = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE);
        String myLogin = sharedPrefs.getString("current_user", "");

        boolean isCurrentChat = targetName.equalsIgnoreCase(targetUsername) ||
                (deviceAddress != null && !deviceAddress.isEmpty() && targetName.equalsIgnoreCase(deviceAddress));

        String forwardedText = messageToForward.getText();
        if (forwardedText == null) forwardedText = "";

        if (isCurrentChat) {
            if (messageToForward.isMultiMedia() && messageToForward.getMediaItems() != null && messageToForward.getMediaItems().size() >= 2) {
                List<PendingAttachmentItem> fwdItems = new ArrayList<>();
                for (ChatMessage.MediaItem mi : messageToForward.getMediaItems()) {
                    if (mi == null || mi.path == null || mi.path.isEmpty()) continue;
                    Uri u = resolveMediaUriForAction(mi.path);
                    if (u != null) {
                        fwdItems.add(new PendingAttachmentItem(
                                u,
                                mi.path,
                                mi.isVideo ? "video.mp4" : "photo.jpg",
                                0L,
                                mi.isVideo,
                                false,
                                mi.isVideo ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE,
                                null,
                                mi.durationStr
                        ));
                    }
                }
                if (!fwdItems.isEmpty()) {
                    if (fwdItems.size() > 1) {
                        sendMultiMedia(fwdItems, forwardedText, messageToForward.getMultiMediaStyle());
                    } else {
                        PendingAttachmentItem single = fwdItems.get(0);
                        if (single.isVideo) {
                            sendVideoOrFile(single, forwardedText);
                        } else {
                            sendPhoto(single.uri, forwardedText);
                        }
                    }
                    return;
                }
            } else if (messageToForward.getImagePath() != null && !messageToForward.getImagePath().isEmpty()) {
                Uri mediaUri = resolveMediaUriForAction(messageToForward.getImagePath());
                if (mediaUri != null) {
                    ChatMessage.MessageType mt = messageToForward.getMessageType();
                    boolean isStickerVideo = (mt == ChatMessage.MessageType.STICKER)
                            && isVideoMimeOrPath(mediaUri, messageToForward.getImagePath());
                    if (mt == ChatMessage.MessageType.IMAGE || (mt == ChatMessage.MessageType.STICKER && !isStickerVideo)) {
                        sendPhoto(mediaUri, forwardedText);
                        return;
                    } else if (mt == ChatMessage.MessageType.VIDEO || mt == ChatMessage.MessageType.FILE
                            || mt == ChatMessage.MessageType.MUSIC || mt == ChatMessage.MessageType.VOICE
                            || mt == ChatMessage.MessageType.STICKER) {
                        PendingAttachmentItem pItem = new PendingAttachmentItem(
                                mediaUri,
                                messageToForward.getImagePath(),
                                messageToForward.getFileName() != null ? messageToForward.getFileName() : "media",
                                messageToForward.getFileSize(),
                                mt == ChatMessage.MessageType.VIDEO || isStickerVideo,
                                mt == ChatMessage.MessageType.FILE || mt == ChatMessage.MessageType.MUSIC || mt == ChatMessage.MessageType.VOICE,
                                mt,
                                null,
                                mt == ChatMessage.MessageType.VIDEO ? messageToForward.getVideoDuration() : messageToForward.getAudioDuration()
                        );
                        pItem.waveformChunks = messageToForward.getWaveformChunks();
                        sendVideoOrFile(pItem, forwardedText);
                        return;
                    }
                }
            }
        }

        ChatMessage fwdMsg = new ChatMessage(
                forwardedText,
                timeStr,
                myLogin,
                true,
                null,
                timestamp,
                messageToForward.getImagePath()
        );
        fwdMsg.setFileName(messageToForward.getFileName());
        fwdMsg.setFileSize(messageToForward.getFileSize());
        fwdMsg.setVideoDuration(messageToForward.getVideoDuration());
        fwdMsg.setTrackTitle(messageToForward.getTrackTitle());
        fwdMsg.setArtistName(messageToForward.getArtistName());
        fwdMsg.setAudioDuration(messageToForward.getAudioDuration());
        fwdMsg.setMessageType(messageToForward.getMessageType());
        if (messageToForward.getMediaItems() != null && !messageToForward.getMediaItems().isEmpty()) {
            fwdMsg.setMediaItems(messageToForward.getMediaItems());
        }
        fwdMsg.setMultiMediaStyle(messageToForward.getMultiMediaStyle());

        fwdMsg.setReplyToSender(messageToForward.getSenderLogin() != null ? messageToForward.getSenderLogin() : "Сообщение");
        fwdMsg.setReplyToText(forwardedText.isEmpty() ? ChatMessage.getSummaryDescription(messageToForward) : forwardedText);
        fwdMsg.setReplyToMessageId(messageToForward.getMessageId());

        if (NotesHelper.isNotesTarget(targetName)) {
            fwdMsg.setMessageStatus(MessageStatus.NONE);
        }

        if (isCurrentChat) {
            if (isNotesChat()) {
                allNotesMessages.add(fwdMsg);
            }
            if (chatAdapter != null) {
                if (isNotesChat() && activeNotesFilter != NotesHelper.NotesFilter.ALL) {
                    activeNotesFilter = NotesHelper.NotesFilter.ALL;
                    refreshNotesFilterChips();
                    applyNotesFilter();
                } else {
                    chatAdapter.addMessage(fwdMsg);
                }
                if (chatAdapter.getItemCount() > 0) {
                    rvMessages.scrollToPosition(chatAdapter.getItemCount() - 1);
                }
            }
            updateNotesEmptyState();
            ChatHistoryManager.saveMessage(this, targetUsername, fwdMsg);
            String summary = isNotesChat() ? NotesHelper.formatNotePreview(fwdMsg) : ChatMessage.getSummaryDescription(fwdMsg);
            saveLastMessageToChatList(summary);

            if (!isNotesChat() && isConnectionActive() && !fwdMsg.getText().isEmpty()) {
                String packetContent = fwdMsg.getMessageId() + ":::" + fwdMsg.getText();
                packetContent += MultiMediaLayoutHelper.buildReplyWireSuffix(
                        fwdMsg.getReplyToMessageId(),
                        fwdMsg.getReplyToSender(),
                        fwdMsg.getReplyToText(),
                        ChatProtocolCompat.sanitizeReplyAttachmentIndex(fwdMsg.getReplyToAttachmentIndex(), supportsAttachmentReply())
                );
                sendPacket(TYPE_TEXT, packetContent.getBytes(StandardCharsets.UTF_8));
            }
        } else {
            ChatHistoryManager.saveMessage(this, targetName, fwdMsg);
            String targetSummary = NotesHelper.isNotesTarget(targetName)
                    ? NotesHelper.formatNotePreview(fwdMsg)
                    : ChatMessage.getSummaryDescription(fwdMsg);
            saveLastMessageToChatListForUser(targetName, targetSummary, MessageStatus.NONE, false, null);
            ChatListNotifier.INSTANCE.emitEvent(new com.messenger.prime.events.ChatEvent.ChatHistoryUpdated(targetName, null));
        }
    }

    private int getStatusBarHeight() {
        int statusBarHeight = 0;
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(getWindow().getDecorView());
        if (insets != null) {
            statusBarHeight = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top;
        }
        return statusBarHeight > 0 ? statusBarHeight : (int) (36 * getResources().getDisplayMetrics().density);
    }

    private void jumpToTargetMessage(String messageId, String quotedText) {
        jumpToTargetMessage(messageId, quotedText, -1);
    }

    private void jumpToTargetMessage(String messageId, String quotedText, int attachmentIndex) {
        if (messageId == null || chatAdapter == null || rvMessages == null) return;
        int pos = chatAdapter.findPositionByMessageId(messageId);
        if (pos == -1 && isNotesChat() && activeNotesFilter != NotesHelper.NotesFilter.ALL) {
            for (ChatMessage m : allNotesMessages) {
                if (m != null && messageId.equals(m.getMessageId())) {
                    activeNotesFilter = NotesHelper.NotesFilter.ALL;
                    refreshNotesFilterChips();
                    applyNotesFilter();
                    pos = chatAdapter.findPositionByMessageId(messageId);
                    break;
                }
            }
        }
        if (pos != -1) {
            final int targetPos = pos;
            LinearLayoutManager lm = (LinearLayoutManager) rvMessages.getLayoutManager();
            if (lm != null) {
                lm.scrollToPositionWithOffset(targetPos, (int) (80 * getResources().getDisplayMetrics().density));
                rvMessages.postDelayed(() -> {
                    if (attachmentIndex < 0) {
                        chatAdapter.highlightMessageAtPosition(targetPos);
                    }
                    chatAdapter.triggerHighlightAnimation(rvMessages, messageId, quotedText, attachmentIndex);
                }, 180);
            }
        } else {
            PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Исходное сообщение не найдено", null);
        }
    }

    private void updateActionIslandVisibility() {
        if (layoutActionIsland == null) return;
        boolean showPending = layoutPendingAttachment != null
                && layoutPendingAttachment.getVisibility() == View.VISIBLE
                && currentPendingAttachment != null
                && currentPendingAttachment.items != null
                && !currentPendingAttachment.items.isEmpty();
        boolean showProgress = layoutSendingProgress != null
                && layoutSendingProgress.getVisibility() == View.VISIBLE;

        boolean shouldShow = showPending || showProgress;

        if (shouldShow) {
            BlurViewKt.setBlurAutoUpdateSafe(layoutActionIsland, true);
            layoutActionIsland.animate().cancel();
            if (layoutActionIsland.getVisibility() != View.VISIBLE) {
                layoutActionIsland.setVisibility(View.VISIBLE);
                if (PrimeTransitions.areAnimationsDisabled(this)) {
                    layoutActionIsland.setAlpha(1f);
                } else {
                    layoutActionIsland.setAlpha(0f);
                    layoutActionIsland.animate()
                            .alpha(1f)
                            .setDuration(150)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .start();
                }
            } else {
                layoutActionIsland.setAlpha(1f);
            }
        } else {
            if (layoutActionIsland.getVisibility() == View.VISIBLE) {
                layoutActionIsland.animate().cancel();
                if (PrimeTransitions.areAnimationsDisabled(this)) {
                    layoutActionIsland.setVisibility(View.GONE);
                    layoutActionIsland.setAlpha(1f);
                    BlurViewKt.setBlurAutoUpdateSafe(layoutActionIsland, false);
                    updateMessageListPadding();
                } else {
                    layoutActionIsland.animate()
                            .alpha(0f)
                            .setDuration(130)
                            .setInterpolator(new AccelerateInterpolator())
                            .withEndAction(() -> {
                                layoutActionIsland.setVisibility(View.GONE);
                                layoutActionIsland.setAlpha(1f);
                                BlurViewKt.setBlurAutoUpdateSafe(layoutActionIsland, false);
                                updateMessageListPadding();
                            })
                            .start();
                }
            } else {
                layoutActionIsland.setVisibility(View.GONE);
                BlurViewKt.setBlurAutoUpdateSafe(layoutActionIsland, false);
            }
        }
        updateMessageListPadding();
    }

    private void cancelPanelClosePreDraw() {
        if (panelClosePreDrawListener != null) {
            panelClosePreDrawListener.removeListener();
            panelClosePreDrawListener = null;
        }
    }

    private int getBottomContainerMarginPx() {
        View bottomContainer = findViewById(R.id.bottomContainer);
        if (bottomContainer != null && bottomContainer.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            return ((ViewGroup.MarginLayoutParams) bottomContainer.getLayoutParams()).bottomMargin;
        }
        return lastSystemBarsBottomInset;
    }

    private void setBottomContainerMarginPx(int marginPx) {
        View bottomContainer = findViewById(R.id.bottomContainer);
        if (bottomContainer != null && bottomContainer.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) bottomContainer.getLayoutParams();
            if (lp.bottomMargin != marginPx) {
                lp.bottomMargin = marginPx;
                bottomContainer.setLayoutParams(lp);
            }
        }
    }

    private void setBottomViewsTranslationY(float translationY) {
        View bottomContainer = findViewById(R.id.bottomContainer);
        if (bottomContainer != null) {
            bottomContainer.setTranslationY(translationY);
        }
        if (layoutActionIsland != null) {
            layoutActionIsland.setTranslationY(translationY);
        }
        if (fabScrollToBottom != null) {
            fabScrollToBottom.setTranslationY(translationY);
        }
    }

    private boolean isMessageListStrictBottom() {
        return rvMessages != null && !rvMessages.canScrollVertically(1);
    }

    private boolean isMessageListNearBottom() {
        if (rvMessages == null || chatAdapter == null) return true;
        int totalCount = chatAdapter.getItemCount();
        if (totalCount == 0) return true;
        if (!rvMessages.canScrollVertically(1)) return true;
        if (!(rvMessages.getLayoutManager() instanceof LinearLayoutManager)) return false;
        LinearLayoutManager lm = (LinearLayoutManager) rvMessages.getLayoutManager();
        int lastVisible = lm.findLastVisibleItemPosition();
        if (lastVisible >= totalCount - 1) {
            View lastChild = lm.findViewByPosition(totalCount - 1);
            if (lastChild != null) {
                float density = getResources().getDisplayMetrics().density;
                int limit = rvMessages.getHeight() - rvMessages.getPaddingBottom() + (int) (24 * density);
                return lm.getDecoratedBottom(lastChild) <= limit;
            }
        }
        return false;
    }

    private int[] captureRvAnchorSnapshot() {
        if (rvMessages == null || !(rvMessages.getLayoutManager() instanceof LinearLayoutManager)) {
            return new int[]{RecyclerView.NO_POSITION, 0};
        }
        LinearLayoutManager lm = (LinearLayoutManager) rvMessages.getLayoutManager();
        int childCount = lm.getChildCount();
        if (childCount <= 0) {
            return new int[]{RecyclerView.NO_POSITION, 0};
        }
        View anchor = lm.getChildAt(childCount - 1);
        if (anchor == null) {
            return new int[]{RecyclerView.NO_POSITION, 0};
        }
        int pos = lm.getPosition(anchor);
        int visualTop = lm.getDecoratedTop(anchor) + Math.round(rvMessages.getTranslationY());
        return new int[]{pos, visualTop};
    }

    private int computePostCloseRvShift(int anchorPos, int preAnchorTop, boolean wasNearBottom, int fallbackShift) {
        if (rvMessages != null && rvMessages.getLayoutManager() instanceof LinearLayoutManager && anchorPos != RecyclerView.NO_POSITION) {
            LinearLayoutManager lm = (LinearLayoutManager) rvMessages.getLayoutManager();
            View child = lm.findViewByPosition(anchorPos);
            if (child != null) {
                return Math.max(0, lm.getDecoratedTop(child) - preAnchorTop);
            }
        }
        return wasNearBottom ? Math.max(0, fallbackShift) : 0;
    }

    private void restoreRvAnchorAfterOpening(boolean wasStrictBottom, int anchorPos, int visualAnchorTop) {
        if (rvMessages == null || !(rvMessages.getLayoutManager() instanceof LinearLayoutManager) || chatAdapter == null) {
            return;
        }
        LinearLayoutManager lm = (LinearLayoutManager) rvMessages.getLayoutManager();
        int count = chatAdapter.getItemCount();
        if (count <= 0) return;
        if (wasStrictBottom || anchorPos == RecyclerView.NO_POSITION || anchorPos >= count) {
            lm.scrollToPosition(count - 1);
        } else {
            lm.scrollToPositionWithOffset(anchorPos, visualAnchorTop - rvMessages.getPaddingTop());
        }
    }

    private void updateMessageListPadding() {
        View chatRoot = findViewById(R.id.chatRoot);
        View rvMessages = findViewById(R.id.rvMessages);
        View bottomContainer = findViewById(R.id.bottomContainer);
        if (rvMessages == null || chatRoot == null) return;

        float density = getResources().getDisplayMetrics().density;

        WindowInsetsCompat rootInsets = ViewCompat.getRootWindowInsets(chatRoot);
        int topInset = getStatusBarHeight();
        int sbBottom = lastSystemBarsBottomInset > 0 ? lastSystemBarsBottomInset : (int) (16 * density);
        int imeBottom = lastImeBottomInset;
        if (rootInsets != null) {
            Insets sb = rootInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            if (sb.top > 0) topInset = sb.top;
            if (!hasAppliedWindowInsets) {
                sbBottom = sb.bottom;
                imeBottom = rootInsets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            }
        }

        int panelSpace = (emojiPanelHelper != null) ? emojiPanelHelper.getOccupyingHeightWithMargin() : 0;
        int bottomInset = Math.max(sbBottom, imeBottom - panelSpace);

        int topPadding = topInset + (int) (72 * density);
        View topBannersStack = findViewById(R.id.layoutTopBannersStack);
        if (topBannersStack != null && topBannersStack.getVisibility() == View.VISIBLE) {
            int bannersHeight = topBannersStack.getHeight();
            if (bannersHeight > 0) {
                topPadding += bannersHeight;
            }
        }
        int bottomPadding = bottomInset + (int) (72 * density);

        if (bottomContainer != null && bottomContainer.getVisibility() == View.VISIBLE) {
            int containerHeight = bottomContainer.getHeight();
            int containerWidth = bottomContainer.getWidth();
            if (containerWidth <= 0 && chatRoot.getWidth() > 0) {
                int hMargins = 0;
                if (bottomContainer.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) bottomContainer.getLayoutParams();
                    hMargins = mlp.leftMargin + mlp.rightMargin;
                }
                containerWidth = Math.max(0, chatRoot.getWidth() - chatRoot.getPaddingLeft() - chatRoot.getPaddingRight() - hMargins);
            }
            if ((containerHeight <= 0 || bottomContainer.isLayoutRequested()) && containerWidth > 0) {
                bottomContainer.measure(
                    View.MeasureSpec.makeMeasureSpec(containerWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                );
                containerHeight = bottomContainer.getMeasuredHeight();
            }
            if (panelSpace == 0 && emojiPanelHelper != null) {
                View blurEmojiPanel = findViewById(R.id.blurEmojiPanel);
                if (blurEmojiPanel != null && blurEmojiPanel.getVisibility() == View.VISIBLE) {
                    int rawPanelH = blurEmojiPanel.getHeight() > 0
                            ? blurEmojiPanel.getHeight()
                            : (blurEmojiPanel.getMeasuredHeight() > 0 ? blurEmojiPanel.getMeasuredHeight() : emojiPanelHelper.getCurrentPanelHeightPx());
                    containerHeight = Math.max(0, containerHeight - (rawPanelH + emojiPanelHelper.getPanelTopMarginPx()));
                }
            }
            if (containerHeight > 0) {
                bottomPadding = containerHeight + bottomInset + (int) (16 * density);
            }
        }

        if (layoutActionIsland != null && layoutActionIsland.getVisibility() == View.VISIBLE) {
            int actionHeight = layoutActionIsland.getHeight();
            if (actionHeight <= 0 && chatRoot.getWidth() > 0) {
                layoutActionIsland.measure(
                    View.MeasureSpec.makeMeasureSpec(chatRoot.getWidth(), View.MeasureSpec.AT_MOST),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                );
                actionHeight = layoutActionIsland.getMeasuredHeight();
            }
            if (actionHeight > 0) {
                bottomPadding += actionHeight + (int) (8 * density);
            }
        }

        if (rvMessages.getPaddingBottom() != bottomPadding || rvMessages.getPaddingTop() != topPadding) {
            rvMessages.setPadding(
                    rvMessages.getPaddingLeft(),
                    topPadding,
                    rvMessages.getPaddingRight(),
                    bottomPadding
            );
        }
    }

    private void setupChatBlurViews() {
        ViewGroup rootView = getWindow().getDecorView().findViewById(android.R.id.content);
        if (rootView == null) rootView = (ViewGroup) getWindow().getDecorView();

        boolean isDark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        Drawable windowBg = getWindow().getDecorView().getBackground();
        if (windowBg == null || (windowBg instanceof ColorDrawable && ((ColorDrawable) windowBg).getColor() == Color.TRANSPARENT)) {
            windowBg = ContextCompat.getDrawable(this, R.color.prime_base);
        }
        int overlayColor = BlurViewKt.getDefaultBlurOverlayColor(this);

        BlurView blurHeaderBack = findViewById(R.id.layoutHeaderBackIsland);
        BlurView blurHeaderInfo = findViewById(R.id.layoutHeaderInfoIsland);
        BlurView blurHeaderNotes = findViewById(R.id.layoutHeaderNotesIsland);
        BlurView blurInputEt = findViewById(R.id.blurInputEt);
        BlurView blurInputAttach = findViewById(R.id.blurInputAttach);
        BlurView blurInputSend = findViewById(R.id.blurInputSend);
        BlurView blurMusicIsland = findViewById(R.id.layoutMusicIsland);
        BlurView blurVideoNoteIsland = findViewById(R.id.layoutVideoNoteIsland);
        BlurView blurVideoSpeedMenu = findViewById(R.id.layoutVideoSpeedMenuBlur);
        BlurView blurVideoRecord = findViewById(R.id.blurVideoRecord);
        BlurView blurActionIsland = findViewById(R.id.layoutActionIsland);

        BlurView blurPinnedMessageBar = findViewById(R.id.layoutPinnedMessageBar);
        BlurView blurInChatSearchBar = findViewById(R.id.layoutInChatSearchBar);
        BlurView blurReplyBar = findViewById(R.id.layoutReplyBar);
        BlurView blurEditBar = findViewById(R.id.layoutEditBar);
        BlurView blurEmojiPanel = findViewById(R.id.blurEmojiPanel);
        BlurView blurNotesEmptyState = findViewById(R.id.layoutNotesEmptyState);
        BlurView blurFloatingDateView = findViewById(R.id.blurFloatingDate);
        BlurView blurFabScrollToBottom = findViewById(R.id.fabScrollToBottom);
        BlurView blurPullIndicatorCard = findViewById(R.id.blurPullIndicatorCard);
        BlurView blurSwipeRightIndicator = findViewById(R.id.layoutSwipeRightIndicator);
        BlurView blurVideoCenterControls = findViewById(R.id.layoutVideoCenterControls);

        BlurView[] blurViews = new BlurView[]{
                blurHeaderBack, blurHeaderInfo, blurHeaderNotes, blurInputEt, blurInputAttach, blurInputSend,
                blurMusicIsland, blurVideoNoteIsland, blurVideoSpeedMenu, blurVideoRecord,
                blurActionIsland, blurPinnedMessageBar, blurInChatSearchBar, blurReplyBar, blurEditBar, blurEmojiPanel,
                blurNotesEmptyState, blurFloatingDateView, blurFabScrollToBottom, blurPullIndicatorCard, blurSwipeRightIndicator,
                blurVideoCenterControls
        };

        View bottomContainer = findViewById(R.id.bottomContainer);
        if (bottomContainer != null) {
            bottomContainer.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if ((bottom - top) != (oldBottom - oldTop) && !isImeAnimating && !isEmojiPanelAnimating) {
                    if (emojiPanelHelper != null && emojiPanelHelper.isPanelOpen()) {
                        emojiPanelHelper.clampOpenPanelToBounds();
                    }
                    boolean nearBottom = isMessageListNearBottom();
                    int oldPad = rvMessages != null ? rvMessages.getPaddingBottom() : 0;
                    updateMessageListPadding();
                    int newPad = rvMessages != null ? rvMessages.getPaddingBottom() : 0;
                    if (newPad != oldPad && nearBottom && rvMessages != null && chatAdapter != null && chatAdapter.getItemCount() > 0) {
                        rvMessages.scrollToPosition(chatAdapter.getItemCount() - 1);
                    }
                }
            });
        }

        View topBannersStack = findViewById(R.id.layoutTopBannersStack);
        if (topBannersStack != null) {
            topBannersStack.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if ((bottom - top) != (oldBottom - oldTop)) {
                    if (emojiPanelHelper != null && emojiPanelHelper.isPanelOpen()) {
                        emojiPanelHelper.clampOpenPanelToBounds();
                    }
                    updateMessageListPadding();
                }
            });
        }

        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        boolean isNoBlock = "no_block".equals(sp.getString("settings_chat_header_style", "block"));

        for (BlurView bv : blurViews) {
            if (bv != null) {
                if ((bv == blurHeaderBack || bv == blurHeaderInfo) && isNoBlock) {
                    bv.setBlurEnabled(false);
                    bv.setOverlayColor(Color.TRANSPARENT);
                    bv.setBackground(null);
                } else {
                    float blurRadius = (bv == blurActionIsland) ? 20f : 18f;
                    BlurViewKt.setupBlur(bv, rootView, blurRadius, overlayColor, windowBg);
                }
            }
        }
        applyChatUiCornerRadius();
    }

    private void setupMaterial3ExpressiveDesign() {
        try {
            View[] expressiveViews = new View[]{
                    findViewById(R.id.btnNotesMenu),
                    findViewById(R.id.btnBack),
                    findViewById(R.id.btnAttach),
                    findViewById(R.id.btnSend),
                    findViewById(R.id.btnVoiceVideoNote),
                    findViewById(R.id.btnFormat),
                    findViewById(R.id.btnCancelEdit),
                    findViewById(R.id.btnVoiceRecordCancel),
                    findViewById(R.id.btnVoiceRecordSend),
                    findViewById(R.id.btnUnpinMessage),
                    findViewById(R.id.btnClosePinnedBar),
                    findViewById(R.id.btnInChatSearchPrev),
                    findViewById(R.id.btnInChatSearchNext),
                    findViewById(R.id.btnInChatSearchMoments),
                    findViewById(R.id.btnCloseInChatSearch),
                    findViewById(R.id.btnCloseReplyBar),
                    findViewById(R.id.btnCloseEditBar),
                    findViewById(R.id.fabScrollToBottom),
                    findViewById(R.id.blurFloatingDate),
                    findViewById(R.id.btnMusicIslandPlayPause),
                    findViewById(R.id.btnMusicIslandClose),
                    findViewById(R.id.btnVideoIslandPlayPause),
                    findViewById(R.id.btnVideoIslandSpeed),
                    findViewById(R.id.btnVideoIslandClose),
                    findViewById(R.id.btnCancelSelection),
                    findViewById(R.id.btnMultiReply),
                    findViewById(R.id.btnMultiForward),
                    findViewById(R.id.btnMultiCopy),
                    findViewById(R.id.btnMultiDelete),
                    findViewById(R.id.btnVideoRecordCancel),
                    findViewById(R.id.btnVideoRecordRetry),
                    findViewById(R.id.btnVideoRecordSend),
                    findViewById(R.id.btnVideoRecordPauseResume),
                    findViewById(R.id.btnVideoRecordStopLocked),
                    findViewById(R.id.btnVideoRecordFinishLocked),
                    findViewById(R.id.btnVideoRecordFlipMid),
                    findViewById(R.id.btnVideoRecordSettings),
                    findViewById(R.id.btnVersionInfoClose),
                    findViewById(R.id.btnCancelPending)
            };

            for (View v : expressiveViews) {
                if (v != null) {
                    UIExtensionsKt.addBounceTouchEffect(v);
                }
            }

            // Ensure inner action buttons NEVER draw an extra background inside BlurViews (prevents double shape bug!)
            View[] innerButtons = new View[]{
                findViewById(R.id.btnBack),
                findViewById(R.id.btnAttach),
                findViewById(R.id.btnSend),
                findViewById(R.id.btnVoiceVideoNote)
            };
            for (View btn : innerButtons) {
                if (btn != null) {
                    btn.setOutlineProvider(null);
                    btn.setClipToOutline(false);
                    btn.setElevation(0f);
                    btn.setBackground(null);
                }
            }
        } catch (Exception e) {
            android.util.Log.e("ChatPersonM3E", "Error setting up M3 Expressive design with BlurView", e);
        }
    }

    private void showEditMessageDialog(ChatMessage message, int position) {
        enterEditMode(message, position);
    }

    private void showFullScreenAvatar() {
        ImageView ivAvatar = findViewById(R.id.ivChatAvatar);
        String avatarPath = remoteAvatarUri;
        File localAvatarFile = new File(getFilesDir(), "avatar_" + targetUsername + ".jpg");
        if (localAvatarFile.exists()) {
            avatarPath = localAvatarFile.getAbsolutePath();
        }

        Bitmap bmp = null;
        if (ivAvatar != null && ivAvatar.getDrawable() instanceof BitmapDrawable) {
            bmp = ((BitmapDrawable) ivAvatar.getDrawable()).getBitmap();
        }

        if (avatarPath != null || bmp != null) {
            ChatAdapter.showFullScreenPhoto(this, ivAvatar, bmp, avatarPath);
        } else {
            PrimeNotification.INSTANCE.show(this, "Аватар отсутствует", null);
        }
    }

    private boolean isDeletionPending = false;
    private final Handler deletionHandler = new Handler(Looper.getMainLooper());
    private final Runnable performDeletionRunnable = new Runnable() {
        @Override
        public void run() {
            if (isDeletionPending) {
                isDeletionPending = false;
                performCompleteChatDeletion();
            }
        }
    };

    private void initiateChatDeletionWithUndo() {
        isDeletionPending = true;
        
        PrimeNotification.INSTANCE.show(this, "Удаление чата с " + targetUsername + "...", () -> {
            isDeletionPending = false;
            deletionHandler.removeCallbacks(performDeletionRunnable);
            PrimeNotification.show(ChatPersonActivity.this, "Удаление отменено");
            return Unit.INSTANCE;
        });

        deletionHandler.postDelayed(performDeletionRunnable, 3000L);
    }

    private void checkPermissionsAndStartRole(boolean asServer) {
        Log.d(TAG, "Role clicked: " + asServer);
        pendingRoleAsServer = asServer;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(new String[]{
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_SCAN
                });
                return;
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
        pendingRoleAsServer = null;
        startPrimeConnection();
    }

    private void setupMockMode() {
        setStatusWithAnimation(isOnlineExpected ? "В сети (Локальный режим)" : "Не в сети (Локальный режим)", R.color.prime_text_secondary);
    }

    public static int getAppVersionCode(Context context) {
        if (context == null) return 1;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return (int) context.getPackageManager().getPackageInfo(context.getPackageName(), 0).getLongVersionCode();
            } else {
                return (int) PackageInfoCompat.getLongVersionCode(context.getPackageManager().getPackageInfo(context.getPackageName(), 0));
            }
        } catch (Exception e) {
            return 1;
        }
    }

    private int resolveColor(int colorResOrValue) {
        if ((colorResOrValue >>> 24) == 0x7f || (colorResOrValue >>> 24) == 0x01) {
            try {
                return ContextCompat.getColor(this, colorResOrValue);
            } catch (Exception ignored) {}
        }
        return colorResOrValue;
    }

    private boolean isTransientActionStatusText(String text) {
        if (text == null) return false;
        return text.startsWith("Печатает") ||
                text.startsWith("Записывает") ||
                text.startsWith("Отправка") ||
                text.startsWith("Выбирает") ||
                text.startsWith("Смотрит") ||
                text.startsWith("Слушает") ||
                text.startsWith("В режиме чтения");
    }

    private void setStatusWithAnimation(String newText, int colorResOrValue) {
        setStatusWithAnimation(newText, colorResOrValue, true);
    }

    private void setStatusWithAnimation(String newText, int colorResOrValue, boolean stopAnimation) {
        if (stopAnimation) {
            stopAnimatingStatus();
        }
        if (tvChatStatus == null) return;

        if (isNotesChat()) {
            tvChatStatus.setText("Личное пространство");
            tvChatStatus.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.prime_brand));
            return;
        }

        int textColor = resolveColor(colorResOrValue);
        CharSequence currentText = tvChatStatus.getText();
        String currentStr = currentText != null ? currentText.toString() : "";
        if (Objects.equals(currentStr, newText) && tvChatStatus.getAlpha() >= 0.95f && tvChatStatus.getTranslationY() == 0f) {
            tvChatStatus.setTextColor(textColor);
            return;
        }

        boolean sameTransientGroup = isTransientActionStatusText(currentStr) && isTransientActionStatusText(newText);
        if (sameTransientGroup || !stopAnimation) {
            setStatusTextDirect(newText, textColor);
            return;
        }

        try {
            sendBroadcast(new Intent("com.messenger.prime.STATUS_UPDATED").setPackage(getPackageName()));
        } catch (Exception ignored) {}

        tvChatStatus.animate().cancel();
        if (PrimeTransitions.areAnimationsDisabled(this)) {
            tvChatStatus.setText(newText);
            tvChatStatus.setTextColor(textColor);
            tvChatStatus.setTranslationY(0f);
            tvChatStatus.setAlpha(1f);
            return;
        }
        float shift = 8f * getResources().getDisplayMetrics().density;
        tvChatStatus.animate()
                .translationY(shift)
                .alpha(0f)
                .setDuration(110)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    if (tvChatStatus == null) return;
                    tvChatStatus.setText(newText);
                    tvChatStatus.setTextColor(textColor);
                    tvChatStatus.setTranslationY(-shift);
                    tvChatStatus.animate()
                            .translationY(0f)
                            .alpha(1f)
                            .setDuration(130)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .start();
                }).start();
    }

    private void setOnlineStatusIndicator(boolean connected) {
        View viewStatus = findViewById(R.id.viewOnlineStatus);
        if (viewStatus != null) {
            viewStatus.setVisibility(connected ? View.VISIBLE : View.GONE);
        }
    }

    private final Handler statusAnimHandler = new Handler(Looper.getMainLooper());
    private int statusDotCount = 0;
    private String currentBaseStatus = "";
    private int currentStatusColor = Color.parseColor("#4CAF50");

    private CharSequence formatStatusWithFixedDots(String base, int visibleDots) {
        String full = base + "...";
        if (visibleDots >= 3) return full;
        android.text.SpannableString spannable = new android.text.SpannableString(full);
        int hiddenStart = base.length() + Math.max(0, visibleDots);
        spannable.setSpan(
                new android.text.style.ForegroundColorSpan(Color.TRANSPARENT),
                hiddenStart,
                full.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        );
        return spannable;
    }

    private final Runnable statusAnimRunnable = new Runnable() {
        @Override
        public void run() {
            if (currentBaseStatus == null || currentBaseStatus.isEmpty()) return;
            statusDotCount = (statusDotCount + 1) % 4; // 0..3 visible dots with fixed width
            if (tvChatStatus != null) {
                tvChatStatus.setText(formatStatusWithFixedDots(currentBaseStatus, statusDotCount));
                tvChatStatus.setTextColor(resolveColor(currentStatusColor));
            }
            statusAnimHandler.postDelayed(this, 500);
        }
    };

    private void setStatusTextDirect(String newText, int colorResOrValue) {
        if (tvChatStatus == null) return;
        int finalColor = resolveColor(colorResOrValue);
        tvChatStatus.setText(newText);
        tvChatStatus.setTextColor(finalColor);
    }

    private void startAnimatingStatus(String baseStatus, int colorResOrValue) {
        String cleanBase = (baseStatus != null && baseStatus.endsWith("..."))
                ? baseStatus.substring(0, baseStatus.length() - 3)
                : (baseStatus != null ? baseStatus : "");
        int color = resolveColor(colorResOrValue);
        if (Objects.equals(currentBaseStatus, cleanBase) && currentStatusColor == color) {
            return;
        }
        statusAnimHandler.removeCallbacks(statusAnimRunnable);
        currentBaseStatus = cleanBase;
        currentStatusColor = color;
        statusDotCount = 0;

        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE);
        boolean disableAnim = sp.getBoolean("disable_animations", false);
        if (disableAnim) {
            setStatusTextDirect(cleanBase + "...", currentStatusColor);
        } else {
            if (tvChatStatus != null) {
                tvChatStatus.animate().cancel();
                tvChatStatus.setTranslationY(0f);
                tvChatStatus.setAlpha(1f);
                tvChatStatus.setText(formatStatusWithFixedDots(cleanBase, 0));
                tvChatStatus.setTextColor(currentStatusColor);
            }
        }
        statusAnimHandler.postDelayed(statusAnimRunnable, 500);
    }

    private void stopAnimatingStatus() {
        statusAnimHandler.removeCallbacks(statusAnimRunnable);
        currentBaseStatus = "";
    }

    private Bitmap createLetterAvatar(String name, int sizePx) {
        if (name == null || name.trim().isEmpty()) name = "P";
        String letter = name.trim().substring(0, 1).toUpperCase(Locale.getDefault());
        int color = getAvatarColor(name);

        Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint);

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(sizePx * 0.45f);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextAlign(Paint.Align.CENTER);

        float y = sizePx / 2f - (textPaint.descent() + textPaint.ascent()) / 2f;
        canvas.drawText(letter, sizePx / 2f, y, textPaint);

        return bitmap;
    }

    private boolean isGenericName(String name) {
        if (name == null) return true;
        String trimmed = name.trim().toLowerCase(Locale.US);
        return trimmed.isEmpty() ||
                trimmed.equals("собеседник") ||
                trimmed.equals("prime собеседник") ||
                trimmed.equals("пользователь") ||
                trimmed.equals("prime user") ||
                trimmed.equals("контакт") ||
                trimmed.equals("1") ||
                trimmed.equals("null");
    }

    private boolean isLocalUserKey(String key) {
        if (key == null || key.trim().isEmpty()) return true;
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        String currentUser = sp.getString("current_user", "");
        String myDisplayName = sp.getString(currentUser + "_name", currentUser);

        return key.equalsIgnoreCase(currentUser) ||
                key.equalsIgnoreCase(myDisplayName) ||
                (localUsername != null && !localUsername.isEmpty() && key.equalsIgnoreCase(localUsername)) ||
                isGenericName(key);
    }

    private String lastLoadedAvatarTag = null;

    private void updateAvatarUi(String avatarUri, String name) {
        ImageView ivChatAvatar = findViewById(R.id.ivChatAvatar);
        if (ivChatAvatar == null) return;
        AvatarFrameLayout avatarFrameChatHeader = findViewById(R.id.avatarFrameChatHeader);

        if (isNotesChat()) {
            if (avatarFrameChatHeader != null) {
                AvatarFrameHelper.applyPeerAvatarFrame(avatarFrameChatHeader, this, AvatarFrameHelper.DEFAULT_FRAME_KEY, 1.5f);
            }
            return;
        }

        String avatarToLoad = AvatarManager.getContactAvatarUriOrFile(this, targetUsername, name, deviceAddress);
        if (avatarToLoad == null) avatarToLoad = avatarUri;

        String frameKey = AccountManager.getPeerAvatarFrame(this, targetUsername, deviceAddress);
        if (avatarFrameChatHeader != null) {
            AvatarFrameHelper.applyPeerAvatarFrame(avatarFrameChatHeader, this, frameKey, 1.5f);
        }

        String currentTag = (avatarToLoad != null ? avatarToLoad : "") + "::" + (name != null ? name : "") + "::" + frameKey;
        if (Objects.equals(lastLoadedAvatarTag, currentTag) && ivChatAvatar.getDrawable() != null) {
            return;
        }
        lastLoadedAvatarTag = currentTag;

        AvatarManager.invalidateAvatarFileCache();
        if (!AvatarFrameHelper.DEFAULT_FRAME_KEY.equals(frameKey)) {
            int sizePx = (int) (40 * getResources().getDisplayMetrics().density);
            AvatarFrameHelper.loadFullBleedAvatar(this, avatarToLoad, ivChatAvatar, name != null ? name : "", sizePx);
        } else if (avatarToLoad != null && !avatarToLoad.isEmpty()) {
            AvatarUtilsKt.loadAvatarIntoView(this, avatarToLoad, ivChatAvatar, name != null ? name : "");
        } else {
            Bitmap letterBmp = createLetterAvatar(name != null ? name : "P", 120);
            ivChatAvatar.setImageBitmap(letterBmp);
        }
    }

    public static int parseVersionCode(String verVal) {
        if (verVal == null || verVal.trim().isEmpty()) return -1;
        String clean = verVal.trim().toLowerCase(Locale.ROOT).replace("v", "");
        if (clean.contains("desk")) return -1;
        try {
            if (clean.contains(".")) {
                String[] parts = clean.split("\\.");
                if (parts.length >= 2) {
                    int major = Integer.parseInt(parts[0]);
                    int minor = Integer.parseInt(parts[1]);
                    if (major == 0) return minor;
                    return major * 100 + minor;
                }
            }
            return Integer.parseInt(clean);
        } catch (Exception e) {
            return -1;
        }
    }

    private boolean isRecipientVersionBelow64() {
        if (isNotesChat()) return false;
        boolean isDesktop = isRemoteDesktop
                || AvatarManager.isDesktopContact(this, targetUsername, deviceAddress);
        return !ChatProtocolCompat.supportsVideoNotes(remoteVersionCode, isDesktop, remoteFeatures);
    }

    private boolean isRecipientVersionBelow65() {
        if (isNotesChat()) return false;
        return !supportsAttachmentReply();
    }

    private boolean supportsAttachmentReply() {
        if (isNotesChat()) return true;
        boolean isDesktop = isRemoteDesktop
                || AvatarManager.isDesktopContact(this, targetUsername, deviceAddress);
        return ChatProtocolCompat.supportsAttachmentReply(remoteVersionCode, isDesktop, remoteFeatures);
    }

    private boolean supportsAdaptiveGridLayout() {
        if (isNotesChat()) return true;
        boolean isDesktop = isRemoteDesktop
                || AvatarManager.isDesktopContact(this, targetUsername, deviceAddress);
        return ChatProtocolCompat.supportsAdaptiveGridLayout(remoteVersionCode, isDesktop, remoteFeatures);
    }

    private boolean supportsEditAttachments() {
        if (isNotesChat()) return true;
        boolean isDesktop = isRemoteDesktop
                || AvatarManager.isDesktopContact(this, targetUsername, deviceAddress);
        return ChatProtocolCompat.supportsEditAttachments(remoteVersionCode, isDesktop, remoteFeatures);
    }

    private void sendUpdateTextToRecipient() {
        try {
            long timestamp = System.currentTimeMillis();
            String msgId = sanitizeMsgIdPrefix(localUsername) + "_" + timestamp + "_" + UUID.randomUUID().toString();
            String updateText = "Это сообщение доступно в более свежей версии приложения Prime. Пожалуйста, обновите приложение до последней версии в настройках или по ссылке https://github.com/Vaniahorosh/Prime_messenger/releases";
            String packetContent = msgId + ":::" + updateText;
            sendPacket(TYPE_TEXT, packetContent.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            Log.e(TAG, "Error sending update text packet", e);
        }
    }

    private void sendVoiceMessage(String path, java.util.List<Integer> amps) {
        if (path == null) return;
        File voiceFile = new File(path);
        if (!voiceFile.exists()) return;

        if (isRecipientVersionBelow64()) {
            sendUpdateTextToRecipient();
            return;
        }

        String durStr = "00:00";
        MediaMetadataRetriever mmr = null;
        try {
            mmr = new MediaMetadataRetriever();
            mmr.setDataSource(voiceFile.getAbsolutePath());
            String d = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (d != null) {
                long ms = Long.parseLong(d);
                long sec = (ms / 1000) % 60;
                long min = (ms / 1000) / 60;
                durStr = String.format(Locale.US, "%02d:%02d", min, sec);
            }
        } catch (Exception ignored) {
        } finally {
            if (mmr != null) {
                try { mmr.release(); } catch (Exception ignored) {}
            }
        }

        PendingAttachmentItem pendingItem = new PendingAttachmentItem(
            Uri.fromFile(voiceFile),
            voiceFile.getAbsolutePath(),
            voiceFile.getName(),
            voiceFile.length(),
            false,
            true,
            ChatMessage.MessageType.VOICE,
            null,
            durStr
        );
        pendingItem.waveformChunks = amps;
        sendVideoOrFile(pendingItem, "Голосовое сообщение");
    }

    private int getAvatarColor(String name) {
        if (name == null) name = "Prime";
        String[] colors = new String[]{"#F44336", "#E91E63", "#9C27B0", "#673AB7", "#3F51B5", "#2196F3", "#03A9F4", "#00BCD4", "#009688", "#4CAF50", "#8BC34A", "#CDDC39", "#FFEB3B", "#FFC107", "#FF9800", "#FF5722"};
        int hash = name.hashCode();
        int index = (hash == Integer.MIN_VALUE ? 0 : Math.abs(hash)) % colors.length;
        return Color.parseColor(colors[index]);
    }

    private void addMessageToUI(ChatMessage message) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            runOnUiThread(() -> addMessageToUI(message));
            return;
        }
        if (message == null) return;
        if (message.getText() != null && message.getText().startsWith("HANDSHAKE:")) return;

        if (isNotesChat()) {
            message.setMessageStatus(MessageStatus.NONE);
            allNotesMessages.add(message);
            ChatHistoryManager.saveMessage(this, targetUsername, message);
            String lastNotePreview = NotesHelper.formatNotePreview(message);
            saveLastMessageToChatList(lastNotePreview, MessageStatus.NONE, false, "ONLINE");

            if (activeNotesFilter != NotesHelper.NotesFilter.ALL
                    && !NotesHelper.matchesFilter(message, activeNotesFilter, getNotesPinnedIdSet())) {
                activeNotesFilter = NotesHelper.NotesFilter.ALL;
                refreshNotesFilterChips();
                applyNotesFilter();
            } else {
                chatAdapter.addMessageAnimated(message);
                refreshNotesFilterChips();
                updateNotesEmptyState();
            }
            if (rvMessages != null) {
                rvMessages.post(() -> {
                    if (chatAdapter != null && chatAdapter.getItemCount() > 0) {
                        rvMessages.smoothScrollToPosition(chatAdapter.getItemCount() - 1);
                    }
                });
            }
            return;
        }

        if (!message.isOutgoing() && isActivityForeground) {
            message.setMessageStatus(MessageStatus.READ);
        }

        chatAdapter.addMessageAnimated(message);
        if (rvMessages != null) {
            rvMessages.post(() -> {
                if (chatAdapter != null && chatAdapter.getItemCount() > 0) {
                    rvMessages.smoothScrollToPosition(chatAdapter.getItemCount() - 1);
                }
            });
        }

        // Save to persistence
        ChatHistoryManager.saveMessage(this, targetUsername, message);
        String lastMsg = ChatMessage.getSummaryDescription(message);
        saveLastMessageToChatList(
            lastMsg,
            message.isOutgoing() ? message.getMessageStatus() : MessageStatus.NONE,
            false,
            "ONLINE"
        );
    }

    private void showNotesMenu(View anchor) {
        if (anchor == null) anchor = findViewById(R.id.layoutHeaderNotesIsland);
        if (anchor == null) anchor = findViewById(R.id.layoutHeader);

        PrimePopupMenu menu = PrimePopupMenu.create(this, anchor);

        menu.addItem("Новый список", R.drawable.ic_format_list_bulleted, false, () -> {
            openAttachmentPanelForMode(3);
            return kotlin.Unit.INSTANCE;
        });

        menu.addItem("Поиск по заметкам", R.drawable.ic_search, false, () -> {
            showInChatSearchBar();
            return kotlin.Unit.INSTANCE;
        });

        menu.addItem("Ключевые моменты", R.drawable.ic_star, false, () -> {
            openKeyMomentsPopup(null);
            return kotlin.Unit.INSTANCE;
        });

        menu.addItem("Экспорт заметок", R.drawable.ic_share, false, () -> {
            exportNotes();
            return kotlin.Unit.INSTANCE;
        });

        menu.addItem("Больше", R.drawable.ic_more, false, () -> {
            openPersonInformationActivity();
            return kotlin.Unit.INSTANCE;
        });

        menu.addItem("В начало", R.drawable.ic_arrow_up, false, () -> {
            if (chatAdapter != null && chatAdapter.getItemCount() > 0 && rvMessages != null) {
                rvMessages.scrollToPosition(0);
            }
            return kotlin.Unit.INSTANCE;
        });

        menu.addItem("Команды плагинов", R.drawable.ic_extension, false, () -> {
            showPluginCommandsDialog();
            return kotlin.Unit.INSTANCE;
        });

        List<ChatHistoryManager.PinnedMessageItem> pinnedList = ChatHistoryManager.getPinnedMessages(this, targetUsername, deviceAddress);
        if (pinnedList != null && !pinnedList.isEmpty()) {
            menu.addItem("Показать закреп.", R.drawable.ic_pin, false, () -> {
                ChatHistoryManager.setPinnedBarHidden(this, targetUsername, deviceAddress, false);
                setupPinnedMessageBar();
                return kotlin.Unit.INSTANCE;
            });
        }

        menu.show();
    }

    private void showAvatarMenu(View anchor) {
        if (isNotesChat()) {
            showNotesMenu(anchor);
            return;
        }
        String name = isNotesChat() ? "Заметки" : AvatarManager.getContactDisplayName(this, deviceAddress, targetUsername, targetUsername);
        boolean isBarHidden = ChatHistoryManager.isPinnedBarHidden(this, targetUsername, deviceAddress);
        boolean hasPinned = !ChatHistoryManager.getPinnedMessages(this, targetUsername, deviceAddress).isEmpty();
        boolean canShowPinned = isBarHidden && hasPinned;

        PrimePopupMenu menu = PrimePopupMenu.create(this, anchor);
        
        if (!isNotesChat()) {
            menu.addItem("Профиль", R.drawable.ic_person, false, () -> {
                openPersonInformationActivity();
                return kotlin.Unit.INSTANCE;
            });
        }

        menu.addItem("В начало", R.drawable.ic_arrow_up, false, () -> {
            if (chatAdapter != null && chatAdapter.getItemCount() > 0 && rvMessages != null) {
                rvMessages.scrollToPosition(0);
            }
            return kotlin.Unit.INSTANCE;
        });

        menu.addItem("Поиск по чату", R.drawable.ic_search, false, () -> {
            showInChatSearchBar();
            return kotlin.Unit.INSTANCE;
        });

        menu.addItem("Ключевые моменты", R.drawable.ic_star, false, () -> {
            openKeyMomentsPopup(null);
            return kotlin.Unit.INSTANCE;
        });

        if (canShowPinned) {
            menu.addItem("Показать закреп.", R.drawable.ic_pin, false, () -> {
                ChatHistoryManager.setPinnedBarHidden(this, targetUsername, deviceAddress, false);
                setupPinnedMessageBar();
                PrimeNotification.INSTANCE.show(this, "Закрепленные сообщения восстановлены", null);
                return kotlin.Unit.INSTANCE;
            });
        }

        menu.addItem("Изменить обои", R.drawable.ic_photo, false, () -> {
            showWallpaperPicker();
            return kotlin.Unit.INSTANCE;
        });

        boolean isMuted = isChatMuted();
        if (isMuted) {
            menu.addItem("Включить звук", R.drawable.ic_done, false, () -> {
                setChatMuted(false, 0);
                PrimeNotification.INSTANCE.show(this, "Уведомления включены", null);
                return kotlin.Unit.INSTANCE;
            });
        } else {
            menu.addItem("Отключить звук", R.drawable.ic_notifications_off, false, () -> {
                showMuteDialog();
                return kotlin.Unit.INSTANCE;
            });
        }

        boolean readerMode = isReaderMode();
        menu.addItem(readerMode ? "Отключить читателя" : "Режим читателя", readerMode ? R.drawable.ic_close : R.drawable.ic_book, false, () -> {
            boolean newMode = !readerMode;
            SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
            sp.edit().putBoolean("reader_mode_" + targetUsername, newMode)
                     .putBoolean("reader_mode_" + deviceAddress, newMode).apply();
            if (newMode) {
                disconnectCurrentChat();
                PrimeNotification.INSTANCE.show(this, "Включен режим читателя", null);
            } else {
                startPrimeConnection();
                PrimeNotification.INSTANCE.show(this, "Режим читателя отключен", null);
            }
            return kotlin.Unit.INSTANCE;
        });

        menu.addItem("Команды плагинов", R.drawable.ic_extension, false, () -> {
            showPluginCommandsDialog();
            return kotlin.Unit.INSTANCE;
        });

        menu.addItem("Удалить чат", R.drawable.ic_trash, true, () -> {
            String displayTitleName = (targetUsername != null && !BluetoothAdapter.checkBluetoothAddress(targetUsername)) ? targetUsername : "собеседником";
            PrimeBlurDialog.show(
                    this,
                    "Удалить чат с " + displayTitleName + "?",
                    "Вы уверены, что хотите полностью удалить данный чат и очистить всю переписку?",
                    "Удалить",
                    "Отмена",
                    null,
                    true,
                    null,
                    () -> {
                        performCompleteChatDeletion();
                        return kotlin.Unit.INSTANCE;
                    },
                    () -> kotlin.Unit.INSTANCE
            );
            return kotlin.Unit.INSTANCE;
        });

        menu.show();
    }

    private void showPluginCommandsDialog() {
        List<PluginCommandInfo> commands = PluginRuntime.getAvailableCommands(this);
        if (commands.isEmpty()) {
            PrimeBlurDialog.show(
                    this,
                    "Команды плагинов",
                    "Активных команд пока нет. Добавьте файлы плагинов или готовые пакеты в настройках.",
                    "Открыть плагины",
                    "Закрыть",
                    R.drawable.ic_extension,
                    false,
                    null,
                    () -> {
                        isOpeningSubActivity = true;
                        startActivity(new Intent(this, SettingsPluginsActivity.class));
                        return kotlin.Unit.INSTANCE;
                    },
                    () -> kotlin.Unit.INSTANCE
            );
            return;
        }

        String[] items = new String[commands.size() + 1];
        for (int i = 0; i < commands.size(); i++) {
            PluginCommandInfo info = commands.get(i);
            items[i] = info.getCommand() + "  ·  " + info.getPluginTitle();
        }
        items[commands.size()] = "Управление плагинами…";

        PrimeBlurDialog.showList(
                this,
                "Команды плагинов",
                items,
                R.drawable.ic_extension,
                (index, label) -> {
                    if (index == commands.size()) {
                        isOpeningSubActivity = true;
                        startActivity(new Intent(this, SettingsPluginsActivity.class));
                    } else if (etMessage != null) {
                        PluginCommandInfo selected = commands.get(index);
                        String insert = selected.getCommand() + " ";
                        etMessage.setText(insert);
                        etMessage.setSelection(insert.length());
                        etMessage.requestFocus();
                        updateActionButtonsVisibility(true);
                    }
                    return kotlin.Unit.INSTANCE;
                }
        );
    }

    private boolean isChatMuted() {
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        long muteUntilName = targetUsername != null ? sp.getLong("mute_until_" + targetUsername, 0L) : 0L;
        long muteUntilAddr = deviceAddress != null ? sp.getLong("mute_until_" + deviceAddress, 0L) : 0L;
        return (muteUntilName > now) || (muteUntilAddr > now);
    }

    private void setChatMuted(boolean muted, long durationMs) {
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        long muteUntil = muted ? (durationMs > 0 ? System.currentTimeMillis() + durationMs : Long.MAX_VALUE) : 0L;
        SharedPreferences.Editor editor = sp.edit();
        if (targetUsername != null && !targetUsername.isEmpty()) {
            editor.putLong("mute_until_" + targetUsername, muteUntil);
        }
        if (deviceAddress != null && !deviceAddress.isEmpty()) {
            editor.putLong("mute_until_" + deviceAddress, muteUntil);
        }
        editor.apply();
        ChatListNotifier.INSTANCE.notifyChanged();
    }

    private void showWallpaperPicker() {
        String name = isNotesChat() ? "Заметки" : AvatarManager.getContactDisplayName(this, deviceAddress, targetUsername, targetUsername);
        ChatWallpaperPickerBottomSheet dialog = new ChatWallpaperPickerBottomSheet(
                this,
                targetUsername,
                name,
                () -> {
                    MaterialShapesWallpaperView vWallpaper = findViewById(R.id.vWallpaperBackground);
                    if (vWallpaper != null) {
                        vWallpaper.setContactKey(targetUsername);
                        vWallpaper.refreshWallpaper();
                    }
                    return kotlin.Unit.INSTANCE;
                }
        );
        dialog.show();
    }

    private void showMuteDialog() {
        boolean isMuted = isChatMuted();
        String[] options;
        if (isMuted) {
            options = new String[]{"Включить звук", "На 1 час", "На 8 часов", "На 24 часа", "Навсегда"};
        } else {
            options = new String[]{"На 1 час", "На 8 часов", "На 24 часа", "Навсегда"};
        }

        String title = isMuted ? "Уведомления отключены" : "Отключить уведомления";
        PrimeBlurDialog.showList(this, title, options, null, (index, text) -> {
            if (isMuted) {
                switch (index) {
                    case 0:
                        setChatMuted(false, 0);
                        PrimeNotification.INSTANCE.show(this, "Уведомления включены", null);
                        break;
                    case 1:
                        setChatMuted(true, 60 * 60 * 1000L);
                        PrimeNotification.INSTANCE.show(this, "Звук выключен на 1 час", null);
                        break;
                    case 2:
                        setChatMuted(true, 8 * 60 * 60 * 1000L);
                        PrimeNotification.INSTANCE.show(this, "Звук выключен на 8 часов", null);
                        break;
                    case 3:
                        setChatMuted(true, 24 * 60 * 60 * 1000L);
                        PrimeNotification.INSTANCE.show(this, "Звук выключен на 24 часа", null);
                        break;
                    case 4:
                        setChatMuted(true, 0);
                        PrimeNotification.INSTANCE.show(this, "Звук выключен навсегда", null);
                        break;
                }
            } else {
                switch (index) {
                    case 0:
                        setChatMuted(true, 60 * 60 * 1000L);
                        PrimeNotification.INSTANCE.show(this, "Звук выключен на 1 час", null);
                        break;
                    case 1:
                        setChatMuted(true, 8 * 60 * 60 * 1000L);
                        PrimeNotification.INSTANCE.show(this, "Звук выключен на 8 часов", null);
                        break;
                    case 2:
                        setChatMuted(true, 24 * 60 * 60 * 1000L);
                        PrimeNotification.INSTANCE.show(this, "Звук выключен на 24 часа", null);
                        break;
                    case 3:
                        setChatMuted(true, 0);
                        PrimeNotification.INSTANCE.show(this, "Звук выключен навсегда", null);
                        break;
                }
            }
            return kotlin.Unit.INSTANCE;
        });
    }

    private boolean isNotesChat() {
        Intent curIntent = getIntent();
        if (curIntent != null && curIntent.getBooleanExtra("EXTRA_IS_NOTES", false)) {
            return true;
        }
        if ("notes_chat_item".equalsIgnoreCase(deviceAddress)) {
            return true;
        }
        return isNotesName(targetUsername);
    }

    private static boolean isNotesName(String value) {
        if (value == null) return false;
        return "Заметки".equalsIgnoreCase(value)
                || "notes_chat_item".equalsIgnoreCase(value)
                || "Заметки (Избранное)".equalsIgnoreCase(value)
                || "Notes".equalsIgnoreCase(value)
                || "Избранное".equalsIgnoreCase(value);
    }



    private void showKeyboard(View view) {
        if (view == null) return;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void openPersonInformationActivity() {
        if (isMultiSelectionActive || (chatAdapter != null && chatAdapter.isMultiSelectionMode())) {
            return;
        }
        Intent intent = new Intent(this, PersonInformationActivity.class);
        boolean isNotes = isNotesChat();
        intent.putExtra("EXTRA_IS_NOTES", isNotes);
        intent.putExtra("EXTRA_CHAT_NAME", isNotes ? "Заметки" : targetUsername);
        intent.putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress);

        if (!isNotes) {
            String avatarToPass = remoteAvatarUri;
            if (avatarToPass == null || avatarToPass.isEmpty()) {
                avatarToPass = AvatarManager.getContactAvatarUriOrFile(this, targetUsername, targetUsername, deviceAddress);
            }
            intent.putExtra("EXTRA_AVATAR_URI", avatarToPass);
            intent.putExtra("EXTRA_IS_ONLINE", isRemoteUserOnline);
        }

        setOpeningSubActivity(true);
        PrimeTransitions.startActivityWithTransition(this, intent);
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        String openMode = sp.getString("settings_partner_info_open_mode", "drag");
        if ("swipe".equals(openMode) && getResources().getConfiguration().smallestScreenWidthDp < 600) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, R.anim.prime_open_enter, R.anim.prime_open_exit);
            } else {
                overridePendingTransition(R.anim.prime_open_enter, R.anim.prime_open_exit);
            }
        }
    }

    private void showSearchDialog() {
        showInChatSearchBar();
    }

    private final List<ChatSearchEngine.SearchMatch> inChatSearchMatches = new ArrayList<>();
    private int inChatSearchCurrentIndex = -1;
    private String inChatSearchQuery = "";
    private Long inChatSearchDateFromMs = null;
    private Long inChatSearchDateToMs = null;
    private String inChatSearchDateLabel = null;
    private ChatSearchEngine.SenderFilter inChatSearchSenderFilter = ChatSearchEngine.SenderFilter.ALL;
    private ChatSearchEngine.ContentTypeFilter inChatSearchTypeFilter = ChatSearchEngine.ContentTypeFilter.ALL;
    private TextView chipSearchDate;
    private TextView chipSearchSender;
    private TextView chipSearchMedia;
    private TextView chipSearchFiles;
    private TextView chipSearchVoice;
    private TextView chipSearchMusic;
    private TextView chipSearchLinks;
    private TextView chipSearchReactions;
    private TextView chipSearchPinned;

    private int currentPinnedIndex = 0;

    private void hidePinnedMessageBarAnimated(View pinnedBar) {
        if (pinnedBar == null) return;
        pinnedBar.animate().cancel();
        if (pinnedBar.getVisibility() == View.VISIBLE) {
            if (PrimeTransitions.areAnimationsDisabled(this)) {
                pinnedBar.setVisibility(View.GONE);
                pinnedBar.setTranslationY(0f);
                pinnedBar.setAlpha(1f);
                BlurViewKt.setBlurAutoUpdateSafe(pinnedBar, false);
                return;
            }
            float density = getResources().getDisplayMetrics().density;
            pinnedBar.animate()
                    .alpha(0f)
                    .translationY(-14f * density)
                    .setDuration(140L)
                    .setInterpolator(new AccelerateInterpolator())
                    .withEndAction(() -> {
                        pinnedBar.setVisibility(View.GONE);
                        pinnedBar.setTranslationY(0f);
                        pinnedBar.setAlpha(1f);
                        BlurViewKt.setBlurAutoUpdateSafe(pinnedBar, false);
                    })
                    .start();
        } else {
            pinnedBar.setVisibility(View.GONE);
            BlurViewKt.setBlurAutoUpdateSafe(pinnedBar, false);
        }
    }

    private void setupPinnedMessageBar() {
        View pinnedBar = findViewById(R.id.layoutPinnedMessageBar);
        if (pinnedBar == null) return;

        if (ChatHistoryManager.isPinnedBarHidden(this, targetUsername, deviceAddress)) {
            hidePinnedMessageBarAnimated(pinnedBar);
            return;
        }

        List<ChatHistoryManager.PinnedMessageItem> pinnedList = ChatHistoryManager.getPinnedMessages(this, targetUsername, deviceAddress);

        if (pinnedList == null || pinnedList.isEmpty()) {
            hidePinnedMessageBarAnimated(pinnedBar);
            return;
        }

        BlurViewKt.setBlurAutoUpdateSafe(pinnedBar, true);
        float density = getResources().getDisplayMetrics().density;
        if (pinnedBar.getVisibility() != View.VISIBLE) {
            pinnedBar.animate().cancel();
            pinnedBar.setVisibility(View.VISIBLE);
            if (PrimeTransitions.areAnimationsDisabled(this)) {
                pinnedBar.setAlpha(1f);
                pinnedBar.setTranslationY(0f);
            } else {
                pinnedBar.setAlpha(0f);
                pinnedBar.setTranslationY(-14f * density);
                pinnedBar.animate()
                        .alpha(1.0f)
                        .translationY(0f)
                        .setDuration(170L)
                        .setInterpolator(new FastOutSlowInInterpolator())
                        .start();
            }
        }

        if (currentPinnedIndex >= pinnedList.size()) {
            currentPinnedIndex = 0;
        }

        ChatHistoryManager.PinnedMessageItem currentItem = pinnedList.get(currentPinnedIndex);

        TextView tvTitle = findViewById(R.id.tvPinnedMessageTitle);
        if (tvTitle != null) {
            if (pinnedList.size() > 1) {
                tvTitle.setText("Закрепленное сообщение " + (currentPinnedIndex + 1) + " из " + pinnedList.size());
            } else {
                tvTitle.setText("Закрепленное сообщение");
            }
        }

        TextView tvPreview = findViewById(R.id.tvPinnedMessagePreview);
        if (tvPreview != null) {
            tvPreview.setText(currentItem.text != null && !currentItem.text.isEmpty() ? currentItem.text : "Закрепленное сообщение");
        }

        View content = findViewById(R.id.layoutPinnedContent);
        if (content != null) {
            content.setOnClickListener(v -> {
                if (chatAdapter != null && rvMessages != null) {
                    int pos = chatAdapter.findPositionByMessageId(currentItem.id);
                    if (pos != -1) {
                        rvMessages.scrollToPosition(pos);
                        chatAdapter.highlightMessageAtPosition(pos);
                    } else {
                        PrimeNotification.show(this, "Сообщение не найдено в истории");
                    }
                    if (pinnedList.size() > 1) {
                        currentPinnedIndex = (currentPinnedIndex + 1) % pinnedList.size();
                        setupPinnedMessageBar();
                    }
                }
            });
        }

        ImageButton btnUnpin = findViewById(R.id.btnUnpinMessage);
        if (btnUnpin != null) {
            btnUnpin.setOnClickListener(v -> {
                String textPreview = currentItem.text;
                if (textPreview != null && textPreview.length() > 30) {
                    textPreview = textPreview.substring(0, 30) + "...";
                }
                String dialogMsg = (textPreview != null && !textPreview.isEmpty()) ?
                        "Открепить сообщение «" + textPreview + "» из верха чата?" : "Вы действительно хотите открепить это сообщение?";

                PrimeBlurDialog.showConfirmation(
                        this,
                        "Открепить сообщение?",
                        dialogMsg,
                        "Открепить",
                        "Отмена",
                        true,
                        () -> {
                            ChatHistoryManager.removePinnedMessage(this, targetUsername, currentItem.id);
                            if (currentPinnedIndex >= pinnedList.size() - 1) {
                                currentPinnedIndex = 0;
                            }
                            setupPinnedMessageBar();
                            PrimeNotification.INSTANCE.show(this, "Сообщение откреплено", null);
                        }
                );
            });
        }

        ImageButton btnCloseBar = findViewById(R.id.btnClosePinnedBar);
        if (btnCloseBar != null) {
            btnCloseBar.setOnClickListener(v -> {
                ChatHistoryManager.setPinnedBarHidden(this, targetUsername, deviceAddress, true);
                hidePinnedMessageBarAnimated(pinnedBar);
            });
        }
    }

    private void setupInChatSearchBar() {
        View searchBar = findViewById(R.id.layoutInChatSearchBar);
        if (searchBar == null) return;

        EditText etSearch = findViewById(R.id.etInChatSearch);
        ImageButton btnPrev = findViewById(R.id.btnInChatSearchPrev);
        ImageButton btnNext = findViewById(R.id.btnInChatSearchNext);
        ImageButton btnMoments = findViewById(R.id.btnInChatSearchMoments);
        ImageButton btnClose = findViewById(R.id.btnCloseInChatSearch);

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> hideInChatSearchBar());
        }

        if (btnPrev != null) {
            btnPrev.setOnClickListener(v -> navigateSearchMatch(-1));
        }

        if (btnNext != null) {
            btnNext.setOnClickListener(v -> navigateSearchMatch(1));
        }

        if (btnMoments != null) {
            btnMoments.setOnClickListener(v -> {
                String q = etSearch != null ? etSearch.getText().toString().trim() : "";
                openKeyMomentsPopup(q.isEmpty() ? null : q);
            });
        }

        if (etSearch != null) {
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    inChatSearchQuery = s != null ? s.toString().trim() : "";
                    performInChatSearch();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
            etSearch.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    if (inChatSearchMatches.isEmpty()) {
                        performInChatSearch();
                    } else {
                        navigateSearchMatch(-1);
                    }
                    return true;
                }
                return false;
            });
        }

        setupInChatSearchFilterChips();
    }

    private void setupInChatSearchFilterChips() {
        LinearLayout container = findViewById(R.id.layoutInChatSearchFilters);
        if (container == null) return;
        container.removeAllViews();

        chipSearchDate = createSearchFilterChip("Дата", false, v -> showInChatSearchDateMenu());
        chipSearchSender = createSearchFilterChip("Автор: Все", true, v -> {
            if (inChatSearchSenderFilter == ChatSearchEngine.SenderFilter.ALL) {
                inChatSearchSenderFilter = ChatSearchEngine.SenderFilter.OUTGOING;
            } else if (inChatSearchSenderFilter == ChatSearchEngine.SenderFilter.OUTGOING) {
                inChatSearchSenderFilter = ChatSearchEngine.SenderFilter.INCOMING;
            } else {
                inChatSearchSenderFilter = ChatSearchEngine.SenderFilter.ALL;
            }
            refreshInChatSearchFilterChips();
            performInChatSearch();
        });
        chipSearchMedia = createSearchTypeChip("Медиа", ChatSearchEngine.ContentTypeFilter.MEDIA);
        chipSearchFiles = createSearchTypeChip("Файлы", ChatSearchEngine.ContentTypeFilter.FILES);
        chipSearchVoice = createSearchTypeChip("Голосовые", ChatSearchEngine.ContentTypeFilter.VOICE_VIDEO_NOTE);
        chipSearchMusic = createSearchTypeChip("Музыка", ChatSearchEngine.ContentTypeFilter.MUSIC);
        chipSearchLinks = createSearchTypeChip("Ссылки", ChatSearchEngine.ContentTypeFilter.LINKS);
        chipSearchReactions = createSearchTypeChip("Реакции", ChatSearchEngine.ContentTypeFilter.REACTIONS);
        chipSearchPinned = createSearchTypeChip("Закрепы", ChatSearchEngine.ContentTypeFilter.PINNED);

        container.addView(chipSearchDate);
        container.addView(chipSearchSender);
        container.addView(chipSearchMedia);
        container.addView(chipSearchFiles);
        container.addView(chipSearchVoice);
        container.addView(chipSearchMusic);
        container.addView(chipSearchLinks);
        container.addView(chipSearchReactions);
        container.addView(chipSearchPinned);

        if (isNotesChat()) {
            chipSearchSender.setVisibility(View.GONE);
            chipSearchReactions.setVisibility(View.GONE);
        }

        refreshInChatSearchFilterChips();
    }

    private TextView createSearchTypeChip(String label, ChatSearchEngine.ContentTypeFilter typeFilter) {
        return createSearchFilterChip(label, true, v -> {
            inChatSearchTypeFilter = (inChatSearchTypeFilter == typeFilter)
                    ? ChatSearchEngine.ContentTypeFilter.ALL
                    : typeFilter;
            refreshInChatSearchFilterChips();
            performInChatSearch();
        });
    }

    private TextView createSearchFilterChip(String label, boolean addStartMargin, View.OnClickListener listener) {
        float density = getResources().getDisplayMetrics().density;
        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextSize(12f);
        chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        chip.setGravity(Gravity.CENTER);
        chip.setSingleLine(true);
        chip.setMinHeight((int) (32 * density));
        chip.setPadding((int) (12 * density), (int) (4 * density), (int) (12 * density), (int) (4 * density));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        if (addStartMargin) {
            lp.setMarginStart((int) (8 * density));
        }
        chip.setLayoutParams(lp);
        chip.setClickable(true);
        chip.setFocusable(true);
        UIExtensionsKt.addBounceTouchEffect(chip);
        chip.setOnClickListener(listener);
        return chip;
    }

    private void refreshInChatSearchFilterChips() {
        if (chipSearchDate == null) return;
        float density = getResources().getDisplayMetrics().density;
        int accentColor = ColorAccentManager.getCurrentAccentColor(this);
        int onAccentColor = ColorAccentManager.getOnAccentColor(accentColor);
        int fillSurface = ColorUtils.setAlphaComponent(ContextCompat.getColor(this, R.color.prime_search_bg), 195);
        int strokeColor = ContextCompat.getColor(this, R.color.chat_island_stroke);
        int textPrimary = ContextCompat.getColor(this, R.color.prime_text_primary);

        boolean dateActive = inChatSearchDateFromMs != null;
        chipSearchDate.setText(dateActive && inChatSearchDateLabel != null ? inChatSearchDateLabel : "Дата");
        styleSearchChip(chipSearchDate, dateActive, density, accentColor, onAccentColor, fillSurface, strokeColor, textPrimary);

        boolean senderActive = inChatSearchSenderFilter != ChatSearchEngine.SenderFilter.ALL;
        String senderText;
        if (inChatSearchSenderFilter == ChatSearchEngine.SenderFilter.OUTGOING) {
            senderText = "Автор: Мои";
        } else if (inChatSearchSenderFilter == ChatSearchEngine.SenderFilter.INCOMING) {
            senderText = "Автор: Собеседник";
        } else {
            senderText = "Автор: Все";
        }
        chipSearchSender.setText(senderText);
        styleSearchChip(chipSearchSender, senderActive, density, accentColor, onAccentColor, fillSurface, strokeColor, textPrimary);

        styleSearchChip(chipSearchMedia, inChatSearchTypeFilter == ChatSearchEngine.ContentTypeFilter.MEDIA, density, accentColor, onAccentColor, fillSurface, strokeColor, textPrimary);
        styleSearchChip(chipSearchFiles, inChatSearchTypeFilter == ChatSearchEngine.ContentTypeFilter.FILES, density, accentColor, onAccentColor, fillSurface, strokeColor, textPrimary);
        styleSearchChip(chipSearchVoice, inChatSearchTypeFilter == ChatSearchEngine.ContentTypeFilter.VOICE_VIDEO_NOTE, density, accentColor, onAccentColor, fillSurface, strokeColor, textPrimary);
        styleSearchChip(chipSearchMusic, inChatSearchTypeFilter == ChatSearchEngine.ContentTypeFilter.MUSIC, density, accentColor, onAccentColor, fillSurface, strokeColor, textPrimary);
        styleSearchChip(chipSearchLinks, inChatSearchTypeFilter == ChatSearchEngine.ContentTypeFilter.LINKS, density, accentColor, onAccentColor, fillSurface, strokeColor, textPrimary);
        styleSearchChip(chipSearchReactions, inChatSearchTypeFilter == ChatSearchEngine.ContentTypeFilter.REACTIONS, density, accentColor, onAccentColor, fillSurface, strokeColor, textPrimary);
        styleSearchChip(chipSearchPinned, inChatSearchTypeFilter == ChatSearchEngine.ContentTypeFilter.PINNED, density, accentColor, onAccentColor, fillSurface, strokeColor, textPrimary);
    }

    private void styleSearchChip(
            TextView chip,
            boolean selected,
            float density,
            int accentColor,
            int onAccentColor,
            int fillSurface,
            int strokeColor,
            int textPrimary
    ) {
        if (chip == null) return;
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(12f * density);
        if (selected) {
            bg.setColor(accentColor);
            chip.setTextColor(onAccentColor);
        } else {
            bg.setColor(fillSurface);
            chip.setTextColor(textPrimary);
        }
        chip.setBackground(bg);
    }

    private void showInChatSearchDateMenu() {
        String[] options = (inChatSearchDateFromMs != null)
                ? new String[]{"Сегодня", "Вчера", "За последние 7 дней", "Выбрать дату", "Сбросить дату"}
                : new String[]{"Сегодня", "Вчера", "За последние 7 дней", "Выбрать дату"};
        PrimeBlurDialog.showList(this, "Фильтр по дате", options, null, (index, label) -> {
            if (index == 0) {
                kotlin.Pair<Long, Long> bounds = ChatSearchEngine.dayBoundsForTimestamp(System.currentTimeMillis());
                inChatSearchDateFromMs = bounds.getFirst();
                inChatSearchDateToMs = bounds.getSecond();
                inChatSearchDateLabel = "Сегодня";
                refreshInChatSearchFilterChips();
                performInChatSearch();
            } else if (index == 1) {
                Calendar cal = Calendar.getInstance();
                cal.add(Calendar.DAY_OF_YEAR, -1);
                kotlin.Pair<Long, Long> bounds = ChatSearchEngine.dayBoundsForTimestamp(cal.getTimeInMillis());
                inChatSearchDateFromMs = bounds.getFirst();
                inChatSearchDateToMs = bounds.getSecond();
                inChatSearchDateLabel = "Вчера";
                refreshInChatSearchFilterChips();
                performInChatSearch();
            } else if (index == 2) {
                Calendar cal = Calendar.getInstance();
                cal.add(Calendar.DAY_OF_YEAR, -6);
                kotlin.Pair<Long, Long> startBounds = ChatSearchEngine.dayBoundsForTimestamp(cal.getTimeInMillis());
                kotlin.Pair<Long, Long> endBounds = ChatSearchEngine.dayBoundsForTimestamp(System.currentTimeMillis());
                inChatSearchDateFromMs = startBounds.getFirst();
                inChatSearchDateToMs = endBounds.getSecond();
                inChatSearchDateLabel = "За 7 дней";
                refreshInChatSearchFilterChips();
                performInChatSearch();
            } else if (index == 3) {
                Calendar cal = Calendar.getInstance();
                new DatePickerDialog(
                        this,
                        (view, year, month, dayOfMonth) -> {
                            Calendar picked = Calendar.getInstance();
                            picked.set(Calendar.YEAR, year);
                            picked.set(Calendar.MONTH, month);
                            picked.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                            kotlin.Pair<Long, Long> bounds = ChatSearchEngine.dayBoundsForTimestamp(picked.getTimeInMillis());
                            inChatSearchDateFromMs = bounds.getFirst();
                            inChatSearchDateToMs = bounds.getSecond();
                            inChatSearchDateLabel = ChatSearchEngine.formatDateBadge(picked.getTimeInMillis());
                            refreshInChatSearchFilterChips();
                            performInChatSearch();
                        },
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH),
                        cal.get(Calendar.DAY_OF_MONTH)
                ).show();
            } else if (index == 4) {
                inChatSearchDateFromMs = null;
                inChatSearchDateToMs = null;
                inChatSearchDateLabel = null;
                refreshInChatSearchFilterChips();
                performInChatSearch();
            }
            return kotlin.Unit.INSTANCE;
        });
    }

    private void showInChatSearchBar() {
        closeAttachmentPanel();
        View searchBar = findViewById(R.id.layoutInChatSearchBar);
        if (searchBar == null) return;

        BlurViewKt.setBlurAutoUpdateSafe(searchBar, true);
        float density = getResources().getDisplayMetrics().density;
        if (searchBar.getVisibility() != View.VISIBLE) {
            searchBar.animate().cancel();
            searchBar.setVisibility(View.VISIBLE);
            if (PrimeTransitions.areAnimationsDisabled(this)) {
                searchBar.setAlpha(1f);
                searchBar.setTranslationY(0f);
            } else {
                searchBar.setAlpha(0f);
                searchBar.setTranslationY(-14f * density);
                searchBar.animate()
                        .alpha(1.0f)
                        .translationY(0f)
                        .setDuration(170L)
                        .setInterpolator(new FastOutSlowInInterpolator())
                        .start();
            }
        }

        refreshInChatSearchFilterChips();
        EditText etSearch = findViewById(R.id.etInChatSearch);
        if (etSearch != null) {
            etSearch.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT);
        }
        updateBackCallbackState();
    }

    private void hideInChatSearchBar() {
        View searchBar = findViewById(R.id.layoutInChatSearchBar);
        if (searchBar == null) return;

        searchBar.animate().cancel();
        if (searchBar.getVisibility() == View.VISIBLE) {
            if (PrimeTransitions.areAnimationsDisabled(this)) {
                searchBar.setVisibility(View.GONE);
                searchBar.setTranslationY(0f);
                searchBar.setAlpha(1f);
                BlurViewKt.setBlurAutoUpdateSafe(searchBar, false);
            } else {
                float density = getResources().getDisplayMetrics().density;
                searchBar.animate()
                        .alpha(0f)
                        .translationY(-14f * density)
                        .setDuration(140L)
                        .setInterpolator(new AccelerateInterpolator())
                        .withEndAction(() -> {
                            searchBar.setVisibility(View.GONE);
                            searchBar.setTranslationY(0f);
                            searchBar.setAlpha(1f);
                            BlurViewKt.setBlurAutoUpdateSafe(searchBar, false);
                        })
                        .start();
            }
        } else {
            BlurViewKt.setBlurAutoUpdateSafe(searchBar, false);
        }

        inChatSearchMatches.clear();
        inChatSearchCurrentIndex = -1;
        inChatSearchQuery = "";
        inChatSearchDateFromMs = null;
        inChatSearchDateToMs = null;
        inChatSearchDateLabel = null;
        inChatSearchSenderFilter = ChatSearchEngine.SenderFilter.ALL;
        inChatSearchTypeFilter = ChatSearchEngine.ContentTypeFilter.ALL;
        refreshInChatSearchFilterChips();
        TextView tvCount = findViewById(R.id.tvInChatSearchCount);
        if (tvCount != null) tvCount.setText("0/0");

        EditText etSearch = findViewById(R.id.etInChatSearch);
        if (etSearch != null) {
            etSearch.setText("");
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(etSearch.getWindowToken(), 0);
        }
        updateBackCallbackState();
    }

    private void performInChatSearch() {
        inChatSearchMatches.clear();
        inChatSearchCurrentIndex = -1;
        TextView tvCount = findViewById(R.id.tvInChatSearchCount);

        if (chatAdapter == null) {
            if (tvCount != null) tvCount.setText("0/0");
            return;
        }

        ChatSearchEngine.ChatSearchFilter filter = new ChatSearchEngine.ChatSearchFilter(
                inChatSearchQuery,
                inChatSearchDateFromMs,
                inChatSearchDateToMs,
                inChatSearchSenderFilter,
                inChatSearchTypeFilter
        );

        if (!filter.hasActiveFilter()) {
            if (tvCount != null) tvCount.setText("0/0");
            return;
        }

        inChatSearchMatches.addAll(
                ChatSearchEngine.searchMessages(
                        this,
                        targetUsername,
                        deviceAddress,
                        chatAdapter.getMessages(),
                        filter
                )
        );

        if (!inChatSearchMatches.isEmpty()) {
            inChatSearchCurrentIndex = inChatSearchMatches.size() - 1;
            updateSearchNavigationUI();
            jumpToSearchMatch(inChatSearchCurrentIndex);
        } else {
            if (tvCount != null) tvCount.setText("0/0");
        }
    }

    private void navigateSearchMatch(int direction) {
        if (inChatSearchMatches.isEmpty()) return;
        inChatSearchCurrentIndex += direction;
        if (inChatSearchCurrentIndex < 0) {
            inChatSearchCurrentIndex = inChatSearchMatches.size() - 1;
        } else if (inChatSearchCurrentIndex >= inChatSearchMatches.size()) {
            inChatSearchCurrentIndex = 0;
        }
        updateSearchNavigationUI();
        jumpToSearchMatch(inChatSearchCurrentIndex);
    }

    private void updateSearchNavigationUI() {
        TextView tvCount = findViewById(R.id.tvInChatSearchCount);
        if (tvCount != null) {
            if (inChatSearchMatches.isEmpty()) {
                tvCount.setText("0/0");
            } else {
                tvCount.setText((inChatSearchCurrentIndex + 1) + "/" + inChatSearchMatches.size());
            }
        }
    }

    private void jumpToSearchMatch(int matchIdx) {
        if (matchIdx >= 0 && matchIdx < inChatSearchMatches.size() && rvMessages != null) {
            ChatSearchEngine.SearchMatch match = inChatSearchMatches.get(matchIdx);
            int pos = match.getPosition();
            RecyclerView.LayoutManager layoutManager = rvMessages.getLayoutManager();
            if (layoutManager instanceof LinearLayoutManager) {
                float density = getResources().getDisplayMetrics().density;
                ((LinearLayoutManager) layoutManager).scrollToPositionWithOffset(pos, (int) (24 * density));
            } else {
                rvMessages.scrollToPosition(pos);
            }
            if (chatAdapter != null) {
                rvMessages.postDelayed(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        chatAdapter.highlightMessageAtPosition(pos);
                        chatAdapter.triggerHighlightAnimation(rvMessages, match.getMessage().getMessageId(), match.getHighlightToken());
                    }
                }, 120);
            }
        }
    }



    private void performCompleteChatDeletion() {
        isChatDeleted = true;
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        String currentUser = sp.getString("current_user", localUsername);
        String myDisplayName = AvatarManager.getMyDisplayName(this);
        String deletionPayload = "DELETE_CHAT:login=" + currentUser + ";name=" + myDisplayName;
        byte[] payloadBytes = deletionPayload.getBytes(StandardCharsets.UTF_8);
        final String targetAddr = (deviceAddress != null && !deviceAddress.isEmpty()) ? deviceAddress : targetUsername;
        final String peerName = targetUsername;
        final Context appCtx = getApplicationContext();

        runOnIoThread(() -> {
            boolean delivered = false;
            try {
                String resolvedMac = (peerName != null && !peerName.isEmpty())
                        ? DeviceBindingManager.getSecureDeviceMac(appCtx, peerName)
                        : null;
                delivered = BluetoothSocketHolder.sendPacketAndWait(targetAddr, peerName, TYPE_CHAT_DELETED, payloadBytes, 1200L);
                if (!delivered && targetAddr != null && !targetAddr.isEmpty()) {
                    delivered = BluetoothConnectionManager.getInstance().sendPacketAndWait(targetAddr, TYPE_CHAT_DELETED, payloadBytes, 1200L);
                }
                if (!delivered && resolvedMac != null && !resolvedMac.isEmpty() && !resolvedMac.equalsIgnoreCase(targetAddr)) {
                    delivered = BluetoothConnectionManager.getInstance().sendPacketAndWait(resolvedMac, TYPE_CHAT_DELETED, payloadBytes, 1200L);
                }
                if (!delivered && peerName != null && !peerName.isEmpty()) {
                    delivered = BluetoothConnectionManager.getInstance().sendPacketAndWait(peerName, TYPE_CHAT_DELETED, payloadBytes, 1200L);
                }
                boolean isDesktop = "PrimeDesktop".equalsIgnoreCase(targetAddr)
                        || AvatarManager.isDesktopContact(appCtx, peerName, deviceAddress);
                if (isDesktop) {
                    PrimeCompanionServer.INSTANCE.broadcastPacket(TYPE_CHAT_DELETED, payloadBytes);
                    delivered = true;
                }
                if (delivered) {
                    try { Thread.sleep(300L); } catch (InterruptedException ignored) {}
                } else {
                    if (targetAddr != null && !targetAddr.isEmpty()) ChatHistoryManager.setPendingDeleteSync(appCtx, targetAddr, true);
                    if (resolvedMac != null && !resolvedMac.isEmpty()) ChatHistoryManager.setPendingDeleteSync(appCtx, resolvedMac, true);
                    if (peerName != null && !peerName.isEmpty()) ChatHistoryManager.setPendingDeleteSync(appCtx, peerName, true);
                }
            } catch (Throwable ignored) {
                if (targetAddr != null && !targetAddr.isEmpty()) ChatHistoryManager.setPendingDeleteSync(appCtx, targetAddr, true);
                if (peerName != null && !peerName.isEmpty()) ChatHistoryManager.setPendingDeleteSync(appCtx, peerName, true);
            }
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    finalizeChatDeletion();
                } else {
                    ChatHistoryManager.deleteHistoryCompletely(appCtx, peerName, deviceAddress);
                }
            });
        });
    }

    private void finalizeChatDeletion() {
        String targetAddr = (deviceAddress != null && !deviceAddress.isEmpty()) ? deviceAddress : targetUsername;
        
        if (targetAddr != null && !targetAddr.isEmpty()) {
            BluetoothConnectionManager.getInstance().blockMacAddress(targetAddr, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted");
            PrimeBluetoothService.cancelReconnect(this, targetAddr);
        }
        if (deviceAddress != null && !deviceAddress.isEmpty()) {
            BluetoothConnectionManager.getInstance().blockMacAddress(deviceAddress, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted");
            PrimeBluetoothService.cancelReconnect(this, deviceAddress);
        }
        PrimeBluetoothService.cancelReconnect(this, targetUsername);

        BluetoothSocketHolder.removeConnection(deviceAddress, targetUsername);
        if (targetAddr != null && !targetAddr.isEmpty()) {
            BluetoothConnectionManager.getInstance().disconnect(targetAddr);
        }

        DeviceBindingManager.unbindDeviceSecurely(this, targetUsername, deviceAddress);
        AvatarManager.clearContactAvatar(this, targetUsername, targetUsername, deviceAddress);

        ChatHistoryManager.deleteHistoryCompletely(this, targetUsername, deviceAddress);
        deleteChatFromChatListEx(targetUsername);
        if (deviceAddress != null) deleteChatFromChatListEx(deviceAddress);

        PrimeNotification.cancelNotificationForUser(this, targetUsername, deviceAddress);

        Intent chatDeletedIntent = new Intent("com.messenger.prime.CHAT_DELETED");
        chatDeletedIntent.setPackage(getPackageName());
        if (deviceAddress != null && !deviceAddress.isEmpty()) chatDeletedIntent.putExtra("EXTRA_ADDRESS", deviceAddress);
        if (targetUsername != null && !targetUsername.isEmpty()) chatDeletedIntent.putExtra("EXTRA_NAME", targetUsername);
        sendBroadcast(chatDeletedIntent);

        if (chatAdapter != null) chatAdapter.setMessages(new ArrayList<>());
        autoRetryHandler.removeCallbacks(autoRetryRunnable);
        connectTimeoutHandler.removeCallbacks(connectTimeoutRunnable);
        hideSoftKeyboard();
        closeAttachmentPanel();
        clearPendingAttachment();
        PrimeNotification.show(this, "Переписка и устройство полностью удалены");

        Intent mainIntent = new Intent(this, ChatListActivity.class);
        mainIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(mainIntent);
        finish();
    }

    private void deleteChatFromChatList(String targetName) {
        deleteChatFromChatListEx(targetName);
    }

    private void deleteChatFromChatListEx(String nameOrId) {
        isChatDeleted = true;
        autoRetryHandler.removeCallbacks(autoRetryRunnable);
        connectTimeoutHandler.removeCallbacks(connectTimeoutRunnable);
        BluetoothSocketHolder.removeConnection(deviceAddress, targetUsername);
        ChatHistoryManager.deleteHistoryCompletely(this, targetUsername, deviceAddress);
        if (nameOrId != null && !nameOrId.equalsIgnoreCase(targetUsername)) {
            ChatHistoryManager.deleteHistoryCompletely(this, nameOrId, deviceAddress);
        }

        if (chatAdapter != null) {
            chatAdapter.setMessages(new ArrayList<>());
        }

        try {
            String json = ChatHistoryManager.getPersistedChatsJson(this);
            JSONArray array = new JSONArray(json);
            JSONArray newArray = new JSONArray();
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String name = obj.optString("name");
                String id = obj.optString("id");
                
                boolean matches = false;
                if (nameOrId != null && !nameOrId.isEmpty()) {
                    if (nameOrId.equalsIgnoreCase(name) || nameOrId.equalsIgnoreCase(id)) {
                        matches = true;
                    }
                }
                if (targetUsername != null && !targetUsername.isEmpty()) {
                    if (targetUsername.equalsIgnoreCase(name) || targetUsername.equalsIgnoreCase(id)) {
                        matches = true;
                    }
                }
                if (deviceAddress != null && !deviceAddress.isEmpty()) {
                    if (deviceAddress.equalsIgnoreCase(id) || deviceAddress.equalsIgnoreCase(name)) {
                        matches = true;
                    }
                }

                if (!matches) {
                    newArray.put(obj);
                }
            }
            ChatHistoryManager.savePersistedChatsJson(this, newArray.toString());
            ChatListNotifier.INSTANCE.notifyChanged();
        } catch (Exception e) {
            Log.e(TAG, "Failed to remove deleted chat from persisted_chats", e);
        }
    }

    private void migrateHistoryIfNeeded(String oldKey, String newKey) {
        if (oldKey == null || newKey == null || oldKey.equalsIgnoreCase(newKey)) return;
        List<ChatMessage> oldHistory = ChatHistoryManager.loadMessages(this, oldKey);
        if (!oldHistory.isEmpty()) {
            List<ChatMessage> newHistory = ChatHistoryManager.loadMessages(this, newKey);
            newHistory.addAll(oldHistory);
            ChatHistoryManager.saveHistoryList(this, newKey, newHistory);
            
            // Удаляем только старый ключ из SharedPreferences, не трогая физические медиа-файлы!
            SharedPreferences prefs = getSharedPreferences("PrimeChatHistory", Context.MODE_PRIVATE);
            prefs.edit().remove("history_" + oldKey).apply();
        }
    }

    private void saveLastMessageToChatList(String lastMsg, MessageStatus messageStatus, boolean incrementUnread, String onlineStatusStr) {
        saveLastMessageToChatListForUser(targetUsername, lastMsg, messageStatus, incrementUnread, onlineStatusStr);
    }

    private void saveLastMessageToChatListForUser(String user, String lastMsg, MessageStatus messageStatus, boolean incrementUnread, String onlineStatusStr) {
        if (isChatDeleted || user == null || user.isEmpty()) return;
        if (NotesHelper.isNotesTarget(user)) {
            ChatListNotifier.INSTANCE.notifyChanged();
            return;
        }
        final Context appCtx = getApplicationContext();
        final String myTargetUsername = targetUsername;
        final String myDeviceAddress = deviceAddress;
        final boolean remoteOnlineSnapshot = isRemoteUserOnline;
        final String remoteAvatarSnapshot = remoteAvatarUri;
        persistedChatsExecutor.execute(() -> {
            synchronized (PERSISTED_CHATS_LOCK) {
                try {
                    SharedPreferences sharedPrefs = appCtx.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                    if (isLocalUserKey(user)) {
                        return;
                    }
                    String avatarUriToUse = sharedPrefs.getString(user + "_avatar", null);
                    if (avatarUriToUse == null) avatarUriToUse = sharedPrefs.getString(user + "_avatarUri", null);
                    if (avatarUriToUse == null && myDeviceAddress != null) {
                        avatarUriToUse = sharedPrefs.getString(myDeviceAddress + "_avatar", null);
                        if (avatarUriToUse == null) avatarUriToUse = sharedPrefs.getString(myDeviceAddress + "_avatarUri", null);
                    }
                    if (avatarUriToUse == null && user.equalsIgnoreCase(myTargetUsername) && remoteAvatarSnapshot != null && !remoteAvatarSnapshot.isEmpty()) {
                        avatarUriToUse = remoteAvatarSnapshot;
                    }

                    if (avatarUriToUse == null) {
                        File[] possible = new File[] {
                            new File(appCtx.getFilesDir(), "rec_avatar_" + user + ".gif"),
                            new File(appCtx.getFilesDir(), "rec_avatar_" + user + ".jpg"),
                            myDeviceAddress != null ? new File(appCtx.getFilesDir(), "rec_avatar_" + myDeviceAddress + ".gif") : null,
                            myDeviceAddress != null ? new File(appCtx.getFilesDir(), "rec_avatar_" + myDeviceAddress + ".jpg") : null
                        };
                        for (File f : possible) {
                            if (f != null && f.exists() && f.length() > 0) {
                                avatarUriToUse = Uri.fromFile(f).toString();
                                break;
                            }
                        }
                    }
                    String json = ChatHistoryManager.getPersistedChatsJson(appCtx);
                    JSONArray array = new JSONArray(json);
                    JSONObject updatedObj = null;
                    JSONArray newArray = new JSONArray();
                    String timeStr = TIME_FORMATTER.get().format(new Date());

                    for (int i = 0; i < array.length(); i++) {
                        JSONObject obj = array.getJSONObject(i);

                        boolean isGenericName = "Собеседник".equalsIgnoreCase(user) || "Prime Собеседник".equalsIgnoreCase(user) || "Контакт".equalsIgnoreCase(user);
                        boolean isMatch = false;
                        if (updatedObj == null) {
                            String objId = obj.optString("id", "");
                            String objName = obj.optString("name", "");
                            if (myDeviceAddress != null && !myDeviceAddress.isEmpty() && myDeviceAddress.equalsIgnoreCase(objId)) {
                                isMatch = true;
                            } else if (user != null && !user.isEmpty() && user.equalsIgnoreCase(objId)) {
                                isMatch = true;
                            } else if (!isGenericName && user != null && !user.isEmpty() && user.equalsIgnoreCase(objName) && !isValidMacAddress(user)) {
                                isMatch = true;
                            }
                        }

                        if (isMatch) {
                            if (lastMsg != null) {
                                obj.put("lastMessage", lastMsg);
                                obj.put("time", timeStr);
                            }
                            if (messageStatus != null) {
                                obj.put("messageStatus", messageStatus.name());
                            }
                            if (incrementUnread) {
                                int currentUnread = obj.optInt("unreadCount", 0);
                                obj.put("unreadCount", currentUnread + 1);
                            } else if (user.equalsIgnoreCase(myTargetUsername)) {
                                obj.put("unreadCount", 0);
                            }
                            if (onlineStatusStr != null) {
                                obj.put("onlineStatus", onlineStatusStr);
                            }
                            if (avatarUriToUse != null && !avatarUriToUse.isEmpty()) {
                                obj.put("avatarUri", avatarUriToUse);
                            }
                            String nameToSave = user;
                            if (myDeviceAddress != null && !myDeviceAddress.isEmpty()) {
                                String mappedName = sharedPrefs.getString("contact_name_" + myDeviceAddress, null);
                                if (mappedName != null && !mappedName.isEmpty() && !mappedName.equals("1")) {
                                    nameToSave = mappedName;
                                }
                            }
                            if (nameToSave != null && !nameToSave.isEmpty()) {
                                obj.put("name", nameToSave);
                            }
                            updatedObj = obj;
                        } else {
                            newArray.put(obj);
                        }
                    }

                    boolean newlyCreated = false;
                    if (updatedObj == null) {
                        newlyCreated = true;
                        String actualLastMsg = lastMsg;
                        if (actualLastMsg == null) {
                            List<ChatMessage> history = ChatHistoryManager.loadMessages(appCtx, user);
                            if (history != null && !history.isEmpty()) {
                                ChatMessage lastHistoryMsg = history.get(history.size() - 1);
                                actualLastMsg = ChatMessage.getSummaryDescription(lastHistoryMsg);
                            }
                        }

                        updatedObj = new JSONObject();
                        updatedObj.put("id", (user.equalsIgnoreCase(myTargetUsername) && myDeviceAddress != null && !myDeviceAddress.isEmpty()) ? myDeviceAddress : user);
                        updatedObj.put("name", user);
                        updatedObj.put("lastMessage", actualLastMsg != null ? actualLastMsg : "");
                        updatedObj.put("time", timeStr);
                        updatedObj.put("avatarUri", avatarUriToUse != null ? avatarUriToUse : "");
                        updatedObj.put("onlineStatus", onlineStatusStr != null ? onlineStatusStr : (user.equalsIgnoreCase(myTargetUsername) && remoteOnlineSnapshot ? "ONLINE" : "OFFLINE"));
                        updatedObj.put("messageStatus", messageStatus != null ? messageStatus.name() : "NONE");
                        updatedObj.put("unreadCount", incrementUnread ? 1 : 0);
                        updatedObj.put("isMuted", false);
                    }

                    if (lastMsg != null || newlyCreated) {
                        String mediaPathToSave = ChatHistoryManager.getLastMediaPreviewPath(appCtx, user, myDeviceAddress);
                        if (mediaPathToSave != null && !mediaPathToSave.isEmpty()) {
                            updatedObj.put("mediaPreviewPath", mediaPathToSave);
                        } else {
                            updatedObj.remove("mediaPreviewPath");
                        }
                    }

                    // Put active updated chat at top (index 0)
                    JSONArray finalArray = new JSONArray();
                    finalArray.put(updatedObj);
                    for (int i = 0; i < newArray.length(); i++) {
                        finalArray.put(newArray.get(i));
                    }

                    String newJsonStr = finalArray.toString();
                    if (!newJsonStr.equals(json)) {
                        sharedPrefs.edit().putString(ChatHistoryManager.getPersistedChatsKey(appCtx), newJsonStr).apply();
                        ChatListNotifier.INSTANCE.notifyChanged();
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Failed to update persisted_chats", e);
                }
            }
        });
    }

    public static String extractMsgId(String data) {
        if (data == null) return null;
        int sep = data.indexOf(":::");
        return sep != -1 ? data.substring(0, sep) : null;
    }

    private void updatePersistedChatUser(String devAddress, String oldName, String newName, String login) {
        if (newName == null || newName.isEmpty()) return;
        final Context appCtx = getApplicationContext();
        persistedChatsExecutor.execute(() -> {
            synchronized (PERSISTED_CHATS_LOCK) {
                try {
                    SharedPreferences sharedPrefs = appCtx.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                    String myName = sharedPrefs.getString("my_name", null);
                    if (myName == null || myName.isEmpty()) myName = sharedPrefs.getString("my_local_name", null);
                    if (myName == null || myName.isEmpty()) myName = sharedPrefs.getString("current_user_name", null);
                    if (myName != null && !myName.isEmpty() && newName.equalsIgnoreCase(myName)) {
                        return;
                    }

                    String jsonChats = ChatHistoryManager.getPersistedChatsJson(appCtx);
                    JSONArray chatArray = new JSONArray(jsonChats);
                    boolean updated = false;

                    for (int i = 0; i < chatArray.length(); i++) {
                        JSONObject obj = chatArray.getJSONObject(i);
                        String objId = obj.optString("id", "");
                        String objName = obj.optString("name", "");

                        boolean isGenericOldName = AvatarManager.isGenericIdentity(oldName);
                        boolean isGenericObjName = AvatarManager.isGenericIdentity(objName);
                        boolean hasDistinctHardwareId = devAddress != null && !devAddress.isEmpty() &&
                                !objId.isEmpty() && !devAddress.equalsIgnoreCase(objId) &&
                                (isValidMacAddress(objId) || "PrimeDesktop".equalsIgnoreCase(objId));

                        boolean matches = false;
                        if (devAddress != null && !devAddress.isEmpty() && (devAddress.equalsIgnoreCase(objId) || devAddress.equalsIgnoreCase(objName))) {
                            matches = true;
                        } else if (!hasDistinctHardwareId && login != null && !login.isEmpty() && login.equalsIgnoreCase(obj.optString("login", ""))) {
                            matches = true;
                        } else if (!hasDistinctHardwareId && !isGenericOldName && oldName != null && !oldName.isEmpty() && (oldName.equalsIgnoreCase(objName) || oldName.equalsIgnoreCase(objId))) {
                            matches = true;
                        } else if (!hasDistinctHardwareId && !isGenericObjName && newName != null && !newName.isEmpty() && (newName.equalsIgnoreCase(objName) || newName.equalsIgnoreCase(objId))) {
                            matches = true;
                        }

                        if (matches) {
                            obj.put("name", newName);
                            if (devAddress != null && !devAddress.isEmpty()) {
                                obj.put("id", devAddress);
                            }
                            if (login != null && !login.isEmpty()) {
                                obj.put("login", login);
                            }

                            String avatarUri = AvatarManager.getContactAvatarUriOrFile(appCtx, newName, newName, devAddress);
                            if (avatarUri != null && !avatarUri.isEmpty()) {
                                obj.put("avatarUri", avatarUri);
                            }
                            updated = true;
                        }
                    }

                    if (!updated) {
                        JSONObject newChat = new JSONObject();
                        newChat.put("id", devAddress != null ? devAddress : newName);
                        newChat.put("name", newName);
                        if (login != null) newChat.put("login", login);
                        newChat.put("lastMessage", "");
                        newChat.put("time", TIME_FORMATTER.get().format(new Date()));
                        newChat.put("unreadCount", 0);
                        newChat.put("onlineStatus", "ONLINE");
                        newChat.put("messageStatus", "NONE");

                        String avatarUri = AvatarManager.getContactAvatarUriOrFile(appCtx, newName, newName, devAddress);
                        if (avatarUri != null && !avatarUri.isEmpty()) {
                            newChat.put("avatarUri", avatarUri);
                        }
                        chatArray.put(newChat);
                    }

                    sharedPrefs.edit().putString(ChatHistoryManager.getPersistedChatsKey(appCtx), chatArray.toString()).apply();
                    ChatListNotifier.INSTANCE.notifyChanged();
                } catch (Exception e) {
                    Log.e(TAG, "Failed to update persisted_chats", e);
                }
            }
        });
    }

    private void updatePersistedChatAvatar(String username, String avatarUri) {
        if (username == null || username.isEmpty()) return;
        final Context appCtx = getApplicationContext();
        final String myDeviceAddress = deviceAddress;
        persistedChatsExecutor.execute(() -> {
            synchronized (PERSISTED_CHATS_LOCK) {
                try {
                    SharedPreferences sharedPrefs = appCtx.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                    String json = ChatHistoryManager.getPersistedChatsJson(appCtx);
                    JSONArray array = new JSONArray(json);
                    boolean updated = false;

                    for (int i = 0; i < array.length(); i++) {
                        JSONObject obj = array.getJSONObject(i);
                        String objName = obj.optString("name", "");
                        String objId = obj.optString("id", "");

                        if (username.equalsIgnoreCase(objName) || (myDeviceAddress != null && myDeviceAddress.equalsIgnoreCase(objId))) {
                            if (avatarUri != null) {
                                obj.put("avatarUri", avatarUri);
                            } else {
                                obj.remove("avatarUri");
                            }
                            updated = true;
                        }
                    }

                    if (updated) {
                        sharedPrefs.edit().putString(ChatHistoryManager.getPersistedChatsKey(appCtx), array.toString()).apply();
                        ChatListNotifier.INSTANCE.notifyChanged();
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Failed to update persisted_chats avatar", e);
                }
            }
        });
    }

    private final Runnable clearChatListTypingRunnable = () -> {
        saveActivityStateToChatList(targetUsername, "IDLE");
    };

    private void saveActivityStateToChatList(String targetName, String state) {
        if (isChatDeleted || targetName == null || targetName.isEmpty()) return;

        final boolean isNonIdle = state != null && !"IDLE".equalsIgnoreCase(state);
        final String targetState = isNonIdle ? state : "IDLE";
        long now = System.currentTimeMillis();

        if (!isNonIdle) {
            typingResetHandler.removeCallbacks(clearChatListTypingRunnable);
            if ("IDLE".equalsIgnoreCase(lastPersistedActivityStateValue)) {
                return;
            }
        } else {
            long duration = (state.toUpperCase(Locale.US).startsWith("SENDING_") || state.toUpperCase(Locale.US).startsWith("SELECTING_")) ? 10200L : 5200L;
            typingResetHandler.removeCallbacks(clearChatListTypingRunnable);
            typingResetHandler.postDelayed(clearChatListTypingRunnable, duration);
            if (targetState.equalsIgnoreCase(lastPersistedActivityStateValue) && (now - lastPersistedActivityStateAtMs) < 1500L) {
                return;
            }
        }
        lastPersistedActivityStateValue = targetState;
        lastPersistedActivityStateAtMs = now;

        final Context appCtx = getApplicationContext();
        final String myDeviceAddress = deviceAddress;
        persistedChatsExecutor.execute(() -> {
            synchronized (PERSISTED_CHATS_LOCK) {
                try {
                    SharedPreferences sharedPrefs = appCtx.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                    String json = ChatHistoryManager.getPersistedChatsJson(appCtx);
                    JSONArray array = new JSONArray(json);
                    boolean updated = false;

                    for (int i = 0; i < array.length(); i++) {
                        JSONObject obj = array.getJSONObject(i);
                        boolean isGenericName = "Собеседник".equalsIgnoreCase(targetName) || "Prime Собеседник".equalsIgnoreCase(targetName) || "Контакт".equalsIgnoreCase(targetName);
                        boolean isMatch = false;
                        if (myDeviceAddress != null && !myDeviceAddress.isEmpty() && myDeviceAddress.equalsIgnoreCase(obj.optString("id"))) {
                            isMatch = true;
                        } else if (!isGenericName && targetName.equalsIgnoreCase(obj.optString("name")) && !isValidMacAddress(targetName)) {
                            isMatch = true;
                        } else if (targetName.equalsIgnoreCase(obj.optString("id"))) {
                            isMatch = true;
                        }

                        if (isMatch) {
                            String prevState = obj.optString("activityState", "IDLE");
                            long prevUntil = obj.optLong("typingUntil", 0L);
                            long execNow = System.currentTimeMillis();
                            boolean stateChanged = !targetState.equalsIgnoreCase(prevState);
                            boolean needsRefresh = isNonIdle && (prevUntil - execNow < 1500L);
                            boolean idleNeedsClear = !isNonIdle && (prevUntil > 0L || obj.optBoolean("isTyping", false));
                            if (stateChanged || needsRefresh || idleNeedsClear) {
                                obj.put("activityState", targetState);
                                if (isNonIdle) {
                                    long duration = (targetState.toUpperCase(Locale.US).startsWith("SENDING_") || targetState.toUpperCase(Locale.US).startsWith("SELECTING_")) ? 10000L : 5000L;
                                    obj.put("typingUntil", execNow + duration);
                                    obj.put("isTyping", true);
                                } else {
                                    obj.put("typingUntil", 0L);
                                    obj.put("isTyping", false);
                                }
                                updated = true;
                            }
                            break;
                        }
                    }
                    if (updated) {
                        sharedPrefs.edit().putString(ChatHistoryManager.getPersistedChatsKey(appCtx), array.toString()).apply();
                        ChatListNotifier.INSTANCE.emitEvent(new com.messenger.prime.events.ChatEvent.ChatMetadataUpdated(targetName));
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Failed to save activity state to chat list", e);
                }
            }
        });
    }

    private void saveTypingStateToChatList(String targetName, boolean isTyping) {
        saveActivityStateToChatList(targetName, isTyping ? "TYPING" : "IDLE");
    }

    private void saveLastMessageToChatList(String lastMsg) {
        saveLastMessageToChatList(lastMsg, null, false, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
    }

    private Bitmap scaleBitmapDown(Bitmap bitmap, int maxDimension) {
        if (bitmap == null) return null;
        int originalWidth = bitmap.getWidth();
        int originalHeight = bitmap.getHeight();
        if (originalWidth <= maxDimension && originalHeight <= maxDimension) {
            return bitmap;
        }
        int resizedWidth = maxDimension;
        int resizedHeight = maxDimension;
        if (originalHeight > originalWidth) {
            resizedHeight = maxDimension;
            resizedWidth = (int) (resizedHeight * (float) originalWidth / (float) originalHeight);
        } else if (originalWidth > originalHeight) {
            resizedWidth = maxDimension;
            resizedHeight = (int) (resizedWidth * (float) originalHeight / (float) originalWidth);
        }
        resizedWidth = Math.max(1, resizedWidth);
        resizedHeight = Math.max(1, resizedHeight);
        return Bitmap.createScaledBitmap(bitmap, resizedWidth, resizedHeight, false);
    }

    private void flushPendingMessages() {
        if (!isConnectionActive()) return;

        if (pendingReadReceiptMsgId != null) {
            String receiptPayload = "READ_ALL:::" + pendingReadReceiptMsgId;
            sendPacket(TYPE_READ_RECEIPT, receiptPayload.getBytes(StandardCharsets.UTF_8));
            pendingReadReceiptMsgId = null;
        }

        while (!pendingMessageQueue.isEmpty()) {
            PendingMessage pm = pendingMessageQueue.poll();
            if (pm != null) {
                sendPacket(pm.type, pm.payload);
            }
        }

        runOnIoThread(() -> {
            List<ChatMessage> history = ChatHistoryManager.loadMessages(ChatPersonActivity.this, targetUsername);
            for (ChatMessage m : history) {
                if (m.isOutgoing() && (m.getMessageStatus() == MessageStatus.SENDING || m.getMessageStatus() == MessageStatus.NONE || m.getMessageStatus() == MessageStatus.ERROR)) {
                    String msgId = m.getMessageId();
                    String text = m.getText();
                    String imgPath = m.getImagePath();

                    if (imgPath != null && new File(imgPath).exists()) {
                        m.setMessageStatus(MessageStatus.SENT);
                        ChatHistoryManager.updateMessageStatus(ChatPersonActivity.this, targetUsername, msgId, MessageStatus.SENT);
                        runOnUiThread(() -> {
                            if (chatAdapter != null && msgId != null) {
                                chatAdapter.updateMessageStatusById(msgId, MessageStatus.SENT);
                            }
                        });
                    } else if (text != null && !text.isEmpty()) {
                        String packetContent = (msgId != null ? msgId : (localUsername + "_" + m.getTimestamp())) + ":::" + text;
                        if (m.isReply()) {
                            packetContent += MultiMediaLayoutHelper.buildReplyWireSuffix(
                                    m.getReplyToMessageId(),
                                    m.getReplyToSender(),
                                    m.getReplyToText(),
                                    ChatProtocolCompat.sanitizeReplyAttachmentIndex(m.getReplyToAttachmentIndex(), supportsAttachmentReply())
                            );
                        }
                        sendPacket(TYPE_TEXT, packetContent.getBytes(StandardCharsets.UTF_8));
                        m.setMessageStatus(MessageStatus.SENT);
                        ChatHistoryManager.updateMessageStatus(ChatPersonActivity.this, targetUsername, msgId, MessageStatus.SENT);
                        runOnUiThread(() -> {
                            if (chatAdapter != null && msgId != null) {
                                chatAdapter.updateMessageStatusById(msgId, MessageStatus.SENT);
                            }
                        });
                    }
                }
            }
        });
    }

    private void sendReadReceiptsForUnreadMessages() {
        if (chatAdapter == null) return;
        
        String lastUnreadMsgId = pendingReadReceiptMsgId;
        boolean hasNewUnread = false;
        for (int i = 0; i < chatAdapter.getItemCount(); i++) {
            ChatMessage m = chatAdapter.getMessageAt(i);
            if (m != null && !m.isOutgoing() && m.getMessageStatus() != MessageStatus.READ) {
                m.setMessageStatus(MessageStatus.READ);
                lastUnreadMsgId = m.getMessageId();
                hasNewUnread = true;
            }
        }

        if (lastUnreadMsgId != null || hasNewUnread) {
            if (hasNewUnread) {
                ChatHistoryManager.markIncomingMessagesAsRead(this, targetUsername, lastUnreadMsgId);
            }
            if (isConnectionActive() && lastUnreadMsgId != null) {
                String receiptPayload = "READ_ALL:::" + lastUnreadMsgId;
                sendPacket(TYPE_READ_RECEIPT, receiptPayload.getBytes(StandardCharsets.UTF_8));
                pendingReadReceiptMsgId = null;
            } else if (lastUnreadMsgId != null) {
                pendingReadReceiptMsgId = lastUnreadMsgId;
            }
        }
        ChatHistoryManager.clearUnreadCountInPersistedChats(this, targetUsername);
        if (deviceAddress != null) {
            ChatHistoryManager.clearUnreadCountInPersistedChats(this, deviceAddress);
        }
        PrimeNotification.cancelNotificationForUser(this, targetUsername, deviceAddress);
    }

    private String resolveTargetAddress() {
        if (deviceAddress != null && !deviceAddress.isEmpty() && isValidMacAddress(deviceAddress)) {
            return deviceAddress;
        }
        if (targetUsername != null && isValidMacAddress(targetUsername)) {
            return targetUsername;
        }
        String mac = findMacForTargetUsername(targetUsername);
        if (mac != null && !mac.isEmpty() && isValidMacAddress(mac)) {
            return mac;
        }
        return deviceAddress != null && !deviceAddress.isEmpty() ? deviceAddress : targetUsername;
    }

    public boolean isConnectionActive() {
        if (isNotesChat()) return true;
        if (isRemoteUserOnline) return true;
        if (isRemoteDesktop || "PrimeDesktop".equalsIgnoreCase(deviceAddress) || "PrimeDesktop".equalsIgnoreCase(targetUsername)) {
            if (PrimeCompanionServer.INSTANCE.hasConnectedClients()) return true;
        }
        if (deviceAddress != null && !deviceAddress.isEmpty() && BluetoothConnectionManager.getInstance().isConnected(deviceAddress)) return true;
        if (targetUsername != null && !targetUsername.isEmpty() && BluetoothConnectionManager.getInstance().isConnected(targetUsername)) return true;
        if (BluetoothSocketHolder.isConnectedWith(deviceAddress, targetUsername)) return true;
        String targetAddr = resolveTargetAddress();
        if (targetAddr != null && !targetAddr.isEmpty() && BluetoothConnectionManager.getInstance().isConnected(targetAddr)) return true;
        if (targetAddr != null && !targetAddr.isEmpty() && BluetoothSocketHolder.isConnectedWith(targetAddr, targetUsername)) return true;
        return false;
    }

    private void sendPacket(byte type, byte[] payload) {
        if (isNotesChat()) return;
        String targetAddr = resolveTargetAddress();

        if (type == TYPE_TEXT || type == TYPE_PHOTO || type == TYPE_FILE || type == TYPE_EDIT || type == TYPE_REACTION) {
            if (!isConnectionActive() && !isRemoteUserOnline) {
                return;
            }
        }

        boolean sentViaSocketHolder = BluetoothSocketHolder.sendPacket(targetAddr, targetUsername, type, payload);
        if (!sentViaSocketHolder) {
            BluetoothConnectionManager.getInstance().sendPacket(targetAddr, type, payload);
        }
        boolean isDesktop = isRemoteDesktop
                || "PrimeDesktop".equalsIgnoreCase(deviceAddress)
                || "PrimeDesktop".equalsIgnoreCase(targetUsername)
                || AvatarManager.isDesktopContact(this, targetUsername, deviceAddress);
        if (isDesktop) {
            PrimeCompanionServer.INSTANCE.broadcastPacket(type, payload);
        }
    }

    private void syncDeletionsWithPeer() {
        if (isNotesChat()) return;
        ioExecutor.execute(() -> {
            try {
                Set<String> deletedIds = ChatHistoryManager.getDeletedMessageTombstones(this, targetUsername);
                if (deviceAddress != null && !deviceAddress.isEmpty()) {
                    deletedIds.addAll(ChatHistoryManager.getDeletedMessageTombstones(this, deviceAddress));
                }
                if (!deletedIds.isEmpty()) {
                    String payloadStr = String.join(",", deletedIds);
                    sendPacket(TYPE_SYNC_DELETIONS, payloadStr.getBytes(StandardCharsets.UTF_8));
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to sync deletions with peer", e);
            }
        });
    }

    private void sendText(String text) {
        if (text == null || text.trim().isEmpty()) return;
        final boolean isNotes = isNotesChat();
        if (!isNotes && !isConnectionActive()) {
            PrimeNotification.show(this, "Сообщение не отправлено: нет подключения к собеседнику");
            updateInputVisibility(false);
            return;
        }
        senderTypingHandler.removeCallbacks(stopSenderTypingRunnable);
        sendActivityState("IDLE");
        long timestamp = System.currentTimeMillis();
        String time = TIME_FORMATTER.get().format(new Date(timestamp));
        String messageId = sanitizeMsgIdPrefix(localUsername) + "_" + timestamp + "_" + UUID.randomUUID().toString().substring(0, 8);
        ChatMessage message = new ChatMessage(text, time, localUsername, true, null, timestamp, null, messageId);
        
        if (replyingToMessage != null) {
            message.setReplyToMessageId(replyingToMessage.getMessageId());
            message.setReplyToSender(replyingToMessage.getSenderLogin());
            String qText = replyingToText != null && !replyingToText.isEmpty() ? replyingToText : replyingToMessage.getText();
            if (replyingToMessage.isVideoNote() || (qText != null && (qText.startsWith("VIDEO_NOTE:") || qText.startsWith("vn_")))) {
                qText = "Видеосообщение";
            }
            message.setReplyToText(qText != null && !qText.isEmpty() ? qText : "Сообщение");
            message.setReplyToAttachmentIndex(replyingToAttachmentIndex);
            cancelReplyMode();
        }

        if (isNotes) {
            message.setMessageStatus(MessageStatus.NONE);
            addMessageToUI(message);
            return;
        }

        message.setMessageStatus(MessageStatus.SENT);

        String packetContent = message.getMessageId() + ":::" + text;
        if (message.isReply()) {
            packetContent += MultiMediaLayoutHelper.buildReplyWireSuffix(
                    message.getReplyToMessageId(),
                    message.getReplyToSender(),
                    message.getReplyToText(),
                    ChatProtocolCompat.sanitizeReplyAttachmentIndex(message.getReplyToAttachmentIndex(), supportsAttachmentReply())
            );
        }

        byte[] payload = packetContent.getBytes(StandardCharsets.UTF_8);
        sendPacket(TYPE_TEXT, payload);
        addMessageToUI(message);
    }

    private void sendPhoto(Uri uri) {
        sendPhoto(uri, null);
    }

    private void sendMultiMedia(List<PendingAttachmentItem> items, String captionText) {
        sendMultiMedia(items, captionText, null);
    }

    private void sendMultiMedia(List<PendingAttachmentItem> items, String captionText, String explicitStyle) {
        if (items == null || items.isEmpty()) return;
        final boolean isNotes = isNotesChat();
        senderTypingHandler.removeCallbacks(stopSenderTypingRunnable);
        sendActivityState("IDLE");

        final String resolvedStyle = MultiMediaLayoutHelper.resolveMultiLayoutStyle(explicitStyle, items.size());

        runOnIoThread(() -> {
            try {
                long timestamp = System.currentTimeMillis();
                String time = TIME_FORMATTER.get().format(new Date(timestamp));
                String messageId = sanitizeMsgIdPrefix(localUsername) + "_" + timestamp + "_" + UUID.randomUUID().toString();

                if (!isNotes) {
                    currentSendingMessageId = messageId;
                    activeSendingMessageId = messageId;
                    activeSendingTargetUsername = targetUsername;

                    runOnUiThread(() -> {
                        saveActivityStateToChatList(targetUsername, "SENDING_MEDIA");
                        sendActivityState("SENDING_MEDIA");
                        currentSendingTitle = "Отправка медиа (" + items.size() + ")";
                        showSendingProgressUi(5);
                    });
                }

                List<ChatMessage.MediaItem> chatMediaList = new ArrayList<>();
                List<byte[]> photoByteList = new ArrayList<>();
                StringBuilder sizesSb = new StringBuilder();

                for (int i = 0; i < items.size(); i++) {
                    PendingAttachmentItem item = items.get(i);
                    if (item == null) continue;
                    byte[] b = getBytesFromPending(item);
                    if (b == null) b = new byte[0];
                    if (!isNotes) {
                        photoByteList.add(b);
                        if (sizesSb.length() > 0) sizesSb.append(",");
                    }

                    String isVidStr = item.isVideo ? "1" : "0";
                    String durStr = item.durationStr != null ? item.durationStr : "00:00";
                    String extStr = item.isVideo ? "mp4" : "jpg";
                    if (!isNotes) {
                        sizesSb.append(isVidStr).append("|").append(b.length).append("|").append(durStr).append("|").append(extStr);
                    }

                    String p = item.path != null ? item.path : (item.uri != null ? item.uri.toString() : "");
                    if (isNotes && (p.isEmpty() || p.startsWith("content://") || !new File(p).exists()) && b.length > 0) {
                        String localExt = item.isVideo ? ".mp4" : detectImageExtension(b);
                        File savedNoteMedia = ChatHistoryManager.saveBytesToAtomicFile(
                                this,
                                "sent_note_media_" + timestamp + "_" + i + localExt,
                                b
                        );
                        if (savedNoteMedia != null) {
                            p = savedNoteMedia.getAbsolutePath();
                        }
                    }
                    chatMediaList.add(new ChatMessage.MediaItem(p, item.isVideo, item.durationStr));

                    if (!isNotes) {
                        int progress = (int) (5 + (((i + 1) / (float) items.size()) * 45));
                        runOnUiThread(() -> showSendingProgressUi(progress));
                    }
                }

                ChatMessage multiMsg = new ChatMessage(captionText, time, localUsername, true, null, timestamp, null, messageId);
                multiMsg.setMediaItems(chatMediaList);
                multiMsg.setMultiMediaStyle(resolvedStyle);
                multiMsg.setMessageStatus(isNotes ? MessageStatus.NONE : MessageStatus.SENDING);
                multiMsg.setSendingProgress(isNotes ? 100 : 50);

                if (replyingToMessage != null) {
                    multiMsg.setReplyToMessageId(replyingToMessage.getMessageId());
                    multiMsg.setReplyToSender(replyingToMessage.getSenderLogin());
                    String qText = replyingToText != null && !replyingToText.isEmpty() ? replyingToText : replyingToMessage.getText();
                    multiMsg.setReplyToText(qText != null && !qText.isEmpty() ? qText : "Медиафайлы (" + items.size() + ")");
                    multiMsg.setReplyToAttachmentIndex(replyingToAttachmentIndex);
                }

                if (isNotes) {
                    runOnUiThread(() -> {
                        if (replyingToMessage != null) cancelReplyMode();
                        addMessageToUI(multiMsg);
                    });
                    return;
                }

                StringBuilder headerSb = new StringBuilder();
                headerSb.append(messageId)
                        .append(":::MULTI:")
                        .append(items.size())
                        .append(":::")
                        .append(captionText != null ? captionText : "")
                        .append(":::SIZES:")
                        .append(sizesSb);
                if (supportsAdaptiveGridLayout()) {
                    headerSb.append(":::LAYOUT:::")
                            .append(resolvedStyle);
                }
                if (multiMsg.isReply()) {
                    headerSb.append(MultiMediaLayoutHelper.buildReplyWireSuffix(
                            multiMsg.getReplyToMessageId(),
                            multiMsg.getReplyToSender(),
                            multiMsg.getReplyToText(),
                            ChatProtocolCompat.sanitizeReplyAttachmentIndex(multiMsg.getReplyToAttachmentIndex(), supportsAttachmentReply())
                    ));
                }
                headerSb.append(":::HEADER_END:::");
                byte[] headerBytes = headerSb.toString().getBytes(StandardCharsets.UTF_8);

                int totalLen = headerBytes.length;
                for (byte[] b : photoByteList) totalLen += b.length;

                byte[] fullPayload = new byte[totalLen];
                System.arraycopy(headerBytes, 0, fullPayload, 0, headerBytes.length);
                int pos = headerBytes.length;
                for (byte[] b : photoByteList) {
                    System.arraycopy(b, 0, fullPayload, pos, b.length);
                    pos += b.length;
                }

                runOnUiThread(() -> {
                    if (replyingToMessage != null) cancelReplyMode();
                    showSendingProgressUi(60);
                    addMessageToUI(multiMsg);
                    saveLastMessageToChatList("Медиафайлы (" + items.size() + ")", MessageStatus.SENDING, false, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                });

                if (isConnectionActive()) {
                    sendPacket(TYPE_PHOTO, fullPayload);
                } else {
                    pendingMessageQueue.add(new PendingMessage(TYPE_PHOTO, fullPayload));
                    runOnUiThread(this::startPrimeConnection);
                }
            } catch (Throwable t) {
                Log.e(TAG, "Error in sendMultiMedia", t);
                runOnUiThread(() -> {
                    hideSendingProgressUi();
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Ошибка при отправке медиафайлов", null);
                });
            }
        });
    }

    private String getCleanFilePath(String path, Uri uri) {
        if (path != null && !path.trim().isEmpty()) {
            String p = path.trim();
            if (p.startsWith("file://")) {
                p = p.substring(7);
            }
            if (!p.startsWith("content://") && new File(p).exists()) {
                return p;
            }
        }
        if (uri != null) {
            if ("file".equalsIgnoreCase(uri.getScheme())) {
                String p = uri.getPath();
                if (p != null && new File(p).exists()) return p;
            }
            try {
                String p = getPathFromUri(uri);
                if (p != null && new File(p).exists()) return p;
            } catch (Exception ignored) {}
        }
        return path;
    }

    private String tryGetMimeType(Uri uri) {
        if (uri == null) return null;
        try {
            return getContentResolver().getType(uri);
        } catch (Exception ignored) {
            return null;
        }
    }

    private InputStream openInputStreamFromUri(Uri uri) {
        if (uri == null) return null;
        if ("file".equalsIgnoreCase(uri.getScheme()) && uri.getPath() != null) {
            File f = new File(uri.getPath());
            if (f.exists()) {
                try { return new FileInputStream(f); } catch (Exception ignored) {}
            }
        }
        try {
            return getContentResolver().openInputStream(uri);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String detectImageExtension(byte[] bytes) {
        if (bytes != null && bytes.length >= 12) {
            if (bytes[0] == (byte) 'G' && bytes[1] == (byte) 'I' && bytes[2] == (byte) 'F') {
                return ".gif";
            }
            if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) {
                return ".png";
            }
            if (bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
                return ".webp";
            }
        }
        return ".jpg";
    }

    private void sendPhoto(Uri uri, String captionText) {
        if (uri == null) return;
        senderTypingHandler.removeCallbacks(stopSenderTypingRunnable);
        sendActivityState("IDLE");

        runOnIoThread(() -> {
            try {
                boolean isStickerPayload = captionText != null && captionText.startsWith("STICKER:");
                boolean isRawFormatPreferred = isStickerPayload;
                if (uri != null) {
                    String uriStr = uri.toString().toLowerCase(Locale.US);
                    String mime = tryGetMimeType(uri);
                    if (uriStr.endsWith(".gif") || "image/gif".equalsIgnoreCase(mime)
                            || uriStr.endsWith(".png") || "image/png".equalsIgnoreCase(mime)
                            || uriStr.endsWith(".webp") || "image/webp".equalsIgnoreCase(mime)) {
                        isRawFormatPreferred = true;
                    }
                }

                byte[] photoBytes = null;

                if (isRawFormatPreferred) {
                    try (InputStream is = openInputStreamFromUri(uri);
                         ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                        if (is != null) {
                            byte[] buf = new byte[8192];
                            int len;
                            while ((len = is.read(buf)) != -1) {
                                baos.write(buf, 0, len);
                            }
                            photoBytes = baos.toByteArray();
                        }
                    } catch (Exception ignored) {}
                }

                if (photoBytes == null || photoBytes.length == 0) {
                    Bitmap bitmap = decodeSampledBitmapFromUri(uri, 1280, 1280);
                    if (bitmap == null && uri != null) {
                        String cleanP = getCleanFilePath(uri.getPath(), uri);
                        if (cleanP != null && new File(cleanP).exists()) {
                            bitmap = decodeSampledBitmapFromPath(cleanP, 1280, 1280);
                        }
                    }
                    if (bitmap != null) {
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        if (isStickerPayload) {
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos);
                        } else {
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);
                        }
                        photoBytes = baos.toByteArray();
                        try { if (!bitmap.isRecycled()) bitmap.recycle(); } catch (Throwable ignored) {}
                    }
                }

                if (photoBytes == null || photoBytes.length == 0) {
                    String cleanP = getCleanFilePath(uri != null ? uri.getPath() : null, uri);
                    photoBytes = getBytesFromPending(new PendingAttachmentItem(uri, cleanP, "Photo", 0, false, false, ChatMessage.MessageType.IMAGE, null, null));
                }

                if (photoBytes != null && photoBytes.length > 0) {
                    long timestamp = System.currentTimeMillis();
                    String time = TIME_FORMATTER.get().format(new Date(timestamp));
                    String messageId = sanitizeMsgIdPrefix(localUsername) + "_" + timestamp + "_" + UUID.randomUUID().toString();

                    String ext = detectImageExtension(photoBytes);
                    String filePrefix = isStickerPayload ? "sent_sticker_" : "sent_photo_";
                    String savedPhotoPath = null;
                    File photoFile = ChatHistoryManager.saveBytesToAtomicFile(this, filePrefix + timestamp + "_" + UUID.randomUUID().toString().substring(0, 4) + ext, photoBytes);
                    if (photoFile != null) {
                        savedPhotoPath = photoFile.getAbsolutePath();
                    }

                    byte[] captionBytes = null;
                    if (captionText != null && !captionText.trim().isEmpty()) {
                        captionBytes = captionText.trim().getBytes(StandardCharsets.UTF_8);
                    }

                    byte[] finalPhotoBytes;
                    if (captionBytes != null && captionBytes.length > 0) {
                        byte[] magic = "|PRM|".getBytes(StandardCharsets.UTF_8);
                        int capLen = captionBytes.length;
                        finalPhotoBytes = new byte[photoBytes.length + capLen + 4 + magic.length];
                        System.arraycopy(photoBytes, 0, finalPhotoBytes, 0, photoBytes.length);
                        System.arraycopy(captionBytes, 0, finalPhotoBytes, photoBytes.length, capLen);

                        finalPhotoBytes[finalPhotoBytes.length - 9] = (byte) (capLen >> 24);
                        finalPhotoBytes[finalPhotoBytes.length - 8] = (byte) (capLen >> 16);
                        finalPhotoBytes[finalPhotoBytes.length - 7] = (byte) (capLen >> 8);
                        finalPhotoBytes[finalPhotoBytes.length - 6] = (byte) capLen;

                        System.arraycopy(magic, 0, finalPhotoBytes, finalPhotoBytes.length - 5, magic.length);
                    } else {
                        finalPhotoBytes = photoBytes;
                    }

                    byte[] headerBytes = (messageId + ":::").getBytes(StandardCharsets.UTF_8);
                    byte[] fullPayload = new byte[headerBytes.length + finalPhotoBytes.length];
                    System.arraycopy(headerBytes, 0, fullPayload, 0, headerBytes.length);
                    System.arraycopy(finalPhotoBytes, 0, fullPayload, headerBytes.length, finalPhotoBytes.length);

                    final String photoPath = savedPhotoPath;
                    ChatMessage photoMsg = new ChatMessage(captionText, time, localUsername, true, null, timestamp, photoPath, messageId);
                    if (captionText != null && captionText.startsWith("STICKER:")) {
                        photoMsg.setMessageType(ChatMessage.MessageType.STICKER);
                        String[] parts = captionText.split(":", 3);
                        if (parts.length > 1) photoMsg.setStickerPackId(parts[1]);
                        if (parts.length > 2) photoMsg.setStickerPackName(parts[2]);
                    } else {
                        photoMsg.setMessageType(ChatMessage.MessageType.IMAGE);
                    }
                    final boolean isNotes = isNotesChat();
                    photoMsg.setMessageStatus(isNotes ? MessageStatus.NONE : MessageStatus.SENDING);
                    photoMsg.setSendingProgress(isNotes ? 100 : 0);
                    if (replyingToMessage != null) {
                        photoMsg.setReplyToMessageId(replyingToMessage.getMessageId());
                        photoMsg.setReplyToSender(replyingToMessage.getSenderLogin());
                        String qText = replyingToText != null && !replyingToText.isEmpty() ? replyingToText : replyingToMessage.getText();
                        photoMsg.setReplyToText(qText != null && !qText.isEmpty() ? qText : "Фотография");
                        photoMsg.setReplyToAttachmentIndex(replyingToAttachmentIndex);
                    }

                    java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
                    runOnUiThread(() -> {
                        try {
                            cancelReplyMode();
                            if (!isNotes) {
                                currentSendingTitle = photoMsg.isSticker() ? "Отправка стикера" : "Отправка фото";
                                showSendingProgressUi(0);
                                saveActivityStateToChatList(targetUsername, "SENDING_MEDIA");
                                sendActivityState("SENDING_MEDIA");
                            }
                            addMessageToUI(photoMsg);
                            if (!isNotes) {
                                saveLastMessageToChatList(photoMsg.isSticker() ? "Стикер" : "Фотография", MessageStatus.SENDING, false, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                            }
                        } catch (Throwable t) {
                            Log.e(TAG, "Error in UI update during sendPhoto", t);
                        } finally {
                            latch.countDown();
                        }
                    });

                    try {
                        latch.await(2, java.util.concurrent.TimeUnit.SECONDS);
                    } catch (InterruptedException ignored) {}

                    if (isNotes) {
                        return;
                    }

                    currentSendingMessageId = messageId;
                    activeSendingMessageId = messageId;
                    activeSendingTargetUsername = targetUsername;

                    if (isConnectionActive()) {
                        sendPacket(TYPE_PHOTO, fullPayload);
                    } else {
                        pendingMessageQueue.add(new PendingMessage(TYPE_PHOTO, fullPayload));
                        runOnUiThread(this::startPrimeConnection);
                    }
                } else {
                    Log.e(TAG, "Failed to decode photo from URI: " + uri);
                    runOnUiThread(() -> PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Не удалось загрузить фото", null));
                }
            } catch (Throwable e) {
                Log.e(TAG, "Failed to load photo", e);
                runOnUiThread(() -> PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Не удалось загрузить фото", null));
            }
        });
    }

    private String lastSentAvatarChecksum = "";
    private String lastSentCoverChecksum = "";

    private static Bitmap decodeSampledBitmapFromByteArray(byte[] data, int reqWidth, int reqHeight) {
        if (data == null || data.length == 0) return null;
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, options);
            if (options.outWidth <= 0 || options.outHeight <= 0) return null;

            options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight);
            options.inJustDecodeBounds = false;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeByteArray(data, 0, data.length, options);
        } catch (Throwable e) {
            Log.e(TAG, "Failed to decode sampled bitmap from byte array", e);
        }
        return null;
    }

    private Bitmap decodeSampledBitmapFromPath(String path, int reqWidth, int reqHeight) {
        if (path == null || path.trim().isEmpty()) return null;
        try {
            File f = new File(path.trim());
            if (!f.exists()) return null;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), options);
            if (options.outWidth <= 0 || options.outHeight <= 0) return null;
            options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight);
            options.inJustDecodeBounds = false;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), options);
        } catch (Throwable e) {
            Log.e(TAG, "Failed to decode sampled bitmap from path: " + path, e);
        }
        return null;
    }

    private Bitmap decodeSampledBitmapFromUri(Uri uri, int reqWidth, int reqHeight) {
        if (uri == null) return null;
        try {
            String filePath = null;
            if ("file".equalsIgnoreCase(uri.getScheme()) && uri.getPath() != null) {
                filePath = uri.getPath();
            } else if (uri.getScheme() == null) {
                filePath = uri.getPath() != null ? uri.getPath() : uri.toString();
            }

            if (filePath != null) {
                Bitmap bmp = decodeSampledBitmapFromPath(filePath, reqWidth, reqHeight);
                if (bmp != null) return bmp;
            }

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;

            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is != null) {
                    BitmapFactory.decodeStream(is, null, options);
                }
            } catch (Throwable ignored) {}

            if (options.outWidth <= 0 || options.outHeight <= 0) return null;

            options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight);
            options.inJustDecodeBounds = false;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;

            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is != null) {
                    return BitmapFactory.decodeStream(is, null, options);
                }
            } catch (Throwable ignored) {}
        } catch (Throwable e) {
            Log.e(TAG, "Failed to decode sampled bitmap from URI: " + uri, e);
        }
        return null;
    }

    private void sendLocalAvatar() {
        sendLocalAvatar(false);
    }

    private void sendLocalAvatar(boolean force) {
        if (isNotesChat() || !isConnectionActive()) return;
        runOnIoThread(() -> {
            try {
                String localAvatarUri = AvatarManager.getMyAvatarUri(this);
                if (localAvatarUri != null && !localAvatarUri.isEmpty()) {
                    boolean isGif = localAvatarUri.toLowerCase(Locale.US).endsWith(".gif") || localAvatarUri.toLowerCase(Locale.US).contains("gif");
                    byte[] avatarBytes = null;

                    Uri uri;
                    if (localAvatarUri.startsWith("content://") || localAvatarUri.startsWith("file://") || localAvatarUri.startsWith("android.resource://") || localAvatarUri.startsWith("http")) {
                        uri = Uri.parse(localAvatarUri);
                    } else {
                        uri = Uri.fromFile(new File(localAvatarUri));
                    }

                    if (isGif) {
                        try (InputStream is = getContentResolver().openInputStream(uri);
                             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                            if (is != null) {
                                byte[] buf = new byte[8192];
                                int len;
                                while ((len = is.read(buf)) != -1) {
                                    baos.write(buf, 0, len);
                                }
                                avatarBytes = baos.toByteArray();
                            }
                        }
                    } else {
                        avatarBytes = SettingsSupport.encodeHighQualityAvatarBytes(this, uri);
                    }

                    if (avatarBytes != null && avatarBytes.length > 0) {
                        String currentPeerKey = (deviceAddress != null ? deviceAddress : "") + "_" + (targetUsername != null ? targetUsername : "");
                        String checksum = localAvatarUri + "_" + avatarBytes.length + "_" + currentPeerKey;

                        if (!force && checksum.equals(lastSentAvatarChecksum)) {
                            Log.d(TAG, "Avatar unchanged and already sent to peer, skipping duplicate send.");
                            return;
                        }

                        lastSentAvatarChecksum = checksum;
                        sendPacket(TYPE_AVATAR, avatarBytes);
                    } else {
                        if (force || !"EMPTY_AVATAR".equals(lastSentAvatarChecksum)) {
                            lastSentAvatarChecksum = "EMPTY_AVATAR";
                            sendPacket(TYPE_AVATAR, new byte[0]);
                        }
                    }
                } else {
                    if (force || !"EMPTY_AVATAR".equals(lastSentAvatarChecksum)) {
                        lastSentAvatarChecksum = "EMPTY_AVATAR";
                        sendPacket(TYPE_AVATAR, new byte[0]);
                    }
                }
            } catch (Throwable e) {
                Log.e(TAG, "Failed to send local avatar", e);
            }
        });
    }

    private void sendLocalCover() {
        sendLocalCover(false);
    }

    private void sendLocalCover(boolean force) {
        if (isNotesChat() || !isConnectionActive() || isRecipientVersionBelow65()) return;
        runOnIoThread(() -> {
            try {
                SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                String currentUser = sp.getString("current_user", "");
                String localCoverUri = (currentUser != null && !currentUser.isEmpty())
                        ? sp.getString(currentUser + "_cover", null)
                        : null;
                if (localCoverUri == null || localCoverUri.isEmpty()) {
                    localCoverUri = sp.getString("my_profile_cover", null);
                }

                String currentPeerKey = (deviceAddress != null ? deviceAddress : "") + "_" + (targetUsername != null ? targetUsername : "");

                if (localCoverUri != null && !localCoverUri.isEmpty()) {
                    Uri uri;
                    if (localCoverUri.startsWith("content://") || localCoverUri.startsWith("file://") || localCoverUri.startsWith("android.resource://") || localCoverUri.startsWith("http")) {
                        uri = Uri.parse(localCoverUri);
                    } else {
                        uri = Uri.fromFile(new File(localCoverUri));
                    }

                    byte[] coverBytes = null;
                    Bitmap bitmap = decodeSampledBitmapFromUri(uri, 720, 720);
                    if (bitmap != null) {
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);
                        coverBytes = baos.toByteArray();
                        bitmap.recycle();
                    }

                    if (coverBytes != null && coverBytes.length > 0) {
                        String checksum = localCoverUri + "_" + coverBytes.length + "_" + currentPeerKey;
                        if (!force && checksum.equals(lastSentCoverChecksum)) {
                            return;
                        }
                        lastSentCoverChecksum = checksum;
                        sendPacket(TYPE_COVER, coverBytes);
                    }
                } else {
                    String emptyChecksum = "EMPTY_COVER_" + currentPeerKey;
                    if (force || !emptyChecksum.equals(lastSentCoverChecksum)) {
                        lastSentCoverChecksum = emptyChecksum;
                        sendPacket(TYPE_COVER, new byte[0]);
                    }
                }
            } catch (Throwable e) {
                Log.e(TAG, "Failed to send local cover", e);
            }
        });
    }

    private boolean isValidMacAddress(String address) {
        if (address == null || address.isEmpty() || "null".equalsIgnoreCase(address)) return false;
        try {
            return BluetoothAdapter.checkBluetoothAddress(address.toUpperCase(Locale.US));
        } catch (Exception e) {
            return false;
        }
    }

    private CharSequence formatDisplayName(String name) {
        if (name == null || name.isEmpty() || isValidMacAddress(name)) {
            name = "Собеседник";
        }
        String cleanName = name.replace("💻", "").trim();
        boolean isDesktop = isRemoteDesktop;
        try {
            if (!isDesktop) {
                isDesktop = AvatarManager.isDesktopContact(this, cleanName, deviceAddress);
            }
        } catch (Exception ignored) {}
        int accentColor = ColorAccentManager.getCurrentAccentColor(this);
        return AvatarManager.formatNameWithDesktopIcon(this, cleanName, isDesktop, accentColor);
    }

    private String findMacForTargetUsername(String targetName) {
        if (targetName == null || targetName.isEmpty()) return null;
        if (isValidMacAddress(targetName)) return targetName;
        try {
            SharedPreferences sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
            String jsonChats = ChatHistoryManager.getPersistedChatsJson(this);
            JSONArray chatArray = new JSONArray(jsonChats);
            for (int i = 0; i < chatArray.length(); i++) {
                JSONObject obj = chatArray.getJSONObject(i);
                String name = obj.optString("name");
                String login = obj.optString("login");
                String id = obj.optString("id");
                if ((targetName.equalsIgnoreCase(name) || targetName.equalsIgnoreCase(login)) && isValidMacAddress(id)) {
                    return id;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to read MAC from persisted_chats", e);
        }

        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled()) return null;
        try {
            @SuppressLint("MissingPermission")
            Set<BluetoothDevice> bonded = bluetoothAdapter.getBondedDevices();
            if (bonded != null && !bonded.isEmpty()) {
                for (BluetoothDevice dev : bonded) {
                    @SuppressLint("MissingPermission")
                    String devName = dev.getName();
                    if (devName != null && (devName.equalsIgnoreCase(targetName) || devName.contains("Prime"))) {
                        return dev.getAddress();
                    }
                }
                return bonded.iterator().next().getAddress();
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to find MAC for target username", e);
        }
        return null;
    }

    @SuppressLint("MissingPermission")
    private void startPrimeConnection() {
        startPrimeConnection(false);
    }

    @SuppressLint("MissingPermission")
    private void startPrimeConnection(boolean forceClient) {
        if (isNotesChat() || isChatDeleted || isManuallyDisconnected || isReaderMode()) return;
        if (isConnectionActive()) {
            updateInputVisibility(true);
            return;
        }

        Log.d(TAG, "Starting Fast Direct Connection via BluetoothConnectionManager (forceClient=" + forceClient + ")...");
        startAnimatingStatus("Установка связи", R.color.prime_accent);
        updateInputVisibility(false);

        connectTimeoutHandler.removeCallbacks(connectTimeoutRunnable);
        connectTimeoutHandler.postDelayed(connectTimeoutRunnable, 25000L);

        try {
            PrimeBluetoothService.startService(this);
        } catch (Throwable e) {
            Log.e(TAG, "Failed to start bluetooth service", e);
        }

        String localId = (localUsername != null && !localUsername.isEmpty()) ? localUsername : BluetoothSocketHolder.getLocalDeviceId(this);
        String remoteId = (targetUsername != null && !targetUsername.isEmpty()) ? targetUsername : deviceAddress;
        
        String addressToConnect = deviceAddress;
        if (!isValidMacAddress(addressToConnect)) {
            addressToConnect = getIntent().getStringExtra("EXTRA_DEVICE_ADDRESS");
        }
        if (!isValidMacAddress(addressToConnect)) {
            addressToConnect = findMacForTargetUsername(targetUsername);
        }

        if (bluetoothAdapter != null && bluetoothAdapter.isEnabled()) {
            if (isValidMacAddress(addressToConnect)) {
                BluetoothDevice device = bluetoothAdapter.getRemoteDevice(addressToConnect);
                BluetoothConnectionManager.getInstance().connectToDevice(
                        bluetoothAdapter,
                        device,
                        UUID_CHAT,
                        localId,
                        remoteId,
                        forceClient
                );
            } else {
                BluetoothConnectionManager.getInstance().startServer(bluetoothAdapter, UUID_CHAT);
            }
        }
    }

    @SuppressLint("MissingPermission")
    private synchronized void connected(BluetoothSocket socket, BluetoothDevice device) {
        connectionRetryCount = 0;
        autoRetryHandler.removeCallbacks(autoRetryRunnable);
        connectTimeoutHandler.removeCallbacks(connectTimeoutRunnable);
        if (bluetoothAdapter != null) {
            try {
                bluetoothAdapter.cancelDiscovery();
            } catch (Exception ignored) {}
        }

        String socketAddr = device != null ? device.getAddress() : null;
        if (socketAddr != null && !socketAddr.isEmpty()) {
            this.deviceAddress = socketAddr;
        }

        BluetoothConnectionManager.getInstance().onSocketConnected(socket, device);

        String resolvedAddress = deviceAddress != null ? deviceAddress : (socketAddr != null ? socketAddr : null);
        BluetoothSocketHolder.setActiveDeviceAddress(resolvedAddress);
        BluetoothSocketHolder.setActiveTargetUsername(targetUsername);

        saveLastMessageToChatList(null, null, false, "ONLINE");

        try {
            PrimeBluetoothService.startService(this);
        } catch (Throwable e) {
            Log.e(TAG, "Failed to start bluetooth service", e);
        }
    }

    public enum ConnectionState {
        DISCONNECTED,
        CONNECTING,
        CONNECTED,
        RECONNECTING
    }

    private ConnectionState currentConnectionState = ConnectionState.DISCONNECTED;
    private static boolean isActivityForeground = false;
    private static String activeChatPersonAddress = null;
    private static String activeChatPersonName = null;

    public static boolean isActivityForeground() {
        return isActivityForeground;
    }

    public static boolean isForegroundWithAddress(String address) {
        if (!isActivityForeground) return false;
        if (address == null || address.isEmpty()) return true;
        if (activeChatPersonAddress != null && activeChatPersonAddress.equalsIgnoreCase(address)) return true;
        if (activeChatPersonName != null && activeChatPersonName.equalsIgnoreCase(address)) return true;
        if ("PrimeDesktop".equalsIgnoreCase(address)) {
            if ("PrimeDesktop".equalsIgnoreCase(activeChatPersonAddress) ||
                (activeChatPersonAddress != null && (activeChatPersonAddress.contains(".") || activeChatPersonAddress.startsWith("ip_")))) {
                return true;
            }
            if (PrimeApplication.getAppContext() != null && AvatarManager.isDesktopContact(PrimeApplication.getAppContext(), activeChatPersonName, activeChatPersonAddress)) {
                return true;
            }
        }
        
        String remoteName = BluetoothConnectionManager.getInstance().getThreadRemoteUsername(address);
        if (remoteName != null && activeChatPersonName != null && remoteName.equalsIgnoreCase(activeChatPersonName)) {
            return true;
        }

        return false;
    }

    private boolean isMatchingDevice(String addrOrName) {
        if (addrOrName == null || addrOrName.isEmpty()) return false;

        // 1. Direct match with current active device address (MAC or "PrimeDesktop" or IP)
        if (this.deviceAddress != null && this.deviceAddress.equalsIgnoreCase(addrOrName)) return true;

        // 2. Desktop peer matching
        boolean isDesktopChat = isRemoteDesktop
                || "PrimeDesktop".equalsIgnoreCase(this.deviceAddress)
                || "PrimeDesktop".equalsIgnoreCase(this.targetUsername)
                || (this.deviceAddress != null && (this.deviceAddress.contains(".") || this.deviceAddress.startsWith("ip_")))
                || AvatarManager.isDesktopContact(this, this.targetUsername, this.deviceAddress);
        if (isDesktopChat && "PrimeDesktop".equalsIgnoreCase(addrOrName)) return true;

        // 3. Exact target username match (only if non-generic)
        boolean isGenericTarget = AvatarManager.isGenericIdentity(this.targetUsername);
        if (!isGenericTarget && this.targetUsername != null && this.targetUsername.equalsIgnoreCase(addrOrName)) {
            return true;
        }

        // 4. Secure device MAC binding check
        if (!isGenericTarget && this.targetUsername != null) {
            String savedMac = DeviceBindingManager.getSecureDeviceMac(this, this.targetUsername);
            if (savedMac != null && savedMac.equalsIgnoreCase(addrOrName)) {
                if (this.deviceAddress == null || this.deviceAddress.isEmpty() || !isValidMacAddress(this.deviceAddress)) {
                    this.deviceAddress = savedMac;
                }
                return true;
            }
        }

        // 5. Active connection remote username check
        if (!isGenericTarget && BluetoothConnectionManager.getInstance().isConnected(addrOrName)) {
            String threadRemoteName = BluetoothConnectionManager.getInstance().getThreadRemoteUsername(addrOrName);
            if (threadRemoteName != null && threadRemoteName.equalsIgnoreCase(this.targetUsername)) {
                if (isValidMacAddress(addrOrName)) {
                    if (this.deviceAddress == null || this.deviceAddress.isEmpty() || !isValidMacAddress(this.deviceAddress)) {
                        this.deviceAddress = addrOrName;
                        DeviceBindingManager.saveDeviceSecurely(this, this.targetUsername, addrOrName);
                    }
                }
                return true;
            }
        }

        // 6. Generic/placeholder screen that is not yet bound to ANY deviceAddress
        if ((this.deviceAddress == null || this.deviceAddress.trim().isEmpty()) && isGenericTarget) {
            if (isValidMacAddress(addrOrName)) {
                this.deviceAddress = addrOrName;
                return true;
            }
        }

        return false;
    }

    private String lastReportedSendingMsgId = null;
    private int lastReportedSendingProgress = -1;

    @Override
    public void onSendProgress(String deviceAddress, int progress) {
        if (!isMatchingDevice(deviceAddress)) return;
        runOnUiThread(() -> {
            String activeId = currentSendingMessageId != null ? currentSendingMessageId : activeSendingMessageId;
            if (progress >= 0 && progress < 100) {
                boolean sameMsg = activeId != null && activeId.equals(lastReportedSendingMsgId);
                if (!sameMsg || progress == 0 || Math.abs(progress - lastReportedSendingProgress) >= 2) {
                    lastReportedSendingMsgId = activeId;
                    lastReportedSendingProgress = progress;
                    if (chatAdapter != null && activeId != null) {
                        chatAdapter.updateMessageSendingProgress(activeId, progress);
                    }
                }
                showSendingProgressUi(progress);
            } else {
                lastReportedSendingMsgId = null;
                lastReportedSendingProgress = -1;
                if (chatAdapter != null && activeId != null) {
                    chatAdapter.updateMessageSendingProgress(activeId, 100);
                    ChatHistoryManager.updateMessageStatus(ChatPersonActivity.this, targetUsername, activeId, MessageStatus.SENT);
                    ChatMessage sentMsg = chatAdapter.findMessageById(activeId);
                    String summaryStr = "Медиафайл";
                    if (sentMsg != null) {
                        summaryStr = ChatMessage.getSummaryDescription(sentMsg);
                    }
                    saveLastMessageToChatList(summaryStr, MessageStatus.SENT, false, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                }
                hideSendingProgressUi();
                saveActivityStateToChatList(targetUsername, "IDLE");
                sendActivityState("IDLE");
            }
        });
    }

    private void ensureOnlineStateAndInputVisible() {
        runOnUiThread(() -> {
            isRemoteUserOnline = true;
            connectTimeoutHandler.removeCallbacks(connectTimeoutRunnable);
            setOnlineStatusIndicator(true);
            updateInputVisibility(true);
            updateConnectionStateInAdapter();
            stopAnimatingStatus();
            setStatusWithAnimation("В сети", R.color.prime_success);
            checkAndUpdateVersionInfoIsland();
        });
    }

    @Override
    public void onStateChanged(String deviceAddress, BluetoothConnectionManager.ConnectionState state, String deviceName) {
        if (!isMatchingDevice(deviceAddress)) return;
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            switch (state) {
                case CONNECTED:
                    isRemoteUserOnline = true;
                    ensureOnlineStateAndInputVisible();
                    sendHandshake();
                    sendLocalAvatar(true);
                    sendLocalCover(true);
                    flushPendingMessages();
                    sendReadReceiptsForUnreadMessages();
                    saveLastMessageToChatList(null, null, false, "ONLINE");
                    break;

                case CONNECTING:
                case LISTENING:
                    isRemoteUserOnline = false;
                    setOnlineStatusIndicator(false);
                    startAnimatingStatus("Установка связи", R.color.prime_accent);
                    updateInputVisibility(false);
                    saveLastMessageToChatList(null, null, false, "OFFLINE");
                    break;

                case DISCONNECTED:
                default:
                    isRemoteUserOnline = false;
                    setOnlineStatusIndicator(false);
                    stopAnimatingStatus();
                    updateOfflineLastSeenStatus();
                    updateInputVisibility(false);
                    saveLastMessageToChatList(null, null, false, "OFFLINE");
                    handleDisconnectionUiAndAutoReconnect();
                    break;
            }
            updateConnectionStateInAdapter();
        });
    }

    @Override
    public void onError(String deviceAddress, String errorMessage) {
        if (!isMatchingDevice(deviceAddress)) return;
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            Log.w(TAG, "Bluetooth Connection Error: " + errorMessage);
            
            if (currentSendingMessageId != null) {
                if (chatAdapter != null) chatAdapter.updateMessageStatusById(currentSendingMessageId, MessageStatus.NONE);
                ChatHistoryManager.updateMessageStatus(ChatPersonActivity.this, targetUsername, currentSendingMessageId, MessageStatus.NONE);
                currentSendingMessageId = null;
            }
            hideSendingProgressUi();
            
            String addr = this.deviceAddress != null ? this.deviceAddress : this.targetUsername;
            if (!BluetoothConnectionManager.getInstance().isConnected(addr)) {
                isRemoteUserOnline = false;
                setOnlineStatusIndicator(false);
                stopAnimatingStatus();
                updateOfflineLastSeenStatus();
                updateInputVisibility(false);
            }
        });
    }

    @Override
    public void onPacketReceived(String fromAddress, byte type, byte[] payload) {
        if (!isMatchingDevice(fromAddress)) return;
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            ensureOnlineStateAndInputVisible();
            processReceivedPacket(type, payload);
            boolean isDesktop = isRemoteDesktop
                    || "PrimeDesktop".equalsIgnoreCase(deviceAddress)
                    || "PrimeDesktop".equalsIgnoreCase(targetUsername)
                    || AvatarManager.isDesktopContact(this, targetUsername, deviceAddress);
            if (isDesktop && !"PrimeDesktop".equalsIgnoreCase(fromAddress)) {
                PrimeCompanionServer.INSTANCE.broadcastPacket(type, payload);
            }
        });
    }

    private void sendHandshake() {
        try {
            long now = System.currentTimeMillis();
            String myPresence = isActivityForeground ? "ONLINE" : ("OFFLINE:" + now);
            String handshake = AccountManager.buildHandshakePayload(
                    getApplicationContext(),
                    "HANDSHAKE:",
                    myPresence,
                    localUsername,
                    false,
                    isCleanChatStart()
            );
            sendPacket(TYPE_TEXT, handshake.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            Log.e(TAG, "Failed to send handshake", e);
        }
    }

    private void processReceivedPacket(byte type, byte[] payload) {
        if (payload == null) payload = new byte[0];
        try {
            switch (type) {
                case TYPE_TEXT:
                    String textData = new String(payload, StandardCharsets.UTF_8);
                    if (textData.startsWith("HANDSHAKE:")) {
                        RemoteProfileData parsedProfile = AccountManager.parseProfilePayload(textData, targetUsername);
                        if (parsedProfile.isCleanStart()) {
                            isCleanStartRequested = false;
                            ChatHistoryManager.clearDeletionStateForFreshChat(this, parsedProfile.getName(), deviceAddress);
                            if (!parsedProfile.getLogin().isEmpty()) {
                                ChatHistoryManager.clearDeletionStateForFreshChat(this, parsedProfile.getLogin(), deviceAddress);
                            }
                        } else if ((deviceAddress != null && ChatHistoryManager.hasPendingDeleteSync(this, deviceAddress))
                                || (targetUsername != null && ChatHistoryManager.hasPendingDeleteSync(this, targetUsername))) {
                            performCompleteChatDeletion();
                            break;
                        }
                        connectTimeoutHandler.removeCallbacks(connectTimeoutRunnable);
                        updateInputVisibility(true);

                        String data = textData.substring(10).trim();
                        String remoteName = targetUsername;
                        String remoteLogin = "";
                        String remotePresence = null;

                        remoteFeatures.clear();
                        if (parsedProfile.getFeatures() != null && !parsedProfile.getFeatures().isEmpty()) {
                            remoteFeatures.addAll(parsedProfile.getFeatures());
                        }
                        if (data.contains("login=") || data.contains("name=") || data.contains("presence=") || data.contains("platform=") || data.contains("device=")) {
                            String[] parts = data.split(";");
                            for (String p : parts) {
                                if (p.startsWith("login=")) remoteLogin = p.substring(6);
                                else if (p.startsWith("name=")) remoteName = p.substring(5);
                                else if (p.startsWith("version=")) {
                                    String verVal = p.substring(8).trim();
                                    if (verVal.toLowerCase(Locale.ROOT).contains("desk")) {
                                        isRemoteDesktop = true;
                                        AvatarManager.saveContactPreferenceSafely(ChatPersonActivity.this, targetUsername, "is_desktop", "true");
                                        if (deviceAddress != null) AvatarManager.saveContactPreferenceSafely(ChatPersonActivity.this, deviceAddress, "is_desktop", "true");
                                    } else {
                                        remoteVersionCode = parseVersionCode(verVal);
                                        saveRemoteVersionCode(remoteVersionCode);
                                        runOnUiThread(ChatPersonActivity.this::checkAndUpdateVersionInfoIsland);
                                    }
                                } else if (p.startsWith("features=")) {
                                    Set<String> feats = ChatProtocolCompat.parseFeatures(p.substring(9));
                                    remoteFeatures.addAll(feats);
                                    remoteHasVideoNotesSupport = ChatProtocolCompat.supportsVideoNotes(remoteVersionCode, isRemoteDesktop, remoteFeatures);
                                } else if (p.startsWith("presence=")) {
                                    remotePresence = p.substring(9);
                                } else if (p.equalsIgnoreCase("platform=desktop") || p.equalsIgnoreCase("device=pc") || p.equalsIgnoreCase("platform=desk") || p.startsWith("client=desk") || p.toLowerCase(Locale.ROOT).contains("desk")) {
                                    isRemoteDesktop = true;
                                    AvatarManager.saveContactPreferenceSafely(ChatPersonActivity.this, targetUsername, "is_desktop", "true");
                                    if (deviceAddress != null) AvatarManager.saveContactPreferenceSafely(ChatPersonActivity.this, deviceAddress, "is_desktop", "true");
                                }
                            }
                        } else {
                            remoteName = data;
                        }

                        if ("ONLINE".equalsIgnoreCase(remotePresence)) {
                            isRemoteUserOnline = true;
                            stopAnimatingStatus();
                            setStatusWithAnimation("В сети", R.color.prime_success);
                            saveLastMessageToChatList(null, null, false, "ONLINE");
                        } else if (remotePresence != null && remotePresence.startsWith("OFFLINE:")) {
                            isRemoteUserOnline = false;
                            stopAnimatingStatus();
                            try {
                                long ts = Long.parseLong(remotePresence.substring(8));
                                saveCustomLastSeenTimestamp(ts);
                                updateOfflineLastSeenStatus(ts);
                            } catch (Exception e) {
                                updateOfflineLastSeenStatus();
                            }
                            saveLastMessageToChatList(null, null, false, "OFFLINE");
                        } else {
                            if (isRemoteUserOnline) {
                                stopAnimatingStatus();
                                setStatusWithAnimation("В сети", R.color.prime_success);
                            } else {
                                stopAnimatingStatus();
                                updateOfflineLastSeenStatus();
                            }
                        }

                        if (remoteName != null && !remoteName.trim().isEmpty() && !remoteName.equals("1")) {
                            String oldName = this.targetUsername;
                            this.targetUsername = remoteName;
                            BluetoothConnectionManager.getInstance().setRemoteUsername(deviceAddress, remoteName);
                            if (tvChatName != null) tvChatName.setText(formatDisplayName(remoteName));

                            SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                            SharedPreferences.Editor ed = sp.edit();
                            if (deviceAddress != null && !deviceAddress.isEmpty() && !"PrimeDesktop".equalsIgnoreCase(deviceAddress)) {
                                AvatarManager.saveContactPreferenceSafely(this, deviceAddress, "contact_name", remoteName);
                                ed.putString("contact_name_" + deviceAddress, remoteName);
                                ed.putString(deviceAddress + "_name", remoteName);
                            }
                            if (remoteLogin != null && !remoteLogin.isEmpty() && !isLocalUserKey(remoteLogin)) {
                                AvatarManager.saveContactPreferenceSafely(this, remoteLogin, "contact_name", remoteName);
                                ed.putString("contact_name_" + remoteLogin, remoteName);
                                ed.putString(remoteLogin + "_name", remoteName);
                            }
                            ed.apply();

                            boolean isPlaceholder = oldName == null ||
                                                    AvatarManager.isGenericIdentity(oldName) ||
                                                    isValidMacAddress(oldName) ||
                                                    (deviceAddress != null && oldName.equalsIgnoreCase(deviceAddress));
                            if (isPlaceholder && oldName != null && !oldName.equalsIgnoreCase(remoteName)) {
                                migrateHistoryIfNeeded(oldName, remoteName);
                            }
                            if (deviceAddress != null && isValidMacAddress(deviceAddress)) {
                                migrateHistoryIfNeeded(deviceAddress, remoteName);
                            }

                            updatePersistedChatUser(deviceAddress, oldName, remoteName, remoteLogin);
                            ChatListNotifier.INSTANCE.notifyChanged();
                            sendBroadcast(new Intent("com.messenger.prime.NAME_CHANGED").setPackage(getPackageName()));
                        }
                        AccountManager.saveRemoteProfileMetadata(
                                this,
                                deviceAddress,
                                parsedProfile.getLogin(),
                                remoteName,
                                parsedProfile
                        );
                        if (parsedProfile.getHasAvatarFrameField()) {
                            updateAvatarUi(remoteAvatarUri, targetUsername);
                            ChatListNotifier.INSTANCE.notifyChanged();
                            sendBroadcast(new Intent(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED).setPackage(getPackageName()));
                        }
                        handler.sendEmptyMessage(HANDSHAKE_SUCCESS);

                        // Двусторонний ответ на Handshake
                        long now = System.currentTimeMillis();
                        String myPresence = isActivityForeground ? "ONLINE" : ("OFFLINE:" + now);
                        String ackPayload = AccountManager.buildHandshakePayload(
                                getApplicationContext(),
                                "HANDSHAKE_ACK:",
                                myPresence,
                                localUsername,
                                false,
                                isCleanChatStart()
                        );
                        sendPacket(TYPE_TEXT, ackPayload.getBytes(StandardCharsets.UTF_8));

                        sendLocalAvatar(true);
                        sendLocalCover(true);
                        PluginRuntime.dispatchPeerConnected(
                                ChatPersonActivity.this,
                                deviceAddress != null ? deviceAddress : "",
                                targetUsername != null ? targetUsername : ""
                        );
                    } else if (textData.startsWith("HANDSHAKE_ACK:")) {
                        connectTimeoutHandler.removeCallbacks(connectTimeoutRunnable);
                        updateInputVisibility(true);

                        RemoteProfileData ackProfile = AccountManager.parseProfilePayload(textData, targetUsername);
                        String data = textData.substring(14).trim();
                        String remoteName = targetUsername;
                        String remotePresence = null;

                        if (data.contains("name=") || data.contains("presence=")) {
                            for (String p : data.split(";")) {
                                if (p.startsWith("name=")) remoteName = p.substring(5);
                                else if (p.startsWith("presence=")) remotePresence = p.substring(9);
                            }
                        } else if (!data.isEmpty()) {
                            remoteName = data;
                        }
                        if (!ackProfile.getName().isEmpty()) {
                            remoteName = ackProfile.getName();
                        }

                        if ("ONLINE".equalsIgnoreCase(remotePresence)) {
                            isRemoteUserOnline = true;
                            stopAnimatingStatus();
                            setStatusWithAnimation("В сети", R.color.prime_success);
                            saveLastMessageToChatList(null, null, false, "ONLINE");
                        } else if (remotePresence != null && remotePresence.startsWith("OFFLINE:")) {
                            isRemoteUserOnline = false;
                            stopAnimatingStatus();
                            try {
                                long ts = Long.parseLong(remotePresence.substring(8));
                                saveCustomLastSeenTimestamp(ts);
                                updateOfflineLastSeenStatus(ts);
                            } catch (Exception e) {
                                updateOfflineLastSeenStatus();
                            }
                            saveLastMessageToChatList(null, null, false, "OFFLINE");
                        } else {
                            if (isRemoteUserOnline) {
                                stopAnimatingStatus();
                                setStatusWithAnimation("В сети", R.color.prime_success);
                            } else {
                                stopAnimatingStatus();
                                updateOfflineLastSeenStatus();
                            }
                        }

                        if (remoteName != null && !remoteName.trim().isEmpty() && !remoteName.equals("1")) {
                            String oldName = this.targetUsername;
                            this.targetUsername = remoteName;
                            BluetoothConnectionManager.getInstance().setRemoteUsername(deviceAddress, remoteName);
                            if (tvChatName != null) tvChatName.setText(formatDisplayName(remoteName));

                            SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                            SharedPreferences.Editor ed = sp.edit();
                            if (deviceAddress != null && !deviceAddress.isEmpty() && !"PrimeDesktop".equalsIgnoreCase(deviceAddress)) {
                                AvatarManager.saveContactPreferenceSafely(this, deviceAddress, "contact_name", remoteName);
                                ed.putString("contact_name_" + deviceAddress, remoteName);
                                ed.putString(deviceAddress + "_name", remoteName);
                            }
                            ed.apply();

                            boolean isPlaceholder = oldName == null ||
                                                    AvatarManager.isGenericIdentity(oldName) ||
                                                    isValidMacAddress(oldName) ||
                                                    (deviceAddress != null && oldName.equalsIgnoreCase(deviceAddress));
                            if (isPlaceholder && oldName != null && !oldName.equalsIgnoreCase(remoteName)) {
                                migrateHistoryIfNeeded(oldName, remoteName);
                            }
                            if (deviceAddress != null && isValidMacAddress(deviceAddress)) {
                                migrateHistoryIfNeeded(deviceAddress, remoteName);
                            }

                            updatePersistedChatUser(deviceAddress, oldName, remoteName, ackProfile.getLogin());
                            ChatListNotifier.INSTANCE.notifyChanged();
                            sendBroadcast(new Intent("com.messenger.prime.NAME_CHANGED").setPackage(getPackageName()));
                        }
                        AccountManager.saveRemoteProfileMetadata(
                                this,
                                deviceAddress,
                                ackProfile.getLogin(),
                                remoteName,
                                ackProfile
                        );
                        if (ackProfile.getHasAvatarFrameField()) {
                            updateAvatarUi(remoteAvatarUri, targetUsername);
                            ChatListNotifier.INSTANCE.notifyChanged();
                            sendBroadcast(new Intent(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED).setPackage(getPackageName()));
                        }
                        handler.sendEmptyMessage(HANDSHAKE_SUCCESS);
                        sendLocalAvatar(false);
                        sendLocalCover(false);
                    } else {
                        String textMsgId = extractMsgId(textData);
                        if (textMsgId != null && !textMsgId.isEmpty()) {
                        if (isActivityForeground) {
                            sendPacket(TYPE_READ_RECEIPT, textMsgId.getBytes(StandardCharsets.UTF_8));
                        } else {
                            pendingReadReceiptMsgId = textMsgId;
                            sendPacket(TYPE_ACK, new byte[0]);
                        }
                        }
                        if (isDuplicatePacket(textMsgId)) break;
                        handler.obtainMessage(MESSAGE_READ, payload.length, -1, payload).sendToTarget();

                        if (!isActivityForeground) {
                            ParsedMessagePayload parsed = ParsedMessagePayload.parse(textData);
                            PrimeBluetoothService.showMessageNotification(getApplicationContext(), targetUsername, parsed.realText, deviceAddress, null, textMsgId);
                        }
                    }
                    break;

                case TYPE_PHOTO:
                    if (payload.length > 0) {
                        String photoHeaderPreview = new String(payload, 0, Math.min(payload.length, 300), StandardCharsets.UTF_8);
                        boolean isEditPhoto = photoHeaderPreview.contains(":::EDIT_MSG:::");
                        String photoMsgId = extractMsgId(photoHeaderPreview);
                        if (photoMsgId != null && !photoMsgId.isEmpty()) {
                        if (isActivityForeground) {
                            sendPacket(TYPE_READ_RECEIPT, photoMsgId.getBytes(StandardCharsets.UTF_8));
                        } else {
                            pendingReadReceiptMsgId = photoMsgId;
                            sendPacket(TYPE_ACK, new byte[0]);
                        }
                        }
                        if (!isEditPhoto && isDuplicatePacket(photoMsgId)) break;
                        handler.obtainMessage(MESSAGE_READ_PHOTO, payload.length, -1, payload).sendToTarget();

                        if (!isActivityForeground && !isEditPhoto) {
                            PrimeBluetoothService.showMessageNotification(getApplicationContext(), targetUsername, "Фотография", deviceAddress, null, photoMsgId);
                        }
                    }
                    break;

                case TYPE_FILE:
                    if (payload.length > 0) {
                        String fileMetaStr = new String(payload, 0, Math.min(payload.length, 500), StandardCharsets.UTF_8);
                        boolean isEditFile = fileMetaStr.contains(":::EDIT_MSG:::");
                        String fileMsgId = extractMsgId(fileMetaStr);
                        if (fileMsgId != null && !fileMsgId.isEmpty()) {
                        if (isActivityForeground) {
                            sendPacket(TYPE_READ_RECEIPT, fileMsgId.getBytes(StandardCharsets.UTF_8));
                        } else {
                            pendingReadReceiptMsgId = fileMsgId;
                            sendPacket(TYPE_ACK, new byte[0]);
                        }
                        }
                        if (!isEditFile && isDuplicatePacket(fileMsgId)) break;
                        handler.obtainMessage(MESSAGE_READ_FILE, payload.length, -1, payload).sendToTarget();

                        if (!isActivityForeground && !isEditFile) {
                            PrimeBluetoothService.showMessageNotification(getApplicationContext(), targetUsername, "Файл", deviceAddress, null, fileMsgId);
                        }
                    }
                    break;

                case TYPE_TYPING:
                    String stateData = (payload.length > 0) ? new String(payload, StandardCharsets.UTF_8) : "STATE:TYPING";
                    handler.obtainMessage(MESSAGE_TYPING, -1, -1, stateData).sendToTarget();
                    break;

                case TYPE_EDIT:
                    String editData = new String(payload, StandardCharsets.UTF_8);
                    handler.obtainMessage(MESSAGE_EDIT_RECEIVED, -1, -1, editData).sendToTarget();
                    break;

                case TYPE_AVATAR:
                    final byte[] avatarPayload = payload;
                    runOnIoThread(() -> {
                        try {
                            if (avatarPayload == null || avatarPayload.length == 0) {
                                AvatarManager.clearContactAvatar(this, targetUsername, targetUsername, deviceAddress);
                                remoteAvatarUri = null;
                                updatePersistedChatAvatar(targetUsername, null);
                                sendBroadcast(new Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(getPackageName()));
                                runOnUiThread(() -> {
                                    if (!isFinishing() && !isDestroyed()) {
                                        updateAvatarUi(null, targetUsername);
                                        saveLastMessageToChatList(null, null, false, "ONLINE");
                                    }
                                    ChatListNotifier.INSTANCE.notifyChanged();
                                });
                            } else {
                                boolean isGif = avatarPayload.length > 3 && avatarPayload[0] == (byte)'G' && avatarPayload[1] == (byte)'I' && avatarPayload[2] == (byte)'F';
                                java.util.List<String> keys = new java.util.ArrayList<>();
                                if (deviceAddress != null && !deviceAddress.isEmpty()) keys.add(deviceAddress);
                                if (targetUsername != null && !targetUsername.isEmpty() && !isLocalUserKey(targetUsername)) keys.add(targetUsername);
                                String avatarUri = AvatarHistoryManager.saveReceivedContactAvatar(this, keys, avatarPayload, isGif);
                                if (avatarUri == null) return;
                                remoteAvatarUri = avatarUri;
                                updatePersistedChatAvatar(targetUsername, avatarUri);
                                sendBroadcast(new Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(getPackageName()));

                                runOnUiThread(() -> {
                                    if (!isFinishing() && !isDestroyed()) {
                                        updateAvatarUi(avatarUri, targetUsername);
                                        saveLastMessageToChatList(null, null, false, "ONLINE");
                                    }
                                    ChatListNotifier.INSTANCE.notifyChanged();
                                });
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Failed to save received avatar", e);
                        }
                    });
                    break;

                case TYPE_COVER:
                    final byte[] coverPayload = payload;
                    runOnIoThread(() -> {
                        try {
                            SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                            SharedPreferences.Editor ed = sp.edit();
                            if (coverPayload == null || coverPayload.length == 0) {
                                if (deviceAddress != null && !deviceAddress.isEmpty()) {
                                    ed.remove("contact_cover_" + deviceAddress);
                                    AvatarManager.saveContactPreferenceSafely(this, deviceAddress, "contact_cover", null);
                                }
                                if (targetUsername != null && !targetUsername.isEmpty() && !isLocalUserKey(targetUsername)) {
                                    ed.remove("contact_cover_" + targetUsername);
                                    AvatarManager.saveContactPreferenceSafely(this, targetUsername, "contact_cover", null);
                                }
                                ed.apply();
                                sendBroadcast(new Intent("com.messenger.prime.COVER_CHANGED").setPackage(getPackageName()));
                            } else {
                                String safeKey = (targetUsername != null && !targetUsername.isEmpty() && !isLocalUserKey(targetUsername))
                                        ? targetUsername
                                        : (deviceAddress != null ? deviceAddress : "peer");
                                File coverFile = ChatHistoryManager.saveBytesToAtomicFile(this, "rec_cover_" + safeKey + ".jpg", coverPayload);
                                if (coverFile == null) return;
                                String coverUri = Uri.fromFile(coverFile).toString();
                                if (deviceAddress != null && !deviceAddress.isEmpty()) {
                                    ed.putString("contact_cover_" + deviceAddress, coverUri);
                                    AvatarManager.saveContactPreferenceSafely(this, deviceAddress, "contact_cover", coverUri);
                                    ChatHistoryManager.saveBytesToAtomicFile(this, "rec_cover_" + deviceAddress + ".jpg", coverPayload);
                                }
                                if (targetUsername != null && !targetUsername.isEmpty() && !isLocalUserKey(targetUsername)) {
                                    ed.putString("contact_cover_" + targetUsername, coverUri);
                                    AvatarManager.saveContactPreferenceSafely(this, targetUsername, "contact_cover", coverUri);
                                }
                                ed.apply();
                                sendBroadcast(new Intent("com.messenger.prime.COVER_CHANGED").setPackage(getPackageName()));
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Failed to save received cover", e);
                        }
                    });
                    break;

                case TYPE_CHAT_DELETED:
                    boolean alreadyDeleted = isChatDeleted;
                    isChatDeleted = true;
                    String deletedByName = targetUsername;
                    String deletedByLogin = null;
                    if (payload.length > 0) {
                        String raw = new String(payload, StandardCharsets.UTF_8);
                        if (raw.startsWith("DELETE_CHAT:")) {
                            for (String p : raw.substring(12).split(";")) {
                                if (p.startsWith("name=")) deletedByName = p.substring(5);
                                else if (p.startsWith("login=")) deletedByLogin = p.substring(6);
                            }
                        } else {
                            deletedByName = raw;
                        }
                    }
                    String peerAddr = resolveTargetAddress();
                    if (peerAddr != null && !peerAddr.isEmpty()) {
                        ChatHistoryManager.setPendingDeleteSync(getApplicationContext(), peerAddr, false);
                        BluetoothConnectionManager.getInstance().blockMacAddress(peerAddr, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted by peer");
                        PrimeBluetoothService.cancelReconnect(getApplicationContext(), peerAddr);
                    }
                    if (deviceAddress != null && !deviceAddress.isEmpty()) {
                        ChatHistoryManager.setPendingDeleteSync(getApplicationContext(), deviceAddress, false);
                        BluetoothConnectionManager.getInstance().blockMacAddress(deviceAddress, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted by peer");
                        PrimeBluetoothService.cancelReconnect(getApplicationContext(), deviceAddress);
                    }
                    ChatHistoryManager.setPendingDeleteSync(getApplicationContext(), targetUsername, false);
                    PrimeBluetoothService.cancelReconnect(getApplicationContext(), targetUsername);
                    if (deletedByName != null && !deletedByName.isEmpty()) {
                        PrimeBluetoothService.cancelReconnect(getApplicationContext(), deletedByName);
                        ChatHistoryManager.deleteHistoryCompletely(getApplicationContext(), deletedByName, deviceAddress);
                        deleteChatFromChatListEx(deletedByName);
                    }
                    if (deletedByLogin != null && !deletedByLogin.isEmpty()) {
                        PrimeBluetoothService.cancelReconnect(getApplicationContext(), deletedByLogin);
                        ChatHistoryManager.deleteHistoryCompletely(getApplicationContext(), deletedByLogin, deviceAddress);
                        deleteChatFromChatListEx(deletedByLogin);
                    }
                    ChatHistoryManager.deleteHistoryCompletely(getApplicationContext(), targetUsername, deviceAddress);
                    deleteChatFromChatListEx(targetUsername);
                    if (deviceAddress != null) deleteChatFromChatListEx(deviceAddress);

                    DeviceBindingManager.unbindDeviceSecurely(getApplicationContext(), targetUsername, deviceAddress);
                    AvatarManager.clearContactAvatar(getApplicationContext(), targetUsername, deletedByName, deviceAddress);
                    BluetoothSocketHolder.removeConnection(deviceAddress, targetUsername);
                    try { BluetoothConnectionManager.getInstance().disconnect(peerAddr); } catch (Exception ignored) {}
                    PrimeNotification.cancelNotificationForUser(getApplicationContext(), targetUsername, deviceAddress);

                    Intent peerDelIntent = new Intent("com.messenger.prime.CHAT_DELETED").setPackage(getPackageName());
                    if (deviceAddress != null) peerDelIntent.putExtra("EXTRA_ADDRESS", deviceAddress);
                    if (targetUsername != null) peerDelIntent.putExtra("EXTRA_NAME", targetUsername);
                    if (deletedByLogin != null) peerDelIntent.putExtra("EXTRA_LOGIN", deletedByLogin);
                    if (deletedByName != null) peerDelIntent.putExtra("EXTRA_LOCAL_NAME", deletedByName);
                    peerDelIntent.putExtra("EXTRA_FROM_PEER", true);
                    sendBroadcast(peerDelIntent);

                    runOnUiThread(() -> {
                        closeAttachmentPanel();
                        if (chatAdapter != null) chatAdapter.setMessages(new ArrayList<>());
                        if (!alreadyDeleted) {
                            PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Собеседник удалил этот чат", null);
                        }
                        finish();
                    });
                    break;

                case TYPE_DISCONNECT:
                    handler.sendEmptyMessage(MESSAGE_DISCONNECTED);
                    break;

                case TYPE_READ_RECEIPT:
                    handler.obtainMessage(MESSAGE_READ_RECEIPT, payload.length, -1, payload).sendToTarget();
                    break;

                case TYPE_DELETE_MSG:
                    String deletedMsgId = new String(payload, StandardCharsets.UTF_8);
                    handler.obtainMessage(MESSAGE_DELETE_SINGLE, -1, -1, deletedMsgId).sendToTarget();
                    break;

                case TYPE_SYNC_DELETIONS:
                    String syncData = new String(payload, StandardCharsets.UTF_8);
                    if (!syncData.isEmpty()) {
                        String[] ids = syncData.split(",");
                        for (String id : ids) {
                            if (id != null && !id.trim().isEmpty()) {
                                String delId = id.trim();
                                ChatHistoryManager.deleteSingleMessage(getApplicationContext(), targetUsername, delId);
                                if (deviceAddress != null && !deviceAddress.isEmpty()) {
                                    ChatHistoryManager.deleteSingleMessage(getApplicationContext(), deviceAddress, delId);
                                }
                                handler.obtainMessage(MESSAGE_DELETE_SINGLE, -1, -1, delId).sendToTarget();
                            }
                        }
                    }
                    break;

                case TYPE_PRESENCE:
                    String presenceData = new String(payload, StandardCharsets.UTF_8);
                    handler.obtainMessage(MESSAGE_PRESENCE_UPDATED, -1, -1, presenceData).sendToTarget();
                    break;

                case TYPE_REACTION:
                    String rxData = new String(payload, StandardCharsets.UTF_8);
                    handler.obtainMessage(MESSAGE_REACTION_RECEIVED, -1, -1, rxData).sendToTarget();
                    break;

                case TYPE_PROFILE_UPDATE:
                    String profileData = new String(payload, StandardCharsets.UTF_8);
                    if (!profileData.isEmpty()) {
                        RemoteProfileData parsedProfile = AccountManager.parseProfilePayload(profileData, targetUsername);
                        String remoteName = parsedProfile.getName().isEmpty() ? targetUsername : parsedProfile.getName();
                        String remoteLogin = parsedProfile.getLogin();
                        AccountManager.saveRemoteProfileMetadata(this, deviceAddress, remoteLogin, remoteName, parsedProfile);

                        if (remoteName != null && !remoteName.trim().isEmpty() && !remoteName.equals("1")) {
                            String oldName = targetUsername;
                            targetUsername = remoteName;
                            if (tvChatName != null) tvChatName.setText(formatDisplayName(remoteName));

                            SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                            SharedPreferences.Editor ed = sp.edit();
                            if (deviceAddress != null && !deviceAddress.isEmpty() && !"PrimeDesktop".equalsIgnoreCase(deviceAddress)) {
                                ed.putString("contact_name_" + deviceAddress, remoteName);
                                ed.putString(deviceAddress + "_name", remoteName);
                            }
                            if (remoteLogin != null && !remoteLogin.isEmpty()) {
                                ed.putString("contact_name_" + remoteLogin, remoteName);
                                ed.putString(remoteLogin + "_name", remoteName);
                            }
                            ed.apply();

                            boolean isPlaceholder = oldName == null ||
                                                    oldName.equalsIgnoreCase("Собеседник") ||
                                                    oldName.equalsIgnoreCase("Prime User") ||
                                                    isValidMacAddress(oldName) ||
                                                    oldName.equalsIgnoreCase(deviceAddress);
                            if (isPlaceholder && oldName != null && !oldName.equalsIgnoreCase(remoteName)) {
                                migrateHistoryIfNeeded(oldName, remoteName);
                            }

                            updatePersistedChatUser(deviceAddress, oldName, remoteName, remoteLogin);
                            saveLastMessageToChatList(null, null, false, "ONLINE");
                            ChatListNotifier.INSTANCE.notifyChanged();
                            sendBroadcast(new Intent("com.messenger.prime.NAME_CHANGED").setPackage(getPackageName()));
                        }
                        if (parsedProfile.getHasAvatarFrameField()) {
                            updateAvatarUi(remoteAvatarUri, targetUsername);
                            ChatListNotifier.INSTANCE.notifyChanged();
                            sendBroadcast(new Intent(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED).setPackage(getPackageName()));
                        }
                        sendBroadcast(new Intent("com.messenger.prime.STATUS_UPDATED").setPackage(getPackageName()));
                    }
                    break;

                case TYPE_STICKER_PACK:
                    final byte[] stPackPayload = payload;
                    runOnIoThread(() -> com.messenger.prime.emoji.StickerManager.INSTANCE.parseAndSaveStickerPackPayload(ChatPersonActivity.this, stPackPayload));
                    break;

                case TYPE_STICKER_PACK_REQ:
                    final String reqPackId = payload != null ? new String(payload, StandardCharsets.UTF_8).trim() : "";
                    if (!reqPackId.isEmpty()) {
                        runOnIoThread(() -> {
                            byte[] packBytes = com.messenger.prime.emoji.StickerManager.INSTANCE.buildStickerPackPayload(ChatPersonActivity.this, reqPackId);
                            if (packBytes != null && packBytes.length > 0) {
                                sendPacket(TYPE_STICKER_PACK, packBytes);
                            }
                        });
                    }
                    break;

                case TYPE_PING:
                    if (isRemoteDesktop) {
                        sendPacket(TYPE_ACK, new byte[0]);
                    }
                    break;

                case TYPE_ACK:
                    // Delivery receipt acknowledged
                    break;
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to process received packet type: " + type, e);
        }
    }

    private void updateInputVisibility(boolean connected) {
        if (connected) {
            isRemoteUserOnline = true;
        }
        boolean active = connected || isConnectionActive();
        runOnUiThread(() -> {
            if (layoutInput != null) {
                boolean selectionMode = isMultiSelectionModeActive();
                if (selectionMode) {
                    layoutInput.animate().setListener(null).cancel();
                    layoutInput.setVisibility(View.GONE);
                    layoutInput.setTranslationY(0f);
                    layoutInput.setAlpha(1.0f);
                    if (emojiPanelHelper != null) {
                        if (emojiPanelHelper.isPanelOpen()) {
                            emojiPanelHelper.closePanel(false);
                        }
                        emojiPanelHelper.setConnectionAvailable(active);
                    }
                    closeAttachmentPanel();
                    hideSoftKeyboard();
                } else {
                    layoutInput.setVisibility(View.VISIBLE);
                    layoutInput.setAlpha(1.0f);
                }

                View bottomContainer = findViewById(R.id.bottomContainer);
                if (bottomContainer != null) {
                    bottomContainer.setVisibility(View.VISIBLE);
                    bottomContainer.setAlpha(1.0f);
                    bottomContainer.bringToFront();
                }

                if (etMessage != null) {
                    etMessage.setEnabled(active);
                    etMessage.setFocusable(active);
                    etMessage.setFocusableInTouchMode(active);
                    if (active) {
                        etMessage.setHint(isNotesChat() ? "Создать заметку..." : "Сообщение...");
                        etMessage.setAlpha(1.0f);
                    } else {
                        etMessage.setHint("Не в сети");
                        etMessage.setAlpha(0.5f);
                        etMessage.clearFocus();
                        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                        if (imm != null) {
                            imm.hideSoftInputFromWindow(etMessage.getWindowToken(), 0);
                        }
                    }
                }

                if (!active) {
                    closeAttachmentPanel();
                }

                if (!selectionMode) {
                    if (emojiPanelHelper != null) {
                        emojiPanelHelper.setConnectionAvailable(active);
                    }
                    updateActionButtonsVisibility(false);
                }
            }
        });
    }

    private Boolean lastSyncedConnectionActive = null;
    private final Handler connectionCheckHandler = new Handler(Looper.getMainLooper());
    private final Runnable connectionCheckRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isFinishing() && !isDestroyed() && isActivityForeground) {
                boolean active = isConnectionActive();
                if (isMultiSelectionModeActive()) {
                    if (layoutInput != null && layoutInput.getVisibility() == View.VISIBLE) {
                        layoutInput.animate().setListener(null).cancel();
                        layoutInput.setVisibility(View.GONE);
                        layoutInput.setTranslationY(0f);
                    }
                    closeAttachmentPanel();
                    if (lastSyncedConnectionActive == null || lastSyncedConnectionActive != active) {
                        lastSyncedConnectionActive = active;
                        updateConnectionStateInAdapter();
                    }
                    connectionCheckHandler.postDelayed(this, 4000);
                    return;
                }
                boolean stateChanged = lastSyncedConnectionActive == null || lastSyncedConnectionActive != active;
                if (stateChanged) {
                    lastSyncedConnectionActive = active;
                    if (btnAttach != null) {
                        btnAttach.setEnabled(active);
                        btnAttach.setClickable(active);
                        btnAttach.setAlpha(active ? 1.0f : 0.4f);
                        if (!active) closeAttachmentPanel();
                    }
                    if (btnFormat != null) {
                        btnFormat.setEnabled(active);
                        btnFormat.setClickable(active);
                        if (btnFormat.getVisibility() == View.VISIBLE && btnFormat.getTag() == null) {
                            btnFormat.setAlpha(active ? 1.0f : 0.4f);
                        }
                    }
                    if (etMessage != null) {
                        etMessage.setEnabled(active);
                        etMessage.setFocusable(active);
                        etMessage.setFocusableInTouchMode(active);
                        if (active) {
                            if (isNotesChat()) {
                                etMessage.setHint("Создать заметку...");
                            } else if ("Не в сети".equals(String.valueOf(etMessage.getHint()))) {
                                etMessage.setHint("Сообщение...");
                            }
                            etMessage.setAlpha(1.0f);
                        } else {
                            etMessage.setHint("Не в сети");
                            etMessage.setAlpha(0.5f);
                        }
                    }
                    updateConnectionStateInAdapter();
                }
                boolean hasText = etMessage != null && etMessage.getText() != null && etMessage.getText().toString().trim().length() > 0;
                boolean hasAttachment = currentPendingAttachment != null && currentPendingAttachment.items != null && !currentPendingAttachment.items.isEmpty();
                boolean shouldShowSend = hasText || hasAttachment;
                boolean inTransition = android.os.SystemClock.uptimeMillis() < actionButtonsTransitionUntilMs;
                if (!inTransition && btnSend != null && btnVoiceVideoNote != null) {
                    if ((shouldShowSend && btnVoiceVideoNote.getVisibility() == View.VISIBLE)
                            || (!shouldShowSend && btnSend.getVisibility() == View.VISIBLE)) {
                        updateActionButtonsVisibility(false);
                    }
                }
                if (stateChanged) {
                    if (btnSend != null && shouldShowSend) {
                        btnSend.setEnabled(active);
                        btnSend.setClickable(active);
                        if (!inTransition) btnSend.setAlpha(active ? 1.0f : 0.4f);
                    }
                    if (btnVoiceVideoNote != null && !shouldShowSend) {
                        btnVoiceVideoNote.setEnabled(active);
                        btnVoiceVideoNote.setClickable(active);
                        if (!inTransition) btnVoiceVideoNote.setAlpha(active ? 1.0f : 0.4f);
                    }
                }
                connectionCheckHandler.postDelayed(this, 4000);
            }
        }
    };

    private void handleDisconnectionUiAndAutoReconnect() {
        if (isNotesChat()) return;
        if (!isChatDeleted && !isFinishing() && !isDestroyed() && !isManuallyDisconnected && !isReaderMode() && isActivityForeground) {
            autoRetryHandler.removeCallbacks(autoRetryRunnable);
            if (connectionRetryCount >= 4) {
                Log.d(TAG, "Max auto-reconnect attempts reached (4). Stopping idle auto-retry loop.");
                stopAnimatingStatus();
                updateOfflineLastSeenStatus();
                setOnlineStatusIndicator(false);
                updateInputVisibility(false);
                return;
            }
            long backoff = connectionRetryCount <= 1 ? 3000L : (connectionRetryCount == 2 ? 8000L : (connectionRetryCount == 3 ? 15000L : 25000L));
            long jitter = (long) (Math.random() * 800);
            autoRetryHandler.postDelayed(autoRetryRunnable, backoff + jitter);
        }
    }

    private void connectionFailed() {
        if (isChatDeleted || isNotesChat()) return;
        handleDisconnectionUiAndAutoReconnect();
    }

    private void connectionLost() {
        if (isNotesChat()) return;
        BluetoothSocketHolder.removeConnection(deviceAddress, targetUsername);
        isRemoteUserOnline = false;

        handleDisconnectionUiAndAutoReconnect();
    }

    @Override
    public void finish() {
        super.finish();
        boolean isEmbedded = false;
        try {
            isEmbedded = androidx.window.embedding.ActivityEmbeddingController.getInstance(this).isActivityEmbedded(this);
        } catch (Exception ignored) {}
        if (isEmbedded) {
            Intent placeholderIntent = new Intent(this, ChatPlaceholderActivity.class);
            placeholderIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(placeholderIntent);
        }
        PrimeTransitions.applyCloseTransition(this);
    }

    private void showBackgroundNotification(String title, String message) {
        String addr = (title != null && title.equalsIgnoreCase(targetUsername)) ? deviceAddress : null;
        PrimeNotification.postMessageNotification(this, title, message, addr);
    }

    private Bitmap getAvatarBitmapForNotification(String name, String avatarUri, String devAddress) {
        try {
            Bitmap bmp = null;
            SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
            String contactAvatar = AvatarManager.getContactAvatarUriOrFile(this, name, name, devAddress);
            if (contactAvatar == null) contactAvatar = avatarUri;

            File[] candidates = new File[] {
                devAddress != null ? new File(getFilesDir(), "rec_avatar_" + devAddress + ".jpg") : null,
                devAddress != null ? new File(getFilesDir(), "rec_avatar_" + devAddress + ".gif") : null,
                new File(getFilesDir(), "rec_avatar_" + name + ".jpg"),
                new File(getFilesDir(), "rec_avatar_" + name + ".gif")
            };
            for (File f : candidates) {
                if (f != null && f.exists() && f.length() > 0) {
                    bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
                    if (bmp != null) break;
                }
            }

            if (bmp == null && contactAvatar != null && !contactAvatar.isEmpty()) {
                try {
                    Uri uri = Uri.parse(contactAvatar);
                    if ("file".equals(uri.getScheme()) && uri.getPath() != null) {
                        File file = new File(uri.getPath());
                        if (file.exists()) {
                            bmp = BitmapFactory.decodeFile(file.getAbsolutePath());
                        }
                    }
                } catch (Exception ignored) {}
            }
            
            if (bmp != null) {
                // Обязательно сжимаем аватарку для уведомления, чтобы избежать TransactionTooLargeException (лимит 1MB)
                if (bmp.getWidth() > 256 || bmp.getHeight() > 256) {
                    float ratio = Math.min(256f / bmp.getWidth(), 256f / bmp.getHeight());
                    Bitmap scaled = Bitmap.createScaledBitmap(bmp, Math.round(bmp.getWidth() * ratio), Math.round(bmp.getHeight() * ratio), true);
                    if (scaled != bmp && !bmp.isRecycled()) {
                        bmp.recycle();
                    }
                    bmp = scaled;
                }
                return bmp;
            }
        } catch (Exception ignored) {}
        return createLetterAvatar(name, 120);
    }

    @SuppressLint("MissingPermission")
    @Override
    protected void onDestroy() {
        AvatarFrameLayout headerFrame = findViewById(R.id.avatarFrameChatHeader);
        if (headerFrame != null) {
            AvatarFrameHelper.stopFrameRotation(headerFrame, false);
        }
        if (currentSendingMessageId == null && activeSendingMessageId == null) {
            PrimeNotification.INSTANCE.cancelSendingProgressNotification(this);
        }
        boolean handedOffVideoNote = false;
        if (isFinishing() && !isChangingConfigurations() && !isChatDeleted && chatAdapter != null) {
            ChatMessage activeVn = chatAdapter.getCurrentlyPlayingVideoNote();
            int activePos = chatAdapter.getCurrentlyPlayingPosition();
            if (activeVn != null && activeVn.getImagePath() != null && !activeVn.getImagePath().isEmpty()) {
                int posMs = 0;
                int durMs = 0;
                boolean playingNow = false;
                if (floatingPipManager != null && floatingPipManager.isShowing()) {
                    posMs = floatingPipManager.getCurrentPosition();
                    durMs = floatingPipManager.getDuration();
                    playingNow = floatingPipManager.isPlaying();
                } else if (activePos != -1 && rvMessages != null) {
                    RecyclerView.ViewHolder holder = rvMessages.findViewHolderForAdapterPosition(activePos);
                    if (holder != null && holder.itemView != null) {
                        com.messenger.prime.TextureVideoView vv = holder.itemView.findViewById(R.id.vvVideoNotePlayer);
                        if (vv != null) {
                            posMs = vv.getCurrentPosition();
                            durMs = vv.getDuration();
                            playingNow = vv.isPlaying();
                        }
                    }
                }
                float spd = videoNoteIslandManager != null ? videoNoteIslandManager.getCurrentSpeed(this) : 1.0f;
                String senderLabel = formatDisplayName(activeVn.getSenderLogin()).toString();
                String shapeTag = activeVn.getVideoNoteShapeTag();
                com.messenger.prime.ActiveMediaSource vnSource = new com.messenger.prime.ActiveMediaSource(
                        isNotesChat() ? "Заметки" : (targetUsername != null ? targetUsername : ""),
                        isNotesChat() ? "notes_chat_item" : (deviceAddress != null ? deviceAddress : ""),
                        isNotesChat(),
                        activeVn.getMessageId()
                );
                stopAllVideoNotePlayback();
                com.messenger.prime.PrimeVideoNoteBackgroundManager.handoffFromChat(
                        getApplicationContext(),
                        activeVn.getImagePath(),
                        senderLabel,
                        shapeTag != null ? shapeTag : "50",
                        posMs,
                        durMs,
                        playingNow,
                        spd,
                        vnSource
                );
                handedOffVideoNote = true;
            }
        }
        if (!handedOffVideoNote) {
            stopAllVideoNotePlayback();
        }
        if (chatAdapter != null) {
            chatAdapter.cleanup();
        }
        PrimeMusicManager.INSTANCE.removeListener(this);
        if (companionPacketListener != null) {
            PrimeCompanionServer.removePacketListener(companionPacketListener);
            companionPacketListener = null;
        }
        if (emojiPanelHelper != null) {
            emojiPanelHelper.onDestroy();
        }
        if (attachmentDialog != null) {
            try {
                if (attachmentDialog.isShowing()) {
                    attachmentDialog.dismiss();
                }
            } catch (Exception ignored) {}
            attachmentDialog = null;
            layoutAttachmentPanel = null;
        }
        super.onDestroy();
        if (isHistorySyncReceiverRegistered) {
            isHistorySyncReceiverRegistered = false;
            try {
                unregisterReceiver(historySyncReceiver);
            } catch (Exception ignored) {}
        }
        if (isChatDeletedReceiverRegistered) {
            isChatDeletedReceiverRegistered = false;
            try {
                unregisterReceiver(chatDeletedReceiver);
            } catch (Exception ignored) {}
        }
        // ioExecutor is shared static; let ongoing transfers finish in background
        try {
            getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                    .unregisterOnSharedPreferenceChangeListener(profileChangeListener);
        } catch (Exception ignored) {}

        if (handler != null) handler.removeCallbacksAndMessages(null);
        if (handoffDropAnimator != null) {
            handoffDropAnimator.cancel();
            handoffDropAnimator = null;
        }
        if (connectionCheckHandler != null) connectionCheckHandler.removeCallbacksAndMessages(null);
        if (islandProgressHandler != null) islandProgressHandler.removeCallbacksAndMessages(null);
        if (senderTypingHandler != null) senderTypingHandler.removeCallbacksAndMessages(null);
        if (lastSeenHandler != null) lastSeenHandler.removeCallbacksAndMessages(null);
        if (typingResetHandler != null) typingResetHandler.removeCallbacksAndMessages(null);
        if (dateHideHandler != null) dateHideHandler.removeCallbacksAndMessages(null);
        if (connectTimeoutHandler != null) connectTimeoutHandler.removeCallbacksAndMessages(null);
        sendingProgressWatchdogHandler.removeCallbacksAndMessages(null);
        if (deletionHandler != null) deletionHandler.removeCallbacksAndMessages(null);
        if (statusAnimHandler != null) statusAnimHandler.removeCallbacksAndMessages(null);
        if (galleryThumbnailExecutor != null) {
            try { galleryThumbnailExecutor.shutdownNow(); } catch (Exception ignored) {}
        }
        if (videoMessageRecorder != null) {
            try { videoMessageRecorder.destroy(); } catch (Exception ignored) {}
            videoMessageRecorder = null;
        }

        if (bluetoothAdapter != null) {
            try {
                bluetoothAdapter.cancelDiscovery();
            } catch (Exception ignored) {}
        }

        isActivityForeground = false;
        activeChatPersonAddress = null;
        activeChatPersonName = null;
        BluetoothConnectionManager.getInstance().removeCallback(this);
    }

    // --- Потоки Bluetooth ---

    public class ConnectedThread extends Thread {
        private final BluetoothSocket mmSocket;
        private final DataInputStream mmInStream;
        private final DataOutputStream mmOutStream;
        private boolean isHandshakeDone = false;
        private Handler keepAliveHandler;
        private Runnable keepAliveRunnable;
        private volatile Handler activeUiHandler;
        private String threadRemoteUsername;
        private String threadRemoteAddress;
        private final Object writeLock = new Object();
        private final ExecutorService controlWriteExecutor = Executors.newSingleThreadExecutor();
        private final ExecutorService mediaWriteExecutor = Executors.newSingleThreadExecutor();
        private volatile boolean isMediaSendingCancelled = false;

        public void cancelCurrentMediaSend() {
            isMediaSendingCancelled = true;
        }

        public ConnectedThread(BluetoothSocket socket, boolean handshakeDone) {
            mmSocket = socket;
            this.activeUiHandler = handler;
            if (socket != null && socket.getRemoteDevice() != null) {
                try {
                    this.threadRemoteAddress = socket.getRemoteDevice().getAddress();
                    this.threadRemoteUsername = socket.getRemoteDevice().getName();
                } catch (SecurityException ignored) {}
            }
            if (this.threadRemoteUsername == null || this.threadRemoteUsername.isEmpty()) {
                this.threadRemoteUsername = targetUsername;
            }
            if (this.threadRemoteAddress == null || this.threadRemoteAddress.isEmpty()) {
                this.threadRemoteAddress = deviceAddress;
            }
            DataInputStream tmpIn = null;
            DataOutputStream tmpOut = null;
            try {
                tmpIn = new DataInputStream(socket.getInputStream());
                tmpOut = new DataOutputStream(socket.getOutputStream());
            } catch (IOException e) {
                Log.e(TAG, "temp sockets not created", e);
            }
            mmInStream = tmpIn;
            mmOutStream = tmpOut;
            isHandshakeDone = handshakeDone;
            if (isHandshakeDone) {
                postToUi(HANDSHAKE_SUCCESS, -1, -1, null);
            }
        }

        public String getRemoteUsername() {
            return (threadRemoteUsername != null && !threadRemoteUsername.isEmpty()) ? threadRemoteUsername : targetUsername;
        }

        public void setUiHandler(Handler uiHandler) {
            this.activeUiHandler = uiHandler;
        }

        public Handler getUiHandler() {
            return activeUiHandler;
        }

        private void postToUi(int what, int arg1, int arg2, Object obj) {
            Handler h = activeUiHandler;
            if (h == null && handler != null) {
                h = handler;
            }
            if (h != null) {
                h.obtainMessage(what, arg1, arg2, obj).sendToTarget();
            }
        }

        public void run() {
            if (mmInStream == null || mmOutStream == null) return;
            // Отправляем рукопожатие и аватар сразу при старте
            try {
                long now = System.currentTimeMillis();
                String myPresence = isActivityForeground ? "ONLINE" : ("OFFLINE:" + now);
                String handshake = AccountManager.buildHandshakePayload(
                        getApplicationContext(),
                        "HANDSHAKE:",
                        myPresence,
                        localUsername,
                        false,
                        isCleanChatStart()
                );
                sendPacket(TYPE_TEXT, handshake.getBytes(StandardCharsets.UTF_8));
                sendLocalAvatar();
                sendLocalCover();
            } catch (Exception e) {
                Log.e(TAG, "Exception during handshake write", e);
            }

            keepAliveHandler = new Handler(Looper.getMainLooper());
            keepAliveRunnable = new Runnable() {
                @Override
                public void run() {
                    if (mmSocket == null || !mmSocket.isConnected()) {
                        keepAliveHandler.removeCallbacks(this);
                        return;
                    }
                    sendPacket(TYPE_PING, new byte[0]);
                    keepAliveHandler.postDelayed(this, 8000); // 8s ping keeps Bluetooth ACL link active
                }
            };
            keepAliveHandler.postDelayed(keepAliveRunnable, 8000);

            while (true) {
                try {
                    byte type = mmInStream.readByte();
                    int length = mmInStream.readInt();
                    
                    if (length < 0 || length > 100 * 1024 * 1024) {
                        throw new IOException("Invalid packet length: " + length);
                    }

                    byte[] payload = null;
                    if (length > 0) {
                        try {
                            payload = new byte[length];
                            mmInStream.readFully(payload);
                        } catch (OutOfMemoryError e) {
                            Log.e(TAG, "OOM while allocating payload of size " + length, e);
                            // Пропускаем байты, чтобы не сломать синхронизацию потока
                            int bytesToSkip = length;
                            byte[] skipBuffer = new byte[8192];
                            while (bytesToSkip > 0) {
                                int read = mmInStream.read(skipBuffer, 0, Math.min(bytesToSkip, skipBuffer.length));
                                if (read < 0) throw new IOException("Stream closed during OOM skip");
                                bytesToSkip -= read;
                            }
                            postToUi(MESSAGE_SEND_CANCELLED, -1, -1, null);
                            continue;
                        }
                    }

                    if (isChatDeleted && type != TYPE_CHAT_DELETED) {
                        continue;
                    }

                    if (type == TYPE_PING) {
                        if (isRemoteUserOnline) {
                            saveLastMessageToChatList(null, null, false, "ONLINE");
                            postToUi(HANDSHAKE_SUCCESS, -1, -1, null);
                        }
                        continue;
                    }

                    if (type == TYPE_ACK) {
                        continue;
                    }

                    if (type == TYPE_READ_RECEIPT && payload != null) {
                        postToUi(MESSAGE_READ_RECEIPT, payload.length, -1, payload);
                        saveLastMessageToChatList(null, MessageStatus.READ, false, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                    } else if (type == TYPE_DISCONNECT) {
                        postToUi(MESSAGE_DISCONNECTED, -1, -1, null);
                        saveLastMessageToChatList(null, MessageStatus.NONE, false, "OFFLINE");
                    } else if (type == TYPE_TEXT && payload != null) {
                        sendPacket(TYPE_ACK, new byte[0]);
                        String receivedData = new String(payload, StandardCharsets.UTF_8);
                        
                        if (receivedData.startsWith("HANDSHAKE:") || receivedData.startsWith("HANDSHAKE_ACK:")) {
                            isHandshakeDone = true;
                            isRemoteUserOnline = true;
                            RemoteProfileData parsedProfile = AccountManager.parseProfilePayload(receivedData, targetUsername);
                            String subPrefix = receivedData.startsWith("HANDSHAKE_ACK:") ? receivedData.substring(14).trim() : receivedData.substring(10).trim();
                            String data = subPrefix;
                            String remoteLogin = targetUsername;
                            String remoteName = targetUsername;
                            remoteFeatures.clear();
                            if (data.contains("login=") || data.contains("name=") || data.contains("platform=") || data.contains("device=")) {
                                String[] parts = data.split(";");
                                for (String p : parts) {
                                    if (p.startsWith("login=")) remoteLogin = p.substring(6);
                                    else if (p.startsWith("name=")) remoteName = p.substring(5);
                                    else if (p.startsWith("version=")) {
                                        String verVal = p.substring(8).trim();
                                        if (verVal.toLowerCase(Locale.ROOT).contains("desk")) {
                                            isRemoteDesktop = true;
                                            AvatarManager.saveContactPreferenceSafely(ChatPersonActivity.this, targetUsername, "is_desktop", "true");
                                            if (deviceAddress != null) AvatarManager.saveContactPreferenceSafely(ChatPersonActivity.this, deviceAddress, "is_desktop", "true");
                                        } else {
                                            remoteVersionCode = parseVersionCode(verVal);
                                            saveRemoteVersionCode(remoteVersionCode);
                                            runOnUiThread(ChatPersonActivity.this::checkAndUpdateVersionInfoIsland);
                                        }
                                    } else if (p.startsWith("features=")) {
                                        remoteFeatures.addAll(ChatProtocolCompat.parseFeatures(p.substring(9)));
                                        remoteHasVideoNotesSupport = ChatProtocolCompat.supportsVideoNotes(remoteVersionCode, isRemoteDesktop, remoteFeatures);
                                    } else if (p.equalsIgnoreCase("platform=desktop") || p.equalsIgnoreCase("device=pc") || p.equalsIgnoreCase("platform=desk") || p.startsWith("client=desk") || p.toLowerCase(Locale.ROOT).contains("desk")) {
                                        isRemoteDesktop = true;
                                        AvatarManager.saveContactPreferenceSafely(ChatPersonActivity.this, targetUsername, "is_desktop", "true");
                                        if (deviceAddress != null) AvatarManager.saveContactPreferenceSafely(ChatPersonActivity.this, deviceAddress, "is_desktop", "true");
                                    }
                                }
                            } else {
                                remoteName = data;
                            }

                            AccountManager.saveRemoteProfileMetadata(
                                    getApplicationContext(),
                                    this.threadRemoteAddress,
                                    parsedProfile.getLogin(),
                                    remoteName,
                                    parsedProfile
                            );
                            if (parsedProfile.getHasAvatarFrameField()) {
                                sendBroadcast(new Intent(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED).setPackage(getPackageName()));
                                ChatListNotifier.INSTANCE.notifyChanged();
                            }

                            if (!remoteName.isEmpty()) {
                                String oldName = getRemoteUsername();
                                this.threadRemoteUsername = remoteName;
                                
                                BluetoothSocketHolder.setActiveTargetUsername(remoteName);
                                BluetoothSocketHolder.registerConnection(this.threadRemoteAddress, remoteName, mmSocket, this);
                                
                                if (oldName != null && !oldName.equalsIgnoreCase(remoteName) && !isValidMacAddress(oldName)) {
                                    migrateHistoryIfNeeded(oldName, remoteName);
                                }
                                
                                SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                                if (this.threadRemoteAddress != null && !this.threadRemoteAddress.isEmpty()) {
                                    sp.edit().putString("contact_name_" + this.threadRemoteAddress, remoteName).apply();
                                }

                                updatePersistedChatUser(this.threadRemoteAddress, oldName, remoteName, remoteLogin);

                                final String finalName = remoteName;

                                if (Objects.equals(oldName, ChatPersonActivity.this.targetUsername) || Objects.equals(this.threadRemoteAddress, ChatPersonActivity.this.deviceAddress) || Objects.equals(remoteName, ChatPersonActivity.this.targetUsername)) {
                                    ChatPersonActivity.this.targetUsername = remoteName;
                                    try {
                                        getIntent().putExtra("EXTRA_CHAT_NAME", remoteName);
                                    } catch (Exception ignored) {}

                                    runOnUiThread(() -> {
                                        if (!isFinishing() && !isDestroyed()) {
                                            if (tvChatName != null) tvChatName.setText(formatDisplayName(finalName));
                                            updateAvatarUi(remoteAvatarUri, finalName);
                                            if (chatAdapter != null && rvMessages != null) {
                                                List<ChatMessage> updatedHistory = ChatHistoryManager.loadMessages(ChatPersonActivity.this, finalName);
                                                chatAdapter.setMessages(updatedHistory);
                                                if (chatAdapter.getItemCount() > 0) {
                                                    rvMessages.post(() -> {
                                                        if (chatAdapter != null && chatAdapter.getItemCount() > 0 && rvMessages != null) {
                                                            rvMessages.scrollToPosition(chatAdapter.getItemCount() - 1);
                                                        }
                                                    });
                                                }
                                            }
                                        }
                                    });
                                }

                                postToUi(HANDSHAKE_SUCCESS, -1, -1, null);
                            } else {
                                postToUi(HANDSHAKE_SUCCESS, -1, -1, null);
                            }
                            continue;
                        }

                        if (activeUiHandler != null) {
                            String textMsgId = extractMsgId(receivedData);
                            if (textMsgId != null && !textMsgId.isEmpty()) {
                if (isActivityForeground) {
                    sendPacket(TYPE_READ_RECEIPT, textMsgId.getBytes(StandardCharsets.UTF_8));
                } else {
                    pendingReadReceiptMsgId = textMsgId;
                    sendPacket(TYPE_ACK, new byte[0]);
                }
                            }
                            postToUi(MESSAGE_READ, payload.length, -1, payload);
                        } else {
                            processBackgroundTextMessage(receivedData);
                        }
                    } else if (type == TYPE_PHOTO && payload != null) {
                        sendPacket(TYPE_ACK, new byte[0]);
                        
                        String photoMsgId = null;
                        int sepIdx = -1;
                        for (int i = 0; i < Math.min(payload.length, 120); i++) {
                            if (payload[i] == ':' && i + 2 < payload.length && payload[i+1] == ':' && payload[i+2] == ':') {
                                sepIdx = i;
                                break;
                            }
                        }
                        if (sepIdx != -1) {
                            photoMsgId = new String(payload, 0, sepIdx, StandardCharsets.UTF_8);
                        }

                        if (photoMsgId != null && !photoMsgId.isEmpty()) {
                        if (isActivityForeground) {
                            sendPacket(TYPE_READ_RECEIPT, photoMsgId.getBytes(StandardCharsets.UTF_8));
                        } else {
                            pendingReadReceiptMsgId = photoMsgId;
                            sendPacket(TYPE_ACK, new byte[0]);
                        }
                        }

                        if (activeUiHandler != null) {
                            postToUi(MESSAGE_READ_PHOTO, payload.length, -1, payload);
                        } else {
                            processBackgroundPhotoMessage(payload);
                        }
                    } else if (type == TYPE_FILE && payload != null) {
                        sendPacket(TYPE_ACK, new byte[0]);
                        String fileMetaStr = new String(payload, 0, Math.min(payload.length, 500), StandardCharsets.UTF_8);
                        String fileMsgId = extractMsgId(fileMetaStr);
                        if (fileMsgId != null && !fileMsgId.isEmpty()) {
                        if (isActivityForeground) {
                            sendPacket(TYPE_READ_RECEIPT, fileMsgId.getBytes(StandardCharsets.UTF_8));
                        } else {
                            pendingReadReceiptMsgId = fileMsgId;
                            sendPacket(TYPE_ACK, new byte[0]);
                        }
                        }

                        if (activeUiHandler != null) {
                            postToUi(MESSAGE_READ_FILE, payload.length, -1, payload);
                            String lowerData = fileMetaStr.toLowerCase(Locale.ROOT);
                            boolean isVideo = lowerData.contains(".mp4") || lowerData.contains(".mkv") || lowerData.contains(".3gp") || lowerData.contains(".webm") || lowerData.contains(":::duration:::");
                            saveActivityStateToChatList(targetUsername, isVideo ? "VIEWING_VIDEO" : "VIEWING_FILE");
                        } else {
                            processBackgroundFileMessage(payload);
                        }
                    } else if (type == TYPE_PROFILE_UPDATE && payload != null) {
                        String receivedData = new String(payload, StandardCharsets.UTF_8);
                        if (!receivedData.isEmpty()) {
                            RemoteProfileData parsedProfile = AccountManager.parseProfilePayload(receivedData, targetUsername);
                            String remoteName = parsedProfile.getName().isEmpty() ? targetUsername : parsedProfile.getName();
                            String remoteLogin = parsedProfile.getLogin();
                            AccountManager.saveRemoteProfileMetadata(
                                    getApplicationContext(),
                                    this.threadRemoteAddress,
                                    remoteLogin,
                                    remoteName,
                                    parsedProfile
                            );

                            if (remoteName != null && !remoteName.trim().isEmpty() && !remoteName.equals("1") && !Objects.equals(remoteName, targetUsername)) {
                                String oldTarget = targetUsername;
                                targetUsername = remoteName;
                                try {
                                    getIntent().putExtra("EXTRA_CHAT_NAME", remoteName);
                                } catch (Exception ignored) {}
                                
                                BluetoothSocketHolder.setActiveTargetUsername(remoteName);
                                BluetoothSocketHolder.registerConnection(this.threadRemoteAddress, remoteName, mmSocket, this);

                                if (this.threadRemoteAddress != null && !this.threadRemoteAddress.isEmpty() && !"PrimeDesktop".equalsIgnoreCase(this.threadRemoteAddress)) {
                                    AvatarManager.saveContactPreferenceSafely(getApplicationContext(), this.threadRemoteAddress, "contact_name", remoteName);
                                }
                                if (remoteLogin != null && !remoteLogin.isEmpty() && !isLocalUserKey(remoteLogin)) {
                                    AvatarManager.saveContactPreferenceSafely(getApplicationContext(), remoteLogin, "contact_name", remoteName);
                                }

                                boolean isPlaceholder = oldTarget == null ||
                                                        oldTarget.equalsIgnoreCase("Собеседник") ||
                                                        oldTarget.equalsIgnoreCase("Prime User") ||
                                                        isValidMacAddress(oldTarget) ||
                                                        oldTarget.equalsIgnoreCase(deviceAddress);
                                if (isPlaceholder && oldTarget != null && !oldTarget.equalsIgnoreCase(remoteName)) {
                                    migrateHistoryIfNeeded(oldTarget, remoteName);
                                }
                                if (deviceAddress != null && isValidMacAddress(deviceAddress)) {
                                    migrateHistoryIfNeeded(deviceAddress, remoteName);
                                }

                                updatePersistedChatUser(deviceAddress, oldTarget, remoteName, remoteLogin);

                                final String finalName = remoteName;
                                saveLastMessageToChatList(null, null, false, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                                ChatListNotifier.INSTANCE.notifyChanged();
                                sendBroadcast(new Intent("com.messenger.prime.NAME_CHANGED").setPackage(getPackageName()));

                                if (activeUiHandler != null) {
                                    activeUiHandler.post(() -> {
                                        if (tvChatName != null) tvChatName.setText(formatDisplayName(finalName));
                                        updateAvatarUi(remoteAvatarUri, finalName);
                                        List<ChatMessage> updatedHistory = ChatHistoryManager.loadMessages(ChatPersonActivity.this, finalName);
                                        if (chatAdapter != null && !updatedHistory.isEmpty()) {
                                            chatAdapter.setMessages(updatedHistory);
                                            if (chatAdapter.getItemCount() > 0) {
                                                rvMessages.scrollToPosition(chatAdapter.getItemCount() - 1);
                                            }
                                        }
                                    });
                                }
                            } else if (parsedProfile.getHasAvatarFrameField() || parsedProfile.getHasStatusField()) {
                                ChatListNotifier.INSTANCE.notifyChanged();
                                if (parsedProfile.getHasAvatarFrameField()) {
                                    sendBroadcast(new Intent(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED).setPackage(getPackageName()));
                                    if (activeUiHandler != null) {
                                        activeUiHandler.post(() -> updateAvatarUi(remoteAvatarUri, targetUsername));
                                    }
                                }
                                sendBroadcast(new Intent("com.messenger.prime.STATUS_UPDATED").setPackage(getPackageName()));
                            }
                        }
                    } else if (type == TYPE_AVATAR) {
                        try {
                            String sender = getRemoteUsername();
                            if (payload == null || payload.length == 0) {
                                AvatarManager.clearContactAvatar(getApplicationContext(), sender, sender, deviceAddress);
                                updatePersistedChatAvatar(sender, null);
                                sendBroadcast(new Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(getPackageName()));
                                if (sender != null && sender.equalsIgnoreCase(ChatPersonActivity.this.targetUsername)) {
                                    remoteAvatarUri = null;
                                    if (activeUiHandler != null) {
                                        activeUiHandler.post(() -> updateAvatarUi(null, sender));
                                    }
                                }
                            } else {
                                boolean isGif = payload.length > 3 && payload[0] == (byte)'G' && payload[1] == (byte)'I' && payload[2] == (byte)'F';
                                java.util.List<String> keys = new java.util.ArrayList<>();
                                if (deviceAddress != null && !deviceAddress.isEmpty()) keys.add(deviceAddress);
                                if (sender != null && !sender.isEmpty() && !isLocalUserKey(sender)) keys.add(sender);
                                String newAvatarUri = AvatarHistoryManager.saveReceivedContactAvatar(getApplicationContext(), keys, payload, isGif);
                                if (newAvatarUri == null) return;

                                updatePersistedChatAvatar(sender, newAvatarUri);
                                sendBroadcast(new Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(getPackageName()));

                                if (sender.equalsIgnoreCase(ChatPersonActivity.this.targetUsername)) {
                                    remoteAvatarUri = newAvatarUri;
                                    if (activeUiHandler != null) {
                                        activeUiHandler.post(() -> {
                                            updateAvatarUi(newAvatarUri, sender);
                                            saveLastMessageToChatList(null, null, false, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                                        });
                                    }
                                }
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Failed to process background TYPE_AVATAR", e);
                        }
                    } else if (type == TYPE_COVER) {
                        try {
                            String sender = getRemoteUsername();
                            SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                            SharedPreferences.Editor ed = sp.edit();
                            if (payload == null || payload.length == 0) {
                                if (deviceAddress != null && !deviceAddress.isEmpty()) {
                                    ed.remove("contact_cover_" + deviceAddress);
                                    AvatarManager.saveContactPreferenceSafely(getApplicationContext(), deviceAddress, "contact_cover", null);
                                }
                                if (sender != null && !sender.isEmpty() && !isLocalUserKey(sender)) {
                                    ed.remove("contact_cover_" + sender);
                                    AvatarManager.saveContactPreferenceSafely(getApplicationContext(), sender, "contact_cover", null);
                                }
                                ed.apply();
                                sendBroadcast(new Intent("com.messenger.prime.COVER_CHANGED").setPackage(getPackageName()));
                            } else {
                                String safeKey = (sender != null && !sender.isEmpty() && !isLocalUserKey(sender))
                                        ? sender
                                        : (deviceAddress != null ? deviceAddress : "peer");
                                File coverFile = ChatHistoryManager.saveBytesToAtomicFile(getApplicationContext(), "rec_cover_" + safeKey + ".jpg", payload);
                                if (coverFile != null) {
                                    String coverUri = Uri.fromFile(coverFile).toString();
                                    if (deviceAddress != null && !deviceAddress.isEmpty()) {
                                        ed.putString("contact_cover_" + deviceAddress, coverUri);
                                        AvatarManager.saveContactPreferenceSafely(getApplicationContext(), deviceAddress, "contact_cover", coverUri);
                                        ChatHistoryManager.saveBytesToAtomicFile(getApplicationContext(), "rec_cover_" + deviceAddress + ".jpg", payload);
                                    }
                                    if (sender != null && !sender.isEmpty() && !isLocalUserKey(sender)) {
                                        ed.putString("contact_cover_" + sender, coverUri);
                                        AvatarManager.saveContactPreferenceSafely(getApplicationContext(), sender, "contact_cover", coverUri);
                                    }
                                    ed.apply();
                                    sendBroadcast(new Intent("com.messenger.prime.COVER_CHANGED").setPackage(getPackageName()));
                                }
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Failed to process background TYPE_COVER", e);
                        }
                    } else if (type == TYPE_TYPING) {
                        String stateData = (payload != null && payload.length > 0) ? new String(payload, StandardCharsets.UTF_8) : "STATE:TYPING";
                        postToUi(MESSAGE_TYPING, -1, -1, stateData);
                        if (stateData.startsWith("STATE:")) {
                            String action = stateData.substring(6);
                            saveActivityStateToChatList(targetUsername, action);
                        } else if (stateData.contains("TYPING")) {
                            saveTypingStateToChatList(targetUsername, true);
                        }
                    } else if (type == TYPE_EDIT && payload != null) {
                        String data = new String(payload, StandardCharsets.UTF_8);
                        postToUi(MESSAGE_EDIT_RECEIVED, -1, -1, data);
                    } else if (type == TYPE_DELETE_MSG && payload != null) {
                        String delMsgId = new String(payload, StandardCharsets.UTF_8);
                        postToUi(MESSAGE_DELETE_SINGLE, -1, -1, delMsgId);
                        ChatHistoryManager.deleteSingleMessage(getApplicationContext(), targetUsername, delMsgId);
                    } else if (type == TYPE_CHAT_DELETED) {
                        isChatDeleted = true;
                        String deletedByName = targetUsername;
                        String deletedByLogin = null;
                        if (payload != null) {
                            String data = new String(payload, StandardCharsets.UTF_8);
                            if (data.startsWith("DELETE_CHAT:")) {
                                String[] parts = data.substring(12).split(";");
                                for (String p : parts) {
                                    if (p.startsWith("name=")) {
                                        deletedByName = p.substring(5);
                                    } else if (p.startsWith("login=")) {
                                        deletedByLogin = p.substring(6);
                                    }
                                }
                                if (deletedByLogin != null && !deletedByLogin.isEmpty()) {
                                    PrimeBluetoothService.cancelReconnect(getApplicationContext(), deletedByLogin);
                                    ChatHistoryManager.setPendingDeleteSync(getApplicationContext(), deletedByLogin, false);
                                    ChatHistoryManager.deleteHistoryCompletely(getApplicationContext(), deletedByLogin, deviceAddress);
                                    deleteChatFromChatList(deletedByLogin);
                                }
                            }
                            if (deletedByName != null && !deletedByName.isEmpty()) {
                                PrimeBluetoothService.cancelReconnect(getApplicationContext(), deletedByName);
                                ChatHistoryManager.setPendingDeleteSync(getApplicationContext(), deletedByName, false);
                                ChatHistoryManager.deleteHistoryCompletely(getApplicationContext(), deletedByName, deviceAddress);
                                deleteChatFromChatList(deletedByName);
                            }
                        }
                        String peerAddr = resolveTargetAddress();
                        if (peerAddr != null && !peerAddr.isEmpty()) {
                            ChatHistoryManager.setPendingDeleteSync(getApplicationContext(), peerAddr, false);
                            BluetoothConnectionManager.getInstance().blockMacAddress(peerAddr, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted by peer");
                            PrimeBluetoothService.cancelReconnect(getApplicationContext(), peerAddr);
                        }
                        if (deviceAddress != null && !deviceAddress.isEmpty()) {
                            ChatHistoryManager.setPendingDeleteSync(getApplicationContext(), deviceAddress, false);
                            BluetoothConnectionManager.getInstance().blockMacAddress(deviceAddress, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted by peer");
                            PrimeBluetoothService.cancelReconnect(getApplicationContext(), deviceAddress);
                        }
                        ChatHistoryManager.setPendingDeleteSync(getApplicationContext(), targetUsername, false);
                        PrimeBluetoothService.cancelReconnect(getApplicationContext(), targetUsername);
                        ChatHistoryManager.deleteHistoryCompletely(getApplicationContext(), targetUsername, deviceAddress);
                        deleteChatFromChatList(targetUsername);
                        DeviceBindingManager.unbindDeviceSecurely(getApplicationContext(), targetUsername, deviceAddress);
                        AvatarManager.clearContactAvatar(getApplicationContext(), targetUsername, deletedByName, deviceAddress);
                        BluetoothSocketHolder.removeConnection(deviceAddress, targetUsername);
                        try { BluetoothConnectionManager.getInstance().disconnect(peerAddr); } catch (Exception ignored) {}
                        PrimeNotification.cancelNotificationForUser(getApplicationContext(), targetUsername, deviceAddress);

                        Intent peerDelIntent = new Intent("com.messenger.prime.CHAT_DELETED").setPackage(getPackageName());
                        if (deviceAddress != null) peerDelIntent.putExtra("EXTRA_ADDRESS", deviceAddress);
                        if (targetUsername != null) peerDelIntent.putExtra("EXTRA_NAME", targetUsername);
                        if (deletedByLogin != null) peerDelIntent.putExtra("EXTRA_LOGIN", deletedByLogin);
                        if (deletedByName != null) peerDelIntent.putExtra("EXTRA_LOCAL_NAME", deletedByName);
                        peerDelIntent.putExtra("EXTRA_FROM_PEER", true);
                        sendBroadcast(peerDelIntent);

                        if (activeUiHandler != null) {
                            postToUi(MESSAGE_CHAT_DELETED, -1, -1, payload);
                        } else {
                            showBackgroundNotification(targetUsername, "Собеседник полностью удалил переписку!");
                        }
                    } else if (type == TYPE_PRESENCE && payload != null) {
                        String presenceData = new String(payload, StandardCharsets.UTF_8);
                        postToUi(MESSAGE_PRESENCE_UPDATED, -1, -1, presenceData);
                        if (presenceData.startsWith("OFFLINE:")) {
                            try {
                                long ts = Long.parseLong(presenceData.substring(8));
                                saveCustomLastSeenTimestamp(ts);
                                saveLastMessageToChatList(null, null, false, "OFFLINE");
                            } catch (Exception ignored) {}
                        } else if (presenceData.startsWith("ONLINE")) {
                            saveLastSeenTimestamp();
                            saveLastMessageToChatList(null, null, false, "ONLINE");
                        }
                    } else if (type == TYPE_REACTION && payload != null) {
                        String rxData = new String(payload, StandardCharsets.UTF_8);
                        postToUi(MESSAGE_REACTION_RECEIVED, -1, -1, rxData);
                    } else if (type == TYPE_STICKER_PACK && payload != null) {
                        final byte[] stPackPayload = payload;
                        runOnIoThread(() -> com.messenger.prime.emoji.StickerManager.INSTANCE.parseAndSaveStickerPackPayload(getApplicationContext(), stPackPayload));
                    } else if (type == TYPE_STICKER_PACK_REQ && payload != null) {
                        final String reqPackId = new String(payload, StandardCharsets.UTF_8).trim();
                        if (!reqPackId.isEmpty()) {
                            runOnIoThread(() -> {
                                byte[] packBytes = com.messenger.prime.emoji.StickerManager.INSTANCE.buildStickerPackPayload(getApplicationContext(), reqPackId);
                                if (packBytes != null && packBytes.length > 0) {
                                    sendPacket(TYPE_STICKER_PACK, packBytes);
                                }
                            });
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "disconnected", e);
                    connectionLost();
                    break;
                }
            }
            
            if (keepAliveHandler != null && keepAliveRunnable != null) {
                keepAliveHandler.removeCallbacks(keepAliveRunnable);
            }
            controlWriteExecutor.shutdownNow();
            mediaWriteExecutor.shutdownNow();
        }

        private String extractMsgId(String data) {
            return ChatPersonActivity.extractMsgId(data);
        }

        private String extractRealText(String data) {
            return ParsedMessagePayload.parse(data).realText;
        }

        private void processBackgroundTextMessage(String receivedData) {
            if (receivedData == null || receivedData.startsWith("HANDSHAKE:")) return;
            ParsedMessagePayload parsed = ParsedMessagePayload.parse(receivedData);
            if (parsed.realText.startsWith("HANDSHAKE:")) return;

            String sender = getRemoteUsername();

            long timestamp = System.currentTimeMillis();
            String time = TIME_FORMATTER.get().format(new Date(timestamp));
            ChatMessage incomingMessage = new ChatMessage(parsed.realText, time, sender, false, null, timestamp, null, parsed.msgId);
            if (parsed.replyToId != null) {
                incomingMessage.setReplyToMessageId(parsed.replyToId);
                incomingMessage.setReplyToSender(parsed.replyToSender);
                incomingMessage.setReplyToText(parsed.replyToText);
                incomingMessage.setReplyToAttachmentIndex(parsed.replyToAttachmentIndex);
            }

            boolean isCurrentChatActive = activeUiHandler != null && sender.equalsIgnoreCase(ChatPersonActivity.this.targetUsername);

            if (isCurrentChatActive && activeUiHandler != null) {
                activeUiHandler.post(() -> addMessageToUI(incomingMessage));
            } else {
                ChatHistoryManager.saveMessage(getApplicationContext(), sender, incomingMessage);
                saveLastMessageToChatListForUser(sender, parsed.realText, MessageStatus.NONE, true, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                showBackgroundNotification(sender, parsed.realText);
            }
            PluginRuntime.dispatchIncomingMessage(
                    getApplicationContext(),
                    sender,
                    deviceAddress != null && !deviceAddress.isEmpty() ? deviceAddress : sender,
                    parsed.realText,
                    parsed.msgId
            );
        }

        private void processBackgroundPhotoMessage(byte[] fullPayload) {
            try {
                if (fullPayload == null || fullPayload.length == 0) return;
                String sender = getRemoteUsername();

                String metaCheck = new String(fullPayload, 0, Math.min(fullPayload.length, 300), StandardCharsets.UTF_8);
                if (metaCheck.contains(":::MULTI:")) {
                    long photoTs = System.currentTimeMillis();
                    String photoTime = TIME_FORMATTER.get().format(new Date(photoTs));
                    ChatMessage multiMsg = parseMultiMediaPayload(ChatPersonActivity.this, fullPayload, sender, photoTs, photoTime);
                    if (multiMsg != null) {
                        boolean isCurrentChatActive = activeUiHandler != null && sender.equalsIgnoreCase(ChatPersonActivity.this.targetUsername);
                        if (isCurrentChatActive && activeUiHandler != null) {
                            activeUiHandler.post(() -> {
                                if (multiMsg.isEdited()) {
                                    applyIncomingEditedMessage(multiMsg);
                                } else {
                                    addMessageToUI(multiMsg);
                                }
                            });
                        } else if (multiMsg.isEdited()) {
                            ChatHistoryManager.updateEditedMessage(getApplicationContext(), sender, multiMsg);
                        } else {
                            ChatHistoryManager.saveMessage(getApplicationContext(), sender, multiMsg);
                            int count = multiMsg.getMediaItems() != null ? multiMsg.getMediaItems().size() : 2;
                            saveLastMessageToChatListForUser(sender, "Медиафайлы (" + count + ")", MessageStatus.NONE, true, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                            showBackgroundNotification(sender, "Медиафайлы (" + count + ")");
                        }
                        return;
                    }
                }

                String photoMsgId = null;
                String captionText = null;
                byte[] photoBytes = fullPayload;
                int sepIdx = -1;
                for (int i = 0; i < Math.min(fullPayload.length, 120); i++) {
                    if (fullPayload[i] == ':' && i + 2 < fullPayload.length && fullPayload[i+1] == ':' && fullPayload[i+2] == ':') {
                        sepIdx = i;
                        break;
                    }
                }
                if (sepIdx != -1) {
                    photoMsgId = new String(fullPayload, 0, sepIdx, StandardCharsets.UTF_8);
                    photoBytes = new byte[fullPayload.length - (sepIdx + 3)];
                    System.arraycopy(fullPayload, sepIdx + 3, photoBytes, 0, photoBytes.length);
                }

                boolean isEditedPhotoPacket = false;
                byte[] editTagBytes = "EDIT_MSG:::".getBytes(StandardCharsets.UTF_8);
                if (photoBytes.length >= editTagBytes.length) {
                    boolean isEditPrefix = true;
                    for (int i = 0; i < editTagBytes.length; i++) {
                        if (photoBytes[i] != editTagBytes[i]) {
                            isEditPrefix = false;
                            break;
                        }
                    }
                    if (isEditPrefix) {
                        isEditedPhotoPacket = true;
                        byte[] trimmedPhoto = new byte[photoBytes.length - editTagBytes.length];
                        System.arraycopy(photoBytes, editTagBytes.length, trimmedPhoto, 0, trimmedPhoto.length);
                        photoBytes = trimmedPhoto;
                    }
                }

                if (photoBytes.length > 9) {
                    byte[] magic = "|PRM|".getBytes(StandardCharsets.UTF_8);
                    boolean hasMagic = true;
                    for (int i = 0; i < 5; i++) {
                        if (photoBytes[photoBytes.length - 5 + i] != magic[i]) {
                            hasMagic = false;
                            break;
                        }
                    }
                    if (hasMagic) {
                        int capLen = ((photoBytes[photoBytes.length - 9] & 0xFF) << 24) |
                                     ((photoBytes[photoBytes.length - 8] & 0xFF) << 16) |
                                     ((photoBytes[photoBytes.length - 7] & 0xFF) << 8) |
                                     (photoBytes[photoBytes.length - 6] & 0xFF);
                        if (capLen > 0 && capLen < photoBytes.length - 9) {
                            captionText = new String(photoBytes, photoBytes.length - 9 - capLen, capLen, StandardCharsets.UTF_8);
                            byte[] cleanPhoto = new byte[photoBytes.length - 9 - capLen];
                            System.arraycopy(photoBytes, 0, cleanPhoto, 0, cleanPhoto.length);
                            photoBytes = cleanPhoto;
                        }
                    }
                }

                String savedPhotoPath = null;
                boolean isStickerCaption = captionText != null && captionText.startsWith("STICKER:");
                String ext = detectImageExtension(photoBytes);
                if (photoBytes.length > 0) {
                    String prefix = isStickerCaption ? "rec_sticker_" : "rec_photo_";
                    File photoFile = ChatHistoryManager.saveBytesToAtomicFile(ChatPersonActivity.this, prefix + (photoMsgId != null ? photoMsgId : System.currentTimeMillis()) + ext, photoBytes);
                    if (photoFile != null) {
                        savedPhotoPath = photoFile.getAbsolutePath();
                    }
                }

                Bitmap photoBitmap = ".gif".equals(ext) ? null : BitmapFactory.decodeByteArray(photoBytes, 0, photoBytes.length);
                long photoTs = System.currentTimeMillis();
                String photoTime = TIME_FORMATTER.get().format(new Date(photoTs));
                ChatMessage photoMsg = new ChatMessage(captionText, photoTime, sender, false, photoBitmap, photoTs, savedPhotoPath, photoMsgId);
                photoMsg.setEdited(isEditedPhotoPacket);
                if (isStickerCaption) {
                    photoMsg.setMessageType(ChatMessage.MessageType.STICKER);
                    String[] parts = captionText.split(":", 3);
                    if (parts.length > 1) photoMsg.setStickerPackId(parts[1]);
                    if (parts.length > 2) photoMsg.setStickerPackName(parts[2]);
                } else {
                    photoMsg.setMessageType(ChatMessage.MessageType.IMAGE);
                }
                photoMsg.refreshSmartMessageType();

                boolean isCurrentChatActive = activeUiHandler != null && sender.equalsIgnoreCase(ChatPersonActivity.this.targetUsername);
                if (isCurrentChatActive && activeUiHandler != null) {
                    activeUiHandler.post(() -> {
                        if (photoMsg.isEdited()) {
                            applyIncomingEditedMessage(photoMsg);
                        } else {
                            addMessageToUI(photoMsg);
                        }
                    });
                } else if (photoMsg.isEdited()) {
                    ChatHistoryManager.updateEditedMessage(getApplicationContext(), sender, photoMsg);
                } else {
                    ChatHistoryManager.saveMessage(getApplicationContext(), sender, photoMsg);
                    String summaryDesc = ChatMessage.getSummaryDescription(photoMsg);
                    saveLastMessageToChatListForUser(sender, summaryDesc, MessageStatus.NONE, true, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                    showBackgroundNotification(sender, summaryDesc);
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to process background photo", e);
            }
        }

        private void processBackgroundFileMessage(byte[] fullPayload) {
            if (fullPayload == null) return;
            String sender = getRemoteUsername();
            ChatMessage fileMsg = parseFileMessageBytes(fullPayload, sender);
            if (fileMsg == null) return;

            boolean isCurrentChatActive = activeUiHandler != null && sender.equalsIgnoreCase(ChatPersonActivity.this.targetUsername);
            if (isCurrentChatActive && activeUiHandler != null) {
                activeUiHandler.post(() -> {
                    if (fileMsg.isEdited()) {
                        applyIncomingEditedMessage(fileMsg);
                    } else {
                        addMessageToUI(fileMsg);
                    }
                });
            } else if (fileMsg.isEdited()) {
                ChatHistoryManager.updateEditedMessage(getApplicationContext(), sender, fileMsg);
            } else {
                ChatHistoryManager.saveMessage(getApplicationContext(), sender, fileMsg);
                String desc = ChatMessage.getSummaryDescription(fileMsg);
                saveLastMessageToChatListForUser(sender, desc, MessageStatus.NONE, true, isRemoteUserOnline ? "ONLINE" : "OFFLINE");
                showBackgroundNotification(sender, desc);
            }
        }

        public void sendPacket(byte type, byte[] payload) {
            if (mmOutStream == null) return;
            boolean isChunkedMedia = (type == TYPE_PHOTO || type == TYPE_FILE || type == TYPE_AVATAR || type == TYPE_COVER || type == TYPE_STICKER_PACK);
            boolean showProgressUi = (type == TYPE_PHOTO || type == TYPE_FILE);
            ExecutorService executor = isChunkedMedia ? mediaWriteExecutor : controlWriteExecutor;

            if (isChunkedMedia) {
                isMediaSendingCancelled = false;
            }

            String msgId = null;
            if (showProgressUi && payload != null && payload.length > 0) {
                String metaStr = new String(payload, 0, Math.min(payload.length, 300), StandardCharsets.UTF_8);
                msgId = ChatPersonActivity.extractMsgId(metaStr);
            }
            final String finalMsgId = msgId;

            executor.execute(() -> {
                synchronized (writeLock) {
                    try {
                        mmOutStream.writeByte(type);
                        int length = payload != null ? payload.length : 0;
                        mmOutStream.writeInt(length);
                        if (length > 0 && payload != null) {
                            int offset = 0;
                            int chunkSize = isChunkedMedia ? 16384 : 4096;
                            while (offset < length) {
                                if (isMediaSendingCancelled) {
                                    Log.d(TAG, "Media send cancelled by user");
                                    isMediaSendingCancelled = false;
                                    postToUi(MESSAGE_SEND_CANCELLED, -1, -1, finalMsgId);
                                    return;
                                }
                                int bytesToWrite = Math.min(chunkSize, length - offset);
                                mmOutStream.write(payload, offset, bytesToWrite);
                                offset += bytesToWrite;
                                mmOutStream.flush();

                                if (isChunkedMedia) {
                                    if (showProgressUi && length > 1024) {
                                        int progress = (int) ((offset * 100L) / length);
                                        postToUi(MESSAGE_SEND_PROGRESS, progress, -1, finalMsgId);
                                    }
                                }
                            }
                        } else {
                            mmOutStream.flush();
                        }
                        if (showProgressUi && !isMediaSendingCancelled) {
                            postToUi(MESSAGE_SEND_PROGRESS, 100, -1, finalMsgId);
                        }
                    } catch (IOException e) {
                        Log.e(TAG, "Exception during write", e);
                        if (showProgressUi) {
                            postToUi(MESSAGE_SEND_PROGRESS, -1, -1, finalMsgId);
                        }
                    }
                }
            });
        }

        public void streamFilePacket(byte type, byte[] header, java.io.File file) {
            if (mmOutStream == null) return;
            boolean isChunkedMedia = (type == TYPE_PHOTO || type == TYPE_FILE || type == TYPE_AVATAR || type == TYPE_COVER || type == TYPE_STICKER_PACK);
            boolean showProgressUi = (type == TYPE_PHOTO || type == TYPE_FILE);
            ExecutorService executor = isChunkedMedia ? mediaWriteExecutor : controlWriteExecutor;

            if (isChunkedMedia) {
                isMediaSendingCancelled = false;
            }

            String msgId = null;
            if (showProgressUi && header != null && header.length > 0) {
                String metaStr = new String(header, 0, Math.min(header.length, 300), StandardCharsets.UTF_8);
                msgId = ChatPersonActivity.extractMsgId(metaStr);
            }
            final String finalMsgId = msgId;

            executor.execute(() -> {
                synchronized (writeLock) {
                    try {
                        mmOutStream.writeByte(type);
                        long fileLength = file != null ? file.length() : 0;
                        int headerLen = header != null ? header.length : 0;
                        long totalLen = fileLength + headerLen;

                        if (totalLen > Integer.MAX_VALUE) {
                             throw new IOException("File too large");
                        }
                        mmOutStream.writeInt((int)totalLen);
                        
                        if (headerLen > 0) {
                            mmOutStream.write(header);
                        }

                        if (fileLength > 0 && file != null) {
                            try (InputStream fis = new java.io.FileInputStream(file)) {
                                int offset = 0;
                                int chunkSize = isChunkedMedia ? 16384 : 4096;
                                byte[] buf = new byte[chunkSize];
                                int read;
                                while ((read = fis.read(buf)) != -1) {
                                    if (isMediaSendingCancelled) {
                                        Log.d(TAG, "Media send cancelled by user");
                                        isMediaSendingCancelled = false;
                                        postToUi(MESSAGE_SEND_CANCELLED, -1, -1, finalMsgId);
                                        return;
                                    }
                                    mmOutStream.write(buf, 0, read);
                                    offset += read;
                                    mmOutStream.flush();

                                    if (isChunkedMedia) {
                                        if (showProgressUi && fileLength > 1024) {
                                            int progress = (int) ((offset * 100L) / fileLength);
                                            postToUi(MESSAGE_SEND_PROGRESS, progress, -1, finalMsgId);
                                        }
                                    }
                                }
                            }
                        } else {
                            mmOutStream.flush();
                        }
                        if (showProgressUi && !isMediaSendingCancelled) {
                            postToUi(MESSAGE_SEND_PROGRESS, 100, -1, finalMsgId);
                        }
                    } catch (IOException e) {
                        Log.e(TAG, "Exception during stream write", e);
                        if (showProgressUi) {
                            postToUi(MESSAGE_SEND_PROGRESS, -1, -1, finalMsgId);
                        }
                    }
                }
            });
        }

        public void cancel() {
            try {
                if (keepAliveHandler != null && keepAliveRunnable != null) {
                    keepAliveHandler.removeCallbacks(keepAliveRunnable);
                }
                controlWriteExecutor.shutdownNow();
                mediaWriteExecutor.shutdownNow();
                mmSocket.close();
            } catch (IOException e) {
                Log.e(TAG, "close() of connect socket failed", e);
            }
        }
    }

    private byte[] getBytesFromPending(PendingAttachmentItem pending) {
        if (pending == null) return new byte[0];
        try {
            // 1. For non-video images: try compressing to JPEG bitmap
            if (!pending.isVideo && !pending.isFile) {
                Bitmap bmp = null;
                Uri targetUri = pending.uri;
                String cleanP = pending.path != null ? (pending.path.startsWith("file://") ? pending.path.substring(7) : pending.path) : null;

                if (cleanP != null && !cleanP.startsWith("content://") && new File(cleanP).exists()) {
                    bmp = decodeSampledBitmapFromPath(cleanP, 1280, 1280);
                }
                if (bmp == null && targetUri != null) {
                    bmp = decodeSampledBitmapFromUri(targetUri, 1280, 1280);
                }
                if (bmp == null && cleanP != null && cleanP.startsWith("content://")) {
                    try {
                        bmp = decodeSampledBitmapFromUri(Uri.parse(cleanP), 1280, 1280);
                    } catch (Exception ignored) {}
                }

                if (bmp != null) {
                    Bitmap scaled = scaleBitmapDown(bmp, 1280);
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    scaled.compress(Bitmap.CompressFormat.JPEG, 80, baos);
                    byte[] compressed = baos.toByteArray();
                    if (!bmp.isRecycled() && bmp != scaled) bmp.recycle();
                    if (scaled != null && !scaled.isRecycled()) scaled.recycle();
                    return compressed;
                }
            }

            // 2. For videos, files, or fallback: read raw bytes from InputStream (content:// or File)
            try (InputStream stream = openPendingInputStream(pending)) {
                if (stream != null) {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int len;
                    long totalRead = 0;
                    while ((len = stream.read(buf)) != -1 && totalRead < 200 * 1024 * 1024L) {
                        baos.write(buf, 0, len);
                        totalRead += len;
                    }
                    return baos.toByteArray();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to read pending file bytes", e);
        }
        return new byte[0];
    }

    private InputStream openPendingInputStream(PendingAttachmentItem pending) {
        if (pending == null) return null;
        if (pending.uri != null) {
            try {
                InputStream is = getContentResolver().openInputStream(pending.uri);
                if (is != null) return is;
            } catch (Exception ignored) {}
        }
        if (pending.path != null && !pending.path.isEmpty()) {
            if (pending.path.startsWith("content://")) {
                try {
                    return getContentResolver().openInputStream(Uri.parse(pending.path));
                } catch (Exception ignored) {}
            } else {
                String cleanP = pending.path.startsWith("file://") ? pending.path.substring(7) : pending.path;
                File f = new File(cleanP);
                if (f.exists() && f.isFile()) {
                    try {
                        return new FileInputStream(f);
                    } catch (Exception ignored) {}
                }
            }
        }
        return null;
    }

    private String extractHeaderTag(String header, String tag) {
        int idx = header.indexOf(tag);
        if (idx == -1) return null;
        int start = idx + tag.length();
        int end = header.indexOf(":::", start);
        if (end == -1) end = header.length();
        return header.substring(start, end).trim();
    }

    public static ChatMessage parseMultiMediaPayload(Context context, byte[] fullPayload, String sender, long photoTs, String photoTime) {
        if (context == null || fullPayload == null || fullPayload.length == 0) return null;
        int headerEndIdx = -1;
        String headerEndTag = ":::HEADER_END:::";
        byte[] tagBytes = headerEndTag.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i <= fullPayload.length - tagBytes.length; i++) {
            boolean match = true;
            for (int j = 0; j < tagBytes.length; j++) {
                if (fullPayload[i + j] != tagBytes[j]) { match = false; break; }
            }
            if (match) { headerEndIdx = i; break; }
        }
        if (headerEndIdx == -1) return null;

        String headerStr = new String(fullPayload, 0, headerEndIdx, StandardCharsets.UTF_8);
        int bodyStart = headerEndIdx + tagBytes.length;

        String photoMsgId = extractMsgId(headerStr);
        String sizesPart = "";
        int sizesIdx = headerStr.indexOf(":::SIZES:");
        if (sizesIdx != -1) {
            sizesPart = headerStr.substring(sizesIdx + 9);
            int endSizes = sizesPart.indexOf(":::");
            if (endSizes != -1) sizesPart = sizesPart.substring(0, endSizes);
        }

        String captionText = "";
        int multiIdx = headerStr.indexOf(":::MULTI:");
        if (multiIdx != -1) {
            int capStart = headerStr.indexOf(":::", multiIdx + 9);
            if (capStart != -1) {
                capStart += 3;
                int capEnd = sizesIdx != -1 && sizesIdx >= capStart ? sizesIdx : headerStr.indexOf(":::", capStart);
                if (capEnd == -1) capEnd = headerStr.length();
                if (capEnd > capStart) {
                    captionText = headerStr.substring(capStart, capEnd);
                }
            }
        }

        String layoutStyle = MultiMediaLayoutHelper.extractTagValue(headerStr, ":::LAYOUT:::");
        boolean isEditedMulti = "1".equals(MultiMediaLayoutHelper.extractTagValue(headerStr, ":::EDIT_MSG:::"))
                || headerStr.contains(":::EDIT_MSG:::");
        MultiMediaLayoutHelper.ReplyWireParts replyParts = MultiMediaLayoutHelper.parseReplyFromHeader(headerStr);

        String[] itemMetas = sizesPart.split(",");
        List<ChatMessage.MediaItem> recMediaItems = new ArrayList<>();
        int currentOffset = bodyStart;

        for (int idx = 0; idx < itemMetas.length; idx++) {
            try {
                String metaStr = itemMetas[idx].trim();
                if (metaStr.isEmpty()) continue;
                String[] parts = metaStr.split("\\|");
                boolean isVideo = parts.length >= 1 && "1".equals(parts[0]);
                int pSize = parts.length >= 2 ? Integer.parseInt(parts[1]) : Integer.parseInt(parts[0]);
                String durStr = parts.length >= 3 ? parts[2] : "00:00";
                String ext = parts.length >= 4 ? parts[3] : (isVideo ? "mp4" : "jpg");

                if (pSize >= 0 && currentOffset + pSize <= fullPayload.length) {
                    byte[] itemBytes = new byte[pSize];
                    System.arraycopy(fullPayload, currentOffset, itemBytes, 0, pSize);
                    currentOffset += pSize;

                    File mediaFile = ChatHistoryManager.saveBytesToAtomicFile(
                            context,
                            "rec_media_" + (photoMsgId != null ? photoMsgId : photoTs) + "_" + idx + "." + ext,
                            itemBytes
                    );
                    if (mediaFile != null) {
                        recMediaItems.add(new ChatMessage.MediaItem(mediaFile.getAbsolutePath(), isVideo, durStr));
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to parse multi-media item " + idx, e);
            }
        }

        if (recMediaItems.isEmpty()) return null;

        ChatMessage multiMsg = new ChatMessage(captionText, photoTime, sender, false, null, photoTs, null, photoMsgId);
        multiMsg.setMediaItems(recMediaItems);
        multiMsg.setMultiMediaStyle(MultiMediaLayoutHelper.resolveMultiLayoutStyle(layoutStyle, recMediaItems.size()));
        multiMsg.setEdited(isEditedMulti);
        if (replyParts.replyToId != null) {
            multiMsg.setReplyToMessageId(replyParts.replyToId);
            multiMsg.setReplyToSender(replyParts.replyToSender);
            multiMsg.setReplyToText(replyParts.replyToText);
            multiMsg.setReplyToAttachmentIndex(replyParts.replyToAttachmentIndex);
        }
        multiMsg.refreshSmartMessageType();
        return multiMsg;
    }

    private ChatMessage parseFileMessageBytes(byte[] fullPayload, String sender) {
        if (fullPayload == null || fullPayload.length == 0) return null;

        int headerEndIdx = -1;
        String headerEndTag = ":::HEADER_END:::";
        byte[] tagBytes = headerEndTag.getBytes(StandardCharsets.UTF_8);

        for (int i = 0; i <= fullPayload.length - tagBytes.length; i++) {
            boolean match = true;
            for (int j = 0; j < tagBytes.length; j++) {
                if (fullPayload[i + j] != tagBytes[j]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                headerEndIdx = i;
                break;
            }
        }

        String headerStr = "";
        byte[] fileDataBytes = new byte[0];

        if (headerEndIdx != -1) {
            headerStr = new String(fullPayload, 0, headerEndIdx, StandardCharsets.UTF_8);
            int bodyStart = headerEndIdx + tagBytes.length;
            int bodyLen = fullPayload.length - bodyStart;
            if (bodyLen > 0) {
                fileDataBytes = new byte[bodyLen];
                System.arraycopy(fullPayload, bodyStart, fileDataBytes, 0, bodyLen);
            }
        } else {
            headerStr = new String(fullPayload, StandardCharsets.UTF_8);
        }

        String msgId = null;
        String fileName = "Файл";
        long fileSize = 0L;
        String text = "";
        String videoDuration = null;
        MultiMediaLayoutHelper.ReplyWireParts replyParts = MultiMediaLayoutHelper.parseReplyFromHeader(headerStr);
        String replyToId = replyParts.replyToId;
        String replyToSender = replyParts.replyToSender;
        String replyToText = replyParts.replyToText;
        int replyToAttachmentIndex = replyParts.replyToAttachmentIndex;

        videoDuration = extractHeaderTag(headerStr, ":::DURATION:::");
        String isVideoStr = extractHeaderTag(headerStr, ":::IS_VIDEO:::");
        boolean isVideoFlag = "1".equals(isVideoStr);
        boolean isEditedFile = "1".equals(extractHeaderTag(headerStr, ":::EDIT_MSG:::"));

        String[] parts = headerStr.split(":::");
        if (parts.length >= 1) msgId = parts[0];
        if (parts.length >= 2) fileName = parts[1];
        if (parts.length >= 3) {
            try { fileSize = Long.parseLong(parts[2]); } catch (Exception ignored) {}
        }
        if (parts.length >= 4) text = parts[3];

        long timestamp = System.currentTimeMillis();
        String time = TIME_FORMATTER.get().format(new Date(timestamp));

        String localSavedPath = null;
        if (fileDataBytes.length > 0) {
            File localFile = ChatHistoryManager.saveBytesToAtomicFile(this, "rec_file_" + (msgId != null ? msgId : timestamp) + "_" + fileName, fileDataBytes);
            if (localFile != null) {
                localSavedPath = localFile.getAbsolutePath();
            }
        }

        ChatMessage msg = new ChatMessage(text, time, sender, false, null, timestamp, localSavedPath, msgId);
        msg.setEdited(isEditedFile);

        String msgTypeStr = extractHeaderTag(headerStr, ":::MSG_TYPE:::");
        ChatMessage.MessageType parsedType = null;
        if (msgTypeStr != null) {
            try {
                parsedType = ChatMessage.MessageType.valueOf(msgTypeStr);
            } catch (Exception ignored) {}
        }

        if (parsedType == null) {
            parsedType = ChatMessage.detectSmartMessageType(
                    localSavedPath,
                    fileName,
                    isVideoFlag ? "video/*" : null,
                    text,
                    null,
                    isVideoFlag ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.FILE
            );
        }

        if (text != null && text.startsWith("STICKER:")) {
            parsedType = ChatMessage.MessageType.STICKER;
            String[] stParts = text.split(":", 3);
            if (stParts.length > 1 && !stParts[1].trim().isEmpty()) msg.setStickerPackId(stParts[1].trim());
            if (stParts.length > 2 && !stParts[2].trim().isEmpty()) msg.setStickerPackName(stParts[2].trim());
        }

        msg.setMessageType(parsedType);

        String ampsStr = extractHeaderTag(headerStr, ":::AMPS:::");
        if (ampsStr != null && !ampsStr.isEmpty()) {
            String[] ampParts = ampsStr.split(",");
            java.util.List<Integer> parsedAmps = new java.util.ArrayList<>();
            for (String p : ampParts) {
                try {
                    parsedAmps.add(Integer.parseInt(p.trim()));
                } catch (Exception ignored) {}
            }
            msg.setWaveformChunks(parsedAmps);
        }
        if (parsedType == ChatMessage.MessageType.VIDEO || (parsedType == ChatMessage.MessageType.STICKER && isVideoFlag)) {
            msg.setVideoDuration(videoDuration != null ? videoDuration : "00:00");
            if (localSavedPath != null) {
                Bitmap thumb = getVideoThumbnail(localSavedPath);
                if (thumb != null) msg.setImageBitmap(thumb);
            }
        } else if (parsedType == ChatMessage.MessageType.MUSIC) {
            msg.setAudioDuration(videoDuration != null ? videoDuration : "00:00");
            if (fileName.contains(" - ")) {
                String[] mParts = fileName.split(" - ", 2);
                msg.setArtistName(mParts[0].trim());
                msg.setTrackTitle(mParts[1].trim());
            } else {
                msg.setTrackTitle(fileName);
            }
        }

        msg.setFileName(fileName);
        msg.setFileSize(fileSize > 0 ? fileSize : fileDataBytes.length);

        if (replyToId != null) {
            msg.setReplyToMessageId(replyToId);
            msg.setReplyToSender(replyToSender);
            msg.setReplyToText(replyToText);
            msg.setReplyToAttachmentIndex(replyToAttachmentIndex);
        }
        msg.refreshSmartMessageType();

        return msg;
    }

    private void sendVideoOrFile(PendingAttachmentItem pending, String text) {
        if (pending == null) return;
        final boolean isNotes = isNotesChat();

        boolean isVideoNoteOrVoice = (pending.messageType == ChatMessage.MessageType.VOICE) || (text != null && text.startsWith("VIDEO_NOTE:"));
        if (!isNotes && isVideoNoteOrVoice && isRecipientVersionBelow64()) {
            sendUpdateTextToRecipient();
            return;
        }

        runOnUiThread(() -> {
            senderTypingHandler.removeCallbacks(stopSenderTypingRunnable);
            sendActivityState("IDLE");
            if (!isNotes) {
                showSendingProgressUi(0);
            }
        });

        runOnIoThread(() -> {
            try {
                long timestamp = System.currentTimeMillis();
                String time = TIME_FORMATTER.get().format(new Date(timestamp));
                String messageId = sanitizeMsgIdPrefix(localUsername) + "_" + timestamp + "_" + UUID.randomUUID().toString();

                String mimeType = null;
                try {
                    if (pending.uri != null) {
                        mimeType = getContentResolver().getType(pending.uri);
                    }
                } catch (Exception ignored) {}

                ChatMessage.MessageType type;
                if (pending.messageType != null) {
                    type = pending.messageType;
                } else {
                    boolean isAudio = isAudioMimeOrPath(pending.uri, pending.path);
                    boolean isVideo = pending.isVideo || (!isAudio && ((mimeType != null && mimeType.startsWith("video/")) || isVideoMimeOrPath(pending.uri, pending.path)));
                    type = isAudio ? ChatMessage.MessageType.MUSIC : (isVideo ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.FILE);
                }

                boolean isStickerMsg = (type == ChatMessage.MessageType.STICKER) || (text != null && text.startsWith("STICKER:"));
                if (isStickerMsg) {
                    type = ChatMessage.MessageType.STICKER;
                }
                boolean isVideo = (type == ChatMessage.MessageType.VIDEO) || (isStickerMsg && (pending.isVideo || isVideoMimeOrPath(pending.uri, pending.path)));
                boolean isMusic = (type == ChatMessage.MessageType.MUSIC);
                boolean isVidNote = (text != null && text.startsWith("VIDEO_NOTE:"));

                String fileName = pending.name != null ? pending.name : (isMusic ? "audio.mp3" : (isVideo ? (isVidNote ? "video_note.mp4" : "video.mp4") : "file.bin"));
                if (isVideo && !fileName.toLowerCase(Locale.US).matches(".*\\.(mp4|mkv|3gp|webm|mov|avi)$")) {
                    fileName = fileName + ".mp4";
                }
                long fileSize = pending.size;
                String durStr = pending.durationStr != null ? pending.durationStr : "00:00";

                String localSavedPath = pending.path;
                if ((isNotes || isVideo || isMusic || type == ChatMessage.MessageType.FILE || type == ChatMessage.MessageType.STICKER) && pending.uri != null) {
                    if (localSavedPath == null || localSavedPath.startsWith("content://") || !new File(localSavedPath).exists()) {
                        try {
                            String prefix = isMusic ? "sent_music_" : (type == ChatMessage.MessageType.STICKER ? "sent_sticker_" : (isVideo ? "sent_video_" : "sent_file_"));
                            String safeFileName = fileName.replaceAll("[\\\\/:*?\"<>|]", "_");
                            File mediaFile = new File(getFilesDir(), prefix + timestamp + "_" + safeFileName);
                            try (InputStream is = getContentResolver().openInputStream(pending.uri)) {
                                if (is != null) {
                                    try (FileOutputStream fos = new FileOutputStream(mediaFile)) {
                                        byte[] buf = new byte[8192];
                                        int len;
                                        while ((len = is.read(buf)) > 0) {
                                            fos.write(buf, 0, len);
                                        }
                                        fos.flush();
                                    }
                                    localSavedPath = mediaFile.getAbsolutePath();
                                }
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Failed to save sent media/file locally", e);
                        }
                    }
                }
                
                long fileSizeBytes = fileSize > 0 ? fileSize : 0;
                if (localSavedPath != null && new File(localSavedPath).exists()) {
                     fileSizeBytes = new File(localSavedPath).length();
                }

                ChatMessage msg = new ChatMessage(text, time, localUsername, true, pending.thumbnail, timestamp, localSavedPath, messageId);
                msg.setMessageType(type);
                if (isStickerMsg && text != null && text.startsWith("STICKER:")) {
                    String[] stParts = text.split(":", 3);
                    if (stParts.length > 1 && !stParts[1].trim().isEmpty()) msg.setStickerPackId(stParts[1].trim());
                    if (stParts.length > 2 && !stParts[2].trim().isEmpty()) msg.setStickerPackName(stParts[2].trim());
                }
                msg.setFileName(fileName);
                msg.setFileSize(fileSizeBytes);
                if (isVideo) msg.setVideoDuration(durStr);
                if (isMusic || type == ChatMessage.MessageType.VOICE) {
                    msg.setAudioDuration(durStr);
                    if (fileName.contains(" - ")) {
                        String[] mParts = fileName.split(" - ", 2);
                        msg.setArtistName(mParts[0].trim());
                        msg.setTrackTitle(mParts[1].trim());
                    } else {
                        msg.setTrackTitle(fileName);
                    }
                }
                msg.setMessageStatus(isNotes ? MessageStatus.NONE : MessageStatus.SENDING);
                msg.setSendingProgress(isNotes ? 100 : 0);

                boolean hasReply = (replyingToMessage != null);
                if (hasReply) {
                    msg.setReplyToMessageId(replyingToMessage.getMessageId());
                    msg.setReplyToSender(replyingToMessage.getSenderLogin());
                    String qText = replyingToText != null && !replyingToText.isEmpty() ? replyingToText : replyingToMessage.getText();
                    if (replyingToMessage.isVideoNote() || (qText != null && (qText.startsWith("VIDEO_NOTE:") || qText.startsWith("vn_")))) {
                        qText = "Видеосообщение";
                    }
                    msg.setReplyToText(qText != null && !qText.isEmpty() ? qText : (isMusic ? "Аудиозапись" : (isVideo ? "Видео" : "Файл")));
                    msg.setReplyToAttachmentIndex(replyingToAttachmentIndex);
                }

                if (type == ChatMessage.MessageType.VOICE && pending.waveformChunks != null) {
                    msg.setWaveformChunks(pending.waveformChunks);
                }

                if (isNotes) {
                    runOnUiThread(() -> {
                        if (hasReply) cancelReplyMode();
                        addMessageToUI(msg);
                        clearPendingAttachment();
                    });
                    return;
                }

                String header = messageId + ":::" + fileName + ":::" + msg.getFileSize() + ":::" + (text != null ? text : "") + ":::DURATION:::" + durStr + ":::IS_VIDEO:::" + (isVideo ? "1" : "0") + ":::MSG_TYPE:::" + type.name();
                if (msg.getWaveformChunks() != null && !msg.getWaveformChunks().isEmpty()) {
                    StringBuilder sbAmps = new StringBuilder();
                    for (int i = 0; i < msg.getWaveformChunks().size(); i++) {
                        if (i > 0) sbAmps.append(",");
                        sbAmps.append(msg.getWaveformChunks().get(i));
                    }
                    header += ":::AMPS:::" + sbAmps.toString();
                }
                if (msg.isReply()) {
                    header += MultiMediaLayoutHelper.buildReplyWireSuffix(
                            msg.getReplyToMessageId(),
                            msg.getReplyToSender(),
                            msg.getReplyToText(),
                            ChatProtocolCompat.sanitizeReplyAttachmentIndex(msg.getReplyToAttachmentIndex(), supportsAttachmentReply())
                    );
                }
                header += ":::HEADER_END:::";

                byte[] headerBytes = header.getBytes(StandardCharsets.UTF_8);

                java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
                final ChatMessage.MessageType finalMsgType = type;
                runOnUiThread(() -> {
                    if (hasReply) cancelReplyMode();
                    currentSendingTitle = finalMsgType == ChatMessage.MessageType.STICKER ? "Отправка стикера" : (isVideo ? "Отправка видео" : "Отправка файла");
                    showSendingProgressUi(0);
                    addMessageToUI(msg);
                    String summaryStr = ChatMessage.getSummaryDescription(msg);
                    saveLastMessageToChatList(summaryStr, MessageStatus.SENDING, false, "ONLINE");
                    String pendingState = isVideo ? "SENDING_MEDIA" : "SENDING_FILE";
                    saveActivityStateToChatList(targetUsername, pendingState);
                    sendActivityState(pendingState);
                    clearPendingAttachment();
                    latch.countDown();
                });

                try {
                    latch.await(2, java.util.concurrent.TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {}

                currentSendingMessageId = messageId;
                activeSendingMessageId = messageId;
                activeSendingTargetUsername = targetUsername;

                if (isConnectionActive()) {
                    if (localSavedPath != null && new File(localSavedPath).exists()) {
                         String targetAddr = resolveTargetAddress();
                         boolean sentViaSocketHolder = BluetoothSocketHolder.streamFilePacket(targetAddr, targetUsername, TYPE_FILE, headerBytes, new File(localSavedPath));
                         if (!sentViaSocketHolder) {
                             BluetoothConnectionManager.getInstance().streamFilePacket(targetUsername, TYPE_FILE, headerBytes, new File(localSavedPath));
                         }
                    } else {
                         // Fallback if not saved locally
                         byte[] fileBytes = getBytesFromPending(pending);
                         byte[] fullPayload = new byte[headerBytes.length + fileBytes.length];
                         System.arraycopy(headerBytes, 0, fullPayload, 0, headerBytes.length);
                         if (fileBytes.length > 0) {
                             System.arraycopy(fileBytes, 0, fullPayload, headerBytes.length, fileBytes.length);
                         }
                         sendPacket(TYPE_FILE, fullPayload);
                    }
                } else {
                    if (localSavedPath != null && new File(localSavedPath).exists()) {
                         // We can't queue stream easily in pendingMessageQueue, so we fallback to full bytes
                         byte[] fileBytes = getBytesFromPending(pending);
                         byte[] fullPayload = new byte[headerBytes.length + fileBytes.length];
                         System.arraycopy(headerBytes, 0, fullPayload, 0, headerBytes.length);
                         if (fileBytes.length > 0) {
                             System.arraycopy(fileBytes, 0, fullPayload, headerBytes.length, fileBytes.length);
                         }
                         pendingMessageQueue.add(new PendingMessage(TYPE_FILE, fullPayload));
                    } else {
                         byte[] fileBytes = getBytesFromPending(pending);
                         byte[] fullPayload = new byte[headerBytes.length + fileBytes.length];
                         System.arraycopy(headerBytes, 0, fullPayload, 0, headerBytes.length);
                         if (fileBytes.length > 0) {
                             System.arraycopy(fileBytes, 0, fullPayload, headerBytes.length, fileBytes.length);
                         }
                         pendingMessageQueue.add(new PendingMessage(TYPE_FILE, fullPayload));
                    }
                    runOnUiThread(this::startPrimeConnection);
                }
            } catch (Throwable e) {
                Log.e(TAG, "Error in sendVideoOrFile", e);
                runOnUiThread(() -> {
                    hideSendingProgressUi();
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Ошибка отправки файла", null);
                });
            }
        });
    }

    // =========================================================================
    // Attachment Panel & Media/File System
    // =========================================================================

    private static class PendingAttachmentItem {
        Uri uri;
        String path;
        Uri originalUri;
        String originalPath;
        String name;
        long size;
        boolean isVideo;
        boolean isFile;
        ChatMessage.MessageType messageType;
        Bitmap thumbnail;
        String durationStr;
        java.util.List<Integer> waveformChunks;

        PendingAttachmentItem(Uri uri, String path, String name, long size, boolean isVideo, boolean isFile, ChatMessage.MessageType messageType, Bitmap thumbnail, String durationStr) {
            this.uri = uri;
            this.path = path;
            this.originalUri = uri;
            this.originalPath = path;
            this.name = name;
            this.size = size;
            this.messageType = messageType != null ? messageType : (isVideo ? ChatMessage.MessageType.VIDEO : (isFile ? ChatMessage.MessageType.FILE : ChatMessage.MessageType.IMAGE));
            this.isVideo = (this.messageType == ChatMessage.MessageType.VIDEO);
            this.isFile = (this.messageType == ChatMessage.MessageType.FILE || this.messageType == ChatMessage.MessageType.MUSIC || this.messageType == ChatMessage.MessageType.VOICE);
            this.thumbnail = thumbnail;
            this.durationStr = durationStr;
        }

        String getFormatLabel() {
            if (messageType == ChatMessage.MessageType.MUSIC) return "MP3";
            if (messageType == ChatMessage.MessageType.VOICE) return "VOICE";
            if (messageType == ChatMessage.MessageType.VIDEO) return "MP4";
            if (messageType == ChatMessage.MessageType.IMAGE) return "IMG";
            if (name != null && name.contains(".")) {
                String ext = name.substring(name.lastIndexOf(".") + 1).toUpperCase(Locale.ROOT);
                if (ext.length() <= 5) return ext;
            }
            return "FILE";
        }
    }

    private static class PendingAttachment {
        List<PendingAttachmentItem> items = new ArrayList<>();
        String multiMediaStyle = null;

        String getEffectiveMediaStyle() {
            int count = items != null ? items.size() : 0;
            return MultiMediaLayoutHelper.resolveMultiLayoutStyle(multiMediaStyle, count);
        }

        long getTotalSize() {
            long sum = 0;
            for (PendingAttachmentItem item : items) sum += item.size;
            return sum;
        }
    }

    private class PendingCardsAdapter extends RecyclerView.Adapter<PendingCardsAdapter.ViewHolder> {
        private List<PendingAttachmentItem> items = new ArrayList<>();

        PendingCardsAdapter() {
            setHasStableIds(true);
        }

        @Override
        public long getItemId(int position) {
            if (position < 0 || position >= items.size()) return RecyclerView.NO_ID;
            PendingAttachmentItem item = items.get(position);
            String key = item.uri != null ? item.uri.toString() : (item.path != null ? item.path : String.valueOf(position));
            long h = 0xcbf29ce484222325L;
            for (int i = 0; i < key.length(); i++) {
                h ^= key.charAt(i);
                h *= 0x100000001b3L;
            }
            return h == RecyclerView.NO_ID ? 1L : h;
        }

        void setItems(List<PendingAttachmentItem> newItems) {
            this.items = new ArrayList<>(newItems != null ? newItems : new ArrayList<>());
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_pending_card, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            PendingAttachmentItem item = items.get(position);
            holder.tvFormat.setText(item.getFormatLabel());
            holder.tvSize.setText(ChatAdapter.formatFileSize(item.size));

            Context ctx = holder.itemView.getContext();
            int iconPaddingPx = (int) (4f * ctx.getResources().getDisplayMetrics().density);
            if (item.messageType == ChatMessage.MessageType.MUSIC) {
                holder.ivVideoBadge.setVisibility(View.GONE);
                holder.ivThumbnail.setTag(R.id.tag_media_path_key, null);
                holder.ivThumbnail.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                holder.ivThumbnail.setPadding(iconPaddingPx, iconPaddingPx, iconPaddingPx, iconPaddingPx);
                holder.ivThumbnail.setImageTintList(ColorStateList.valueOf(ColorAccentManager.getCurrentAccentColor(ctx)));
                holder.ivThumbnail.setImageResource(R.drawable.ic_music);
            } else if (item.messageType == ChatMessage.MessageType.VIDEO) {
                holder.ivVideoBadge.setVisibility(View.VISIBLE);
                holder.ivThumbnail.setPadding(0, 0, 0, 0);
                holder.ivThumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
                if (item.thumbnail != null && !item.thumbnail.isRecycled()) {
                    holder.ivThumbnail.setTag(R.id.tag_media_path_key, null);
                    holder.ivThumbnail.setImageTintList(null);
                    holder.ivThumbnail.clearColorFilter();
                    holder.ivThumbnail.setImageBitmap(item.thumbnail);
                } else {
                    Object loadTarget = item.uri != null ? item.uri : (item.path != null && !item.path.isEmpty() ? item.path : null);
                    if (loadTarget != null) {
                        String key = loadTarget.toString();
                        Object prevKey = holder.ivThumbnail.getTag(R.id.tag_media_path_key);
                        if (!Objects.equals(prevKey, key) || holder.ivThumbnail.getDrawable() == null) {
                            holder.ivThumbnail.setTag(R.id.tag_media_path_key, key);
                            holder.ivThumbnail.setImageTintList(null);
                            holder.ivThumbnail.clearColorFilter();
                            Glide.with(ctx)
                                    .load(loadTarget)
                                    .centerCrop()
                                    .dontAnimate()
                                    .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                                    .placeholder(Objects.equals(prevKey, key) ? holder.ivThumbnail.getDrawable() : null)
                                    .error(R.drawable.ic_video)
                                    .into(holder.ivThumbnail);
                        }
                    } else {
                        holder.ivThumbnail.setTag(R.id.tag_media_path_key, null);
                        holder.ivThumbnail.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                        holder.ivThumbnail.setPadding(iconPaddingPx, iconPaddingPx, iconPaddingPx, iconPaddingPx);
                        holder.ivThumbnail.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.prime_text_secondary)));
                        holder.ivThumbnail.setImageResource(R.drawable.ic_video);
                    }
                }
            } else if (item.messageType == ChatMessage.MessageType.FILE) {
                holder.ivVideoBadge.setVisibility(View.GONE);
                holder.ivThumbnail.setTag(R.id.tag_media_path_key, null);
                holder.ivThumbnail.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                holder.ivThumbnail.setPadding(iconPaddingPx, iconPaddingPx, iconPaddingPx, iconPaddingPx);
                holder.ivThumbnail.setImageTintList(ColorStateList.valueOf(ColorAccentManager.getCurrentAccentColor(ctx)));
                holder.ivThumbnail.setImageResource(R.drawable.ic_file);
            } else { // Photo
                holder.ivVideoBadge.setVisibility(View.GONE);
                holder.ivThumbnail.setPadding(0, 0, 0, 0);
                holder.ivThumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
                if (item.thumbnail != null && !item.thumbnail.isRecycled()) {
                    holder.ivThumbnail.setTag(R.id.tag_media_path_key, null);
                    holder.ivThumbnail.setImageTintList(null);
                    holder.ivThumbnail.clearColorFilter();
                    holder.ivThumbnail.setImageBitmap(item.thumbnail);
                } else {
                    Object loadTarget = item.uri != null ? item.uri : (item.path != null && !item.path.isEmpty() ? item.path : null);
                    if (loadTarget != null) {
                        String key = loadTarget.toString();
                        Object prevKey = holder.ivThumbnail.getTag(R.id.tag_media_path_key);
                        if (!Objects.equals(prevKey, key) || holder.ivThumbnail.getDrawable() == null) {
                            holder.ivThumbnail.setTag(R.id.tag_media_path_key, key);
                            holder.ivThumbnail.setImageTintList(null);
                            holder.ivThumbnail.clearColorFilter();
                            Glide.with(ctx)
                                    .load(loadTarget)
                                    .centerCrop()
                                    .dontAnimate()
                                    .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                                    .placeholder(Objects.equals(prevKey, key) ? holder.ivThumbnail.getDrawable() : null)
                                    .error(R.drawable.ic_photo)
                                    .into(holder.ivThumbnail);
                        }
                    } else {
                        holder.ivThumbnail.setTag(R.id.tag_media_path_key, null);
                        holder.ivThumbnail.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                        holder.ivThumbnail.setPadding(iconPaddingPx, iconPaddingPx, iconPaddingPx, iconPaddingPx);
                        holder.ivThumbnail.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.prime_text_secondary)));
                        holder.ivThumbnail.setImageResource(R.drawable.ic_photo);
                    }
                }
            }

            boolean isEditableMedia = item.messageType == ChatMessage.MessageType.IMAGE
                    || item.messageType == ChatMessage.MessageType.VIDEO;
            if (holder.flEditBadge != null) {
                holder.flEditBadge.setVisibility(isEditableMedia ? View.VISIBLE : View.GONE);
            }

            holder.itemView.setOnClickListener(v -> {
                int pos = holder.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && pos < items.size()) {
                    PendingAttachmentItem clickedItem = items.get(pos);
                    if (clickedItem.messageType == ChatMessage.MessageType.IMAGE
                            || clickedItem.messageType == ChatMessage.MessageType.VIDEO) {
                        String uriStr = clickedItem.uri != null ? clickedItem.uri.toString() : clickedItem.path;
                        openPhotoEditorForUri(uriStr, -1, pos, holder.ivThumbnail, null, -1, null, false);
                    }
                }
            });

            holder.btnRemove.setOnClickListener(v -> {
                int pos = holder.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && pos < items.size()) {
                    PendingAttachmentItem removedItem = items.remove(pos);
                    if (currentPendingAttachment != null && currentPendingAttachment.items != null) {
                        currentPendingAttachment.items.remove(removedItem);
                    }
                    if (galleryAdapter != null) {
                        galleryAdapter.removeItemByUri(removedItem.uri, removedItem.path);
                        if (removedItem.originalUri != null || removedItem.originalPath != null) {
                            galleryAdapter.removeItemByUri(removedItem.originalUri, removedItem.originalPath);
                        }
                    }
                    if (filesAdapter != null) {
                        filesAdapter.removeItemByUri(removedItem.uri, removedItem.path);
                    }
                    if (items.isEmpty()) {
                        clearPendingAttachment();
                    } else {
                        notifyDataSetChanged();
                        updatePendingMediaModeButton(currentPendingAttachment);
                    }
                }
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivThumbnail;
            ImageView ivVideoBadge;
            View flEditBadge;
            TextView tvFormat;
            TextView tvSize;
            View btnRemove;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                ivThumbnail = itemView.findViewById(R.id.ivCardThumbnail);
                ivVideoBadge = itemView.findViewById(R.id.ivCardVideoBadge);
                flEditBadge = itemView.findViewById(R.id.flCardEditBadge);
                tvFormat = itemView.findViewById(R.id.tvCardFormat);
                tvSize = itemView.findViewById(R.id.tvCardSize);
                btnRemove = itemView.findViewById(R.id.btnRemoveCard);
            }
        }
    }

    private static class MediaItem {
        Uri uri;
        String path;
        boolean isVideo;
        String durationStr;
        long date;
        long size;
        String name;

        MediaItem(Uri uri, String path, boolean isVideo, String durationStr, long date, long size, String name) {
            this.uri = uri;
            this.path = path;
            this.isVideo = isVideo;
            this.durationStr = durationStr;
            this.date = date;
            this.size = size;
            this.name = name;
        }
    }

    private static class FileItem {
        Uri uri;
        String path;
        String name;
        long size;
        long date;

        FileItem(Uri uri, String path, String name, long size, long date) {
            this.uri = uri;
            this.path = path;
            this.name = name;
            this.size = size;
            this.date = date;
        }
    }

    private void sendGifFromUrl(PrimeGifHelper.GifItem item) {
        if (item == null || item.fullUrl == null) return;
        if (!isConnectionActive()) {
            PrimeNotification.show(this, "Действие недоступно: нет подключения к собеседнику");
            return;
        }
        if (item.fullUrl.startsWith("file://") || item.fullUrl.startsWith("content://")) {
            sendPhoto(Uri.parse(item.fullUrl), null);
            if (emojiPanelHelper != null && emojiPanelHelper.isPanelOpen()) {
                emojiPanelHelper.closePanel(false);
            }
            closeAttachmentPanel();
            return;
        }
        PrimeNotification.INSTANCE.show(this, "Загрузка GIF...", null);
        runOnIoThread(() -> {
            try {
                byte[] gifBytes = PrimeGifHelper.downloadGifBytes(item);
                if (gifBytes != null) {
                    File gifFile = ChatHistoryManager.saveBytesToAtomicFile(
                            ChatPersonActivity.this,
                            "sent_gif_" + System.currentTimeMillis() + ".gif",
                            gifBytes
                    );
                    if (gifFile != null) {
                        Uri gifUri = Uri.fromFile(gifFile);
                        runOnUiThread(() -> {
                            sendPhoto(gifUri, null);
                            if (emojiPanelHelper != null && emojiPanelHelper.isPanelOpen()) {
                                emojiPanelHelper.closePanel(false);
                            }
                            closeAttachmentPanel();
                        });
                        return;
                    }
                }
                runOnUiThread(() -> PrimeNotification.show(ChatPersonActivity.this, "Ошибка загрузки GIF", null));
            } catch (Exception e) {
                Log.e(TAG, "Failed to download and send GIF", e);
                runOnUiThread(() -> PrimeNotification.show(ChatPersonActivity.this, "Ошибка загрузки GIF", null));
            }
        });
    }

    private void initAttachmentPanel() {
        if (attachmentDialog != null) return;

        attachmentDialog = new BottomSheetDialog(this, R.style.Theme_Prime_BottomSheetDialog);
        attachmentDialog.setDismissWithAnimation(true);
        View dialogView = getLayoutInflater().inflate(R.layout.layout_attachment_panel, null);
        attachmentDialog.setContentView(dialogView);

        if (attachmentDialog.getWindow() != null) {
            attachmentDialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            attachmentDialog.getWindow().setDimAmount(0.35f);
        }

        attachmentDialog.setOnShowListener(dialog -> {
            View coordinator = attachmentDialog.findViewById(com.google.android.material.R.id.coordinator);
            View bottomSheetView = attachmentDialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheetView != null) {
                bottomSheetView.setBackgroundColor(Color.TRANSPARENT);
                int statusTop = attachmentStatusBarTopPx > 0 ? attachmentStatusBarTopPx : getStatusBarHeight();
                int coordinatorHeight = (coordinator != null && coordinator.getHeight() > 0)
                        ? coordinator.getHeight()
                        : getResources().getDisplayMetrics().heightPixels;
                int maxSheetHeight = Math.max(computeAttachmentSheetBaseHeightPx(), coordinatorHeight - statusTop);

                ViewGroup.LayoutParams lp = bottomSheetView.getLayoutParams();
                if (lp != null) {
                    lp.height = maxSheetHeight;
                    bottomSheetView.setLayoutParams(lp);
                }
                if (layoutAttachmentPanel != null) {
                    ViewGroup.LayoutParams plp = layoutAttachmentPanel.getLayoutParams();
                    if (plp != null) {
                        plp.height = ViewGroup.LayoutParams.MATCH_PARENT;
                        layoutAttachmentPanel.setLayoutParams(plp);
                    }
                    if (layoutAttachmentPanel instanceof ViewGroup && ((ViewGroup) layoutAttachmentPanel).getChildCount() > 0) {
                        View innerContent = ((ViewGroup) layoutAttachmentPanel).getChildAt(0);
                        ViewGroup.LayoutParams ilp = innerContent.getLayoutParams();
                        if (ilp != null) {
                            ilp.height = ViewGroup.LayoutParams.MATCH_PARENT;
                            innerContent.setLayoutParams(ilp);
                        }
                    }
                }
                if (layoutSectionsContainer != null && layoutSectionsContainer.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                    LinearLayout.LayoutParams slp = (LinearLayout.LayoutParams) layoutSectionsContainer.getLayoutParams();
                    slp.height = 0;
                    slp.weight = 1f;
                    layoutSectionsContainer.setLayoutParams(slp);
                }

                float density = getResources().getDisplayMetrics().density;
                int desiredHalfHeightPx = (int) (412f * density) + attachmentBottomInsetPx;
                float halfRatio = Math.max(0.42f, Math.min(0.68f, desiredHalfHeightPx / (float) Math.max(1, coordinatorHeight)));

                BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(bottomSheetView);
                behavior.setFitToContents(false);
                behavior.setSkipCollapsed(true);
                behavior.setHideable(true);
                behavior.setDraggable(true);
                behavior.setExpandedOffset(statusTop);
                behavior.setHalfExpandedRatio(halfRatio);

                if (!attachmentSheetCallbackRegistered) {
                    attachmentSheetCallbackRegistered = true;
                    behavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
                        @Override
                        public void onStateChanged(@androidx.annotation.NonNull View sheet, int newState) {
                            int coordH = (coordinator != null && coordinator.getHeight() > 0)
                                    ? coordinator.getHeight()
                                    : getResources().getDisplayMetrics().heightPixels;
                            updateAttachmentSheetPinnedBar(sheet, coordH, behavior);
                            if (newState == BottomSheetBehavior.STATE_HALF_EXPANDED || newState == BottomSheetBehavior.STATE_EXPANDED) {
                                int expandedTop = behavior.getExpandedOffset();
                                int halfTop = Math.round(coordH * (1f - behavior.getHalfExpandedRatio()));
                                int liftPx = newState == BottomSheetBehavior.STATE_HALF_EXPANDED ? Math.max(0, halfTop - expandedTop) : 0;
                                applyAttachmentGridBottomPadding(liftPx);
                            } else if (newState == BottomSheetBehavior.STATE_HIDDEN) {
                                if (attachmentDialog != null && attachmentDialog.isShowing()) {
                                    attachmentDialog.dismiss();
                                }
                            }
                        }

                        @Override
                        public void onSlide(@androidx.annotation.NonNull View sheet, float slideOffset) {
                            int coordH = (coordinator != null && coordinator.getHeight() > 0)
                                    ? coordinator.getHeight()
                                    : getResources().getDisplayMetrics().heightPixels;
                            updateAttachmentSheetPinnedBar(sheet, coordH, behavior);
                        }
                    });
                }

                behavior.setState(BottomSheetBehavior.STATE_HALF_EXPANDED);
                bottomSheetView.post(() -> {
                    int coordH = (coordinator != null && coordinator.getHeight() > 0)
                            ? coordinator.getHeight()
                            : getResources().getDisplayMetrics().heightPixels;
                    updateAttachmentSheetPinnedBar(bottomSheetView, coordH, behavior);
                    int expandedTop = behavior.getExpandedOffset();
                    int halfTop = Math.round(coordH * (1f - behavior.getHalfExpandedRatio()));
                    applyAttachmentGridBottomPadding(Math.max(0, halfTop - expandedTop));
                });
            }
            if (layoutAttachmentPanel != null) {
                layoutAttachmentPanel.setVisibility(View.VISIBLE);
                BlurViewKt.setBlurAutoUpdateSafe(layoutAttachmentPanel, true);
                applyAttachmentPanelAppearance();
                ViewCompat.requestApplyInsets(layoutAttachmentPanel);
            }
        });

        attachmentDialog.setOnDismissListener(dialog -> {
            isAttachmentPanelOpen = false;
            updateBackCallbackState();
            sendActivityState("IDLE");
            if (btnAttach != null) {
                btnAttach.setImageResource(ColorAccentManager.getAttachIconRes(this));
            }
            if (galleryAdapter != null) galleryAdapter.clearSelection();
            if (filesAdapter != null) filesAdapter.clearSelection();
            if (musicAdapter != null) musicAdapter.clearSelection();
            if (checklistComposerController != null) checklistComposerController.reset();
            resetAttachmentSheetExpansion(false);
            updateConfirmAttachmentButton();
            BlurViewKt.setBlurAutoUpdateSafe(layoutAttachmentPanel, false);
        });

        layoutAttachmentPanel = dialogView.findViewById(R.id.layoutAttachmentPanel);
        layoutAttachmentBottomBar = dialogView.findViewById(R.id.layoutAttachmentBottomBar);
        btnOpenSystemGalleryRef = dialogView.findViewById(R.id.btnOpenSystemGallery);
        btnOpenSystemFileManagerRef = dialogView.findViewById(R.id.btnOpenSystemFileManager);
        if (layoutAttachmentPanel != null) {
            View dragHandle = layoutAttachmentPanel.findViewById(R.id.vAttachmentDragHandle);
            if (dragHandle != null) {
                dragHandle.setOnClickListener(v -> toggleAttachmentSheetExpanded());
            }
            layoutAttachmentPanel.setVisibility(View.VISIBLE);
            final int baseBottomPad = (int) (12 * getResources().getDisplayMetrics().density);
            ViewCompat.setOnApplyWindowInsetsListener(layoutAttachmentPanel, (v, insets) -> {
                Insets sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                Insets cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout());
                Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
                attachmentStatusBarTopPx = Math.max(sysBars.top, cutout.top);
                int bottomInset = Math.max(sysBars.bottom, Math.max(cutout.bottom, ime.bottom));
                attachmentBottomInsetPx = bottomInset;
                v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), baseBottomPad + bottomInset);
                return insets;
            });
            ViewCompat.requestApplyInsets(layoutAttachmentPanel);
            if (layoutAttachmentPanel instanceof eightbitlab.com.blurview.BlurView) {
                eightbitlab.com.blurview.BlurView blurView = (eightbitlab.com.blurview.BlurView) layoutAttachmentPanel;
                ViewGroup rootView = getWindow().getDecorView().findViewById(android.R.id.content);
                if (rootView == null) rootView = (ViewGroup) getWindow().getDecorView();
                Drawable bg = getWindow().getDecorView().getBackground();
                if (bg == null || (bg instanceof ColorDrawable && ((ColorDrawable) bg).getColor() == Color.TRANSPARENT)) {
                    bg = ContextCompat.getDrawable(this, R.color.prime_base);
                }
                BlurViewKt.setupBlur(blurView, rootView, 20f, BlurViewKt.getDefaultBlurOverlayColor(this), bg);
            }
        }
        layoutModePhoto = dialogView.findViewById(R.id.layoutModePhoto);
        layoutModeFiles = dialogView.findViewById(R.id.layoutModeFiles);
        layoutModeMusic = dialogView.findViewById(R.id.layoutModeMusic);
        layoutModeChecklist = dialogView.findViewById(R.id.layoutModeChecklist);

        vModePhotoBg = dialogView.findViewById(R.id.vModePhotoBg);
        vModeFilesBg = dialogView.findViewById(R.id.vModeFilesBg);
        vModeMusicBg = dialogView.findViewById(R.id.vModeMusicBg);
        vModeChecklistBg = dialogView.findViewById(R.id.vModeChecklistBg);

        ivModePhotoIcon = dialogView.findViewById(R.id.ivModePhotoIcon);
        ivModeFilesIcon = dialogView.findViewById(R.id.ivModeFilesIcon);
        ivModeMusicIcon = dialogView.findViewById(R.id.ivModeMusicIcon);
        ivModeChecklistIcon = dialogView.findViewById(R.id.ivModeChecklistIcon);

        tvModePhotoLabel = dialogView.findViewById(R.id.tvModePhotoLabel);
        tvModeFilesLabel = dialogView.findViewById(R.id.tvModeFilesLabel);
        tvModeMusicLabel = dialogView.findViewById(R.id.tvModeMusicLabel);
        tvModeChecklistLabel = dialogView.findViewById(R.id.tvModeChecklistLabel);

        layoutSectionsContainer = dialogView.findViewById(R.id.layoutSectionsContainer);
        layoutSectionPhoto = dialogView.findViewById(R.id.layoutSectionPhoto);
        layoutSectionFiles = dialogView.findViewById(R.id.layoutSectionFiles);
        layoutSectionMusic = dialogView.findViewById(R.id.layoutSectionMusic);
        layoutSectionChecklist = dialogView.findViewById(R.id.layoutSectionChecklist);

        checklistComposerController = new ChecklistComposerController(this, dialogView, count -> {
            if (currentAttachmentMode == 3) {
                updateConfirmAttachmentButton();
            }
            return kotlin.Unit.INSTANCE;
        });

        rvMusicGrid = dialogView.findViewById(R.id.rvMusicGrid);
        tvMusicEmpty = dialogView.findViewById(R.id.tvMusicEmpty);
        btnMusicTabDevice = dialogView.findViewById(R.id.btnMusicTabDevice);
        btnMusicTabSaved = dialogView.findViewById(R.id.btnMusicTabSaved);

        if (layoutSectionsContainer != null) {
            GestureDetector swipeDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                    if (e1 == null || e2 == null) return false;
                    float diffX = e2.getX() - e1.getX();
                    float diffY = e2.getY() - e1.getY();
                    if (Math.abs(diffX) > Math.abs(diffY) && Math.abs(diffX) > 80 && Math.abs(velocityX) > 150) {
                        if (diffX < 0) {
                            if (currentAttachmentMode < 3) {
                                int nextMode = currentAttachmentMode + 1;
                                if (ensureAttachmentTabPermission(nextMode)) {
                                    switchAttachmentMode(nextMode);
                                }
                                return true;
                            }
                        } else {
                            if (currentAttachmentMode > 0) {
                                int prevMode = currentAttachmentMode - 1;
                                if (ensureAttachmentTabPermission(prevMode)) {
                                    switchAttachmentMode(prevMode);
                                }
                                return true;
                            }
                        }
                    }
                    return false;
                }
            });

            layoutSectionsContainer.setOnTouchListener((v, event) -> {
                if ((galleryDragSelectHelper != null && galleryDragSelectHelper.isDragging())
                        || (filesDragSelectHelper != null && filesDragSelectHelper.isDragging())
                        || (musicDragSelectHelper != null && musicDragSelectHelper.isDragging())) {
                    return false;
                }
                swipeDetector.onTouchEvent(event);
                return false;
            });
        }

        rvGalleryGrid = dialogView.findViewById(R.id.rvGalleryGrid);
        rvFilesGrid = dialogView.findViewById(R.id.rvFilesGrid);

        tvGalleryEmpty = dialogView.findViewById(R.id.tvGalleryEmpty);
        tvFilesEmpty = dialogView.findViewById(R.id.tvFilesEmpty);

        int photoSpanCount = getPhotoGridSpanCount();

        if (rvGalleryGrid != null) {
            rvGalleryGrid.setLayoutManager(new GridLayoutManager(this, photoSpanCount));
            rvGalleryGrid.setHasFixedSize(true);
            rvGalleryGrid.setItemViewCacheSize(24);
            RecyclerView.ItemAnimator galleryAnim = rvGalleryGrid.getItemAnimator();
            if (galleryAnim instanceof SimpleItemAnimator) {
                ((SimpleItemAnimator) galleryAnim).setSupportsChangeAnimations(false);
            }
            galleryAdapter = new GalleryGridAdapter();
            rvGalleryGrid.setAdapter(galleryAdapter);
            galleryDragSelectHelper = new DragSelectRecyclerTouchHelper(
                    this,
                    rvGalleryGrid,
                    new DragSelectRecyclerTouchHelper.Callback() {
                        @Override
                        public int getItemCount() {
                            return galleryAdapter != null ? galleryAdapter.getItemCount() : 0;
                        }

                        @Override
                        public boolean isSelected(int position) {
                            return galleryAdapter != null && galleryAdapter.isPositionSelected(position);
                        }

                        @Override
                        public boolean setSelected(int position, boolean selected) {
                            return galleryAdapter != null && galleryAdapter.setPositionSelected(position, selected);
                        }

                        @Override
                        public void onSelectionFinished() {
                        }
                    }
            );
            rvGalleryGrid.addOnItemTouchListener(galleryDragSelectHelper);
        }

        if (rvFilesGrid != null) {
            rvFilesGrid.setLayoutManager(new GridLayoutManager(this, photoSpanCount));
            rvFilesGrid.setHasFixedSize(true);
            rvFilesGrid.setItemViewCacheSize(20);
            RecyclerView.ItemAnimator filesAnim = rvFilesGrid.getItemAnimator();
            if (filesAnim instanceof SimpleItemAnimator) {
                ((SimpleItemAnimator) filesAnim).setSupportsChangeAnimations(false);
            }
            filesAdapter = new FileGridAdapter();
            rvFilesGrid.setAdapter(filesAdapter);
            filesDragSelectHelper = new DragSelectRecyclerTouchHelper(
                    this,
                    rvFilesGrid,
                    new DragSelectRecyclerTouchHelper.Callback() {
                        @Override
                        public int getItemCount() {
                            return filesAdapter != null ? filesAdapter.getItemCount() : 0;
                        }

                        @Override
                        public boolean isSelected(int position) {
                            return filesAdapter != null && filesAdapter.isPositionSelected(position);
                        }

                        @Override
                        public boolean setSelected(int position, boolean selected) {
                            return filesAdapter != null && filesAdapter.setPositionSelected(position, selected);
                        }

                        @Override
                        public void onSelectionFinished() {
                        }
                    }
            );
            rvFilesGrid.addOnItemTouchListener(filesDragSelectHelper);
        }

        hsvAttachmentTabs = dialogView.findViewById(R.id.hsvAttachmentTabs);
        layoutConfirmContainer = dialogView.findViewById(R.id.layoutConfirmContainer);
        tvConfirmBadgeCounter = dialogView.findViewById(R.id.tvConfirmBadgeCounter);
        btnConfirmAttachment = dialogView.findViewById(R.id.btnConfirmAttachment);

        int currentAccent = ColorAccentManager.getCurrentAccentColor(this);
        if (btnConfirmAttachment instanceof com.google.android.material.floatingactionbutton.FloatingActionButton) {
            ((com.google.android.material.floatingactionbutton.FloatingActionButton) btnConfirmAttachment)
                    .setBackgroundTintList(ColorStateList.valueOf(currentAccent));
        } else if (btnConfirmAttachment != null) {
            btnConfirmAttachment.setBackgroundTintList(ColorStateList.valueOf(currentAccent));
        }
        if (tvConfirmBadgeCounter != null) {
            tvConfirmBadgeCounter.setTextColor(currentAccent);
        }

        if (btnConfirmAttachment != null) {
            btnConfirmAttachment.setOnClickListener(v -> {
                if (!isConnectionActive()) {
                    PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                    closeAttachmentPanel();
                    return;
                }
                if (currentAttachmentMode == 0 && galleryAdapter != null && galleryAdapter.getSelectedCount() > 0) {
                    int selCount = galleryAdapter.getSelectedCount();
                    if (selCount >= 2) {
                        String defaultStyle = MultiMediaLayoutHelper.resolveMultiLayoutStyle(MultiMediaLayoutHelper.STYLE_GRID, selCount);
                        setPendingAttachmentFromMediaItems(galleryAdapter.getSelectedItems(), defaultStyle, true);
                    } else {
                        setPendingAttachmentFromMediaItems(galleryAdapter.getSelectedItems(), null, true);
                    }
                } else if (currentAttachmentMode == 1 && filesAdapter != null && filesAdapter.getSelectedCount() > 0) {
                    setPendingAttachmentFromFileItems(filesAdapter.getSelectedItems(), true);
                } else if (currentAttachmentMode == 2 && musicAdapter != null && musicAdapter.getSelectedItems().size() > 0) {
                    setPendingAttachmentFromMusic(musicAdapter.getSelectedItems(), true);
                } else if (currentAttachmentMode == 3 && checklistComposerController != null) {
                    String checklistText = checklistComposerController.buildChecklistText();
                    if (checklistText == null || checklistText.trim().isEmpty()) {
                        PrimeNotification.show(ChatPersonActivity.this, "Добавьте хотя бы один пункт");
                        return;
                    }
                    sendText(checklistText);
                    checklistComposerController.reset();
                    closeAttachmentPanel();
                } else {
                    closeAttachmentPanel();
                }
            });

            btnConfirmAttachment.setOnLongClickListener(v -> {
                if (!isConnectionActive()) return false;
                if (currentAttachmentMode == 0 && galleryAdapter != null && galleryAdapter.getSelectedCount() >= 2) {
                    int selCount = galleryAdapter.getSelectedCount();
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    String previewStyle = (currentPendingAttachment != null && currentPendingAttachment.multiMediaStyle != null)
                            ? currentPendingAttachment.multiMediaStyle
                            : MultiMediaLayoutHelper.resolveMultiLayoutStyle(MultiMediaLayoutHelper.STYLE_GRID, selCount);
                    showMediaSendModePopup(btnConfirmAttachment, selCount, previewStyle, chosenStyle -> {
                        setPendingAttachmentFromMediaItems(galleryAdapter.getSelectedItems(), chosenStyle, true);
                    }, false);
                    return true;
                }
                return false;
            });
        }

        View btnOpenSystemGallery = dialogView.findViewById(R.id.btnOpenSystemGallery);
        if (btnOpenSystemGallery instanceof com.google.android.material.button.MaterialButton) {
            com.google.android.material.button.MaterialButton mb = (com.google.android.material.button.MaterialButton) btnOpenSystemGallery;
            mb.setTextColor(currentAccent);
            mb.setIconTint(ColorStateList.valueOf(currentAccent));
        }
        if (btnOpenSystemGallery != null) {
            btnOpenSystemGallery.setOnClickListener(v -> {
                if (!isConnectionActive()) {
                    PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                    closeAttachmentPanel();
                    return;
                }
                hideSoftKeyboard();
                pickSystemGalleryLauncher.launch(
                    new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageAndVideo.INSTANCE)
                        .build()
                );
            });
        }

        View btnOpenSystemFileManager = dialogView.findViewById(R.id.btnOpenSystemFileManager);
        if (btnOpenSystemFileManager instanceof com.google.android.material.button.MaterialButton) {
            com.google.android.material.button.MaterialButton mb = (com.google.android.material.button.MaterialButton) btnOpenSystemFileManager;
            mb.setTextColor(currentAccent);
            mb.setIconTint(ColorStateList.valueOf(currentAccent));
        }
        if (btnOpenSystemFileManager != null) {
            btnOpenSystemFileManager.setOnClickListener(v -> {
                if (!isConnectionActive()) {
                    PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                    closeAttachmentPanel();
                    return;
                }
                hideSoftKeyboard();
                pickSystemFileLauncher.launch("*/*");
            });
        }

        applyAttachmentPanelAppearance();

        if (layoutModePhoto != null) layoutModePhoto.setOnClickListener(v -> {
            if (!isConnectionActive()) {
                PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                closeAttachmentPanel();
                return;
            }
            v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            hideSoftKeyboard();
            if (ensureAttachmentTabPermission(0)) switchAttachmentMode(0);
        });
        if (layoutModeFiles != null) layoutModeFiles.setOnClickListener(v -> {
            if (!isConnectionActive()) {
                PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                closeAttachmentPanel();
                return;
            }
            v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            hideSoftKeyboard();
            if (ensureAttachmentTabPermission(1)) switchAttachmentMode(1);
        });
        if (layoutModeMusic != null) layoutModeMusic.setOnClickListener(v -> {
            if (!isConnectionActive()) {
                PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                closeAttachmentPanel();
                return;
            }
            v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            hideSoftKeyboard();
            if (ensureAttachmentTabPermission(2)) switchAttachmentMode(2);
        });
        if (layoutModeChecklist != null) layoutModeChecklist.setOnClickListener(v -> {
            if (!isConnectionActive()) {
                PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
                closeAttachmentPanel();
                return;
            }
            v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            hideSoftKeyboard();
            switchAttachmentMode(3);
        });
    }

    @Override
    public void onTrackChanged(@androidx.annotation.Nullable com.messenger.prime.TrackItem track) {
        if (track != null && PrimeMusicManager.INSTANCE.isPlaying()) {
            stopAllVideoNotePlayback();
        }
        runOnUiThread(() -> {
            updateMusicIslandUI(track);
            if (chatAdapter != null) {
                chatAdapter.notifyMusicStateChanged();
            }
        });
    }

    @Override
    public void onPlaybackStateChanged(boolean isPlaying) {
        if (isPlaying) {
            stopAllVideoNotePlayback();
        }
        runOnUiThread(() -> {
            if (btnMusicIslandPlayPause != null) {
                btnMusicIslandPlayPause.setImageResource(isPlaying ? R.drawable.ic_media_pause : R.drawable.ic_media_play);
            }
            if (musicAdapter != null) {
                com.messenger.prime.TrackItem current = PrimeMusicManager.INSTANCE.getCurrentTrack();
                musicAdapter.setActiveTrack(current != null ? current.getId() : null, isPlaying);
            }
            if (chatAdapter != null) {
                chatAdapter.notifyMusicStateChanged();
            }
        });
    }

    @Override
    public void onProgressUpdated(long progress, long duration) {
        runOnUiThread(() -> {
            if (tvMusicIslandTime != null) {
                tvMusicIslandTime.setText(PrimeMusicManager.INSTANCE.formatDuration(progress));
            }
            if (pbMusicIslandProgress != null && duration > 0) {
                int percent = (int) ((progress * 100) / duration);
                pbMusicIslandProgress.setProgress(Math.max(0, Math.min(100, percent)));
            }
            if (chatAdapter != null) {
                chatAdapter.notifyMusicStateChanged();
            }
        });
    }

    private boolean isMusicIslandShowing = false;

    private void saveRemoteVersionCode(int code) {
        if (code <= 0) return;
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = sp.edit();
        if (targetUsername != null && !targetUsername.isEmpty()) {
            ed.putInt("remote_version_" + targetUsername, code);
        }
        if (deviceAddress != null && !deviceAddress.isEmpty()) {
            ed.putInt("remote_version_" + deviceAddress, code);
        }
        ed.apply();
    }

    private int loadPersistedRemoteVersionCode() {
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        int code = -1;
        if (targetUsername != null && !targetUsername.isEmpty()) {
            code = sp.getInt("remote_version_" + targetUsername, -1);
        }
        if (code <= 0 && deviceAddress != null && !deviceAddress.isEmpty()) {
            code = sp.getInt("remote_version_" + deviceAddress, -1);
        }
        return code;
    }

    private void updateHeaderVersionBadge() {
        if (ivHeaderVersionBadge == null) return;
        boolean isDesktop = isRemoteDesktop
                || AvatarManager.isDesktopContact(this, targetUsername, deviceAddress);
        if (isDesktop || isNotesChat()) {
            ivHeaderVersionBadge.setVisibility(View.GONE);
            return;
        }

        if (remoteVersionCode <= 0) {
            remoteVersionCode = loadPersistedRemoteVersionCode();
        }

        int myVersion = getAppVersionCode(this);
        if (remoteVersionCode > 0 && remoteVersionCode != myVersion) {
            ivHeaderVersionBadge.setVisibility(View.VISIBLE);
            if (remoteVersionCode < myVersion) {
                ivHeaderVersionBadge.setImageResource(R.drawable.ic_prime_warning);
                ivHeaderVersionBadge.setImageTintList(android.content.res.ColorStateList.valueOf(
                        androidx.core.content.ContextCompat.getColor(this, R.color.prime_warning)
                ));
            } else {
                ivHeaderVersionBadge.setImageResource(R.drawable.ic_prime_warning);
                ivHeaderVersionBadge.setImageTintList(android.content.res.ColorStateList.valueOf(
                        androidx.core.content.ContextCompat.getColor(this, R.color.prime_brand)
                ));
            }
        } else if (ColorAccentManager.isTetoTheme(this)) {
            ivHeaderVersionBadge.setVisibility(View.VISIBLE);
            ivHeaderVersionBadge.setImageResource(R.drawable.ic_teto_avatar);
            ivHeaderVersionBadge.setImageTintList(null);
        } else {
            ivHeaderVersionBadge.setVisibility(View.GONE);
        }
    }

    private void checkAndUpdateVersionInfoIsland() {
        updateHeaderVersionBadge();

        if (remoteVersionCode <= 0) {
            remoteVersionCode = loadPersistedRemoteVersionCode();
        }

        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        boolean isDismissedPersistently = (remoteVersionCode > 0) && (
                sp.getBoolean("version_banner_dismissed_" + targetUsername + "_" + remoteVersionCode, false) ||
                (deviceAddress != null && sp.getBoolean("version_banner_dismissed_" + deviceAddress + "_" + remoteVersionCode, false))
        );

        if (isVersionInfoDismissed || isDismissedPersistently) {
            if (layoutVersionInfo != null) layoutVersionInfo.setVisibility(View.GONE);
            updateIslandVisibility();
            return;
        }

        boolean isDesktop = isRemoteDesktop
                || AvatarManager.isDesktopContact(this, targetUsername, deviceAddress);

        if (isDesktop || isNotesChat()) {
            if (layoutVersionInfo != null) layoutVersionInfo.setVisibility(View.GONE);
            updateIslandVisibility();
            return;
        }

        int myVersion = getAppVersionCode(this);
        if (remoteVersionCode > 0 && remoteVersionCode < myVersion) {
            if (layoutVersionInfo != null && tvVersionInfoText != null) {
                tvVersionInfoText.setText("У собеседника более старая версия приложения");
                layoutVersionInfo.setVisibility(View.VISIBLE);
            }
        } else if (remoteVersionCode > myVersion) {
            if (layoutVersionInfo != null && tvVersionInfoText != null) {
                tvVersionInfoText.setText("Пользователь использует более новую версию клиента");
                layoutVersionInfo.setVisibility(View.VISIBLE);
            }
        } else {
            if (layoutVersionInfo != null) layoutVersionInfo.setVisibility(View.GONE);
        }
        updateIslandVisibility();
    }

    private void updateIslandVisibility() {
        if (layoutMusicIsland == null) return;

        boolean hasVersionInfo = (layoutVersionInfo != null && layoutVersionInfo.getVisibility() == View.VISIBLE);
        boolean hasMusicInfo = (layoutMusicSection != null && layoutMusicSection.getVisibility() == View.VISIBLE);
        boolean isVideoNoteActive = chatAdapter != null && chatAdapter.getCurrentlyPlayingPosition() != -1;

        if ((hasVersionInfo || hasMusicInfo) && !isVideoNoteActive) {
            showMusicIslandWithAnimation();
        } else {
            hideMusicIslandWithAnimation();
        }
    }

    private void showMusicIslandWithAnimation() {
        if (layoutMusicIsland == null) return;

        boolean hasVersionInfo = (layoutVersionInfo != null && layoutVersionInfo.getVisibility() == View.VISIBLE);
        boolean hasMusicInfo = (layoutMusicSection != null && layoutMusicSection.getVisibility() == View.VISIBLE);
        if (!hasVersionInfo && !hasMusicInfo) {
            layoutMusicIsland.animate().cancel();
            layoutMusicIsland.setVisibility(View.GONE);
            layoutMusicIsland.setTranslationY(0f);
            layoutMusicIsland.setAlpha(1f);
            BlurViewKt.setBlurAutoUpdateSafe(layoutMusicIsland, false);
            isMusicIslandShowing = false;
            return;
        }

        BlurViewKt.setBlurAutoUpdateSafe(layoutMusicIsland, true);
        if (isMusicIslandShowing && layoutMusicIsland.getVisibility() == View.VISIBLE) return;

        isMusicIslandShowing = true;
        layoutMusicIsland.animate().cancel();
        layoutMusicIsland.setVisibility(View.VISIBLE);

        if (PrimeTransitions.areAnimationsDisabled(this)) {
            layoutMusicIsland.setAlpha(1f);
            layoutMusicIsland.setTranslationY(0f);
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        layoutMusicIsland.setAlpha(0f);
        layoutMusicIsland.setTranslationY(-16f * density);

        layoutMusicIsland.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(170)
                .setInterpolator(new FastOutSlowInInterpolator())
                .start();
    }

    private void hideMusicIslandWithAnimation() {
        if (layoutMusicIsland == null) return;
        isMusicIslandShowing = false;
        layoutMusicIsland.animate().cancel();

        if (layoutMusicIsland.getVisibility() != View.VISIBLE || PrimeTransitions.areAnimationsDisabled(this)) {
            layoutMusicIsland.setVisibility(View.GONE);
            layoutMusicIsland.setTranslationY(0f);
            layoutMusicIsland.setAlpha(1f);
            BlurViewKt.setBlurAutoUpdateSafe(layoutMusicIsland, false);
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        layoutMusicIsland.animate()
                .translationY(-14f * density)
                .alpha(0f)
                .setDuration(140)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    layoutMusicIsland.setVisibility(View.GONE);
                    layoutMusicIsland.setTranslationY(0f);
                    layoutMusicIsland.setAlpha(1f);
                    BlurViewKt.setBlurAutoUpdateSafe(layoutMusicIsland, false);
                })
                .start();
    }

    private void updateMusicIslandUI(com.messenger.prime.TrackItem track) {
        if (layoutMusicIsland == null) return;
        if (track == null) {
            if (layoutMusicSection != null) layoutMusicSection.setVisibility(View.GONE);
            updateIslandVisibility();
            return;
        }

        if (layoutMusicSection != null) {
            layoutMusicSection.setVisibility(View.VISIBLE);
        }

        if (tvMusicIslandTitle != null) {
            String newTitle = track.getTitle() + " - " + track.getArtist();
            if (!newTitle.equals(tvMusicIslandTitle.getText().toString())) {
                tvMusicIslandTitle.setText(newTitle);
            }
            if (!tvMusicIslandTitle.isSelected()) {
                tvMusicIslandTitle.setSelected(true);
            }
        }
        if (tvMusicIslandTime != null) {
            tvMusicIslandTime.setText(PrimeMusicManager.INSTANCE.formatDuration(PrimeMusicManager.INSTANCE.getCurrentPosition()));
        }

        updateIslandVisibility();
        onPlaybackStateChanged(PrimeMusicManager.INSTANCE.isPlaying());
    }

    private void initMusicSection() {
        if (rvMusicGrid != null && musicAdapter == null) {
            rvMusicGrid.setLayoutManager(new LinearLayoutManager(this));
            musicAdapter = new MusicTrackAdapter(new ArrayList<>(), track -> {
                com.messenger.prime.ActiveMediaSource src = new com.messenger.prime.ActiveMediaSource(
                        isNotesChat() ? "Заметки" : (targetUsername != null ? targetUsername : ""),
                        isNotesChat() ? "notes_chat_item" : (deviceAddress != null ? deviceAddress : ""),
                        isNotesChat(),
                        null
                );
                PrimeMusicManager.INSTANCE.playTrack(this, track, currentMusicList, src);
                return kotlin.Unit.INSTANCE;
            }, selectionCount -> {
                updateConfirmAttachmentButton();
                return kotlin.Unit.INSTANCE;
            });
            rvMusicGrid.setAdapter(musicAdapter);
            musicDragSelectHelper = musicAdapter.attachDragSelect(rvMusicGrid);

            if (btnMusicTabDevice != null) {
                btnMusicTabDevice.setOnClickListener(v -> {
                    showingSavedMusic = false;
                    loadMusicTracksAsync();
                });
            }
            if (btnMusicTabSaved != null) {
                btnMusicTabSaved.setOnClickListener(v -> {
                    showingSavedMusic = true;
                    loadMusicTracksAsync();
                });
            }
        }
    }

    private void updateMusicSubTabButtons() {
        int accentColor = ColorAccentManager.getCurrentAccentColor(this);
        int onAccentColor = ColorAccentManager.getOnAccentColor(accentColor);
        int idleBg = ContextCompat.getColor(this, R.color.prime_search_bg);
        int idleText = ContextCompat.getColor(this, R.color.prime_text_primary);
        int strokeColor = ContextCompat.getColor(this, R.color.chat_island_stroke);
        float density = getResources().getDisplayMetrics().density;
        int strokePx = (int) Math.max(1f, density);

        if (btnMusicTabDevice instanceof com.google.android.material.button.MaterialButton) {
            com.google.android.material.button.MaterialButton mb = (com.google.android.material.button.MaterialButton) btnMusicTabDevice;
            mb.setAlpha(1.0f);
            if (!showingSavedMusic) {
                mb.setBackgroundTintList(ColorStateList.valueOf(accentColor));
                mb.setTextColor(onAccentColor);
                mb.setStrokeWidth(0);
            } else {
                mb.setBackgroundTintList(ColorStateList.valueOf(idleBg));
                mb.setTextColor(idleText);
                mb.setStrokeColor(ColorStateList.valueOf(strokeColor));
                mb.setStrokeWidth(strokePx);
            }
        }
        if (btnMusicTabSaved instanceof com.google.android.material.button.MaterialButton) {
            com.google.android.material.button.MaterialButton mb = (com.google.android.material.button.MaterialButton) btnMusicTabSaved;
            mb.setAlpha(1.0f);
            if (showingSavedMusic) {
                mb.setBackgroundTintList(ColorStateList.valueOf(accentColor));
                mb.setTextColor(onAccentColor);
                mb.setStrokeWidth(0);
            } else {
                mb.setBackgroundTintList(ColorStateList.valueOf(idleBg));
                mb.setTextColor(idleText);
                mb.setStrokeColor(ColorStateList.valueOf(strokeColor));
                mb.setStrokeWidth(strokePx);
            }
        }
    }

    private int computeAttachmentSheetBaseHeightPx() {
        if (attachmentBaseSectionsHeightPx <= 0) {
            attachmentBaseSectionsHeightPx = (int) (320f * getResources().getDisplayMetrics().density);
        }
        return attachmentBaseSectionsHeightPx;
    }

    private void updateAttachmentSheetPinnedBar(View sheet, int coordinatorHeight, BottomSheetBehavior<View> behavior) {
        if (sheet == null || behavior == null || coordinatorHeight <= 0) return;
        int expandedTop = behavior.getExpandedOffset();
        int halfTop = Math.round(coordinatorHeight * (1f - behavior.getHalfExpandedRatio()));
        float maxLift = expandedTop - halfTop;
        float pinShift = Math.max(maxLift, expandedTop - sheet.getTop());

        if (layoutAttachmentBottomBar != null) {
            layoutAttachmentBottomBar.setTranslationY(pinShift);
        }
        if (btnOpenSystemGalleryRef != null) {
            btnOpenSystemGalleryRef.setTranslationY(pinShift);
        }
        if (btnOpenSystemFileManagerRef != null) {
            btnOpenSystemFileManagerRef.setTranslationY(pinShift);
        }

        int range = Math.max(1, halfTop - expandedTop);
        float progress = Math.max(0f, Math.min(1f, (halfTop - sheet.getTop()) / (float) range));
        if (Math.abs(progress - attachmentExpandProgress) > 0.004f) {
            attachmentExpandProgress = progress;
            if (layoutAttachmentPanel != null) {
                layoutAttachmentPanel.invalidateOutline();
            }
        }
    }

    private void applyAttachmentGridBottomPadding(int liftPx) {
        int basePad = (int) (8f * getResources().getDisplayMetrics().density);
        int targetPad = basePad + Math.max(0, liftPx);
        RecyclerView[] grids = new RecyclerView[]{ rvGalleryGrid, rvFilesGrid, rvMusicGrid };
        for (RecyclerView rv : grids) {
            if (rv != null && rv.getPaddingBottom() != targetPad) {
                rv.setPadding(rv.getPaddingLeft(), rv.getPaddingTop(), rv.getPaddingRight(), targetPad);
            }
        }
    }

    private void toggleAttachmentSheetExpanded() {
        if (attachmentDialog == null) return;
        View bottomSheetView = attachmentDialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (bottomSheetView == null) return;
        BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(bottomSheetView);
        if (behavior.getState() == BottomSheetBehavior.STATE_EXPANDED) {
            behavior.setState(BottomSheetBehavior.STATE_HALF_EXPANDED);
        } else {
            behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        }
    }

    private void resetAttachmentSheetExpansion(boolean ignoredAnimate) {
        attachmentExpandProgress = 0f;
        if (layoutAttachmentBottomBar != null) layoutAttachmentBottomBar.setTranslationY(0f);
        if (btnOpenSystemGalleryRef != null) btnOpenSystemGalleryRef.setTranslationY(0f);
        if (btnOpenSystemFileManagerRef != null) btnOpenSystemFileManagerRef.setTranslationY(0f);
        applyAttachmentGridBottomPadding(0);
        if (layoutAttachmentPanel != null) {
            layoutAttachmentPanel.invalidateOutline();
        }
    }

    private void applyAttachmentPanelAppearance() {
        if (layoutAttachmentPanel == null) return;
        float density = getResources().getDisplayMetrics().density;
        final float topCornerPx = 24f * density;
        final int maxSheetWidthPx = (int) (600f * density);
        int accentColor = ColorAccentManager.getCurrentAccentColor(this);
        int onAccentColor = ColorAccentManager.getOnAccentColor(accentColor);

        if (layoutAttachmentPanel instanceof eightbitlab.com.blurview.BlurView) {
            eightbitlab.com.blurview.BlurView blurView = (eightbitlab.com.blurview.BlurView) layoutAttachmentPanel;
            blurView.setOverlayColor(BlurViewKt.getDefaultBlurOverlayColor(this));
            BlurViewKt.applyBlurIntensity(blurView, 20f);
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            layoutAttachmentPanel.setOutlineAmbientShadowColor(Color.BLACK);
            layoutAttachmentPanel.setOutlineSpotShadowColor(Color.BLACK);
        }
        layoutAttachmentPanel.setClipToOutline(true);
        layoutAttachmentPanel.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                if (view.getWidth() > 0 && view.getHeight() > 0) {
                    float effectiveCorner = topCornerPx * (1f - attachmentExpandProgress);
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight() + (int) Math.ceil(effectiveCorner), effectiveCorner);
                }
            }
        });
        layoutAttachmentPanel.invalidateOutline();

        if (btnConfirmAttachment instanceof com.google.android.material.floatingactionbutton.FloatingActionButton) {
            com.google.android.material.floatingactionbutton.FloatingActionButton fab =
                    (com.google.android.material.floatingactionbutton.FloatingActionButton) btnConfirmAttachment;
            fab.setBackgroundTintList(ColorStateList.valueOf(accentColor));
            fab.setImageTintList(ColorStateList.valueOf(onAccentColor));
        }
        if (tvConfirmBadgeCounter != null) {
            tvConfirmBadgeCounter.setTextColor(accentColor);
        }
        updateMusicSubTabButtons();
        if (attachmentDialog != null) {
            View bottomSheetView = attachmentDialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheetView != null) {
                ViewGroup.LayoutParams lp = bottomSheetView.getLayoutParams();
                if (lp != null) {
                    int availW = getResources().getDisplayMetrics().widthPixels;
                    int targetW = availW > maxSheetWidthPx ? maxSheetWidthPx : ViewGroup.LayoutParams.MATCH_PARENT;
                    if (lp.width != targetW) {
                        lp.width = targetW;
                        bottomSheetView.setLayoutParams(lp);
                    }
                }
            }
        }
        updateAttachmentSectionsHeight();
    }

    private void updateAttachmentSectionsHeight() {
        if (layoutSectionsContainer == null) return;
        float density = getResources().getDisplayMetrics().density;
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int minH = (int) (280f * density);
        int maxH = (int) (420f * density);
        int targetH = Math.max(minH, Math.min(maxH, (int) (screenH * 0.42f)));
        ViewGroup.LayoutParams lp = layoutSectionsContainer.getLayoutParams();
        if (lp != null && lp.height != targetH) {
            lp.height = targetH;
            layoutSectionsContainer.setLayoutParams(lp);
        }
    }

    private void loadMusicTracksAsync() {
        updateMusicSubTabButtons();

        new Thread(() -> {
            List<com.messenger.prime.TrackItem> tracks = showingSavedMusic
                    ? new ArrayList<>(PrimeMusicManager.INSTANCE.getSavedTracks(this))
                    : new ArrayList<>(PrimeMusicManager.INSTANCE.getDeviceTracks(this));

            runOnUiThread(() -> {
                currentMusicList.clear();
                currentMusicList.addAll(tracks);
                if (musicAdapter != null) {
                    musicAdapter.updateTracks(currentMusicList);
                }
                if (tvMusicEmpty != null) {
                    tvMusicEmpty.setVisibility(tracks.isEmpty() ? View.VISIBLE : View.GONE);
                }
                if (tvModeMusicLabel != null) {
                    tvModeMusicLabel.setText("Музыка" + (tracks.isEmpty() ? "" : " (" + tracks.size() + ")"));
                }
            });
        }).start();
    }

    private void toggleAttachmentPanel() {
        if (attachmentDialog != null && attachmentDialog.isShowing()) {
            closeAttachmentPanel();
        } else {
            openAttachmentPanel();
        }
    }

    private void openAttachmentPanel() {
        openAttachmentPanelForMode(currentAttachmentMode);
    }

    private void openAttachmentPanelForMode(int requestedMode) {
        if (!isConnectionActive()) {
            PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
            return;
        }
        if (emojiPanelHelper != null && emojiPanelHelper.isPanelOpen()) {
            emojiPanelHelper.closePanel(false);
        }
        boolean imeVisible = false;
        WindowInsetsCompat rootInsets = ViewCompat.getRootWindowInsets(getWindow().getDecorView());
        if (rootInsets != null) {
            imeVisible = rootInsets.isVisible(WindowInsetsCompat.Type.ime());
        }
        hideSoftKeyboard();

        Runnable showSheetAction = () -> {
            if (isDestroyed() || isFinishing()) return;
            if (attachmentDialog == null) {
                initAttachmentPanel();
            }
            if (attachmentDialog != null) {
                isAttachmentPanelOpen = true;
                updateBackCallbackState();
                sendActivityState("SELECTING_MEDIA");
                if (btnAttach != null) {
                    btnAttach.setImageResource(R.drawable.ic_arrow_up);
                }
                if (layoutAttachmentPanel != null) {
                    layoutAttachmentPanel.setVisibility(View.VISIBLE);
                    BlurViewKt.setBlurAutoUpdateSafe(layoutAttachmentPanel, true);
                }
                if (galleryAdapter != null) galleryAdapter.clearSelection();
                if (filesAdapter != null) filesAdapter.clearSelection();
                if (musicAdapter != null) musicAdapter.clearSelection();

                int targetMode = Math.max(0, Math.min(3, requestedMode));
                if (ensureAttachmentTabPermission(targetMode)) {
                    switchAttachmentMode(targetMode);
                } else {
                    switchAttachmentMode(3);
                }
                updateConfirmAttachmentButton();
                if (!attachmentDialog.isShowing()) {
                    try {
                        attachmentDialog.show();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            }
        };

        if (imeVisible) {
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(showSheetAction, 60);
        } else {
            showSheetAction.run();
        }
    }

    private void closeAttachmentPanel() {
        isAttachmentPanelOpen = false;
        updateBackCallbackState();
        sendActivityState("IDLE");
        if (btnAttach != null) {
            btnAttach.setImageResource(ColorAccentManager.getAttachIconRes(this));
        }
        if (galleryAdapter != null) galleryAdapter.clearSelection();
        if (filesAdapter != null) filesAdapter.clearSelection();
        if (musicAdapter != null) musicAdapter.clearSelection();
        updateConfirmAttachmentButton();

        if (attachmentDialog != null && attachmentDialog.isShowing()) {
            try {
                attachmentDialog.dismiss();
            } catch (Exception ignored) {}
        }
    }

    private void updateConfirmAttachmentButton() {
        if (layoutConfirmContainer == null || tvConfirmBadgeCounter == null) return;

        int galleryCount = (galleryAdapter != null) ? galleryAdapter.getSelectedCount() : 0;
        int filesCount = (filesAdapter != null) ? filesAdapter.getSelectedCount() : 0;
        int musicCount = (musicAdapter != null) ? musicAdapter.getSelectedItems().size() : 0;
        int checklistCount = (checklistComposerController != null) ? checklistComposerController.getValidItemCount() : 0;

        int totalCount = 0;
        if (currentAttachmentMode == 0) totalCount = galleryCount;
        else if (currentAttachmentMode == 1) totalCount = filesCount;
        else if (currentAttachmentMode == 2) totalCount = musicCount;
        else if (currentAttachmentMode == 3) totalCount = checklistCount;

        if (totalCount > 0) {
            String newCountStr = String.valueOf(totalCount);

            if (totalCount != lastConfirmCount) {
                if (lastConfirmCount != -1 && tvConfirmBadgeCounter.getVisibility() == View.VISIBLE && !PrimeTransitions.areAnimationsDisabled(this)) {
                    float shift = 10f * getResources().getDisplayMetrics().density;
                    tvConfirmBadgeCounter.animate().cancel();
                    tvConfirmBadgeCounter.animate()
                            .translationY(shift)
                            .alpha(0f)
                            .setDuration(80)
                            .setInterpolator(new AccelerateInterpolator())
                            .withEndAction(() -> {
                                tvConfirmBadgeCounter.setText(newCountStr);
                                tvConfirmBadgeCounter.setTranslationY(-shift);
                                tvConfirmBadgeCounter.animate()
                                        .translationY(0f)
                                        .alpha(1f)
                                        .setDuration(110)
                                        .setInterpolator(new FastOutSlowInInterpolator())
                                        .start();
                            })
                            .start();
                } else {
                    tvConfirmBadgeCounter.setText(newCountStr);
                    tvConfirmBadgeCounter.setTranslationY(0f);
                    tvConfirmBadgeCounter.setAlpha(1f);
                }
                lastConfirmCount = totalCount;
            }

            int activeBrand = ColorAccentManager.getCurrentAccentColor(this);
            if (btnConfirmAttachment instanceof com.google.android.material.floatingactionbutton.FloatingActionButton) {
                ((com.google.android.material.floatingactionbutton.FloatingActionButton) btnConfirmAttachment)
                        .setBackgroundTintList(ColorStateList.valueOf(activeBrand));
            } else if (btnConfirmAttachment != null) {
                btnConfirmAttachment.setBackgroundTintList(ColorStateList.valueOf(activeBrand));
            }
            if (tvConfirmBadgeCounter != null) {
                tvConfirmBadgeCounter.setTextColor(activeBrand);
            }

            if (layoutConfirmContainer.getVisibility() != View.VISIBLE) {
                layoutConfirmContainer.setVisibility(View.VISIBLE);
                layoutConfirmContainer.animate().cancel();
                if (PrimeTransitions.areAnimationsDisabled(this)) {
                    layoutConfirmContainer.setAlpha(1f);
                    layoutConfirmContainer.setScaleX(1f);
                    layoutConfirmContainer.setScaleY(1f);
                } else {
                    layoutConfirmContainer.setAlpha(0f);
                    layoutConfirmContainer.setScaleX(0.85f);
                    layoutConfirmContainer.setScaleY(0.85f);
                    layoutConfirmContainer.animate()
                            .alpha(1f)
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(150)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .start();
                }

                if (hsvAttachmentTabs != null) {
                    int targetMargin = (int) (56 * getResources().getDisplayMetrics().density);
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) hsvAttachmentTabs.getLayoutParams();
                    if (lp != null && lp.getMarginEnd() != targetMargin) {
                        lp.setMarginEnd(targetMargin);
                        hsvAttachmentTabs.setLayoutParams(lp);
                    }
                }
            }
        } else {
            lastConfirmCount = -1;
            if (hsvAttachmentTabs != null) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) hsvAttachmentTabs.getLayoutParams();
                if (lp != null && lp.getMarginEnd() != 0) {
                    lp.setMarginEnd(0);
                    hsvAttachmentTabs.setLayoutParams(lp);
                }
            }
            if (layoutConfirmContainer.getVisibility() == View.VISIBLE) {
                layoutConfirmContainer.animate().cancel();
                if (PrimeTransitions.areAnimationsDisabled(this)) {
                    layoutConfirmContainer.setVisibility(View.GONE);
                } else {
                    layoutConfirmContainer.animate()
                            .alpha(0f)
                            .scaleX(0.85f)
                            .scaleY(0.85f)
                            .setDuration(130)
                            .setInterpolator(new AccelerateInterpolator())
                            .withEndAction(() -> layoutConfirmContainer.setVisibility(View.GONE))
                            .start();
                }
            } else {
                layoutConfirmContainer.setVisibility(View.GONE);
            }
        }
    }

    private View getSectionViewForMode(int mode) {
        if (mode == 0) return layoutSectionPhoto;
        if (mode == 1) return layoutSectionFiles;
        if (mode == 2) return layoutSectionMusic;
        if (mode == 3) return layoutSectionChecklist;
        return null;
    }

    private void switchAttachmentMode(int newMode) {
        int oldMode = currentAttachmentMode;
        View oldView = getSectionViewForMode(oldMode);
        View newView = getSectionViewForMode(newMode);

        currentAttachmentMode = newMode;

        int activeBrand = ColorAccentManager.getCurrentAccentColor(this);
        int idleSecondary = ContextCompat.getColor(this, R.color.prime_text_secondary);

        if (vModePhotoBg != null) {
            vModePhotoBg.setBackgroundResource(R.drawable.bg_circular_mode_idle);
            vModePhotoBg.setBackgroundTintList(null);
        }
        if (vModeFilesBg != null) {
            vModeFilesBg.setBackgroundResource(R.drawable.bg_circular_mode_idle);
            vModeFilesBg.setBackgroundTintList(null);
        }
        if (vModeMusicBg != null) {
            vModeMusicBg.setBackgroundResource(R.drawable.bg_circular_mode_idle);
            vModeMusicBg.setBackgroundTintList(null);
        }
        if (vModeChecklistBg != null) {
            vModeChecklistBg.setBackgroundResource(R.drawable.bg_circular_mode_idle);
            vModeChecklistBg.setBackgroundTintList(null);
        }

        if (ivModePhotoIcon != null) ImageViewCompat.setImageTintList(ivModePhotoIcon, ColorStateList.valueOf(idleSecondary));
        if (ivModeFilesIcon != null) ImageViewCompat.setImageTintList(ivModeFilesIcon, ColorStateList.valueOf(idleSecondary));
        if (ivModeMusicIcon != null) ImageViewCompat.setImageTintList(ivModeMusicIcon, ColorStateList.valueOf(idleSecondary));
        if (ivModeChecklistIcon != null) ImageViewCompat.setImageTintList(ivModeChecklistIcon, ColorStateList.valueOf(idleSecondary));

        if (tvModePhotoLabel != null) tvModePhotoLabel.setTextColor(idleSecondary);
        if (tvModeFilesLabel != null) tvModeFilesLabel.setTextColor(idleSecondary);
        if (tvModeMusicLabel != null) tvModeMusicLabel.setTextColor(idleSecondary);
        if (tvModeChecklistLabel != null) tvModeChecklistLabel.setTextColor(idleSecondary);

        View activeBg = null;
        ImageView activeIcon = null;
        TextView activeLabel = null;
        View activeTabContainer = null;

        if (newMode == 0) { // Фото и видео
            activeBg = vModePhotoBg;
            activeIcon = ivModePhotoIcon;
            activeLabel = tvModePhotoLabel;
            activeTabContainer = layoutModePhoto;
            loadGalleryMediaAsync();
        } else if (newMode == 1) { // Файлы
            activeBg = vModeFilesBg;
            activeIcon = ivModeFilesIcon;
            activeLabel = tvModeFilesLabel;
            activeTabContainer = layoutModeFiles;
            loadFilesAsync();
        } else if (newMode == 2) { // Музыка
            activeBg = vModeMusicBg;
            activeIcon = ivModeMusicIcon;
            activeLabel = tvModeMusicLabel;
            activeTabContainer = layoutModeMusic;
            initMusicSection();
            loadMusicTracksAsync();
        } else if (newMode == 3) { // Список
            activeBg = vModeChecklistBg;
            activeIcon = ivModeChecklistIcon;
            activeLabel = tvModeChecklistLabel;
            activeTabContainer = layoutModeChecklist;
            if (checklistComposerController != null) {
                checklistComposerController.refreshStyleUi();
            }
        }

        if (activeBg != null) {
            activeBg.setBackgroundResource(R.drawable.bg_circular_mode_active);
            activeBg.setBackgroundTintList(ColorStateList.valueOf(activeBrand));
        }
        if (activeIcon != null) {
            ImageViewCompat.setImageTintList(activeIcon, ColorStateList.valueOf(ColorAccentManager.getOnAccentColor(activeBrand)));
        }
        if (activeLabel != null) {
            activeLabel.setTextColor(activeBrand);
        }
        if (hsvAttachmentTabs instanceof android.widget.HorizontalScrollView && activeTabContainer != null) {
            final android.widget.HorizontalScrollView hsv = (android.widget.HorizontalScrollView) hsvAttachmentTabs;
            final View tabTarget = activeTabContainer;
            hsv.post(() -> {
                int targetX = Math.max(0, tabTarget.getLeft() - (hsv.getWidth() - tabTarget.getWidth()) / 2);
                hsv.smoothScrollTo(targetX, 0);
            });
        }
        updateConfirmAttachmentButton();

        if (oldView == null || newView == null || oldView == newView) {
            if (layoutSectionPhoto != null) layoutSectionPhoto.setVisibility(newMode == 0 ? View.VISIBLE : View.GONE);
            if (layoutSectionFiles != null) layoutSectionFiles.setVisibility(newMode == 1 ? View.VISIBLE : View.GONE);
            if (layoutSectionMusic != null) layoutSectionMusic.setVisibility(newMode == 2 ? View.VISIBLE : View.GONE);
            if (layoutSectionChecklist != null) layoutSectionChecklist.setVisibility(newMode == 3 ? View.VISIBLE : View.GONE);
            return;
        }

        float containerWidth = (layoutSectionsContainer != null && layoutSectionsContainer.getWidth() > 0)
                ? layoutSectionsContainer.getWidth()
                : getResources().getDisplayMetrics().widthPixels;

        boolean movingRight = newMode > oldMode;
        float oldTargetX = movingRight ? -containerWidth : containerWidth;
        float newStartX = movingRight ? containerWidth : -containerWidth;

        oldView.animate().cancel();
        newView.animate().cancel();

        newView.setTranslationX(newStartX);
        newView.setAlpha(0.2f);
        newView.setVisibility(View.VISIBLE);

        final View animOldView = oldView;
        oldView.animate()
                .translationX(oldTargetX)
                .alpha(0.2f)
                .setDuration(240)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    animOldView.setVisibility(View.GONE);
                    animOldView.setTranslationX(0f);
                    animOldView.setAlpha(1f);
                })
                .start();

        newView.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(240)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void launchCameraPhoto() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        try {
            File photoFile = new File(getCacheDir(), "cam_photo_" + System.currentTimeMillis() + ".jpg");
            Uri photoUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
            cameraPhotoUri = photoUri;
            intent.putExtra(MediaStore.EXTRA_OUTPUT, photoUri);
            cameraPhotoLauncher.launch(intent);
        } catch (Exception e) {
            cameraPhotoLauncher.launch(intent);
        }
    }

    private void launchCameraVideo() {
        Intent intent = new Intent(MediaStore.ACTION_VIDEO_CAPTURE);
        try {
            File videoFile = new File(getCacheDir(), "cam_video_" + System.currentTimeMillis() + ".mp4");
            Uri videoUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", videoFile);
            cameraVideoUri = videoUri;
            intent.putExtra(MediaStore.EXTRA_OUTPUT, videoUri);
            cameraVideoLauncher.launch(intent);
        } catch (Exception e) {
            cameraVideoLauncher.launch(intent);
        }
    }

    private void setPendingAttachmentFromUri(Uri uri, boolean isVideo, String fallbackName) {
        if (uri == null) return;
        if (!isConnectionActive()) {
            PrimeNotification.show(this, "Действие недоступно: нет подключения к собеседнику");
            closeAttachmentPanel();
            return;
        }
        String path = getPathFromUri(uri);
        String name = getFileNameFromUri(uri);
        if (name == null || name.isEmpty() || "Вложение".equals(name) || "Файл".equals(name)) {
            if (fallbackName != null && !fallbackName.isEmpty()) name = fallbackName;
        }
        long size = getFileSizeFromUri(uri);

        if (size > 2 * 1024 * 1024 * 1024L) {
            PrimeNotification.INSTANCE.show(this, "Превышен лимит размера файла (до 2 ГБ)", null);
            return;
        }

        Bitmap thumbnail = null;
        String durationStr = null;

        boolean isAudio = isAudioMimeOrPath(uri, path);
        boolean isVid = !isAudio && isVideo;
        boolean isImg = !isAudio && !isVid && isPhotoMimeOrPath(uri, path);
        ChatMessage.MessageType msgType = isAudio ? ChatMessage.MessageType.MUSIC : (isVid ? ChatMessage.MessageType.VIDEO : (isImg ? ChatMessage.MessageType.IMAGE : ChatMessage.MessageType.FILE));

        if (isVid) {
            thumbnail = getVideoThumbnail(path != null ? path : uri.toString());
            durationStr = getVideoDurationFromUri(uri, path);
        } else if (isImg) {
            thumbnail = getPhotoThumbnail(uri, path);
        }

        PendingAttachmentItem item = new PendingAttachmentItem(uri, path != null ? path : uri.toString(), name, size, isVid, !isVid && !isImg && !isAudio, msgType, thumbnail, durationStr);

        PendingAttachment pending;
        if (isEditMode && this.currentPendingAttachment != null && this.currentPendingAttachment.items != null && !this.currentPendingAttachment.items.isEmpty()
                && (msgType == ChatMessage.MessageType.IMAGE || msgType == ChatMessage.MessageType.VIDEO)
                && areAllMediaPendingItems(this.currentPendingAttachment.items)) {
            pending = this.currentPendingAttachment;
            String itemPath = item.path != null ? item.path : "";
            boolean alreadyAdded = false;
            for (PendingAttachmentItem existing : pending.items) {
                if ((item.uri != null && (item.uri.equals(existing.uri) || item.uri.equals(existing.originalUri)))
                        || (!itemPath.isEmpty() && (itemPath.equals(existing.path) || itemPath.equals(existing.originalPath)))) {
                    alreadyAdded = true;
                    break;
                }
            }
            if (!alreadyAdded) {
                pending.items.add(item);
            }
        } else {
            pending = new PendingAttachment();
            pending.items.add(item);
        }

        this.currentPendingAttachment = pending;
        showPendingAttachmentBar(pending);
        closeAttachmentPanel();
    }

    private void setPendingAttachmentFromUris(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) return;
        if (!isConnectionActive()) {
            PrimeNotification.show(this, "Действие недоступно: нет подключения к собеседнику");
            closeAttachmentPanel();
            return;
        }
        List<MediaItem> mediaItems = new ArrayList<>();
        for (Uri uri : uris) {
            String path = getPathFromUri(uri);
            boolean isVid = isVideoMimeOrPath(uri, path);
            String duration = isVid ? getVideoDurationFromUri(uri, path) : "00:00";
            MediaItem item = new MediaItem(uri, path != null ? path : uri.toString(), isVid, duration, System.currentTimeMillis(), getFileSizeFromUri(uri), getFileNameFromUri(uri));
            mediaItems.add(item);
        }
        setPendingAttachmentFromMediaItems(mediaItems, true);
    }

    private void setPendingAttachmentFromMediaItems(List<MediaItem> items, boolean closePanel) {
        setPendingAttachmentFromMediaItems(items, null, closePanel);
    }

    private void setPendingAttachmentFromMediaItems(List<MediaItem> items, String explicitStyle, boolean closePanel) {
        if (items == null || items.isEmpty()) return;
        if (!isConnectionActive()) {
            PrimeNotification.show(this, "Действие недоступно: нет подключения к собеседнику");
            if (closePanel) closeAttachmentPanel();
            return;
        }
        PendingAttachment pending = (this.currentPendingAttachment != null && this.currentPendingAttachment.items != null
                && (!isEditMode || areAllMediaPendingItems(this.currentPendingAttachment.items)))
                ? this.currentPendingAttachment
                : new PendingAttachment();
        for (MediaItem mi : items) {
            String itemPath = mi.path != null ? mi.path : (mi.uri != null ? mi.uri.toString() : "");
            boolean alreadyAdded = false;
            for (PendingAttachmentItem existing : pending.items) {
                if ((mi.uri != null && (mi.uri.equals(existing.uri) || mi.uri.equals(existing.originalUri)))
                        || (!itemPath.isEmpty() && (itemPath.equals(existing.path) || itemPath.equals(existing.originalPath)))) {
                    alreadyAdded = true;
                    break;
                }
            }
            if (alreadyAdded) continue;
            ChatMessage.MessageType msgType = mi.isVideo ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE;
            PendingAttachmentItem item = new PendingAttachmentItem(
                mi.uri,
                itemPath,
                mi.name != null ? mi.name : (mi.isVideo ? "Видео" : "Фотография"),
                mi.size,
                mi.isVideo,
                false,
                msgType,
                null,
                mi.durationStr
            );
            pending.items.add(item);
        }

        if (explicitStyle != null) {
            pending.multiMediaStyle = MultiMediaLayoutHelper.resolveMultiLayoutStyle(explicitStyle, pending.items.size());
        }

        this.currentPendingAttachment = pending;
        showPendingAttachmentBar(pending);
        if (closePanel) closeAttachmentPanel();
    }

    private void setPendingAttachmentFromMusic(List<com.messenger.prime.TrackItem> tracks, boolean closePanel) {
        if (tracks == null || tracks.isEmpty()) return;
        if (!isConnectionActive()) {
            PrimeNotification.show(this, "Действие недоступно: нет подключения к собеседнику");
            if (closePanel) closeAttachmentPanel();
            return;
        }
        PendingAttachment pending = new PendingAttachment();
        for (com.messenger.prime.TrackItem track : tracks) {
            String path = track.getPath();
            String name = track.getTitle() + " - " + track.getArtist();
            PendingAttachmentItem item = new PendingAttachmentItem(
                Uri.parse(path),
                path,
                name,
                track.getFileSize(),
                false,
                false,
                ChatMessage.MessageType.MUSIC,
                null,
                track.getDurationStr()
            );
            pending.items.add(item);
            if (isEditMode) break;
        }
        this.currentPendingAttachment = pending;
        showPendingAttachmentBar(pending);
        if (closePanel) closeAttachmentPanel();
    }

    private void setPendingAttachmentFromFileItems(List<FileItem> items, boolean closePanel) {
        if (items == null || items.isEmpty()) return;
        PendingAttachment pending = (!isEditMode && this.currentPendingAttachment != null && this.currentPendingAttachment.items != null)
                ? this.currentPendingAttachment
                : new PendingAttachment();
        for (FileItem fi : items) {
            String itemPath = fi.path != null ? fi.path : (fi.uri != null ? fi.uri.toString() : "");
            boolean alreadyAdded = false;
            for (PendingAttachmentItem existing : pending.items) {
                if ((fi.uri != null && (fi.uri.equals(existing.uri) || fi.uri.equals(existing.originalUri)))
                        || (!itemPath.isEmpty() && (itemPath.equals(existing.path) || itemPath.equals(existing.originalPath)))) {
                    alreadyAdded = true;
                    break;
                }
            }
            if (alreadyAdded) continue;
            boolean isAud = isAudioMimeOrPath(fi.uri, fi.path);
            boolean isVid = !isAud && isVideoMimeOrPath(fi.uri, fi.path);
            boolean isImg = !isAud && !isVid && isPhotoMimeOrPath(fi.uri, fi.path);
            ChatMessage.MessageType msgType = isAud ? ChatMessage.MessageType.MUSIC : (isVid ? ChatMessage.MessageType.VIDEO : (isImg ? ChatMessage.MessageType.IMAGE : ChatMessage.MessageType.FILE));

            String dur = isVid ? getVideoDurationFromUri(fi.uri, fi.path) : (isAud ? "00:00" : null);
            PendingAttachmentItem item = new PendingAttachmentItem(
                fi.uri,
                itemPath,
                fi.name != null ? fi.name : (isAud ? "Аудиозапись" : (isVid ? "Видео" : (isImg ? "Фотография" : "Файл"))),
                fi.size,
                isVid,
                !isVid && !isImg && !isAud,
                msgType,
                null,
                dur
            );
            if (isEditMode && (msgType == ChatMessage.MessageType.FILE || msgType == ChatMessage.MessageType.MUSIC)) {
                pending.items.clear();
                pending.items.add(item);
                break;
            }
            pending.items.add(item);
        }

        this.currentPendingAttachment = pending;
        showPendingAttachmentBar(pending);
        if (closePanel) closeAttachmentPanel();
    }

    private boolean isHdQualityEnabled = true;

    private void openPhotoEditorForUri(String uriStr, int initialToolGroup, int pendingIndex) {
        openPhotoEditorForUri(uriStr, initialToolGroup, pendingIndex, null, null, -1, null, false);
    }

    private void openPhotoEditorForUri(
            String uriStr,
            int initialToolGroup,
            int pendingIndex,
            View thumbView,
            List<MediaItem> galleryItems,
            int clickedIndex,
            List<MediaItem> selectedGalleryItems,
            boolean fromGalleryPanel
    ) {
        if (uriStr == null || uriStr.trim().isEmpty()) return;
        String clean = uriStr.trim();
        Uri itemUri;
        if (clean.startsWith("content://") || clean.startsWith("file://") || clean.startsWith("http://") || clean.startsWith("https://")) {
            itemUri = Uri.parse(clean);
        } else {
            File f = new File(clean);
            if (f.exists()) {
                itemUri = Uri.fromFile(f);
            } else {
                itemUri = Uri.parse(clean);
            }
        }

        editingPendingIndex = pendingIndex;
        editingOriginalUriStr = itemUri.toString();

        if (galleryItems != null && !galleryItems.isEmpty()) {
            List<PhotoEditorActivity.EditorMediaEntry> entries = new ArrayList<>(galleryItems.size());
            for (MediaItem mi : galleryItems) {
                Uri entryUri = mi.uri != null ? mi.uri : Uri.fromFile(new File(mi.path));
                entries.add(new PhotoEditorActivity.EditorMediaEntry(entryUri, mi.isVideo, mi.durationStr, mi.size, mi.name));
            }
            List<String> selectedUris = new ArrayList<>();
            if (selectedGalleryItems != null) {
                for (MediaItem sel : selectedGalleryItems) {
                    Uri selUri = sel.uri != null ? sel.uri : Uri.fromFile(new File(sel.path));
                    selectedUris.add(selUri.toString());
                }
            }
            PhotoEditorActivity.setGallerySession(entries, Math.max(0, clickedIndex), selectedUris, fromGalleryPanel);
        } else {
            PhotoEditorActivity.clearGallerySession();
        }

        boolean isVid = isVideoMimeOrPath(itemUri, clean);
        Intent intent = new Intent(this, PhotoEditorActivity.class);
        intent.setDataAndType(itemUri, isVid ? "video/*" : "image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.putExtra("EXTRA_IMAGE_URI", itemUri.toString());
        intent.putExtra("IS_VIDEO_MODE", isVid);
        String name = isNotesChat() ? "Заметки" : AvatarManager.getContactDisplayName(this, deviceAddress, targetUsername, targetUsername);
        intent.putExtra("EXTRA_CONTACT_NAME", name);
        if (etMessage != null && etMessage.getText() != null) {
            intent.putExtra("EXTRA_CAPTION", etMessage.getText().toString());
        }
        intent.putExtra("IS_HD_QUALITY", isHdQualityEnabled);
        if (initialToolGroup >= 0) {
            intent.putExtra("EXTRA_INITIAL_TOOL_GROUP", initialToolGroup);
        }
        if (thumbView != null && thumbView.isAttachedToWindow() && thumbView.getWidth() > 0 && thumbView.getHeight() > 0) {
            int[] loc = new int[2];
            thumbView.getLocationOnScreen(loc);
            android.graphics.Rect sourceBounds = new android.graphics.Rect(
                    loc[0], loc[1], loc[0] + thumbView.getWidth(), loc[1] + thumbView.getHeight()
            );
            float density = getResources().getDisplayMetrics().density;
            float radiusDp = (thumbView.getId() == R.id.ivCardThumbnail) ? 4f : 12f;
            intent.putExtra(PhotoEditorActivity.EXTRA_RECT, sourceBounds);
            intent.putExtra(PhotoEditorActivity.EXTRA_CORNER_RADIUS_PX, radiusDp * density);
            intent.putExtra(PhotoEditorActivity.EXTRA_MEDIA_ASPECT,
                    sourceBounds.width() / (float) Math.max(1, sourceBounds.height()));
        }
        isOpeningSubActivity = true;
        editPhotoLauncher.launch(intent, ActivityOptionsCompat.makeCustomAnimation(this, 0, 0));
    }

    private boolean areAllMediaPendingItems(List<PendingAttachmentItem> items) {
        if (items == null || items.isEmpty()) return false;
        for (PendingAttachmentItem item : items) {
            if (item == null || (item.messageType != ChatMessage.MessageType.IMAGE && item.messageType != ChatMessage.MessageType.VIDEO)) {
                return false;
            }
        }
        return true;
    }

    private void updatePendingMediaModeButton(PendingAttachment pending) {
        if (btnPendingMediaMode == null) return;
        if (pending == null || pending.items == null || pending.items.size() < 2 || !areAllMediaPendingItems(pending.items)) {
            btnPendingMediaMode.setVisibility(View.GONE);
            return;
        }
        btnPendingMediaMode.setVisibility(View.VISIBLE);
        String style = pending.getEffectiveMediaStyle();
        boolean isGrid = MultiMediaLayoutHelper.STYLE_GRID.equals(style);
        int accent = ColorAccentManager.getCurrentAccentColor(this);
        if (ivPendingMediaModeIcon != null) {
            ivPendingMediaModeIcon.setImageResource(isGrid ? R.drawable.ic_layout_grid : R.drawable.ic_layout_collage);
            ivPendingMediaModeIcon.setImageTintList(ColorStateList.valueOf(accent));
        }
        if (tvPendingMediaModeLabel != null) {
            tvPendingMediaModeLabel.setText(isGrid ? "Сетка" : "Коллаж");
            tvPendingMediaModeLabel.setTextColor(accent);
        }
    }

    private void showMediaSendModePopup(
            View anchor,
            int itemCount,
            String currentStyle,
            java.util.function.Consumer<String> onStyleChosen,
            boolean isDirectSend
    ) {
        if (anchor == null || isFinishing() || isDestroyed()) return;

        View menuView = LayoutInflater.from(this).inflate(R.layout.layout_media_send_mode_popup, null);
        BlurView blurMenu = menuView.findViewById(R.id.blurMediaModeMenu);
        if (blurMenu != null) {
            ViewGroup rootView = findViewById(android.R.id.content);
            if (rootView == null) rootView = (ViewGroup) getWindow().getDecorView();
            android.graphics.drawable.Drawable windowBg = getWindow().getDecorView().getBackground();
            int overlayColor = BlurViewKt.getDefaultBlurOverlayColor(this);
            eightbitlab.com.blurview.BlurTarget target = BlurViewKt.findBlurTargetForAnchor(anchor, blurMenu, rootView);
            if (target != null) {
                BlurViewKt.setupBlurTarget(blurMenu, target, 18f, overlayColor, windowBg);
            } else {
                BlurViewKt.setupBlur(blurMenu, rootView, 18f, overlayColor, windowBg);
            }
        }

        int accent = ColorAccentManager.getCurrentAccentColor(this);
        TextView tvTitle = menuView.findViewById(R.id.tvMediaModeMenuTitle);
        View btnGrid = menuView.findViewById(R.id.btnModeOptionGrid);
        TextView tvGridSub = menuView.findViewById(R.id.tvModeOptionGridSubtitle);
        ImageView ivGridCheck = menuView.findViewById(R.id.ivModeOptionGridCheck);
        View btnCollage = menuView.findViewById(R.id.btnModeOptionCollage);
        TextView tvCollageSub = menuView.findViewById(R.id.tvModeOptionCollageSubtitle);
        ImageView ivCollageCheck = menuView.findViewById(R.id.ivModeOptionCollageCheck);

        if (tvTitle != null) {
            tvTitle.setText(isDirectSend ? "Отправить как" : "Способ отправки");
        }

        boolean canUseGrid = true;
        String activeStyle = MultiMediaLayoutHelper.resolveMultiLayoutStyle(currentStyle, itemCount);

        if (ivGridCheck != null) {
            ivGridCheck.setImageTintList(ColorStateList.valueOf(accent));
            ivGridCheck.setVisibility(MultiMediaLayoutHelper.STYLE_GRID.equals(activeStyle) ? View.VISIBLE : View.GONE);
        }
        if (ivCollageCheck != null) {
            ivCollageCheck.setImageTintList(ColorStateList.valueOf(accent));
            ivCollageCheck.setVisibility(MultiMediaLayoutHelper.STYLE_COLLAGE.equals(activeStyle) ? View.VISIBLE : View.GONE);
        }

        if (tvGridSub != null) {
            tvGridSub.setText("Адаптивная сетка · " + itemCount + " влож.");
        }
        if (btnGrid != null) {
            btnGrid.setAlpha(1.0f);
            UIExtensionsKt.addBounceTouchEffect(btnGrid);
        }
        if (tvCollageSub != null) {
            tvCollageSub.setText("Листаемая карусель · " + itemCount + " влож.");
        }
        if (btnCollage != null) {
            UIExtensionsKt.addBounceTouchEffect(btnCollage);
        }

        float density = getResources().getDisplayMetrics().density;
        android.widget.PopupWindow popupWindow = new android.widget.PopupWindow(
                menuView,
                (int) (256 * density),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true
        );
        popupWindow.setElevation(12f * density);
        popupWindow.setOutsideTouchable(true);
        popupWindow.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popupWindow.setOnDismissListener(() -> BlurViewKt.setBlurAutoUpdateSafe(blurMenu, false));

        if (btnGrid != null) {
            btnGrid.setOnClickListener(v -> {
                if (!canUseGrid) {
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Сетка вмещает до 10 вложений", null);
                    return;
                }
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                popupWindow.dismiss();
                if (onStyleChosen != null) {
                    onStyleChosen.accept(MultiMediaLayoutHelper.STYLE_GRID);
                }
            });
        }
        if (btnCollage != null) {
            btnCollage.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                popupWindow.dismiss();
                if (onStyleChosen != null) {
                    onStyleChosen.accept(MultiMediaLayoutHelper.STYLE_COLLAGE);
                }
            });
        }

        menuView.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int menuW = menuView.getMeasuredWidth();
        int menuH = menuView.getMeasuredHeight();
        int[] loc = new int[2];
        anchor.getLocationOnScreen(loc);

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int pad = (int) (12 * density);

        int x = Math.round(loc[0] + anchor.getWidth() / 2f - menuW / 2f);
        x = Math.max(pad, Math.min(x, screenW - menuW - pad));

        int y = Math.round(loc[1] - menuH - 8 * density);
        if (y < (int) (48 * density)) {
            y = Math.min(screenH - menuH - pad, Math.round(loc[1] + anchor.getHeight() + 8 * density));
        }

        menuView.setPivotX(Math.max(0f, Math.min(loc[0] + anchor.getWidth() / 2f - x, (float) menuW)));
        menuView.setPivotY(y < loc[1] ? (float) menuH : 0f);

        popupWindow.showAtLocation(anchor, Gravity.NO_GRAVITY, x, Math.max(pad, y));
        if (blurMenu != null) {
            blurMenu.post(() -> {
                if (popupWindow.isShowing()) {
                    BlurViewKt.setBlurAutoUpdateSafe(blurMenu, true);
                    blurMenu.invalidate();
                }
            });
        }

        if (!PrimeTransitions.areAnimationsDisabled(this)) {
            menuView.setScaleX(0.92f);
            menuView.setScaleY(0.92f);
            menuView.setAlpha(0f);
            menuView.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .alpha(1.0f)
                    .setDuration(150)
                    .setInterpolator(new FastOutSlowInInterpolator())
                    .start();
        }
    }

    private void showPendingAttachmentBar(PendingAttachment pending) {
        if (layoutPendingAttachment == null || pending == null || pending.items == null || pending.items.isEmpty()) return;

        if (pendingCardsAdapter != null) {
            pendingCardsAdapter.setItems(pending.items);
        }
        updatePendingMediaModeButton(pending);

        if (etMessage != null) {
            etMessage.setHint("Добавить подпись...");
        }

        float density = getResources().getDisplayMetrics().density;
        layoutPendingAttachment.animate().cancel();
        layoutPendingAttachment.animate().setListener(null);
        if (layoutPendingAttachment.getVisibility() != View.VISIBLE) {
            layoutPendingAttachment.setVisibility(View.VISIBLE);
            if (PrimeTransitions.areAnimationsDisabled(this)) {
                layoutPendingAttachment.setAlpha(1f);
                layoutPendingAttachment.setTranslationY(0f);
            } else {
                layoutPendingAttachment.setAlpha(0f);
                layoutPendingAttachment.setTranslationY(16f * density);
                layoutPendingAttachment.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(160)
                        .setInterpolator(new FastOutSlowInInterpolator())
                        .start();
            }
        } else {
            layoutPendingAttachment.setVisibility(View.VISIBLE);
            layoutPendingAttachment.setAlpha(1f);
            layoutPendingAttachment.setTranslationY(0f);
        }

        updateActionIslandVisibility();
        updateActionButtonsVisibility(true);
    }

    private void clearPendingAttachment() {
        currentPendingAttachment = null;
        if (btnPendingMediaMode != null) {
            btnPendingMediaMode.setVisibility(View.GONE);
        }
        if (galleryAdapter != null) galleryAdapter.clearSelection();
        if (filesAdapter != null) filesAdapter.clearSelection();
        if (musicAdapter != null) musicAdapter.clearSelection();

        if (etMessage != null) {
            etMessage.setHint(isNotesChat() ? "Создать заметку..." : "Написать сообщение...");
        }

        if (layoutPendingAttachment != null) {
            layoutPendingAttachment.animate().cancel();
            if (PrimeTransitions.areAnimationsDisabled(this) || layoutPendingAttachment.getVisibility() != View.VISIBLE) {
                layoutPendingAttachment.setVisibility(View.GONE);
                layoutPendingAttachment.setTranslationY(0f);
                layoutPendingAttachment.setAlpha(1f);
            } else {
                float density = getResources().getDisplayMetrics().density;
                layoutPendingAttachment.animate()
                        .alpha(0f)
                        .translationY(14f * density)
                        .setDuration(140)
                        .setInterpolator(new AccelerateInterpolator())
                        .withEndAction(() -> {
                            layoutPendingAttachment.setVisibility(View.GONE);
                            layoutPendingAttachment.setTranslationY(0f);
                            layoutPendingAttachment.setAlpha(1f);
                        })
                        .start();
            }
        }
        updateActionIslandVisibility();
        updateActionButtonsVisibility(true);
    }

    private void showSendingProgressUi(int progress) {
        if (isNotesChat()) {
            hideSendingProgressUi();
            return;
        }
        String activeId = currentSendingMessageId != null ? currentSendingMessageId : activeSendingMessageId;
        if (progress < 0 || progress >= 100 || activeId == null) {
            hideSendingProgressUi();
            return;
        }
        if (chatAdapter != null) {
            ChatMessage activeMsg = chatAdapter.findMessageById(activeId);
            if (activeMsg != null && (activeMsg.getMessageStatus() == MessageStatus.SENT || activeMsg.getMessageStatus() == MessageStatus.READ)) {
                hideSendingProgressUi();
                return;
            }
        }
        sendingProgressWatchdogHandler.removeCallbacks(sendingProgressWatchdogRunnable);
        sendingProgressWatchdogHandler.postDelayed(sendingProgressWatchdogRunnable, 6000L);
        String myUser = DownloadsManager.getCurrentUser(this);
        if (activeId != null && progress >= 0 && progress < 100) {
            TransferManager.updateTransferProgress(
                activeId,
                "Передача файла",
                "",
                0L,
                progress,
                true,
                "Собеседник: " + (targetUsername != null ? targetUsername : "Чат"),
                DownloadSourceType.CHAT,
                myUser,
                this::cancelCurrentFileSending
            );
        }

        if (layoutSendingProgress != null) {
            if (progress >= 0 && progress < 100) {
                boolean wasVisible = layoutSendingProgress.getVisibility() == View.VISIBLE;
                if (pbSendingProgress != null) pbSendingProgress.setProgress(progress);
                if (pbSendingProgressTrack != null) {
                    pbSendingProgressTrack.setWaveActive(true);
                    pbSendingProgressTrack.setProgress(progress, wasVisible);
                }
                if (tvSendingProgressTitle != null) {
                    tvSendingProgressTitle.setText(currentSendingTitle != null ? currentSendingTitle : "Отправка файла");
                }
                if (tvSendingProgressPercent != null) {
                    tvSendingProgressPercent.setText(progress + "%");
                }
                if (!wasVisible) {
                    int accentColor = ColorAccentManager.getCurrentAccentColor(this);
                    if (pbSendingProgress != null) {
                        pbSendingProgress.setIndicatorColor(accentColor);
                        pbSendingProgress.setWaterColor(accentColor);
                    }
                    if (pbSendingProgressTrack != null) {
                        pbSendingProgressTrack.setProgressTintList(ColorStateList.valueOf(accentColor));
                    }
                    if (tvSendingProgressPercent != null) {
                        tvSendingProgressPercent.setTextColor(accentColor);
                    }
                    layoutSendingProgress.animate().cancel();
                    layoutSendingProgress.animate().setListener(null);
                    layoutSendingProgress.setVisibility(View.VISIBLE);
                    layoutSendingProgress.setAlpha(0f);
                    layoutSendingProgress.setTranslationY(0f);
                    layoutSendingProgress.animate()
                            .alpha(1f)
                            .setDuration(160)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .start();
                    updateActionIslandVisibility();
                }
            } else {
                hideSendingProgressUi();
            }
        } else if (progress >= 100) {
            hideSendingProgressUi();
        }

        if (!isActivityForeground && progress >= 0 && progress < 100) {
            PrimeNotification.INSTANCE.showSendingProgressNotification(
                this,
                targetUsername,
                deviceAddress,
                progress,
                "файл"
            );
        } else {
            PrimeNotification.INSTANCE.cancelSendingProgressNotification(this);
        }
    }

    private void hideSendingProgressUi() {
        sendingProgressWatchdogHandler.removeCallbacks(sendingProgressWatchdogRunnable);
        if (activeSendingMessageId != null) {
            TransferManager.removeTransfer(activeSendingMessageId);
        }
        if (currentSendingMessageId != null) {
            TransferManager.removeTransfer(currentSendingMessageId);
        }
        currentSendingMessageId = null;
        activeSendingMessageId = null;
        activeSendingTargetUsername = null;
        currentSendingTitle = "Отправка файла";

        if (pbSendingProgressTrack != null) {
            pbSendingProgressTrack.setWaveActive(false);
        }
        if (layoutSendingProgress != null) {
            layoutSendingProgress.animate().cancel();
            layoutSendingProgress.animate().setListener(null);
            layoutSendingProgress.setVisibility(View.GONE);
            layoutSendingProgress.setAlpha(1f);
            layoutSendingProgress.setTranslationY(0f);
        }
        PrimeNotification.INSTANCE.cancelSendingProgressNotification(this);
        updateActionIslandVisibility();
    }

    private void cancelCurrentFileSending() {
        pendingMessageQueue.removeIf(pm -> pm.type == TYPE_PHOTO || pm.type == TYPE_FILE);

        String targetAddr = (deviceAddress != null && !deviceAddress.isEmpty()) ? deviceAddress : targetUsername;
        if (targetAddr == null || targetAddr.isEmpty() || !isValidMacAddress(targetAddr)) {
            targetAddr = findMacForTargetUsername(targetUsername);
        }
        if (targetAddr != null && !targetAddr.isEmpty()) {
            BluetoothConnectionManager.getInstance().cancelCurrentMediaSend(targetAddr);
        }

        activeSendingMessageId = null;
        activeSendingTargetUsername = null;
        if (currentSendingMessageId != null) {
            final String msgIdToDelete = currentSendingMessageId;
            currentSendingMessageId = null;
            int pos = chatAdapter != null ? chatAdapter.findPositionByMessageId(msgIdToDelete) : -1;
            if (pos != -1) {
                Intent deleteMsgIntent = new Intent("com.messenger.prime.MSG_DELETED").setPackage(getPackageName());
                deleteMsgIntent.putExtra("messageId", msgIdToDelete);
                if (targetUsername != null) deleteMsgIntent.putExtra("EXTRA_CHAT_NAME", targetUsername);
                if (deviceAddress != null) deleteMsgIntent.putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress);
                sendBroadcast(deleteMsgIntent);

                chatAdapter.deleteMessageByIdAnimated(rvMessages, msgIdToDelete, () -> {
                    ChatHistoryManager.deleteSingleMessage(ChatPersonActivity.this, targetUsername, msgIdToDelete);
                    ChatMessage newLast = chatAdapter.getLastMessage();
                    saveLastMessageToChatList(newLast != null ? newLast.getText() : "");
                });
            } else {
                ChatHistoryManager.deleteSingleMessage(ChatPersonActivity.this, targetUsername, msgIdToDelete);
            }
        }
        hideSendingProgressUi();
        saveActivityStateToChatList(targetUsername, "IDLE");
        sendActivityState("IDLE");
        PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Отправка файла отменена", null);
    }

    private boolean isAudioMimeOrPath(Uri uri, String path) {
        if (path != null) {
            String lower = path.toLowerCase(Locale.US);
            if (lower.endsWith(".mp3") || lower.endsWith(".m4a") || lower.endsWith(".aac") || lower.endsWith(".wav") || lower.endsWith(".ogg") || lower.endsWith(".flac") || lower.endsWith(".opus") || lower.endsWith(".wma") || lower.endsWith(".amr") || lower.endsWith(".caf") || lower.endsWith(".oga")) {
                return true;
            }
            int lastDot = lower.lastIndexOf('.');
            if (lastDot != -1 && lastDot < lower.length() - 1) {
                String ext = lower.substring(lastDot + 1);
                String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
                if (mime != null && mime.startsWith("audio/")) return true;
            }
        }
        if (uri != null) {
            try {
                String mime = getContentResolver().getType(uri);
                return mime != null && mime.startsWith("audio/");
            } catch (Exception ignored) {}
        }
        return false;
    }

    private boolean isPhotoMimeOrPath(Uri uri, String path) {
        if (path != null) {
            String lower = path.toLowerCase(Locale.US);
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".gif") || lower.endsWith(".heic") || lower.endsWith(".heif") || lower.endsWith(".bmp") || lower.endsWith(".svg")) {
                return true;
            }
            int lastDot = lower.lastIndexOf('.');
            if (lastDot != -1 && lastDot < lower.length() - 1) {
                String ext = lower.substring(lastDot + 1);
                String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
                if (mime != null && mime.startsWith("image/")) return true;
            }
        }
        if (uri != null) {
            try {
                String mime = getContentResolver().getType(uri);
                return mime != null && mime.startsWith("image/");
            } catch (Exception ignored) {}
        }
        return false;
    }

    private boolean isVideoMimeOrPath(Uri uri, String path) {
        if (path != null) {
            String lower = path.toLowerCase(Locale.US);
            if (lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".3gp") || lower.endsWith(".webm") || lower.endsWith(".mov") || lower.endsWith(".avi") || lower.endsWith(".m4v") || lower.endsWith(".ts") || lower.endsWith(".wmv") || lower.endsWith(".flv")) {
                return true;
            }
            int lastDot = lower.lastIndexOf('.');
            if (lastDot != -1 && lastDot < lower.length() - 1) {
                String ext = lower.substring(lastDot + 1);
                String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
                if (mime != null && mime.startsWith("video/")) return true;
            }
        }
        if (uri != null) {
            try {
                String mime = getContentResolver().getType(uri);
                return mime != null && mime.startsWith("video/");
            } catch (Exception ignored) {}
        }
        return false;
    }

    private Bitmap getPhotoThumbnail(Uri uri, String path) {
        try {
            if (path != null && new File(path).exists()) {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(path, options);
                options.inSampleSize = calculateInSampleSize(options, 512, 512);
                options.inJustDecodeBounds = false;
                return BitmapFactory.decodeFile(path, options);
            }
            if (uri != null) {
                return decodeSampledBitmapFromUri(uri, 512, 512);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private Bitmap getVideoThumbnail(String pathOrUri) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            if (pathOrUri.startsWith("content://")) {
                retriever.setDataSource(this, Uri.parse(pathOrUri));
            } else {
                retriever.setDataSource(pathOrUri);
            }
            return retriever.getFrameAtTime(1000000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
        } catch (Exception e) {
            return null;
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {}
        }
    }

    private String getVideoDurationFromUri(Uri uri, String path) {
        MediaMetadataRetriever retriever = null;
        try {
            retriever = new MediaMetadataRetriever();
            if (uri != null && uri.toString().startsWith("content://")) {
                retriever.setDataSource(this, uri);
            } else if (path != null) {
                retriever.setDataSource(path);
            }
            String durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (durStr != null) {
                long ms = Long.parseLong(durStr);
                return formatMsToDuration(ms);
            }
        } catch (Exception ignored) {
        } finally {
            if (retriever != null) {
                try { retriever.release(); } catch (Exception ignored) {}
            }
        }
        return "0:00";
    }

    private static String formatMsToDuration(long ms) {
        long totalSec = Math.max(0L, ms / 1000L);
        long sec = totalSec % 60L;
        long min = (totalSec / 60L) % 60L;
        long hours = totalSec / 3600L;
        if (hours > 0L) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, min, sec);
        }
        return String.format(Locale.US, "%d:%02d", min, sec);
    }

    private String getPathFromUri(Uri uri) {
        if (uri == null) return null;
        if ("file".equalsIgnoreCase(uri.getScheme()) || uri.getScheme() == null) {
            String p = uri.getPath() != null ? uri.getPath() : uri.toString();
            if (p != null && p.startsWith("file://")) p = p.substring(7);
            return p;
        }
        String[] proj = {MediaStore.MediaColumns.DATA};
        try (Cursor cursor = getContentResolver().query(uri, proj, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int col = cursor.getColumnIndex(MediaStore.MediaColumns.DATA);
                if (col != -1) return cursor.getString(col);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private String getFileNameFromUri(Uri uri) {
        if (uri == null) return "Вложение";
        if ("file".equalsIgnoreCase(uri.getScheme()) || uri.getScheme() == null) {
            String p = uri.getPath() != null ? uri.getPath() : uri.toString();
            if (p != null) return new File(p).getName();
        }
        String[] proj = {MediaStore.MediaColumns.DISPLAY_NAME};
        try (Cursor cursor = getContentResolver().query(uri, proj, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int col = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
                if (col != -1) return cursor.getString(col);
            }
        } catch (Throwable ignored) {}
        return "Файл";
    }

    private long getFileSizeFromUri(Uri uri) {
        if (uri == null) return 0L;
        if ("file".equalsIgnoreCase(uri.getScheme()) || uri.getScheme() == null) {
            String p = uri.getPath() != null ? uri.getPath() : uri.toString();
            if (p != null && p.startsWith("file://")) p = p.substring(7);
            if (p != null) {
                File f = new File(p);
                return f.exists() ? f.length() : 0L;
            }
            return 0L;
        }
        String[] proj = {MediaStore.MediaColumns.SIZE};
        try (Cursor cursor = getContentResolver().query(uri, proj, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int col = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE);
                if (col != -1) return cursor.getLong(col);
            }
        } catch (Throwable ignored) {}
        return 0L;
    }

    private void loadGalleryMediaAsync() {
        runOnIoThread(() -> {
            List<MediaItem> list = new ArrayList<>();

            Uri queryUri = MediaStore.Files.getContentUri("external");
            String[] projection = new String[] {
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DATA,
                MediaStore.Files.FileColumns.MEDIA_TYPE,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.DATE_ADDED,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Video.Media.DURATION
            };

            String selection = "(" + MediaStore.Files.FileColumns.MEDIA_TYPE + "=" + MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE +
                               " OR " + MediaStore.Files.FileColumns.MEDIA_TYPE + "=" + MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO + ")";
            String sortOrder = MediaStore.Files.FileColumns.DATE_ADDED + " DESC";

            try (Cursor cursor = getContentResolver().query(queryUri, projection, selection, null, sortOrder)) {
                if (cursor != null) {
                    int idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID);
                    int dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA);
                    int typeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE);
                    int sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE);
                    int dateCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED);
                    int nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME);
                    int durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION);

                    int count = 0;
                    while (cursor.moveToNext() && count < 60) {
                        long id = cursor.getLong(idCol);
                        int mediaType = cursor.getInt(typeCol);
                        long size = cursor.getLong(sizeCol);
                        long date = cursor.getLong(dateCol);
                        String name = nameCol != -1 ? cursor.getString(nameCol) : "Media";
                        String path = dataCol != -1 ? cursor.getString(dataCol) : null;

                        boolean isVideo = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO;
                        long durMs = (durCol != -1 && isVideo) ? cursor.getLong(durCol) : 0L;
                        String durationStr = isVideo ? formatMsToDuration(durMs) : null;

                        Uri contentUri = isVideo ?
                            ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id) :
                            ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);

                        list.add(new MediaItem(contentUri, path, isVideo, durationStr, date, size, name));
                        count++;
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }

            runOnUiThread(() -> {
                if (galleryAdapter != null) {
                    galleryAdapter.setItems(list);
                    if (tvGalleryEmpty != null) {
                        tvGalleryEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                    }
                }
                if (tvModePhotoLabel != null) {
                    tvModePhotoLabel.setText("Фото и видео" + (list.isEmpty() ? "" : " (" + list.size() + ")"));
                }
            });
        });
    }

    private static boolean isSupportedDocumentFile(String name, String path, long size) {
        if (name == null) return false;
        String trimmed = name.trim();
        if (trimmed.isEmpty() || trimmed.startsWith(".")) return false;
        if (size <= 0 || size > 2 * 1024 * 1024 * 1024L) return false;
        String lowerName = trimmed.toLowerCase(Locale.US);
        if (lowerName.endsWith(".tmp") || lowerName.endsWith(".temp") || lowerName.endsWith(".part")
                || lowerName.endsWith(".crdownload") || lowerName.endsWith(".dat") || lowerName.endsWith(".db")
                || lowerName.endsWith(".nomedia") || lowerName.endsWith(".shm") || lowerName.endsWith(".wal")
                || lowerName.endsWith(".exo") || lowerName.endsWith(".trashed")) {
            return false;
        }
        if (path != null) {
            String lowerPath = path.toLowerCase(Locale.US);
            if (lowerPath.contains("/android/data/") || lowerPath.contains("/android/obb/")
                    || lowerPath.contains("/.thumbnails/") || lowerPath.contains("/.trash")) {
                return false;
            }
        }
        return true;
    }

    private static void addFileCandidate(List<FileItem> target, Set<String> seenKeys, Uri uri, String path, String name, long size, long date) {
        if ((name == null || name.trim().isEmpty()) && path != null) {
            name = new File(path).getName();
        }
        if (!isSupportedDocumentFile(name, path, size)) return;
        String dedupeKey = (path != null && !path.isEmpty())
                ? path.toLowerCase(Locale.US)
                : (name.toLowerCase(Locale.US) + "|" + size);
        if (!seenKeys.add(dedupeKey)) return;
        target.add(new FileItem(uri, path, name, size, date));
    }

    private void queryFileStoreIntoList(Uri queryUri, String selection, String[] selectionArgs, List<FileItem> list, Set<String> seenKeys, int limit) {
        if (queryUri == null) return;
        String[] projection = new String[] {
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DATA,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.DATE_ADDED,
                MediaStore.Files.FileColumns.DISPLAY_NAME
        };
        String sortOrder = MediaStore.Files.FileColumns.DATE_ADDED + " DESC";
        try (Cursor cursor = getContentResolver().query(queryUri, projection, selection, selectionArgs, sortOrder)) {
            if (cursor == null) return;
            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID);
            int dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA);
            int sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE);
            int dateCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED);
            int nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME);
            while (cursor.moveToNext() && list.size() < limit) {
                long id = cursor.getLong(idCol);
                long size = cursor.getLong(sizeCol);
                long date = cursor.getLong(dateCol);
                String name = nameCol != -1 ? cursor.getString(nameCol) : null;
                String path = dataCol != -1 ? cursor.getString(dataCol) : null;
                Uri contentUri = ContentUris.withAppendedId(queryUri, id);
                addFileCandidate(list, seenKeys, contentUri, path, name, size, date);
            }
        } catch (Exception e) {
            Log.w(TAG, "File query skipped for " + queryUri + ": " + e.getMessage());
        }
    }

    private void scanDirectoryFiles(File dir, List<FileItem> list, Set<String> seenKeys, int depth, int limit) {
        if (dir == null || !dir.exists() || !dir.isDirectory() || list.size() >= limit) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (list.size() >= limit) break;
            String fname = f.getName();
            if (fname.startsWith(".")) continue;
            if (f.isFile()) {
                addFileCandidate(list, seenKeys, Uri.fromFile(f), f.getAbsolutePath(), fname, f.length(), f.lastModified() / 1000L);
            } else if (f.isDirectory() && depth > 0) {
                scanDirectoryFiles(f, list, seenKeys, depth - 1, limit);
            }
        }
    }

    private void loadFilesAsync() {
        runOnIoThread(() -> {
            List<FileItem> list = new ArrayList<>();
            Set<String> seenKeys = new HashSet<>();
            final int maxFiles = 150;

            // 1. Загрузки через MediaStore.Downloads (доступно на Android 10+ без разрешения на галерею)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                queryFileStoreIntoList(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        MediaStore.Downloads.SIZE + " > 0",
                        null,
                        list,
                        seenKeys,
                        maxFiles
                );
            }

            // 2. Прямое сканирование папок Downloads, Documents и Music (включая 1 уровень вложенности)
            String[] targetDirs = new String[] {
                    Environment.DIRECTORY_DOWNLOADS,
                    Environment.DIRECTORY_DOCUMENTS,
                    Environment.DIRECTORY_MUSIC
            };
            for (String dirName : targetDirs) {
                if (list.size() >= maxFiles) break;
                try {
                    scanDirectoryFiles(Environment.getExternalStoragePublicDirectory(dirName), list, seenKeys, 1, maxFiles);
                } catch (Exception ignored) {}
            }

            // 3. Документы и архивы из MediaStore.Files (исключая фото/видео, чтобы они не вытесняли документы)
            if (list.size() < maxFiles) {
                String docSelection = MediaStore.Files.FileColumns.SIZE + " > 0 AND "
                        + MediaStore.Files.FileColumns.MEDIA_TYPE + " = " + MediaStore.Files.FileColumns.MEDIA_TYPE_NONE;
                queryFileStoreIntoList(
                        MediaStore.Files.getContentUri("external"),
                        docSelection,
                        null,
                        list,
                        seenKeys,
                        maxFiles
                );
            }

            Collections.sort(list, (a, b) -> Long.compare(b.date, a.date));
            if (list.size() > maxFiles) {
                list = new ArrayList<>(list.subList(0, maxFiles));
            }
            final List<FileItem> finalList = list;

            runOnUiThread(() -> {
                if (filesAdapter != null) {
                    filesAdapter.setItems(finalList);
                    if (tvFilesEmpty != null) {
                        if (finalList.isEmpty()) {
                            tvFilesEmpty.setText("Нет файлов. Нажмите «Открыть файлы»");
                            tvFilesEmpty.setVisibility(View.VISIBLE);
                        } else {
                            tvFilesEmpty.setVisibility(View.GONE);
                        }
                    }
                }
                if (tvModeFilesLabel != null) {
                    tvModeFilesLabel.setText("Файлы" + (finalList.isEmpty() ? "" : " (" + finalList.size() + ")"));
                }
            });
        });
    }

    private static final int MEM_CACHE_SIZE = (int) (Runtime.getRuntime().maxMemory() / 1024 / 8);
    private final LruCache<String, Bitmap> galleryThumbnailCache = new LruCache<String, Bitmap>(MEM_CACHE_SIZE) {
        @Override
        protected int sizeOf(String key, Bitmap bitmap) {
            return bitmap.getByteCount() / 1024;
        }
    };

    private final ExecutorService galleryThumbnailExecutor = Executors.newFixedThreadPool(4);

    @SuppressWarnings("deprecation")
    private void loadGalleryThumbnailAsync(ImageView imageView, MediaItem item) {
        if (item == null || item.uri == null) return;
        String cacheKey = item.uri.toString();
        if (Objects.equals(cacheKey, imageView.getTag()) && imageView.getDrawable() != null) {
            return;
        }
        imageView.setTag(cacheKey);
        Bitmap cached = galleryThumbnailCache.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            imageView.setImageBitmap(cached);
            return;
        }

        imageView.setImageDrawable(null);

        galleryThumbnailExecutor.execute(() -> {
            Bitmap thumb = null;
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    thumb = getContentResolver().loadThumbnail(item.uri, new Size(220, 220), null);
                } else {
                    if (item.isVideo && item.path != null) {
                        thumb = ThumbnailUtils.createVideoThumbnail(item.path, MediaStore.Images.Thumbnails.MINI_KIND);
                    } else if (item.path != null) {
                        BitmapFactory.Options options = new BitmapFactory.Options();
                        options.inJustDecodeBounds = true;
                        BitmapFactory.decodeFile(item.path, options);
                        options.inSampleSize = calculateInSampleSize(options, 220, 220);
                        options.inJustDecodeBounds = false;
                        thumb = BitmapFactory.decodeFile(item.path, options);
                    }
                }
                if (thumb == null && item.uri != null) {
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inJustDecodeBounds = true;
                    try (InputStream is = getContentResolver().openInputStream(item.uri)) {
                        if (is != null) {
                            BitmapFactory.decodeStream(is, null, options);
                        }
                    }
                    options.inSampleSize = calculateInSampleSize(options, 220, 220);
                    options.inJustDecodeBounds = false;
                    try (InputStream is2 = getContentResolver().openInputStream(item.uri)) {
                        if (is2 != null) {
                            thumb = BitmapFactory.decodeStream(is2, null, options);
                        }
                    }
                }
            } catch (Exception ignored) {}

            if (thumb != null) {
                galleryThumbnailCache.put(cacheKey, thumb);
                final Bitmap finalThumb = thumb;
                runOnUiThread(() -> {
                    if (Objects.equals(cacheKey, imageView.getTag())) {
                        imageView.setImageBitmap(finalThumb);
                    }
                });
            }
        });
    }

    private static int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;
        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;
            while ((halfHeight / inSampleSize) >= reqHeight || (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    private class GalleryGridAdapter extends RecyclerView.Adapter<GalleryGridAdapter.ViewHolder> {
        private List<MediaItem> items = new ArrayList<>();
        private final List<MediaItem> selectedItems = new ArrayList<>();

        GalleryGridAdapter() {
            setHasStableIds(true);
        }

        @Override
        public long getItemId(int position) {
            if (position < 0 || position >= items.size()) return RecyclerView.NO_ID;
            MediaItem item = items.get(position);
            String key = item.uri != null ? item.uri.toString() : (item.path != null ? item.path : String.valueOf(position));
            long h = 0xcbf29ce484222325L;
            for (int i = 0; i < key.length(); i++) {
                h ^= key.charAt(i);
                h *= 0x100000001b3L;
            }
            return h == RecyclerView.NO_ID ? 1L : h;
        }

        void setItems(List<MediaItem> newItems) {
            List<MediaItem> preserved = new ArrayList<>();
            for (MediaItem oldSel : selectedItems) {
                for (MediaItem candidate : newItems) {
                    if ((oldSel.uri != null && oldSel.uri.equals(candidate.uri))
                            || (oldSel.path != null && !oldSel.path.isEmpty() && oldSel.path.equals(candidate.path))) {
                        preserved.add(candidate);
                        break;
                    }
                }
            }
            this.items = new ArrayList<>(newItems);
            selectedItems.clear();
            selectedItems.addAll(preserved);
            notifyDataSetChanged();
            updateConfirmAttachmentButton();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_gallery_media, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position, @NonNull List<Object> payloads) {
            if (!payloads.isEmpty() && position >= 0 && position < items.size()) {
                bindSelectionBadge(holder, items.get(position));
                return;
            }
            super.onBindViewHolder(holder, position, payloads);
        }

        private void bindSelectionBadge(@NonNull ViewHolder holder, @NonNull MediaItem item) {
            boolean isSel = selectedItems.contains(item);
            if (holder.layoutSelectionBadge != null) {
                holder.layoutSelectionBadge.setVisibility(View.VISIBLE);
                if (isSel) {
                    holder.layoutSelectionBadge.setBackgroundResource(R.drawable.bg_circular_mode_active);
                    holder.layoutSelectionBadge.setBackgroundTintList(
                            ColorStateList.valueOf(ColorAccentManager.getCurrentAccentColor(ChatPersonActivity.this))
                    );
                    if (holder.tvSelectionIndex != null) {
                        holder.tvSelectionIndex.setText(String.valueOf(selectedItems.indexOf(item) + 1));
                    }
                } else {
                    holder.layoutSelectionBadge.setBackgroundResource(R.drawable.bg_gallery_check_idle);
                    holder.layoutSelectionBadge.setBackgroundTintList(null);
                    if (holder.tvSelectionIndex != null) {
                        holder.tvSelectionIndex.setText("");
                    }
                }
            }
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            MediaItem item = items.get(position);
            if (item.isVideo) {
                holder.layoutVideoBadge.setVisibility(View.VISIBLE);
                holder.tvVideoDuration.setText(ChatAdapter.normalizeSingleDurationLabel(item.durationStr));
            } else {
                holder.layoutVideoBadge.setVisibility(View.GONE);
            }

            loadGalleryThumbnailAsync(holder.ivGalleryThumbnail, item);
            bindSelectionBadge(holder, item);

            View.OnClickListener openInEditorListener = v -> {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                int pos = holder.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION || pos >= items.size()) return;
                MediaItem clicked = items.get(pos);
                String uriStr = clicked.uri != null ? clicked.uri.toString() : clicked.path;
                openPhotoEditorForUri(
                        uriStr,
                        -1,
                        -1,
                        holder.ivGalleryThumbnail,
                        items,
                        pos,
                        selectedItems,
                        true
                );
            };

            if (holder.flGalleryEditBtn != null) {
                holder.flGalleryEditBtn.setVisibility(View.VISIBLE);
                holder.flGalleryEditBtn.setOnClickListener(openInEditorListener);
            }

            View.OnClickListener toggleSelectListener = v -> {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                int pos = holder.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION || pos >= items.size()) return;
                MediaItem target = items.get(pos);
                setPositionSelected(pos, !selectedItems.contains(target));
            };

            View.OnLongClickListener startDragSelectListener = v -> {
                int pos = holder.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION || galleryDragSelectHelper == null) return false;
                galleryDragSelectHelper.startDragSelection(pos);
                return true;
            };

            if (holder.flSelectionTapTarget != null) {
                holder.flSelectionTapTarget.setOnClickListener(toggleSelectListener);
                holder.flSelectionTapTarget.setOnLongClickListener(startDragSelectListener);
            }

            holder.itemView.setOnClickListener(openInEditorListener);
            holder.itemView.setOnLongClickListener(startDragSelectListener);
        }

        boolean isPositionSelected(int position) {
            if (position < 0 || position >= items.size()) return false;
            return selectedItems.contains(items.get(position));
        }

        boolean setPositionSelected(int position, boolean selected) {
            if (position < 0 || position >= items.size()) return false;
            MediaItem item = items.get(position);
            if (selected) {
                if (!selectedItems.contains(item)) {
                    selectedItems.add(item);
                    notifyItemChanged(position, "sel_badge");
                    updateConfirmAttachmentButton();
                }
                return true;
            } else {
                if (selectedItems.remove(item)) {
                    notifyItemChanged(position, "sel_badge");
                    for (int i = 0; i < items.size(); i++) {
                        if (selectedItems.contains(items.get(i))) {
                            notifyItemChanged(i, "sel_badge");
                        }
                    }
                    updateConfirmAttachmentButton();
                }
                return true;
            }
        }

        int getSelectedCount() {
            return selectedItems.size();
        }

        List<MediaItem> getSelectedItems() {
            return new ArrayList<>(selectedItems);
        }

        void syncSelectedUris(List<String> selectedUriStrs) {
            selectedItems.clear();
            if (selectedUriStrs != null) {
                for (String uStr : selectedUriStrs) {
                    if (uStr == null || uStr.isEmpty()) continue;
                    for (MediaItem candidate : items) {
                        String candUri = candidate.uri != null ? candidate.uri.toString()
                                : (candidate.path != null ? Uri.fromFile(new File(candidate.path)).toString() : "");
                        if (uStr.equals(candUri) || uStr.equals(candidate.path)) {
                            if (!selectedItems.contains(candidate)) {
                                selectedItems.add(candidate);
                            }
                            break;
                        }
                    }
                }
            }
            notifyDataSetChanged();
            updateConfirmAttachmentButton();
        }

        void removeItemByUri(Uri uri, String path) {
            selectedItems.removeIf(mi -> (uri != null && uri.equals(mi.uri)) || (path != null && !path.isEmpty() && path.equals(mi.path)));
            notifyDataSetChanged();
            updateConfirmAttachmentButton();
        }

        void clearSelection() {
            selectedItems.clear();
            notifyItemRangeChanged(0, items.size(), "sel_badge");
            updateConfirmAttachmentButton();
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivGalleryThumbnail;
            View layoutVideoBadge;
            TextView tvVideoDuration;
            View flSelectionTapTarget;
            View layoutSelectionBadge;
            TextView tvSelectionIndex;
            View flGalleryEditBtn;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                ivGalleryThumbnail = itemView.findViewById(R.id.ivGalleryThumbnail);
                layoutVideoBadge = itemView.findViewById(R.id.layoutVideoBadge);
                tvVideoDuration = itemView.findViewById(R.id.tvVideoDuration);
                flSelectionTapTarget = itemView.findViewById(R.id.flSelectionTapTarget);
                layoutSelectionBadge = itemView.findViewById(R.id.layoutSelectionBadge);
                tvSelectionIndex = itemView.findViewById(R.id.tvSelectionIndex);
                flGalleryEditBtn = itemView.findViewById(R.id.flGalleryEditBtn);
            }
        }
    }

    private class FileGridAdapter extends RecyclerView.Adapter<FileGridAdapter.ViewHolder> {
        private List<FileItem> items = new ArrayList<>();
        private final List<FileItem> selectedFileItems = new ArrayList<>();

        void setItems(List<FileItem> newItems) {
            List<FileItem> preserved = new ArrayList<>();
            for (FileItem oldSel : selectedFileItems) {
                for (FileItem candidate : newItems) {
                    if ((oldSel.uri != null && oldSel.uri.equals(candidate.uri))
                            || (oldSel.path != null && !oldSel.path.isEmpty() && oldSel.path.equals(candidate.path))) {
                        preserved.add(candidate);
                        break;
                    }
                }
            }
            this.items = new ArrayList<>(newItems);
            selectedFileItems.clear();
            selectedFileItems.addAll(preserved);
            notifyDataSetChanged();
            updateConfirmAttachmentButton();
        }

        int getSelectedCount() {
            return selectedFileItems.size();
        }

        List<FileItem> getSelectedItems() {
            return new ArrayList<>(selectedFileItems);
        }

        void clearSelection() {
            selectedFileItems.clear();
            notifyDataSetChanged();
            updateConfirmAttachmentButton();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_file_attachment, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position, @NonNull List<Object> payloads) {
            if (!payloads.isEmpty() && position >= 0 && position < items.size()) {
                bindFileSelectionBadge(holder, items.get(position));
                return;
            }
            super.onBindViewHolder(holder, position, payloads);
        }

        private void bindFileSelectionBadge(@NonNull ViewHolder holder, @NonNull FileItem item) {
            boolean isSel = selectedFileItems.contains(item);
            int activeAccent = ColorAccentManager.getCurrentAccentColor(ChatPersonActivity.this);
            if (holder.itemView instanceof com.google.android.material.card.MaterialCardView) {
                com.google.android.material.card.MaterialCardView card = (com.google.android.material.card.MaterialCardView) holder.itemView;
                float density = holder.itemView.getResources().getDisplayMetrics().density;
                if (isSel) {
                    card.setStrokeColor(activeAccent);
                    card.setStrokeWidth(Math.max(2, (int) (2f * density)));
                } else {
                    card.setStrokeColor(ContextCompat.getColor(ChatPersonActivity.this, R.color.prime_divider));
                    card.setStrokeWidth(Math.max(1, (int) density));
                }
            }
            if (holder.layoutSelectionBadge != null) {
                holder.layoutSelectionBadge.setVisibility(View.VISIBLE);
                if (isSel) {
                    holder.layoutSelectionBadge.setBackgroundResource(R.drawable.bg_circular_mode_active);
                    holder.layoutSelectionBadge.setBackgroundTintList(ColorStateList.valueOf(activeAccent));
                    if (holder.tvSelectionIndex != null) {
                        holder.tvSelectionIndex.setText(String.valueOf(selectedFileItems.indexOf(item) + 1));
                    }
                } else {
                    holder.layoutSelectionBadge.setBackgroundResource(R.drawable.bg_gallery_check_idle);
                    holder.layoutSelectionBadge.setBackgroundTintList(null);
                    if (holder.tvSelectionIndex != null) {
                        holder.tvSelectionIndex.setText("");
                    }
                }
            }
        }

        private String extractExtension(String name) {
            if (name == null) return "";
            int dot = name.lastIndexOf('.');
            if (dot < 0 || dot >= name.length() - 1) return "";
            return name.substring(dot + 1).trim().toUpperCase(Locale.US);
        }

        private int resolveBadgeColor(String ext) {
            if ("PDF".equals(ext)) return Color.parseColor("#E11D48");
            if ("DOC".equals(ext) || "DOCX".equals(ext) || "RTF".equals(ext)) return Color.parseColor("#2563EB");
            if ("XLS".equals(ext) || "XLSX".equals(ext) || "CSV".equals(ext)) return Color.parseColor("#059669");
            if ("ZIP".equals(ext) || "RAR".equals(ext) || "7Z".equals(ext) || "TAR".equals(ext) || "GZ".equals(ext)) return Color.parseColor("#D97706");
            if ("APK".equals(ext)) return Color.parseColor("#16A34A");
            if ("MP3".equals(ext) || "WAV".equals(ext) || "FLAC".equals(ext) || "OGG".equals(ext) || "M4A".equals(ext)) return Color.parseColor("#7C3AED");
            return ColorAccentManager.getCurrentAccentColor(ChatPersonActivity.this);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            FileItem item = items.get(position);
            holder.tvFileName.setText(item.name);

            String ext = extractExtension(item.name);
            String sizeText = ChatAdapter.formatFileSize(item.size);
            holder.tvFileSize.setText(ext.isEmpty() ? sizeText : (ext + " • " + sizeText));

            int badgeColor = resolveBadgeColor(ext);
            if (holder.flFileTypeBadge != null) {
                holder.flFileTypeBadge.setBackgroundTintList(ColorStateList.valueOf(ColorUtils.setAlphaComponent(badgeColor, 28)));
            }
            if (holder.tvFileExtBadge != null && holder.ivFileIcon != null) {
                if (!ext.isEmpty() && ext.length() <= 4) {
                    holder.ivFileIcon.setVisibility(View.GONE);
                    holder.tvFileExtBadge.setVisibility(View.VISIBLE);
                    holder.tvFileExtBadge.setText(ext);
                    holder.tvFileExtBadge.setTextColor(badgeColor);
                } else {
                    holder.tvFileExtBadge.setVisibility(View.GONE);
                    holder.ivFileIcon.setVisibility(View.VISIBLE);
                    holder.ivFileIcon.setImageTintList(ColorStateList.valueOf(badgeColor));
                }
            } else if (holder.ivFileIcon != null) {
                holder.ivFileIcon.setImageTintList(ColorStateList.valueOf(badgeColor));
            }

            bindFileSelectionBadge(holder, item);

            View.OnClickListener toggleFileSelectListener = v -> {
                if (item.size > 2 * 1024 * 1024 * 1024L) {
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Превышен лимит размера файла (до 2 ГБ)", null);
                    return;
                }
                v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                int pos = holder.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION || pos >= items.size()) return;
                FileItem target = items.get(pos);
                setPositionSelected(pos, !selectedFileItems.contains(target));
            };

            View.OnLongClickListener startFileDragSelect = v -> {
                int pos = holder.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION || filesDragSelectHelper == null) return false;
                filesDragSelectHelper.startDragSelection(pos);
                return true;
            };

            if (holder.flSelectionTapTarget != null) {
                holder.flSelectionTapTarget.setOnClickListener(toggleFileSelectListener);
                holder.flSelectionTapTarget.setOnLongClickListener(startFileDragSelect);
            }

            holder.itemView.setOnClickListener(v -> {
                if (item.size > 2 * 1024 * 1024 * 1024L) {
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Превышен лимит размера файла (до 2 ГБ)", null);
                    return;
                }
                v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                if (!selectedFileItems.isEmpty()) {
                    toggleFileSelectListener.onClick(v);
                } else {
                    setPendingAttachmentFromFileItems(java.util.Collections.singletonList(item), true);
                }
            });
            holder.itemView.setOnLongClickListener(startFileDragSelect);
        }

        boolean isPositionSelected(int position) {
            if (position < 0 || position >= items.size()) return false;
            return selectedFileItems.contains(items.get(position));
        }

        boolean setPositionSelected(int position, boolean selected) {
            if (position < 0 || position >= items.size()) return false;
            FileItem item = items.get(position);
            if (selected) {
                if (item.size > 2 * 1024 * 1024 * 1024L) {
                    PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Превышен лимит размера файла (до 2 ГБ)", null);
                    return false;
                }
                if (!selectedFileItems.contains(item)) {
                    selectedFileItems.add(item);
                    notifyItemChanged(position, "sel_badge");
                    updateConfirmAttachmentButton();
                }
                return true;
            } else {
                if (selectedFileItems.remove(item)) {
                    notifyItemChanged(position, "sel_badge");
                    for (int i = 0; i < items.size(); i++) {
                        if (selectedFileItems.contains(items.get(i))) {
                            notifyItemChanged(i, "sel_badge");
                        }
                    }
                    updateConfirmAttachmentButton();
                }
                return true;
            }
        }

        void removeItemByUri(Uri uri, String path) {
            selectedFileItems.removeIf(fi -> (uri != null && uri.equals(fi.uri)) || (path != null && !path.isEmpty() && path.equals(fi.path)));
            notifyDataSetChanged();
            updateConfirmAttachmentButton();
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            View flFileTypeBadge;
            ImageView ivFileIcon;
            TextView tvFileExtBadge;
            TextView tvFileName;
            TextView tvFileSize;
            View flSelectionTapTarget;
            View layoutSelectionBadge;
            TextView tvSelectionIndex;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                flFileTypeBadge = itemView.findViewById(R.id.flFileTypeBadge);
                ivFileIcon = itemView.findViewById(R.id.ivFileIcon);
                tvFileExtBadge = itemView.findViewById(R.id.tvFileExtBadge);
                tvFileName = itemView.findViewById(R.id.tvFileName);
                tvFileSize = itemView.findViewById(R.id.tvFileSize);
                flSelectionTapTarget = itemView.findViewById(R.id.flSelectionTapTarget);
                layoutSelectionBadge = itemView.findViewById(R.id.layoutSelectionBadge);
                tvSelectionIndex = itemView.findViewById(R.id.tvSelectionIndex);
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupPullToOpenPersonInfo() {
        layoutPullIndicator = findViewById(R.id.layoutPullIndicator);
        pbPullProgress = findViewById(R.id.pbPullProgress);
        tvPullStatus = findViewById(R.id.tvPullStatus);
        ivPullCheck = findViewById(R.id.ivPullCheck);

        if (rvMessages == null) return;

        rvMessages.setOverScrollMode(View.OVER_SCROLL_NEVER);

        float density = getResources().getDisplayMetrics().density;
        final float touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        final float pullThresholdPx = 130f * density;
        final float maxTranslationPx = 110f * density;
        final boolean[] isSwipeToOpenActive = {false};
        final boolean[] touchStartedInCollageSlider = {false};

        rvMessages.addOnItemTouchListener(new RecyclerView.OnItemTouchListener() {
            @Override
            public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
                boolean isSwipeMode = "swipe".equals(cachedPartnerInfoOpenMode);
                boolean isPartnerInfoEnabled = isSwipeMode || cachedPartnerInfoEnabled;
                if (!isPartnerInfoEnabled) {
                    isPullToOpenActive = false;
                    isSwipeToOpenActive[0] = false;
                    return false;
                }
                int action = e.getActionMasked();
                switch (action) {
                    case MotionEvent.ACTION_DOWN:
                        pullStartY = e.getRawY();
                        pullStartX = e.getRawX();
                        isPullToOpenActive = false;
                        isSwipeToOpenActive[0] = false;
                        stage1HapticTriggered = false;
                        touchStartedInCollageSlider[0] = false;
                        View downChild = rv.findChildViewUnder(e.getX(), e.getY());
                        if (downChild != null && chatAdapter != null) {
                            touchStartedInCollageSlider[0] = chatAdapter.isPointInsideCollageSlider(
                                    rv.getChildViewHolder(downChild), e.getRawX(), e.getRawY()
                            );
                        }
                        break;

                    case MotionEvent.ACTION_MOVE:
                        float dy = e.getRawY() - pullStartY;
                        float dx = e.getRawX() - pullStartX;

                        if (isSwipeMode) {
                            if (!touchStartedInCollageSlider[0] && dx < -touchSlop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                                isSwipeToOpenActive[0] = true;
                                MotionEvent cancelEvent = MotionEvent.obtain(e);
                                cancelEvent.setAction(MotionEvent.ACTION_CANCEL);
                                rv.onTouchEvent(cancelEvent);
                                cancelEvent.recycle();
                                return true;
                            }
                        } else {
                            if (!rv.canScrollVertically(-1) && dy > touchSlop && dy > Math.abs(dx) * 1.2f) {
                                isPullToOpenActive = true;
                                MotionEvent cancelEvent = MotionEvent.obtain(e);
                                cancelEvent.setAction(MotionEvent.ACTION_CANCEL);
                                rv.onTouchEvent(cancelEvent);
                                cancelEvent.recycle();
                                return true;
                            }
                        }
                        break;

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        touchStartedInCollageSlider[0] = false;
                        break;
                }
                return false;
            }

            @Override
            public void onTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
                boolean isSwipeMode = "swipe".equals(cachedPartnerInfoOpenMode);

                if (isSwipeMode) {
                    if (!isSwipeToOpenActive[0]) return;
                    int action = e.getActionMasked();
                    float dx = e.getRawX() - pullStartX;
                    if (dx > 0) dx = 0;

                    float screenWidth = getResources().getDisplayMetrics().widthPixels;
                    float swipeThreshold = screenWidth * 0.35f;

                    switch (action) {
                        case MotionEvent.ACTION_MOVE: {
                            float progress = Math.min(1.0f, Math.abs(dx) / swipeThreshold);
                            updateSwipeRightUi(progress, dx);

                            if (progress >= 0.5f && !stage1HapticTriggered) {
                                stage1HapticTriggered = true;
                                triggerHapticVibration();
                            } else if (progress < 0.5f && stage1HapticTriggered) {
                                stage1HapticTriggered = false;
                            }
                            break;
                        }
                        case MotionEvent.ACTION_UP:
                        case MotionEvent.ACTION_CANCEL: {
                            isSwipeToOpenActive[0] = false;
                            touchStartedInCollageSlider[0] = false;
                            float finalDx = e.getRawX() - pullStartX;
                            float finalProgress = Math.min(1.0f, Math.abs(Math.min(0f, finalDx)) / swipeThreshold);
                            finishSwipeRightGesture(finalProgress);
                            break;
                        }
                    }
                    return;
                }

                if (!cachedPartnerInfoEnabled) {
                    isPullToOpenActive = false;
                    return;
                }
                if (!isPullToOpenActive) return;

                int action = e.getActionMasked();
                float dy = e.getRawY() - pullStartY;
                if (dy < 0) dy = 0;

                switch (action) {
                    case MotionEvent.ACTION_MOVE: {
                        float progress = Math.min(1.0f, dy / pullThresholdPx);
                        if (progress >= 1.0f) progress = 1.0f;
                        float dampenedDistance = Math.min(maxTranslationPx, dy * 0.45f);

                        updatePullUi(progress, dampenedDistance);

                        if (progress >= 0.5f && !stage1HapticTriggered) {
                            stage1HapticTriggered = true;
                            triggerHapticVibration();
                        } else if (progress < 0.5f && stage1HapticTriggered) {
                            stage1HapticTriggered = false;
                        }
                        break;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL: {
                        float finalDy = e.getRawY() - pullStartY;
                        float finalProgress = Math.min(1.0f, Math.max(0f, finalDy) / pullThresholdPx);
                        finishPullGesture(finalProgress);
                        break;
                    }
                }
            }

            @Override
            public void onRequestDisallowInterceptTouchEvent(boolean disallowIntercept) {}
        });

        chatDragSelectHelper = new DragSelectRecyclerTouchHelper(
                this,
                rvMessages,
                new DragSelectRecyclerTouchHelper.Callback() {
                    @Override
                    public int getItemCount() {
                        return chatAdapter != null ? chatAdapter.getItemCount() : 0;
                    }

                    @Override
                    public boolean isSelected(int position) {
                        if (chatAdapter == null) return false;
                        ChatMessage msg = chatAdapter.getMessageAt(position);
                        return chatAdapter.isSelectedInMultiMode(msg);
                    }

                    @Override
                    public boolean setSelected(int position, boolean selected) {
                        return chatAdapter != null && chatAdapter.setMessageSelected(position, selected);
                    }

                    @Override
                    public void onSelectionFinished() {
                        if (chatAdapter != null && chatAdapter.isMultiSelectionMode() && chatAdapter.getSelectedItemsCount() == 0) {
                            exitMultiSelectionMode();
                        }
                    }
                }
        );
        rvMessages.addOnItemTouchListener(chatDragSelectHelper);

        View layoutHeader = findViewById(R.id.layoutHeader);
        if (layoutHeader != null) {
            layoutHeader.setOnTouchListener(new View.OnTouchListener() {
                private float hStartY = 0f;
                private float hStartX = 0f;
                private boolean hDragging = false;

                @Override
                public boolean onTouch(View v, MotionEvent e) {
                    if ("swipe".equals(cachedPartnerInfoOpenMode)) {
                        return false;
                    }
                    if (!cachedPartnerInfoEnabled) {
                        return false;
                    }
                    int action = e.getActionMasked();
                    switch (action) {
                        case MotionEvent.ACTION_DOWN:
                            hStartY = e.getRawY();
                            hStartX = e.getRawX();
                            hDragging = false;
                            stage1HapticTriggered = false;
                            return false;

                        case MotionEvent.ACTION_MOVE: {
                            float dy = e.getRawY() - hStartY;
                            float dx = e.getRawX() - hStartX;

                            if (!hDragging && dy > touchSlop && dy > Math.abs(dx) * 1.2f) {
                                hDragging = true;
                                isPullToOpenActive = true;
                                if (v.getParent() != null) {
                                    v.getParent().requestDisallowInterceptTouchEvent(true);
                                }
                            }

                            if (hDragging) {
                                float progress = Math.min(1.0f, Math.max(0f, dy) / pullThresholdPx);
                                if (progress >= 1.0f) progress = 1.0f;
                                float dampenedDistance = Math.min(maxTranslationPx, Math.max(0f, dy) * 0.45f);

                                updatePullUi(progress, dampenedDistance);

                                if (progress >= 0.5f && !stage1HapticTriggered) {
                                    stage1HapticTriggered = true;
                                    triggerHapticVibration();
                                } else if (progress < 0.5f && stage1HapticTriggered) {
                                    stage1HapticTriggered = false;
                                }

                                return true;
                            }
                            break;
                        }
                        case MotionEvent.ACTION_UP:
                        case MotionEvent.ACTION_CANCEL: {
                            if (hDragging) {
                                float dyUp = e.getRawY() - hStartY;
                                float finalProgress = Math.min(1.0f, Math.max(0f, dyUp) / pullThresholdPx);
                                finishPullGesture(finalProgress);
                                hDragging = false;
                                return true;
                            }
                            break;
                        }
                    }
                    return false;
                }
            });
        }
    }

    private void updatePullUi(float progress, float dampenedDistance) {
        View pullCard = findViewById(R.id.blurPullIndicatorCard);
        if (!cachedPartnerInfoEnabled) {
            if (layoutPullIndicator != null) {
                layoutPullIndicator.setVisibility(View.GONE);
            }
            BlurViewKt.setBlurAutoUpdateSafe(pullCard, false);
            return;
        }

        View layoutHeader = findViewById(R.id.layoutHeader);
        View layoutTopBannersStack = findViewById(R.id.layoutTopBannersStack);
        View floatingDateView = findViewById(R.id.blurFloatingDate);

        if (layoutHeader != null) {
            layoutHeader.setTranslationY(dampenedDistance);
        }
        if (layoutTopBannersStack != null) {
            layoutTopBannersStack.setTranslationY(dampenedDistance);
        }
        if (rvMessages != null) {
            rvMessages.setTranslationY(dampenedDistance);
        }
        if (floatingDateView != null && floatingDateView.getAlpha() > 0) {
            floatingDateView.setTranslationY(dampenedDistance);
        }

        if (layoutPullIndicator != null) {
            if (layoutPullIndicator.getVisibility() != View.VISIBLE) {
                layoutPullIndicator.setVisibility(View.VISIBLE);
                BlurViewKt.setBlurAutoUpdateSafe(pullCard, true);
            }
            layoutPullIndicator.setAlpha(Math.min(1.0f, progress * 1.5f));
            layoutPullIndicator.setTranslationY(dampenedDistance * 0.35f);
        }

        if (pbPullProgress != null) pbPullProgress.setProgress((int) (progress * 100));

        if (tvPullStatus != null) {
            tvPullStatus.setText("Информация о собеседнике");
        }

        if (ivPullCheck != null) {
            ivPullCheck.setVisibility(progress >= 0.85f ? View.VISIBLE : View.GONE);
        }
    }

    private void finishPullGesture(float finalProgress) {
        isPullToOpenActive = false;

        View layoutHeader = findViewById(R.id.layoutHeader);
        View layoutTopBannersStack = findViewById(R.id.layoutTopBannersStack);
        View floatingDateView = findViewById(R.id.blurFloatingDate);
        View pullCard = findViewById(R.id.blurPullIndicatorCard);

        long duration = 220L;
        DecelerateInterpolator interpolator = new DecelerateInterpolator();

        if (layoutHeader != null) {
            layoutHeader.animate().translationY(0).setDuration(duration).setInterpolator(interpolator).start();
        }
        if (layoutTopBannersStack != null) {
            layoutTopBannersStack.animate().translationY(0).setDuration(duration).setInterpolator(interpolator).start();
        }
        if (rvMessages != null) {
            rvMessages.animate().translationY(0).setDuration(duration).setInterpolator(interpolator).start();
        }
        if (floatingDateView != null) {
            floatingDateView.animate().translationY(0).setDuration(duration).setInterpolator(interpolator).start();
        }

        if (layoutPullIndicator != null) {
            layoutPullIndicator.animate()
                    .translationY(0)
                    .alpha(0f)
                    .setDuration(duration)
                    .setInterpolator(interpolator)
                    .withEndAction(() -> {
                        layoutPullIndicator.setVisibility(View.INVISIBLE);
                        BlurViewKt.setBlurAutoUpdateSafe(pullCard, false);
                        if (pbPullProgress != null) pbPullProgress.setProgress(0);
                        if (ivPullCheck != null) ivPullCheck.setVisibility(View.GONE);
                    })
                    .start();
        }

        if (finalProgress >= 0.75f) {
            openPersonInformationActivity();
        }
    }

    private void triggerHapticVibration() {
        View chatRoot = findViewById(R.id.chatRoot);
        if (chatRoot != null) {
            chatRoot.performHapticFeedback(
                    HapticFeedbackConstants.LONG_PRESS,
                    HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
            );
        }
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    @SuppressWarnings("deprecation")
                    Vibrator vibrator = v;
                    vibrator.vibrate(45);
                }
            }
        } catch (Exception ignored) {}
    }

    private void updateSwipeRightUi(float progress, float dx) {
        float density = getResources().getDisplayMetrics().density;
        // Rubber-band resistance translation: moves left up to 80dp
        float dampenedDx = -Math.min(80f * density, Math.abs(dx) * 0.35f);
        float scale = 1.0f - (0.04f * progress);

        View layoutHeader = findViewById(R.id.layoutHeader);
        View layoutTopBannersStack = findViewById(R.id.layoutTopBannersStack);
        View bottomContainer = findViewById(R.id.bottomContainer);
        View floatingDateView = findViewById(R.id.blurFloatingDate);
        View indicator = findViewById(R.id.layoutSwipeRightIndicator);
        ImageView ivIcon = findViewById(R.id.ivSwipeRightIcon);
        ImageView ivCheck = findViewById(R.id.ivSwipeRightCheck);

        if (rvMessages != null) {
            rvMessages.setTranslationX(dampenedDx);
            rvMessages.setScaleX(scale);
            rvMessages.setScaleY(scale);
        }
        if (layoutHeader != null) {
            layoutHeader.setTranslationX(dampenedDx);
            layoutHeader.setScaleX(scale);
            layoutHeader.setScaleY(scale);
        }
        if (layoutTopBannersStack != null) {
            layoutTopBannersStack.setTranslationX(dampenedDx);
            layoutTopBannersStack.setScaleX(scale);
            layoutTopBannersStack.setScaleY(scale);
        }
        if (bottomContainer != null) {
            bottomContainer.setTranslationX(dampenedDx);
            bottomContainer.setScaleX(scale);
            bottomContainer.setScaleY(scale);
        }
        if (floatingDateView != null && floatingDateView.getAlpha() > 0) {
            floatingDateView.setTranslationX(dampenedDx);
        }

        if (indicator != null) {
            if (indicator.getVisibility() != View.VISIBLE) {
                indicator.setVisibility(View.VISIBLE);
                BlurViewKt.setBlurAutoUpdateSafe(indicator, true);
                int accentColor = ColorAccentManager.getCurrentAccentColor(this);
                if (ivIcon != null) {
                    ivIcon.setImageTintList(ColorStateList.valueOf(accentColor));
                }
            }
            indicator.setAlpha(Math.min(1.0f, progress * 1.6f));
            float maxIndicatorShift = 24f * density;
            indicator.setTranslationX((1.0f - progress) * maxIndicatorShift);
        }

        if (ivCheck != null) {
            ivCheck.setVisibility(progress >= 0.70f ? View.VISIBLE : View.GONE);
        }
    }

    private void finishSwipeRightGesture(float finalProgress) {
        View layoutHeader = findViewById(R.id.layoutHeader);
        View layoutTopBannersStack = findViewById(R.id.layoutTopBannersStack);
        View bottomContainer = findViewById(R.id.bottomContainer);
        View floatingDateView = findViewById(R.id.blurFloatingDate);
        View indicator = findViewById(R.id.layoutSwipeRightIndicator);
        ImageView ivCheck = findViewById(R.id.ivSwipeRightCheck);

        long duration = 240L;
        DecelerateInterpolator interpolator = new DecelerateInterpolator(1.5f);

        if (finalProgress >= 0.40f) {
            if (rvMessages != null) {
                rvMessages.animate().translationX(-getResources().getDisplayMetrics().widthPixels * 0.20f)
                        .scaleX(0.96f).scaleY(0.96f).setDuration(duration).setInterpolator(interpolator).start();
            }
            if (layoutHeader != null) {
                layoutHeader.animate().translationX(-getResources().getDisplayMetrics().widthPixels * 0.20f)
                        .scaleX(0.96f).scaleY(0.96f).setDuration(duration).setInterpolator(interpolator).start();
            }
            if (layoutTopBannersStack != null) {
                layoutTopBannersStack.animate().translationX(-getResources().getDisplayMetrics().widthPixels * 0.20f)
                        .scaleX(0.96f).scaleY(0.96f).setDuration(duration).setInterpolator(interpolator).start();
            }
            if (bottomContainer != null) {
                bottomContainer.animate().translationX(-getResources().getDisplayMetrics().widthPixels * 0.20f)
                        .scaleX(0.96f).scaleY(0.96f).setDuration(duration).setInterpolator(interpolator).start();
            }
            if (indicator != null) {
                indicator.animate().alpha(0f).setDuration(160).withEndAction(() -> {
                    indicator.setVisibility(View.GONE);
                    BlurViewKt.setBlurAutoUpdateSafe(indicator, false);
                }).start();
            }

            openPersonInformationActivity();

            if (rvMessages != null) {
                rvMessages.postDelayed(() -> {
                    if (rvMessages != null) {
                        rvMessages.setTranslationX(0f);
                        rvMessages.setScaleX(1f);
                        rvMessages.setScaleY(1f);
                    }
                    if (layoutHeader != null) {
                        layoutHeader.setTranslationX(0f);
                        layoutHeader.setScaleX(1f);
                        layoutHeader.setScaleY(1f);
                    }
                    if (layoutTopBannersStack != null) {
                        layoutTopBannersStack.setTranslationX(0f);
                        layoutTopBannersStack.setScaleX(1f);
                        layoutTopBannersStack.setScaleY(1f);
                    }
                    if (bottomContainer != null) {
                        bottomContainer.setTranslationX(0f);
                        bottomContainer.setScaleX(1f);
                        bottomContainer.setScaleY(1f);
                    }
                    if (floatingDateView != null) {
                        floatingDateView.setTranslationX(0f);
                    }
                }, 400);
            }
        } else {
            if (rvMessages != null) {
                rvMessages.animate().translationX(0f).scaleX(1f).scaleY(1f).setDuration(duration).setInterpolator(interpolator).start();
            }
            if (layoutHeader != null) {
                layoutHeader.animate().translationX(0f).scaleX(1f).scaleY(1f).setDuration(duration).setInterpolator(interpolator).start();
            }
            if (layoutTopBannersStack != null) {
                layoutTopBannersStack.animate().translationX(0f).scaleX(1f).scaleY(1f).setDuration(duration).setInterpolator(interpolator).start();
            }
            if (bottomContainer != null) {
                bottomContainer.animate().translationX(0f).scaleX(1f).scaleY(1f).setDuration(duration).setInterpolator(interpolator).start();
            }
            if (floatingDateView != null) {
                floatingDateView.animate().translationX(0f).setDuration(duration).setInterpolator(interpolator).start();
            }
            if (indicator != null) {
                indicator.animate().alpha(0f).setDuration(duration).setInterpolator(interpolator)
                        .withEndAction(() -> {
                            indicator.setVisibility(View.GONE);
                            BlurViewKt.setBlurAutoUpdateSafe(indicator, false);
                            if (ivCheck != null) ivCheck.setVisibility(View.GONE);
                        }).start();
            }
        }
    }

    private void applyInitialChatHistory(List<ChatMessage> history) {
        if (chatAdapter == null) return;
        if (isNotesChat()) {
            allNotesMessages.clear();
            if (history != null) {
                for (ChatMessage m : history) {
                    if (m != null) {
                        m.setFirstUnread(false);
                        allNotesMessages.add(m);
                    }
                }
            }
            applyNotesFilter();
            if (rvMessages != null && chatAdapter.getItemCount() > 0) {
                if (pendingTargetMessageId != null && !pendingTargetMessageId.isEmpty()) {
                    final String msgIdToJump = pendingTargetMessageId;
                    pendingTargetMessageId = null;
                    rvMessages.post(() -> {
                        jumpToTargetMessage(msgIdToJump, null);
                        maybeClaimBackgroundVideoNote();
                    });
                } else {
                    rvMessages.scrollToPosition(chatAdapter.getItemCount() - 1);
                    maybeClaimBackgroundVideoNote();
                }
            }
            return;
        }
        if (history == null || history.isEmpty()) return;
        boolean foundUnread = false;
        for (ChatMessage m : history) {
            if (!m.isOutgoing() && (m.getMessageStatus() == MessageStatus.NONE || m.getMessageStatus() == MessageStatus.SENT)) {
                if (!foundUnread) {
                    m.setFirstUnread(true);
                    foundUnread = true;
                } else {
                    m.setFirstUnread(false);
                }
            } else {
                m.setFirstUnread(false);
            }
        }
        chatAdapter.setMessages(history);
        if (rvMessages != null && chatAdapter.getItemCount() > 0) {
            if (pendingTargetMessageId != null && !pendingTargetMessageId.isEmpty()) {
                final String msgIdToJump = pendingTargetMessageId;
                pendingTargetMessageId = null;
                rvMessages.post(() -> {
                    jumpToTargetMessage(msgIdToJump, null);
                    maybeClaimBackgroundVideoNote();
                });
            } else {
                rvMessages.scrollToPosition(chatAdapter.getItemCount() - 1);
                maybeClaimBackgroundVideoNote();
            }
        }
    }

    private void maybeClaimBackgroundVideoNote() {
        if (chatAdapter == null || rvMessages == null || isFinishing() || isDestroyed()) return;
        com.messenger.prime.BackgroundVideoNoteState bg = com.messenger.prime.PrimeVideoNoteBackgroundManager.INSTANCE.getState().getValue();
        if (bg == null || bg.getSource() == null) return;
        com.messenger.prime.ActiveMediaSource src = bg.getSource();
        boolean matches = (isNotesChat() && src.isNotes())
                || (deviceAddress != null && !deviceAddress.isEmpty() && deviceAddress.equalsIgnoreCase(src.getDeviceAddress()))
                || (targetUsername != null && !targetUsername.isEmpty() && targetUsername.equalsIgnoreCase(src.getChatName()));
        if (!matches) return;
        String msgId = src.getMessageId();
        int pos = msgId != null ? chatAdapter.findPositionByMessageId(msgId) : -1;
        if (pos < 0) return;
        com.messenger.prime.BackgroundVideoNoteState claimed = com.messenger.prime.PrimeVideoNoteBackgroundManager.INSTANCE.claimForChat(this, msgId);
        if (claimed == null) return;
        rvMessages.scrollToPosition(pos);
        rvMessages.post(() -> {
            if (!isFinishing() && !isDestroyed() && chatAdapter != null && rvMessages != null) {
                chatAdapter.resumeVideoNoteAt(rvMessages, pos, claimed.getPositionMs(), claimed.isPlaying());
            }
        });
    }

    private void updateActionButtonsVisibility(boolean animate) {
        if (isMultiSelectionModeActive()) return;
        if (btnSend == null || btnVoiceVideoNote == null || etMessage == null) return;

        boolean hasText = etMessage.getText() != null && etMessage.getText().toString().trim().length() > 0;
        boolean hasAttachment = currentPendingAttachment != null && currentPendingAttachment.items != null && !currentPendingAttachment.items.isEmpty();
        boolean shouldShowSend = hasText || hasAttachment;

        String trimmedInput = etMessage.getText() != null ? etMessage.getText().toString().trim() : "";
        boolean isPluginCmd = currentPendingAttachment == null
                && !isEditMode
                && trimmedInput.startsWith("/")
                && PluginRuntime.hasMatchingCommand(this, trimmedInput);

        boolean active = isConnectionActive();
        float targetAlpha = active ? 1.0f : 0.4f;
        btnSend.setEnabled((active || isPluginCmd) && shouldShowSend);
        btnSend.setClickable((active || isPluginCmd) && shouldShowSend);
        btnVoiceVideoNote.setEnabled(active && !shouldShowSend);
        btnVoiceVideoNote.setClickable(active && !shouldShowSend);
        if (btnAttach != null) {
            btnAttach.setEnabled(true);
            btnAttach.setClickable(true);
            btnAttach.setAlpha(targetAlpha);
        }

        boolean stateChanged = lastTargetSendButton == null || lastTargetSendButton != shouldShowSend;
        lastTargetSendButton = shouldShowSend;
        boolean allowAnim = animate && stateChanged && !PrimeTransitions.areAnimationsDisabled(this);

        final View showView = shouldShowSend ? btnSend : btnVoiceVideoNote;
        final View hideView = shouldShowSend ? btnVoiceVideoNote : btnSend;

        if (allowAnim) {
            actionButtonsTransitionUntilMs = android.os.SystemClock.uptimeMillis() + 180L;

            hideView.animate().setListener(null).cancel();
            if (hideView.getVisibility() == View.VISIBLE) {
                hideView.animate()
                        .scaleX(0.75f)
                        .scaleY(0.75f)
                        .alpha(0.0f)
                        .setDuration(120)
                        .setInterpolator(new AccelerateInterpolator())
                        .withEndAction(() -> {
                            if (lastTargetSendButton != null && lastTargetSendButton == shouldShowSend) {
                                hideView.setVisibility(View.GONE);
                                hideView.setScaleX(1.0f);
                                hideView.setScaleY(1.0f);
                                hideView.setAlpha(0.0f);
                            }
                        })
                        .start();
            } else {
                hideView.setVisibility(View.GONE);
                hideView.setAlpha(0.0f);
            }

            showView.animate().setListener(null).cancel();
            if (showView.getVisibility() != View.VISIBLE) {
                showView.setScaleX(0.75f);
                showView.setScaleY(0.75f);
                showView.setAlpha(0.0f);
                showView.setVisibility(View.VISIBLE);
            }
            showView.setRotation(0f);
            showView.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .alpha(targetAlpha)
                    .setDuration(140)
                    .setInterpolator(new FastOutSlowInInterpolator())
                    .start();
        } else if (stateChanged || !animate) {
            actionButtonsTransitionUntilMs = 0L;
            hideView.animate().setListener(null).cancel();
            hideView.setVisibility(View.GONE);
            hideView.setScaleX(1.0f);
            hideView.setScaleY(1.0f);
            hideView.setAlpha(0.0f);

            showView.animate().setListener(null).cancel();
            showView.setVisibility(View.VISIBLE);
            showView.setScaleX(1.0f);
            showView.setScaleY(1.0f);
            showView.setRotation(0f);
            showView.setAlpha(targetAlpha);
        } else if (android.os.SystemClock.uptimeMillis() >= actionButtonsTransitionUntilMs) {
            if (hideView.getVisibility() != View.GONE) {
                hideView.animate().setListener(null).cancel();
                hideView.setVisibility(View.GONE);
                hideView.setAlpha(0.0f);
            }
            if (showView.getVisibility() != View.VISIBLE) {
                showView.setVisibility(View.VISIBLE);
            }
            showView.setScaleX(1.0f);
            showView.setScaleY(1.0f);
            showView.setRotation(0f);
            showView.setAlpha(targetAlpha);
        }
        updateFormatButtonVisibility(animate);
    }

    private boolean shouldShowFormatButton() {
        if (isNotesChat()) return true;
        if (etMessage == null || etMessage.getText() == null) return false;
        String text = etMessage.getText().toString();
        if (text.trim().isEmpty()) return false;
        android.text.Layout layout = etMessage.getLayout();
        if (layout != null) {
            return layout.getLineCount() > 3;
        }
        int lineBreaks = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                lineBreaks++;
                if (lineBreaks >= 3) return true;
            }
        }
        return false;
    }

    private void updateFormatButtonVisibility(boolean animate) {
        if (btnFormat == null || etMessage == null) return;

        boolean shouldShowFormat = shouldShowFormatButton();
        boolean allowAnim = animate && !PrimeTransitions.areAnimationsDisabled(this);
        float targetAlpha = isConnectionActive() ? 1.0f : 0.4f;

        if (lastTargetFormatVisible != null && lastTargetFormatVisible == shouldShowFormat) {
            if (shouldShowFormat && btnFormat.getVisibility() == View.VISIBLE && btnFormat.getTag() == null) {
                btnFormat.setAlpha(targetAlpha);
            }
            return;
        }
        lastTargetFormatVisible = shouldShowFormat;

        if (shouldShowFormat) {
            if (btnFormat.getVisibility() != View.VISIBLE || btnFormat.getTag() != null) {
                btnFormat.setVisibility(View.VISIBLE);
                btnFormat.setRotation(0f);
                if (allowAnim) {
                    btnFormat.animate().setListener(null).cancel();
                    btnFormat.setTag(Boolean.TRUE);
                    btnFormat.setScaleX(0.8f);
                    btnFormat.setScaleY(0.8f);
                    btnFormat.setAlpha(0f);
                    btnFormat.animate()
                            .scaleX(1.0f)
                            .scaleY(1.0f)
                            .alpha(targetAlpha)
                            .setDuration(140)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .withEndAction(() -> btnFormat.setTag(null))
                            .start();
                } else {
                    btnFormat.setTag(null);
                    btnFormat.setScaleX(1.0f);
                    btnFormat.setScaleY(1.0f);
                    btnFormat.setAlpha(targetAlpha);
                }
            }
        } else {
            if (btnFormat.getVisibility() == View.VISIBLE) {
                if (allowAnim) {
                    btnFormat.animate().setListener(null).cancel();
                    btnFormat.setTag(Boolean.TRUE);
                    btnFormat.animate()
                            .scaleX(0.8f)
                            .scaleY(0.8f)
                            .alpha(0f)
                            .setDuration(120)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .withEndAction(() -> {
                                btnFormat.setTag(null);
                                btnFormat.setVisibility(View.GONE);
                            })
                            .start();
                } else {
                    btnFormat.setTag(null);
                    btnFormat.setVisibility(View.GONE);
                }
            }
        }
    }

    private void toggleVoiceVideoNoteMode() {
        if (btnVoiceVideoNote == null) return;
        if (!isConnectionActive()) {
            PrimeNotification.show(ChatPersonActivity.this, "Действие недоступно: нет подключения к собеседнику");
            return;
        }
        btnVoiceVideoNote.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);

        isVideoNoteMode = !isVideoNoteMode;
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        sp.edit().putBoolean("chat_media_record_mode_is_video", isVideoNoteMode).apply();

        if (PrimeTransitions.areAnimationsDisabled(this)) {
            btnVoiceVideoNote.setImageResource(isVideoNoteMode ? R.drawable.ic_camera : ColorAccentManager.getMicIconRes(this));
            return;
        }

        btnVoiceVideoNote.animate().setListener(null).cancel();
        btnVoiceVideoNote.animate()
                .scaleX(0.75f)
                .scaleY(0.75f)
                .alpha(0.0f)
                .setDuration(100)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    btnVoiceVideoNote.setImageResource(isVideoNoteMode ? R.drawable.ic_camera : ColorAccentManager.getMicIconRes(this));
                    if (!Boolean.TRUE.equals(lastTargetSendButton)) {
                        btnVoiceVideoNote.animate()
                                .scaleX(1.0f)
                                .scaleY(1.0f)
                                .alpha(isConnectionActive() ? 1.0f : 0.4f)
                                .setDuration(130)
                                .setInterpolator(new FastOutSlowInInterpolator())
                                .start();
                    }
                })
                .start();
    }

    private void initVideoMessageRecorder() {
        FrameLayout layoutVideoRecordOverlay = findViewById(R.id.layoutVideoRecordOverlay);
        FrameLayout viewCameraPreview = findViewById(R.id.viewCameraPreview);
        TextView tvVideoRecordTimer = findViewById(R.id.tvVideoRecordTimer);
        com.messenger.prime.PrimeWaterLoadingView pbVideoRecordTime = findViewById(R.id.pbVideoRecordTime);
        View layoutVideoPreviewControls = findViewById(R.id.layoutVideoPreviewControls);
        ImageButton btnVideoRecordCancel = findViewById(R.id.btnVideoRecordCancel);
        ImageButton btnVideoRecordRetry = findViewById(R.id.btnVideoRecordRetry);
        ImageButton btnVideoRecordSend = findViewById(R.id.btnVideoRecordSend);
        ImageButton btnVideoRecordSettings = findViewById(R.id.btnVideoRecordSettings);
        ImageButton btnVideoRecordStopLocked = findViewById(R.id.btnVideoRecordStopLocked);

        if (layoutVideoRecordOverlay != null && viewCameraPreview != null && btnVoiceVideoNote != null) {
            videoMessageRecorder = new PrimeVideoMessageRecorder(
                this,
                this,
                layoutVideoRecordOverlay,
                viewCameraPreview,
                btnVoiceVideoNote,
                tvVideoRecordTimer,
                pbVideoRecordTime,
                layoutVideoPreviewControls,
                btnVideoRecordCancel,
                btnVideoRecordRetry,
                btnVideoRecordSend,
                btnVideoRecordSettings,
                btnVideoRecordStopLocked,
                new PrimeVideoMessageRecorder.VideoRecordListener() {
                    @Override
                    public void onVideoRecorded(@NonNull File file) {
                        sendVideoNoteFile(file);
                    }

                    @Override
                    public void onVoiceRecorded(@NonNull File file, @NonNull java.util.List<Integer> amplitudes) {
                        sendVoiceMessage(file.getAbsolutePath(), amplitudes);
                    }

                    @Override
                    public void onOpenSettings() {
                        Intent intent = new Intent(ChatPersonActivity.this, SettingsActivity.class);
                        startActivity(intent);
                    }

                    @Override
                    public boolean isVideoMode() {
                        return isVideoNoteMode;
                    }

                    @Override
                    public boolean isConnectionActive() {
                        return ChatPersonActivity.this.isConnectionActive();
                    }

                    @Override
                    public void onRecordingStateChanged(boolean isRecording) {
                        if (videoNoteIslandManager != null) {
                            videoNoteIslandManager.setRecordingActive(isRecording);
                        }
                        if (isRecording) {
                            closeAttachmentPanel();
                            stopAllVideoNotePlayback();
                            sendActivityState("RECORDING_VIDEO_NOTE");
                        } else {
                            sendActivityState("IDLE");
                            updateActionButtonsVisibility(false);
                        }
                        updateBackCallbackState();
                    }
                }
            );
        }
    }

    private void sendVideoNoteFile(File file) {
        if (file == null || !file.exists()) return;

        if (isRecipientVersionBelow64()) {
            sendUpdateTextToRecipient();
            return;
        }

        runOnUiThread(this::stopAllVideoNotePlayback);

        SharedPreferences sharedPrefs = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        String shape = sharedPrefs.getString("video_message_shape", null);
        if (shape == null || shape.isEmpty()) {
            int radiusPercent = sharedPrefs.getInt("video_message_corner_radius", 50);
            shape = String.valueOf(radiusPercent);
        }
        final String finalShapeTag = shape;

        File storageDir = new File(getFilesDir(), "video_notes");
        if (!storageDir.exists()) storageDir.mkdirs();

        String fileName = "vn_" + System.currentTimeMillis() + "_" + finalShapeTag + ".mp4";
        File permFile = new File(storageDir, fileName);

        try {
            java.nio.file.Files.copy(file.toPath(), permFile.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Log.e(TAG, "Error copying video note file", e);
            return;
        }

        runOnIoThread(() -> {
            try {
                String durationStr = "00:00";
                android.media.MediaMetadataRetriever retriever = null;
                try {
                    retriever = new android.media.MediaMetadataRetriever();
                    retriever.setDataSource(permFile.getAbsolutePath());
                    String timeStr = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
                    if (timeStr != null) {
                        long durationMs = Long.parseLong(timeStr);
                        long sec = (durationMs / 1000) % 60;
                        long min = (durationMs / (1000 * 60)) % 60;
                        durationStr = String.format(Locale.US, "%02d:%02d", min, sec);
                    }
                } catch (Exception ignored) {
                } finally {
                    if (retriever != null) {
                        try { retriever.release(); } catch (Exception ignored) {}
                    }
                }

                Uri fileUri = Uri.fromFile(permFile);
                PendingAttachmentItem pendingItem = new PendingAttachmentItem(
                    fileUri,
                    permFile.getAbsolutePath(),
                    permFile.getName(),
                    permFile.length(),
                    true,
                    false,
                    ChatMessage.MessageType.VIDEO,
                    null,
                    durationStr
                );
                sendVideoOrFile(pendingItem, "VIDEO_NOTE:" + finalShapeTag);
            } catch (Exception e) {
                Log.e(TAG, "Error sending video note", e);
            }
        });
    }

    private void initVideoNotePlaybackManagers() {
        eightbitlab.com.blurview.BlurView layoutVideoNoteIsland = findViewById(R.id.layoutVideoNoteIsland);
        if (layoutVideoNoteIsland != null) {
            videoNoteIslandManager = new com.messenger.prime.VideoNoteIslandManager(
                layoutVideoNoteIsland,
                findViewById(R.id.btnVideoIslandPlayPause),
                findViewById(R.id.tvVideoIslandSenderName),
                findViewById(R.id.pbVideoIslandProgress),
                findViewById(R.id.tvVideoIslandDuration),
                findViewById(R.id.btnVideoIslandSpeed),
                findViewById(R.id.btnVideoIslandClose)
            );
        }

        FrameLayout layoutVideoNoteFloatingPip = findViewById(R.id.layoutVideoNoteFloatingPip);
        com.messenger.prime.TextureVideoView vvFloatingPip = findViewById(R.id.vvFloatingPip);
        if (layoutVideoNoteFloatingPip != null && vvFloatingPip != null) {
            floatingPipManager = new com.messenger.prime.FloatingPipManager(
                layoutVideoNoteFloatingPip,
                vvFloatingPip,
                () -> {
                    if (chatAdapter != null) {
                        chatAdapter.stopCurrentlyPlayingVideoNote();
                    }
                    if (videoNoteIslandManager != null) {
                        videoNoteIslandManager.hideIsland();
                    }
                    return kotlin.Unit.INSTANCE;
                },
                () -> {
                    if (chatAdapter != null && rvMessages != null) {
                        int pos = chatAdapter.getCurrentlyPlayingPosition();
                        if (pos != -1) {
                            rvMessages.smoothScrollToPosition(pos);
                        }
                    }
                    return kotlin.Unit.INSTANCE;
                }
            );
        }

        videoNoteMediaSessionManager = new com.messenger.prime.VideoNoteMediaSessionManager(
            getApplicationContext(),
            new com.messenger.prime.VideoNoteMediaSessionManager.OnMediaSessionActionListener() {
                @Override
                public void onMediaPlay() {
                    handleVideoNotePlayPauseToggle();
                }

                @Override
                public void onMediaPause() {
                    handleVideoNotePlayPauseToggle();
                }

                @Override
                public void onMediaStop() {
                    stopAllVideoNotePlayback();
                }

                @Override
                public void onMediaSeekTo(long positionMs) {
                    runOnUiThread(() -> {
                        if (floatingPipManager != null && floatingPipManager.isShowing()) {
                            floatingPipManager.seekTo((int) positionMs);
                        } else if (chatAdapter != null && rvMessages != null) {
                            chatAdapter.seekActiveVideoNote(rvMessages, (int) positionMs);
                        }
                        if (videoNoteMediaSessionManager != null) {
                            float spd = videoNoteIslandManager != null ? videoNoteIslandManager.getCurrentSpeed(ChatPersonActivity.this) : 1f;
                            boolean playing = floatingPipManager != null && floatingPipManager.isShowing()
                                    ? floatingPipManager.isPlaying()
                                    : true;
                            videoNoteMediaSessionManager.updatePlaybackState(playing, positionMs, playing ? spd : 0f);
                        }
                    });
                }
            }
        );

        if (videoNoteIslandManager != null) {
            videoNoteIslandManager.setOnPlayPauseClickListener(() -> {
                if (PrimeMediaPlaybackService.Companion.getCurrentVoiceMessageId() != null) {
                    Intent intent = new Intent(ChatPersonActivity.this, PrimeMediaPlaybackService.class);
                    intent.setAction("TOGGLE_VOICE");
                    startService(intent);
                } else {
                    handleVideoNotePlayPauseToggle();
                }
                return kotlin.Unit.INSTANCE;
            });

            videoNoteIslandManager.setOnSpeedClickListener(speed -> {
                if (PrimeMediaPlaybackService.Companion.getCurrentVoiceMessageId() != null) {
                    Intent intent = new Intent(ChatPersonActivity.this, PrimeMediaPlaybackService.class);
                    intent.setAction("SET_SPEED");
                    intent.putExtra("EXTRA_SPEED", speed);
                    startService(intent);
                }
                if (floatingPipManager != null && floatingPipManager.isShowing()) {
                    floatingPipManager.setSpeed(speed);
                } else if (chatAdapter != null && rvMessages != null) {
                    int activePos = chatAdapter.getCurrentlyPlayingPosition();
                    if (activePos != -1) {
                        RecyclerView.ViewHolder holder = rvMessages.findViewHolderForAdapterPosition(activePos);
                        if (holder != null && holder.itemView != null) {
                            com.messenger.prime.TextureVideoView vv = holder.itemView.findViewById(R.id.vvVideoNotePlayer);
                            if (vv != null) {
                                vv.setSpeed(speed);
                            }
                        }
                    }
                }
                if (videoNoteMediaSessionManager != null && chatAdapter != null && chatAdapter.getCurrentlyPlayingPosition() != -1) {
                    int activePos = chatAdapter.getCurrentlyPlayingPosition();
                    int curMs = 0;
                    boolean playing = false;
                    if (floatingPipManager != null && floatingPipManager.isShowing()) {
                        curMs = floatingPipManager.getCurrentPosition();
                        playing = floatingPipManager.isPlaying();
                    } else if (rvMessages != null) {
                        RecyclerView.ViewHolder holder = rvMessages.findViewHolderForAdapterPosition(activePos);
                        if (holder != null && holder.itemView != null) {
                            com.messenger.prime.TextureVideoView vv = holder.itemView.findViewById(R.id.vvVideoNotePlayer);
                            if (vv != null) {
                                curMs = vv.getCurrentPosition();
                                playing = vv.isPlaying();
                            }
                        }
                    }
                    videoNoteMediaSessionManager.updatePlaybackState(playing, curMs, playing ? speed : 0f);
                }
                return kotlin.Unit.INSTANCE;
            });

            videoNoteIslandManager.setOnCloseClickListener(() -> {
                if (PrimeMediaPlaybackService.Companion.getCurrentVoiceMessageId() != null) {
                    Intent intent = new Intent(ChatPersonActivity.this, PrimeMediaPlaybackService.class);
                    intent.setAction("STOP_VOICE");
                    startService(intent);
                }
                stopAllVideoNotePlayback();
                return kotlin.Unit.INSTANCE;
            });
        }

        if (chatAdapter != null) {
            chatAdapter.setOnVideoNotePlaybackListener(new ChatAdapter.OnVideoNotePlaybackListener() {
                @Override
                public void onVideoNoteStarted(ChatMessage message, android.media.MediaPlayer mp, String shape, int position) {
                    try {
                        if (PrimeMusicManager.INSTANCE.isPlaying() || PrimeMusicManager.INSTANCE.getCurrentTrack() != null) {
                            PrimeMusicManager.INSTANCE.stopAndReleasePlayer(ChatPersonActivity.this);
                        }
                    } catch (Exception ignored) {}
                    try {
                        if (PrimeMediaPlaybackService.Companion.getCurrentVoiceMessageId() != null) {
                            Intent stopVoice = new Intent(ChatPersonActivity.this, PrimeMediaPlaybackService.class);
                            stopVoice.setAction("STOP_VOICE");
                            startService(stopVoice);
                        }
                    } catch (Exception ignored) {}
                    try {
                        com.messenger.prime.PrimeVideoNoteBackgroundManager.stop(ChatPersonActivity.this);
                    } catch (Exception ignored) {}
                    if (layoutMusicSection != null && layoutMusicSection.getVisibility() == View.VISIBLE) {
                        layoutMusicSection.setVisibility(View.GONE);
                    }
                    if (layoutMusicIsland != null && layoutMusicIsland.getVisibility() == View.VISIBLE) {
                        hideMusicIslandWithAnimation();
                    }

                    if (videoNoteIslandManager != null) {
                        videoNoteIslandManager.showIsland(formatDisplayName(message.getSenderLogin()).toString(), mp != null ? mp.getDuration() : 0);
                        videoNoteIslandManager.updatePlayPauseIcon(true);
                    }
                    if (videoNoteMediaSessionManager != null) {
                        com.messenger.prime.ActiveMediaSource src = new com.messenger.prime.ActiveMediaSource(
                                isNotesChat() ? "Заметки" : (targetUsername != null ? targetUsername : ""),
                                isNotesChat() ? "notes_chat_item" : (deviceAddress != null ? deviceAddress : ""),
                                isNotesChat(),
                                message.getMessageId()
                        );
                        videoNoteMediaSessionManager.startMediaSession(
                                formatDisplayName(message.getSenderLogin()).toString(),
                                message.getImagePath(),
                                mp != null ? mp.getDuration() : 0,
                                true,
                                src
                        );
                    }
                    startIslandProgressLoop();
                }

                @Override
                public void onVideoNoteStopped(ChatMessage message) {
                    stopAllVideoNotePlayback();
                }

                @Override
                public void onVideoNotePlayStateChanged(ChatMessage message, boolean isPlaying) {
                    if (videoNoteIslandManager != null) {
                        videoNoteIslandManager.updatePlayPauseIcon(isPlaying);
                    }
                    if (videoNoteMediaSessionManager != null && rvMessages != null && chatAdapter != null) {
                        int activePos = chatAdapter.getCurrentlyPlayingPosition();
                        int curMs = 0;
                        if (activePos != -1) {
                            RecyclerView.ViewHolder holder = rvMessages.findViewHolderForAdapterPosition(activePos);
                            if (holder != null) {
                                com.messenger.prime.TextureVideoView vv = holder.itemView.findViewById(R.id.vvVideoNotePlayer);
                                if (vv != null) curMs = vv.getCurrentPosition();
                            }
                        }
                        float spd = videoNoteIslandManager != null ? videoNoteIslandManager.getCurrentSpeed(ChatPersonActivity.this) : 1f;
                        videoNoteMediaSessionManager.updatePlaybackState(isPlaying, curMs, isPlaying ? spd : 0f);
                    }
                }

                @Override
                public void onVideoNotePositionChanged(ChatMessage message, int currentMs, int durationMs) {
                    if (videoNoteIslandManager != null) {
                        videoNoteIslandManager.updateProgressUI(currentMs, durationMs);
                    }
                }

                @Override
                public void onPlayNextVideoNote(int nextPosition) {
                    runOnUiThread(() -> {
                        if (rvMessages == null || chatAdapter == null || isFinishing() || isDestroyed()) return;
                        boolean alreadyCompletelyVisible = false;
                        if (rvMessages.getLayoutManager() instanceof LinearLayoutManager) {
                            LinearLayoutManager lm = (LinearLayoutManager) rvMessages.getLayoutManager();
                            int firstFull = lm.findFirstCompletelyVisibleItemPosition();
                            int lastFull = lm.findLastCompletelyVisibleItemPosition();
                            alreadyCompletelyVisible = firstFull != RecyclerView.NO_POSITION &&
                                    nextPosition >= firstFull && nextPosition <= lastFull;
                        }
                        if (!alreadyCompletelyVisible) {
                            rvMessages.smoothScrollToPosition(nextPosition);
                        }
                        final int[] retries = {0};
                        Runnable triggerNext = new Runnable() {
                            @Override
                            public void run() {
                                if (rvMessages == null || chatAdapter == null || isFinishing() || isDestroyed()) return;
                                if (chatAdapter.getCurrentlyPlayingPosition() != -1) return;
                                RecyclerView.ViewHolder holder = rvMessages.findViewHolderForAdapterPosition(nextPosition);
                                if (holder != null && holder.itemView != null) {
                                    View vnContainer = holder.itemView.findViewById(R.id.layoutVideoNoteContainer);
                                    if (vnContainer != null) {
                                        vnContainer.performClick();
                                        return;
                                    }
                                }
                                if (retries[0]++ < 6) {
                                    rvMessages.postDelayed(this, 100);
                                } else {
                                    stopAllVideoNotePlayback();
                                }
                            }
                        };
                        rvMessages.postDelayed(triggerNext, alreadyCompletelyVisible ? 90L : 200L);
                    });
                }
            });
        }

        if (rvMessages != null && rvMessages.getLayoutManager() instanceof LinearLayoutManager) {
            rvMessages.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                    super.onScrolled(recyclerView, dx, dy);
                    if (chatAdapter == null) return;

                    ChatMessage activeMsg = chatAdapter.getCurrentlyPlayingVideoNote();
                    int activePos = chatAdapter.getCurrentlyPlayingPosition();
                    if (activeMsg != null && activePos != -1) {
                        LinearLayoutManager lm = (LinearLayoutManager) recyclerView.getLayoutManager();
                        int firstVisible = lm.findFirstVisibleItemPosition();
                        int lastVisible = lm.findLastVisibleItemPosition();

                        String shape = activeMsg.getVideoNoteShapeTag();

                        if (activePos < firstVisible || activePos > lastVisible) {
                            if (floatingPipManager != null && activeMsg.getImagePath() != null && !floatingPipManager.isShowing()) {
                                int currentMs = 0;
                                RecyclerView.ViewHolder holder = rvMessages.findViewHolderForAdapterPosition(activePos);
                                if (holder != null && holder.itemView != null) {
                                    com.messenger.prime.TextureVideoView vv = holder.itemView.findViewById(R.id.vvVideoNotePlayer);
                                    if (vv != null) currentMs = vv.getCurrentPosition();
                                }
                                floatingPipManager.showPip(activeMsg.getImagePath(), shape, currentMs);
                            }
                        } else {
                            if (floatingPipManager != null && floatingPipManager.isShowing()) {
                                int pipMs = floatingPipManager.hidePipForReturn();
                                if (chatAdapter != null) {
                                    chatAdapter.syncVideoNoteTimestamp(rvMessages, activePos, pipMs);
                                }
                            }
                        }
                    }
                }
            });
        }
    }

    private void handleVideoNotePlayPauseToggle() {
        if (floatingPipManager != null && floatingPipManager.isShowing()) {
            if (floatingPipManager.isPlaying()) {
                floatingPipManager.pause();
                if (videoNoteIslandManager != null) videoNoteIslandManager.updatePlayPauseIcon(false);
                if (videoNoteMediaSessionManager != null) videoNoteMediaSessionManager.updatePlaybackState(false, floatingPipManager.getCurrentPosition(), 0f);
            } else {
                floatingPipManager.start();
                if (videoNoteIslandManager != null) videoNoteIslandManager.updatePlayPauseIcon(true);
                float spd = videoNoteIslandManager != null ? videoNoteIslandManager.getCurrentSpeed(this) : 1f;
                if (videoNoteMediaSessionManager != null) videoNoteMediaSessionManager.updatePlaybackState(true, floatingPipManager.getCurrentPosition(), spd);
            }
        } else if (chatAdapter != null) {
            int activePos = chatAdapter.getCurrentlyPlayingPosition();
            if (activePos != -1 && rvMessages != null) {
                RecyclerView.ViewHolder holder = rvMessages.findViewHolderForAdapterPosition(activePos);
                if (holder != null && holder.itemView != null) {
                    com.messenger.prime.TextureVideoView vv = holder.itemView.findViewById(R.id.vvVideoNotePlayer);
                    if (vv != null) {
                        if (vv.isPlaying()) {
                            chatAdapter.setActiveVideoNotePlaying(rvMessages, false);
                            if (videoNoteIslandManager != null) videoNoteIslandManager.updatePlayPauseIcon(false);
                            if (videoNoteMediaSessionManager != null) videoNoteMediaSessionManager.updatePlaybackState(false, vv.getCurrentPosition(), 0f);
                        } else {
                            chatAdapter.setActiveVideoNotePlaying(rvMessages, true);
                            if (videoNoteIslandManager != null) videoNoteIslandManager.updatePlayPauseIcon(true);
                            float spd = videoNoteIslandManager != null ? videoNoteIslandManager.getCurrentSpeed(this) : 1f;
                            if (videoNoteMediaSessionManager != null) videoNoteMediaSessionManager.updatePlaybackState(true, vv.getCurrentPosition(), spd);
                        }
                    }
                }
            }
        }
    }

    private final Handler islandProgressHandler = new Handler(Looper.getMainLooper());
    private Runnable islandProgressRunnable = null;

    private void startIslandProgressLoop() {
        stopIslandProgressLoop();
        islandProgressRunnable = new Runnable() {
            @Override
            public void run() {
                if (chatAdapter != null) {
                    int activePos = chatAdapter.getCurrentlyPlayingPosition();
                    if (activePos != -1) {
                        int curMs = 0;
                        int durMs = 0;

                        boolean isScrubbingOnNote = false;
                        if (floatingPipManager != null && floatingPipManager.isShowing()) {
                            curMs = floatingPipManager.getCurrentPosition();
                        } else if (rvMessages != null) {
                            RecyclerView.ViewHolder holder = rvMessages.findViewHolderForAdapterPosition(activePos);
                            if (holder != null && holder.itemView != null) {
                                com.messenger.prime.TextureVideoView vv = holder.itemView.findViewById(R.id.vvVideoNotePlayer);
                                com.messenger.prime.PrimeWaterLoadingView pb = holder.itemView.findViewById(R.id.pbVideoNoteFrameProgress);
                                isScrubbingOnNote = pb != null && pb.isScrubbing();
                                if (vv != null) {
                                    curMs = vv.getCurrentPosition();
                                    durMs = vv.getDuration();
                                }
                            }
                        }

                        if (videoNoteIslandManager != null && !isScrubbingOnNote) {
                            videoNoteIslandManager.updateProgressUI(curMs, durMs);
                        }
                        islandProgressHandler.postDelayed(this, 100);
                        return;
                    }
                }
                stopIslandProgressLoop();
            }
        };
        islandProgressHandler.post(islandProgressRunnable);
    }

    private void stopIslandProgressLoop() {
        if (islandProgressRunnable != null) {
            islandProgressHandler.removeCallbacks(islandProgressRunnable);
            islandProgressRunnable = null;
        }
    }

    private void stopAllVideoNotePlayback() {
        stopIslandProgressLoop();
        if (chatAdapter != null) {
            chatAdapter.stopCurrentlyPlayingVideoNote();
        }
        if (videoNoteIslandManager != null) {
            videoNoteIslandManager.hideIsland();
        }
        if (floatingPipManager != null) {
            floatingPipManager.dismissPip();
        }
        if (videoNoteMediaSessionManager != null) {
            videoNoteMediaSessionManager.stopMediaSession();
        }
    }

    private void setupSwipeToDismiss(View barView, Runnable onDismiss) {
        if (barView == null) return;
        final float[] touchStartX = {0f};
        final float[] touchStartY = {0f};
        final boolean[] isSwiping = {false};
        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();

        barView.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    touchStartX[0] = event.getRawX();
                    touchStartY[0] = event.getRawY();
                    isSwiping[0] = false;
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    return true;

                case MotionEvent.ACTION_MOVE:
                    float dx = event.getRawX() - touchStartX[0];
                    float dy = event.getRawY() - touchStartY[0];

                    if (!isSwiping[0] && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
                        isSwiping[0] = true;
                    }

                    if (isSwiping[0]) {
                        v.setTranslationX(dx);
                        v.setAlpha(1.0f - Math.min(1.0f, Math.abs(dx) / (v.getWidth() * 0.8f)));
                        return true;
                    }
                    break;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (isSwiping[0]) {
                        float finalDx = event.getRawX() - touchStartX[0];
                        float threshold = v.getWidth() * 0.35f;

                        if (Math.abs(finalDx) > threshold) {
                            float targetX = finalDx > 0 ? v.getWidth() * 1.2f : -v.getWidth() * 1.2f;
                            v.animate()
                                    .translationX(targetX)
                                    .alpha(0f)
                                    .setDuration(180L)
                                    .withEndAction(() -> {
                                        v.setTranslationX(0f);
                                        v.setAlpha(1f);
                                        if (onDismiss != null) onDismiss.run();
                                    })
                                    .start();
                        } else {
                            v.animate()
                                    .translationX(0f)
                                    .alpha(1.0f)
                                    .setDuration(180L)
                                    .start();
                        }
                        return true;
                    } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                        v.performClick();
                        return true;
                    }
                    break;
            }
            return false;
        });
    }

    // =========================================================================
    // Notes («Заметки») UI, Filters, Checklists, Empty State, Export
    // =========================================================================

    private void setupNotesUi() {
        boolean isNotes = isNotesChat();
        View layoutHeaderInfo = findViewById(R.id.layoutHeaderInfoIsland);
        View spacerNotes = findViewById(R.id.spacerHeaderNotes);
        View layoutHeaderNotes = findViewById(R.id.layoutHeaderNotesIsland);
        View hsvFilterBar = findViewById(R.id.hsvNotesFilterBar);

        if (isNotes) {
            if (layoutHeaderInfo != null && !isMultiSelectionModeActive()) {
                layoutHeaderInfo.setVisibility(View.GONE);
            }
            if (spacerNotes != null && !isMultiSelectionModeActive()) {
                spacerNotes.setVisibility(View.VISIBLE);
            }
            if (layoutHeaderNotes != null && !isMultiSelectionModeActive()) {
                layoutHeaderNotes.setVisibility(View.VISIBLE);
            }
            if (layoutHeaderNotes != null) {
                layoutHeaderNotes.setOnClickListener(v -> showNotesMenu(v));
            }
            View btnNotesMenu = findViewById(R.id.btnNotesMenu);
            if (btnNotesMenu != null) {
                btnNotesMenu.setClickable(true);
                btnNotesMenu.setEnabled(true);
                btnNotesMenu.setOnClickListener(v -> showNotesMenu(v));
            }
            if (hsvFilterBar != null) {
                hsvFilterBar.setVisibility(View.VISIBLE);
            }
            setupNotesFilterBar();
            for (eightbitlab.com.blurview.BlurView chipBlur : notesFilterBlurViews.values()) {
                BlurViewKt.setBlurAutoUpdateSafe(chipBlur, true);
            }
            setupNotesEmptyState();
            updateNotesEmptyState();
            if (etMessage != null) {
                etMessage.setHint("Создать заметку...");
            }
            updateFormatButtonVisibility(false);
        } else {
            if (layoutHeaderInfo != null) {
                layoutHeaderInfo.setVisibility(View.VISIBLE);
            }
            if (spacerNotes != null) {
                spacerNotes.setVisibility(View.GONE);
            }
            if (layoutHeaderNotes != null) {
                layoutHeaderNotes.setVisibility(View.GONE);
            }
            if (hsvFilterBar != null) {
                hsvFilterBar.setVisibility(View.GONE);
            }
            for (eightbitlab.com.blurview.BlurView chipBlur : notesFilterBlurViews.values()) {
                BlurViewKt.setBlurAutoUpdateSafe(chipBlur, false);
            }
            if (layoutNotesEmptyState != null) {
                layoutNotesEmptyState.setVisibility(View.GONE);
                BlurViewKt.setBlurAutoUpdateSafe(layoutNotesEmptyState, false);
            }
        }
    }

    private void setupNotesFilterBar() {
        LinearLayout container = findViewById(R.id.layoutNotesFilterChips);
        if (container == null) return;
        if (notesFilterChipViews.size() == NotesHelper.NotesFilter.values().length
                && notesFilterBlurViews.size() == NotesHelper.NotesFilter.values().length
                && container.getChildCount() > 0) {
            refreshNotesFilterChips();
            return;
        }
        container.removeAllViews();
        notesFilterChipViews.clear();
        notesFilterBlurViews.clear();

        float density = getResources().getDisplayMetrics().density;
        float cornerRadius = 18f * density;

        ViewGroup rootView = getWindow().getDecorView().findViewById(android.R.id.content);
        if (rootView == null) rootView = (ViewGroup) getWindow().getDecorView();
        Drawable windowBg = getWindow().getDecorView().getBackground();
        if (windowBg == null || (windowBg instanceof ColorDrawable && ((ColorDrawable) windowBg).getColor() == Color.TRANSPARENT)) {
            windowBg = ContextCompat.getDrawable(this, R.color.prime_base);
        }
        int accentColor = ColorAccentManager.getCurrentAccentColor(this);
        int strokeColor = ContextCompat.getColor(this, R.color.chat_island_stroke);

        NotesHelper.NotesFilter[] filters = NotesHelper.NotesFilter.values();
        for (int i = 0; i < filters.length; i++) {
            final NotesHelper.NotesFilter filter = filters[i];

            eightbitlab.com.blurview.BlurView chipBlur = new eightbitlab.com.blurview.BlurView(this);
            chipBlur.setMinimumHeight((int) (36 * density));
            chipBlur.setClickable(true);
            chipBlur.setFocusable(true);
            chipBlur.setElevation(0f);

            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(cornerRadius);
            bg.setColor(Color.TRANSPARENT);
            bg.setStroke((int) Math.max(1f, density), strokeColor);
            chipBlur.setBackground(bg);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            if (i > 0) {
                lp.setMarginStart((int) (8 * density));
            }
            chipBlur.setLayoutParams(lp);

            TextView chipText = new TextView(this);
            chipText.setText(filter.getLabel());
            chipText.setTextSize(12f);
            chipText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chipText.setGravity(Gravity.CENTER);
            chipText.setSingleLine(true);
            chipText.setPadding((int) (14 * density), (int) (7 * density), (int) (14 * density), (int) (7 * density));
            FrameLayout.LayoutParams textLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER
            );
            chipBlur.addView(chipText, textLp);

            UIExtensionsKt.addBounceTouchEffect(chipBlur);
            chipBlur.setOnClickListener(v -> {
                if (activeNotesFilter != filter) {
                    activeNotesFilter = filter;
                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    refreshNotesFilterChips();
                    applyNotesFilter();
                } else if (filter != NotesHelper.NotesFilter.ALL) {
                    activeNotesFilter = NotesHelper.NotesFilter.ALL;
                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    refreshNotesFilterChips();
                    applyNotesFilter();
                }
            });

            container.addView(chipBlur);

            boolean selected = filter == activeNotesFilter;
            Integer initialTint = selected ? ColorUtils.setAlphaComponent(accentColor, 204) : null;
            chipBlur.setBlurAutoUpdate(false);
            chipBlur.setBlurEnabled(false);
            bg.setColor(initialTint != null ? initialTint : BlurViewKt.getLowRamBlurFallbackColor(this));
            chipBlur.setBackground(bg);

            notesFilterBlurViews.put(filter, chipBlur);
            notesFilterChipViews.put(filter, chipText);
        }
        refreshNotesFilterChips();
    }

    private void refreshNotesFilterChips() {
        if (notesFilterChipViews.isEmpty()) return;
        float density = getResources().getDisplayMetrics().density;
        float cornerRadius = 18f * density;
        int accentColor = ColorAccentManager.getCurrentAccentColor(this);
        int onAccentColor = ColorAccentManager.getOnAccentColor(accentColor);
        int strokeColor = ContextCompat.getColor(this, R.color.chat_island_stroke);
        int textPrimary = ContextCompat.getColor(this, R.color.prime_text_primary);
        int blurLevel = BlurViewKt.getBlurIntensity(this);
        Set<String> pinnedIds = getNotesPinnedIdSet();

        ViewGroup rootView = getWindow().getDecorView().findViewById(android.R.id.content);
        if (rootView == null) rootView = (ViewGroup) getWindow().getDecorView();
        Drawable windowBg = getWindow().getDecorView().getBackground();
        if (windowBg == null || (windowBg instanceof ColorDrawable && ((ColorDrawable) windowBg).getColor() == Color.TRANSPARENT)) {
            windowBg = ContextCompat.getDrawable(this, R.color.prime_base);
        }

        for (java.util.Map.Entry<NotesHelper.NotesFilter, TextView> entry : notesFilterChipViews.entrySet()) {
            NotesHelper.NotesFilter filter = entry.getKey();
            TextView chipText = entry.getValue();
            eightbitlab.com.blurview.BlurView chipBlur = notesFilterBlurViews.get(filter);
            if (chipText == null) continue;

            int count = 0;
            if (filter == NotesHelper.NotesFilter.ALL) {
                count = allNotesMessages.size();
            } else {
                for (ChatMessage msg : allNotesMessages) {
                    if (NotesHelper.matchesFilter(msg, filter, pinnedIds)) {
                        count++;
                    }
                }
            }
            String label = count > 0 ? filter.getLabel() + " · " + count : filter.getLabel();
            chipText.setText(label);

            boolean selected = filter == activeNotesFilter;
            chipText.setTextColor(selected ? onAccentColor : textPrimary);

            if (chipBlur != null) {
                Drawable currentBg = chipBlur.getBackground();
                GradientDrawable bg = (currentBg instanceof GradientDrawable)
                        ? (GradientDrawable) currentBg.mutate()
                        : new GradientDrawable();
                bg.setShape(GradientDrawable.RECTANGLE);
                bg.setCornerRadius(cornerRadius);
                if (selected) {
                    bg.setStroke((int) Math.max(1f, density), ColorUtils.setAlphaComponent(accentColor, 235));
                } else {
                    bg.setStroke((int) Math.max(1f, density), strokeColor);
                }
                chipBlur.setBackground(bg);

                Integer desiredTint = selected ? ColorUtils.setAlphaComponent(accentColor, 204) : null;
                chipBlur.setBlurAutoUpdate(false);
                chipBlur.setBlurEnabled(false);
                bg.setColor(desiredTint != null ? desiredTint : BlurViewKt.getLowRamBlurFallbackColor(this));
                chipBlur.setBackground(bg);
            }
        }
    }

    private void applyNotesFilter() {
        if (chatAdapter == null || !isNotesChat()) return;
        Set<String> pinnedIds = getNotesPinnedIdSet();
        List<ChatMessage> filtered;
        if (activeNotesFilter == NotesHelper.NotesFilter.ALL) {
            filtered = new ArrayList<>(allNotesMessages);
        } else {
            filtered = new ArrayList<>();
            for (ChatMessage msg : allNotesMessages) {
                if (NotesHelper.matchesFilter(msg, activeNotesFilter, pinnedIds)) {
                    filtered.add(msg);
                }
            }
        }
        chatAdapter.setMessages(filtered);
        refreshNotesFilterChips();
        updateNotesEmptyState();
    }

    private void setupNotesEmptyState() {
        layoutNotesEmptyState = findViewById(R.id.layoutNotesEmptyState);
        if (layoutNotesEmptyState == null) return;
        ivNotesEmptyIcon = findViewById(R.id.ivNotesEmptyIcon);
        tvNotesEmptyTitle = findViewById(R.id.tvNotesEmptyTitle);
        tvNotesEmptySubtitle = findViewById(R.id.tvNotesEmptySubtitle);
        layoutNotesEmptyActions = findViewById(R.id.layoutNotesEmptyActions);
        btnNotesEmptyResetFilter = findViewById(R.id.btnNotesEmptyResetFilter);

        View btnChecklist = findViewById(R.id.btnNotesEmptyChecklist);
        if (btnChecklist != null) {
            UIExtensionsKt.addBounceTouchEffect(btnChecklist);
            btnChecklist.setOnClickListener(v -> openAttachmentPanelForMode(3));
        }
        View btnRich = findViewById(R.id.btnNotesEmptyRich);
        if (btnRich != null) {
            UIExtensionsKt.addBounceTouchEffect(btnRich);
            btnRich.setOnClickListener(v -> openRichEditor(etMessage != null ? etMessage.getText().toString() : ""));
        }
        View btnAttachEmpty = findViewById(R.id.btnNotesEmptyAttach);
        if (btnAttachEmpty != null) {
            UIExtensionsKt.addBounceTouchEffect(btnAttachEmpty);
            btnAttachEmpty.setOnClickListener(v -> openAttachmentPanel());
        }
        if (btnNotesEmptyResetFilter != null) {
            UIExtensionsKt.addBounceTouchEffect(btnNotesEmptyResetFilter);
            btnNotesEmptyResetFilter.setOnClickListener(v -> {
                activeNotesFilter = NotesHelper.NotesFilter.ALL;
                refreshNotesFilterChips();
                applyNotesFilter();
            });
        }
        styleNotesEmptyState();
    }

    private void styleNotesEmptyState() {
        if (layoutNotesEmptyState == null) return;
        float density = getResources().getDisplayMetrics().density;
        int accentColor = ColorAccentManager.getCurrentAccentColor(this);
        int onAccentColor = ColorAccentManager.getOnAccentColor(accentColor);

        View badge = findViewById(R.id.flNotesEmptyBadge);
        if (badge != null) {
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setShape(GradientDrawable.RECTANGLE);
            badgeBg.setCornerRadius(14f * density);
            badgeBg.setColor(ColorUtils.setAlphaComponent(accentColor, 34));
            badge.setBackground(badgeBg);
        }
        if (ivNotesEmptyIcon != null) {
            ivNotesEmptyIcon.setImageTintList(ColorStateList.valueOf(accentColor));
        }

        int[] iconIds = new int[]{R.id.ivNotesEmptyChecklist, R.id.ivNotesEmptyRich, R.id.ivNotesEmptyAttach};
        for (int id : iconIds) {
            ImageView iv = findViewById(id);
            if (iv != null) iv.setImageTintList(ColorStateList.valueOf(accentColor));
        }

        if (btnNotesEmptyResetFilter != null) {
            btnNotesEmptyResetFilter.setBackgroundTintList(ColorStateList.valueOf(accentColor));
            btnNotesEmptyResetFilter.setTextColor(onAccentColor);
        }
    }

    private void updateNotesEmptyState() {
        if (layoutNotesEmptyState == null) return;
        if (!isNotesChat()) {
            layoutNotesEmptyState.setVisibility(View.GONE);
            BlurViewKt.setBlurAutoUpdateSafe(layoutNotesEmptyState, false);
            return;
        }
        boolean isAdapterEmpty = chatAdapter == null || chatAdapter.getItemCount() == 0;
        if (!isAdapterEmpty) {
            layoutNotesEmptyState.setVisibility(View.GONE);
            BlurViewKt.setBlurAutoUpdateSafe(layoutNotesEmptyState, false);
            return;
        }

        boolean isFilteredEmpty = activeNotesFilter != NotesHelper.NotesFilter.ALL && !allNotesMessages.isEmpty();
        if (ivNotesEmptyIcon != null) {
            ivNotesEmptyIcon.setImageResource(isFilteredEmpty ? R.drawable.ic_search : R.drawable.ic_book);
        }
        if (tvNotesEmptyTitle != null) {
            tvNotesEmptyTitle.setText(isFilteredEmpty ? "Нет заметок в разделе" : "Личные заметки");
        }
        if (tvNotesEmptySubtitle != null) {
            tvNotesEmptySubtitle.setText(isFilteredEmpty
                    ? "В категории «" + activeNotesFilter.getLabel() + "» пока нет записей"
                    : "Мысли, списки задач, ссылки и файлы — всегда под рукой без сети");
        }
        if (layoutNotesEmptyActions != null) {
            layoutNotesEmptyActions.setVisibility(isFilteredEmpty ? View.GONE : View.VISIBLE);
        }
        if (btnNotesEmptyResetFilter != null) {
            btnNotesEmptyResetFilter.setVisibility(isFilteredEmpty ? View.VISIBLE : View.GONE);
        }
        layoutNotesEmptyState.setVisibility(View.VISIBLE);
        BlurViewKt.setBlurAutoUpdateSafe(layoutNotesEmptyState, true);
    }

    private void openRichEditor(String initialContent) {
        Intent intent = new Intent(this, RichEditorActivity.class);
        if (initialContent != null) {
            intent.putExtra(RichEditorActivity.EXTRA_CONTENT, initialContent);
        }
        if (btnFormat != null && btnFormat.isAttachedToWindow()) {
            int[] loc = new int[2];
            btnFormat.getLocationOnScreen(loc);
            intent.putExtra(
                    RichEditorActivity.EXTRA_ORIGIN_RECT,
                    new int[]{loc[0], loc[1], loc[0] + btnFormat.getWidth(), loc[1] + btnFormat.getHeight()}
            );
        }
        setOpeningSubActivity(true);
        richEditorLauncher.launch(intent);
    }

    private void showChecklistCreatorDialog() {
        openAttachmentPanelForMode(3);
    }

    private void exportNotes() {
        List<ChatMessage> snapshot = !allNotesMessages.isEmpty()
                ? new ArrayList<>(allNotesMessages)
                : ChatHistoryManager.loadMessages(this, NotesHelper.NOTES_CANONICAL_NAME);
        if (snapshot == null || snapshot.isEmpty()) {
            PrimeNotification.INSTANCE.show(this, "Заметок пока нет", null);
            return;
        }
        runOnIoThread(() -> {
            try {
                String markdown = NotesHelper.buildExportDocument(snapshot);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
                File exportFile = new File(getCacheDir(), "Prime_Notes_" + stamp + ".md");
                try (FileOutputStream fos = new FileOutputStream(exportFile)) {
                    fos.write(markdown.getBytes(StandardCharsets.UTF_8));
                    fos.flush();
                }
                Uri uri = FileProvider.getUriForFile(
                        ChatPersonActivity.this,
                        getPackageName() + ".fileprovider",
                        exportFile
                );
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Intent shareIntent = new Intent(Intent.ACTION_SEND);
                    shareIntent.setType("text/markdown");
                    shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Заметки — Prime Messenger");
                    shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
                    shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    setOpeningSubActivity(true);
                    startActivity(Intent.createChooser(shareIntent, "Экспорт заметок"));
                });
            } catch (Throwable t) {
                Log.e(TAG, "Failed to export notes", t);
                runOnUiThread(() -> PrimeNotification.INSTANCE.show(ChatPersonActivity.this, "Не удалось экспортировать заметки", null));
            }
        });
    }

    private void syncNotesMessageTextInMemory(String msgId, String updatedText) {
        if (!isNotesChat() || msgId == null || updatedText == null) return;
        for (ChatMessage m : allNotesMessages) {
            if (m != null && msgId.equals(m.getMessageId())) {
                m.setText(updatedText);
                break;
            }
        }
        refreshNotesFilterChips();
    }

    private void upsertNotesMessageInMemory(ChatMessage editedMessage) {
        if (!isNotesChat() || editedMessage == null || editedMessage.getMessageId() == null) return;
        String cleanId = editedMessage.getMessageId().trim();
        boolean replaced = false;
        for (int i = 0; i < allNotesMessages.size(); i++) {
            ChatMessage m = allNotesMessages.get(i);
            if (m != null && m.getMessageId() != null && cleanId.equals(m.getMessageId().trim())) {
                allNotesMessages.set(i, editedMessage);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            allNotesMessages.add(editedMessage);
        }
        refreshNotesFilterChips();
        if (activeNotesFilter != NotesHelper.NotesFilter.ALL) {
            applyNotesFilter();
        }
    }

    private void removeNotesMessageFromMemoryById(String msgId) {
        if (!isNotesChat() || msgId == null) return;
        for (int i = allNotesMessages.size() - 1; i >= 0; i--) {
            ChatMessage m = allNotesMessages.get(i);
            if (m != null && msgId.equals(m.getMessageId())) {
                allNotesMessages.remove(i);
            }
        }
        refreshNotesFilterChips();
        updateNotesEmptyState();
    }

    private ChatMessage getLastEffectiveChatMessage() {
        if (isNotesChat()) {
            return allNotesMessages.isEmpty() ? null : allNotesMessages.get(allNotesMessages.size() - 1);
        }
        if (chatAdapter == null || chatAdapter.getMessages() == null || chatAdapter.getMessages().isEmpty()) {
            return null;
        }
        List<ChatMessage> list = chatAdapter.getMessages();
        return list.get(list.size() - 1);
    }

    private Set<String> getNotesPinnedIdSet() {
        Set<String> ids = new HashSet<>();
        List<ChatHistoryManager.PinnedMessageItem> pinned = ChatHistoryManager.getPinnedMessages(this, targetUsername, deviceAddress);
        if (pinned != null) {
            for (ChatHistoryManager.PinnedMessageItem item : pinned) {
                if (item != null && item.id != null && !item.id.isEmpty()) {
                    ids.add(item.id);
                }
            }
        }
        return ids;
    }
}



