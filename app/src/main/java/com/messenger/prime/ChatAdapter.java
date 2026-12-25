package com.messenger.prime;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.util.LruCache;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.VideoView;
import android.widget.Toast;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DiffUtil;
import com.bumptech.glide.Glide;
import java.util.HashMap;
import java.util.Objects;
import java.util.Set;
import java.util.LinkedHashSet;
import android.content.res.Configuration;
import eightbitlab.com.blurview.BlurView;
import com.google.android.material.shape.ShapeAppearanceModel;

import android.media.ThumbnailUtils;
import android.os.Build;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.BackgroundColorSpan;
import android.text.style.ClickableSpan;
import android.text.style.StyleSpan;
import android.text.style.URLSpan;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.Log;
import android.util.Size;
import android.view.ActionMode;
import android.view.Menu;
import android.view.MenuItem;

import androidx.activity.ComponentActivity;
import androidx.core.content.FileProvider;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Patterns;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.GestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import android.webkit.WebView;
import android.graphics.drawable.ColorDrawable;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.VideoView;
import com.google.android.material.imageview.ShapeableImageView;
import java.io.File;
import java.io.InputStream;
import java.util.Map;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_INCOMING = 1;
    private static final int VIEW_TYPE_OUTGOING = 2;

    public interface OnStickerPackClickListener {
        void onStickerPackClicked(String packId, String packName);
    }
    private OnStickerPackClickListener stickerPackClickListener;

    public void setOnStickerPackClickListener(OnStickerPackClickListener listener) {
        this.stickerPackClickListener = listener;
    }

    public interface OnMessageLongClickListener {
        void onMessageLongClick(ChatMessage message, int position);
    }

    public interface OnMessageActionListener {
        void onEditMessage(ChatMessage message, int position);
        void onDeleteMessage(ChatMessage message, int position);
        void onQuickReaction(ChatMessage message, String reaction, int position);
        void onReplyMessage(ChatMessage message, int position);
        default void onReplyToAttachment(ChatMessage message, int attachmentIndex, int position) {
            onReplyMessage(message, position);
        }
        void onReplyToSelectedText(ChatMessage message, String selectedText, int position);
        void onForwardMessage(ChatMessage message, int position);
        void onPinMessage(ChatMessage message, int position);
        void onUnpinMessage(ChatMessage message, int position);
        void onShowPinnedBar();
        void onSelectMessage(ChatMessage message, int position);
        void onSelectionChanged(int selectedCount);
        void onExpandReactions(ChatMessage message, View anchorView, int position);
        void onJumpToMessage(String messageId);
        void onJumpToMessage(String messageId, String quotedText);
        default void onJumpToMessage(String messageId, String quotedText, int attachmentIndex) {
            onJumpToMessage(messageId, quotedText);
        }
        void onCancelSending(ChatMessage message, int position);
        void onRetryMessage(ChatMessage message, int position);
        default void onSaveAttachment(ChatMessage message, int attachmentIndex) {}
        default void onShareAttachment(ChatMessage message, int attachmentIndex) {}
        default void onChecklistItemToggled(ChatMessage message, String updatedText, int position) {}
        default void onHashtagClicked(String tag) {}
        default boolean onStartMessageDragSelection(int position) { return false; }
    }

    public ChatAdapter() {
        setHasStableIds(true);
    }

    private List<ChatMessage> messages = new ArrayList<>();
    private OnMessageLongClickListener longClickListener;
    private OnMessageActionListener actionListener;
    private String localUsername = "";
    private String targetUsername = "";
    private String sourceDeviceAddress = "";
    private boolean isConnectionActive = false;
    private long lastHashtagClickMs = 0L;

    public void setTargetUsername(String targetUsername) {
        this.targetUsername = targetUsername;
    }

    public void setSourceChatInfo(String chatName, String deviceAddress) {
        if (chatName != null) {
            this.targetUsername = chatName;
        }
        this.sourceDeviceAddress = deviceAddress != null ? deviceAddress : "";
    }

    private com.messenger.prime.ActiveMediaSource buildMediaSource(String messageId) {
        boolean notes = isNotesChat();
        String chatName = notes ? "Заметки" : (targetUsername != null ? targetUsername : "");
        String devAddr = notes ? "notes_chat_item" : (sourceDeviceAddress != null ? sourceDeviceAddress : "");
        if (chatName.isEmpty() && devAddr.isEmpty()) return null;
        return new com.messenger.prime.ActiveMediaSource(chatName, devAddr, notes, messageId);
    }

    public boolean isNotesChat() {
        return targetUsername != null && (
                "Заметки".equalsIgnoreCase(targetUsername) ||
                "notes_chat_item".equalsIgnoreCase(targetUsername) ||
                "Заметки (Избранное)".equalsIgnoreCase(targetUsername) ||
                "Notes".equalsIgnoreCase(targetUsername) ||
                "Избранное".equalsIgnoreCase(targetUsername)
        );
    }

    private final Set<String> selectedMessageIds = new java.util.LinkedHashSet<>();
    private final Map<String, Set<Integer>> selectedAttachmentsMap = new java.util.LinkedHashMap<>();
    private boolean isMultiSelectionMode = false;

    public static final class SingleSelectionTarget {
        public final ChatMessage message;
        public final int attachmentIndex;

        public SingleSelectionTarget(ChatMessage message, int attachmentIndex) {
            this.message = message;
            this.attachmentIndex = attachmentIndex;
        }
    }

    public boolean isMultiSelectionMode() {
        return isMultiSelectionMode;
    }

    public void setMultiSelectionMode(boolean enabled) {
        if (this.isMultiSelectionMode != enabled) {
            this.isMultiSelectionMode = enabled;
            if (!enabled) {
                selectedMessageIds.clear();
                selectedAttachmentsMap.clear();
            }
            if (!messages.isEmpty()) {
                notifyItemRangeChanged(0, messages.size(), "SELECTION_CHANGE");
            }
        }
    }

    public Set<String> getSelectedMessageIds() {
        return new java.util.LinkedHashSet<>(selectedMessageIds);
    }

    public Set<Integer> getSelectedAttachmentIndices(String messageId) {
        if (messageId == null) return java.util.Collections.emptySet();
        Set<Integer> s = selectedAttachmentsMap.get(messageId);
        return s != null ? new java.util.LinkedHashSet<>(s) : java.util.Collections.emptySet();
    }

    public boolean hasSelectedAttachments(String messageId) {
        if (messageId == null) return false;
        Set<Integer> s = selectedAttachmentsMap.get(messageId);
        return s != null && !s.isEmpty();
    }

    public boolean isAttachmentSelected(ChatMessage message, int attachmentIndex) {
        if (!isMultiSelectionMode || message == null || message.getMessageId() == null || attachmentIndex < 0) {
            return false;
        }
        String id = message.getMessageId();
        if (selectedMessageIds.contains(id)) {
            return true;
        }
        Set<Integer> s = selectedAttachmentsMap.get(id);
        return s != null && s.contains(attachmentIndex);
    }

    public int getSelectedItemsCount() {
        int total = selectedMessageIds.size();
        for (Set<Integer> s : selectedAttachmentsMap.values()) {
            if (s != null) total += s.size();
        }
        return total;
    }

    public boolean hasIncomingSelection() {
        if (messages == null) return false;
        for (ChatMessage m : messages) {
            if (m == null || m.getMessageId() == null) continue;
            String id = m.getMessageId();
            if ((selectedMessageIds.contains(id) || hasSelectedAttachments(id)) && !m.isOutgoing()) {
                return true;
            }
        }
        return false;
    }

    public SingleSelectionTarget getSingleSelectionTarget() {
        if (!isMultiSelectionMode || getSelectedItemsCount() != 1 || messages == null) {
            return null;
        }
        for (ChatMessage m : messages) {
            if (m == null || m.getMessageId() == null) continue;
            String id = m.getMessageId();
            if (selectedMessageIds.contains(id)) {
                return new SingleSelectionTarget(m, -1);
            }
            Set<Integer> s = selectedAttachmentsMap.get(id);
            if (s != null && s.size() == 1) {
                int idx = s.iterator().next();
                return new SingleSelectionTarget(m, idx);
            }
        }
        return null;
    }

    public List<ChatMessage> getSelectedMessages() {
        List<ChatMessage> list = new ArrayList<>();
        for (ChatMessage m : messages) {
            if (m != null && m.getMessageId() != null) {
                String id = m.getMessageId();
                if (selectedMessageIds.contains(id) || hasSelectedAttachments(id)) {
                    list.add(m);
                }
            }
        }
        return list;
    }

    public List<ChatMessage> getSelectedMessagesForActions() {
        List<ChatMessage> list = new ArrayList<>();
        for (ChatMessage m : messages) {
            if (m == null || m.getMessageId() == null) continue;
            String id = m.getMessageId();
            if (selectedMessageIds.contains(id)) {
                list.add(m);
                continue;
            }
            Set<Integer> chosenSet = selectedAttachmentsMap.get(id);
            if (chosenSet == null || chosenSet.isEmpty()) continue;

            List<ChatMessage.MediaItem> allItems = m.getMediaItems();
            if (allItems == null || allItems.isEmpty()) {
                list.add(m);
                continue;
            }
            int[] orderedIndices = MultiMediaLayoutHelper.filterIndicesInOrder(allItems.size(), chosenSet);
            if (orderedIndices.length == 0) continue;

            if (orderedIndices.length == allItems.size()) {
                list.add(m);
            } else if (orderedIndices.length == 1) {
                ChatMessage.MediaItem only = allItems.get(orderedIndices[0]);
                ChatMessage proj = new ChatMessage("", m.getTime(), m.getSenderLogin(), m.isOutgoing(), null, m.getTimestamp(), only.path, m.getMessageId());
                proj.setMessageType(only.isVideo ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE);
                proj.setVideoDuration(only.durationStr);
                list.add(proj);
            } else {
                List<ChatMessage.MediaItem> sub = new ArrayList<>(orderedIndices.length);
                for (int idx : orderedIndices) {
                    sub.add(allItems.get(idx));
                }
                ChatMessage proj = new ChatMessage("", m.getTime(), m.getSenderLogin(), m.isOutgoing(), null, m.getTimestamp(), null, m.getMessageId());
                proj.setMediaItems(sub);
                proj.setMultiMediaStyle(MultiMediaLayoutHelper.resolveMultiLayoutStyle(m.getMultiMediaStyle(), sub.size()));
                list.add(proj);
            }
        }
        return list;
    }

    public void toggleAttachmentSelection(ChatMessage message, int attachmentIndex) {
        if (message == null || message.getMessageId() == null) return;
        List<ChatMessage.MediaItem> items = message.getMediaItems();
        if (items == null || items.size() <= 1 || attachmentIndex < 0 || attachmentIndex >= items.size()) {
            toggleMessageSelection(message);
            return;
        }
        String id = message.getMessageId();
        int pos = findPositionByMessageId(id);

        if (selectedMessageIds.contains(id)) {
            selectedMessageIds.remove(id);
            Set<Integer> expanded = new java.util.LinkedHashSet<>();
            for (int i = 0; i < items.size(); i++) {
                if (i != attachmentIndex) {
                    expanded.add(i);
                }
            }
            if (!expanded.isEmpty()) {
                selectedAttachmentsMap.put(id, expanded);
            }
        } else {
            Set<Integer> set = selectedAttachmentsMap.get(id);
            if (set == null) {
                set = new java.util.LinkedHashSet<>();
                selectedAttachmentsMap.put(id, set);
            }
            if (set.contains(attachmentIndex)) {
                set.remove(attachmentIndex);
                if (set.isEmpty()) {
                    selectedAttachmentsMap.remove(id);
                }
            } else {
                set.add(attachmentIndex);
            }
        }

        int count = getSelectedItemsCount();
        if (count == 0) {
            setMultiSelectionMode(false);
            if (actionListener != null) {
                actionListener.onSelectionChanged(0);
            }
        } else {
            if (pos != -1) {
                notifyItemChanged(pos, "SELECTION_CHANGE");
            } else {
                notifyDataSetChanged();
            }
            if (actionListener != null) {
                actionListener.onSelectionChanged(count);
            }
        }
    }

    public void toggleMessageSelection(ChatMessage message) {
        if (message == null || message.getMessageId() == null) return;
        String id = message.getMessageId();
        int pos = findPositionByMessageId(id);
        if (selectedMessageIds.contains(id)) {
            selectedMessageIds.remove(id);
        } else {
            selectedAttachmentsMap.remove(id);
            selectedMessageIds.add(id);
        }
        int count = getSelectedItemsCount();
        if (count == 0) {
            setMultiSelectionMode(false);
            if (actionListener != null) {
                actionListener.onSelectionChanged(0);
            }
        } else {
            if (pos != -1) {
                notifyItemChanged(pos, "SELECTION_CHANGE");
            } else {
                notifyDataSetChanged();
            }
            if (actionListener != null) {
                actionListener.onSelectionChanged(count);
            }
        }
    }

    public boolean setMessageSelected(int position, boolean selected) {
        if (messages == null || position < 0 || position >= messages.size()) return false;
        ChatMessage message = messages.get(position);
        if (message == null || message.getMessageId() == null) return false;
        String id = message.getMessageId();
        boolean currentlySelected = selectedMessageIds.contains(id);
        boolean hadPartial = selectedAttachmentsMap.containsKey(id);
        if (currentlySelected == selected && !hadPartial) {
            return true;
        }
        if (selected) {
            selectedAttachmentsMap.remove(id);
            selectedMessageIds.add(id);
        } else {
            selectedMessageIds.remove(id);
            selectedAttachmentsMap.remove(id);
        }
        notifyItemChanged(position, "SELECTION_CHANGE");
        if (actionListener != null) {
            int count = getSelectedItemsCount();
            if (count > 0) {
                actionListener.onSelectionChanged(count);
            }
        }
        return true;
    }

    private void handleMultiModeLongPress(View anchor, ChatMessage message, int fallbackPosition) {
        int pos = resolveCurrentAdapterPosition(anchor, message, fallbackPosition);
        if (actionListener != null && pos >= 0 && actionListener.onStartMessageDragSelection(pos)) {
            return;
        }
        toggleMessageSelection(message);
    }

    private final Set<String> dragInitialSelectedIds = new java.util.HashSet<>();

    public void startDragSelection(int startPos) {
        dragInitialSelectedIds.clear();
        dragInitialSelectedIds.addAll(selectedMessageIds);
    }

    public boolean updateDragSelectionRange(int startPos, int currentPos, boolean isSelecting) {
        if (messages == null || messages.isEmpty()) return false;
        int min = Math.max(0, Math.min(startPos, currentPos));
        int max = Math.min(messages.size() - 1, Math.max(startPos, currentPos));

        boolean changedAny = false;
        if (!isMultiSelectionMode) {
            isMultiSelectionMode = true;
        }

        for (int i = 0; i < messages.size(); i++) {
            ChatMessage msg = messages.get(i);
            if (msg == null || msg.getMessageId() == null) continue;
            String id = msg.getMessageId();

            boolean wasInitiallySelected = dragInitialSelectedIds.contains(id);
            boolean shouldBeSelected;

            if (i >= min && i <= max) {
                shouldBeSelected = isSelecting;
            } else {
                shouldBeSelected = wasInitiallySelected;
            }

            boolean isCurrentlySelected = selectedMessageIds.contains(id);
            boolean hadPartial = selectedAttachmentsMap.containsKey(id);
            if (shouldBeSelected != isCurrentlySelected || (i >= min && i <= max && hadPartial)) {
                if (shouldBeSelected) {
                    selectedAttachmentsMap.remove(id);
                    selectedMessageIds.add(id);
                } else {
                    selectedMessageIds.remove(id);
                    if (i >= min && i <= max) {
                        selectedAttachmentsMap.remove(id);
                    }
                }
                notifyItemChanged(i, "SELECTION_CHANGE");
                changedAny = true;
            }
        }

        if (changedAny && actionListener != null) {
            actionListener.onSelectionChanged(getSelectedItemsCount());
        }
        return changedAny;
    }

    public void clearSelection() {
        boolean hadAny = isMultiSelectionMode || !selectedMessageIds.isEmpty() || !selectedAttachmentsMap.isEmpty();
        selectedMessageIds.clear();
        selectedAttachmentsMap.clear();
        isMultiSelectionMode = false;
        if (hadAny && !messages.isEmpty()) {
            notifyItemRangeChanged(0, messages.size(), "SELECTION_CHANGE");
        }
        if (actionListener != null) {
            actionListener.onSelectionChanged(0);
        }
    }
    private boolean isScrolling = false;

    private float cachedDensity = -1f;
    private int cachedBubblePercent = 50;
    private float cachedBubbleRadiusPx = 0f;
    private float cachedTailRadiusPx = 0f;
    private boolean cachedIsDark = false;
    private int cachedAccentColor = 0;
    private int cachedOnAccentColor = Color.WHITE;
    private int cachedOnAccentSecondary = 0xB8FFFFFF;
    private int cachedOnAccentOverlay = 0x26FFFFFF;
    private int cachedIncomingTextPrimary = 0xFF1E293B;
    private int cachedIncomingTextSecondary = 0xFF64748B;
    private int cachedIncomingCardBg = 0xFFF1F5F9;
    private int cachedOutgoingBtnBg = Color.WHITE;
    private int cachedOutgoingBtnIcon = 0xFF0F172A;
    private int cachedOutgoingCardStroke = 0x38FFFFFF;
    private int cachedIncomingCardStroke = 0x2A3B82F6;
    private int cachedVideoNoteSizeDp = 180;
    private String cachedCurrentUser = "";
    private ChatBubbleStyleManager.BubbleStyleConfig cachedBubbleConfig = new ChatBubbleStyleManager.BubbleStyleConfig();
    private ChatBubbleStyleManager.BubblePalette cachedOutgoingPalette = null;
    private ChatBubbleStyleManager.BubblePalette cachedIncomingPalette = null;
    private String cachedAppearanceKey = null;

    static final class BubbleViewRefs {
        final View layoutDateHeader;
        final FrameLayout layoutVideoNoteContainer;
        final ImageView ivVideoNoteImage;
        final com.messenger.prime.TextureVideoView vvVideoNotePlayer;
        final com.messenger.prime.PrimeWaterLoadingView pbVideoNoteFrameProgress;
        final ImageView ivVideoNotePlayIcon;
        final TextView tvVideoNoteTimeBadge;
        final ImageView ivVideoNoteStatusBadge;
        final View layoutMediaContainer;
        final View layoutSingleMedia;
        final View layoutGridMedia;
        final View layoutSliderMedia;
        final View layoutFileContainer;
        final View flFileIconContainer;
        final TextView tvFileExtBadge;
        final View layoutMusicContainer;
        final ImageView ivMusicCover;
        final ImageView btnMusicPlayPause;
        final TextView tvMusicTitle;
        final TextView tvMusicArtist;
        final TextView tvMusicDuration;
        final ImageView btnMusicDownload;
        final ProgressBar pbMusicProgress;
        final View layoutVoiceContainer;
        final ImageButton btnVoicePlayPause;
        final VoiceMessageItemView voiceWaveform;
        final TextView tvVoiceDuration;
        final View layoutLinkPreview;
        final View layoutLinkPreviewMediaContainer;
        final ImageView ivLinkPreviewImage;
        final ImageView ivLinkPreviewPlayBadge;
        final View layoutLinkPreviewStandardRow;
        final View layoutLinkPreviewMusicCard;
        final View vLinkPreviewAccentBar;
        final TextView tvLinkPreviewTitle;
        final TextView tvLinkPreviewDescription;
        final TextView tvLinkPreviewUrl;
        final View flMusicLinkCoverContainer;
        final ImageView ivMusicLinkFallback;
        final ImageView ivMusicLinkCover;
        final TextView tvMusicLinkPlatform;
        final TextView tvMusicLinkTitle;
        final TextView tvMusicLinkArtist;
        final ProgressBar pbMusicLinkProgress;
        final ImageButton btnMusicLinkPlay;
        final View layoutQuotedReply;
        final View layoutMessageTimeContainer;
        final View ivRichBadgeIn;
        final View ivRichBadgeOut;
        final View layoutStickerPackTag;
        final View layoutMessageProgress;
        final com.messenger.prime.PrimeWaterLoadingView pbMessageProgress;
        final TextView tvMessageProgressPercent;
        final ImageButton btnCancelMessageSending;
        final View layoutBubble;
        final View layoutBlock;

        BubbleViewRefs(@NonNull View itemView) {
            layoutDateHeader = itemView.findViewById(R.id.layoutDateHeader);
            View vn = itemView.findViewById(R.id.layoutVideoNoteContainer);
            layoutVideoNoteContainer = (vn instanceof FrameLayout) ? (FrameLayout) vn : null;
            ivVideoNoteImage = itemView.findViewById(R.id.ivVideoNoteImage);
            vvVideoNotePlayer = itemView.findViewById(R.id.vvVideoNotePlayer);
            pbVideoNoteFrameProgress = itemView.findViewById(R.id.pbVideoNoteFrameProgress);
            ivVideoNotePlayIcon = itemView.findViewById(R.id.ivVideoNotePlayIcon);
            tvVideoNoteTimeBadge = itemView.findViewById(R.id.tvVideoNoteTimeBadge);
            ivVideoNoteStatusBadge = itemView.findViewById(R.id.ivVideoNoteStatusBadge);
            layoutMediaContainer = itemView.findViewById(R.id.layoutMediaContainer);
            layoutSingleMedia = itemView.findViewById(R.id.layoutSingleMedia);
            layoutGridMedia = itemView.findViewById(R.id.layoutGridMedia);
            layoutSliderMedia = itemView.findViewById(R.id.layoutSliderMedia);
            layoutFileContainer = itemView.findViewById(R.id.layoutFileContainer);
            flFileIconContainer = itemView.findViewById(R.id.flFileIconContainer);
            tvFileExtBadge = itemView.findViewById(R.id.tvFileExtBadge);
            layoutMusicContainer = itemView.findViewById(R.id.layoutMusicContainer);
            ivMusicCover = layoutMusicContainer != null ? layoutMusicContainer.findViewById(R.id.ivMusicCover) : null;
            btnMusicPlayPause = layoutMusicContainer != null ? layoutMusicContainer.findViewById(R.id.btnMusicPlayPause) : null;
            tvMusicTitle = layoutMusicContainer != null ? layoutMusicContainer.findViewById(R.id.tvMusicTitle) : null;
            tvMusicArtist = layoutMusicContainer != null ? layoutMusicContainer.findViewById(R.id.tvMusicArtist) : null;
            tvMusicDuration = layoutMusicContainer != null ? layoutMusicContainer.findViewById(R.id.tvMusicDuration) : null;
            btnMusicDownload = layoutMusicContainer != null ? layoutMusicContainer.findViewById(R.id.btnMusicDownload) : null;
            pbMusicProgress = layoutMusicContainer != null ? layoutMusicContainer.findViewById(R.id.pbMusicProgress) : null;
            layoutVoiceContainer = itemView.findViewById(R.id.layoutVoiceContainer);
            btnVoicePlayPause = layoutVoiceContainer != null ? layoutVoiceContainer.findViewById(R.id.btnVoicePlayPause) : null;
            voiceWaveform = layoutVoiceContainer != null ? layoutVoiceContainer.findViewById(R.id.voiceWaveform) : null;
            tvVoiceDuration = layoutVoiceContainer != null ? layoutVoiceContainer.findViewById(R.id.tvVoiceDuration) : null;
            layoutLinkPreview = itemView.findViewById(R.id.layoutLinkPreview);
            layoutLinkPreviewMediaContainer = itemView.findViewById(R.id.layoutLinkPreviewMediaContainer);
            ivLinkPreviewImage = itemView.findViewById(R.id.ivLinkPreviewImage);
            ivLinkPreviewPlayBadge = itemView.findViewById(R.id.ivLinkPreviewPlayBadge);
            layoutLinkPreviewStandardRow = itemView.findViewById(R.id.layoutLinkPreviewStandardRow);
            layoutLinkPreviewMusicCard = itemView.findViewById(R.id.layoutLinkPreviewMusicCard);
            vLinkPreviewAccentBar = itemView.findViewById(R.id.vLinkPreviewAccentBar);
            tvLinkPreviewTitle = itemView.findViewById(R.id.tvLinkPreviewTitle);
            tvLinkPreviewDescription = itemView.findViewById(R.id.tvLinkPreviewDescription);
            tvLinkPreviewUrl = itemView.findViewById(R.id.tvLinkPreviewUrl);
            flMusicLinkCoverContainer = layoutLinkPreviewMusicCard != null ? layoutLinkPreviewMusicCard.findViewById(R.id.flMusicLinkCoverContainer) : null;
            ivMusicLinkFallback = layoutLinkPreviewMusicCard != null ? layoutLinkPreviewMusicCard.findViewById(R.id.ivMusicLinkFallback) : null;
            ivMusicLinkCover = layoutLinkPreviewMusicCard != null ? layoutLinkPreviewMusicCard.findViewById(R.id.ivMusicLinkCover) : null;
            tvMusicLinkPlatform = layoutLinkPreviewMusicCard != null ? layoutLinkPreviewMusicCard.findViewById(R.id.tvMusicLinkPlatform) : null;
            tvMusicLinkTitle = layoutLinkPreviewMusicCard != null ? layoutLinkPreviewMusicCard.findViewById(R.id.tvMusicLinkTitle) : null;
            tvMusicLinkArtist = layoutLinkPreviewMusicCard != null ? layoutLinkPreviewMusicCard.findViewById(R.id.tvMusicLinkArtist) : null;
            pbMusicLinkProgress = layoutLinkPreviewMusicCard != null ? layoutLinkPreviewMusicCard.findViewById(R.id.pbMusicLinkProgress) : null;
            btnMusicLinkPlay = layoutLinkPreviewMusicCard != null ? layoutLinkPreviewMusicCard.findViewById(R.id.btnMusicLinkPlay) : null;
            layoutQuotedReply = itemView.findViewById(R.id.layoutQuotedReply);
            layoutMessageTimeContainer = itemView.findViewById(R.id.layoutMessageTimeContainer);
            ivRichBadgeIn = itemView.findViewById(R.id.ivRichBadgeIn);
            ivRichBadgeOut = itemView.findViewById(R.id.ivRichBadgeOut);
            layoutStickerPackTag = itemView.findViewById(R.id.layoutStickerPackTag);
            layoutMessageProgress = itemView.findViewById(R.id.layoutMessageProgress);
            pbMessageProgress = itemView.findViewById(R.id.pbMessageProgress);
            tvMessageProgressPercent = itemView.findViewById(R.id.tvMessageProgressPercent);
            btnCancelMessageSending = itemView.findViewById(R.id.btnCancelMessageSending);
            View outBubble = itemView.findViewById(R.id.layoutOutgoingBubble);
            layoutBubble = outBubble != null ? outBubble : itemView.findViewById(R.id.layoutIncomingBubble);
            View outBlock = itemView.findViewById(R.id.layoutOutgoingMessageBlock);
            layoutBlock = outBlock != null ? outBlock : itemView.findViewById(R.id.layoutIncomingMessageBlock);
        }
    }

    private static BubbleViewRefs getBubbleViewRefs(RecyclerView.ViewHolder holder) {
        if (holder instanceof IncomingViewHolder) return ((IncomingViewHolder) holder).refs;
        if (holder instanceof OutgoingViewHolder) return ((OutgoingViewHolder) holder).refs;
        return holder != null ? new BubbleViewRefs(holder.itemView) : null;
    }

    private final Map<String, ShapeAppearanceModel> shapeModelCache = new HashMap<>();
    private ShapeAppearanceModel cachedReactionAvatarShape = null;
    private float cachedReactionAvatarSize = -1f;
    private static final LruCache<String, Bitmap> reactionAvatarCache = new LruCache<>(40);

    private static final ViewOutlineProvider ROUNDED_CLIP_PROVIDER = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            int w = view.getWidth();
            int h = view.getHeight();
            if (w <= 0 || h <= 0) return;
            Object tag = view.getTag(R.id.tag_clip_radius_key);
            float r = (tag instanceof Float) ? (Float) tag : 0f;
            float clamped = Math.max(0f, Math.min(r, Math.min(w, h) * 0.5f));
            outline.setRoundRect(0, 0, w, h, clamped);
        }
    };

    public void invalidateAppearanceCache(boolean clearAvatarCache) {
        cachedAppearanceKey = null;
        ChatBubbleStyleManager.clearCache();
        ColorAccentManager.clearCache();
        if (clearAvatarCache) {
            reactionAvatarCache.evictAll();
        }
    }

    private void ensureAppearanceCache(Context context) {
        if (context == null) return;
        boolean isDark = (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        float density = context.getResources().getDisplayMetrics().density;
        if (cachedAppearanceKey != null && cachedIsDark == isDark && Math.abs(cachedDensity - density) < 0.001f) {
            return;
        }
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        cachedDensity = density;
        cachedIsDark = isDark;
        ChatBubbleStyleManager.BubbleStyleConfig config = ChatBubbleStyleManager.getConfig(context);
        cachedBubbleConfig = config;
        cachedBubblePercent = config.getRadiusPercent();
        cachedVideoNoteSizeDp = sp.getInt("video_message_size_dp", 180);
        cachedBubbleRadiusPx = ColorAccentManager.getBubbleRadiusPx(context, cachedBubblePercent);
        cachedTailRadiusPx = ColorAccentManager.getBubbleTailRadiusPx(context, cachedBubbleRadiusPx);
        cachedAccentColor = ColorAccentManager.getCurrentAccentColor(context);

        int themeBubbleSurface = androidx.core.content.ContextCompat.getColor(context, R.color.chat_bubble_incoming_bg);
        int themeTextPrimary = androidx.core.content.ContextCompat.getColor(context, R.color.prime_text_primary);
        int themeTextSecondary = androidx.core.content.ContextCompat.getColor(context, R.color.prime_text_secondary);

        cachedOutgoingPalette = ChatBubbleStyleManager.resolveBubblePalette(
                config, cachedAccentColor, isDark, density, true,
                themeBubbleSurface, themeTextPrimary, themeTextSecondary
        );
        cachedIncomingPalette = ChatBubbleStyleManager.resolveBubblePalette(
                config, cachedAccentColor, isDark, density, false,
                themeBubbleSurface, themeTextPrimary, themeTextSecondary
        );

        cachedOnAccentColor = cachedOutgoingPalette.getTextPrimary();
        cachedOnAccentSecondary = cachedOutgoingPalette.getTextSecondary();
        cachedOnAccentOverlay = cachedOutgoingPalette.getCardOverlayBg();
        cachedOutgoingCardStroke = cachedOutgoingPalette.getCardStrokeColor();

        int effectiveAccent = config.getOutgoingColorOverride() != 0 ? config.getOutgoingColorOverride() : cachedAccentColor;
        if (config.getStyle() == ChatBubbleStyleManager.BubbleStyle.OUTLINED) {
            cachedOutgoingBtnBg = cachedOutgoingPalette.getAccentHighlight();
            cachedOutgoingBtnIcon = ChatBubbleStyleManager.isLightColor(cachedOutgoingBtnBg)
                    ? Color.parseColor("#0F172A")
                    : Color.WHITE;
        } else {
            cachedOutgoingBtnBg = cachedOutgoingPalette.getTextPrimary();
            if (ColorUtils.calculateContrast(effectiveAccent, cachedOutgoingBtnBg) >= 2.5) {
                cachedOutgoingBtnIcon = effectiveAccent;
            } else {
                cachedOutgoingBtnIcon = ChatBubbleStyleManager.isLightColor(cachedOutgoingBtnBg)
                        ? Color.parseColor("#0F172A")
                        : Color.WHITE;
            }
        }

        cachedIncomingTextPrimary = cachedIncomingPalette.getTextPrimary();
        cachedIncomingTextSecondary = cachedIncomingPalette.getTextSecondary();
        cachedIncomingCardBg = cachedIncomingPalette.getCardOverlayBg();
        cachedIncomingCardStroke = cachedIncomingPalette.getCardStrokeColor();
        cachedCurrentUser = sp.getString("current_user", "");

        cachedAppearanceKey = isDark + ":" + config.cacheSignature() + ":" + cachedAccentColor + ":" + cachedVideoNoteSizeDp + ":" + density;
        preloadMediaDimsCacheAsync(context);
    }

    private static boolean isGroupableMessage(ChatMessage m) {
        return m != null && !m.isSticker() && !m.isVideoNote();
    }

    private ChatBubbleStyleManager.GroupPosition getGroupPosition(int position, boolean showDateHeader) {
        if (messages == null || position < 0 || position >= messages.size()) {
            return ChatBubbleStyleManager.GroupPosition.SINGLE;
        }
        ChatMessage current = messages.get(position);
        if (current == null) return ChatBubbleStyleManager.GroupPosition.SINGLE;
        boolean selfGroupable = isGroupableMessage(current);

        boolean samePrevSender = false;
        boolean prevSameDay = false;
        long prevGapMs = Long.MAX_VALUE;
        boolean prevGroupable = false;
        if (!showDateHeader && !current.isFirstUnread() && position > 0) {
            ChatMessage prev = messages.get(position - 1);
            if (prev != null) {
                samePrevSender = prev.isOutgoing() == current.isOutgoing();
                prevSameDay = prev.getTimestamp() > 0 && current.getTimestamp() > 0
                        && !isDifferentDay(prev.getTimestamp(), current.getTimestamp());
                prevGapMs = current.getTimestamp() - prev.getTimestamp();
                prevGroupable = isGroupableMessage(prev);
            }
        }

        boolean sameNextSender = false;
        boolean nextSameDay = false;
        long nextGapMs = Long.MAX_VALUE;
        boolean nextGroupable = false;
        if (position + 1 < messages.size()) {
            ChatMessage next = messages.get(position + 1);
            if (next != null && !next.isFirstUnread()) {
                sameNextSender = next.isOutgoing() == current.isOutgoing();
                nextSameDay = current.getTimestamp() > 0 && next.getTimestamp() > 0
                        && !isDifferentDay(current.getTimestamp(), next.getTimestamp());
                nextGapMs = next.getTimestamp() - current.getTimestamp();
                nextGroupable = isGroupableMessage(next);
            }
        }

        return ChatBubbleStyleManager.computeGroupPosition(
                cachedBubbleConfig.getGroupingEnabled(),
                selfGroupable,
                samePrevSender,
                prevSameDay,
                prevGapMs,
                prevGroupable,
                sameNextSender,
                nextSameDay,
                nextGapMs,
                nextGroupable
        );
    }

    private void applyRowGroupingPadding(View itemView, ChatBubbleStyleManager.GroupPosition groupPos) {
        if (itemView == null) return;
        int sidePadPx = Math.round(4f * cachedDensity);
        int[] rowPadDp = ChatBubbleStyleManager.computeRowVerticalPaddingDp(cachedBubbleConfig.getDensity(), groupPos);
        int topPadPx = Math.round(rowPadDp[0] * cachedDensity);
        int bottomPadPx = Math.round(rowPadDp[1] * cachedDensity);
        if (itemView.getPaddingLeft() != sidePadPx
                || itemView.getPaddingTop() != topPadPx
                || itemView.getPaddingRight() != sidePadPx
                || itemView.getPaddingBottom() != bottomPadPx) {
            itemView.setPadding(sidePadPx, topPadPx, sidePadPx, bottomPadPx);
        }
    }

    private void dispatchBubbleDiffUpdates(DiffUtil.DiffResult diffResult) {
        diffResult.dispatchUpdatesTo(new androidx.recyclerview.widget.ListUpdateCallback() {
            @Override
            public void onInserted(int position, int count) {
                notifyItemRangeInserted(position, count);
                if (position > 0 && position - 1 < messages.size()) {
                    notifyItemChanged(position - 1, "GROUPING_CHANGE");
                }
                int after = position + count;
                if (after >= 0 && after < messages.size()) {
                    notifyItemChanged(after, "GROUPING_CHANGE");
                }
            }

            @Override
            public void onRemoved(int position, int count) {
                notifyItemRangeRemoved(position, count);
                if (position > 0 && position - 1 < messages.size()) {
                    notifyItemChanged(position - 1, "GROUPING_CHANGE");
                }
                if (position >= 0 && position < messages.size()) {
                    notifyItemChanged(position, "GROUPING_CHANGE");
                }
            }

            @Override
            public void onMoved(int fromPosition, int toPosition) {
                notifyItemMoved(fromPosition, toPosition);
            }

            @Override
            public void onChanged(int position, int count, Object payload) {
                notifyItemRangeChanged(position, count, payload);
            }
        });
    }

    private static boolean updateLayoutParamsIfChanged(View v, int width, int height, int gravity) {
        if (v == null) return false;
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp == null) return false;
        boolean changed = (lp.width != width) || (lp.height != height);
        lp.width = width;
        lp.height = height;
        if (gravity != -1) {
            if (lp instanceof LinearLayout.LayoutParams && ((LinearLayout.LayoutParams) lp).gravity != gravity) {
                ((LinearLayout.LayoutParams) lp).gravity = gravity;
                changed = true;
            } else if (lp instanceof FrameLayout.LayoutParams && ((FrameLayout.LayoutParams) lp).gravity != gravity) {
                ((FrameLayout.LayoutParams) lp).gravity = gravity;
                changed = true;
            }
        }
        if (changed) {
            v.setLayoutParams(lp);
        }
        return changed;
    }

    private static void updateBottomMarginIfChanged(View v, int bottomMargin) {
        if (v == null) return;
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
            if (mlp.bottomMargin != bottomMargin) {
                mlp.bottomMargin = bottomMargin;
                v.setLayoutParams(mlp);
            }
        }
    }

    private static void applyRoundedOutline(View v, float radiusPx) {
        if (v == null) return;
        float r = Math.max(0f, radiusPx);
        Object prevTag = v.getTag(R.id.tag_clip_radius_key);
        boolean radiusChanged = !(prevTag instanceof Float) || Math.abs((Float) prevTag - r) > 0.25f;
        if (radiusChanged) {
            v.setTag(R.id.tag_clip_radius_key, r);
        }
        if (v.getOutlineProvider() != ROUNDED_CLIP_PROVIDER) {
            v.setOutlineProvider(ROUNDED_CLIP_PROVIDER);
        }
        if (!v.getClipToOutline()) {
            v.setClipToOutline(true);
        }
        if (radiusChanged) {
            v.invalidateOutline();
        }
    }

    private static void clearRoundedOutline(View v) {
        if (v == null) return;
        v.setTag(R.id.tag_clip_radius_key, null);
        if (v.getClipToOutline()) {
            v.setClipToOutline(false);
        }
        if (v.getOutlineProvider() != null && v.getOutlineProvider() != ViewOutlineProvider.BACKGROUND) {
            v.setOutlineProvider(null);
        }
    }

    private static final class FourCornerOutlineProvider extends ViewOutlineProvider {
        final float tl, tr, br, bl;
        FourCornerOutlineProvider(float tl, float tr, float br, float bl) {
            this.tl = Math.max(0f, tl);
            this.tr = Math.max(0f, tr);
            this.br = Math.max(0f, br);
            this.bl = Math.max(0f, bl);
        }

        private final android.graphics.Path cachedPath = new android.graphics.Path();
        private final float[] cachedRadii = new float[8];
        private int lastW = -1;
        private int lastH = -1;

        @Override
        public void getOutline(View view, Outline outline) {
            int w = view.getWidth();
            int h = view.getHeight();
            if (w <= 0 || h <= 0) return;
            if (w != lastW || h != lastH || cachedPath.isEmpty()) {
                lastW = w;
                lastH = h;
                cachedRadii[0] = tl; cachedRadii[1] = tl;
                cachedRadii[2] = tr; cachedRadii[3] = tr;
                cachedRadii[4] = br; cachedRadii[5] = br;
                cachedRadii[6] = bl; cachedRadii[7] = bl;
                cachedPath.rewind();
                cachedPath.addRoundRect(0f, 0f, (float) w, (float) h, cachedRadii, android.graphics.Path.Direction.CW);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                outline.setPath(cachedPath);
            } else {
                @SuppressWarnings("deprecation")
                boolean ignored = true;
                outline.setConvexPath(cachedPath);
            }
        }
    }

    private static void applyFourCornerRoundedOutline(View v, float tl, float tr, float br, float bl) {
        if (v == null) return;
        float maxR = Math.max(Math.max(tl, tr), Math.max(br, bl));
        v.setTag(R.id.tag_clip_radius_key, maxR);
        ViewOutlineProvider existing = v.getOutlineProvider();
        boolean same = existing instanceof FourCornerOutlineProvider
                && Math.abs(((FourCornerOutlineProvider) existing).tl - tl) < 0.25f
                && Math.abs(((FourCornerOutlineProvider) existing).tr - tr) < 0.25f
                && Math.abs(((FourCornerOutlineProvider) existing).br - br) < 0.25f
                && Math.abs(((FourCornerOutlineProvider) existing).bl - bl) < 0.25f;
        if (!same) {
            v.setOutlineProvider(new FourCornerOutlineProvider(tl, tr, br, bl));
        }
        if (!v.getClipToOutline()) {
            v.setClipToOutline(true);
        }
        if (!same) {
            v.invalidateOutline();
        }
    }

    private boolean isFramelessMediaOnly(ChatMessage message) {
        if (message == null || message.isSticker() || message.isVideoNote()) return false;
        if (isMediaCaptionText(message)) return false;
        if (message.getReplyToMessageId() != null && !message.getReplyToMessageId().isEmpty()) return false;
        if (message.isFile() || message.isMusic() || message.isVoiceMessage()) return false;
        return true;
    }

    private float[] getBubbleCornerRadiiForMessage(Context ctx, ChatMessage message, int position) {
        ensureAppearanceCache(ctx);
        ChatBubbleStyleManager.GroupPosition groupPos = (position >= 0 && position < getItemCount())
                ? getGroupPosition(position, false)
                : ChatBubbleStyleManager.GroupPosition.SINGLE;
        boolean isOutgoing = message != null && message.isOutgoing();
        float innerRadiusPx = ChatBubbleStyleManager.computeInnerRadiusPx(cachedBubbleRadiusPx, cachedTailRadiusPx, cachedDensity);
        return ChatBubbleStyleManager.computeCornerRadiiPx(
                cachedBubbleRadiusPx,
                cachedTailRadiusPx,
                innerRadiusPx,
                isOutgoing,
                groupPos,
                cachedBubbleConfig.getTailMode()
        );
    }

    private static final LruCache<String, Boolean> mediaBottomRightBrightCache = new LruCache<>(128);
    private static final LruCache<String, Boolean> failedLuminancePaths = new LruCache<>(256);
    private static final java.util.Set<String> inFlightLuminanceKeys = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.concurrent.ExecutorService mediaLuminanceExecutor =
            java.util.concurrent.Executors.newSingleThreadExecutor();

    private static String getPrimaryMediaPathForOverlay(ChatMessage message) {
        if (message == null) return null;
        List<ChatMessage.MediaItem> items = message.getMediaItems();
        if (items != null && !items.isEmpty()) {
            return items.get(items.size() - 1).path;
        }
        return message.getImagePath();
    }

    private static boolean isPrimaryMediaVideoForOverlay(ChatMessage message) {
        if (message == null) return false;
        List<ChatMessage.MediaItem> items = message.getMediaItems();
        if (items != null && !items.isEmpty()) {
            return items.get(items.size() - 1).isVideo;
        }
        return message.isVideo() || message.getMessageType() == ChatMessage.MessageType.VIDEO;
    }

    private void applyTimePillColors(View timeContainer, TextView tvTime, ImageView ivStatus, ChatMessage message, boolean isBrightBg) {
        int textColor = isBrightBg ? Color.parseColor("#0F172A") : Color.parseColor("#F8FAFC");
        int pillBg = isBrightBg ? Color.argb(185, 255, 255, 255) : Color.argb(145, 15, 23, 42);
        android.graphics.drawable.Drawable existing = timeContainer.getBackground();
        GradientDrawable gd;
        if (existing instanceof GradientDrawable) {
            gd = (GradientDrawable) existing;
        } else {
            gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            timeContainer.setBackground(gd);
        }
        gd.setCornerRadius(12f * cachedDensity);
        gd.setColor(pillBg);
        tvTime.setTextColor(textColor);
        if (ivStatus != null && message != null && message.getMessageStatus() != MessageStatus.READ) {
            ivStatus.setImageTintList(ColorStateList.valueOf(textColor));
        }
    }

    private String formatMediaOverlayTimeText(ChatMessage message, View layoutMediaContainer) {
        String timeStr = formatTime(message);
        if (message == null) return timeStr;
        List<ChatMessage.MediaItem> items = message.getMediaItems();
        if (items == null || items.size() <= 1) return timeStr;
        if (!message.isGridMediaLayout()) {
            int currentPage = 0;
            if (layoutMediaContainer != null) {
                ViewPager2 vp = layoutMediaContainer.findViewById(R.id.vpMediaSlider);
                if (vp != null) {
                    currentPage = Math.max(0, Math.min(vp.getCurrentItem(), items.size() - 1));
                }
            }
            return (currentPage + 1) + "/" + items.size() + " • " + timeStr;
        }
        return timeStr;
    }

    private void bindAdaptiveMediaTimeOverlay(
            View timeContainer,
            TextView tvTime,
            ImageView ivStatus,
            ChatMessage message
    ) {
        if (timeContainer == null || tvTime == null) return;
        int padH = (int) (7 * cachedDensity);
        int padV = (int) (2 * cachedDensity);
        timeContainer.setPadding(padH, padV, padH, padV);
        timeContainer.setElevation(4f * cachedDensity);

        ViewGroup.LayoutParams lp = timeContainer.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
            int targetTop = -(int) (26 * cachedDensity);
            int targetBottom = (int) (6 * cachedDensity);
            int targetEnd = (int) (8 * cachedDensity);
            if (mlp.topMargin != targetTop || mlp.bottomMargin != targetBottom || mlp.getMarginEnd() != targetEnd) {
                mlp.topMargin = targetTop;
                mlp.bottomMargin = targetBottom;
                mlp.setMarginEnd(targetEnd);
                timeContainer.setLayoutParams(mlp);
            }
        }

        String mediaPath = getPrimaryMediaPathForOverlay(message);
        boolean isVideo = isPrimaryMediaVideoForOverlay(message);
        Boolean cachedBright = (mediaPath != null) ? mediaBottomRightBrightCache.get(mediaPath) : null;
        applyTimePillColors(timeContainer, tvTime, ivStatus, message, cachedBright != null && cachedBright);

        if (cachedBright == null && mediaPath != null && !mediaPath.isEmpty()
                && failedLuminancePaths.get(mediaPath) == null) {
            final String targetMsgId = message != null ? message.getMessageId() : null;
            timeContainer.setTag(R.id.tag_media_path_key, mediaPath);
            if (inFlightLuminanceKeys.add(mediaPath)) {
                mediaLuminanceExecutor.execute(() -> {
                    try {
                        Boolean sampledBright = sampleBottomRightBrightness(mediaPath, isVideo);
                        if (sampledBright != null) {
                            mediaBottomRightBrightCache.put(mediaPath, sampledBright);
                            timeContainer.post(() -> {
                                if (!mediaPath.equals(timeContainer.getTag(R.id.tag_media_path_key))) return;
                                if (targetMsgId != null && message != null && !targetMsgId.equals(message.getMessageId())) return;
                                applyTimePillColors(timeContainer, tvTime, ivStatus, message, sampledBright);
                            });
                        } else {
                            failedLuminancePaths.put(mediaPath, Boolean.TRUE);
                        }
                    } finally {
                        inFlightLuminanceKeys.remove(mediaPath);
                    }
                });
            }
        }
    }

    private Boolean sampleBottomRightBrightness(String path, boolean isVideo) {
        Bitmap bmp = null;
        MediaMetadataRetriever retriever = null;
        try {
            if (isVideo) {
                retriever = new MediaMetadataRetriever();
                retriever.setDataSource(path);
                bmp = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            } else {
                android.graphics.BitmapFactory.Options opts = new android.graphics.BitmapFactory.Options();
                opts.inJustDecodeBounds = true;
                android.graphics.BitmapFactory.decodeFile(path, opts);
                if (opts.outWidth > 0 && opts.outHeight > 0) {
                    int sample = 1;
                    while (opts.outWidth / sample > 96 && opts.outHeight / sample > 96) {
                        sample *= 2;
                    }
                    opts.inJustDecodeBounds = false;
                    opts.inSampleSize = sample;
                    bmp = android.graphics.BitmapFactory.decodeFile(path, opts);
                }
            }
            if (bmp == null || bmp.getWidth() < 4 || bmp.getHeight() < 4) return null;
            int w = bmp.getWidth();
            int h = bmp.getHeight();
            int startX = (int) (w * 0.68f);
            int startY = (int) (h * 0.72f);
            double totalLum = 0.0;
            int count = 0;
            for (int y = startY; y < h; y += Math.max(1, (h - startY) / 4)) {
                for (int x = startX; x < w; x += Math.max(1, (w - startX) / 4)) {
                    totalLum += ColorUtils.calculateLuminance(bmp.getPixel(x, y));
                    count++;
                }
            }
            if (count == 0) return null;
            return (totalLum / count) > 0.56;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (retriever != null) {
                try { retriever.release(); } catch (Exception ignored) {}
            }
            if (bmp != null && !bmp.isRecycled()) {
                bmp.recycle();
            }
        }
    }

    private void resetTimeContainerLayout(View timeContainer) {
        if (timeContainer == null) return;
        timeContainer.setTag(R.id.tag_media_path_key, null);
        timeContainer.setElevation(0f);
        ViewGroup.LayoutParams lp = timeContainer.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
            int targetTop = (int) (4 * cachedDensity);
            if (mlp.topMargin != targetTop || mlp.bottomMargin != 0 || mlp.getMarginEnd() != 0) {
                mlp.topMargin = targetTop;
                mlp.bottomMargin = 0;
                mlp.setMarginEnd(0);
                timeContainer.setLayoutParams(mlp);
            }
        }
    }

    private ShapeAppearanceModel getCachedShapeModel(float tl, float tr, float br, float bl) {
        int qTl = Math.round(tl * 2f);
        int qTr = Math.round(tr * 2f);
        int qBr = Math.round(br * 2f);
        int qBl = Math.round(bl * 2f);
        String key = qTl + ":" + qTr + ":" + qBr + ":" + qBl;
        ShapeAppearanceModel model = shapeModelCache.get(key);
        if (model == null) {
            model = ShapeAppearanceModel.builder()
                    .setTopLeftCornerSize(qTl / 2f)
                    .setTopRightCornerSize(qTr / 2f)
                    .setBottomRightCornerSize(qBr / 2f)
                    .setBottomLeftCornerSize(qBl / 2f)
                    .build();
            shapeModelCache.put(key, model);
        }
        return model;
    }

    private void applyShapeAppearanceIfChanged(ShapeableImageView img, float tl, float tr, float br, float bl) {
        if (img == null) return;
        int qTl = Math.round(tl * 2f);
        int qTr = Math.round(tr * 2f);
        int qBr = Math.round(br * 2f);
        int qBl = Math.round(bl * 2f);
        String key = qTl + ":" + qTr + ":" + qBr + ":" + qBl;
        if (!key.equals(img.getTag(R.id.tag_shape_appearance_key))) {
            img.setShapeAppearanceModel(getCachedShapeModel(tl, tr, br, bl));
            img.setTag(R.id.tag_shape_appearance_key, key);
        }
    }

    private void applyCardSurface(View card, int bgColor, float radiusPx) {
        applyCardSurfaceWithStroke(card, bgColor, Color.TRANSPARENT, 0f, radiusPx);
    }

    private void applyCardSurfaceWithStroke(View card, int bgColor, int strokeColor, float strokeWidthPx, float radiusPx) {
        if (card == null) return;
        int qr = Math.round(radiusPx * 2f);
        int sw = Math.max(0, Math.round(strokeWidthPx));
        String key = bgColor + ":" + strokeColor + ":" + sw + ":" + qr;
        if (key.equals(card.getTag(R.id.tag_bubble_style_key)) && card.getBackground() instanceof GradientDrawable) {
            return;
        }
        GradientDrawable gd;
        if (card.getBackground() instanceof GradientDrawable) {
            gd = (GradientDrawable) card.getBackground();
        } else {
            gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            card.setBackground(gd);
        }
        gd.setColor(bgColor);
        gd.setCornerRadius(qr / 2f);
        gd.setStroke(sw, strokeColor);
        card.setTag(R.id.tag_bubble_style_key, key);
    }

    private float getInnerMediaRadius(Context context, float padPx) {
        ensureAppearanceCache(context);
        return Math.max(4f * cachedDensity, cachedBubbleRadiusPx - padPx);
    }

    private final MediaPlayerActivity.Companion.HeroSourceLookup heroSourceLookup = new MediaPlayerActivity.Companion.HeroSourceLookup() {
        @Override
        public MediaPlayerActivity.Companion.HeroTarget findHeroTarget(@NonNull String mediaItemId) {
            if (mRecyclerView == null || mediaItemId.isEmpty()) return null;
            View target = resolveHeroTargetView(mediaItemId, true);
            if (target == null || !target.isShown() || target.getWidth() <= 0 || target.getHeight() <= 0) {
                return null;
            }
            int[] loc = new int[2];
            target.getLocationOnScreen(loc);
            int w = target.getWidth();
            int h = target.getHeight();
            int screenH = target.getResources().getDisplayMetrics().heightPixels;
            if (loc[1] + h <= 0 || loc[1] >= screenH) {
                return null;
            }
            Rect rect = new Rect(loc[0], loc[1], loc[0] + w, loc[1] + h);
            Object radTag = target.getTag(R.id.tag_clip_radius_key);
            float cornerRadius;
            if (radTag instanceof Float) {
                cornerRadius = (Float) radTag;
            } else {
                ensureAppearanceCache(target.getContext());
                cornerRadius = cachedBubbleRadiusPx;
            }
            return new MediaPlayerActivity.Companion.HeroTarget(rect, cornerRadius);
        }

        @Override
        public void setHeroSourceVisible(@NonNull String mediaItemId, boolean visible) {
            if (mRecyclerView == null || mediaItemId.isEmpty()) return;
            View target = resolveHeroTargetView(mediaItemId, false);
            if (target != null) {
                target.setAlpha(visible ? 1f : 0f);
            }
        }
    };

    private View resolveHeroTargetView(String mediaItemId, boolean syncSliderPage) {
        if (mRecyclerView == null || mediaItemId == null || mediaItemId.isEmpty()) return null;
        String baseMsgId = mediaItemId;
        int itemIndex = -1;
        int sepIdx = mediaItemId.lastIndexOf("_item_");
        if (sepIdx > 0 && sepIdx + 6 < mediaItemId.length()) {
            try {
                itemIndex = Integer.parseInt(mediaItemId.substring(sepIdx + 6));
                baseMsgId = mediaItemId.substring(0, sepIdx);
            } catch (NumberFormatException ignored) {}
        }

        int pos = findPositionByMessageId(baseMsgId);
        if (pos == -1 && itemIndex >= 0) {
            pos = findPositionByMessageId(mediaItemId);
        }
        if (pos == -1) return null;

        RecyclerView.ViewHolder vh = mRecyclerView.findViewHolderForAdapterPosition(pos);
        if (vh == null) return null;

        View layoutSingle = null;
        View ivImage = null;
        View layoutGrid = null;
        View layoutSlider = null;
        ViewPager2 vpSlider = null;
        TextView tvIndicator = null;

        if (vh instanceof IncomingViewHolder) {
            IncomingViewHolder ivh = (IncomingViewHolder) vh;
            layoutSingle = ivh.layoutSingleMedia;
            ivImage = ivh.ivMessageImage;
            layoutGrid = ivh.layoutGridMedia;
            layoutSlider = ivh.layoutSliderMedia;
            vpSlider = ivh.vpMediaSlider;
            tvIndicator = ivh.tvSliderIndicator;
        } else if (vh instanceof OutgoingViewHolder) {
            OutgoingViewHolder ovh = (OutgoingViewHolder) vh;
            layoutSingle = ovh.layoutSingleMedia;
            ivImage = ovh.ivMessageImage;
            layoutGrid = ovh.layoutGridMedia;
            layoutSlider = ovh.layoutSliderMedia;
            vpSlider = ovh.vpMediaSlider;
            tvIndicator = ovh.tvSliderIndicator;
        }

        if (itemIndex >= 0) {
            if (layoutGrid instanceof AdaptiveMediaGridView && layoutGrid.getVisibility() == View.VISIBLE) {
                AdaptiveMediaGridView.TileSlot slot = ((AdaptiveMediaGridView) layoutGrid).getSlot(itemIndex);
                if (slot != null && slot.container.getVisibility() == View.VISIBLE) {
                    return slot.container;
                }
            }
            if (layoutSlider != null && layoutSlider.getVisibility() == View.VISIBLE) {
                if (syncSliderPage && vpSlider != null && vpSlider.getAdapter() != null) {
                    int count = vpSlider.getAdapter().getItemCount();
                    if (itemIndex < count && vpSlider.getCurrentItem() != itemIndex) {
                        vpSlider.setCurrentItem(itemIndex, false);
                        if (tvIndicator != null) {
                            tvIndicator.setText((itemIndex + 1) + " из " + count);
                        }
                    }
                }
                return layoutSlider;
            }
        }

        if (layoutSingle != null && layoutSingle.getVisibility() == View.VISIBLE) {
            return layoutSingle;
        }
        return ivImage;
    }

    public void setScrolling(boolean scrolling) {
        this.isScrolling = scrolling;
    }

    public boolean isScrolling() {
        return isScrolling;
    }

    public static Activity getActivityFromContext(Context context) {
        if (context == null) return null;
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) {
                return (Activity) current;
            }
            current = ((ContextWrapper) current).getBaseContext();
        }
        return null;
    }

    public void setConnectionActive(boolean active) {
        this.isConnectionActive = active;
    }

    public boolean isConnectionActive() {
        return isConnectionActive;
    }

    public void setLocalUsername(String username) {
        this.localUsername = username;
    }

    public void setOnMessageLongClickListener(OnMessageLongClickListener listener) {
        this.longClickListener = listener;
    }

    public void setOnMessageActionListener(OnMessageActionListener listener) {
        this.actionListener = listener;
    }

    private String newlyAnimatedMessageId = null;

    public void addMessage(ChatMessage message) {
        if (message == null) return;
        String msgId = message.getMessageId();
        if (msgId != null && !msgId.trim().isEmpty()) {
            int pos = findPositionByMessageId(msgId.trim());
            if (pos != -1) {
                messages.set(pos, message);
                notifyItemChanged(pos);
                return;
            }
        } else {
            for (int i = 0; i < messages.size(); i++) {
                ChatMessage m = messages.get(i);
                if (m != null && m.getTimestamp() == message.getTimestamp() &&
                    Objects.equals(m.getSenderLogin(), message.getSenderLogin()) &&
                    Objects.equals(m.getText(), message.getText())) {
                    messages.set(i, message);
                    notifyItemChanged(i);
                    return;
                }
            }
        }
        messages.add(message);
        int insertedPos = messages.size() - 1;
        notifyItemInserted(insertedPos);
        if (insertedPos > 0) {
            notifyItemChanged(insertedPos - 1, "GROUPING_CHANGE");
        }
    }

    public void addMessageAnimated(ChatMessage message) {
        if (message == null) return;
        for (int i = 0; i < messages.size(); i++) {
            ChatMessage m = messages.get(i);
            if (ChatHistoryManager.isSameMessage(message, m)) {
                messages.set(i, message);
                notifyItemChanged(i);
                return;
            }
        }
        messages.add(message);
        newlyAnimatedMessageId = message.getMessageId();
        int insertedPos = messages.size() - 1;
        notifyItemInserted(insertedPos);
        if (insertedPos > 0) {
            notifyItemChanged(insertedPos - 1, "GROUPING_CHANGE");
        }
    }

    public void restoreMessageAt(int position, ChatMessage message) {
        if (message == null) return;
        int targetPos = Math.max(0, Math.min(position, messages.size()));
        messages.add(targetPos, message);
        notifyItemInserted(targetPos);
        if (targetPos > 0) {
            notifyItemChanged(targetPos - 1, "GROUPING_CHANGE");
        }
        if (targetPos + 1 < messages.size()) {
            notifyItemChanged(targetPos + 1, "GROUPING_CHANGE");
        }
    }

    public void updateMessageSendingProgress(String messageId, int progress) {
        if (messageId == null) return;
        for (int i = 0; i < messages.size(); i++) {
            ChatMessage msg = messages.get(i);
            if (messageId.equals(msg.getMessageId())) {
                msg.setSendingProgress(progress);
                if (progress >= 100) {
                    msg.setMessageStatus(MessageStatus.SENT);
                } else {
                    msg.setMessageStatus(MessageStatus.SENDING);
                }
                notifyItemChanged(i, "PROGRESS");
                break;
            }
        }
    }

    private String lastVoicePlayingMessageId = null;
    private final Set<String> pendingDeleteMessageIds = new java.util.HashSet<>();

    public void updateVoicePlaybackState(String msgId, PrimeMediaPlaybackService.PlaybackState state) {
        if (!Objects.equals(lastVoicePlayingMessageId, msgId)) {
            if (lastVoicePlayingMessageId != null) {
                int oldPos = findPositionByMessageId(lastVoicePlayingMessageId);
                if (oldPos != -1) notifyItemChanged(oldPos, "VOICE_PROGRESS");
            }
            lastVoicePlayingMessageId = msgId;
        }
        if (msgId != null && !msgId.isEmpty()) {
            int pos = findPositionByMessageId(msgId);
            if (pos != -1) {
                notifyItemChanged(pos, "VOICE_PROGRESS");
            }
        }
    }

    public List<ChatMessage> getMessages() {
        return new ArrayList<>(this.messages);
    }

    public void setMessages(List<ChatMessage> newMessages) {
        List<ChatMessage> incomingMessages = ChatHistoryManager.deduplicateMessagesList(newMessages);
        if (incomingMessages == null) {
            this.messages.clear();
            notifyDataSetChanged();
            return;
        }

        // Fast path 1: Initial load into empty adapter
        if (this.messages.isEmpty()) {
            this.messages.addAll(incomingMessages);
            notifyDataSetChanged();
            return;
        }

        int oldSize = this.messages.size();
        int newSize = incomingMessages.size();

        // Fast path 2: Appending a single message (e.g. sent/received new message)
        if (newSize == oldSize + 1) {
            ChatMessage lastOld = this.messages.get(oldSize - 1);
            ChatMessage newPrev = incomingMessages.get(oldSize - 1);
            if (Objects.equals(lastOld.getMessageId(), newPrev.getMessageId()) &&
                Objects.equals(lastOld.getText(), newPrev.getText()) &&
                lastOld.getMessageStatus() == newPrev.getMessageStatus() &&
                lastOld.isFirstUnread() == newPrev.isFirstUnread()) {
                ChatMessage appended = incomingMessages.get(newSize - 1);
                this.messages.add(appended);
                notifyItemInserted(newSize - 1);
                notifyItemChanged(newSize - 2, "GROUPING_CHANGE");
                return;
            }
        }

        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return messages.size();
            }

            @Override
            public int getNewListSize() {
                return incomingMessages.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return Objects.equals(messages.get(oldItemPosition).getMessageId(), incomingMessages.get(newItemPosition).getMessageId());
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                ChatMessage oldItem = messages.get(oldItemPosition);
                ChatMessage newItem = incomingMessages.get(newItemPosition);
                List<ChatMessage.MediaItem> oldMedia = oldItem.getMediaItems();
                List<ChatMessage.MediaItem> newMedia = newItem.getMediaItems();
                int oldMediaSize = oldMedia != null ? oldMedia.size() : 0;
                int newMediaSize = newMedia != null ? newMedia.size() : 0;
                return Objects.equals(oldItem.getText(), newItem.getText()) &&
                       oldItem.getMessageStatus() == newItem.getMessageStatus() &&
                       Objects.equals(oldItem.getReaction(), newItem.getReaction()) &&
                       oldItem.isEdited() == newItem.isEdited() &&
                       oldItem.isFirstUnread() == newItem.isFirstUnread() &&
                       Objects.equals(oldItem.getImagePath(), newItem.getImagePath()) &&
                       oldMediaSize == newMediaSize &&
                       Objects.equals(oldItem.getMultiMediaStyle(), newItem.getMultiMediaStyle()) &&
                       oldItem.getReplyToAttachmentIndex() == newItem.getReplyToAttachmentIndex() &&
                       oldItem.getSendingProgress() == newItem.getSendingProgress();
            }
        });
        
        this.messages.clear();
        this.messages.addAll(incomingMessages);
        dispatchBubbleDiffUpdates(diffResult);
    }

    public ChatMessage getLastMessage() {
        if (messages != null && !messages.isEmpty()) {
            return messages.get(messages.size() - 1);
        }
        return null;
    }

    public void deleteMessageAnimated(View itemView, int position, Runnable onComplete) {
        if (messages == null || position < 0 || position >= messages.size()) {
            if (onComplete != null) onComplete.run();
            return;
        }
        ChatMessage msg = messages.get(position);
        if (msg != null && msg.getMessageId() != null) {
            deleteMessageByIdAnimated(mRecyclerView, msg.getMessageId(), onComplete);
        } else {
            if (position < messages.size()) {
                messages.remove(position);
                notifyItemRemoved(position);
            }
            if (onComplete != null) onComplete.run();
        }
    }

    public void deleteMessageByIdAnimated(RecyclerView recyclerView, String messageId, Runnable onComplete) {
        if (messageId == null) {
            if (onComplete != null) onComplete.run();
            return;
        }
        deleteMessagesByIds(recyclerView != null ? recyclerView : mRecyclerView, java.util.Collections.singletonList(messageId), onComplete);
    }

    public void deleteMessagesByIds(RecyclerView recyclerView, List<String> messageIds, Runnable onComplete) {
        if (messageIds == null || messageIds.isEmpty() || messages == null || messages.isEmpty()) {
            if (onComplete != null) onComplete.run();
            return;
        }

        RecyclerView targetRv = recyclerView != null ? recyclerView : mRecyclerView;

        if (currentlyPlayingVideoNote != null && currentlyPlayingVideoNote.getMessageId() != null) {
            if (messageIds.contains(currentlyPlayingVideoNote.getMessageId())) {
                stopCurrentlyPlayingVideoNote();
            }
        }

        Set<String> idSet = new java.util.HashSet<>(messageIds);
        Set<String> tsParts = new java.util.HashSet<>();
        for (String id : messageIds) {
            if (id != null && id.contains("_")) {
                String[] parts = id.split("_");
                if (parts.length > 1) {
                    tsParts.add(parts[1]);
                }
            }
        }

        List<Integer> positionsToDelete = new ArrayList<>();
        List<ChatMessage> itemsToDelete = new ArrayList<>();

        for (int i = 0; i < messages.size(); i++) {
            ChatMessage m = messages.get(i);
            if (m == null) continue;
            String mId = m.getMessageId();
            if (mId != null) {
                if (pendingDeleteMessageIds.contains(mId)) {
                    continue;
                }
                boolean match = idSet.contains(mId);
                if (!match && mId.contains("_")) {
                    String[] parts = mId.split("_");
                    if (parts.length > 1 && tsParts.contains(parts[1])) {
                        match = true;
                    }
                }
                if (match) {
                    positionsToDelete.add(i);
                    itemsToDelete.add(m);
                }
            }
        }

        if (itemsToDelete.isEmpty()) {
            if (onComplete != null) onComplete.run();
            return;
        }

        for (ChatMessage m : itemsToDelete) {
            if (m.getMessageId() != null) {
                pendingDeleteMessageIds.add(m.getMessageId());
            }
        }

        List<View> viewsToAnimate = new ArrayList<>();
        if (targetRv != null) {
            for (int pos : positionsToDelete) {
                RecyclerView.ViewHolder holder = targetRv.findViewHolderForAdapterPosition(pos);
                if (holder != null && holder.itemView != null) {
                    viewsToAnimate.add(holder.itemView);
                }
            }
        }

        final boolean[] finished = {false};
        Runnable finishAction = () -> {
            if (finished[0]) return;
            finished[0] = true;

            final List<ChatMessage> oldSnapshot = new ArrayList<>(messages);
            messages.removeAll(itemsToDelete);
            for (ChatMessage m : itemsToDelete) {
                if (m.getMessageId() != null) {
                    selectedMessageIds.remove(m.getMessageId());
                    selectedAttachmentsMap.remove(m.getMessageId());
                    pendingDeleteMessageIds.remove(m.getMessageId());
                }
            }
            int remainingSel = getSelectedItemsCount();
            if (remainingSel == 0) {
                isMultiSelectionMode = false;
                if (actionListener != null) {
                    actionListener.onSelectionChanged(0);
                }
            } else if (actionListener != null) {
                actionListener.onSelectionChanged(remainingSel);
            }

            final DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return oldSnapshot.size();
                }

                @Override
                public int getNewListSize() {
                    return messages.size();
                }

                @Override
                public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                    return oldSnapshot.get(oldItemPosition) == messages.get(newItemPosition);
                }

                @Override
                public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    return oldSnapshot.get(oldItemPosition) == messages.get(newItemPosition);
                }
            });

            Runnable uiUpdate = () -> {
                dispatchBubbleDiffUpdates(diffResult);
                if (onComplete != null) onComplete.run();
            };

            if (targetRv != null && targetRv.isComputingLayout()) {
                targetRv.post(uiUpdate);
            } else {
                uiUpdate.run();
            }
        };

        if (!viewsToAnimate.isEmpty()) {
            int[] pendingAnimations = {viewsToAnimate.size()};
            for (View view : viewsToAnimate) {
                view.animate().cancel();
                view.animate()
                        .alpha(0f)
                        .translationX(-view.getWidth() * 0.4f)
                        .setDuration(200)
                        .setInterpolator(new AccelerateInterpolator())
                        .setListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                view.setAlpha(1f);
                                view.setTranslationX(0f);
                                pendingAnimations[0]--;
                                if (pendingAnimations[0] <= 0) {
                                    finishAction.run();
                                }
                            }
                        }).start();
            }
        } else {
            finishAction.run();
        }
    }

    public void updateMessageById(String messageId, String newText) {
        updateMessageTextById(messageId, newText);
    }

    public void updateMessageStatusById(String messageId, MessageStatus status) {
        if (messages == null || messages.isEmpty()) return;
        if (status == MessageStatus.READ) {
            markOutgoingMessagesAsReadUpTo(messageId);
            return;
        }
        if (messageId != null && !messageId.isEmpty()) {
            for (int i = messages.size() - 1; i >= 0; i--) {
                ChatMessage m = messages.get(i);
                if (messageId.equals(m.getMessageId())) {
                    m.setMessageStatus(status);
                    notifyItemChanged(i, "STATUS_UPDATE");
                    break;
                }
            }
        }
    }

    public void markOutgoingMessagesAsReadUpTo(String readMsgId) {
        if (messages == null || messages.isEmpty()) return;

        String cleanId = readMsgId;
        boolean markAll = (readMsgId == null || readMsgId.isEmpty() || "READ_ALL".equalsIgnoreCase(readMsgId));
        if (readMsgId != null && readMsgId.startsWith("READ_ALL:::")) {
            cleanId = readMsgId.substring(11);
        }

        int targetIndex = messages.size() - 1;
        if (!markAll && cleanId != null && !cleanId.isEmpty()) {
            int foundIdx = findPositionByMessageId(cleanId);
            if (foundIdx != -1) {
                targetIndex = foundIdx;
            }
        }

        for (int i = 0; i <= targetIndex && i < messages.size(); i++) {
            ChatMessage m = messages.get(i);
            if (m != null && m.isOutgoing() && m.getMessageStatus() != MessageStatus.READ) {
                m.setMessageStatus(MessageStatus.READ);
                notifyItemChanged(i, "STATUS_UPDATE");
            }
        }
    }

    public void markIncomingMessagesAsReadUpTo(String readMsgId) {
        if (messages == null || messages.isEmpty()) return;

        String cleanId = readMsgId;
        boolean markAll = (readMsgId == null || readMsgId.isEmpty() || "READ_ALL".equalsIgnoreCase(readMsgId));
        if (readMsgId != null && readMsgId.startsWith("READ_ALL:::")) {
            cleanId = readMsgId.substring(11);
        }

        int targetIndex = messages.size() - 1;
        if (!markAll && cleanId != null && !cleanId.isEmpty()) {
            int foundIdx = findPositionByMessageId(cleanId);
            if (foundIdx != -1) {
                targetIndex = foundIdx;
            }
        }

        for (int i = 0; i <= targetIndex && i < messages.size(); i++) {
            ChatMessage m = messages.get(i);
            if (m != null && !m.isOutgoing() && m.getMessageStatus() != MessageStatus.READ) {
                m.setMessageStatus(MessageStatus.READ);
                notifyItemChanged(i, "STATUS_UPDATE");
            }
        }
    }

    public boolean updateMessageTextById(String messageId, String newText) {
        if (messageId == null || messageId.isEmpty() || messages == null || messages.isEmpty()) return false;
        String cleanId = messageId.trim();

        // 1. Exact ID match
        for (int i = 0; i < messages.size(); i++) {
            ChatMessage m = messages.get(i);
            if (cleanId.equals(m.getMessageId()) || (m.getMessageId() != null && m.getMessageId().trim().equals(cleanId))) {
                m.setEdited(true);
                m.setText(newText);
                notifyItemChanged(i);
                return true;
            }
        }

        // 2. Partial ID match
        for (int i = 0; i < messages.size(); i++) {
            ChatMessage m = messages.get(i);
            if (m.getMessageId() != null && (cleanId.contains(m.getMessageId()) || m.getMessageId().contains(cleanId))) {
                m.setEdited(true);
                m.setText(newText);
                notifyItemChanged(i);
                return true;
            }
        }

        // 3. Fallback: last incoming (non-outgoing) message
        for (int i = messages.size() - 1; i >= 0; i--) {
            ChatMessage m = messages.get(i);
            if (!m.isOutgoing()) {
                m.setEdited(true);
                m.setText(newText);
                notifyItemChanged(i);
                return true;
            }
        }

        return false;
    }

    public boolean updateEditedMessage(ChatMessage editedMessage) {
        if (editedMessage == null || editedMessage.getMessageId() == null || messages == null || messages.isEmpty()) {
            return false;
        }
        String cleanId = editedMessage.getMessageId().trim();
        for (int i = 0; i < messages.size(); i++) {
            ChatMessage m = messages.get(i);
            if (m != null && m.getMessageId() != null && cleanId.equals(m.getMessageId().trim())) {
                m.setEdited(true);
                m.setText(editedMessage.getText());
                if (editedMessage.isMultiMedia()) {
                    m.setMediaItems(new ArrayList<>(editedMessage.getMediaItems()));
                    m.setMultiMediaStyle(editedMessage.getMultiMediaStyle());
                } else {
                    m.setMediaItems(new ArrayList<>());
                    m.setMultiMediaStyle(null);
                    m.setImagePath(editedMessage.getImagePath());
                }
                m.setImageBitmap(editedMessage.getImageBitmap());
                m.setFileName(editedMessage.getFileName());
                m.setFileSize(editedMessage.getFileSize());
                m.setVideoDuration(editedMessage.getVideoDuration());
                m.setTrackTitle(editedMessage.getTrackTitle());
                m.setArtistName(editedMessage.getArtistName());
                m.setAudioDuration(editedMessage.getAudioDuration());
                m.setStickerPackId(editedMessage.getStickerPackId());
                m.setStickerPackName(editedMessage.getStickerPackName());
                m.setWaveformChunks(editedMessage.getWaveformChunks());
                m.setMessageType(editedMessage.getMessageType());
                m.refreshSmartMessageType();
                notifyItemChanged(i);
                return true;
            }
        }
        return false;
    }

    public void updateMessageReactionById(String messageId, String reaction) {
        updateMessageReactionById(messageId, reaction, null);
    }

    public void updateMessageReactionById(String messageId, String reaction, String authorLogin) {
        if (messageId == null || messages.isEmpty()) return;
        String author = (authorLogin != null && !authorLogin.trim().isEmpty()) ? authorLogin : localUsername;
        for (int i = 0; i < messages.size(); i++) {
            if (messageId.equals(messages.get(i).getMessageId())) {
                messages.get(i).setReactionForUser(author, reaction);
                notifyItemChanged(i);
                break;
            }
        }
    }

    public void updateMessageByTimestamp(long timestamp, String newText) {
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i).getTimestamp() == timestamp) {
                messages.get(i).setEdited(true);
                messages.get(i).setText(newText);
                notifyItemChanged(i);
                break;
            }
        }
    }

    @Override
    public long getItemId(int position) {
        if (messages == null || position < 0 || position >= messages.size()) {
            return RecyclerView.NO_ID;
        }
        ChatMessage m = messages.get(position);
        if (m == null) return RecyclerView.NO_ID;
        String id = m.getMessageId();
        if (id != null && !id.isEmpty()) {
            long h = 0xcbf29ce484222325L;
            for (int i = 0; i < id.length(); i++) {
                h ^= id.charAt(i);
                h *= 0x100000001b3L;
            }
            return h == RecyclerView.NO_ID ? 1L : h;
        }
        long ts = m.getTimestamp();
        return ts == RecyclerView.NO_ID ? (position + 1L) : ts;
    }

    @Override
    public int getItemViewType(int position) {
        if (messages.get(position).isOutgoing()) {
            return VIEW_TYPE_OUTGOING;
        } else {
            return VIEW_TYPE_INCOMING;
        }
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == VIEW_TYPE_OUTGOING) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_message_outgoing, parent, false);
            return new OutgoingViewHolder(view);
        } else {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_message_incoming, parent, false);
            return new IncomingViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ChatMessage message = messages.get(position);
        boolean showDateHeader = false;
        if (position == 0) {
            showDateHeader = true;
        } else if (isDifferentDay(messages.get(position - 1).getTimestamp(), message.getTimestamp())) {
            showDateHeader = true;
        }

        ensureAppearanceCache(holder.itemView.getContext());
        ChatBubbleStyleManager.GroupPosition groupPos = getGroupPosition(position, showDateHeader);

        View v = holder.itemView;
        v.animate().cancel();
        applyRowGroupingPadding(v, groupPos);

        if (holder.getItemViewType() == VIEW_TYPE_OUTGOING) {
            ((OutgoingViewHolder) holder).bind(message, showDateHeader, groupPos, longClickListener, position);
        } else {
            ((IncomingViewHolder) holder).bind(message, showDateHeader, groupPos, longClickListener, position);
        }

        if (message.getMessageId() != null && message.getMessageId().equals(newlyAnimatedMessageId)) {
            newlyAnimatedMessageId = null;

            View bubble = (holder instanceof OutgoingViewHolder) ?
                    ((OutgoingViewHolder) holder).layoutOutgoingBubble :
                    ((holder instanceof IncomingViewHolder) ? ((IncomingViewHolder) holder).layoutIncomingBubble : null);
            if (bubble == null) bubble = holder.itemView;

            ChatAnimationHelper.animateMessagePopIn(bubble);
        } else {
            v.setAlpha(1f);
            v.setTranslationY(0f);
            v.setTranslationX(0f);

            View bubble = (holder instanceof OutgoingViewHolder) ?
                    ((OutgoingViewHolder) holder).layoutOutgoingBubble :
                    ((holder instanceof IncomingViewHolder) ? ((IncomingViewHolder) holder).layoutIncomingBubble : null);
            if (bubble != null) {
                bubble.animate().cancel();
                bubble.setAlpha(1f);
                bubble.setTranslationY(0f);
                bubble.setScaleX(1f);
                bubble.setScaleY(1f);
            }
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position, @NonNull List<Object> payloads) {
        if (!payloads.isEmpty()) {
            if (payloads.contains("SELECTION_CHANGE")) {
                if (position >= 0 && position < messages.size()) {
                    ChatMessage message = messages.get(position);
                    boolean isSelected = isSelectedInMultiMode(message);

                    holder.itemView.setAlpha(isSelected ? 0.85f : 1.0f);

                    View layoutSelectionCircle = (holder instanceof IncomingViewHolder) ?
                            ((IncomingViewHolder) holder).layoutSelectionCircle :
                            ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).layoutSelectionCircle : holder.itemView.findViewById(R.id.layoutSelectionCircle));
                    ImageView ivSelectionCheck = (holder instanceof IncomingViewHolder) ?
                            ((IncomingViewHolder) holder).ivSelectionCheck :
                            ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).ivSelectionCheck : holder.itemView.findViewById(R.id.ivSelectionCheck));

                    TextView tvText = (holder instanceof IncomingViewHolder) ?
                            ((IncomingViewHolder) holder).tvMessageText :
                            ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).tvMessageText : null);
                    if (tvText != null && tvText.getVisibility() == View.VISIBLE) {
                        tvText.setTextIsSelectable(!isMultiSelectionMode);
                    }

                    if (layoutSelectionCircle != null) {
                        if (isMultiSelectionMode) {
                            layoutSelectionCircle.setVisibility(View.VISIBLE);
                            if (ivSelectionCheck != null) {
                                if (isSelected) {
                                    ivSelectionCheck.setBackgroundResource(R.drawable.bg_circular_mode_active);
                                    ivSelectionCheck.setImageResource(R.drawable.ic_done);
                                    ivSelectionCheck.setAlpha(1.0f);
                                    ivSelectionCheck.setScaleX(0.75f);
                                    ivSelectionCheck.setScaleY(0.75f);
                                    ivSelectionCheck.animate()
                                            .scaleX(1.0f)
                                            .scaleY(1.0f)
                                            .setDuration(140)
                                            .setInterpolator(new FastOutSlowInInterpolator())
                                            .start();
                                } else {
                                    ivSelectionCheck.setBackgroundResource(R.drawable.bg_circular_mode_idle);
                                    ivSelectionCheck.setImageDrawable(null);
                                    ivSelectionCheck.setAlpha(0.6f);
                                    ivSelectionCheck.setScaleX(1.0f);
                                    ivSelectionCheck.setScaleY(1.0f);
                                }
                            }
                        } else {
                            layoutSelectionCircle.setVisibility(View.GONE);
                        }
                    }

                    View gridMedia = (holder instanceof IncomingViewHolder) ?
                            ((IncomingViewHolder) holder).layoutGridMedia :
                            ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).layoutGridMedia : holder.itemView.findViewById(R.id.layoutGridMedia));
                    if (gridMedia instanceof AdaptiveMediaGridView && gridMedia.getVisibility() == View.VISIBLE) {
                        updateGridSelectionVisuals((AdaptiveMediaGridView) gridMedia, message, true);
                    }

                    ViewPager2 vpSlider = (holder instanceof IncomingViewHolder) ?
                            ((IncomingViewHolder) holder).vpMediaSlider :
                            ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).vpMediaSlider : holder.itemView.findViewById(R.id.vpMediaSlider));
                    if (vpSlider != null && vpSlider.getVisibility() == View.VISIBLE) {
                        updateSliderSelectionVisuals(vpSlider, message, true);
                    }
                }
                return;
            }

            if (payloads.contains("VOICE_PROGRESS")) {
                View layoutVoiceContainer = (holder instanceof IncomingViewHolder) ?
                        ((IncomingViewHolder) holder).layoutVoiceContainer :
                        ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).layoutVoiceContainer : holder.itemView.findViewById(R.id.layoutVoiceContainer));
                if (layoutVoiceContainer != null && position >= 0 && position < messages.size()) {
                    ChatMessage msg = messages.get(position);
                    ImageButton btnPlay = (holder instanceof IncomingViewHolder) ?
                            ((IncomingViewHolder) holder).btnVoicePlayPause :
                            ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).btnVoicePlayPause : layoutVoiceContainer.findViewById(R.id.btnVoicePlayPause));
                    VoiceMessageItemView waveformView = (holder instanceof IncomingViewHolder) ?
                            ((IncomingViewHolder) holder).voiceWaveform :
                            ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).voiceWaveform : layoutVoiceContainer.findViewById(R.id.voiceWaveform));
                    TextView tvDuration = (holder instanceof IncomingViewHolder) ?
                            ((IncomingViewHolder) holder).tvVoiceDuration :
                            ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).tvVoiceDuration : layoutVoiceContainer.findViewById(R.id.tvVoiceDuration));

                    boolean isCurrentPlaying = Objects.equals(msg.getMessageId(), PrimeMediaPlaybackService.Companion.getCurrentVoiceMessageId());
                    PrimeMediaPlaybackService.PlaybackState state = PrimeMediaPlaybackService.Companion.getPlaybackState().getValue();
                    boolean isUserScrubbing = waveformView != null && waveformView.isScrubbing();

                    if (isCurrentPlaying && state instanceof PrimeMediaPlaybackService.PlaybackState.Playing) {
                        PrimeMediaPlaybackService.PlaybackState.Playing playing = (PrimeMediaPlaybackService.PlaybackState.Playing) state;
                        if (btnPlay != null) btnPlay.setImageResource(R.drawable.ic_media_pause);
                        if (waveformView != null) {
                            waveformView.setPlaying(true);
                            waveformView.setScrubbingEnabled(false);
                            if (!isUserScrubbing) {
                                waveformView.setProgress(playing.getProgress());
                            }
                        }
                        if (tvDuration != null && !isUserScrubbing) {
                            long curSec = Math.max(0L, (long)(playing.getDurationMs() * playing.getProgress() / 1000f));
                            tvDuration.setText(formatSingleDurationSec(curSec));
                        }
                    } else if (isCurrentPlaying && state instanceof PrimeMediaPlaybackService.PlaybackState.Paused) {
                        PrimeMediaPlaybackService.PlaybackState.Paused paused = (PrimeMediaPlaybackService.PlaybackState.Paused) state;
                        if (btnPlay != null) btnPlay.setImageResource(R.drawable.ic_media_play);
                        if (waveformView != null) {
                            waveformView.setPlaying(false);
                            waveformView.setScrubbingEnabled(true);
                            if (!isUserScrubbing) {
                                waveformView.setProgress(paused.getProgress());
                            }
                        }
                        if (tvDuration != null && !isUserScrubbing) {
                            long curSec = Math.max(0L, (long)(paused.getDurationMs() * paused.getProgress() / 1000f));
                            tvDuration.setText(formatSingleDurationSec(curSec));
                        }
                    } else {
                        if (btnPlay != null) btnPlay.setImageResource(R.drawable.ic_media_play);
                        if (waveformView != null) {
                            waveformView.setPlaying(false);
                            waveformView.setScrubbingEnabled(false);
                            if (!isUserScrubbing) {
                                waveformView.setProgress(0f);
                            }
                        }
                        if (tvDuration != null && !isUserScrubbing) {
                            tvDuration.setText(normalizeSingleDurationLabel(msg.getAudioDuration()));
                        }
                    }
                }
                return;
            } else if (payloads.contains("HIGHLIGHT")) {
                View view = holder.itemView;
                view.animate().cancel();
                ObjectAnimator flicker = ObjectAnimator.ofFloat(view, "alpha", 1f, 0.15f, 1f, 0.15f, 1f, 0.35f, 1f);
                flicker.setDuration(1200);
                flicker.setInterpolator(new AccelerateDecelerateInterpolator());
                flicker.start();
            } else if (payloads.contains("PROGRESS") || payloads.contains("STATUS_UPDATE")) {
                if (position >= 0 && position < messages.size()) {
                    ChatMessage message = messages.get(position);
                    ensureAppearanceCache(holder.itemView.getContext());
                    View layoutMessageProgress = (holder instanceof IncomingViewHolder) ?
                            ((IncomingViewHolder) holder).layoutMessageProgress :
                            ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).layoutMessageProgress : holder.itemView.findViewById(R.id.layoutMessageProgress));
                    com.messenger.prime.PrimeWaterLoadingView pbMessageProgress = (holder instanceof IncomingViewHolder) ?
                            ((IncomingViewHolder) holder).pbMessageProgress :
                            ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).pbMessageProgress : holder.itemView.findViewById(R.id.pbMessageProgress));
                    TextView tvMessageProgressPercent = (holder instanceof IncomingViewHolder) ?
                            ((IncomingViewHolder) holder).tvMessageProgressPercent :
                            ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).tvMessageProgressPercent : holder.itemView.findViewById(R.id.tvMessageProgressPercent));

                    if (layoutMessageProgress != null) {
                        if (message.getMessageStatus() == MessageStatus.SENDING && message.getSendingProgress() > 0 && message.getSendingProgress() < 100) {
                            layoutMessageProgress.setVisibility(View.VISIBLE);
                            if (pbMessageProgress != null) pbMessageProgress.setProgress(message.getSendingProgress());
                            if (tvMessageProgressPercent != null) tvMessageProgressPercent.setText(message.getSendingProgress() + "%");
                        } else {
                            layoutMessageProgress.setVisibility(View.GONE);
                        }
                    }

                    ImageView ivMessageStatus = (holder instanceof OutgoingViewHolder) ?
                            ((OutgoingViewHolder) holder).ivMessageStatus : holder.itemView.findViewById(R.id.ivMessageStatus);
                    if (ivMessageStatus != null) {
                        bindMessageStatusIcon(ivMessageStatus, message, position, holder instanceof OutgoingViewHolder, false);
                    }
                    if (holder instanceof OutgoingViewHolder && ((OutgoingViewHolder) holder).ivVideoNoteStatusBadge != null && message.isVideoNote()) {
                        bindMessageStatusIcon(((OutgoingViewHolder) holder).ivVideoNoteStatusBadge, message, position, true, true);
                    }
                }
                return;
            } else if (payloads.contains("RESUME_VIDEO_PREVIEW")) {
                if (position >= 0 && position < messages.size()) {
                    ChatMessage message = messages.get(position);
                    List<ChatMessage.MediaItem> items = message.getMediaItems();
                    if (items.size() == 1 && items.get(0).isVideo && !message.isSticker() && !message.isVideoNote()) {
                        View layoutSingleMedia = (holder instanceof IncomingViewHolder) ?
                                ((IncomingViewHolder) holder).layoutSingleMedia :
                                ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).layoutSingleMedia : holder.itemView.findViewById(R.id.layoutSingleMedia));
                        ImageView ivImage = (holder instanceof IncomingViewHolder) ?
                                ((IncomingViewHolder) holder).ivMessageImage :
                                ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).ivMessageImage : holder.itemView.findViewById(R.id.ivMessageImage));
                        com.messenger.prime.TextureVideoView vv = (holder instanceof IncomingViewHolder) ?
                                ((IncomingViewHolder) holder).videoMessagePreview :
                                ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).videoMessagePreview : holder.itemView.findViewById(R.id.videoMessagePreview));
                        ImageView ivPlay = (holder instanceof IncomingViewHolder) ?
                                ((IncomingViewHolder) holder).ivVideoPlayBadge :
                                ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).ivVideoPlayBadge : holder.itemView.findViewById(R.id.ivVideoPlayBadge));
                        TextView tvDur = (holder instanceof IncomingViewHolder) ?
                                ((IncomingViewHolder) holder).tvVideoDuration :
                                ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).tvVideoDuration : holder.itemView.findViewById(R.id.tvVideoDuration));
                        if (layoutSingleMedia != null && layoutSingleMedia.getVisibility() == View.VISIBLE && vv != null) {
                            startSingleVideoLivePreview(layoutSingleMedia, items.get(0), ivImage, vv, ivPlay, tvDur, false, message);
                        }
                    }
                }
                return;
            } else if (payloads.contains("MEDIA_RESIZE")) {
                if (position >= 0 && position < messages.size()) {
                    ChatMessage message = messages.get(position);
                    List<ChatMessage.MediaItem> items = message.getMediaItems();
                    if (items != null && !items.isEmpty() && !message.isVideoNote()) {
                        if (items.size() == 1) {
                            View layoutSingleMedia = (holder instanceof IncomingViewHolder) ?
                                    ((IncomingViewHolder) holder).layoutSingleMedia :
                                    ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).layoutSingleMedia : holder.itemView.findViewById(R.id.layoutSingleMedia));
                            ImageView ivImage = (holder instanceof IncomingViewHolder) ?
                                    ((IncomingViewHolder) holder).ivMessageImage :
                                    ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).ivMessageImage : holder.itemView.findViewById(R.id.ivMessageImage));
                            com.messenger.prime.TextureVideoView vv = (holder instanceof IncomingViewHolder) ?
                                    ((IncomingViewHolder) holder).videoMessagePreview :
                                    ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).videoMessagePreview : holder.itemView.findViewById(R.id.videoMessagePreview));
                            ImageView ivPlay = (holder instanceof IncomingViewHolder) ?
                                    ((IncomingViewHolder) holder).ivVideoPlayBadge :
                                    ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).ivVideoPlayBadge : holder.itemView.findViewById(R.id.ivVideoPlayBadge));
                            TextView tvDur = (holder instanceof IncomingViewHolder) ?
                                    ((IncomingViewHolder) holder).tvVideoDuration :
                                    ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).tvVideoDuration : holder.itemView.findViewById(R.id.tvVideoDuration));
                            if (layoutSingleMedia != null && layoutSingleMedia.getVisibility() == View.VISIBLE) {
                                bindSingleMediaItem(items.get(0), layoutSingleMedia, message, ivImage, vv, ivPlay, tvDur, holder.getBindingAdapterPosition());
                            }
                        } else if (items.size() > 1 && message.isGridMediaLayout()) {
                            View layoutGridMedia = (holder instanceof IncomingViewHolder) ?
                                    ((IncomingViewHolder) holder).layoutGridMedia :
                                    ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).layoutGridMedia : holder.itemView.findViewById(R.id.layoutGridMedia));
                            if (layoutGridMedia instanceof AdaptiveMediaGridView && layoutGridMedia.getVisibility() == View.VISIBLE) {
                                bindGridMediaItems(items, layoutGridMedia, message, position);
                            }
                        }
                        BubbleViewRefs mediaRefs = getBubbleViewRefs(holder);
                        View layoutMedia = mediaRefs != null ? mediaRefs.layoutMediaContainer : holder.itemView.findViewById(R.id.layoutMediaContainer);
                        TextView tvMsg = (holder instanceof IncomingViewHolder) ?
                                ((IncomingViewHolder) holder).tvMessageText :
                                ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).tvMessageText : holder.itemView.findViewById(R.id.tvMessageText));
                        int attW = getActiveAttachmentWidthPx(holder.itemView.getContext(), layoutMedia, null, null, null);
                        applyAttachmentWidthConstraints(holder.itemView, mediaRefs, tvMsg, holder.itemView.getContext(), attW);
                    }
                }
                return;
            } else if (payloads.contains("GROUPING_CHANGE")) {
                if (position >= 0 && position < messages.size()) {
                    ChatMessage msg = messages.get(position);
                    ensureAppearanceCache(holder.itemView.getContext());
                    boolean showDateHeader = (position == 0) || isDifferentDay(messages.get(position - 1).getTimestamp(), msg.getTimestamp());
                    ChatBubbleStyleManager.GroupPosition groupPos = getGroupPosition(position, showDateHeader);
                    applyRowGroupingPadding(holder.itemView, groupPos);
                    if (msg != null && !msg.isSticker() && !msg.isVideoNote()) {
                        BubbleViewRefs refs = getBubbleViewRefs(holder);
                        boolean isOutgoing = (holder instanceof OutgoingViewHolder);
                        if (refs != null && refs.layoutBubble != null) {
                            applyBubbleCornerRadius(refs.layoutBubble, isOutgoing, groupPos);
                        }
                    }
                }
                return;
            } else if (payloads.contains("APPEARANCE_UPDATE")) {
                if (position >= 0 && position < messages.size()) {
                    ChatMessage msg = messages.get(position);
                    Context ctx = holder.itemView.getContext();
                    ensureAppearanceCache(ctx);
                    boolean showDateHeader = (position == 0) || isDifferentDay(messages.get(position - 1).getTimestamp(), msg.getTimestamp());
                    ChatBubbleStyleManager.GroupPosition groupPos = getGroupPosition(position, showDateHeader);
                    applyRowGroupingPadding(holder.itemView, groupPos);

                    BubbleViewRefs refs = getBubbleViewRefs(holder);
                    boolean isOutgoing = (holder instanceof OutgoingViewHolder);
                    boolean isSticker = msg.isSticker();
                    boolean isVideoNote = msg.isVideoNote();

                    if (!isSticker && !isVideoNote && refs != null && refs.layoutBubble != null) {
                        applyBubbleCornerRadius(refs.layoutBubble, isOutgoing, groupPos);
                        boolean hasMediaVis = refs.layoutMediaContainer != null && refs.layoutMediaContainer.getVisibility() == View.VISIBLE;
                        if (!hasMediaVis) {
                            int[] bubblePadDp = ChatBubbleStyleManager.computeBubblePaddingDp(cachedBubbleConfig.getDensity());
                            int padH = Math.round(bubblePadDp[0] * cachedDensity);
                            int padV = Math.round(bubblePadDp[1] * cachedDensity);
                            if (refs.layoutBubble.getPaddingLeft() != padH
                                    || refs.layoutBubble.getPaddingTop() != padV
                                    || refs.layoutBubble.getPaddingRight() != padH
                                    || refs.layoutBubble.getPaddingBottom() != padV) {
                                refs.layoutBubble.setPadding(padH, padV, padH, padV);
                            }
                        }
                    }

                    TextView tvText = (holder instanceof IncomingViewHolder)
                            ? ((IncomingViewHolder) holder).tvMessageText
                            : ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).tvMessageText : null);
                    TextView tvTime = (holder instanceof IncomingViewHolder)
                            ? ((IncomingViewHolder) holder).tvMessageTime
                            : ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).tvMessageTime : null);
                    if (tvText != null && tvText.getVisibility() == View.VISIBLE) {
                        tvText.setTextSize(TypedValue.COMPLEX_UNIT_SP, cachedBubbleConfig.getTextSizeSp());
                        tvText.setTextColor(isOutgoing ? cachedOnAccentColor : cachedIncomingTextPrimary);
                    }
                    if (tvTime != null && !isSticker && !isVideoNote) {
                        tvTime.setTextColor(isOutgoing ? cachedOnAccentSecondary : cachedIncomingTextSecondary);
                    }
                    if (holder instanceof OutgoingViewHolder) {
                        OutgoingViewHolder ovh = (OutgoingViewHolder) holder;
                        if (ovh.ivMessageStatus != null && !isSticker && !isVideoNote) {
                            bindMessageStatusIcon(ovh.ivMessageStatus, msg, position, true, false);
                        }
                    }

                    if (refs != null && refs.layoutQuotedReply != null && refs.layoutQuotedReply.getVisibility() == View.VISIBLE) {
                        float quoteR = Math.max(8f * cachedDensity, Math.min(14f * cachedDensity, cachedBubbleRadiusPx - 4f * cachedDensity));
                        int quoteBg = isOutgoing ? cachedOnAccentOverlay : cachedIncomingCardBg;
                        int quoteAccent = (isOutgoing && cachedOutgoingPalette != null)
                                ? cachedOutgoingPalette.getAccentHighlight()
                                : cachedAccentColor;
                        applyCardSurfaceWithStroke(
                                refs.layoutQuotedReply,
                                quoteBg,
                                isOutgoing ? cachedOutgoingCardStroke : cachedIncomingCardStroke,
                                cachedDensity,
                                quoteR
                        );
                        if (refs.layoutQuotedReply instanceof ViewGroup && ((ViewGroup) refs.layoutQuotedReply).getChildCount() > 0) {
                            ((ViewGroup) refs.layoutQuotedReply).getChildAt(0).setBackgroundColor(quoteAccent);
                        }
                        TextView tvQuotedSender = (holder instanceof IncomingViewHolder)
                                ? ((IncomingViewHolder) holder).tvQuotedSender
                                : ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).tvQuotedSender : null);
                        TextView tvQuotedText = (holder instanceof IncomingViewHolder)
                                ? ((IncomingViewHolder) holder).tvQuotedText
                                : ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).tvQuotedText : null);
                        if (tvQuotedSender != null) tvQuotedSender.setTextColor(quoteAccent);
                        if (tvQuotedText != null) tvQuotedText.setTextColor(isOutgoing ? cachedOnAccentSecondary : cachedIncomingTextSecondary);
                    }

                    if (refs != null && refs.layoutVoiceContainer != null && refs.layoutVoiceContainer.getVisibility() == View.VISIBLE) {
                        float voiceRadius = Math.max(10f * cachedDensity, Math.min(18f * cachedDensity, cachedBubbleRadiusPx - 4f * cachedDensity));
                        applyCardSurfaceWithStroke(
                                refs.layoutVoiceContainer,
                                isOutgoing ? cachedOnAccentOverlay : cachedIncomingCardBg,
                                isOutgoing ? cachedOutgoingCardStroke : cachedIncomingCardStroke,
                                cachedDensity,
                                voiceRadius
                        );
                        if (refs.btnVoicePlayPause != null) {
                            applyCardSurface(refs.btnVoicePlayPause, isOutgoing ? cachedOutgoingBtnBg : cachedAccentColor, 22f * cachedDensity);
                            refs.btnVoicePlayPause.setImageTintList(ColorStateList.valueOf(isOutgoing ? cachedOutgoingBtnIcon : cachedOnAccentColor));
                        }
                        if (refs.tvVoiceDuration != null) {
                            refs.tvVoiceDuration.setTextColor(isOutgoing ? cachedOnAccentSecondary : cachedIncomingTextSecondary);
                        }
                        if (refs.voiceWaveform != null) {
                            refs.voiceWaveform.setBubbleTheme(isOutgoing, cachedIsDark, cachedAccentColor, cachedOutgoingBtnBg);
                        }
                    }

                    if (refs != null && refs.layoutFileContainer != null && refs.layoutFileContainer.getVisibility() == View.VISIBLE) {
                        float fileCardR = Math.max(10f * cachedDensity, Math.min(18f * cachedDensity, cachedBubbleRadiusPx - 4f * cachedDensity));
                        applyCardSurfaceWithStroke(
                                refs.layoutFileContainer,
                                isOutgoing ? cachedOnAccentOverlay : cachedIncomingCardBg,
                                isOutgoing ? cachedOutgoingCardStroke : cachedIncomingCardStroke,
                                cachedDensity,
                                fileCardR
                        );
                    }

                    if (refs != null && refs.layoutMusicContainer != null && refs.layoutMusicContainer.getVisibility() == View.VISIBLE) {
                        float musicCardR = Math.max(10f * cachedDensity, Math.min(18f * cachedDensity, cachedBubbleRadiusPx - 4f * cachedDensity));
                        applyCardSurfaceWithStroke(
                                refs.layoutMusicContainer,
                                isOutgoing ? cachedOnAccentOverlay : cachedIncomingCardBg,
                                isOutgoing ? cachedOutgoingCardStroke : cachedIncomingCardStroke,
                                cachedDensity,
                                musicCardR
                        );
                    }

                    if (refs != null && refs.layoutLinkPreview != null && refs.layoutLinkPreview.getVisibility() == View.VISIBLE) {
                        float linkR = Math.max(10f * cachedDensity, Math.min(18f * cachedDensity, cachedBubbleRadiusPx - 4f * cachedDensity));
                        applyCardSurfaceWithStroke(
                                refs.layoutLinkPreview,
                                isOutgoing ? cachedOnAccentOverlay : cachedIncomingCardBg,
                                isOutgoing ? cachedOutgoingCardStroke : cachedIncomingCardStroke,
                                cachedDensity,
                                linkR
                        );
                    }

                    LinearLayout checklistContainer = (holder instanceof IncomingViewHolder)
                            ? ((IncomingViewHolder) holder).layoutChecklistContainer
                            : ((holder instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) holder).layoutChecklistContainer : null);
                    if (checklistContainer != null && checklistContainer.getVisibility() == View.VISIBLE) {
                        NotesHelper.ParsedChecklist parsed = NotesHelper.parseChecklist(msg.getCleanText());
                        if (parsed != null) {
                            float[] touchRaw = (holder instanceof IncomingViewHolder)
                                    ? ((IncomingViewHolder) holder).lastTouchRaw
                                    : ((OutgoingViewHolder) holder).lastTouchRaw;
                            bindChecklistView(checklistContainer, msg, parsed, position, isOutgoing, holder.itemView, touchRaw);
                        }
                    }
                }
                return;
            } else if (payloads.contains("MUSIC_STATE")) {
                if (position >= 0 && position < messages.size()) {
                    ChatMessage msg = messages.get(position);
                    Context mCtx = holder.itemView.getContext();
                    ensureAppearanceCache(mCtx);
                    BubbleViewRefs refs = getBubbleViewRefs(holder);
                    TrackItem currentTrack = PrimeMusicManager.INSTANCE.getCurrentTrack();
                    boolean managerPlaying = PrimeMusicManager.INSTANCE.isPlaying();
                    long curPos = PrimeMusicManager.INSTANCE.getCurrentPosition();
                    long curDur = Math.max(1L, PrimeMusicManager.INSTANCE.getCurrentDuration());

                    View layoutMusicContainer = refs != null ? refs.layoutMusicContainer : holder.itemView.findViewById(R.id.layoutMusicContainer);
                    if (layoutMusicContainer != null && layoutMusicContainer.getVisibility() == View.VISIBLE && msg.isMusic()) {
                        String path = msg.getImagePath() != null ? msg.getImagePath() : "";
                        boolean isThisTrack = currentTrack != null && path.equals(currentTrack.getPath());
                        boolean isPlayingThis = managerPlaying && isThisTrack;
                        ImageView btnPlay = refs != null ? refs.btnMusicPlayPause : layoutMusicContainer.findViewById(R.id.btnMusicPlayPause);
                        ProgressBar pb = refs != null ? refs.pbMusicProgress : layoutMusicContainer.findViewById(R.id.pbMusicProgress);
                        if (btnPlay != null) {
                            btnPlay.setImageResource(isPlayingThis ? R.drawable.ic_media_pause : R.drawable.ic_media_play);
                        }
                        if (pb != null) {
                            if (isThisTrack) {
                                pb.setProgress((int) Math.max(0L, Math.min(100L, (curPos * 100L) / curDur)));
                            } else {
                                pb.setProgress(0);
                            }
                        }
                    }

                    View layoutLinkPreviewMusicCard = refs != null ? refs.layoutLinkPreviewMusicCard : holder.itemView.findViewById(R.id.layoutLinkPreviewMusicCard);
                    View layoutLinkPreview = refs != null ? refs.layoutLinkPreview : holder.itemView.findViewById(R.id.layoutLinkPreview);
                    if (layoutLinkPreviewMusicCard != null && layoutLinkPreviewMusicCard.getVisibility() == View.VISIBLE && layoutLinkPreview != null) {
                        Object streamObj = layoutLinkPreviewMusicCard.getTag(R.id.tag_media_path_key);
                        String streamUrl = (streamObj instanceof String) ? (String) streamObj : null;
                        Object urlObj = layoutLinkPreview.getTag(R.id.photoRootContainer);
                        String sourceUrl = (urlObj instanceof String) ? (String) urlObj : null;
                        if (streamUrl != null && !streamUrl.isEmpty()) {
                            boolean isThisTrack = currentTrack != null &&
                                    (streamUrl.equals(currentTrack.getPath()) || (sourceUrl != null && sourceUrl.equals(currentTrack.getSourceUrl())));
                            boolean isPlayingThis = managerPlaying && isThisTrack;
                            ImageButton btnMusicLinkPlay = refs != null ? refs.btnMusicLinkPlay : layoutLinkPreviewMusicCard.findViewById(R.id.btnMusicLinkPlay);
                            ProgressBar pbMusicLinkProgress = refs != null ? refs.pbMusicLinkProgress : layoutLinkPreviewMusicCard.findViewById(R.id.pbMusicLinkProgress);
                            if (btnMusicLinkPlay != null) {
                                btnMusicLinkPlay.setImageResource(isPlayingThis ? R.drawable.ic_media_pause : R.drawable.ic_media_play);
                            }
                            if (pbMusicLinkProgress != null) {
                                if (isThisTrack) {
                                    pbMusicLinkProgress.setVisibility(View.VISIBLE);
                                    pbMusicLinkProgress.setProgress((int) Math.max(0L, Math.min(100L, (curPos * 100L) / curDur)));
                                } else {
                                    pbMusicLinkProgress.setVisibility(View.GONE);
                                    pbMusicLinkProgress.setProgress(0);
                                }
                            }
                        }
                    }
                }
                return;
            }
        }
        super.onBindViewHolder(holder, position, payloads);
    }

    public void notifyMusicStateChanged() {
        if (messages == null || messages.isEmpty()) return;
        for (int i = 0; i < messages.size(); i++) {
            ChatMessage msg = messages.get(i);
            if (msg == null) continue;
            if (msg.isMusic()) {
                notifyItemChanged(i, "MUSIC_STATE");
                continue;
            }
            String url = extractUrl(msg.getText());
            if (url != null && ExternalMusicSupport.isMusicUrl(url)) {
                notifyItemChanged(i, "MUSIC_STATE");
            }
        }
    }

    public int findPositionByMessageId(String messageId) {
        if (messageId == null || messages == null || messages.isEmpty()) return -1;
        for (int i = 0; i < messages.size(); i++) {
            if (messageId.equals(messages.get(i).getMessageId())) {
                return i;
            }
        }
        return -1;
    }

    public ChatMessage findMessageById(String messageId) {
        int pos = findPositionByMessageId(messageId);
        return pos != -1 ? messages.get(pos) : null;
    }

    public int findPositionByQuery(String query, int startFromIndex) {
        if (query == null || query.trim().isEmpty() || messages == null || messages.isEmpty()) return -1;
        String lowerQuery = query.trim().toLowerCase(Locale.getDefault());
        int size = messages.size();
        for (int i = Math.max(0, startFromIndex); i < size; i++) {
            ChatMessage msg = messages.get(i);
            if (msg.getText() != null && msg.getText().toLowerCase(Locale.getDefault()).contains(lowerQuery)) {
                return i;
            }
            if (msg.getFileName() != null && msg.getFileName().toLowerCase(Locale.getDefault()).contains(lowerQuery)) {
                return i;
            }
        }
        return -1;
    }

    public void highlightMessageAtPosition(int position) {
        if (position >= 0 && position < getItemCount()) {
            notifyItemChanged(position, "HIGHLIGHT");
        }
    }

    @Override
    public void onViewRecycled(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewRecycled(holder);
        holder.itemView.animate().cancel();
        holder.itemView.setAlpha(1f);
        holder.itemView.setTranslationY(0f);
        holder.itemView.setTranslationX(0f);

        View bubble = null;
        if (holder instanceof OutgoingViewHolder) {
            OutgoingViewHolder ovh = (OutgoingViewHolder) holder;
            bubble = ovh.layoutOutgoingBubble;
            if (ovh.layoutSingleMedia != null) ovh.layoutSingleMedia.setAlpha(1f);
            if (ovh.layoutGridMedia != null) ovh.layoutGridMedia.setAlpha(1f);
            if (ovh.layoutSliderMedia != null) ovh.layoutSliderMedia.setAlpha(1f);
        } else if (holder instanceof IncomingViewHolder) {
            IncomingViewHolder ivh = (IncomingViewHolder) holder;
            bubble = ivh.layoutIncomingBubble;
            if (ivh.layoutSingleMedia != null) ivh.layoutSingleMedia.setAlpha(1f);
            if (ivh.layoutGridMedia != null) ivh.layoutGridMedia.setAlpha(1f);
            if (ivh.layoutSliderMedia != null) ivh.layoutSliderMedia.setAlpha(1f);
        }

        if (bubble != null) {
            bubble.animate().cancel();
            bubble.setAlpha(1f);
            bubble.setTranslationY(0f);
            bubble.setTranslationX(0f);
            bubble.setScaleX(1f);
            bubble.setScaleY(1f);
        }

        stopVideoPreviewInViewHolder(holder);
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewDetachedFromWindow(holder);
        stopVideoPreviewInViewHolder(holder);
    }

    private void stopVideoPreviewInViewHolder(RecyclerView.ViewHolder holder) {
        if (holder == null) return;

        com.messenger.prime.TextureVideoView vv = null;
        ImageView ivImage = null;
        TextView tvDur = null;
        if (holder instanceof IncomingViewHolder) {
            vv = ((IncomingViewHolder) holder).videoMessagePreview;
            ivImage = ((IncomingViewHolder) holder).ivMessageImage;
            tvDur = ((IncomingViewHolder) holder).tvVideoDuration;
        } else if (holder instanceof OutgoingViewHolder) {
            vv = ((OutgoingViewHolder) holder).videoMessagePreview;
            ivImage = ((OutgoingViewHolder) holder).ivMessageImage;
            tvDur = ((OutgoingViewHolder) holder).tvVideoDuration;
        }
        if (vv != null) {
            vv.removeCallbacks(null);
            vv.setOnProgressUpdateListener(null);
            vv.setOnFirstFrameRenderedListener(null);
            vv.setOnPlaybackErrorListener(null);
            vv.setTag(R.id.tag_media_path_key, null);
            vv.setAlpha(0f);
            try {
                vv.stopPlayback();
                vv.setVisibility(View.GONE);
            } catch (Exception ignored) {}
        }
        if (ivImage != null && ivImage.getVisibility() != View.VISIBLE) {
            ivImage.setVisibility(View.VISIBLE);
        }
        if (tvDur != null && tvDur.getTag() instanceof String) {
            tvDur.setText(normalizeSingleDurationLabel((String) tvDur.getTag()));
        }

        com.messenger.prime.TextureVideoView vvNote = holder.itemView.findViewById(R.id.vvVideoNotePlayer);
        if (vvNote != null) {
            try {
                if (vvNote.isPlaying()) {
                    vvNote.pause();
                    vvNote.stopPlayback();
                }
                vvNote.setVisibility(View.GONE);
            } catch (Exception ignored) {}
        }
    }

    public void cleanup() {
        stopVideoProgressAnimation();
        videoProgressHandler.removeCallbacksAndMessages(null);
        if (mRecyclerView != null) {
            for (int i = 0; i < mRecyclerView.getChildCount(); i++) {
                View child = mRecyclerView.getChildAt(i);
                RecyclerView.ViewHolder vh = mRecyclerView.getChildViewHolder(child);
                stopVideoPreviewInViewHolder(vh);
            }
        }
        currentlyPlayingVideoNote = null;
        currentlyPlayingPosition = -1;
    }

    public void resumeVisibleVideoPreviews(RecyclerView recyclerView) {
        if (recyclerView == null || isScrolling) return;
        for (int i = 0; i < recyclerView.getChildCount(); i++) {
            View child = recyclerView.getChildAt(i);
            RecyclerView.ViewHolder vh = recyclerView.getChildViewHolder(child);
            if (vh != null) {
                int pos = vh.getBindingAdapterPosition();
                if (pos >= 0 && pos < messages.size()) {
                    ChatMessage msg = messages.get(pos);
                    if (msg != null && !msg.isSticker() && !msg.isVideoNote() && !msg.isFile() && !msg.isMusic()) {
                        List<ChatMessage.MediaItem> items = msg.getMediaItems();
                        if (items.size() == 1 && items.get(0).isVideo) {
                            View layoutSingleMedia = (vh instanceof IncomingViewHolder) ?
                                    ((IncomingViewHolder) vh).layoutSingleMedia :
                                    ((vh instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) vh).layoutSingleMedia : vh.itemView.findViewById(R.id.layoutSingleMedia));
                            ImageView ivImage = (vh instanceof IncomingViewHolder) ?
                                    ((IncomingViewHolder) vh).ivMessageImage :
                                    ((vh instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) vh).ivMessageImage : vh.itemView.findViewById(R.id.ivMessageImage));
                            com.messenger.prime.TextureVideoView vv = (vh instanceof IncomingViewHolder) ?
                                    ((IncomingViewHolder) vh).videoMessagePreview :
                                    ((vh instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) vh).videoMessagePreview : vh.itemView.findViewById(R.id.videoMessagePreview));
                            ImageView ivPlay = (vh instanceof IncomingViewHolder) ?
                                    ((IncomingViewHolder) vh).ivVideoPlayBadge :
                                    ((vh instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) vh).ivVideoPlayBadge : vh.itemView.findViewById(R.id.ivVideoPlayBadge));
                            TextView tvDur = (vh instanceof IncomingViewHolder) ?
                                    ((IncomingViewHolder) vh).tvVideoDuration :
                                    ((vh instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) vh).tvVideoDuration : vh.itemView.findViewById(R.id.tvVideoDuration));
                            if (layoutSingleMedia != null && layoutSingleMedia.getVisibility() == View.VISIBLE && vv != null) {
                                startSingleVideoLivePreview(layoutSingleMedia, items.get(0), ivImage, vv, ivPlay, tvDur, false, msg);
                            }
                        } else if (items.size() > 1 && !msg.isGridMediaLayout()) {
                            ViewPager2 vpSlider = (vh instanceof IncomingViewHolder) ?
                                    ((IncomingViewHolder) vh).vpMediaSlider :
                                    ((vh instanceof OutgoingViewHolder) ? ((OutgoingViewHolder) vh).vpMediaSlider : vh.itemView.findViewById(R.id.vpMediaSlider));
                            if (vpSlider != null && vpSlider.getVisibility() == View.VISIBLE && vpSlider.getAdapter() instanceof MediaSliderAdapter) {
                                ((MediaSliderAdapter) vpSlider.getAdapter()).resumeVisiblePreviews(vpSlider);
                            }
                        }
                    }
                }
            }
        }
    }

    public ChatMessage getMessageAt(int position) {
        if (position >= 0 && position < messages.size()) {
            return messages.get(position);
        }
        return null;
    }

    public long getMessageTimestamp(int position) {
        if (position >= 0 && position < messages.size()) {
            return messages.get(position).getTimestamp();
        }
        return 0;
    }

    public int findDateSectionStartPosition(int currentVisiblePos) {
        if (messages == null || messages.isEmpty()) return -1;
        if (currentVisiblePos < 0) currentVisiblePos = 0;
        if (currentVisiblePos >= messages.size()) currentVisiblePos = messages.size() - 1;

        long currentTs = messages.get(currentVisiblePos).getTimestamp();
        if (currentTs <= 0) return currentVisiblePos;

        int startPos = currentVisiblePos;
        for (int i = currentVisiblePos; i >= 0; i--) {
            long ts = messages.get(i).getTimestamp();
            if (ts > 0 && !isDifferentDay(ts, currentTs)) {
                startPos = i;
            } else if (ts > 0 && isDifferentDay(ts, currentTs)) {
                break;
            }
        }

        if (startPos == currentVisiblePos && startPos > 0) {
            long prevTs = messages.get(startPos - 1).getTimestamp();
            if (prevTs > 0) {
                for (int i = startPos - 1; i >= 0; i--) {
                    long ts = messages.get(i).getTimestamp();
                    if (ts > 0 && !isDifferentDay(ts, prevTs)) {
                        startPos = i;
                    } else if (ts > 0 && isDifferentDay(ts, prevTs)) {
                        break;
                    }
                }
            }
        }

        return startPos;
    }

    private static boolean isDifferentDay(long t1, long t2) {
        if (t1 <= 0 || t2 <= 0) return false;
        long offset1 = java.util.TimeZone.getDefault().getOffset(t1);
        long offset2 = java.util.TimeZone.getDefault().getOffset(t2);
        return (t1 + offset1) / 86400000L != (t2 + offset2) / 86400000L;
    }

    private static final ThreadLocal<Calendar> nowCalendarThreadLocal =
            ThreadLocal.withInitial(Calendar::getInstance);
    private static final ThreadLocal<Calendar> msgCalendarThreadLocal =
            ThreadLocal.withInitial(Calendar::getInstance);

    public static String getDateHeaderString(long timestamp) {
        if (timestamp <= 0) return "";
        Calendar now = nowCalendarThreadLocal.get();
        Calendar msgCal = msgCalendarThreadLocal.get();
        if (now == null || msgCal == null) {
            return dateHeaderFormatter.get().format(new Date(timestamp));
        }
        now.setTimeInMillis(System.currentTimeMillis());
        msgCal.setTimeInMillis(timestamp);

        if (now.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)) {
            return "Сегодня";
        }

        now.add(Calendar.DAY_OF_YEAR, -1);
        if (now.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)) {
            return "Вчера";
        }

        return dateHeaderFormatter.get().format(new Date(timestamp));
    }

    private void setAnimation(View viewToAnimate) {
        if (PrimeTransitions.areAnimationsDisabled(viewToAnimate.getContext())) {
            viewToAnimate.setAlpha(1f);
            viewToAnimate.setTranslationY(0f);
            return;
        }
        viewToAnimate.setAlpha(0f);
        viewToAnimate.setTranslationY(20f);
        viewToAnimate.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(200)
                .start();
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }



    private static final ThreadLocal<SimpleDateFormat> dateHeaderFormatter =
            ThreadLocal.withInitial(() -> new SimpleDateFormat("d MMM", Locale.getDefault()));

    private static final ThreadLocal<SimpleDateFormat> timeFormatter = 
            ThreadLocal.withInitial(() -> new SimpleDateFormat("HH:mm", Locale.getDefault()));

    private static String formatTime(ChatMessage message) {
        if (message == null) return "00:00";
        String cached = message.getCachedFormattedTime();
        if (cached != null) return cached;

        String baseTime;
        long timestamp = message.getTimestamp();
        if (timestamp <= 0) {
            String fallback = message.getTime();
            baseTime = fallback != null ? fallback : "00:00";
        } else {
            baseTime = timeFormatter.get().format(new Date(timestamp));
        }
        String res = message.isEdited() ? "ред. " + baseTime : baseTime;
        message.setCachedFormattedTime(res);
        return res;
    }

    private static String formatTime(long timestamp, String fallbackTime, boolean isEdited) {
        String baseTime;
        if (timestamp <= 0) {
            baseTime = fallbackTime != null ? fallbackTime : "";
        } else {
            baseTime = timeFormatter.get().format(new Date(timestamp));
        }
        return isEdited ? "ред. " + baseTime : baseTime;
    }

    public static void showFullScreenMedia(Context context, View view, ChatMessage clickedMessage, List<ChatMessage> allMessages) {
        showFullScreenMedia(context, view, clickedMessage, allMessages, 0);
    }

    public static void showFullScreenMedia(Context context, View view, ChatMessage clickedMessage, List<ChatMessage> allMessages, int selectedMediaIndex) {
        if (context == null) return;
        Activity act = getActivityFromContext(context);
        if (act instanceof ChatPersonActivity) {
            ((ChatPersonActivity) act).setOpeningSubActivity(true);
        }

        MediaPlayerActivity.MediaGallerySelection selection = MediaPlayerActivity.buildMediaGallerySelection(clickedMessage, allMessages, selectedMediaIndex);
        if (selection == null) return;
        List<ChatMessage> mediaMessages = selection.mediaMessages;
        int startIndex = selection.startIndex;

        MediaPlayerActivity.setSharedMediaList(mediaMessages, startIndex);

        Intent intent = new Intent(context, MediaPlayerActivity.class);
        if (clickedMessage != null && clickedMessage.getMessageId() != null) {
            String heroId = clickedMessage.getMessageId();
            if (clickedMessage.isMultiMedia() || (clickedMessage.getImagePath() != null && clickedMessage.getImagePath().startsWith("MULTI:"))) {
                heroId = heroId + "_item_" + Math.max(0, selectedMediaIndex);
            }
            intent.putExtra(MediaPlayerActivity.EXTRA_MEDIA_ID, heroId);
        }
        if (view != null) {
            int[] location = new int[2];
            view.getLocationOnScreen(location);
            Rect rect = new Rect(location[0], location[1], location[0] + view.getWidth(), location[1] + view.getHeight());
            intent.putExtra(MediaPlayerActivity.EXTRA_RECT, rect);
            Object radTag = view.getTag(R.id.tag_clip_radius_key);
            float cornerRadius = (radTag instanceof Float) ? (Float) radTag : ColorAccentManager.getBubbleCornerRadiusPx(context);
            intent.putExtra(MediaPlayerActivity.EXTRA_CORNER_RADIUS_PX, cornerRadius);
            if (view.getWidth() > 0 && view.getHeight() > 0) {
                intent.putExtra(MediaPlayerActivity.EXTRA_MEDIA_ASPECT, (float) view.getWidth() / (float) view.getHeight());
            }
        }
        if (context instanceof android.app.Activity && view != null) {
            PrimeTransitions.startMediaActivityWithHero((android.app.Activity) context, intent);
        } else if (context instanceof android.app.Activity) {
            PrimeTransitions.startActivityWithTransition((android.app.Activity) context, intent);
        } else {
            context.startActivity(intent);
        }
    }

    public static void showFullScreenPhoto(Context context, View view, Bitmap bitmap, String path) {
        ChatMessage dummy = new ChatMessage("", "", "", false);
        dummy.setImageBitmap(bitmap);
        dummy.setImagePath(path);
        dummy.setMessageType(ChatMessage.MessageType.IMAGE);
        showFullScreenMedia(context, view, dummy, null);
    }

    public static void showFullScreenPhoto(Context context, Bitmap bitmap, String path) {
        ChatMessage dummy = new ChatMessage("", "", "", false);
        dummy.setImageBitmap(bitmap);
        dummy.setImagePath(path);
        dummy.setMessageType(ChatMessage.MessageType.IMAGE);
        showFullScreenMedia(context, null, dummy, null);
    }

    public static String formatFileSize(long bytes) {
        return ChatFileHelper.formatFileSizeTabular(bytes);
    }

    private int resolveLinkPreviewHeroWidthPx(Context context, int attachmentWidthPx) {
        if (attachmentWidthPx > 0) return attachmentWidthPx;
        ensureAppearanceCache(context);
        android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int maxAvailable = Math.max((int) (210 * cachedDensity), dm.widthPixels - (int) (106 * cachedDensity));
        return Math.min((int) (276 * cachedDensity), maxAvailable);
    }

    private int resolveMusicLinkCardWidthPx(Context context, int attachmentWidthPx) {
        if (attachmentWidthPx > 0) return attachmentWidthPx;
        ensureAppearanceCache(context);
        android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int maxAvailable = Math.max((int) (224 * cachedDensity), dm.widthPixels - (int) (106 * cachedDensity));
        return Math.min((int) (276 * cachedDensity), maxAvailable);
    }

    private void setViewWidthIfChanged(View view, int targetW) {
        if (view == null) return;
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp != null && lp.width != targetW) {
            lp.width = targetW;
            view.setLayoutParams(lp);
        }
    }

    private void bindLinkPreview(View itemView, BubbleViewRefs refs, String messageText, ChatMessage message, int attachmentWidthPx) {
        View layoutLinkPreview = refs != null ? refs.layoutLinkPreview : itemView.findViewById(R.id.layoutLinkPreview);
        View layoutLinkPreviewMediaContainer = refs != null ? refs.layoutLinkPreviewMediaContainer : itemView.findViewById(R.id.layoutLinkPreviewMediaContainer);
        ImageView ivLinkPreviewImage = refs != null ? refs.ivLinkPreviewImage : itemView.findViewById(R.id.ivLinkPreviewImage);
        ImageView ivLinkPreviewPlayBadge = refs != null ? refs.ivLinkPreviewPlayBadge : itemView.findViewById(R.id.ivLinkPreviewPlayBadge);
        View layoutLinkPreviewStandardRow = refs != null ? refs.layoutLinkPreviewStandardRow : itemView.findViewById(R.id.layoutLinkPreviewStandardRow);
        View layoutLinkPreviewMusicCard = refs != null ? refs.layoutLinkPreviewMusicCard : itemView.findViewById(R.id.layoutLinkPreviewMusicCard);
        View vLinkPreviewAccentBar = refs != null ? refs.vLinkPreviewAccentBar : itemView.findViewById(R.id.vLinkPreviewAccentBar);
        TextView tvLinkPreviewTitle = refs != null ? refs.tvLinkPreviewTitle : itemView.findViewById(R.id.tvLinkPreviewTitle);
        TextView tvLinkPreviewDescription = refs != null ? refs.tvLinkPreviewDescription : itemView.findViewById(R.id.tvLinkPreviewDescription);
        TextView tvLinkPreviewUrl = refs != null ? refs.tvLinkPreviewUrl : itemView.findViewById(R.id.tvLinkPreviewUrl);

        if (layoutLinkPreview != null) {
            String url = extractUrl(messageText);
            if (url != null && !url.trim().isEmpty()) {
                Context ctx = itemView.getContext();
                ensureAppearanceCache(ctx);
                boolean isOutgoing = message != null && message.isOutgoing();
                float cardRadius = Math.max(10f * cachedDensity, Math.min(18f * cachedDensity, cachedBubbleRadiusPx - 4f * cachedDensity));
                int strokeColor = isOutgoing ? cachedOutgoingCardStroke : cachedIncomingCardStroke;
                applyCardSurfaceWithStroke(
                        layoutLinkPreview,
                        isOutgoing ? cachedOnAccentOverlay : cachedIncomingCardBg,
                        strokeColor,
                        cachedDensity,
                        cardRadius
                );

                layoutLinkPreview.setTag(R.id.photoRootContainer, url);
                layoutLinkPreview.setVisibility(View.VISIBLE);
                int compactWidth = attachmentWidthPx > 0 ? attachmentWidthPx : ViewGroup.LayoutParams.MATCH_PARENT;
                setViewWidthIfChanged(layoutLinkPreview, compactWidth);

                if (layoutLinkPreviewMediaContainer != null) {
                    layoutLinkPreviewMediaContainer.setVisibility(View.GONE);
                }
                if (ivLinkPreviewPlayBadge != null) {
                    ivLinkPreviewPlayBadge.setVisibility(View.GONE);
                }
                if (layoutLinkPreviewMusicCard != null) {
                    layoutLinkPreviewMusicCard.setVisibility(View.GONE);
                    layoutLinkPreviewMusicCard.setTag(R.id.tag_media_path_key, null);
                }
                if (layoutLinkPreviewStandardRow != null) {
                    layoutLinkPreviewStandardRow.setVisibility(View.VISIBLE);
                }

                String domain = url;
                try {
                    Uri uri = Uri.parse(url.startsWith("http") ? url : "https://" + url);
                    if (uri.getHost() != null) domain = uri.getHost();
                } catch (Exception ignored) {}

                final int titleColor = (isOutgoing && cachedOutgoingPalette != null)
                        ? cachedOutgoingPalette.getAccentHighlight()
                        : cachedAccentColor;
                final int descColor = isOutgoing ? cachedOnAccentColor : cachedIncomingTextPrimary;
                final int urlColor = isOutgoing ? cachedOnAccentSecondary : cachedIncomingTextSecondary;
                if (vLinkPreviewAccentBar != null) {
                    android.graphics.drawable.GradientDrawable barDrawable = new android.graphics.drawable.GradientDrawable();
                    barDrawable.setColor(titleColor);
                    barDrawable.setCornerRadius(2f * cachedDensity);
                    vLinkPreviewAccentBar.setBackground(barDrawable);
                }
                if (tvLinkPreviewTitle != null) {
                    tvLinkPreviewTitle.setText(domain);
                    tvLinkPreviewTitle.setTextColor(titleColor);
                }
                if (tvLinkPreviewUrl != null) {
                    tvLinkPreviewUrl.setText(url);
                    tvLinkPreviewUrl.setTextColor(urlColor);
                }
                if (tvLinkPreviewDescription != null) {
                    tvLinkPreviewDescription.setVisibility(View.GONE);
                    tvLinkPreviewDescription.setTextColor(descColor);
                }
                if (ivLinkPreviewImage != null) {
                    ivLinkPreviewImage.setImageTintList(null);
                    if (isActivityValid(ctx)) {
                        Glide.with(ctx).clear(ivLinkPreviewImage);
                    }
                    if (ivLinkPreviewImage instanceof ShapeableImageView) {
                        float imgR = Math.max(8f * cachedDensity, cardRadius - 2f * cachedDensity);
                        applyShapeAppearanceIfChanged((ShapeableImageView) ivLinkPreviewImage, imgR, imgR, imgR, imgR);
                    }
                }

                final boolean isPlayableVideo = ExternalVideoSupport.isAutoPlayableVideoUrl(url);

                LinkPreviewManager.getInstance().fetchPreview(url, data -> {
                    if (data != null && itemView.isAttachedToWindow()) {
                        if (!url.equals(layoutLinkPreview.getTag(R.id.photoRootContainer))) {
                            return; // View was recycled for another URL
                        }
                        if (data.isMusic && layoutLinkPreviewMusicCard != null) {
                            bindMusicLinkCard(
                                    itemView,
                                    refs,
                                    layoutLinkPreview,
                                    layoutLinkPreviewMediaContainer,
                                    layoutLinkPreviewStandardRow,
                                    layoutLinkPreviewMusicCard,
                                    message,
                                    data,
                                    attachmentWidthPx,
                                    isOutgoing,
                                    cardRadius
                            );
                            return;
                        }

                        if (layoutLinkPreviewMusicCard != null) {
                            layoutLinkPreviewMusicCard.setVisibility(View.GONE);
                        }
                        if (layoutLinkPreviewStandardRow != null) {
                            layoutLinkPreviewStandardRow.setVisibility(View.VISIBLE);
                        }
                        if (tvLinkPreviewTitle != null && data.title != null && !data.title.isEmpty()) {
                            tvLinkPreviewTitle.setText(data.title);
                        }
                        if (tvLinkPreviewDescription != null && data.description != null && !data.description.isEmpty()) {
                            tvLinkPreviewDescription.setText(data.description);
                            tvLinkPreviewDescription.setVisibility(View.VISIBLE);
                        }
                        if (tvLinkPreviewUrl != null && data.domain != null && !data.domain.isEmpty()) {
                            tvLinkPreviewUrl.setText(data.domain);
                        }
                        if (ivLinkPreviewImage != null && layoutLinkPreviewMediaContainer != null
                                && data.imageUrl != null && !data.imageUrl.isEmpty()
                                && isActivityValid(itemView.getContext())) {
                            int heroW = resolveLinkPreviewHeroWidthPx(itemView.getContext(), attachmentWidthPx);
                            setViewWidthIfChanged(layoutLinkPreview, heroW);

                            int heroH = Math.round(Math.max(140 * cachedDensity, Math.min(184 * cachedDensity, heroW * 0.56f)));
                            ViewGroup.LayoutParams mediaLp = layoutLinkPreviewMediaContainer.getLayoutParams();
                            if (mediaLp != null && mediaLp.height != heroH) {
                                mediaLp.height = heroH;
                                layoutLinkPreviewMediaContainer.setLayoutParams(mediaLp);
                            }
                            layoutLinkPreviewMediaContainer.setVisibility(View.VISIBLE);
                            if (ivLinkPreviewPlayBadge != null) {
                                ivLinkPreviewPlayBadge.setVisibility(isPlayableVideo ? View.VISIBLE : View.GONE);
                            }

                            Glide.with(itemView.getContext())
                                    .load(data.imageUrl)
                                    .centerCrop()
                                    .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                                    .listener(new com.bumptech.glide.request.RequestListener<android.graphics.drawable.Drawable>() {
                                        @Override
                                        public boolean onLoadFailed(com.bumptech.glide.load.engine.GlideException e, Object model, com.bumptech.glide.request.target.Target<android.graphics.drawable.Drawable> target, boolean isFirstResource) {
                                            if (url.equals(layoutLinkPreview.getTag(R.id.photoRootContainer))) {
                                                layoutLinkPreviewMediaContainer.setVisibility(View.GONE);
                                                if (ivLinkPreviewPlayBadge != null) ivLinkPreviewPlayBadge.setVisibility(View.GONE);
                                                setViewWidthIfChanged(layoutLinkPreview, compactWidth);
                                            }
                                            return false;
                                        }

                                        @Override
                                        public boolean onResourceReady(android.graphics.drawable.Drawable resource, Object model, com.bumptech.glide.request.target.Target<android.graphics.drawable.Drawable> target, com.bumptech.glide.load.DataSource dataSource, boolean isFirstResource) {
                                            if (url.equals(layoutLinkPreview.getTag(R.id.photoRootContainer))) {
                                                layoutLinkPreviewMediaContainer.setVisibility(View.VISIBLE);
                                                ivLinkPreviewImage.setImageTintList(null);
                                            }
                                            return false;
                                        }
                                    })
                                    .into(ivLinkPreviewImage);
                        } else {
                            if (layoutLinkPreviewMediaContainer != null) {
                                layoutLinkPreviewMediaContainer.setVisibility(View.GONE);
                            }
                            if (ivLinkPreviewPlayBadge != null) {
                                ivLinkPreviewPlayBadge.setVisibility(View.GONE);
                            }
                            setViewWidthIfChanged(layoutLinkPreview, compactWidth);
                        }
                    }
                });

                layoutLinkPreview.setOnClickListener(v -> {
                    if (isMultiSelectionMode) {
                        toggleMessageSelection(message);
                        return;
                    }
                    try {
                        com.messenger.prime.browser.AppBrowserManager.openUrl(v.getContext(), url);
                    } catch (Exception e) {
                        Log.e("ChatAdapter", "Failed to open link", e);
                    }
                });
            } else {
                layoutLinkPreview.setTag(R.id.photoRootContainer, null);
                layoutLinkPreview.setVisibility(View.GONE);
                if (layoutLinkPreviewMediaContainer != null) {
                    layoutLinkPreviewMediaContainer.setVisibility(View.GONE);
                }
                if (ivLinkPreviewPlayBadge != null) {
                    ivLinkPreviewPlayBadge.setVisibility(View.GONE);
                }
                if (layoutLinkPreviewMusicCard != null) {
                    layoutLinkPreviewMusicCard.setVisibility(View.GONE);
                    layoutLinkPreviewMusicCard.setTag(R.id.tag_media_path_key, null);
                }
                if (ivLinkPreviewImage != null && isActivityValid(itemView.getContext())) {
                    Glide.with(itemView.getContext()).clear(ivLinkPreviewImage);
                }
            }
        }
    }

    private void bindMusicLinkCard(
            View itemView,
            BubbleViewRefs refs,
            View layoutLinkPreview,
            View layoutLinkPreviewMediaContainer,
            View layoutLinkPreviewStandardRow,
            View layoutLinkPreviewMusicCard,
            ChatMessage message,
            LinkPreviewManager.LinkPreviewData data,
            int attachmentWidthPx,
            boolean isOutgoing,
            float cardRadius
    ) {
        Context ctx = itemView.getContext();
        ensureAppearanceCache(ctx);

        if (layoutLinkPreviewMediaContainer != null) layoutLinkPreviewMediaContainer.setVisibility(View.GONE);
        if (layoutLinkPreviewStandardRow != null) layoutLinkPreviewStandardRow.setVisibility(View.GONE);
        layoutLinkPreviewMusicCard.setVisibility(View.VISIBLE);

        int musicCardW = resolveMusicLinkCardWidthPx(ctx, attachmentWidthPx);
        setViewWidthIfChanged(layoutLinkPreview, musicCardW);

        View flCoverContainer = refs != null ? refs.flMusicLinkCoverContainer : layoutLinkPreviewMusicCard.findViewById(R.id.flMusicLinkCoverContainer);
        ImageView ivFallback = refs != null ? refs.ivMusicLinkFallback : layoutLinkPreviewMusicCard.findViewById(R.id.ivMusicLinkFallback);
        ImageView ivCover = refs != null ? refs.ivMusicLinkCover : layoutLinkPreviewMusicCard.findViewById(R.id.ivMusicLinkCover);
        TextView tvPlatform = refs != null ? refs.tvMusicLinkPlatform : layoutLinkPreviewMusicCard.findViewById(R.id.tvMusicLinkPlatform);
        TextView tvTitle = refs != null ? refs.tvMusicLinkTitle : layoutLinkPreviewMusicCard.findViewById(R.id.tvMusicLinkTitle);
        TextView tvArtist = refs != null ? refs.tvMusicLinkArtist : layoutLinkPreviewMusicCard.findViewById(R.id.tvMusicLinkArtist);
        ProgressBar pbProgress = refs != null ? refs.pbMusicLinkProgress : layoutLinkPreviewMusicCard.findViewById(R.id.pbMusicLinkProgress);
        ImageButton btnPlay = refs != null ? refs.btnMusicLinkPlay : layoutLinkPreviewMusicCard.findViewById(R.id.btnMusicLinkPlay);

        final String streamUrl = data.musicStreamUrl;
        final String sourceUrl = data.url;
        final String platform = (data.musicPlatform != null && !data.musicPlatform.isEmpty())
                ? data.musicPlatform
                : "Музыка";
        final String trackTitle = (data.musicTitle != null && !data.musicTitle.isEmpty())
                ? data.musicTitle
                : (data.title != null && !data.title.isEmpty() ? data.title : platform);
        final String trackArtist = (data.musicArtist != null && !data.musicArtist.isEmpty())
                ? data.musicArtist
                : (data.domain != null ? data.domain : "");
        final boolean hasDirectStream = streamUrl != null && !streamUrl.isEmpty();
        final boolean isYouTubeMusic = "YouTube Music".equals(platform);

        layoutLinkPreviewMusicCard.setTag(R.id.tag_media_path_key, hasDirectStream ? streamUrl : null);

        int primaryText = isOutgoing ? cachedOnAccentColor : cachedIncomingTextPrimary;
        int secondaryText = isOutgoing ? cachedOnAccentSecondary : cachedIncomingTextSecondary;
        int outgoingAccentHighlight = cachedOutgoingPalette != null ? cachedOutgoingPalette.getAccentHighlight() : cachedOnAccentColor;
        int chipText = isOutgoing ? outgoingAccentHighlight : cachedAccentColor;
        int tonalBg = ColorUtils.setAlphaComponent(chipText, isOutgoing ? 42 : 28);
        int tonalStroke = ColorUtils.setAlphaComponent(chipText, isOutgoing ? 68 : 56);

        if (flCoverContainer != null) {
            float coverR = Math.max(8f * cachedDensity, Math.min(14f * cachedDensity, cardRadius - 2f * cachedDensity));
            applyCardSurfaceWithStroke(flCoverContainer, tonalBg, tonalStroke, 1f * cachedDensity, coverR);
        }
        if (ivFallback != null) {
            ivFallback.setImageTintList(ColorStateList.valueOf(chipText));
            ivFallback.setVisibility(View.VISIBLE);
        }
        if (ivCover != null) {
            if (ivCover instanceof ShapeableImageView) {
                float coverR = Math.max(8f * cachedDensity, Math.min(14f * cachedDensity, cardRadius - 2f * cachedDensity));
                applyShapeAppearanceIfChanged((ShapeableImageView) ivCover, coverR, coverR, coverR, coverR);
            }
            if (data.imageUrl != null && !data.imageUrl.isEmpty() && isActivityValid(ctx)) {
                ivCover.setVisibility(View.VISIBLE);
                Glide.with(ctx)
                        .load(data.imageUrl)
                        .centerCrop()
                        .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                        .listener(new com.bumptech.glide.request.RequestListener<android.graphics.drawable.Drawable>() {
                            @Override
                            public boolean onLoadFailed(com.bumptech.glide.load.engine.GlideException e, Object model, com.bumptech.glide.request.target.Target<android.graphics.drawable.Drawable> target, boolean isFirstResource) {
                                if (sourceUrl != null && sourceUrl.equals(layoutLinkPreview.getTag(R.id.photoRootContainer))) {
                                    ivCover.setVisibility(View.GONE);
                                    if (ivFallback != null) ivFallback.setVisibility(View.VISIBLE);
                                }
                                return false;
                            }

                            @Override
                            public boolean onResourceReady(android.graphics.drawable.Drawable resource, Object model, com.bumptech.glide.request.target.Target<android.graphics.drawable.Drawable> target, com.bumptech.glide.load.DataSource dataSource, boolean isFirstResource) {
                                if (sourceUrl != null && sourceUrl.equals(layoutLinkPreview.getTag(R.id.photoRootContainer))) {
                                    ivCover.setVisibility(View.VISIBLE);
                                    if (ivFallback != null) ivFallback.setVisibility(View.GONE);
                                }
                                return false;
                            }
                        })
                        .into(ivCover);
            } else {
                if (isActivityValid(ctx)) Glide.with(ctx).clear(ivCover);
                ivCover.setVisibility(View.GONE);
            }
        }

        if (tvPlatform != null) {
            String badgeLabel = data.isMusicPreview ? (platform + " · Превью") : platform;
            tvPlatform.setText(badgeLabel);
            tvPlatform.setTextColor(chipText);
            applyCardSurfaceWithStroke(tvPlatform, tonalBg, tonalStroke, 1f * cachedDensity, 8f * cachedDensity);
        }
        if (tvTitle != null) {
            tvTitle.setText(trackTitle);
            tvTitle.setTextColor(primaryText);
        }
        if (tvArtist != null) {
            tvArtist.setText(trackArtist);
            tvArtist.setTextColor(secondaryText);
        }

        TrackItem currentPlaying = PrimeMusicManager.INSTANCE.getCurrentTrack();
        boolean isThisTrack = hasDirectStream && currentPlaying != null &&
                (streamUrl.equals(currentPlaying.getPath()) || (sourceUrl != null && sourceUrl.equals(currentPlaying.getSourceUrl())));
        boolean isPlayingThis = isThisTrack && PrimeMusicManager.INSTANCE.isPlaying();

        if (pbProgress != null) {
            pbProgress.setProgressTintList(ColorStateList.valueOf(chipText));
            long dur = Math.max(1L, PrimeMusicManager.INSTANCE.getCurrentDuration());
            if (isThisTrack) {
                pbProgress.setVisibility(View.VISIBLE);
                long pos = PrimeMusicManager.INSTANCE.getCurrentPosition();
                pbProgress.setProgress((int) Math.max(0L, Math.min(100L, (pos * 100L) / dur)));
            } else {
                pbProgress.setVisibility(View.GONE);
                pbProgress.setProgress(0);
            }
        }

        final TrackItem linkTrackItem = hasDirectStream ? new TrackItem(
                sourceUrl != null ? sourceUrl : streamUrl,
                trackTitle,
                trackArtist,
                streamUrl,
                Math.max(0L, data.musicDurationMs),
                PrimeMusicManager.INSTANCE.formatDuration(Math.max(0L, data.musicDurationMs)),
                data.imageUrl,
                false,
                0L,
                sourceUrl,
                platform,
                data.isMusicPreview
        ) : null;

        if (btnPlay != null) {
            int btnBg = isOutgoing ? cachedOutgoingBtnBg : cachedAccentColor;
            int btnIcon = isOutgoing ? cachedOutgoingBtnIcon : cachedOnAccentColor;
            float btnRadius = (hasDirectStream && isPlayingThis) ? 14f * cachedDensity : 22f * cachedDensity;
            applyCardSurface(btnPlay, btnBg, btnRadius);
            btnPlay.setImageTintList(ColorStateList.valueOf(btnIcon));

            if (hasDirectStream) {
                btnPlay.setImageResource(isPlayingThis ? R.drawable.ic_media_pause : R.drawable.ic_media_play);
                btnPlay.setContentDescription("Воспроизвести");
            } else if (isYouTubeMusic) {
                btnPlay.setImageResource(R.drawable.ic_media_play);
                btnPlay.setContentDescription("Открыть в плеере");
            } else {
                btnPlay.setImageResource(R.drawable.ic_open_in_new);
                btnPlay.setContentDescription("Открыть ссылку");
            }

            btnPlay.setOnClickListener(v -> {
                if (isMultiSelectionMode) {
                    toggleMessageSelection(message);
                    return;
                }
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (hasDirectStream) {
                    TrackItem cur = PrimeMusicManager.INSTANCE.getCurrentTrack();
                    boolean alreadyLoaded = cur != null && streamUrl.equals(cur.getPath());
                    if (alreadyLoaded) {
                        PrimeMusicManager.INSTANCE.togglePlayPause(v.getContext());
                    } else {
                        String msgId = message != null ? message.getMessageId() : null;
                        PrimeMusicManager.INSTANCE.playTrack(
                                v.getContext(),
                                linkTrackItem,
                                java.util.Collections.singletonList(linkTrackItem),
                                buildMediaSource(msgId)
                        );
                    }
                    notifyMusicStateChanged();
                } else if (isYouTubeMusic) {
                    MediaPlayerActivity.openExternalVideo(v.getContext(), sourceUrl);
                } else {
                    com.messenger.prime.browser.AppBrowserManager.openUrl(v.getContext(), sourceUrl, true);
                }
            });
        }

        layoutLinkPreview.setOnClickListener(v -> {
            if (isMultiSelectionMode) {
                toggleMessageSelection(message);
                return;
            }
            if (hasDirectStream) {
                PrimeMusicPlayerDialog playerDialog = new PrimeMusicPlayerDialog(v.getContext());
                String msgId = message != null ? message.getMessageId() : null;
                com.messenger.prime.ActiveMediaSource src = buildMediaSource(msgId);
                TrackItem cur = PrimeMusicManager.INSTANCE.getCurrentTrack();
                boolean sameTrackLoaded = cur != null && streamUrl.equals(cur.getPath());
                if (sameTrackLoaded) {
                    playerDialog.show(null, java.util.Collections.singletonList(linkTrackItem), src);
                } else {
                    playerDialog.show(linkTrackItem, java.util.Collections.singletonList(linkTrackItem), src);
                }
            } else if (isYouTubeMusic) {
                MediaPlayerActivity.openExternalVideo(v.getContext(), sourceUrl);
            } else {
                com.messenger.prime.browser.AppBrowserManager.openUrl(v.getContext(), sourceUrl, true);
            }
        });
    }

    public static String extractUrl(String text) {
        if (text == null || text.isEmpty()) return null;
        Matcher matcher = Patterns.WEB_URL.matcher(text);
        if (matcher.find()) {
            return matcher.group();
        }
        return null;
    }

    private void bindMessageAttachments(
            BubbleViewRefs refs,
            ChatMessage message,
            int position,
            View layoutMediaContainer,
            ImageView ivMessageImage,
            com.messenger.prime.TextureVideoView videoMessagePreview,
            ImageView ivVideoPlayBadge,
            TextView tvVideoDuration,
            View layoutFileContainer,
            ImageView ivFileIcon,
            TextView tvFileName,
            TextView tvFileSize,
            ImageButton btnFileDownload,
            View layoutDownloadProgress,
            com.messenger.prime.PrimeWaterLoadingView pbDownloadProgress,
            TextView tvDownloadPercent,
            ImageButton btnCancelDownload
    ) {
        View layoutMusicContainer = refs != null ? refs.layoutMusicContainer
                : (layoutFileContainer != null && layoutFileContainer.getParent() != null
                    ? ((View) layoutFileContainer.getParent()).findViewById(R.id.layoutMusicContainer) : null);
        View layoutVoiceContainer = refs != null ? refs.layoutVoiceContainer
                : (layoutFileContainer != null && layoutFileContainer.getParent() != null
                    ? ((View) layoutFileContainer.getParent()).findViewById(R.id.layoutVoiceContainer) : null);

        if (message.getMessageType() == ChatMessage.MessageType.VOICE) {
            if (layoutMediaContainer != null) layoutMediaContainer.setVisibility(View.GONE);
            if (layoutFileContainer != null) layoutFileContainer.setVisibility(View.GONE);
            if (layoutMusicContainer != null) layoutMusicContainer.setVisibility(View.GONE);
            if (videoMessagePreview != null) videoMessagePreview.setVisibility(View.GONE);
            if (layoutVoiceContainer != null) {
                layoutVoiceContainer.setVisibility(View.VISIBLE);
                Context ctx = layoutVoiceContainer.getContext();
                ensureAppearanceCache(ctx);
                float voiceRadius = Math.max(10f * cachedDensity, Math.min(18f * cachedDensity, cachedBubbleRadiusPx - 4f * cachedDensity));
                boolean isOutgoingVoice = message.isOutgoing();
                applyCardSurfaceWithStroke(
                        layoutVoiceContainer,
                        isOutgoingVoice ? cachedOnAccentOverlay : cachedIncomingCardBg,
                        isOutgoingVoice ? cachedOutgoingCardStroke : cachedIncomingCardStroke,
                        cachedDensity,
                        voiceRadius
                );

                ImageButton btnPlay = refs != null ? refs.btnVoicePlayPause : layoutVoiceContainer.findViewById(R.id.btnVoicePlayPause);
                VoiceMessageItemView waveformView = refs != null ? refs.voiceWaveform : layoutVoiceContainer.findViewById(R.id.voiceWaveform);
                TextView tvDuration = refs != null ? refs.tvVoiceDuration : layoutVoiceContainer.findViewById(R.id.tvVoiceDuration);

                if (btnPlay != null) {
                    applyCardSurface(btnPlay, isOutgoingVoice ? cachedOutgoingBtnBg : cachedAccentColor, 22f * cachedDensity);
                    btnPlay.setImageTintList(ColorStateList.valueOf(isOutgoingVoice ? cachedOutgoingBtnIcon : cachedOnAccentColor));
                }
                if (tvDuration != null) {
                    tvDuration.setTextColor(isOutgoingVoice ? cachedOnAccentSecondary : cachedIncomingTextSecondary);
                }
                if (waveformView != null) {
                    waveformView.setBubbleTheme(isOutgoingVoice, cachedIsDark, cachedAccentColor, cachedOutgoingBtnBg);
                    if (message.getWaveformChunks() != null) {
                        waveformView.setWaveform(message.getWaveformChunks());
                    }
                }

                boolean isCurrentPlaying = Objects.equals(message.getMessageId(), PrimeMediaPlaybackService.Companion.getCurrentVoiceMessageId());
                PrimeMediaPlaybackService.PlaybackState state = PrimeMediaPlaybackService.Companion.getPlaybackState().getValue();
                boolean isUserScrubbing = waveformView != null && waveformView.isScrubbing();

                if (isCurrentPlaying && state instanceof PrimeMediaPlaybackService.PlaybackState.Playing) {
                    PrimeMediaPlaybackService.PlaybackState.Playing playing = (PrimeMediaPlaybackService.PlaybackState.Playing) state;
                    if (btnPlay != null) btnPlay.setImageResource(R.drawable.ic_media_pause);
                    if (waveformView != null) {
                        waveformView.setPlaying(true);
                        waveformView.setScrubbingEnabled(false);
                        if (!isUserScrubbing) waveformView.setProgress(playing.getProgress());
                    }
                    if (tvDuration != null && !isUserScrubbing) {
                        long curSec = Math.max(0L, (long)(playing.getDurationMs() * playing.getProgress() / 1000f));
                        tvDuration.setText(formatSingleDurationSec(curSec));
                    }
                } else if (isCurrentPlaying && state instanceof PrimeMediaPlaybackService.PlaybackState.Paused) {
                    PrimeMediaPlaybackService.PlaybackState.Paused paused = (PrimeMediaPlaybackService.PlaybackState.Paused) state;
                    if (btnPlay != null) btnPlay.setImageResource(R.drawable.ic_media_play);
                    if (waveformView != null) {
                        waveformView.setPlaying(false);
                        waveformView.setScrubbingEnabled(true);
                        if (!isUserScrubbing) waveformView.setProgress(paused.getProgress());
                    }
                    if (tvDuration != null && !isUserScrubbing) {
                        long curSec = Math.max(0L, (long)(paused.getDurationMs() * paused.getProgress() / 1000f));
                        tvDuration.setText(formatSingleDurationSec(curSec));
                    }
                } else {
                    if (btnPlay != null) btnPlay.setImageResource(R.drawable.ic_media_play);
                    if (waveformView != null) {
                        waveformView.setPlaying(false);
                        waveformView.setScrubbingEnabled(false);
                        if (!isUserScrubbing) waveformView.setProgress(0f);
                    }
                    if (tvDuration != null && !isUserScrubbing) {
                        tvDuration.setText(normalizeSingleDurationLabel(message.getAudioDuration()));
                    }
                }

                if (btnPlay != null) {
                    btnPlay.setOnClickListener(v -> {
                        boolean activeNow = Objects.equals(message.getMessageId(), PrimeMediaPlaybackService.Companion.getCurrentVoiceMessageId());
                        PrimeMediaPlaybackService.PlaybackState currentState = PrimeMediaPlaybackService.Companion.getPlaybackState().getValue();
                        Intent intent = new Intent(v.getContext(), PrimeMediaPlaybackService.class);
                        if (activeNow && currentState instanceof PrimeMediaPlaybackService.PlaybackState.Playing) {
                            intent.setAction("PAUSE_VOICE");
                            v.getContext().startService(intent);
                        } else if (activeNow && currentState instanceof PrimeMediaPlaybackService.PlaybackState.Paused) {
                            intent.setAction("RESUME_VOICE");
                            v.getContext().startService(intent);
                        } else {
                            intent.setAction("PLAY_VOICE");
                            intent.putExtra("EXTRA_PATH", message.getImagePath());
                            intent.putExtra("EXTRA_AUTHOR", message.getSenderLogin());
                            intent.putExtra("EXTRA_MSG_ID", message.getMessageId());
                            com.messenger.prime.ActiveMediaSource src = buildMediaSource(message.getMessageId());
                            if (src != null) {
                                intent.putExtra("EXTRA_CHAT_NAME", src.getChatName());
                                intent.putExtra("EXTRA_DEVICE_ADDRESS", src.getDeviceAddress());
                                intent.putExtra("EXTRA_IS_NOTES", src.isNotes());
                            }
                            v.getContext().startService(intent);
                        }
                    });
                }

                if (waveformView != null) {
                    final long[] lastVoiceSeekDispatchMs = new long[]{0L};
                    waveformView.setOnScrubStateChangeListener(scrubbing -> {
                        if (mRecyclerView != null) {
                            mRecyclerView.requestDisallowInterceptTouchEvent(scrubbing);
                        }
                        return kotlin.Unit.INSTANCE;
                    });
                    waveformView.setOnScrubProgressListener(prog -> {
                        boolean activeNow = Objects.equals(message.getMessageId(), PrimeMediaPlaybackService.Companion.getCurrentVoiceMessageId());
                        PrimeMediaPlaybackService.PlaybackState currentState = PrimeMediaPlaybackService.Companion.getPlaybackState().getValue();
                        long totalMs;
                        if (activeNow && currentState instanceof PrimeMediaPlaybackService.PlaybackState.Playing) {
                            totalMs = ((PrimeMediaPlaybackService.PlaybackState.Playing) currentState).getDurationMs();
                        } else if (activeNow && currentState instanceof PrimeMediaPlaybackService.PlaybackState.Paused) {
                            totalMs = ((PrimeMediaPlaybackService.PlaybackState.Paused) currentState).getDurationMs();
                        } else {
                            totalMs = parseVoiceDurationMs(message);
                        }
                        if (tvDuration != null && totalMs > 0L) {
                            long curSec = Math.max(0L, (long) ((totalMs * prog) / 1000.0));
                            tvDuration.setText(formatSingleDurationSec(curSec));
                        }
                        if (activeNow) {
                            long now = System.currentTimeMillis();
                            if (now - lastVoiceSeekDispatchMs[0] >= 80L) {
                                lastVoiceSeekDispatchMs[0] = now;
                                Context seekCtx = layoutVoiceContainer.getContext();
                                Intent intent = new Intent(seekCtx, PrimeMediaPlaybackService.class);
                                intent.setAction("SEEK_VOICE");
                                intent.putExtra("EXTRA_PROGRESS", prog);
                                seekCtx.startService(intent);
                            }
                        }
                        return kotlin.Unit.INSTANCE;
                    });
                    waveformView.setOnSeekListener(prog -> {
                        boolean activeNow = Objects.equals(message.getMessageId(), PrimeMediaPlaybackService.Companion.getCurrentVoiceMessageId());
                        Context seekCtx = layoutVoiceContainer.getContext();
                        Intent intent = new Intent(seekCtx, PrimeMediaPlaybackService.class);
                        if (activeNow) {
                            intent.setAction("SEEK_VOICE");
                            intent.putExtra("EXTRA_PROGRESS", prog);
                            seekCtx.startService(intent);
                        } else {
                            intent.setAction("PLAY_VOICE");
                            intent.putExtra("EXTRA_PATH", message.getImagePath());
                            intent.putExtra("EXTRA_AUTHOR", message.getSenderLogin());
                            intent.putExtra("EXTRA_MSG_ID", message.getMessageId());
                            intent.putExtra("EXTRA_SEEK_PROGRESS", prog);
                            com.messenger.prime.ActiveMediaSource src = buildMediaSource(message.getMessageId());
                            if (src != null) {
                                intent.putExtra("EXTRA_CHAT_NAME", src.getChatName());
                                intent.putExtra("EXTRA_DEVICE_ADDRESS", src.getDeviceAddress());
                                intent.putExtra("EXTRA_IS_NOTES", src.isNotes());
                            }
                            seekCtx.startService(intent);
                        }
                        return kotlin.Unit.INSTANCE;
                    });
                }
            }
            return;
        } else {
            if (layoutVoiceContainer != null) layoutVoiceContainer.setVisibility(View.GONE);
        }

        if (message.isVideoNote() || (message.getText() != null && message.getText().startsWith("VIDEO_NOTE:"))) {
            if (layoutMediaContainer != null) layoutMediaContainer.setVisibility(View.GONE);
            if (layoutFileContainer != null) layoutFileContainer.setVisibility(View.GONE);
            if (layoutMusicContainer != null) layoutMusicContainer.setVisibility(View.GONE);
            if (videoMessagePreview != null) videoMessagePreview.setVisibility(View.GONE);
            return;
        }

        if (message.isMusic()) {
            if (layoutMediaContainer != null) layoutMediaContainer.setVisibility(View.GONE);
            if (videoMessagePreview != null) videoMessagePreview.setVisibility(View.GONE);
            if (layoutFileContainer != null) layoutFileContainer.setVisibility(View.GONE);

            if (layoutMusicContainer != null) {
                layoutMusicContainer.setVisibility(View.VISIBLE);
                Context mCtx = layoutMusicContainer.getContext();
                ensureAppearanceCache(mCtx);
                boolean isOutgoingMusic = message.isOutgoing();
                float musicCardR = Math.max(10f * cachedDensity, Math.min(18f * cachedDensity, cachedBubbleRadiusPx - 4f * cachedDensity));
                applyCardSurfaceWithStroke(
                        layoutMusicContainer,
                        isOutgoingMusic ? cachedOnAccentOverlay : cachedIncomingCardBg,
                        isOutgoingMusic ? cachedOutgoingCardStroke : cachedIncomingCardStroke,
                        cachedDensity,
                        musicCardR
                );

                ImageView ivMusicCover = refs != null ? refs.ivMusicCover : layoutMusicContainer.findViewById(R.id.ivMusicCover);
                ImageView btnMusicPlayPause = refs != null ? refs.btnMusicPlayPause : layoutMusicContainer.findViewById(R.id.btnMusicPlayPause);
                TextView tvMusicTitle = refs != null ? refs.tvMusicTitle : layoutMusicContainer.findViewById(R.id.tvMusicTitle);
                TextView tvMusicArtist = refs != null ? refs.tvMusicArtist : layoutMusicContainer.findViewById(R.id.tvMusicArtist);
                TextView tvMusicDuration = refs != null ? refs.tvMusicDuration : layoutMusicContainer.findViewById(R.id.tvMusicDuration);
                ImageView btnMusicDownload = refs != null ? refs.btnMusicDownload : layoutMusicContainer.findViewById(R.id.btnMusicDownload);
                ProgressBar pbMusicProgress = refs != null ? refs.pbMusicProgress : layoutMusicContainer.findViewById(R.id.pbMusicProgress);

                int musicAccent = (isOutgoingMusic && cachedOutgoingPalette != null)
                        ? cachedOutgoingPalette.getAccentHighlight()
                        : cachedAccentColor;

                String path = message.getImagePath() != null ? message.getImagePath() : "";
                TrackItem trackItem = PrimeMusicManager.INSTANCE.extractMetadata(mCtx, path);

                String title = message.getTrackTitle() != null && !message.getTrackTitle().isEmpty() ? message.getTrackTitle() : trackItem.getTitle();
                String artist = message.getArtistName() != null && !message.getArtistName().isEmpty() ? message.getArtistName() : trackItem.getArtist();
                String duration = message.getAudioDuration() != null && !message.getAudioDuration().isEmpty() ? message.getAudioDuration() : trackItem.getDurationStr();

                if (tvMusicTitle != null) {
                    tvMusicTitle.setText(title);
                    tvMusicTitle.setTextColor(isOutgoingMusic ? cachedOnAccentColor : cachedIncomingTextPrimary);
                    if (!tvMusicTitle.isSelected()) {
                        tvMusicTitle.setSelected(true);
                    }
                }
                if (tvMusicArtist != null) {
                    tvMusicArtist.setText(artist);
                    tvMusicArtist.setTextColor(isOutgoingMusic ? cachedOnAccentSecondary : cachedIncomingTextSecondary);
                }
                if (tvMusicDuration != null) {
                    tvMusicDuration.setText(duration);
                    tvMusicDuration.setTextColor(musicAccent);
                }

                if (ivMusicCover != null) {
                    if (ivMusicCover instanceof ShapeableImageView) {
                        float coverR = Math.max(8f * cachedDensity, musicCardR - 4f * cachedDensity);
                        applyShapeAppearanceIfChanged((ShapeableImageView) ivMusicCover, coverR, coverR, coverR, coverR);
                    }
                    if (trackItem.getCoverPath() != null) {
                        Glide.with(mCtx)
                                .load(trackItem.getCoverPath())
                                .placeholder(R.drawable.ic_music)
                                .error(R.drawable.ic_music)
                                .into(ivMusicCover);
                    } else {
                        ivMusicCover.setImageResource(R.drawable.ic_music);
                    }
                }

                boolean isPlayingThis = PrimeMusicManager.INSTANCE.isPlaying() &&
                        PrimeMusicManager.INSTANCE.getCurrentTrack() != null &&
                        path.equals(PrimeMusicManager.INSTANCE.getCurrentTrack().getPath());

                if (pbMusicProgress != null) {
                    pbMusicProgress.setProgressTintList(ColorStateList.valueOf(musicAccent));
                    if (isPlayingThis && trackItem.getDurationMs() > 0) {
                        pbMusicProgress.setVisibility(View.VISIBLE);
                        long currentPos = PrimeMusicManager.INSTANCE.getCurrentPosition();
                        int progress = (int) ((currentPos * 100) / trackItem.getDurationMs());
                        pbMusicProgress.setProgress(Math.max(0, Math.min(100, progress)));
                    } else {
                        pbMusicProgress.setProgress(0);
                    }
                }

                if (btnMusicPlayPause != null) {
                    applyCardSurface(btnMusicPlayPause, isOutgoingMusic ? cachedOutgoingBtnBg : cachedAccentColor, 16f * cachedDensity);
                    btnMusicPlayPause.setImageTintList(ColorStateList.valueOf(isOutgoingMusic ? cachedOutgoingBtnIcon : cachedOnAccentColor));
                    btnMusicPlayPause.setImageResource(isPlayingThis ? R.drawable.ic_media_pause : R.drawable.ic_media_play);
                    btnMusicPlayPause.setOnClickListener(v -> {
                        if (isMultiSelectionMode) {
                            toggleMessageSelection(message);
                            return;
                        }
                        if (isPlayingThis) {
                            PrimeMusicManager.INSTANCE.togglePlayPause(v.getContext());
                        } else {
                            PrimeMusicManager.INSTANCE.playTrack(
                                    v.getContext(),
                                    trackItem,
                                    java.util.Collections.singletonList(trackItem),
                                    buildMediaSource(message.getMessageId())
                            );
                        }
                        notifyItemChanged(position);
                    });
                }

                if (btnMusicDownload != null) {
                    btnMusicDownload.setImageTintList(ColorStateList.valueOf(musicAccent));
                    boolean isSaved = PrimeMusicManager.INSTANCE.isTrackInCollection(mCtx, path, title);
                    btnMusicDownload.setImageResource(isSaved ? R.drawable.ic_done : R.drawable.ic_download);
                    btnMusicDownload.setOnClickListener(v -> {
                        if (isMultiSelectionMode) {
                            toggleMessageSelection(message);
                            return;
                        }
                        PrimeMusicManager.INSTANCE.saveTrackToCollectionAsync(v.getContext(), trackItem, saved -> {
                            if (saved != null) {
                                PrimeNotification.show(v.getContext(), "Сохранено в коллекцию");
                            } else {
                                PrimeNotification.show(v.getContext(), "Трек уже в коллекции");
                            }
                            btnMusicDownload.setImageResource(R.drawable.ic_done);
                            return kotlin.Unit.INSTANCE;
                        });
                    });
                }

                layoutMusicContainer.setOnClickListener(v -> {
                    if (isMultiSelectionMode) {
                        toggleMessageSelection(message);
                        return;
                    }
                    PrimeMusicPlayerDialog playerDialog = new PrimeMusicPlayerDialog(v.getContext());
                    com.messenger.prime.ActiveMediaSource src = buildMediaSource(message.getMessageId());
                    if (isPlayingThis) {
                        playerDialog.show(null, java.util.Collections.singletonList(trackItem), src);
                    } else {
                        playerDialog.show(trackItem, java.util.Collections.singletonList(trackItem), src);
                    }
                });
            }
            return;
        } else {
            if (layoutMusicContainer != null) layoutMusicContainer.setVisibility(View.GONE);
        }

        if (message.isFile()) {
            if (layoutMediaContainer != null) layoutMediaContainer.setVisibility(View.GONE);
            if (videoMessagePreview != null) videoMessagePreview.setVisibility(View.GONE);
            if (layoutFileContainer != null) {
                layoutFileContainer.setVisibility(View.VISIBLE);
                Context fCtx = layoutFileContainer.getContext();
                ensureAppearanceCache(fCtx);
                boolean isOutgoingFile = message.isOutgoing();
                float fileCardR = Math.max(10f * cachedDensity, Math.min(18f * cachedDensity, cachedBubbleRadiusPx - 4f * cachedDensity));
                int cardStrokeColor = isOutgoingFile ? cachedOutgoingCardStroke : cachedIncomingCardStroke;
                applyCardSurfaceWithStroke(
                        layoutFileContainer,
                        isOutgoingFile ? cachedOnAccentOverlay : cachedIncomingCardBg,
                        cardStrokeColor,
                        1f * cachedDensity,
                        fileCardR
                );

                final String displayFileName = message.getFileName() != null && !message.getFileName().isEmpty()
                        ? message.getFileName()
                        : "Файл";
                final String filePath = message.getImagePath();
                final ChatFileHelper.FileDescriptor fileDesc = ChatFileHelper.describeFile(displayFileName, filePath);
                final boolean isApk = fileDesc.getCategory() == ChatFileHelper.FileCategory.APK;
                final boolean isLocal = ChatFileHelper.isFileLocallyAvailable(fCtx, filePath);
                final boolean isRemote = ChatFileHelper.isRemoteUrl(filePath);
                final boolean isSavedInPublic = isLocal && ChatFileHelper.isSavedInPublicDownloads(fCtx, filePath, displayFileName);

                int primaryTextColor = isOutgoingFile ? cachedOnAccentColor : cachedIncomingTextPrimary;
                int secondaryTextColor = isOutgoingFile ? cachedOnAccentSecondary : cachedIncomingTextSecondary;
                int badgeTintColor = (isOutgoingFile && cachedOutgoingPalette != null)
                        ? cachedOutgoingPalette.getAccentHighlight()
                        : cachedAccentColor;
                int iconBadgeBg = ColorUtils.setAlphaComponent(badgeTintColor, isOutgoingFile ? 44 : 30);
                int iconBadgeStroke = ColorUtils.setAlphaComponent(badgeTintColor, isOutgoingFile ? 68 : 58);

                View flFileIconContainer = refs != null ? refs.flFileIconContainer : layoutFileContainer.findViewById(R.id.flFileIconContainer);
                if (flFileIconContainer != null) {
                    applyCardSurfaceWithStroke(flFileIconContainer, iconBadgeBg, iconBadgeStroke, 1f * cachedDensity, 14f * cachedDensity);
                }

                if (ivFileIcon != null) {
                    int iconRes;
                    switch (fileDesc.getCategory()) {
                        case APK:
                            iconRes = R.drawable.ic_apk;
                            break;
                        case ARCHIVE:
                            iconRes = R.drawable.ic_archive;
                            break;
                        case AUDIO:
                            iconRes = R.drawable.ic_music;
                            break;
                        case VIDEO:
                            iconRes = R.drawable.ic_video;
                            break;
                        case IMAGE:
                            iconRes = R.drawable.ic_photo;
                            break;
                        default:
                            iconRes = R.drawable.ic_file;
                            break;
                    }
                    ivFileIcon.setImageResource(iconRes);
                    ivFileIcon.setImageTintList(ColorStateList.valueOf(badgeTintColor));
                }

                if (tvFileName != null) {
                    tvFileName.setText(displayFileName);
                    tvFileName.setTextColor(primaryTextColor);
                }

                TextView tvFileExtBadge = refs != null ? refs.tvFileExtBadge : layoutFileContainer.findViewById(R.id.tvFileExtBadge);
                if (tvFileExtBadge != null) {
                    tvFileExtBadge.setText(fileDesc.getExtensionBadge());
                    tvFileExtBadge.setTextColor(badgeTintColor);
                    applyCardSurfaceWithStroke(tvFileExtBadge, iconBadgeBg, iconBadgeStroke, 1f * cachedDensity, 6f * cachedDensity);
                }

                if (tvFileSize != null) {
                    String sizePart = ChatFileHelper.formatFileSizeTabular(message.getFileSize());
                    String statusPart;
                    if (message.isDownloading()) {
                        statusPart = "Загрузка " + message.getDownloadProgress() + "%";
                    } else if (!isLocal && isRemote) {
                        statusPart = "Скачать";
                    } else if (isApk) {
                        statusPart = "Установить APK";
                    } else if (isSavedInPublic) {
                        statusPart = "В Загрузках";
                    } else {
                        statusPart = fileDesc.getRoleLabel();
                    }
                    tvFileSize.setText(sizePart + " · " + statusPart);
                    tvFileSize.setTextColor(secondaryTextColor);
                }

                if (btnFileDownload != null) {
                    applyCardSurfaceWithStroke(btnFileDownload, iconBadgeBg, iconBadgeStroke, 1f * cachedDensity, 20f * cachedDensity);
                    btnFileDownload.setImageTintList(ColorStateList.valueOf(badgeTintColor));
                    if (isLocal && isSavedInPublic) {
                        btnFileDownload.setImageResource(R.drawable.ic_done);
                        btnFileDownload.setContentDescription("Сохранено в Загрузки");
                    } else {
                        btnFileDownload.setImageResource(R.drawable.ic_download);
                        btnFileDownload.setContentDescription("Скачать в Загрузки");
                    }
                }
                if (tvDownloadPercent != null) {
                    tvDownloadPercent.setTextColor(badgeTintColor);
                }
                if (btnCancelDownload != null) {
                    btnCancelDownload.setImageTintList(ColorStateList.valueOf(isOutgoingFile ? cachedOnAccentColor : Color.parseColor("#EF4444")));
                }

                if (message.isDownloading()) {
                    if (btnFileDownload != null) btnFileDownload.setVisibility(View.GONE);
                    if (layoutDownloadProgress != null) layoutDownloadProgress.setVisibility(View.VISIBLE);
                    if (btnCancelDownload != null) btnCancelDownload.setVisibility(View.VISIBLE);
                    if (pbDownloadProgress != null) pbDownloadProgress.setProgress(message.getDownloadProgress());
                    if (tvDownloadPercent != null) tvDownloadPercent.setText(message.getDownloadProgress() + "%");
                } else {
                    if (layoutDownloadProgress != null) layoutDownloadProgress.setVisibility(View.GONE);
                    if (btnCancelDownload != null) btnCancelDownload.setVisibility(View.GONE);
                    if (btnFileDownload != null) {
                        btnFileDownload.setVisibility((isLocal || isRemote) ? View.VISIBLE : View.GONE);
                    }
                }

                if (btnFileDownload != null) {
                    btnFileDownload.setOnClickListener(v -> {
                        if (isMultiSelectionMode) {
                            toggleMessageSelection(message);
                            return;
                        }
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                        String path = message.getImagePath();
                        if (ChatFileHelper.isFileLocallyAvailable(v.getContext(), path)) {
                            ChatFileHelper.saveFileToPublicDownloads(
                                    v.getContext(),
                                    path,
                                    displayFileName,
                                    savedName -> {
                                        Activity act = getActivityFromContext(v.getContext());
                                        if (act != null) {
                                            PrimeNotification.INSTANCE.show(act, "Сохранено в Загрузки/Prime: " + savedName, null);
                                        }
                                        int idx = messages.indexOf(message);
                                        if (idx != -1) notifyItemChanged(idx);
                                        return kotlin.Unit.INSTANCE;
                                    },
                                    errMsg -> {
                                        Activity act = getActivityFromContext(v.getContext());
                                        if (act != null) {
                                            PrimeNotification.INSTANCE.show(act, errMsg, null);
                                        }
                                        return kotlin.Unit.INSTANCE;
                                    }
                            );
                        } else if (ChatFileHelper.isRemoteUrl(path)) {
                            startRealFileDownload(v.getContext(), message, position);
                        } else {
                            Activity act = getActivityFromContext(v.getContext());
                            if (act != null) {
                                PrimeNotification.INSTANCE.show(act, "Файл не найден на устройстве", null);
                            }
                        }
                    });
                }
                if (btnCancelDownload != null) {
                    btnCancelDownload.setOnClickListener(v -> {
                        if (isMultiSelectionMode) {
                            toggleMessageSelection(message);
                            return;
                        }
                        cancelRealFileDownload(message, position);
                    });
                }

                layoutFileContainer.setClickable(true);
                layoutFileContainer.setLongClickable(true);
                layoutFileContainer.setOnClickListener(v -> {
                    if (isMultiSelectionMode) {
                        toggleMessageSelection(message);
                        return;
                    }
                    String path = message.getImagePath();
                    if (ChatFileHelper.isFileLocallyAvailable(v.getContext(), path)) {
                        ChatFileHelper.openOrInstallChatFile(v.getContext(), path, message.getFileName());
                    } else if (ChatFileHelper.isRemoteUrl(path) && !message.isDownloading()) {
                        startRealFileDownload(v.getContext(), message, position);
                    } else {
                        Activity act = getActivityFromContext(v.getContext());
                        if (act != null) {
                            PrimeNotification.INSTANCE.show(act, "Файл не найден на устройстве", null);
                        }
                    }
                });
                layoutFileContainer.setOnLongClickListener(v -> {
                    if (isMultiSelectionMode) {
                        handleMultiModeLongPress(v, message, position);
                    } else {
                        showMessageContextMenu(v, message, position, 0f, 0f);
                    }
                    return true;
                });
            }
        } else {
            if (layoutFileContainer != null) layoutFileContainer.setVisibility(View.GONE);

            List<ChatMessage.MediaItem> mediaItems = message.getMediaItems();
            boolean hasValidPath = message.getImagePath() != null &&
                    !message.getImagePath().trim().isEmpty() &&
                    !"null".equalsIgnoreCase(message.getImagePath().trim()) &&
                    !message.getImagePath().startsWith("MULTI:");
            boolean hasBitmap = message.getImageBitmap() != null;
            boolean isImageOrVideoType = message.getMessageType() == ChatMessage.MessageType.IMAGE ||
                    message.getMessageType() == ChatMessage.MessageType.VIDEO ||
                    message.isVideo();

            if ((mediaItems == null || mediaItems.isEmpty()) && (hasValidPath || hasBitmap || isImageOrVideoType)) {
                mediaItems = new ArrayList<>();
                ChatMessage.MediaItem singleItem = new ChatMessage.MediaItem(
                    message.getImagePath(),
                    message.isVideo() || message.getMessageType() == ChatMessage.MessageType.VIDEO,
                    message.getVideoDuration()
                );
                mediaItems.add(singleItem);
                message.setMediaItems(mediaItems);
            }

            if (mediaItems != null && !mediaItems.isEmpty()) {
                if (layoutMediaContainer != null) layoutMediaContainer.setVisibility(View.VISIBLE);

                applyMediaBubblePadding(layoutMediaContainer, message);

                View layoutSingleMedia = refs != null ? refs.layoutSingleMedia
                        : (layoutMediaContainer != null ? layoutMediaContainer.findViewById(R.id.layoutSingleMedia) : null);
                View layoutGridMedia = refs != null ? refs.layoutGridMedia
                        : (layoutMediaContainer != null ? layoutMediaContainer.findViewById(R.id.layoutGridMedia) : null);
                View layoutSliderMedia = refs != null ? refs.layoutSliderMedia
                        : (layoutMediaContainer != null ? layoutMediaContainer.findViewById(R.id.layoutSliderMedia) : null);

                int count = mediaItems.size();

                if (count == 1) {
                    if (layoutSingleMedia != null) layoutSingleMedia.setVisibility(View.VISIBLE);
                    if (layoutGridMedia != null) layoutGridMedia.setVisibility(View.GONE);
                    if (layoutSliderMedia != null) layoutSliderMedia.setVisibility(View.GONE);

                    ChatMessage.MediaItem single = mediaItems.get(0);
                    bindSingleMediaItem(single, layoutSingleMedia != null ? layoutSingleMedia : layoutMediaContainer, message, ivMessageImage, videoMessagePreview, ivVideoPlayBadge, tvVideoDuration, position);
                } else if (message.isGridMediaLayout()) {
                    if (layoutSingleMedia != null) layoutSingleMedia.setVisibility(View.GONE);
                    if (layoutGridMedia != null) layoutGridMedia.setVisibility(View.VISIBLE);
                    if (layoutSliderMedia != null) layoutSliderMedia.setVisibility(View.GONE);

                    bindGridMediaItems(mediaItems, layoutGridMedia, message, position);
                } else {
                    if (layoutSingleMedia != null) layoutSingleMedia.setVisibility(View.GONE);
                    if (layoutGridMedia != null) layoutGridMedia.setVisibility(View.GONE);
                    if (layoutSliderMedia != null) layoutSliderMedia.setVisibility(View.VISIBLE);

                    bindSliderMediaItems(mediaItems, layoutSliderMedia, message, position);
                }
            } else {
                if (layoutMediaContainer != null) layoutMediaContainer.setVisibility(View.GONE);
            }
        }
    }

    private long parseVoiceDurationMs(ChatMessage message) {
        if (message == null || message.getAudioDuration() == null) return 0L;
        String raw = message.getAudioDuration().trim();
        if (raw.isEmpty()) return 0L;
        try {
            String[] parts = raw.split(":");
            if (parts.length == 2) {
                long m = Long.parseLong(parts[0].trim());
                long s = Long.parseLong(parts[1].trim());
                return (m * 60L + s) * 1000L;
            } else if (parts.length == 3) {
                long h = Long.parseLong(parts[0].trim());
                long m = Long.parseLong(parts[1].trim());
                long s = Long.parseLong(parts[2].trim());
                return (h * 3600L + m * 60L + s) * 1000L;
            }
        } catch (Exception ignored) {}
        return 0L;
    }

    public interface OnVideoNotePlaybackListener {
        void onVideoNoteStarted(ChatMessage message, android.media.MediaPlayer mp, String shape, int position);
        void onVideoNoteStopped(ChatMessage message);
        void onPlayNextVideoNote(int nextPosition);
        default void onVideoNotePlayStateChanged(ChatMessage message, boolean isPlaying) {}
        default void onVideoNotePositionChanged(ChatMessage message, int currentMs, int durationMs) {}
    }

    private OnVideoNotePlaybackListener videoNotePlaybackListener;

    public void setOnVideoNotePlaybackListener(OnVideoNotePlaybackListener listener) {
        this.videoNotePlaybackListener = listener;
    }

    private ChatMessage currentlyPlayingVideoNote = null;
    private int currentlyPlayingPosition = -1;
    private String pendingResumeVideoNoteId = null;
    private int pendingResumeVideoNotePosMs = 0;
    private boolean pendingResumeVideoNoteAutoPlay = true;

    public ChatMessage getCurrentlyPlayingVideoNote() {
        return currentlyPlayingVideoNote;
    }

    public int getCurrentlyPlayingPosition() {
        return currentlyPlayingPosition;
    }

    public boolean resumeVideoNoteAt(RecyclerView recyclerView, int position, int positionMs, boolean autoPlay) {
        if (recyclerView == null || messages == null || position < 0 || position >= messages.size()) return false;
        ChatMessage msg = messages.get(position);
        if (msg == null) return false;
        RecyclerView.ViewHolder holder = recyclerView.findViewHolderForAdapterPosition(position);
        if (holder == null || holder.itemView == null) return false;
        View vnContainer = holder.itemView.findViewById(R.id.layoutVideoNoteContainer);
        if (vnContainer == null) return false;
        pendingResumeVideoNoteId = msg.getMessageId();
        pendingResumeVideoNotePosMs = Math.max(0, positionMs);
        pendingResumeVideoNoteAutoPlay = autoPlay;
        vnContainer.performClick();
        return true;
    }

    private RecyclerView mRecyclerView;

    @Override
    public void onAttachedToRecyclerView(@NonNull RecyclerView recyclerView) {
        super.onAttachedToRecyclerView(recyclerView);
        this.mRecyclerView = recyclerView;
        MediaPlayerActivity.setHeroSourceLookup(heroSourceLookup);
        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView rv, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING && currentlyPlayingPosition >= 0) {
                    for (int i = 0; i < rv.getChildCount(); i++) {
                        rv.getChildAt(i).animate().translationY(0f).setDuration(120).start();
                    }
                }
            }
        });
    }

    @Override
    public void onDetachedFromRecyclerView(@NonNull RecyclerView recyclerView) {
        super.onDetachedFromRecyclerView(recyclerView);
        this.mRecyclerView = null;
        MediaPlayerActivity.setHeroSourceLookup(null);
        stopVideoProgressAnimation();
    }

    private void requestAudioFocusForVideoNote(Context context) {
        android.media.AudioManager audioManager = (android.media.AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            audioManager.requestAudioFocus(null, android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
        }
    }

    private void abandonAudioFocusForVideoNote(Context context) {
        android.media.AudioManager audioManager = (android.media.AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            audioManager.abandonAudioFocus(null);
        }
    }

    private void disableParentClipping(View child) {
        if (child == null) return;
        child.setClipToOutline(false);
        android.view.ViewParent p = child.getParent();
        while (p != null) {
            if (p instanceof android.view.ViewGroup) {
                android.view.ViewGroup vg = (android.view.ViewGroup) p;
                vg.setClipChildren(false);
                vg.setClipToPadding(false);
                vg.setClipToOutline(false);
                if (vg.getLayerType() != View.LAYER_TYPE_NONE) {
                    vg.setLayerType(View.LAYER_TYPE_NONE, null);
                }
                if (vg == mRecyclerView) {
                    break;
                }
            }
            p = p.getParent();
        }
    }

    private void animateExpandVideoNoteContainer(View vnContainer, boolean isOutgoing, int position) {
        if (vnContainer == null) return;
        disableParentClipping(vnContainer);
        vnContainer.animate().cancel();

        float density = vnContainer.getContext().getResources().getDisplayMetrics().density;
        float w = vnContainer.getWidth() > 0 ? vnContainer.getWidth() : (200f * density);
        float h = vnContainer.getHeight() > 0 ? vnContainer.getHeight() : (200f * density);

        // Balanced pivot to preserve full shape boundaries without screen border clipping
        vnContainer.setPivotX(isOutgoing ? (w * 0.85f) : (w * 0.15f));
        vnContainer.setPivotY(h / 2f);

        vnContainer.animate()
            .scaleX(1.20f)
            .scaleY(1.20f)
            .translationZ(1.5f * density)
            .setDuration(190)
            .setInterpolator(new FastOutSlowInInterpolator())
            .start();

        if (mRecyclerView != null) {
            float shiftY = 24f * density;
            for (int i = 0; i < mRecyclerView.getChildCount(); i++) {
                View child = mRecyclerView.getChildAt(i);
                RecyclerView.ViewHolder vh = mRecyclerView.getChildViewHolder(child);
                if (vh != null) {
                    int pos = vh.getAdapterPosition();
                    if (pos != RecyclerView.NO_POSITION) {
                        if (pos == position) {
                            child.animate().cancel();
                            child.setElevation(0f);
                            child.setTranslationZ(2f * density);
                            if (child.getTranslationY() != 0f) {
                                child.animate()
                                    .translationY(0f)
                                    .setDuration(190)
                                    .setInterpolator(new FastOutSlowInInterpolator())
                                    .start();
                            }
                        } else {
                            float targetY = (pos < position) ? -shiftY : shiftY;
                            child.setElevation(0f);
                            child.setTranslationZ(0f);
                            child.animate().cancel();
                            child.animate()
                                .translationY(targetY)
                                .setDuration(200)
                                .setInterpolator(new FastOutSlowInInterpolator())
                                .start();
                        }
                    }
                }
            }
        }
    }

    private View findRecyclerRowForView(View view) {
        if (view == null || mRecyclerView == null) return null;
        View cur = view;
        while (cur != null && cur.getParent() instanceof View) {
            View parent = (View) cur.getParent();
            if (parent == mRecyclerView) {
                return cur;
            }
            cur = parent;
        }
        return null;
    }

    private void animateShrinkSingleVideoNote(View vnContainer) {
        if (vnContainer == null) return;
        final View rowChild = findRecyclerRowForView(vnContainer);
        vnContainer.animate().cancel();
        vnContainer.animate()
            .scaleX(1.0f)
            .scaleY(1.0f)
            .translationX(0f)
            .translationZ(0f)
            .setDuration(190)
            .setInterpolator(new FastOutSlowInInterpolator())
            .withEndAction(() -> {
                if (rowChild != null && mRecyclerView != null) {
                    RecyclerView.ViewHolder vh = mRecyclerView.getChildViewHolder(rowChild);
                    int adapterPos = vh != null ? vh.getAdapterPosition() : RecyclerView.NO_POSITION;
                    if (adapterPos != currentlyPlayingPosition) {
                        rowChild.setElevation(0f);
                        rowChild.setTranslationZ(0f);
                    }
                }
            })
            .start();
    }

    private void animateShrinkVideoNoteContainer(View vnContainer) {
        animateShrinkSingleVideoNote(vnContainer);
        if (mRecyclerView != null) {
            for (int i = 0; i < mRecyclerView.getChildCount(); i++) {
                final View child = mRecyclerView.getChildAt(i);
                child.animate().cancel();
                child.animate()
                    .translationY(0f)
                    .setDuration(190)
                    .setInterpolator(new FastOutSlowInInterpolator())
                    .withEndAction(() -> {
                        child.setElevation(0f);
                        child.setTranslationZ(0f);
                    })
                    .start();
            }
        }
    }

    private void stopPreviousVideoNoteHolder(int prevPos, boolean resetSurroundingChildren) {
        stopVideoProgressAnimation();
        if (prevPos >= 0 && mRecyclerView != null) {
            RecyclerView.ViewHolder holder = mRecyclerView.findViewHolderForAdapterPosition(prevPos);
            if (holder != null && holder.itemView != null) {
                abandonAudioFocusForVideoNote(holder.itemView.getContext());
                View vnContainer = holder.itemView.findViewById(R.id.layoutVideoNoteContainer);
                if (vnContainer != null) {
                    if (resetSurroundingChildren) {
                        animateShrinkVideoNoteContainer(vnContainer);
                    } else {
                        animateShrinkSingleVideoNote(vnContainer);
                    }
                }
                com.messenger.prime.TextureVideoView vv = holder.itemView.findViewById(R.id.vvVideoNotePlayer);
                ImageView ivPlayIcon = holder.itemView.findViewById(R.id.ivVideoNotePlayIcon);
                ImageView ivImg = holder.itemView.findViewById(R.id.ivVideoNoteImage);
                if (ivImg != null) {
                    ivImg.animate().cancel();
                    ivImg.setAlpha(1f);
                    ivImg.setVisibility(View.VISIBLE);
                }
                if (vv != null) {
                    vv.animate().cancel();
                    vv.setAlpha(1f);
                    vv.pause();
                    vv.stopPlayback();
                    vv.setVisibility(View.GONE);
                }
                if (ivPlayIcon != null) {
                    ivPlayIcon.animate().cancel();
                    ivPlayIcon.setAlpha(1f);
                    ivPlayIcon.setVisibility(View.VISIBLE);
                }
                com.messenger.prime.PrimeWaterLoadingView pb = holder.itemView.findViewById(R.id.pbVideoNoteFrameProgress);
                if (pb != null) {
                    pb.setBorderWaveActive(false);
                    pb.setScrubbingEnabled(false);
                    pb.setOnProgressChangeListener(null);
                    pb.setOnScrubStateChangeListener(null);
                    pb.setProgress(0);
                }
            }
        }
        currentlyPlayingVideoNote = null;
        currentlyPlayingPosition = -1;
    }

    public void stopCurrentlyPlayingVideoNote() {
        int prevPos = currentlyPlayingPosition;
        boolean hadActive = currentlyPlayingVideoNote != null || prevPos >= 0;
        if (!hadActive) {
            return;
        }
        stopPreviousVideoNoteHolder(prevPos, true);
        if (mRecyclerView != null && prevPos >= 0 && mRecyclerView.findViewHolderForAdapterPosition(prevPos) == null) {
            notifyItemChanged(prevPos);
        }
    }

    public void seekActiveVideoNote(RecyclerView recyclerView, int targetMs) {
        if (recyclerView == null || currentlyPlayingPosition < 0) return;
        RecyclerView.ViewHolder holder = recyclerView.findViewHolderForAdapterPosition(currentlyPlayingPosition);
        if (holder != null && holder.itemView != null) {
            com.messenger.prime.TextureVideoView vv = holder.itemView.findViewById(R.id.vvVideoNotePlayer);
            com.messenger.prime.PrimeWaterLoadingView pb = holder.itemView.findViewById(R.id.pbVideoNoteFrameProgress);
            if (vv != null) {
                int dur = vv.getDuration();
                int clampedMs = dur > 0 ? Math.max(0, Math.min(targetMs, dur)) : Math.max(0, targetMs);
                vv.seekTo(clampedMs, true);
                if (pb != null && dur > 0 && !pb.isScrubbing()) {
                    pb.setMax(1000);
                    pb.setProgress((int) (((long) clampedMs * 1000L) / dur));
                }
            }
        }
    }

    public boolean setActiveVideoNotePlaying(RecyclerView recyclerView, boolean play) {
        if (recyclerView == null || currentlyPlayingPosition < 0) return false;
        RecyclerView.ViewHolder holder = recyclerView.findViewHolderForAdapterPosition(currentlyPlayingPosition);
        if (holder == null) return false;
        com.messenger.prime.TextureVideoView vv = holder.itemView.findViewById(R.id.vvVideoNotePlayer);
        com.messenger.prime.PrimeWaterLoadingView pb = holder.itemView.findViewById(R.id.pbVideoNoteFrameProgress);
        ImageView ivPlayIcon = holder.itemView.findViewById(R.id.ivVideoNotePlayIcon);
        if (vv == null) return false;
        if (play) {
            requestAudioFocusForVideoNote(holder.itemView.getContext());
            vv.start();
            if (ivPlayIcon != null) ivPlayIcon.setVisibility(View.GONE);
            if (pb != null) {
                pb.setScrubbingEnabled(false);
                pb.setBorderWaveActive(true);
                startVideoProgressAnimation(vv, pb);
            }
        } else {
            vv.pause();
            abandonAudioFocusForVideoNote(holder.itemView.getContext());
            stopVideoProgressAnimation();
            if (pb != null) {
                pb.setBorderWaveActive(false);
                pb.setScrubbingEnabled(true);
            }
            if (ivPlayIcon != null) {
                ivPlayIcon.setVisibility(View.VISIBLE);
                ivPlayIcon.setAlpha(0.92f);
            }
        }
        return true;
    }

    public void syncVideoNoteTimestamp(RecyclerView recyclerView, int position, int msec) {
        if (recyclerView != null && position >= 0) {
            RecyclerView.ViewHolder holder = recyclerView.findViewHolderForAdapterPosition(position);
            if (holder != null && holder.itemView != null) {
                com.messenger.prime.TextureVideoView vv = holder.itemView.findViewById(R.id.vvVideoNotePlayer);
                com.messenger.prime.PrimeWaterLoadingView pb = holder.itemView.findViewById(R.id.pbVideoNoteFrameProgress);
                ImageView ivImg = holder.itemView.findViewById(R.id.ivVideoNoteImage);
                ImageView ivPlayIcon = holder.itemView.findViewById(R.id.ivVideoNotePlayIcon);
                if (vv != null) {
                    if (ivImg != null) ivImg.setVisibility(View.GONE);
                    vv.setVisibility(View.VISIBLE);
                    if (ivPlayIcon != null) ivPlayIcon.setVisibility(View.GONE);
                    vv.seekTo(msec, true);
                    vv.start();
                    if (pb != null) {
                        pb.setMax(1000);
                        int dur = vv.getDuration();
                        if (dur > 0) {
                            pb.setProgress((int) (((long) msec * 1000L) / dur));
                        }
                        pb.setBorderWaveActive(true);
                        startVideoProgressAnimation(vv, pb);
                    }
                }
            }
        }
    }

    public int findNextVideoNotePosition(int startPos) {
        if (messages == null) return -1;
        for (int i = startPos + 1; i < messages.size(); i++) {
            ChatMessage msg = messages.get(i);
            if (msg != null && msg.getText() != null && msg.getText().startsWith("VIDEO_NOTE:")) {
                return i;
            }
        }
        return -1;
    }

    private void applyBubbleCornerRadius(
            View layoutBubble,
            boolean isOutgoing,
            ChatBubbleStyleManager.GroupPosition groupPos
    ) {
        if (layoutBubble == null) return;
        Context ctx = layoutBubble.getContext();
        ensureAppearanceCache(ctx);
        ChatBubbleStyleManager.GroupPosition safeGroup =
                groupPos != null ? groupPos : ChatBubbleStyleManager.GroupPosition.SINGLE;

        String styleKey = cachedAppearanceKey + ":" + isOutgoing + ":" + safeGroup.name();
        if (styleKey.equals(layoutBubble.getTag(R.id.tag_bubble_style_key))
                && layoutBubble.getBackground() instanceof GradientDrawable) {
            return;
        }

        float innerRadiusPx = ChatBubbleStyleManager.computeInnerRadiusPx(cachedBubbleRadiusPx, cachedTailRadiusPx, cachedDensity);
        float[] radii = ChatBubbleStyleManager.computeCornerRadiiPx(
                cachedBubbleRadiusPx,
                cachedTailRadiusPx,
                innerRadiusPx,
                isOutgoing,
                safeGroup,
                cachedBubbleConfig.getTailMode()
        );
        ChatBubbleStyleManager.BubblePalette palette = isOutgoing ? cachedOutgoingPalette : cachedIncomingPalette;

        GradientDrawable existing = (layoutBubble.getBackground() instanceof GradientDrawable)
                ? (GradientDrawable) layoutBubble.getBackground()
                : null;
        GradientDrawable drawable = ChatBubbleStyleManager.applyPaletteToDrawable(existing, palette, radii);
        if (drawable != existing) {
            layoutBubble.setBackground(drawable);
        }
        layoutBubble.setTag(R.id.tag_bubble_style_key, styleKey);
        layoutBubble.setTag(R.id.tag_bubble_group_key, safeGroup.name());
    }

    private void applyResponsiveTextMaxWidth(TextView tvMessageText, Context context) {
        applyResponsiveTextMaxWidth(tvMessageText, context, -1);
    }

    private void applyResponsiveTextMaxWidth(TextView tvMessageText, Context context, int attachmentWidthPx) {
        if (tvMessageText == null || context == null) return;
        if (attachmentWidthPx > 0) {
            tvMessageText.setMaxWidth(attachmentWidthPx);
            return;
        }
        android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int screenWidthDp = context.getResources().getConfiguration().screenWidthDp;
        if (screenWidthDp >= 520) {
            int maxWidthPx = Math.min((int) (460 * dm.density), (int) (dm.widthPixels * 0.68f));
            tvMessageText.setMaxWidth(maxWidthPx);
        } else {
            tvMessageText.setMaxWidth(Integer.MAX_VALUE);
        }
    }

    private int getActiveAttachmentWidthPx(
            Context context,
            View layoutMediaContainer,
            View layoutFileContainer,
            View layoutMusicContainer,
            View layoutVoiceContainer
    ) {
        if (context == null) return -1;
        ensureAppearanceCache(context);
        if (layoutMediaContainer != null && layoutMediaContainer.getVisibility() == View.VISIBLE) {
            ViewGroup.LayoutParams lp = layoutMediaContainer.getLayoutParams();
            if (lp != null && lp.width > 0) {
                return lp.width;
            }
            return (int) (264 * cachedDensity);
        }
        if (layoutFileContainer != null && layoutFileContainer.getVisibility() == View.VISIBLE) {
            ViewGroup.LayoutParams lp = layoutFileContainer.getLayoutParams();
            return (lp != null && lp.width > 0) ? lp.width : (int) (248 * cachedDensity);
        }
        if (layoutMusicContainer != null && layoutMusicContainer.getVisibility() == View.VISIBLE) {
            ViewGroup.LayoutParams lp = layoutMusicContainer.getLayoutParams();
            return (lp != null && lp.width > 0) ? lp.width : (int) (220 * cachedDensity);
        }
        if (layoutVoiceContainer != null && layoutVoiceContainer.getVisibility() == View.VISIBLE) {
            ViewGroup.LayoutParams lp = layoutVoiceContainer.getLayoutParams();
            return (lp != null && lp.width > 0) ? lp.width : (int) (256 * cachedDensity);
        }
        return -1;
    }

    private void applyAttachmentWidthConstraints(
            View itemView,
            BubbleViewRefs refs,
            TextView tvMessageText,
            Context context,
            int attachmentWidthPx
    ) {
        applyResponsiveTextMaxWidth(tvMessageText, context, attachmentWidthPx);
        if (itemView == null) return;
        View layoutQuoted = refs != null ? refs.layoutQuotedReply : itemView.findViewById(R.id.layoutQuotedReply);
        if (layoutQuoted != null) {
            int targetW = attachmentWidthPx > 0 ? attachmentWidthPx : ViewGroup.LayoutParams.MATCH_PARENT;
            ViewGroup.LayoutParams lp = layoutQuoted.getLayoutParams();
            if (lp != null && lp.width != targetW) {
                lp.width = targetW;
                layoutQuoted.setLayoutParams(lp);
            }
        }
        View layoutLink = refs != null ? refs.layoutLinkPreview : itemView.findViewById(R.id.layoutLinkPreview);
        if (layoutLink != null) {
            int targetW = attachmentWidthPx > 0 ? attachmentWidthPx : ViewGroup.LayoutParams.MATCH_PARENT;
            ViewGroup.LayoutParams lp = layoutLink.getLayoutParams();
            if (lp != null && lp.width != targetW) {
                lp.width = targetW;
                layoutLink.setLayoutParams(lp);
            }
        }
    }

    private void resetBubbleForNormalMessage(
            View itemView,
            BubbleViewRefs refs,
            ImageView img,
            com.messenger.prime.TextureVideoView vv,
            boolean isOutgoing,
            ChatBubbleStyleManager.GroupPosition groupPos
    ) {
        Context ctx = itemView.getContext();
        ensureAppearanceCache(ctx);

        View layoutBubble = refs != null ? refs.layoutBubble
                : itemView.findViewById(isOutgoing ? R.id.layoutOutgoingBubble : R.id.layoutIncomingBubble);
        if (layoutBubble != null) {
            updateLayoutParamsIfChanged(
                    layoutBubble,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    isOutgoing ? Gravity.END : Gravity.START
            );
            applyBubbleCornerRadius(layoutBubble, isOutgoing, groupPos);
            int[] padDp = ChatBubbleStyleManager.computeBubblePaddingDp(cachedBubbleConfig.getDensity());
            int padH = Math.round(padDp[0] * cachedDensity);
            int padV = Math.round(padDp[1] * cachedDensity);
            if (layoutBubble.getPaddingLeft() != padH
                    || layoutBubble.getPaddingTop() != padV
                    || layoutBubble.getPaddingRight() != padH
                    || layoutBubble.getPaddingBottom() != padV) {
                layoutBubble.setPadding(padH, padV, padH, padV);
            }
        }

        View layoutBlock = refs != null ? refs.layoutBlock
                : itemView.findViewById(isOutgoing ? R.id.layoutOutgoingMessageBlock : R.id.layoutIncomingMessageBlock);
        if (layoutBlock != null) {
            updateLayoutParamsIfChanged(
                    layoutBlock,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    isOutgoing ? Gravity.END : Gravity.START
            );
            if (layoutBlock instanceof LinearLayout) {
                ((LinearLayout) layoutBlock).setGravity(isOutgoing ? Gravity.END : Gravity.START);
            }
        }

        View vnContainer = refs != null ? refs.layoutVideoNoteContainer : itemView.findViewById(R.id.layoutVideoNoteContainer);
        if (vnContainer != null) {
            vnContainer.setVisibility(View.GONE);
        }

        View badgeIn = refs != null ? refs.ivRichBadgeIn : itemView.findViewById(R.id.ivRichBadgeIn);
        if (badgeIn != null) badgeIn.setVisibility(View.GONE);

        View badgeOut = refs != null ? refs.ivRichBadgeOut : itemView.findViewById(R.id.ivRichBadgeOut);
        if (badgeOut != null) badgeOut.setVisibility(View.GONE);

        View stickerTag = refs != null ? refs.layoutStickerPackTag : itemView.findViewById(R.id.layoutStickerPackTag);
        if (stickerTag != null) {
            stickerTag.setVisibility(View.GONE);
        }

        View timeContainer = refs != null ? refs.layoutMessageTimeContainer : itemView.findViewById(R.id.layoutMessageTimeContainer);
        if (timeContainer != null) {
            if (timeContainer.getBackground() != null) {
                timeContainer.setBackground(null);
            }
            if (timeContainer.getPaddingLeft() != 0 || timeContainer.getPaddingTop() != 0
                    || timeContainer.getPaddingRight() != 0 || timeContainer.getPaddingBottom() != 0) {
                timeContainer.setPadding(0, 0, 0, 0);
            }
        }

        View layoutMediaContainer = refs != null ? refs.layoutMediaContainer : itemView.findViewById(R.id.layoutMediaContainer);
        if (layoutMediaContainer != null) {
            updateLayoutParamsIfChanged(
                    layoutMediaContainer,
                    (int) (240 * cachedDensity),
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    isOutgoing ? Gravity.END : Gravity.START
            );
            clearRoundedOutline(layoutMediaContainer);
        }

        View layoutSingleMedia = refs != null ? refs.layoutSingleMedia : itemView.findViewById(R.id.layoutSingleMedia);
        if (layoutSingleMedia != null) {
            updateLayoutParamsIfChanged(
                    layoutSingleMedia,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    isOutgoing ? Gravity.END : Gravity.START
            );
            clearRoundedOutline(layoutSingleMedia);
        }

        if (img == null) img = itemView.findViewById(R.id.ivMessageImage);
        if (img != null) {
            clearRoundedOutline(img);
            if (img.getScaleType() != ImageView.ScaleType.CENTER_CROP) {
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            }
            if (img instanceof ShapeableImageView) {
                float innerR = getInnerMediaRadius(ctx, 3f * cachedDensity);
                applyShapeAppearanceIfChanged((ShapeableImageView) img, innerR, innerR, innerR, innerR);
            }
        }

        if (vv == null) vv = itemView.findViewById(R.id.videoMessagePreview);
        if (vv != null) {
            clearRoundedOutline(vv);
            vv.setScaleX(1.0f);
            vv.setScaleY(1.0f);
        }
    }

    private void applyCenterCropToVideoView(VideoView vv, android.media.MediaPlayer mp) {
        if (vv == null || mp == null) return;
        int videoWidth = mp.getVideoWidth();
        int videoHeight = mp.getVideoHeight();
        int viewWidth = vv.getWidth();
        int viewHeight = vv.getHeight();

        if (videoWidth > 0 && videoHeight > 0 && viewWidth > 0 && viewHeight > 0) {
            float videoAspect = (float) videoWidth / (float) videoHeight;
            float viewAspect = (float) viewWidth / (float) viewHeight;

            if (videoAspect > viewAspect) {
                vv.setScaleX(videoAspect / viewAspect);
                vv.setScaleY(1.0f);
            } else {
                vv.setScaleX(1.0f);
                vv.setScaleY(viewAspect / videoAspect);
            }
        }
    }

    private final android.os.Handler videoProgressHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable activeVideoProgressRunnable = null;

    private void startVideoProgressAnimation(com.messenger.prime.TextureVideoView vv, com.messenger.prime.PrimeWaterLoadingView pbFrame) {
        stopVideoProgressAnimation();
        if (pbFrame != null) {
            pbFrame.setMax(1000);
        }

        activeVideoProgressRunnable = new Runnable() {
            @Override
            public void run() {
                if (vv != null && vv.isPlaying() && pbFrame != null) {
                    if (!pbFrame.isScrubbing()) {
                        int cur = vv.getCurrentPosition();
                        int dur = vv.getDuration();
                        if (dur > 0) {
                            pbFrame.setProgress((int) (((long) cur * 1000L) / dur));
                        }
                    }
                    videoProgressHandler.postDelayed(this, 40);
                }
            }
        };
        videoProgressHandler.post(activeVideoProgressRunnable);
    }

    private void stopVideoProgressAnimation() {
        if (activeVideoProgressRunnable != null) {
            videoProgressHandler.removeCallbacks(activeVideoProgressRunnable);
            activeVideoProgressRunnable = null;
        }
    }

    private void wireVideoNoteScrubbing(
            View itemView,
            ChatMessage message,
            com.messenger.prime.TextureVideoView vvPlayer,
            com.messenger.prime.PrimeWaterLoadingView pbFrame,
            ImageView ivPlayIcon,
            boolean initiallyPaused
    ) {
        if (pbFrame == null) return;
        pbFrame.setMax(1000);
        pbFrame.setScrubbingEnabled(initiallyPaused);
        final long[] lastSeekTimeMs = new long[]{0L};

        pbFrame.setOnScrubStateChangeListener(scrubbing -> {
            if (mRecyclerView != null) {
                mRecyclerView.requestDisallowInterceptTouchEvent(scrubbing);
            }
            if (vvPlayer == null) return kotlin.Unit.INSTANCE;
            if (scrubbing) {
                if (vvPlayer.isPlaying()) {
                    vvPlayer.pause();
                }
                if (ivPlayIcon != null) ivPlayIcon.setVisibility(View.GONE);
            } else {
                int dur = vvPlayer.getDuration();
                if (dur > 0) {
                    int maxVal = Math.max(1, pbFrame.getMax());
                    int targetMs = (int) (((long) pbFrame.getProgress() * dur) / maxVal);
                    vvPlayer.seekTo(targetMs, true);
                    if (videoNotePlaybackListener != null) {
                        videoNotePlaybackListener.onVideoNotePositionChanged(message, targetMs, dur);
                    }
                }
                if (ivPlayIcon != null) {
                    ivPlayIcon.setVisibility(View.VISIBLE);
                    ivPlayIcon.setAlpha(0.92f);
                }
                if (videoNotePlaybackListener != null) {
                    videoNotePlaybackListener.onVideoNotePlayStateChanged(message, false);
                }
            }
            return kotlin.Unit.INSTANCE;
        });

        pbFrame.setOnProgressChangeListener(prog -> {
            if (vvPlayer == null) return kotlin.Unit.INSTANCE;
            int dur = vvPlayer.getDuration();
            if (dur > 0) {
                int maxVal = Math.max(1, pbFrame.getMax());
                int targetMs = (int) (((long) prog * dur) / maxVal);
                long now = System.currentTimeMillis();
                if (now - lastSeekTimeMs[0] >= 45L) {
                    lastSeekTimeMs[0] = now;
                    vvPlayer.seekTo(targetMs, true);
                }
                if (videoNotePlaybackListener != null) {
                    videoNotePlaybackListener.onVideoNotePositionChanged(message, targetMs, dur);
                }
            }
            return kotlin.Unit.INSTANCE;
        });
    }

    private void bindVideoNoteMessage(
            View itemView,
            BubbleViewRefs refs,
            View layoutSelectionCircle,
            ImageView ivSelectionCheck,
            ImageView ivMessageStatus,
            ChatMessage message,
            boolean isOutgoing,
            int position
    ) {
        FrameLayout vnContainer = refs != null ? refs.layoutVideoNoteContainer : itemView.findViewById(R.id.layoutVideoNoteContainer);
        if (vnContainer == null) return;

        ImageView ivImg = refs != null ? refs.ivVideoNoteImage : itemView.findViewById(R.id.ivVideoNoteImage);
        com.messenger.prime.TextureVideoView vvPlayer = refs != null ? refs.vvVideoNotePlayer : itemView.findViewById(R.id.vvVideoNotePlayer);
        com.messenger.prime.PrimeWaterLoadingView pbFrame = refs != null ? refs.pbVideoNoteFrameProgress : itemView.findViewById(R.id.pbVideoNoteFrameProgress);
        ImageView ivPlayIcon = refs != null ? refs.ivVideoNotePlayIcon : itemView.findViewById(R.id.ivVideoNotePlayIcon);
        TextView tvTime = refs != null ? refs.tvVideoNoteTimeBadge : itemView.findViewById(R.id.tvVideoNoteTimeBadge);

        ensureAppearanceCache(itemView.getContext());

        View layoutBubble = refs != null ? refs.layoutBubble
                : itemView.findViewById(isOutgoing ? R.id.layoutOutgoingBubble : R.id.layoutIncomingBubble);
        if (layoutBubble != null) {
            layoutBubble.setTag(R.id.tag_bubble_style_key, null);
            layoutBubble.setBackground(null);
            layoutBubble.setPadding(0, 0, 0, 0);
            layoutBubble.setLayerType(View.LAYER_TYPE_NONE, null);
            if (layoutBubble instanceof ViewGroup) {
                ((ViewGroup) layoutBubble).setClipChildren(false);
                ((ViewGroup) layoutBubble).setClipToPadding(false);
            }
        }
        if (itemView instanceof ViewGroup) {
            ((ViewGroup) itemView).setClipChildren(false);
            ((ViewGroup) itemView).setClipToPadding(false);
        }

        View layoutMediaContainer = refs != null ? refs.layoutMediaContainer : itemView.findViewById(R.id.layoutMediaContainer);
        if (layoutMediaContainer != null) {
            layoutMediaContainer.setVisibility(View.GONE);
        }

        vnContainer.setVisibility(View.VISIBLE);

        updateLayoutParamsIfChanged(
                vnContainer,
                vnContainer.getLayoutParams() != null ? vnContainer.getLayoutParams().width : ViewGroup.LayoutParams.WRAP_CONTENT,
                vnContainer.getLayoutParams() != null ? vnContainer.getLayoutParams().height : ViewGroup.LayoutParams.WRAP_CONTENT,
                isOutgoing ? (Gravity.END | Gravity.RIGHT) : (Gravity.START | Gravity.LEFT)
        );

        View block = refs != null ? refs.layoutBlock
                : itemView.findViewById(isOutgoing ? R.id.layoutOutgoingMessageBlock : R.id.layoutIncomingMessageBlock);
        if (block instanceof LinearLayout) {
            ((LinearLayout) block).setGravity(isOutgoing ? (Gravity.END | Gravity.RIGHT) : (Gravity.START | Gravity.LEFT));
        }

        String shape = message != null ? message.getVideoNoteShapeTag() : "50";

        if (pbFrame != null) {
            pbFrame.setMax(1000);
            pbFrame.setBorderProgressMode(true);
            pbFrame.setStaticShapeType(shape);
            pbFrame.setIndicatorColor(cachedAccentColor);
        }

        applyShapeToMediaViews(vnContainer, ivImg, vvPlayer, shape);

        if (tvTime != null) {
            tvTime.setText(formatTime(message));
        }

        boolean isThisMessagePlaying = currentlyPlayingVideoNote != null &&
            message != null &&
            message.getMessageId() != null &&
            message.getMessageId().equals(currentlyPlayingVideoNote.getMessageId());

        if (!isThisMessagePlaying) {
            if (vvPlayer != null) {
                vvPlayer.stopPlayback();
                vvPlayer.setVisibility(View.GONE);
            }
            if (ivImg != null) ivImg.setVisibility(View.VISIBLE);
            if (ivPlayIcon != null) {
                ivPlayIcon.setVisibility(View.VISIBLE);
                ivPlayIcon.setAlpha(1f);
            }
            if (pbFrame != null) {
                pbFrame.setBorderWaveActive(false);
                pbFrame.setScrubbingEnabled(false);
                pbFrame.setOnProgressChangeListener(null);
                pbFrame.setOnScrubStateChangeListener(null);
                pbFrame.setProgress(0);
            }
            vnContainer.animate().cancel();
            vnContainer.setScaleX(1.0f);
            vnContainer.setScaleY(1.0f);
            vnContainer.setTranslationZ(0f);
            itemView.setElevation(0f);
            itemView.setTranslationZ(0f);
        } else {
            disableParentClipping(vnContainer);
            float density = itemView.getContext().getResources().getDisplayMetrics().density;
            float w = vnContainer.getWidth() > 0 ? vnContainer.getWidth() : (200f * density);
            float h = vnContainer.getHeight() > 0 ? vnContainer.getHeight() : (200f * density);
            vnContainer.setPivotX(isOutgoing ? w * 0.90f : w * 0.10f);
            vnContainer.setPivotY(h / 2f);
            vnContainer.setScaleX(1.20f);
            vnContainer.setScaleY(1.20f);
            vnContainer.setTranslationZ(1.5f * density);
            itemView.setElevation(0f);
            itemView.setTranslationZ(2f * density);
            boolean isPausedHere = vvPlayer != null && vvPlayer.getVisibility() == View.VISIBLE && !vvPlayer.isPlaying();
            if (vvPlayer != null && vvPlayer.getVisibility() == View.VISIBLE) {
                if (ivImg != null) ivImg.setVisibility(View.GONE);
                if (ivPlayIcon != null) {
                    ivPlayIcon.setVisibility(vvPlayer.isPlaying() ? View.GONE : View.VISIBLE);
                    ivPlayIcon.setAlpha(0.92f);
                }
                if (pbFrame != null) {
                    pbFrame.setBorderWaveActive(vvPlayer.isPlaying());
                    if (vvPlayer.getDuration() > 0 && !pbFrame.isScrubbing()) {
                        pbFrame.setProgress((int) (((long) vvPlayer.getCurrentPosition() * 1000L) / vvPlayer.getDuration()));
                    }
                }
            }
            wireVideoNoteScrubbing(itemView, message, vvPlayer, pbFrame, ivPlayIcon, isPausedHere);
        }

        String videoPath = message.getImagePath();
        if (videoPath != null && new File(videoPath).exists()) {
            com.messenger.prime.TextureVideoView.prefetchMetadata(itemView.getContext(), videoPath);
            if (ivImg != null && !(isThisMessagePlaying && vvPlayer != null && vvPlayer.getVisibility() == View.VISIBLE)) {
                ivImg.setAlpha(1f);
                ivImg.setVisibility(View.VISIBLE);
                loadMediaImageIntoView(itemView.getContext(), videoPath, ivImg);
            }

            final String finalShape = shape;
            View.OnClickListener toggleListener = v -> {
                if (isMultiSelectionMode) {
                    toggleMessageSelection(message);
                    return;
                }

                if (vvPlayer != null) {
                    boolean activeHere = currentlyPlayingVideoNote != null &&
                            message.getMessageId() != null &&
                            message.getMessageId().equals(currentlyPlayingVideoNote.getMessageId()) &&
                            vvPlayer.getVisibility() == View.VISIBLE;

                    if (activeHere) {
                        if (vvPlayer.isPlaying()) {
                            vvPlayer.pause();
                            abandonAudioFocusForVideoNote(itemView.getContext());
                            stopVideoProgressAnimation();
                            if (pbFrame != null) {
                                pbFrame.setBorderWaveActive(false);
                                pbFrame.setScrubbingEnabled(true);
                            }
                            if (ivPlayIcon != null) {
                                ivPlayIcon.animate().cancel();
                                ivPlayIcon.setAlpha(0f);
                                ivPlayIcon.setVisibility(View.VISIBLE);
                                ivPlayIcon.animate().alpha(0.92f).setDuration(140).start();
                            }
                            if (videoNotePlaybackListener != null) {
                                videoNotePlaybackListener.onVideoNotePlayStateChanged(message, false);
                            }
                        } else {
                            requestAudioFocusForVideoNote(itemView.getContext());
                            if (pbFrame != null) {
                                pbFrame.setScrubbingEnabled(false);
                                pbFrame.setBorderWaveActive(true);
                            }
                            vvPlayer.start();
                            if (ivPlayIcon != null) {
                                ivPlayIcon.animate().cancel();
                                ivPlayIcon.setVisibility(View.GONE);
                            }
                            startVideoProgressAnimation(vvPlayer, pbFrame);
                            if (videoNotePlaybackListener != null) {
                                videoNotePlaybackListener.onVideoNotePlayStateChanged(message, true);
                            }
                        }
                    } else {
                        if (currentlyPlayingPosition >= 0 && currentlyPlayingPosition != position) {
                            stopPreviousVideoNoteHolder(currentlyPlayingPosition, false);
                        }
                        vvPlayer.animate().cancel();
                        vvPlayer.setAlpha(1f);
                        vvPlayer.setVisibility(View.VISIBLE);
                        if (ivImg != null) {
                            ivImg.animate().cancel();
                            ivImg.setAlpha(1f);
                            ivImg.setVisibility(View.VISIBLE);
                        }
                        if (ivPlayIcon != null) {
                            ivPlayIcon.animate().cancel();
                            ivPlayIcon.setVisibility(View.GONE);
                        }
                        if (pbFrame != null) {
                            pbFrame.setBorderWaveActive(true);
                            pbFrame.setProgress(0);
                        }

                        currentlyPlayingVideoNote = message;
                        currentlyPlayingPosition = position;
                        animateExpandVideoNoteContainer(vnContainer, isOutgoing, position);
                        wireVideoNoteScrubbing(itemView, message, vvPlayer, pbFrame, ivPlayIcon, false);

                        vvPlayer.setVideoPath(videoPath);
                        vvPlayer.setOnFirstFrameRenderedListener(() -> {
                            if (ivImg != null) {
                                ivImg.animate().cancel();
                                ivImg.animate().alpha(0f).setDuration(140).withEndAction(() -> {
                                    if (currentlyPlayingPosition == position) {
                                        ivImg.setVisibility(View.GONE);
                                    }
                                    ivImg.setAlpha(1f);
                                }).start();
                            }
                        });
                        vvPlayer.setOnPreparedListener(mp -> {
                            mp.setLooping(false);
                            float savedSpeed = itemView.getContext()
                                    .getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                                    .getFloat("video_note_playback_speed", 1.0f);
                            if (Math.abs(savedSpeed - 1.0f) > 0.05f) {
                                vvPlayer.setSpeed(savedSpeed);
                            }
                            boolean isResuming = pendingResumeVideoNoteId != null
                                    && message.getMessageId() != null
                                    && pendingResumeVideoNoteId.equals(message.getMessageId());
                            int resumePosMs = pendingResumeVideoNotePosMs;
                            boolean resumeAutoPlay = pendingResumeVideoNoteAutoPlay;
                            if (isResuming) {
                                pendingResumeVideoNoteId = null;
                            }
                            if (isResuming && resumePosMs > 0) {
                                vvPlayer.seekTo(resumePosMs, true);
                            }

                            currentlyPlayingVideoNote = message;
                            currentlyPlayingPosition = position;

                            if (!isResuming || resumeAutoPlay) {
                                requestAudioFocusForVideoNote(itemView.getContext());
                                if (pbFrame != null) {
                                    pbFrame.setScrubbingEnabled(false);
                                    pbFrame.setBorderWaveActive(true);
                                }
                                mp.start();
                                if (ivImg != null) {
                                    ivImg.postDelayed(() -> {
                                        if (vvPlayer.isPlaying() && currentlyPlayingPosition == position) {
                                            ivImg.setVisibility(View.GONE);
                                            ivImg.setAlpha(1f);
                                        }
                                    }, 120);
                                }
                                startVideoProgressAnimation(vvPlayer, pbFrame);
                                if (videoNotePlaybackListener != null) {
                                    videoNotePlaybackListener.onVideoNoteStarted(message, mp, finalShape, position);
                                }
                            } else {
                                if (ivImg != null) ivImg.setVisibility(View.GONE);
                                if (ivPlayIcon != null) {
                                    ivPlayIcon.setVisibility(View.VISIBLE);
                                    ivPlayIcon.setAlpha(0.92f);
                                }
                                if (pbFrame != null) {
                                    pbFrame.setBorderWaveActive(false);
                                    pbFrame.setScrubbingEnabled(true);
                                    int dur = mp.getDuration();
                                    if (dur > 0) {
                                        pbFrame.setMax(1000);
                                        pbFrame.setProgress((int) (((long) resumePosMs * 1000L) / dur));
                                    }
                                }
                                if (videoNotePlaybackListener != null) {
                                    videoNotePlaybackListener.onVideoNoteStarted(message, mp, finalShape, position);
                                    videoNotePlaybackListener.onVideoNotePlayStateChanged(message, false);
                                    videoNotePlaybackListener.onVideoNotePositionChanged(message, resumePosMs, mp.getDuration());
                                }
                            }
                        });
                        vvPlayer.setOnCompletionListener(mp -> {
                            abandonAudioFocusForVideoNote(itemView.getContext());
                            stopVideoProgressAnimation();
                            if (ivImg != null) {
                                ivImg.animate().cancel();
                                ivImg.setAlpha(1f);
                                ivImg.setVisibility(View.VISIBLE);
                            }
                            if (ivPlayIcon != null) {
                                ivPlayIcon.animate().cancel();
                                ivPlayIcon.setAlpha(0f);
                                ivPlayIcon.setVisibility(View.VISIBLE);
                                ivPlayIcon.animate().alpha(1f).setDuration(150).start();
                            }
                            if (pbFrame != null) {
                                pbFrame.setBorderWaveActive(false);
                                pbFrame.setScrubbingEnabled(false);
                                pbFrame.setOnProgressChangeListener(null);
                                pbFrame.setOnScrubStateChangeListener(null);
                                pbFrame.setProgress(0);
                            }

                            int currentPos = position;
                            currentlyPlayingVideoNote = null;
                            currentlyPlayingPosition = -1;

                            if (vvPlayer != null) {
                                vvPlayer.animate().cancel();
                                vvPlayer.animate()
                                    .alpha(0f)
                                    .setDuration(120)
                                    .withEndAction(() -> {
                                        if (currentlyPlayingPosition != position) {
                                            vvPlayer.stopPlayback();
                                            vvPlayer.setVisibility(View.GONE);
                                        }
                                        vvPlayer.setAlpha(1f);
                                    })
                                    .start();
                            }

                            int nextPos = findNextVideoNotePosition(currentPos);
                            if (nextPos != -1 && videoNotePlaybackListener != null) {
                                animateShrinkSingleVideoNote(vnContainer);
                                videoNotePlaybackListener.onPlayNextVideoNote(nextPos);
                            } else {
                                animateShrinkVideoNoteContainer(vnContainer);
                                if (videoNotePlaybackListener != null) {
                                    videoNotePlaybackListener.onVideoNoteStopped(message);
                                }
                            }
                        });
                    }
                }
            };

            vnContainer.setOnClickListener(toggleListener);
            if (vvPlayer != null) {
                vvPlayer.setOnClickListener(null);
                vvPlayer.setClickable(false);
            }
            if (pbFrame != null) pbFrame.setOnClickListener(toggleListener);
            if (ivPlayIcon != null) {
                ivPlayIcon.setOnClickListener(null);
                ivPlayIcon.setClickable(false);
            }
            if (ivImg != null) {
                ivImg.setOnClickListener(null);
                ivImg.setClickable(false);
            }
        }

        View.OnLongClickListener longClickListener = v -> {
            if (isMultiSelectionMode) {
                handleMultiModeLongPress(v, message, position);
            } else {
                showMessageContextMenu(v, message, position, 0f, 0f);
            }
            return true;
        };

        vnContainer.setOnLongClickListener(longClickListener);
        if (pbFrame != null) pbFrame.setOnLongClickListener(longClickListener);
        itemView.setOnLongClickListener(longClickListener);

        if (layoutSelectionCircle == null) layoutSelectionCircle = itemView.findViewById(R.id.layoutSelectionCircle);
        if (ivSelectionCheck == null) ivSelectionCheck = itemView.findViewById(R.id.ivSelectionCheck);
        boolean isSelected = isSelectedInMultiMode(message);

        if (layoutSelectionCircle != null) {
            if (isMultiSelectionMode) {
                layoutSelectionCircle.setVisibility(View.VISIBLE);
                if (ivSelectionCheck != null) {
                    if (isSelected) {
                        ivSelectionCheck.setBackgroundResource(R.drawable.bg_circular_mode_active);
                        ivSelectionCheck.setImageResource(R.drawable.ic_done);
                        ivSelectionCheck.setAlpha(1.0f);
                    } else {
                        ivSelectionCheck.setBackgroundResource(R.drawable.bg_circular_mode_idle);
                        ivSelectionCheck.setImageDrawable(null);
                        ivSelectionCheck.setAlpha(0.6f);
                    }
                }
            } else {
                layoutSelectionCircle.setVisibility(View.GONE);
            }
        }

        ImageView ivVideoNoteStatusBadge = refs != null ? refs.ivVideoNoteStatusBadge : itemView.findViewById(R.id.ivVideoNoteStatusBadge);
        if (ivVideoNoteStatusBadge != null) {
            bindMessageStatusIcon(ivVideoNoteStatusBadge, message, position, isOutgoing, true);
        }

        if (ivMessageStatus == null) ivMessageStatus = itemView.findViewById(R.id.ivMessageStatus);
        if (ivMessageStatus != null) {
            bindMessageStatusIcon(ivMessageStatus, message, position, isOutgoing, false);
        }

        View layoutMessageProgress = refs != null ? refs.layoutMessageProgress : itemView.findViewById(R.id.layoutMessageProgress);
        com.messenger.prime.PrimeWaterLoadingView pbMessageProgress = refs != null ? refs.pbMessageProgress : itemView.findViewById(R.id.pbMessageProgress);
        TextView tvMessageProgressPercent = refs != null ? refs.tvMessageProgressPercent : itemView.findViewById(R.id.tvMessageProgressPercent);
        ImageButton btnCancelMessageSending = refs != null ? refs.btnCancelMessageSending : itemView.findViewById(R.id.btnCancelMessageSending);

        if (layoutMessageProgress != null) {
            if (message.getMessageStatus() == MessageStatus.SENDING && message.getSendingProgress() > 0 && message.getSendingProgress() < 100) {
                layoutMessageProgress.setVisibility(View.VISIBLE);
                if (pbMessageProgress != null) pbMessageProgress.setProgress(message.getSendingProgress());
                if (tvMessageProgressPercent != null) tvMessageProgressPercent.setText(message.getSendingProgress() + "%");
                if (btnCancelMessageSending != null) {
                    btnCancelMessageSending.setOnClickListener(v -> {
                        if (actionListener != null) {
                            actionListener.onCancelSending(message, position);
                        }
                    });
                }
            } else {
                layoutMessageProgress.setVisibility(View.GONE);
            }
        }
    }

    private void bindMessageStatusIcon(ImageView ivStatus, ChatMessage message, int position, boolean isOutgoing, boolean isOverlayBadge) {
        if (ivStatus == null || message == null) return;
        if (isNotesChat()) {
            ivStatus.setVisibility(View.GONE);
            ivStatus.setOnClickListener(null);
            return;
        }
        ensureAppearanceCache(ivStatus.getContext());
        ivStatus.clearColorFilter();

        MessageStatus status = message.getMessageStatus();
        if (status == null) {
            ivStatus.setVisibility(View.GONE);
            ivStatus.setOnClickListener(null);
            return;
        }

        int baseTint = isOverlayBadge
                ? Color.WHITE
                : (isOutgoing ? cachedOnAccentSecondary : cachedIncomingTextSecondary);

        if (status == MessageStatus.SENDING) {
            ivStatus.setVisibility(View.VISIBLE);
            ivStatus.setImageResource(R.drawable.ic_clock);
            ivStatus.setImageTintList(ColorStateList.valueOf(baseTint));
            ivStatus.setOnClickListener(null);
        } else if (status == MessageStatus.READ) {
            ivStatus.setVisibility(View.VISIBLE);
            ivStatus.setImageResource(R.drawable.ic_done_all);
            int readGreen = Color.parseColor("#00E676");
            int readTint;
            if (isOverlayBadge || !isOutgoing) {
                readTint = readGreen;
            } else {
                int outgoingRefColor = (cachedOutgoingPalette != null)
                        ? cachedOutgoingPalette.getBackgroundStart()
                        : cachedAccentColor;
                int dr = Math.abs(Color.red(outgoingRefColor) - Color.red(readGreen));
                int dg = Math.abs(Color.green(outgoingRefColor) - Color.green(readGreen));
                int db = Math.abs(Color.blue(outgoingRefColor) - Color.blue(readGreen));
                readTint = (dr + dg + db < 150) ? cachedOnAccentColor : readGreen;
            }
            ivStatus.setImageTintList(ColorStateList.valueOf(readTint));
            ivStatus.setOnClickListener(null);
        } else if (status == MessageStatus.SENT) {
            ivStatus.setVisibility(View.VISIBLE);
            ivStatus.setImageResource(R.drawable.ic_done);
            ivStatus.setImageTintList(ColorStateList.valueOf(baseTint));
            ivStatus.setOnClickListener(null);
        } else if (status == MessageStatus.ERROR) {
            ivStatus.setVisibility(View.VISIBLE);
            ivStatus.setImageResource(R.drawable.ic_error);
            ivStatus.setImageTintList(ColorStateList.valueOf(Color.parseColor("#EF4444")));
            ivStatus.setOnClickListener(v -> {
                if (actionListener != null) {
                    actionListener.onRetryMessage(message, position);
                }
            });
        } else {
            ivStatus.setVisibility(View.GONE);
            ivStatus.setOnClickListener(null);
        }
    }

    private void bindTextWithHashtags(TextView tvMessageText, String cleanText, boolean isOutgoing) {
        if (tvMessageText == null) return;
        tvMessageText.setText(cleanText);
        if (!isNotesChat() || cleanText == null || cleanText.indexOf('#') == -1) {
            return;
        }
        CharSequence currentText = tvMessageText.getText();
        List<NotesHelper.HashtagSpanRange> tags = NotesHelper.findHashtagRanges(currentText);
        if (tags.isEmpty()) return;

        SpannableStringBuilder ssb = new SpannableStringBuilder(currentText);
        URLSpan[] existingUrls = ssb.getSpans(0, ssb.length(), URLSpan.class);
        int tagColor = isOutgoing ? cachedOnAccentColor : cachedAccentColor;
        int tagBg = ColorUtils.setAlphaComponent(tagColor, isOutgoing ? 38 : 28);

        boolean addedAny = false;
        for (NotesHelper.HashtagSpanRange range : tags) {
            boolean overlapsUrl = false;
            for (URLSpan urlSpan : existingUrls) {
                int uStart = ssb.getSpanStart(urlSpan);
                int uEnd = ssb.getSpanEnd(urlSpan);
                if (range.getStart() < uEnd && range.getEnd() > uStart) {
                    overlapsUrl = true;
                    break;
                }
            }
            if (overlapsUrl) continue;
            final String clickedTag = range.getTag();
            ssb.setSpan(new ClickableSpan() {
                @Override
                public void onClick(@NonNull View widget) {
                    lastHashtagClickMs = SystemClock.uptimeMillis();
                    widget.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    if (actionListener != null) {
                        actionListener.onHashtagClicked(clickedTag);
                    }
                }

                @Override
                public void updateDrawState(@NonNull TextPaint ds) {
                    ds.setColor(tagColor);
                    ds.setUnderlineText(false);
                }
            }, range.getStart(), range.getEnd(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            ssb.setSpan(new BackgroundColorSpan(tagBg), range.getStart(), range.getEnd(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            ssb.setSpan(new StyleSpan(Typeface.BOLD), range.getStart(), range.getEnd(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            addedAny = true;
        }
        if (addedAny) {
            tvMessageText.setText(ssb, TextView.BufferType.SPANNABLE);
        }
    }

    private void bindChecklistView(
            LinearLayout container,
            ChatMessage message,
            NotesHelper.ParsedChecklist checklist,
            int position,
            boolean isOutgoing,
            View itemView,
            float[] lastTouchRaw
    ) {
        bindChecklistView(container, message, checklist, position, isOutgoing, itemView, lastTouchRaw, -1);
    }

    private void bindChecklistView(
            LinearLayout container,
            ChatMessage message,
            NotesHelper.ParsedChecklist checklist,
            int position,
            boolean isOutgoing,
            View itemView,
            float[] lastTouchRaw,
            int attachmentMaxWidthPx
    ) {
        if (container == null || checklist == null) return;
        Context ctx = container.getContext();
        ensureAppearanceCache(ctx);
        container.removeAllViews();
        container.setVisibility(View.VISIBLE);

        int maxWidthPx = attachmentMaxWidthPx > 0
                ? attachmentMaxWidthPx
                : (int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.72f);
        int padH = (int) (6 * cachedDensity);
        int padV = (int) (4 * cachedDensity);
        container.setPadding(padH, padV, padH, padV);

        NotesHelper.ChecklistStyle style = checklist.getStyle();
        String marker = style != null ? style.getMarker() : NotesHelper.ChecklistStyle.MARKER_CHECKBOX;
        boolean showProgress = style == null || style.getShowProgress();
        boolean strikeDone = style == null || style.getStrikeDone();

        Integer customAccent = null;
        if (style != null && style.getColorHex() != null && !style.getColorHex().isEmpty()) {
            try {
                customAccent = Color.parseColor(style.getColorHex());
            } catch (Throwable ignored) {}
        }

        int primaryTextColor = isOutgoing ? cachedOnAccentColor : cachedIncomingTextPrimary;
        int secondaryTextColor = isOutgoing ? cachedOnAccentSecondary : cachedIncomingTextSecondary;
        int outgoingAccentHighlight = (cachedOutgoingPalette != null)
                ? cachedOutgoingPalette.getAccentHighlight()
                : cachedOnAccentColor;
        int effectiveAccent = customAccent != null ? customAccent : cachedAccentColor;

        int checkedFillColor;
        int checkedIconTint;
        int progressTintColor;
        int uncheckedAccentColor;
        if (isOutgoing) {
            int outgoingBgRef = (cachedOutgoingPalette != null)
                    ? cachedOutgoingPalette.getBackgroundStart()
                    : cachedAccentColor;
            boolean highContrast = customAccent != null
                    && ColorUtils.calculateContrast(customAccent, outgoingBgRef) >= 2.4;
            checkedFillColor = highContrast ? customAccent : outgoingAccentHighlight;
            checkedIconTint = highContrast
                    ? ColorAccentManager.getOnAccentColor(customAccent)
                    : (customAccent != null
                        ? customAccent
                        : (cachedOutgoingBtnIcon));
            progressTintColor = highContrast ? customAccent : outgoingAccentHighlight;
            uncheckedAccentColor = highContrast
                    ? ColorUtils.setAlphaComponent(customAccent, 210)
                    : secondaryTextColor;
        } else {
            checkedFillColor = effectiveAccent;
            checkedIconTint = ColorAccentManager.getOnAccentColor(effectiveAccent);
            progressTintColor = effectiveAccent;
            uncheckedAccentColor = customAccent != null
                    ? ColorUtils.setAlphaComponent(customAccent, 185)
                    : secondaryTextColor;
        }
        int trackBgColor = ColorUtils.setAlphaComponent(primaryTextColor, isOutgoing ? 42 : 28);

        if (checklist.getTitle() != null && !checklist.getTitle().isEmpty()) {
            TextView tvTitle = new TextView(ctx);
            tvTitle.setText(checklist.getTitle());
            tvTitle.setTextColor(primaryTextColor);
            tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(13f, cachedBubbleConfig.getTextSizeSp() - 0.5f));
            tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            tvTitle.setMaxWidth(maxWidthPx);
            LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            titleLp.bottomMargin = (int) (4 * cachedDensity);
            tvTitle.setLayoutParams(titleLp);
            container.addView(tvTitle);
        }

        int doneCount = checklist.getDoneCount();
        int totalCount = checklist.getTotalCount();

        if (showProgress) {
            LinearLayout headerRow = new LinearLayout(ctx);
            headerRow.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            headerLp.bottomMargin = (int) (6 * cachedDensity);
            headerRow.setLayoutParams(headerLp);

            TextView tvProgress = new TextView(ctx);
            tvProgress.setText("Выполнено " + doneCount + " из " + totalCount);
            tvProgress.setTextColor(secondaryTextColor);
            tvProgress.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            tvProgress.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            tvProgress.setFontFeatureSettings("tnum");
            headerRow.addView(tvProgress);

            ProgressBar pb = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
            pb.setMax(Math.max(1, totalCount));
            pb.setProgress(doneCount);
            GradientDrawable trackDrawable = new GradientDrawable();
            trackDrawable.setShape(GradientDrawable.RECTANGLE);
            trackDrawable.setCornerRadius(3f * cachedDensity);
            trackDrawable.setColor(trackBgColor);
            GradientDrawable fillDrawable = new GradientDrawable();
            fillDrawable.setShape(GradientDrawable.RECTANGLE);
            fillDrawable.setCornerRadius(3f * cachedDensity);
            fillDrawable.setColor(progressTintColor);
            android.graphics.drawable.ClipDrawable clipDrawable = new android.graphics.drawable.ClipDrawable(
                    fillDrawable, Gravity.START, android.graphics.drawable.ClipDrawable.HORIZONTAL
            );
            android.graphics.drawable.LayerDrawable layerDrawable = new android.graphics.drawable.LayerDrawable(
                    new android.graphics.drawable.Drawable[]{trackDrawable, clipDrawable}
            );
            layerDrawable.setId(0, android.R.id.background);
            layerDrawable.setId(1, android.R.id.progress);
            pb.setProgressDrawable(layerDrawable);
            LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                    Math.max((int) (180 * cachedDensity), ViewGroup.LayoutParams.MATCH_PARENT),
                    (int) (4 * cachedDensity)
            );
            pbLp.topMargin = (int) (4 * cachedDensity);
            pb.setLayoutParams(pbLp);
            headerRow.addView(pb);
            container.addView(headerRow);
        }

        TypedValue outValue = new TypedValue();
        ctx.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);

        List<NotesHelper.ChecklistLine> items = checklist.getItems();
        for (int idx = 0; idx < items.size(); idx++) {
            NotesHelper.ChecklistLine line = items.get(idx);
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight((int) (40 * cachedDensity));
            row.setPadding((int) (2 * cachedDensity), (int) (6 * cachedDensity), (int) (4 * cachedDensity), (int) (6 * cachedDensity));
            row.setClickable(true);
            row.setFocusable(true);
            if (outValue.resourceId != 0) {
                row.setBackgroundResource(outValue.resourceId);
            }

            FrameLayout box = new FrameLayout(ctx);
            int boxSize = NotesHelper.ChecklistStyle.MARKER_NUMBERED.equals(marker)
                    ? (int) (22 * cachedDensity)
                    : (int) (20 * cachedDensity);
            LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(boxSize, boxSize);
            boxLp.setMarginEnd((int) (10 * cachedDensity));
            box.setLayoutParams(boxLp);

            int strokePx = (int) Math.max(1.5f * cachedDensity, 2f);
            if (NotesHelper.ChecklistStyle.MARKER_NUMBERED.equals(marker)) {
                GradientDrawable numBg = new GradientDrawable();
                numBg.setShape(GradientDrawable.OVAL);
                if (line.getChecked()) {
                    numBg.setColor(checkedFillColor);
                } else {
                    numBg.setColor(ColorUtils.setAlphaComponent(uncheckedAccentColor, isOutgoing ? 38 : 28));
                    numBg.setStroke(Math.max(1, (int) cachedDensity), ColorUtils.setAlphaComponent(uncheckedAccentColor, 120));
                }
                box.setBackground(numBg);

                if (line.getChecked()) {
                    ImageView check = new ImageView(ctx);
                    int iconPad = (int) (4 * cachedDensity);
                    check.setPadding(iconPad, iconPad, iconPad, iconPad);
                    check.setImageResource(R.drawable.ic_done);
                    check.setImageTintList(ColorStateList.valueOf(checkedIconTint));
                    box.addView(check, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                    ));
                } else {
                    TextView tvNum = new TextView(ctx);
                    tvNum.setText(String.valueOf(idx + 1));
                    tvNum.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                    tvNum.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                    tvNum.setFontFeatureSettings("tnum");
                    tvNum.setGravity(Gravity.CENTER);
                    tvNum.setTextColor(isOutgoing ? primaryTextColor : effectiveAccent);
                    box.addView(tvNum, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                    ));
                }
            } else if (NotesHelper.ChecklistStyle.MARKER_BULLET.equals(marker)) {
                if (line.getChecked()) {
                    GradientDrawable dotFill = new GradientDrawable();
                    dotFill.setShape(GradientDrawable.OVAL);
                    dotFill.setColor(checkedFillColor);
                    box.setBackground(dotFill);
                    ImageView check = new ImageView(ctx);
                    int iconPad = (int) (3 * cachedDensity);
                    check.setPadding(iconPad, iconPad, iconPad, iconPad);
                    check.setImageResource(R.drawable.ic_done);
                    check.setImageTintList(ColorStateList.valueOf(checkedIconTint));
                    box.addView(check, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                    ));
                } else {
                    View dot = new View(ctx);
                    int dotSize = (int) (8 * cachedDensity);
                    FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dotSize, dotSize, Gravity.CENTER);
                    GradientDrawable dotBg = new GradientDrawable();
                    dotBg.setShape(GradientDrawable.OVAL);
                    dotBg.setColor(uncheckedAccentColor);
                    dot.setBackground(dotBg);
                    box.addView(dot, dotLp);
                }
            } else {
                boolean isCircle = NotesHelper.ChecklistStyle.MARKER_CIRCLE.equals(marker);
                GradientDrawable boxBg = new GradientDrawable();
                boxBg.setShape(isCircle ? GradientDrawable.OVAL : GradientDrawable.RECTANGLE);
                if (!isCircle) {
                    boxBg.setCornerRadius(6f * cachedDensity);
                }
                if (line.getChecked()) {
                    boxBg.setColor(checkedFillColor);
                } else {
                    boxBg.setColor(Color.TRANSPARENT);
                    boxBg.setStroke(strokePx, uncheckedAccentColor);
                }
                box.setBackground(boxBg);

                if (line.getChecked()) {
                    ImageView check = new ImageView(ctx);
                    int iconPad = (int) (3 * cachedDensity);
                    check.setPadding(iconPad, iconPad, iconPad, iconPad);
                    check.setImageResource(R.drawable.ic_done);
                    check.setImageTintList(ColorStateList.valueOf(checkedIconTint));
                    box.addView(check, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                    ));
                }
            }
            row.addView(box);

            TextView tvItem = new TextView(ctx);
            tvItem.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(12f, cachedBubbleConfig.getTextSizeSp() - 1f));
            tvItem.setMaxWidth(maxWidthPx - (int) (36 * cachedDensity));
            if (line.getChecked()) {
                tvItem.setTextColor(secondaryTextColor);
                if (strikeDone) {
                    tvItem.setPaintFlags(tvItem.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                } else {
                    tvItem.setPaintFlags(tvItem.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
                }
            } else {
                tvItem.setTextColor(primaryTextColor);
                tvItem.setPaintFlags(tvItem.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            }
            bindTextWithHashtags(tvItem, line.getText(), isOutgoing);
            row.addView(tvItem);

            row.setOnClickListener(v -> {
                if (isMultiSelectionMode) {
                    toggleMessageSelection(message);
                    return;
                }
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                String updated = NotesHelper.toggleChecklistItem(message.getText(), line.getRawLineIndex());
                if (updated != null && !updated.equals(message.getText())) {
                    message.setText(updated);
                    message.setEdited(true);
                    int adapterPos = position;
                    if (actionListener != null) {
                        actionListener.onChecklistItemToggled(message, updated, adapterPos);
                    } else if (targetUsername != null && !targetUsername.isEmpty()) {
                        ChatHistoryManager.updateMessageText(ctx, targetUsername, message.getMessageId(), updated);
                    }
                    NotesHelper.ParsedChecklist nextParsed = NotesHelper.parseChecklist(updated);
                    if (nextParsed != null) {
                        bindChecklistView(container, message, nextParsed, adapterPos, isOutgoing, itemView, lastTouchRaw, attachmentMaxWidthPx);
                    }
                }
            });
            row.setOnLongClickListener(v -> {
                if (!isMultiSelectionMode) {
                    showMessageContextMenu(v, message, position, lastTouchRaw[0], lastTouchRaw[1]);
                } else {
                    handleMultiModeLongPress(v, message, position);
                }
                return true;
            });

            container.addView(row);
        }
    }

    private void applyShapeToMediaViews(View container, ImageView img, View vv, String shape) {
        if (container == null) return;
        ensureAppearanceCache(container.getContext());
        int sizePx = (int) (cachedVideoNoteSizeDp * cachedDensity);

        updateLayoutParamsIfChanged(container, sizePx, sizePx, -1);

        boolean isM3E = com.messenger.prime.VideoNoteShapeHelper.isM3EShape(shape);
        if (container instanceof com.google.android.material.card.MaterialCardView) {
            com.google.android.material.card.MaterialCardView card = (com.google.android.material.card.MaterialCardView) container;
            if (!isM3E) {
                int radiusPercent = com.messenger.prime.VideoNoteShapeHelper.getCornerRadiusPercent(shape, 50);
                float cornerRadiusPx = (radiusPercent >= 50) ? (sizePx / 2f) : (sizePx * (radiusPercent / 100f));
                card.setRadius(cornerRadiusPx);
            } else {
                card.setRadius(0f);
            }
        }
        com.messenger.prime.VideoNoteShapeHelper.applyShapeToView(container, shape, 50);

        if (img != null) {
            com.messenger.prime.VideoNoteShapeHelper.applyShapeToView(img, shape, 50);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        }
        if (vv != null) {
            com.messenger.prime.VideoNoteShapeHelper.applyShapeToView(vv, shape, 50);
        }
    }

    private static final android.util.LruCache<String, int[]> mediaSizeCache = new android.util.LruCache<>(1000);
    private static final java.util.concurrent.ConcurrentHashMap<String, java.util.Set<String>> pendingDimensionWaiters =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Set<String> pendingResizeMessageIds =
            java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Runnable flushMediaResizeRunnable = this::flushPendingMediaResizes;
    private static final Handler mainDimensionHandler = new Handler(Looper.getMainLooper());

    private void flushPendingMediaResizes() {
        if (pendingResizeMessageIds.isEmpty()) return;
        List<String> snapshot = new ArrayList<>(pendingResizeMessageIds);
        pendingResizeMessageIds.clear();
        for (String id : snapshot) {
            int pos = findPositionByMessageId(id);
            if (pos >= 0 && pos < getItemCount()) {
                notifyItemChanged(pos, "MEDIA_RESIZE");
            }
        }
    }
    private static volatile boolean mediaDimsPrefsLoaded = false;
    private static volatile boolean mediaDimsPrefsLoadComplete = false;
    private static final java.util.Set<String> negativeMediaSizeKeys = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final String PREFS_MEDIA_DIMS = "PrimeMediaDimsCache";

    private static void preloadMediaDimsCacheAsync(Context context) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        if (mediaDimsPrefsLoaded) return;
        mediaDimsPrefsLoaded = true;
        ioExecutor.execute(() -> {
            try {
                SharedPreferences sp = appCtx.getSharedPreferences(PREFS_MEDIA_DIMS, Context.MODE_PRIVATE);
                Map<String, ?> all = sp.getAll();
                for (Map.Entry<String, ?> e : all.entrySet()) {
                    if (e.getValue() instanceof String && mediaSizeCache.get(e.getKey()) == null) {
                        String[] parts = ((String) e.getValue()).split("x");
                        if (parts.length == 2) {
                            int w = Integer.parseInt(parts[0]);
                            int h = Integer.parseInt(parts[1]);
                            if (w > 0 && h > 0) {
                                mediaSizeCache.put(e.getKey(), new int[]{w, h});
                                negativeMediaSizeKeys.remove(e.getKey());
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            } finally {
                mediaDimsPrefsLoadComplete = true;
            }
        });
    }

    private static void persistMediaDimensions(Context context, String path, int w, int h) {
        if (path == null || path.isEmpty() || w <= 0 || h <= 0) return;
        negativeMediaSizeKeys.remove(path);
        final Context ctx = context != null ? context.getApplicationContext() : PrimeApplication.getAppContext();
        if (ctx == null) return;
        ioExecutor.execute(() -> {
            try {
                ctx.getSharedPreferences(PREFS_MEDIA_DIMS, Context.MODE_PRIVATE)
                        .edit()
                        .putString(path, w + "x" + h)
                        .apply();
            } catch (Exception ignored) {}
        });
    }

    public static void cacheVideoDimensions(String path, int width, int height) {
        if (path != null && width > 0 && height > 0) {
            negativeMediaSizeKeys.remove(path);
            mediaSizeCache.put(path, new int[]{width, height});
            persistMediaDimensions(PrimeApplication.getAppContext(), path, width, height);
        }
    }

    public static int[] getCachedMediaDimensionsOrNull(Context context, String pathOrUri) {
        if (pathOrUri == null || pathOrUri.isEmpty()) return null;
        int[] cached = mediaSizeCache.get(pathOrUri);
        if (cached != null && cached.length >= 2 && cached[0] > 0 && cached[1] > 0) {
            return cached;
        }
        if (mediaDimsPrefsLoadComplete || negativeMediaSizeKeys.contains(pathOrUri)) {
            return null;
        }
        Context appCtx = context != null ? context.getApplicationContext() : PrimeApplication.getAppContext();
        if (appCtx != null) {
            try {
                SharedPreferences sp = appCtx.getSharedPreferences(PREFS_MEDIA_DIMS, Context.MODE_PRIVATE);
                String saved = sp.getString(pathOrUri, null);
                if (saved != null) {
                    String[] parts = saved.split("x");
                    if (parts.length == 2) {
                        int sw = Integer.parseInt(parts[0]);
                        int sh = Integer.parseInt(parts[1]);
                        if (sw > 0 && sh > 0) {
                            int[] dims = new int[]{sw, sh};
                            mediaSizeCache.put(pathOrUri, dims);
                            return dims;
                        }
                    }
                }
                negativeMediaSizeKeys.add(pathOrUri);
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static final java.util.concurrent.ExecutorService ioExecutor =
            java.util.concurrent.Executors.newFixedThreadPool(4);

    private static String resolveLocalMediaFilePath(Context context, String pathOrUri) {
        if (pathOrUri == null || pathOrUri.isEmpty()) return null;
        if (pathOrUri.startsWith("file://")) {
            String p = Uri.parse(pathOrUri).getPath();
            if (p != null && new File(p).exists()) return p;
        }
        if (!pathOrUri.contains("://")) {
            File f = new File(pathOrUri);
            if (f.exists()) return f.getAbsolutePath();
            if (context != null) {
                File fInternal = new File(context.getFilesDir(), pathOrUri);
                if (fInternal.exists()) return fInternal.getAbsolutePath();
            }
        }
        return null;
    }

    private static int[] measureMediaDimensionsBlocking(Context context, String pathOrUri, boolean isVideo) {
        if (context == null || pathOrUri == null || pathOrUri.isEmpty()) return null;
        final Context appCtx = context.getApplicationContext();
        try {
            SharedPreferences sp = appCtx.getSharedPreferences(PREFS_MEDIA_DIMS, Context.MODE_PRIVATE);
            String saved = sp.getString(pathOrUri, null);
            if (saved != null) {
                String[] parts = saved.split("x");
                if (parts.length == 2) {
                    int sw = Integer.parseInt(parts[0]);
                    int sh = Integer.parseInt(parts[1]);
                    if (sw > 0 && sh > 0) {
                        return new int[]{sw, sh};
                    }
                }
            }
        } catch (Exception ignored) {}

        String localPath = resolveLocalMediaFilePath(appCtx, pathOrUri);
        if (isVideo) {
            MediaMetadataRetriever retriever = null;
            try {
                retriever = new MediaMetadataRetriever();
                if (localPath != null) {
                    retriever.setDataSource(localPath);
                } else if (pathOrUri.startsWith("content://") || pathOrUri.startsWith("file://") || pathOrUri.startsWith("http://") || pathOrUri.startsWith("https://")) {
                    retriever.setDataSource(appCtx, Uri.parse(pathOrUri));
                } else {
                    retriever.setDataSource(pathOrUri);
                }
                String wStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
                String hStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
                String rStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
                if (wStr != null && hStr != null) {
                    int w = Integer.parseInt(wStr);
                    int h = Integer.parseInt(hStr);
                    int rot = rStr != null ? Integer.parseInt(rStr) : 0;
                    int[] dims = (rot == 90 || rot == 270) ? new int[]{h, w} : new int[]{w, h};
                    if (dims[0] > 0 && dims[1] > 0) {
                        return dims;
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (retriever != null) {
                    try { retriever.release(); } catch (Exception ignored) {}
                }
            }
        } else {
            try {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inJustDecodeBounds = true;
                int orientation = androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL;
                if (pathOrUri.startsWith("content://")) {
                    Uri uri = Uri.parse(pathOrUri);
                    try (InputStream is = appCtx.getContentResolver().openInputStream(uri)) {
                        if (is != null) BitmapFactory.decodeStream(is, null, options);
                    }
                    try (InputStream isExif = appCtx.getContentResolver().openInputStream(uri)) {
                        if (isExif != null) {
                            androidx.exifinterface.media.ExifInterface exif = new androidx.exifinterface.media.ExifInterface(isExif);
                            orientation = exif.getAttributeInt(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL);
                        }
                    } catch (Exception ignored) {}
                } else if (localPath != null) {
                    BitmapFactory.decodeFile(localPath, options);
                    try {
                        androidx.exifinterface.media.ExifInterface exif = new androidx.exifinterface.media.ExifInterface(localPath);
                        orientation = exif.getAttributeInt(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL);
                    } catch (Exception ignored) {}
                }
                if (options.outWidth > 0 && options.outHeight > 0) {
                    int w = options.outWidth;
                    int h = options.outHeight;
                    if (orientation == androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 || orientation == androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270) {
                        int tmp = w;
                        w = h;
                        h = tmp;
                    }
                    return new int[]{w, h};
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    public static int[] getMediaDimensions(Context context, String pathOrUri, boolean isVideo) {
        if (pathOrUri == null || pathOrUri.isEmpty()) return new int[]{1, 1};
        int[] cached = getCachedMediaDimensionsOrNull(context, pathOrUri);
        if (cached != null && cached[0] > 0 && cached[1] > 0) return cached;
        if (negativeMediaSizeKeys.contains(pathOrUri)) {
            return isVideo ? new int[]{16, 9} : new int[]{1, 1};
        }

        final Context appCtx = context != null ? context.getApplicationContext() : PrimeApplication.getAppContext();
        if (appCtx != null && !pendingDimensionWaiters.containsKey(pathOrUri)) {
            ioExecutor.execute(() -> {
                if (mediaSizeCache.get(pathOrUri) != null || negativeMediaSizeKeys.contains(pathOrUri)) return;
                int[] measured = measureMediaDimensionsBlocking(appCtx, pathOrUri, isVideo);
                if (measured != null && measured[0] > 0 && measured[1] > 0) {
                    negativeMediaSizeKeys.remove(pathOrUri);
                    mediaSizeCache.put(pathOrUri, measured);
                    persistMediaDimensions(appCtx, pathOrUri, measured[0], measured[1]);
                } else {
                    negativeMediaSizeKeys.add(pathOrUri);
                }
            });
        }
        return isVideo ? new int[]{16, 9} : new int[]{1, 1};
    }

    private void resolveMediaDimensionsAndRefresh(Context context, String pathOrUri, boolean isVideo, String messageId) {
        if (context == null || pathOrUri == null || pathOrUri.isEmpty() || messageId == null || messageId.isEmpty()) return;
        if (getCachedMediaDimensionsOrNull(context, pathOrUri) != null) return;
        if (negativeMediaSizeKeys.contains(pathOrUri)) return;

        final Context appCtx = context.getApplicationContext();
        java.util.Set<String> waiters = pendingDimensionWaiters.get(pathOrUri);
        boolean shouldSchedule = false;
        if (waiters == null) {
            java.util.Set<String> created = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
            java.util.Set<String> prev = pendingDimensionWaiters.putIfAbsent(pathOrUri, created);
            if (prev == null) {
                waiters = created;
                shouldSchedule = true;
            } else {
                waiters = prev;
            }
        }
        waiters.add(messageId);
        if (!shouldSchedule) return;

        ioExecutor.execute(() -> {
            try {
                int[] measured = mediaSizeCache.get(pathOrUri);
                if (measured == null && !negativeMediaSizeKeys.contains(pathOrUri)) {
                    measured = measureMediaDimensionsBlocking(appCtx, pathOrUri, isVideo);
                    if (measured != null && measured[0] > 0 && measured[1] > 0) {
                        negativeMediaSizeKeys.remove(pathOrUri);
                        mediaSizeCache.put(pathOrUri, measured);
                        persistMediaDimensions(appCtx, pathOrUri, measured[0], measured[1]);
                    } else {
                        // Record negative result so failed/missing/remote paths never re-probe and jitter in a loop
                        negativeMediaSizeKeys.add(pathOrUri);
                    }
                }
                java.util.Set<String> ids = pendingDimensionWaiters.remove(pathOrUri);
                if (measured != null && ids != null && !ids.isEmpty()) {
                    synchronized (ids) {
                        pendingResizeMessageIds.addAll(ids);
                    }
                    // Coalesce multi-media album measurements into a single resize pass instead of jumping per tile
                    mainDimensionHandler.removeCallbacks(flushMediaResizeRunnable);
                    mainDimensionHandler.postDelayed(flushMediaResizeRunnable, 64L);
                }
            } catch (Exception ignored) {
                negativeMediaSizeKeys.add(pathOrUri);
                pendingDimensionWaiters.remove(pathOrUri);
            }
        });
    }

    public static boolean hasDisplayableMessageText(ChatMessage message) {
        return ChatMessage.hasDisplayableText(message);
    }

    private static boolean isMediaCaptionText(ChatMessage message) {
        return message != null && message.hasAttachment() && hasDisplayableMessageText(message);
    }

    private void applyMediaBubblePadding(View layoutMediaContainer, ChatMessage message) {
        if (layoutMediaContainer == null) return;
        View bubble = null;
        View walk = layoutMediaContainer;
        while (walk != null && walk.getParent() instanceof View) {
            walk = (View) walk.getParent();
            if (walk.getId() == R.id.layoutIncomingBubble || walk.getId() == R.id.layoutOutgoingBubble) {
                bubble = walk;
                break;
            }
        }
        if (bubble != null) {
            if (message != null && (message.isSticker() || isFramelessMediaOnly(message))) {
                bubble.setTag(R.id.tag_bubble_style_key, null);
                bubble.setPadding(0, 0, 0, 0);
                bubble.setBackgroundColor(Color.TRANSPARENT);
                bubble.setElevation(0f);
                return;
            }

            ensureAppearanceCache(layoutMediaContainer.getContext());
            int framePad = (int) (3 * cachedDensity);
            int padBottom = isMediaCaptionText(message) ? (int) (8 * cachedDensity) : (int) (6 * cachedDensity);
            if (bubble.getPaddingLeft() != framePad
                    || bubble.getPaddingTop() != framePad
                    || bubble.getPaddingRight() != framePad
                    || bubble.getPaddingBottom() != padBottom) {
                bubble.setPadding(framePad, framePad, framePad, padBottom);
            }
        }
    }

    private void bindSingleMediaItem(ChatMessage.MediaItem item, View container, ChatMessage message, ImageView ivImage, com.messenger.prime.TextureVideoView vvPreview, ImageView ivPlay, TextView tvDur, int position) {
        if (container == null) return;
        Context ctx = container.getContext();
        ensureAppearanceCache(ctx);

        container.setAlpha(1f);
        ImageView img = ivImage != null ? ivImage : container.findViewById(R.id.ivMessageImage);
        com.messenger.prime.TextureVideoView vv = vvPreview != null ? vvPreview : container.findViewById(R.id.videoMessagePreview);

        float density = cachedDensity;
        boolean isSticker = message != null && message.isSticker();
        boolean hasCaption = isMediaCaptionText(message);

        // Dynamic aspect ratio calculation so bubble adapts stably without duplicate probes or jitter
        int[] dims;
        if ((item.path == null || item.path.isEmpty()) && message != null && message.getImageBitmap() != null) {
            Bitmap bmp = message.getImageBitmap();
            dims = new int[]{Math.max(1, bmp.getWidth()), Math.max(1, bmp.getHeight())};
        } else {
            int[] cached = getCachedMediaDimensionsOrNull(ctx, item.path);
            if (cached != null && cached[0] > 0 && cached[1] > 0) {
                dims = cached;
            } else {
                dims = item.isVideo ? new int[]{16, 9} : new int[]{1, 1};
                if (item.path != null && !item.path.isEmpty() && message != null && !negativeMediaSizeKeys.contains(item.path)) {
                    resolveMediaDimensionsAndRefresh(ctx, item.path, item.isVideo, message.getMessageId());
                }
            }
        }
        int mw = dims[0];
        int mh = dims[1];
        float aspect = (mw > 0 && mh > 0) ? ((float) mw / (float) mh) : (16f / 9f);
        int targetWidthDp;
        int targetHeightDp;

        if (isSticker) {
            int prefSize = com.messenger.prime.emoji.EmojiStickerSettings.getStickerSizeDp(ctx);
            targetWidthDp = prefSize;
            targetHeightDp = prefSize;
            if (aspect > 0) {
                if (aspect >= 1.0f) {
                    targetHeightDp = Math.max(60, Math.round(targetWidthDp / aspect));
                } else {
                    targetWidthDp = Math.max(60, Math.round(targetHeightDp * aspect));
                }
            }
        } else if (aspect >= 1.2f) {
            targetWidthDp = 270;
            targetHeightDp = Math.round(targetWidthDp / aspect);
            if (targetHeightDp < 140) targetHeightDp = 140;
            if (targetHeightDp > 210) targetHeightDp = 210;
        } else if (aspect <= 0.85f) {
            targetHeightDp = 280;
            targetWidthDp = Math.round(targetHeightDp * aspect);
            int minWidthDp = hasCaption ? 200 : 160;
            if (targetWidthDp < minWidthDp) {
                targetWidthDp = minWidthDp;
                targetHeightDp = Math.max(140, Math.min(280, Math.round(targetWidthDp / aspect)));
            }
            if (targetWidthDp > 215) targetWidthDp = 215;
        } else {
            targetWidthDp = 230;
            targetHeightDp = Math.round(targetWidthDp / aspect);
            if (targetHeightDp < 180) targetHeightDp = 180;
            if (targetHeightDp > 240) targetHeightDp = 240;
        }

        int targetW = (int) (targetWidthDp * density);
        int targetH = (int) (targetHeightDp * density);
        int gravity = message != null ? (message.isOutgoing() ? Gravity.END : Gravity.START) : -1;

        View layoutMediaContainer = container.getParent() instanceof View ? (View) container.getParent() : null;
        if (layoutMediaContainer != null && layoutMediaContainer.getId() == R.id.layoutMediaContainer) {
            updateLayoutParamsIfChanged(layoutMediaContainer, targetW, targetH, gravity);
            updateBottomMarginIfChanged(layoutMediaContainer, hasCaption ? (int) (4 * density) : 0);
        }

        updateLayoutParamsIfChanged(container, targetW, targetH, gravity);
        updateLayoutParamsIfChanged(img, targetW, targetH, -1);
        updateLayoutParamsIfChanged(vv, targetW, targetH, -1);

        applyMediaBubblePadding(container, message);

        if (isSticker) {
            clearRoundedOutline(container);
            if (img instanceof ShapeableImageView) {
                applyShapeAppearanceIfChanged((ShapeableImageView) img, 0f, 0f, 0f, 0f);
            }
        } else if (isFramelessMediaOnly(message)) {
            float[] radii = getBubbleCornerRadiiForMessage(ctx, message, position);
            if (img instanceof ShapeableImageView) {
                applyShapeAppearanceIfChanged((ShapeableImageView) img, radii[0], radii[1], radii[2], radii[3]);
            }
            applyFourCornerRoundedOutline(container, radii[0], radii[1], radii[2], radii[3]);
        } else {
            float outerR = getInnerMediaRadius(ctx, 3f * density);
            float bottomR = hasCaption ? Math.min(outerR, 10f * density) : outerR;
            if (img instanceof ShapeableImageView) {
                applyShapeAppearanceIfChanged((ShapeableImageView) img, outerR, outerR, bottomR, bottomR);
            }
            if (hasCaption) {
                clearRoundedOutline(container);
                container.setTag(R.id.tag_clip_radius_key, outerR);
            } else {
                applyRoundedOutline(container, outerR);
            }
        }

        if (message != null && (message.isVideoNote() || (message.getText() != null && message.getText().startsWith("VIDEO_NOTE:")))) {
            String shape = message.getVideoNoteShapeTag();
            applyShapeToMediaViews(container, img, vv, shape);
        }
        ImageView play = ivPlay != null ? ivPlay : container.findViewById(R.id.ivVideoPlayBadge);
        TextView dur = tvDur != null ? tvDur : container.findViewById(R.id.tvVideoDuration);

        if (isSticker) {
            boolean isVideoSticker = (item.isVideo || (item.path != null && (item.path.endsWith(".mp4") || item.path.endsWith(".webm"))));
            if (play != null) play.setVisibility(View.GONE);
            if (dur != null) dur.setVisibility(View.GONE);

            if (isVideoSticker) {
                if (img != null) img.setVisibility(View.GONE);
                if (vv != null) {
                    vv.setVisibility(View.VISIBLE);
                    vv.setVideoPath(item.path);
                    vv.setOnPreparedListener(mp -> {
                        mp.setLooping(true);
                        mp.setVolume(0f, 0f);
                        vv.start();
                    });
                }
            } else {
                if (vv != null) {
                    vv.removeCallbacks(null);
                    try { vv.stopPlayback(); } catch (Exception ignored) {}
                    vv.setVisibility(View.GONE);
                }
                if (img != null) {
                    img.setAlpha(1f);
                    img.setVisibility(View.VISIBLE);
                    img.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    loadStickerImageIntoView(container.getContext(), item.path, img);
                }
            }
        } else if (item.isVideo) {
            boolean alreadyPlayingSameVideo = !isScrolling
                    && vv != null
                    && vv.getVisibility() == View.VISIBLE
                    && vv.hasRenderedFrame()
                    && Objects.equals(item.path, vv.getTag(R.id.tag_media_path_key));
            if (img != null) {
                img.setAlpha(1f);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                if (!alreadyPlayingSameVideo) {
                    img.setVisibility(View.VISIBLE);
                }
            }
            String staticDur = normalizeSingleDurationLabel(item.durationStr);
            if (dur != null) {
                dur.setVisibility(View.VISIBLE);
                dur.setElevation(24f);
                dur.bringToFront();
                dur.setTag(staticDur);
                if (!alreadyPlayingSameVideo) {
                    dur.setText(staticDur);
                }
            }

            if (img != null && (!Objects.equals(item.path, img.getTag()) || img.getDrawable() == null)) {
                loadVideoThumbnailIntoView(container.getContext(), item.path, img, null, isScrolling);
            }
            startSingleVideoLivePreview(container, item, img, vv, play, dur, isScrolling, message);
        } else {
            if (vv != null) {
                vv.removeCallbacks(null);
                vv.setTag(R.id.tag_media_path_key, null);
                vv.setAlpha(0f);
                try { vv.stopPlayback(); } catch (Exception ignored) {}
                vv.setVisibility(View.GONE);
            }
            if (play != null) play.setVisibility(View.GONE);
            if (dur != null) dur.setVisibility(View.GONE);
            if (img != null) {
                img.setAlpha(1f);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                img.setVisibility(View.VISIBLE);
                loadMediaImageIntoView(container.getContext(), item.path, img);
            }
        }
        if (isSticker) {
            final String packId = message.getStickerPackId();
            final String packName = message.getStickerPackName();
            View.OnClickListener stickerOpener = v -> {
                if (isMultiSelectionMode) {
                    toggleMessageSelection(message);
                    return;
                }
                if (stickerPackClickListener != null) {
                    stickerPackClickListener.onStickerPackClicked(packId, packName);
                }
            };
            View.OnLongClickListener stickerLongClick = v -> {
                View parentRow = container;
                while (parentRow != null && !(parentRow.getParent() instanceof RecyclerView)) {
                    if (parentRow.getParent() instanceof View) {
                        parentRow = (View) parentRow.getParent();
                    } else {
                        break;
                    }
                }
                if (parentRow != null) {
                    parentRow.performLongClick();
                }
                return true;
            };
            if (vv != null) {
                vv.setOnTouchListener(null);
                vv.setOnClickListener(stickerOpener);
                vv.setOnLongClickListener(stickerLongClick);
            }
            if (img != null) {
                img.setOnClickListener(stickerOpener);
                img.setOnLongClickListener(stickerLongClick);
            }
            if (container != null) {
                container.setOnClickListener(stickerOpener);
                container.setOnLongClickListener(stickerLongClick);
            }
            if (layoutMediaContainer != null) {
                layoutMediaContainer.setOnClickListener(stickerOpener);
                layoutMediaContainer.setOnLongClickListener(stickerLongClick);
            }
        } else {
            if (vv != null) {
                vv.setOnTouchListener(null);
                vv.setOnClickListener(null);
                vv.setOnLongClickListener(null);
                vv.setClickable(false);
                vv.setLongClickable(false);
            }
            if (img != null) {
                img.setOnClickListener(null);
                img.setOnLongClickListener(null);
                img.setClickable(false);
                img.setLongClickable(false);
            }
            if (dur != null) {
                dur.setOnClickListener(null);
                dur.setOnLongClickListener(null);
                dur.setClickable(false);
                dur.setLongClickable(false);
            }
            if (play != null) {
                play.setOnClickListener(null);
                play.setOnLongClickListener(null);
                play.setClickable(false);
                play.setLongClickable(false);
            }
            final float[] mediaTouchRaw = new float[2];
            container.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    mediaTouchRaw[0] = event.getRawX();
                    mediaTouchRaw[1] = event.getRawY();
                }
                return false;
            });
            View.OnClickListener openHeroClick = v -> {
                if (isMultiSelectionMode) {
                    toggleMessageSelection(message);
                    return;
                }
                showFullScreenMedia(v.getContext(), container, message, messages);
            };
            container.setClickable(true);
            container.setLongClickable(true);
            container.setOnClickListener(openHeroClick);
            container.setOnLongClickListener(v -> {
                if (isMultiSelectionMode) {
                    handleMultiModeLongPress(container, message, -1);
                } else {
                    int pos = resolveCurrentAdapterPosition(container, message, -1);
                    showMessageContextMenu(container, message, pos, mediaTouchRaw[0], mediaTouchRaw[1]);
                }
                return true;
            });
        }
    }

    static String formatSingleDurationSec(long totalSec) {
        long safe = Math.max(0L, totalSec);
        long hours = safe / 3600L;
        long mins = (safe % 3600L) / 60L;
        long secs = safe % 60L;
        if (hours > 0L) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs);
        }
        return String.format(Locale.US, "%d:%02d", mins, secs);
    }

    static String normalizeSingleDurationLabel(String raw) {
        if (raw == null) return "0:00";
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return "0:00";
        int slashIdx = trimmed.indexOf('/');
        if (slashIdx > 0) {
            trimmed = trimmed.substring(0, slashIdx).trim();
        }
        String[] parts = trimmed.split(":");
        if (parts.length == 2) {
            try {
                long m = Long.parseLong(parts[0].trim());
                long s = Long.parseLong(parts[1].trim());
                return String.format(Locale.US, "%d:%02d", Math.max(0L, m), Math.max(0L, s));
            } catch (Exception ignored) {}
        } else if (parts.length == 3) {
            try {
                long h = Long.parseLong(parts[0].trim());
                long m = Long.parseLong(parts[1].trim());
                long s = Long.parseLong(parts[2].trim());
                return h > 0L
                        ? String.format(Locale.US, "%d:%02d:%02d", h, Math.max(0L, m), Math.max(0L, s))
                        : String.format(Locale.US, "%d:%02d", Math.max(0L, m), Math.max(0L, s));
            } catch (Exception ignored) {}
        }
        return trimmed;
    }

    private static String formatVideoTimeMs(int ms) {
        long totalSec = Math.max(0L, ms / 1000L);
        return formatSingleDurationSec(totalSec);
    }

    private static boolean isPlayableMediaPath(String p) {
        if (p == null || p.isEmpty()) return false;
        if (p.startsWith("content://") || p.startsWith("http://") || p.startsWith("https://")) return true;
        if (p.startsWith("file://")) {
            String clean = Uri.parse(p).getPath();
            return clean != null && new File(clean).exists();
        }
        return new File(p).exists();
    }

    private void startSingleVideoLivePreview(
            View container,
            ChatMessage.MediaItem item,
            ImageView img,
            com.messenger.prime.TextureVideoView vv,
            ImageView play,
            TextView dur,
            boolean currentlyScrolling,
            ChatMessage message
    ) {
        if (vv == null || item == null) return;
        String staticDur = normalizeSingleDurationLabel(item.durationStr);
        boolean isPlayable = isPlayableMediaPath(item.path);

        if (!isPlayable || currentlyScrolling) {
            vv.removeCallbacks(null);
            vv.setOnProgressUpdateListener(null);
            vv.setOnFirstFrameRenderedListener(null);
            vv.setOnPlaybackErrorListener(null);
            vv.setTag(R.id.tag_media_path_key, null);
            vv.setAlpha(0f);
            try { vv.stopPlayback(); } catch (Exception ignored) {}
            vv.setVisibility(View.GONE);
            if (img != null) img.setVisibility(View.VISIBLE);
            if (play != null) play.setVisibility(isPlayable ? View.GONE : View.VISIBLE);
            if (dur != null) dur.setText(staticDur);
            return;
        }

        if (play != null) play.setVisibility(View.GONE);

        Context ctx = container.getContext();
        if (isFramelessMediaOnly(message)) {
            clearRoundedOutline(vv);
        } else {
            float outerR = getInnerMediaRadius(ctx, 3f * cachedDensity);
            float clipR = isMediaCaptionText(message) ? Math.min(outerR, 10f * cachedDensity) : outerR;
            applyRoundedOutline(vv, clipR);
        }

        boolean alreadyPlayingSame = vv.getVisibility() == View.VISIBLE
                && vv.hasRenderedFrame()
                && Objects.equals(item.path, vv.getTag(R.id.tag_media_path_key));

        vv.setTag(R.id.tag_media_path_key, item.path);
        vv.isMuted = true;
        vv.loopDurationMs = -1;
        vv.autoPlayOnPrepared = true;
        vv.setOnFirstFrameRenderedListener(() -> {
            if (!Objects.equals(item.path, vv.getTag(R.id.tag_media_path_key))) return;
            vv.setAlpha(1f);
            if (img != null) img.setVisibility(View.INVISIBLE);
            if (play != null) play.setVisibility(View.GONE);
            if (dur != null) {
                dur.setElevation(24f);
                dur.bringToFront();
            }
        });
        vv.setOnPlaybackErrorListener((what, extra) -> {
            vv.setTag(R.id.tag_media_path_key, null);
            vv.setAlpha(0f);
            vv.setVisibility(View.GONE);
            if (img != null) img.setVisibility(View.VISIBLE);
            if (play != null) play.setVisibility(View.VISIBLE);
            if (dur != null) dur.setText(staticDur);
        });
        vv.setOnProgressUpdateListener((curMs, totalMs) -> {
            if (dur != null) {
                int remainingMs = totalMs > 0 ? Math.max(0, totalMs - curMs) : Math.max(0, curMs);
                String nextText = totalMs > 0 ? formatVideoTimeMs(remainingMs) : staticDur;
                CharSequence prev = dur.getText();
                if (prev == null || !nextText.equals(prev.toString())) {
                    if (dur instanceof RollingDigitTextView) {
                        ((RollingDigitTextView) dur).setRollingText(nextText, true);
                    } else {
                        dur.setText(nextText);
                    }
                }
            }
        });
        if (alreadyPlayingSame) {
            vv.setAlpha(1f);
            if (img != null) img.setVisibility(View.INVISIBLE);
            if (!vv.isPlaying()) {
                vv.setVideoPath(item.path);
            }
        } else {
            vv.setAlpha(0f);
            if (img != null) img.setVisibility(View.VISIBLE);
            vv.setVisibility(View.VISIBLE);
            if (dur != null) {
                dur.setElevation(24f);
                dur.bringToFront();
            }
            vv.setVideoPath(item.path);
        }
    }

    private void bindGridMediaItems(List<ChatMessage.MediaItem> items, View container, ChatMessage message, int adapterPosition) {
        if (!(container instanceof AdaptiveMediaGridView) || items == null || items.size() < 2) return;
        AdaptiveMediaGridView grid = (AdaptiveMediaGridView) container;
        Context ctx = grid.getContext();
        ensureAppearanceCache(ctx);

        int count = items.size();
        float[] itemAspects = new float[count];
        String msgId = message != null ? message.getMessageId() : null;

        for (int i = 0; i < count; i++) {
            ChatMessage.MediaItem item = items.get(i);
            int[] cached = getCachedMediaDimensionsOrNull(ctx, item.path);
            if (cached != null && cached[0] > 0 && cached[1] > 0) {
                itemAspects[i] = (float) cached[0] / cached[1];
            } else {
                // Neutral 1:1 fallback avoids flipping row partitions across 1.32/1.35/1.4/1.45 thresholds while measuring
                itemAspects[i] = 1f;
                if (item.path != null && !item.path.isEmpty() && msgId != null && !negativeMediaSizeKeys.contains(item.path)) {
                    resolveMediaDimensionsAndRefresh(ctx, item.path, item.isVideo, msgId);
                }
            }
        }

        int targetWidthDp = 264;
        int targetW = (int) (targetWidthDp * cachedDensity);
        View layoutMediaContainer = grid.getParent() instanceof View ? (View) grid.getParent() : null;
        int padH = 0;
        if (layoutMediaContainer != null && layoutMediaContainer.getId() == R.id.layoutMediaContainer) {
            padH = layoutMediaContainer.getPaddingLeft() + layoutMediaContainer.getPaddingRight();
        }
        int gridInnerW = Math.max(1, targetW - padH);
        int gapPx = Math.max(2, Math.round(2.5f * cachedDensity));
        float innerR = getInnerMediaRadius(ctx, 3f * cachedDensity);
        float bottomR = isMediaCaptionText(message) ? Math.min(innerR, 10f * cachedDensity) : innerR;
        float seamR = Math.min(innerR, 3.5f * cachedDensity);

        MultiMediaLayoutHelper.TileLayout[] tempLayouts = new MultiMediaLayoutHelper.TileLayout[count];
        for (int i = 0; i < count; i++) {
            tempLayouts[i] = new MultiMediaLayoutHelper.TileLayout();
        }
        int computedH = MultiMediaLayoutHelper.computeGridLayout(
                count, itemAspects, gridInnerW, gapPx, cachedDensity, innerR, bottomR, seamR, tempLayouts
        );

        int gravity = message != null ? (message.isOutgoing() ? Gravity.END : Gravity.START) : -1;
        if (layoutMediaContainer != null && layoutMediaContainer.getId() == R.id.layoutMediaContainer) {
            updateLayoutParamsIfChanged(layoutMediaContainer, targetW, computedH > 0 ? computedH : ViewGroup.LayoutParams.WRAP_CONTENT, gravity);
            updateBottomMarginIfChanged(layoutMediaContainer, isMediaCaptionText(message) ? (int) (4 * cachedDensity) : 0);
        }
        updateLayoutParamsIfChanged(grid, ViewGroup.LayoutParams.MATCH_PARENT, computedH > 0 ? computedH : ViewGroup.LayoutParams.WRAP_CONTENT, -1);

        grid.setGridSpec(count, itemAspects, innerR, bottomR, seamR, gapPx);
        if (isFramelessMediaOnly(message)) {
            float[] radii = getBubbleCornerRadiiForMessage(ctx, message, adapterPosition);
            applyFourCornerRoundedOutline(grid, radii[0], radii[1], radii[2], radii[3]);
        } else {
            clearRoundedOutline(grid);
        }

        for (int i = 0; i < count; i++) {
            AdaptiveMediaGridView.TileSlot slot = grid.getSlot(i);
            if (slot == null) continue;

            ChatMessage.MediaItem item = items.get(i);
            int tileW = Math.max(64, tempLayouts[i].width());
            int tileH = Math.max(64, tempLayouts[i].height());
            final int itemIndex = i;

            slot.container.setAlpha(1f);
            slot.imageView.setAlpha(1f);
            slot.container.setTag(R.id.tag_clip_radius_key, innerR);

            if (item.isVideo) {
                slot.playBadge.setVisibility(View.VISIBLE);
                String normDur = normalizeSingleDurationLabel(item.durationStr);
                String durText = (item.durationStr != null && !item.durationStr.isEmpty() && !"0:00".equals(normDur))
                        ? normDur : null;
                if (durText != null) {
                    slot.durationBadge.setVisibility(View.VISIBLE);
                    slot.durationBadge.setText(durText);
                } else {
                    slot.durationBadge.setVisibility(View.GONE);
                }
            } else {
                slot.playBadge.setVisibility(View.GONE);
                slot.durationBadge.setVisibility(View.GONE);
            }

            String loadKey = (item.path != null ? item.path : "") + "|" + tileW + "x" + tileH + "|" + (item.isVideo ? 1 : 0);
            Object prevKey = slot.container.getTag(R.id.tag_grid_load_key);
            Object prevTilePath = slot.imageView.getTag(R.id.tag_media_path_key);
            boolean sameLoadedTile = Objects.equals(prevTilePath, item.path) && slot.imageView.getDrawable() != null;
            boolean shouldReload = !sameLoadedTile || prevKey == null;
            if (!shouldReload && !Objects.equals(prevKey, loadKey) && prevKey instanceof String) {
                // Only reload on resize if dimensions changed meaningfully (> 24px)
                try {
                    String[] parts = ((String) prevKey).split("\\|");
                    if (parts.length >= 2) {
                        String[] dims = parts[1].split("x");
                        if (dims.length == 2) {
                            int prevW = Integer.parseInt(dims[0]);
                            int prevH = Integer.parseInt(dims[1]);
                            if (Math.abs(prevW - tileW) > 24 || Math.abs(prevH - tileH) > 24) {
                                shouldReload = true;
                            }
                        }
                    }
                } catch (Exception ignored) {
                    shouldReload = true;
                }
            }
            if (shouldReload && isActivityValid(ctx)) {
                slot.container.setTag(R.id.tag_grid_load_key, loadKey);
                loadGridThumbnailIntoView(ctx, item.path, item.isVideo, slot.imageView, tileW, tileH);
            }

            final float[] tileTouchRaw = new float[2];
            slot.container.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    tileTouchRaw[0] = event.getRawX();
                    tileTouchRaw[1] = event.getRawY();
                }
                return false;
            });

            slot.container.setOnClickListener(v -> {
                if (isMultiSelectionMode) {
                    toggleAttachmentSelection(message, itemIndex);
                    return;
                }
                showFullScreenMedia(v.getContext(), slot.container, message, messages, itemIndex);
            });

            slot.container.setOnLongClickListener(v -> {
                if (isMultiSelectionMode) {
                    int pos = resolveCurrentAdapterPosition(grid, message, adapterPosition);
                    if (actionListener == null || pos < 0 || !actionListener.onStartMessageDragSelection(pos)) {
                        toggleAttachmentSelection(message, itemIndex);
                    }
                } else {
                    int pos = resolveCurrentAdapterPosition(grid, message, adapterPosition);
                    showMessageContextMenu(slot.container, message, pos, tileTouchRaw[0], tileTouchRaw[1], itemIndex);
                }
                return true;
            });
        }
        updateGridSelectionVisuals(grid, message, false);
    }

    private void updateGridSelectionVisuals(AdaptiveMediaGridView grid, ChatMessage message, boolean animate) {
        if (grid == null || message == null) return;
        ensureAppearanceCache(grid.getContext());
        int active = grid.getActiveCount();
        boolean[] flags = new boolean[active];
        for (int i = 0; i < active; i++) {
            flags[i] = isAttachmentSelected(message, i);
        }
        grid.updateSelectionState(isMultiSelectionMode, flags, cachedAccentColor, cachedOnAccentColor, animate);
    }

    private int resolveCurrentAdapterPosition(View anyChild, ChatMessage message, int fallbackPosition) {
        if (mRecyclerView != null && anyChild != null) {
            View row = anyChild;
            while (row != null && row.getParent() != mRecyclerView) {
                row = (row.getParent() instanceof View) ? (View) row.getParent() : null;
            }
            if (row != null) {
                int pos = mRecyclerView.getChildAdapterPosition(row);
                if (pos != RecyclerView.NO_POSITION) return pos;
            }
        }
        if (message != null && message.getMessageId() != null) {
            int pos = findPositionByMessageId(message.getMessageId());
            if (pos != -1) return pos;
        }
        return fallbackPosition;
    }

    private static void loadGridThumbnailIntoView(Context context, String pathOrUri, boolean isVideo, ImageView imageView, int targetW, int targetH) {
        if (imageView == null || !isActivityValid(context)) return;
        if (pathOrUri == null || pathOrUri.isEmpty()) {
            imageView.setTag(R.id.tag_media_path_key, null);
            imageView.setImageResource(isVideo ? R.drawable.ic_video : R.drawable.ic_photo);
            return;
        }
        Object prevPath = imageView.getTag(R.id.tag_media_path_key);
        boolean samePath = Objects.equals(prevPath, pathOrUri);
        imageView.setTag(R.id.tag_media_path_key, pathOrUri);
        try {
            File f = new File(pathOrUri);
            if (!f.exists() && !pathOrUri.contains("://")) {
                f = new File(context.getFilesDir(), pathOrUri);
            }
            Uri uri = pathOrUri.startsWith("content://") || pathOrUri.startsWith("file://") || pathOrUri.startsWith("http")
                    ? Uri.parse(pathOrUri)
                    : Uri.fromFile(f);

            if (isVideo) {
                Glide.with(context)
                        .asBitmap()
                        .load(uri)
                        .frame(1000000L)
                        .override(targetW, targetH)
                        .centerCrop()
                        .dontAnimate()
                        .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.AUTOMATIC)
                        .placeholder(samePath ? imageView.getDrawable() : null)
                        .error(R.drawable.ic_video)
                        .into(imageView);
            } else {
                Glide.with(context)
                        .load(uri)
                        .override(targetW, targetH)
                        .centerCrop()
                        .dontAnimate()
                        .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.AUTOMATIC)
                        .placeholder(samePath ? imageView.getDrawable() : null)
                        .error(R.drawable.ic_photo)
                        .into(imageView);
            }
        } catch (Throwable e) {
            imageView.setImageResource(isVideo ? R.drawable.ic_video : R.drawable.ic_photo);
        }
    }

    private void bindSliderMediaItems(List<ChatMessage.MediaItem> items, View container, ChatMessage message, int adapterPosition) {
        if (container == null || items == null || items.isEmpty()) return;
        container.setAlpha(1f);
        Context ctx = container.getContext();
        ensureAppearanceCache(ctx);

        int targetW = (int) (264 * cachedDensity);
        int targetH = (int) (192 * cachedDensity);
        int gravity = message != null ? (message.isOutgoing() ? Gravity.END : Gravity.START) : -1;

        View layoutMediaContainer = container.getParent() instanceof View ? (View) container.getParent() : null;
        if (layoutMediaContainer != null && layoutMediaContainer.getId() == R.id.layoutMediaContainer) {
            updateLayoutParamsIfChanged(layoutMediaContainer, targetW, targetH, gravity);
            updateBottomMarginIfChanged(layoutMediaContainer, isMediaCaptionText(message) ? (int) (4 * cachedDensity) : 0);
        }
        updateLayoutParamsIfChanged(container, ViewGroup.LayoutParams.MATCH_PARENT, targetH, -1);

        if (isFramelessMediaOnly(message)) {
            float[] radii = getBubbleCornerRadiiForMessage(ctx, message, adapterPosition);
            applyFourCornerRoundedOutline(container, radii[0], radii[1], radii[2], radii[3]);
        } else {
            float innerR = getInnerMediaRadius(ctx, 3f * cachedDensity);
            float clipR = isMediaCaptionText(message) ? Math.min(innerR, 10f * cachedDensity) : innerR;
            applyRoundedOutline(container, clipR);
        }

        ViewPager2 vp = container.findViewById(R.id.vpMediaSlider);
        TextView tvIndicator = container.findViewById(R.id.tvSliderIndicator);

        if (vp != null) {
            MediaSliderAdapter.OnMediaItemClickListener clickListener = (item, pos) -> {
                if (isMultiSelectionMode) {
                    toggleAttachmentSelection(message, pos);
                } else {
                    showFullScreenMedia(ctx, container, message, messages, pos);
                }
            };
            MediaSliderAdapter.OnMediaItemLongClickListener longListener = (item, pos, rawX, rawY) -> {
                if (isMultiSelectionMode) {
                    int msgPos = resolveCurrentAdapterPosition(container, message, adapterPosition);
                    if (actionListener == null || msgPos < 0 || !actionListener.onStartMessageDragSelection(msgPos)) {
                        toggleAttachmentSelection(message, pos);
                    }
                } else {
                    int msgPos = resolveCurrentAdapterPosition(container, message, adapterPosition);
                    showMessageContextMenu(container, message, msgPos, rawX, rawY, pos);
                }
            };
            MediaSliderAdapter.SelectionStateProvider selectionProvider = new MediaSliderAdapter.SelectionStateProvider() {
                @Override
                public boolean isSelectionMode() {
                    return isMultiSelectionMode;
                }

                @Override
                public boolean isSelected(int pagePosition) {
                    return isAttachmentSelected(message, pagePosition);
                }

                @Override
                public int getAccentColor() {
                    return cachedAccentColor;
                }

                @Override
                public int getOnAccentColor() {
                    return cachedOnAccentColor;
                }
            };

            MediaSliderAdapter.ScrollStateProvider scrollProvider = () -> isScrolling;

            RecyclerView.Adapter<?> existing = vp.getAdapter();
            if (existing instanceof MediaSliderAdapter) {
                ((MediaSliderAdapter) existing).setScrollStateProvider(scrollProvider);
                ((MediaSliderAdapter) existing).updateItems(items, clickListener, longListener, selectionProvider, vp);
            } else {
                MediaSliderAdapter sliderAdapter = new MediaSliderAdapter(items, clickListener, longListener);
                sliderAdapter.setSelectionStateProvider(selectionProvider);
                sliderAdapter.setScrollStateProvider(scrollProvider);
                vp.setAdapter(sliderAdapter);
            }

            String msgId = message != null ? message.getMessageId() : null;
            Object prevMsgId = vp.getTag(R.id.tag_slider_msg_id);
            if (!Objects.equals(prevMsgId, msgId)) {
                vp.setTag(R.id.tag_slider_msg_id, msgId);
                vp.setCurrentItem(0, false);
            }

            int currentPage = Math.max(0, Math.min(vp.getCurrentItem(), items.size() - 1));
            if (tvIndicator != null) {
                vp.setTag(R.id.tag_slider_indicator_view, tvIndicator);
                if (isFramelessMediaOnly(message)) {
                    tvIndicator.setVisibility(View.GONE);
                } else {
                    tvIndicator.setVisibility(View.VISIBLE);
                    updateSliderIndicatorText(tvIndicator, currentPage, items.size(), message);
                }
            }

            // Attach OnItemTouchListener directly to ViewPager2's internal RecyclerView so
            // horizontal paging is protected BEFORE child itemView click listeners consume ACTION_DOWN.
            if (vp.getTag(R.id.tag_slider_touch_listener) == null) {
                final int touchSlop = android.view.ViewConfiguration.get(ctx).getScaledTouchSlop();
                final float[] downPos = new float[2];
                try {
                    View internalChild = vp.getChildAt(0);
                    if (internalChild instanceof RecyclerView) {
                        RecyclerView internalRv = (RecyclerView) internalChild;
                        RecyclerView.OnItemTouchListener sliderItemTouch = new RecyclerView.OnItemTouchListener() {
                            @Override
                            public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent event) {
                                switch (event.getActionMasked()) {
                                    case MotionEvent.ACTION_DOWN:
                                        downPos[0] = event.getRawX();
                                        downPos[1] = event.getRawY();
                                        if (vp.getParent() != null) {
                                            vp.getParent().requestDisallowInterceptTouchEvent(true);
                                        }
                                        if (mRecyclerView != null) {
                                            mRecyclerView.requestDisallowInterceptTouchEvent(true);
                                        }
                                        break;
                                    case MotionEvent.ACTION_MOVE: {
                                        float dx = Math.abs(event.getRawX() - downPos[0]);
                                        float dy = Math.abs(event.getRawY() - downPos[1]);
                                        if (dy > touchSlop && dy > dx * 1.25f) {
                                            if (vp.getParent() != null) {
                                                vp.getParent().requestDisallowInterceptTouchEvent(false);
                                            }
                                            if (mRecyclerView != null) {
                                                mRecyclerView.requestDisallowInterceptTouchEvent(false);
                                            }
                                        } else if (dx > touchSlop) {
                                            if (vp.getParent() != null) {
                                                vp.getParent().requestDisallowInterceptTouchEvent(true);
                                            }
                                            if (mRecyclerView != null) {
                                                mRecyclerView.requestDisallowInterceptTouchEvent(true);
                                            }
                                        }
                                        break;
                                    }
                                    case MotionEvent.ACTION_UP:
                                    case MotionEvent.ACTION_CANCEL:
                                        if (vp.getParent() != null) {
                                            vp.getParent().requestDisallowInterceptTouchEvent(false);
                                        }
                                        if (mRecyclerView != null) {
                                            mRecyclerView.requestDisallowInterceptTouchEvent(false);
                                        }
                                        break;
                                }
                                return false;
                            }

                            @Override
                            public void onTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {}

                            @Override
                            public void onRequestDisallowInterceptTouchEvent(boolean disallowIntercept) {}
                        };
                        internalRv.addOnItemTouchListener(sliderItemTouch);
                        vp.setTag(R.id.tag_slider_touch_listener, sliderItemTouch);
                    }
                } catch (Exception ignored) {}
            }

            if (vp.getTag(R.id.tag_slider_callback) == null) {
                ViewPager2.OnPageChangeCallback cb = new ViewPager2.OnPageChangeCallback() {
                    @Override
                    public void onPageSelected(int position) {
                        super.onPageSelected(position);
                        RecyclerView.Adapter<?> ad = vp.getAdapter();
                        int count = ad != null ? ad.getItemCount() : 0;
                        Object msgTag = vp.getTag(R.id.tag_slider_msg_id);
                        ChatMessage boundMsg = msgTag instanceof String ? findMessageById((String) msgTag) : null;
                        if (boundMsg != null && isFramelessMediaOnly(boundMsg) && count > 0) {
                            View walk = container;
                            while (walk != null && walk.getParent() instanceof View) {
                                walk = (View) walk.getParent();
                                if (walk.getId() == R.id.layoutIncomingBubble || walk.getId() == R.id.layoutOutgoingBubble) {
                                    TextView tvTime = walk.findViewById(R.id.tvMessageTime);
                                    String nextText = (position + 1) + "/" + count + " • " + formatTime(boundMsg);
                                    if (tvTime instanceof RollingDigitTextView) {
                                        ((RollingDigitTextView) tvTime).setRollingText(nextText, true);
                                    } else if (tvTime != null) {
                                        tvTime.setText(nextText);
                                    }
                                    break;
                                }
                            }
                        } else if (tvIndicator != null && count > 0) {
                            updateSliderIndicatorText(tvIndicator, position, count, boundMsg, true);
                        }
                    }
                };
                vp.registerOnPageChangeCallback(cb);
                vp.setTag(R.id.tag_slider_callback, cb);
            }
            updateSliderSelectionVisuals(vp, message, false);
        }
    }

    private void updateSliderIndicatorText(TextView tvIndicator, int pageIndex, int totalCount, ChatMessage message) {
        updateSliderIndicatorText(tvIndicator, pageIndex, totalCount, message, false);
    }

    private void updateSliderIndicatorText(TextView tvIndicator, int pageIndex, int totalCount, ChatMessage message, boolean animateDigits) {
        if (tvIndicator == null || totalCount <= 0) return;
        String base = (pageIndex + 1) + " из " + totalCount;
        String finalText = base;
        if (isMultiSelectionMode && message != null && message.getMessageId() != null) {
            int selCount = selectedMessageIds.contains(message.getMessageId())
                    ? totalCount
                    : getSelectedAttachmentIndices(message.getMessageId()).size();
            if (selCount > 0) {
                finalText = base + " • Выбрано " + selCount;
            }
        }
        if (animateDigits && tvIndicator instanceof RollingDigitTextView) {
            ((RollingDigitTextView) tvIndicator).setRollingText(finalText, true);
        } else {
            tvIndicator.setText(finalText);
        }
    }

    private void updateSliderSelectionVisuals(ViewPager2 vp, ChatMessage message, boolean animate) {
        if (vp == null || message == null) return;
        ensureAppearanceCache(vp.getContext());
        Object indObj = vp.getTag(R.id.tag_slider_indicator_view);
        if (indObj instanceof TextView) {
            RecyclerView.Adapter<?> ad0 = vp.getAdapter();
            int total = ad0 != null ? ad0.getItemCount() : (message.getMediaItems() != null ? message.getMediaItems().size() : 0);
            updateSliderIndicatorText((TextView) indObj, vp.getCurrentItem(), total, message);
        }
        RecyclerView.Adapter<?> ad = vp.getAdapter();
        if (ad instanceof MediaSliderAdapter) {
            ((MediaSliderAdapter) ad).setSelectionStateProvider(new MediaSliderAdapter.SelectionStateProvider() {
                @Override
                public boolean isSelectionMode() {
                    return isMultiSelectionMode;
                }

                @Override
                public boolean isSelected(int pagePosition) {
                    return isAttachmentSelected(message, pagePosition);
                }

                @Override
                public int getAccentColor() {
                    return cachedAccentColor;
                }

                @Override
                public int getOnAccentColor() {
                    return cachedOnAccentColor;
                }
            });
            ((MediaSliderAdapter) ad).refreshAttachedSelectionVisuals(vp, animate);
        }
    }

    private void showMediaItemFull(Context context, ChatMessage.MediaItem item, ChatMessage message) {
        if (context == null || item == null) return;
        String path = item.path != null ? item.path : (message != null ? message.getImagePath() : null);
        boolean isVid = item.isVideo;

        ChatMessage dummy = new ChatMessage("", "", message != null ? message.getSenderLogin() : "", false);
        if (path != null) dummy.setImagePath(path);
        dummy.setMessageType(isVid ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE);
        if (message != null) {
            dummy.setText(message.getText());
            dummy.setTimestamp(message.getTimestamp());
        }

        List<ChatMessage> list = new ArrayList<>();
        list.add(dummy);
        MediaPlayerActivity.setSharedMediaList(list, 0);

        Activity act = getActivityFromContext(context);
        if (act instanceof ChatPersonActivity) {
            ((ChatPersonActivity) act).setOpeningSubActivity(true);
        }

        Intent intent = new Intent(context, MediaPlayerActivity.class);
        if (act != null) {
            PrimeTransitions.startActivityWithTransition(act, intent);
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        }
    }

    public static class MediaSliderAdapter extends RecyclerView.Adapter<MediaSliderAdapter.SliderViewHolder> {
        private final List<ChatMessage.MediaItem> items = new ArrayList<>();
        private OnMediaItemClickListener clickListener;
        private OnMediaItemLongClickListener longClickListener;
        private SelectionStateProvider selectionStateProvider;
        private ScrollStateProvider scrollStateProvider;

        public interface OnMediaItemClickListener {
            void onItemClick(ChatMessage.MediaItem item, int position);
        }

        public interface OnMediaItemLongClickListener {
            void onItemLongClick(ChatMessage.MediaItem item, int position, float rawX, float rawY);
        }

        public interface SelectionStateProvider {
            boolean isSelectionMode();
            boolean isSelected(int pagePosition);
            int getAccentColor();
            int getOnAccentColor();
        }

        public interface ScrollStateProvider {
            boolean isScrolling();
        }

        public MediaSliderAdapter(List<ChatMessage.MediaItem> items, OnMediaItemClickListener clickListener) {
            this(items, clickListener, null);
        }

        public MediaSliderAdapter(List<ChatMessage.MediaItem> items, OnMediaItemClickListener clickListener, OnMediaItemLongClickListener longClickListener) {
            if (items != null) this.items.addAll(items);
            this.clickListener = clickListener;
            this.longClickListener = longClickListener;
            setHasStableIds(true);
        }

        @Override
        public long getItemId(int position) {
            if (position < 0 || position >= items.size()) return RecyclerView.NO_ID;
            ChatMessage.MediaItem it = items.get(position);
            String key = (it.path != null ? it.path : "") + "|" + (it.isVideo ? 1 : 0);
            long h = 0xcbf29ce484222325L;
            for (int i = 0; i < key.length(); i++) {
                h ^= key.charAt(i);
                h *= 0x100000001b3L;
            }
            return h == RecyclerView.NO_ID ? 1L : h;
        }

        public void setSelectionStateProvider(SelectionStateProvider provider) {
            this.selectionStateProvider = provider;
        }

        public void setScrollStateProvider(ScrollStateProvider provider) {
            this.scrollStateProvider = provider;
        }

        public void resumeVisiblePreviews(ViewPager2 pager) {
            if (pager == null || (scrollStateProvider != null && scrollStateProvider.isScrolling())) return;
            View child = pager.getChildAt(0);
            if (!(child instanceof RecyclerView)) return;
            RecyclerView rv = (RecyclerView) child;
            for (int i = 0; i < rv.getChildCount(); i++) {
                View pageView = rv.getChildAt(i);
                RecyclerView.ViewHolder vh = rv.getChildViewHolder(pageView);
                if (vh instanceof SliderViewHolder) {
                    int pos = vh.getBindingAdapterPosition();
                    if (pos >= 0 && pos < items.size()) {
                        ChatMessage.MediaItem item = items.get(pos);
                        if (item.isVideo) {
                            startSliderVideoPreview((SliderViewHolder) vh, item);
                        }
                    }
                }
            }
        }

        public void updateItems(List<ChatMessage.MediaItem> newItems, OnMediaItemClickListener clickListener) {
            updateItems(newItems, clickListener, this.longClickListener, this.selectionStateProvider, null);
        }

        public void updateItems(List<ChatMessage.MediaItem> newItems, OnMediaItemClickListener clickListener, OnMediaItemLongClickListener longClickListener) {
            updateItems(newItems, clickListener, longClickListener, this.selectionStateProvider, null);
        }

        public void updateItems(
                List<ChatMessage.MediaItem> newItems,
                OnMediaItemClickListener clickListener,
                OnMediaItemLongClickListener longClickListener,
                SelectionStateProvider selectionProvider,
                ViewPager2 pager
        ) {
            this.clickListener = clickListener;
            this.longClickListener = longClickListener;
            this.selectionStateProvider = selectionProvider;

            boolean sameItems = newItems != null && newItems.size() == this.items.size();
            if (sameItems) {
                for (int i = 0; i < newItems.size(); i++) {
                    ChatMessage.MediaItem a = this.items.get(i);
                    ChatMessage.MediaItem b = newItems.get(i);
                    if (a.isVideo != b.isVideo || !Objects.equals(a.path, b.path)) {
                        sameItems = false;
                        break;
                    }
                }
            }
            if (sameItems) {
                if (pager != null) {
                    refreshAttachedSelectionVisuals(pager, false);
                }
                return;
            }
            this.items.clear();
            if (newItems != null) {
                this.items.addAll(newItems);
            }
            notifyDataSetChanged();
        }

        public void refreshAttachedSelectionVisuals(ViewPager2 pager, boolean animate) {
            if (pager == null) return;
            View child = pager.getChildAt(0);
            if (!(child instanceof RecyclerView)) return;
            RecyclerView rv = (RecyclerView) child;
            for (int i = 0; i < rv.getChildCount(); i++) {
                View pageView = rv.getChildAt(i);
                RecyclerView.ViewHolder vh = rv.getChildViewHolder(pageView);
                if (vh instanceof SliderViewHolder) {
                    int pos = vh.getBindingAdapterPosition();
                    if (pos != RecyclerView.NO_POSITION) {
                        bindSelectionVisuals((SliderViewHolder) vh, pos, animate);
                    }
                }
            }
        }

        private void bindSelectionVisuals(SliderViewHolder holder, int position, boolean animate) {
            if (holder.vSliderSelectionOverlay == null || holder.ivSliderSelectionCheck == null) return;
            boolean inMode = selectionStateProvider != null && selectionStateProvider.isSelectionMode();
            boolean isSelected = inMode && selectionStateProvider.isSelected(position);
            int accent = selectionStateProvider != null ? selectionStateProvider.getAccentColor() : Color.parseColor("#3B82F6");
            int onAccent = selectionStateProvider != null ? selectionStateProvider.getOnAccentColor() : Color.WHITE;

            boolean wasSelected = holder.lastSelected;
            if (holder.lastSelectionMode == inMode && wasSelected == isSelected && (!inMode || holder.lastAccentColor == accent)) {
                return;
            }
            holder.lastSelectionMode = inMode;
            holder.lastSelected = isSelected;
            holder.lastAccentColor = accent;

            Context ctx = holder.itemView.getContext();
            float density = ctx.getResources().getDisplayMetrics().density;

            View checkTarget = holder.flSliderSelectionTapTarget != null ? holder.flSliderSelectionTapTarget : holder.ivSliderSelectionCheck;
            if (!inMode) {
                holder.vSliderSelectionOverlay.setVisibility(View.GONE);
                holder.ivSliderSelectionCheck.animate().cancel();
                checkTarget.setVisibility(View.GONE);
                holder.ivSliderSelectionCheck.setScaleX(1f);
                holder.ivSliderSelectionCheck.setScaleY(1f);
                return;
            }

            checkTarget.setVisibility(View.VISIBLE);
            holder.ivSliderSelectionCheck.setVisibility(View.VISIBLE);
            if (isSelected) {
                GradientDrawable ov = new GradientDrawable();
                ov.setShape(GradientDrawable.RECTANGLE);
                ov.setColor(ColorUtils.setAlphaComponent(Color.BLACK, 64));
                ov.setStroke(Math.max(2, Math.round(2.5f * density)), accent);
                holder.vSliderSelectionOverlay.setBackground(ov);
                holder.vSliderSelectionOverlay.setVisibility(View.VISIBLE);

                GradientDrawable circle = new GradientDrawable();
                circle.setShape(GradientDrawable.OVAL);
                circle.setColor(accent);
                circle.setStroke(Math.max(1, Math.round(1.5f * density)), Color.WHITE);
                holder.ivSliderSelectionCheck.setBackground(circle);
                holder.ivSliderSelectionCheck.setImageResource(R.drawable.ic_done);
                holder.ivSliderSelectionCheck.setImageTintList(ColorStateList.valueOf(onAccent));
                holder.ivSliderSelectionCheck.setAlpha(1f);

                if (animate && !wasSelected && !PrimeTransitions.areAnimationsDisabled(ctx)) {
                    holder.ivSliderSelectionCheck.animate().cancel();
                    holder.ivSliderSelectionCheck.setScaleX(0.7f);
                    holder.ivSliderSelectionCheck.setScaleY(0.7f);
                    holder.ivSliderSelectionCheck.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(140)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .start();
                } else {
                    holder.ivSliderSelectionCheck.setScaleX(1f);
                    holder.ivSliderSelectionCheck.setScaleY(1f);
                }
            } else {
                holder.vSliderSelectionOverlay.setVisibility(View.GONE);
                GradientDrawable circle = new GradientDrawable();
                circle.setShape(GradientDrawable.OVAL);
                circle.setColor(0x66000000);
                circle.setStroke(Math.max(1, Math.round(1.5f * density)), 0xE6FFFFFF);
                holder.ivSliderSelectionCheck.setBackground(circle);
                holder.ivSliderSelectionCheck.setImageDrawable(null);
                holder.ivSliderSelectionCheck.setAlpha(0.95f);
                holder.ivSliderSelectionCheck.setScaleX(1f);
                holder.ivSliderSelectionCheck.setScaleY(1f);
            }
        }

        @NonNull
        @Override
        public SliderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_slider_media_page, parent, false);
            return new SliderViewHolder(view);
        }

        private void startSliderVideoPreview(@NonNull SliderViewHolder holder, @NonNull ChatMessage.MediaItem item) {
            if (holder.vvSliderVideoPreview == null) return;
            String staticDur = normalizeSingleDurationLabel(item.durationStr);
            String p = item.path;
            boolean scrolling = scrollStateProvider != null && scrollStateProvider.isScrolling();
            boolean isPlayable = isPlayableMediaPath(p);

            if (!isPlayable || scrolling) {
                holder.vvSliderVideoPreview.setOnProgressUpdateListener(null);
                holder.vvSliderVideoPreview.setOnFirstFrameRenderedListener(null);
                holder.vvSliderVideoPreview.setOnPlaybackErrorListener(null);
                holder.vvSliderVideoPreview.setTag(R.id.tag_media_path_key, null);
                holder.vvSliderVideoPreview.setAlpha(0f);
                try { holder.vvSliderVideoPreview.stopPlayback(); } catch (Exception ignored) {}
                holder.vvSliderVideoPreview.setVisibility(View.GONE);
                if (holder.ivSliderImage != null) holder.ivSliderImage.setVisibility(View.VISIBLE);
                holder.ivSliderPlayBadge.setVisibility(View.VISIBLE);
                holder.tvSliderVideoDuration.setText(staticDur);
                return;
            }

            boolean alreadyRenderedSame = holder.vvSliderVideoPreview.getVisibility() == View.VISIBLE
                    && holder.vvSliderVideoPreview.hasRenderedFrame()
                    && Objects.equals(p, holder.vvSliderVideoPreview.getTag(R.id.tag_media_path_key));

            holder.vvSliderVideoPreview.setTag(R.id.tag_media_path_key, p);
            holder.vvSliderVideoPreview.isMuted = true;
            holder.vvSliderVideoPreview.loopDurationMs = -1;
            holder.vvSliderVideoPreview.autoPlayOnPrepared = true;
            holder.vvSliderVideoPreview.setOnFirstFrameRenderedListener(() -> {
                if (!Objects.equals(p, holder.vvSliderVideoPreview.getTag(R.id.tag_media_path_key))) return;
                holder.vvSliderVideoPreview.setAlpha(1f);
                if (holder.ivSliderImage != null) {
                    holder.ivSliderImage.setVisibility(View.INVISIBLE);
                }
                holder.ivSliderPlayBadge.setVisibility(View.GONE);
            });
            holder.vvSliderVideoPreview.setOnPlaybackErrorListener((what, extra) -> {
                holder.vvSliderVideoPreview.setTag(R.id.tag_media_path_key, null);
                holder.vvSliderVideoPreview.setAlpha(0f);
                holder.vvSliderVideoPreview.setVisibility(View.GONE);
                if (holder.ivSliderImage != null) holder.ivSliderImage.setVisibility(View.VISIBLE);
                holder.ivSliderPlayBadge.setVisibility(View.VISIBLE);
                holder.tvSliderVideoDuration.setText(staticDur);
            });
            holder.vvSliderVideoPreview.setOnProgressUpdateListener((curMs, totalMs) -> {
                int remainingMs = totalMs > 0 ? Math.max(0, totalMs - curMs) : Math.max(0, curMs);
                String nextText = totalMs > 0 ? formatVideoTimeMs(remainingMs) : staticDur;
                CharSequence prev = holder.tvSliderVideoDuration.getText();
                if (prev == null || !nextText.equals(prev.toString())) {
                    holder.tvSliderVideoDuration.setText(nextText);
                }
            });
            if (alreadyRenderedSame) {
                holder.vvSliderVideoPreview.setAlpha(1f);
                if (holder.ivSliderImage != null) holder.ivSliderImage.setVisibility(View.INVISIBLE);
                holder.ivSliderPlayBadge.setVisibility(View.GONE);
            } else {
                holder.vvSliderVideoPreview.setAlpha(0f);
                if (holder.ivSliderImage != null) holder.ivSliderImage.setVisibility(View.VISIBLE);
            }
            holder.vvSliderVideoPreview.setVisibility(View.VISIBLE);
            holder.vvSliderVideoPreview.setVideoPath(p);
        }

        @Override
        public void onBindViewHolder(@NonNull SliderViewHolder holder, int position) {
            ChatMessage.MediaItem item = items.get(position);
            if (holder.vSliderHighlightOverlay != null) {
                holder.vSliderHighlightOverlay.setVisibility(View.GONE);
                holder.vSliderHighlightOverlay.setAlpha(0f);
            }
            if (item.isVideo) {
                String staticDur = normalizeSingleDurationLabel(item.durationStr);
                holder.ivSliderPlayBadge.setVisibility(View.VISIBLE);
                holder.tvSliderVideoDuration.setVisibility(View.VISIBLE);
                holder.tvSliderVideoDuration.setElevation(24f);
                holder.tvSliderVideoDuration.bringToFront();
                holder.tvSliderVideoDuration.setTag(staticDur);

                boolean alreadyPlayingSame = !(scrollStateProvider != null && scrollStateProvider.isScrolling())
                        && holder.vvSliderVideoPreview != null
                        && holder.vvSliderVideoPreview.getVisibility() == View.VISIBLE
                        && holder.vvSliderVideoPreview.hasRenderedFrame()
                        && Objects.equals(item.path, holder.vvSliderVideoPreview.getTag(R.id.tag_media_path_key));

                if (!alreadyPlayingSame) {
                    holder.tvSliderVideoDuration.setText(staticDur);
                    if (holder.ivSliderImage != null) holder.ivSliderImage.setVisibility(View.VISIBLE);
                }
                if (holder.ivSliderImage != null && (!Objects.equals(item.path, holder.ivSliderImage.getTag()) || holder.ivSliderImage.getDrawable() == null)) {
                    loadVideoThumbnailIntoView(holder.itemView.getContext(), item.path, holder.ivSliderImage, null);
                }

                startSliderVideoPreview(holder, item);
            } else {
                if (holder.vvSliderVideoPreview != null) {
                    holder.vvSliderVideoPreview.setOnProgressUpdateListener(null);
                    holder.vvSliderVideoPreview.setOnFirstFrameRenderedListener(null);
                    holder.vvSliderVideoPreview.setOnPlaybackErrorListener(null);
                    holder.vvSliderVideoPreview.setTag(R.id.tag_media_path_key, null);
                    holder.vvSliderVideoPreview.setAlpha(0f);
                    try { holder.vvSliderVideoPreview.stopPlayback(); } catch (Exception ignored) {}
                    holder.vvSliderVideoPreview.setVisibility(View.GONE);
                }
                if (holder.ivSliderImage != null) holder.ivSliderImage.setVisibility(View.VISIBLE);
                holder.ivSliderPlayBadge.setVisibility(View.GONE);
                holder.tvSliderVideoDuration.setVisibility(View.GONE);
                loadMediaImageIntoView(holder.itemView.getContext(), item.path, holder.ivSliderImage);
            }

            bindSelectionVisuals(holder, position, false);

            holder.itemView.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    holder.lastTouchRaw[0] = event.getRawX();
                    holder.lastTouchRaw[1] = event.getRawY();
                }
                return false;
            });

            View checkTarget = holder.flSliderSelectionTapTarget != null ? holder.flSliderSelectionTapTarget : holder.ivSliderSelectionCheck;
            if (checkTarget != null) {
                checkTarget.setOnClickListener(v -> {
                    if (clickListener != null) {
                        int pos = holder.getAdapterPosition();
                        clickListener.onItemClick(item, pos != RecyclerView.NO_POSITION ? pos : holder.getLayoutPosition());
                    }
                });
            }

            holder.itemView.setOnClickListener(v -> {
                if (clickListener != null) {
                    int pos = holder.getAdapterPosition();
                    clickListener.onItemClick(item, pos != RecyclerView.NO_POSITION ? pos : holder.getLayoutPosition());
                }
            });

            holder.itemView.setOnLongClickListener(v -> {
                if (longClickListener != null) {
                    int pos = holder.getAdapterPosition();
                    int safePos = pos != RecyclerView.NO_POSITION ? pos : holder.getLayoutPosition();
                    longClickListener.onItemLongClick(item, safePos, holder.lastTouchRaw[0], holder.lastTouchRaw[1]);
                    return true;
                }
                return false;
            });
        }

        @Override
        public void onViewRecycled(@NonNull SliderViewHolder holder) {
            super.onViewRecycled(holder);
            if (holder.vvSliderVideoPreview != null) {
                holder.vvSliderVideoPreview.setOnProgressUpdateListener(null);
                holder.vvSliderVideoPreview.setOnFirstFrameRenderedListener(null);
                holder.vvSliderVideoPreview.setOnPlaybackErrorListener(null);
                holder.vvSliderVideoPreview.setTag(R.id.tag_media_path_key, null);
                holder.vvSliderVideoPreview.setAlpha(0f);
                try { holder.vvSliderVideoPreview.stopPlayback(); } catch (Exception ignored) {}
                holder.vvSliderVideoPreview.setVisibility(View.GONE);
            }
            if (holder.ivSliderImage != null) holder.ivSliderImage.setVisibility(View.VISIBLE);
            if (holder.vSliderHighlightOverlay != null) {
                holder.vSliderHighlightOverlay.setVisibility(View.GONE);
                holder.vSliderHighlightOverlay.setAlpha(0f);
            }
            if (holder.vSliderSelectionOverlay != null) {
                holder.vSliderSelectionOverlay.setVisibility(View.GONE);
            }
            if (holder.flSliderSelectionTapTarget != null) {
                holder.flSliderSelectionTapTarget.setVisibility(View.GONE);
            }
            if (holder.ivSliderSelectionCheck != null) {
                holder.ivSliderSelectionCheck.setVisibility(View.GONE);
            }
            holder.lastSelectionMode = false;
            holder.lastSelected = false;
            if (holder.tvSliderVideoDuration.getTag() instanceof String) {
                holder.tvSliderVideoDuration.setText(normalizeSingleDurationLabel((String) holder.tvSliderVideoDuration.getTag()));
            }
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class SliderViewHolder extends RecyclerView.ViewHolder {
            ImageView ivSliderImage;
            com.messenger.prime.TextureVideoView vvSliderVideoPreview;
            ImageView ivSliderPlayBadge;
            TextView tvSliderVideoDuration;
            View vSliderHighlightOverlay;
            View vSliderSelectionOverlay;
            View flSliderSelectionTapTarget;
            ImageView ivSliderSelectionCheck;
            boolean lastSelectionMode = false;
            boolean lastSelected = false;
            int lastAccentColor = 0;
            final float[] lastTouchRaw = new float[2];

            SliderViewHolder(@NonNull View itemView) {
                super(itemView);
                ivSliderImage = itemView.findViewById(R.id.ivSliderImage);
                vvSliderVideoPreview = itemView.findViewById(R.id.vvSliderVideoPreview);
                ivSliderPlayBadge = itemView.findViewById(R.id.ivSliderPlayBadge);
                tvSliderVideoDuration = itemView.findViewById(R.id.tvSliderVideoDuration);
                vSliderHighlightOverlay = itemView.findViewById(R.id.vSliderHighlightOverlay);
                vSliderSelectionOverlay = itemView.findViewById(R.id.vSliderSelectionOverlay);
                flSliderSelectionTapTarget = itemView.findViewById(R.id.flSliderSelectionTapTarget);
                ivSliderSelectionCheck = itemView.findViewById(R.id.ivSliderSelectionCheck);
            }
        }
    }

    private static boolean isActivityValid(Context context) {
        if (context == null) return false;
        if (context instanceof Activity) {
            Activity act = (Activity) context;
            return !act.isFinishing() && !act.isDestroyed();
        }
        return true;
    }

    public static void loadStickerImageIntoView(Context context, String pathOrUri, ImageView imageView) {
        if (imageView == null || !isActivityValid(context)) return;
        if (pathOrUri == null || pathOrUri.isEmpty()) {
            imageView.setImageDrawable(null);
            imageView.setTag(null);
            return;
        }
        Object prevTag = imageView.getTag();
        if (pathOrUri.equals(prevTag) && imageView.getDrawable() != null) {
            return;
        }
        boolean samePath = pathOrUri.equals(prevTag);
        imageView.setTag(pathOrUri);

        try {
            File f = new File(pathOrUri);
            if (!f.exists() && !pathOrUri.contains("://")) {
                f = new File(context.getFilesDir(), pathOrUri);
            }
            Uri uri = pathOrUri.startsWith("content://") || pathOrUri.startsWith("file://") || pathOrUri.startsWith("http")
                    ? Uri.parse(pathOrUri)
                    : Uri.fromFile(f);

            imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Glide.with(context)
                    .load(uri)
                    .fitCenter()
                    .dontAnimate()
                    .placeholder(samePath ? imageView.getDrawable() : null)
                    .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                    .into(imageView);
        } catch (Throwable ignored) {
            imageView.setImageDrawable(null);
        }
    }

    public static void loadMediaImageIntoView(Context context, String pathOrUri, ImageView imageView) {
        if (imageView == null || !isActivityValid(context)) return;
        if (pathOrUri == null || pathOrUri.isEmpty()) {
            imageView.setImageResource(R.drawable.ic_photo);
            imageView.setTag(null);
            return;
        }
        Object prevTag = imageView.getTag();
        if (pathOrUri.equals(prevTag) && imageView.getDrawable() != null) {
            return;
        }
        boolean samePath = pathOrUri.equals(prevTag);
        imageView.setTag(pathOrUri);

        try {
            File f = new File(pathOrUri);
            if (!f.exists() && !pathOrUri.contains("://")) {
                f = new File(context.getFilesDir(), pathOrUri);
            }
            Uri uri = pathOrUri.startsWith("content://") || pathOrUri.startsWith("file://") || pathOrUri.startsWith("http")
                    ? Uri.parse(pathOrUri)
                    : Uri.fromFile(f);

            Glide.with(context)
                    .load(uri)
                    .centerCrop()
                    .dontAnimate()
                    .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                    .placeholder(samePath ? imageView.getDrawable() : null)
                    .error(R.drawable.ic_photo)
                    .into(imageView);
        } catch (Throwable e) {
            imageView.setImageResource(R.drawable.ic_photo);
        }
    }

    public static void loadVideoThumbnailIntoView(Context context, String pathOrUri, ImageView imageView, View videoView, boolean isScrolling) {
        if (context == null || pathOrUri == null || pathOrUri.isEmpty() || !isActivityValid(context)) return;

        if (videoView != null) {
            videoView.removeCallbacks(null);
            if (videoView instanceof com.messenger.prime.TextureVideoView) {
                try { ((com.messenger.prime.TextureVideoView) videoView).stopPlayback(); } catch (Exception ignored) {}
            } else if (videoView instanceof VideoView) {
                try { ((VideoView) videoView).stopPlayback(); } catch (Exception ignored) {}
            }
            videoView.setVisibility(View.GONE);
        }

        if (imageView != null) {
            imageView.setVisibility(View.VISIBLE);
            Object prevTag = imageView.getTag();
            if (pathOrUri.equals(prevTag) && imageView.getDrawable() != null) {
                return;
            }
            boolean samePath = pathOrUri.equals(prevTag);
            imageView.setTag(pathOrUri);

            Uri uri = pathOrUri.startsWith("content://")
                    ? Uri.parse(pathOrUri)
                    : (new File(pathOrUri).exists() ? Uri.fromFile(new File(pathOrUri)) : null);

            Object loadUri = uri != null ? uri : pathOrUri;
            Glide.with(context)
                    .asBitmap()
                    .load(loadUri)
                    .frame(1000000L)
                    .centerCrop()
                    .dontAnimate()
                    .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                    .placeholder(samePath ? imageView.getDrawable() : null)
                    .error(R.drawable.ic_video)
                    .into(imageView);
        }
    }

    public static void loadVideoThumbnailIntoView(Context context, String pathOrUri, ImageView imageView, View videoView) {
        loadVideoThumbnailIntoView(context, pathOrUri, imageView, videoView, false);
    }

    public static Bitmap getVideoThumbnail(Context context, String pathOrUri) {
        if (pathOrUri == null || pathOrUri.isEmpty() || context == null) return null;
        try {
            if (pathOrUri.startsWith("content://")) {
                Uri uri = Uri.parse(pathOrUri);
                if (Build.VERSION.SDK_INT >= 29) {
                    try {
                        return context.getContentResolver().loadThumbnail(uri, new Size(512, 512), null);
                    } catch (Exception ignored) {}
                }
                try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
                    retriever.setDataSource(context, uri);
                    return retriever.getFrameAtTime(1000000);
                }
            } else if (new File(pathOrUri).exists()) {
                try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
                    retriever.setDataSource(pathOrUri);
                    Bitmap frame = retriever.getFrameAtTime(1000000);
                    if (frame != null) return frame;
                } catch (Exception ignored) {}
                return ThumbnailUtils.createVideoThumbnail(pathOrUri, MediaStore.Images.Thumbnails.MINI_KIND);
            }
        } catch (Exception e) {
            Log.e("ChatAdapter", "Failed to load video thumbnail: " + pathOrUri, e);
        }
        return null;
    }

    public static Bitmap getVideoThumbnail(String pathOrUri) {
        if (pathOrUri == null || pathOrUri.isEmpty()) return null;
        try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
            if (pathOrUri.startsWith("content://")) {
                return null;
            } else {
                retriever.setDataSource(pathOrUri);
            }
            return retriever.getFrameAtTime(1000000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
        } catch (Exception e) {
            return null;
        }
    }

    public static Bitmap decodeSampledBitmapFromFile(String path, int reqWidth, int reqHeight) {
        if (path == null || path.isEmpty() || !new File(path).exists()) return null;
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, options);

            options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight);
            options.inJustDecodeBounds = false;
            return BitmapFactory.decodeFile(path, options);
        } catch (Exception e) {
            return null;
        }
    }

    private static int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;

        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;

            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    private final Set<String> cancelledFileDownloads = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    private void startRealFileDownload(Context context, ChatMessage message, int position) {
        if (context == null || message == null || message.isDownloading()) return;
        String url = message.getImagePath();
        if (!ChatFileHelper.isRemoteUrl(url)) return;

        final String msgKey = message.getMessageId() != null ? message.getMessageId() : url;
        cancelledFileDownloads.remove(msgKey);
        message.setDownloading(true);
        message.setDownloadProgress(0);
        int idx = messages.indexOf(message);
        if (idx != -1) {
            notifyItemChanged(idx);
        } else if (position >= 0 && position < messages.size()) {
            notifyItemChanged(position);
        }

        final Context appCtx = context.getApplicationContext();
        ChatFileHelper.downloadRemoteFileToLocal(
                appCtx,
                url,
                message.getFileName(),
                pct -> {
                    if (cancelledFileDownloads.contains(msgKey)) return kotlin.Unit.INSTANCE;
                    message.setDownloadProgress(pct);
                    int curIdx = messages.indexOf(message);
                    if (curIdx != -1) notifyItemChanged(curIdx);
                    return kotlin.Unit.INSTANCE;
                },
                localFile -> {
                    cancelledFileDownloads.remove(msgKey);
                    message.setDownloading(false);
                    message.setDownloadProgress(100);
                    message.setImagePath(localFile.getAbsolutePath());
                    if (message.getFileSize() <= 0L) {
                        message.setFileSize(localFile.length());
                    }
                    int curIdx = messages.indexOf(message);
                    if (curIdx != -1) notifyItemChanged(curIdx);
                    return kotlin.Unit.INSTANCE;
                },
                errMsg -> {
                    boolean wasCancelled = cancelledFileDownloads.remove(msgKey);
                    message.setDownloading(false);
                    message.setDownloadProgress(0);
                    int curIdx = messages.indexOf(message);
                    if (curIdx != -1) notifyItemChanged(curIdx);
                    if (!wasCancelled) {
                        PrimeNotification.INSTANCE.show(appCtx, errMsg, null);
                    }
                    return kotlin.Unit.INSTANCE;
                },
                () -> cancelledFileDownloads.contains(msgKey) || !message.isDownloading()
        );
    }

    private void cancelRealFileDownload(ChatMessage message, int position) {
        if (message == null) return;
        String msgKey = message.getMessageId() != null ? message.getMessageId() : message.getImagePath();
        if (msgKey != null) {
            cancelledFileDownloads.add(msgKey);
        }
        message.setDownloading(false);
        message.setDownloadProgress(0);
        int idx = messages.indexOf(message);
        if (idx != -1) {
            notifyItemChanged(idx);
        } else if (position >= 0 && position < messages.size()) {
            notifyItemChanged(position);
        }
    }

    public static File resolveLocalFile(Context context, String path) {
        return ChatFileHelper.resolveLocalFile(context, path);
    }

    public static void openFile(Context context, String filePath) {
        openFile(context, filePath, null);
    }

    public static void openFile(Context context, String filePath, String fallbackFileName) {
        ChatFileHelper.openOrInstallChatFile(context, filePath, fallbackFileName);
    }

    class IncomingViewHolder extends RecyclerView.ViewHolder {
        TextView tvDateHeader;
        TextView tvMessageText;
        LinearLayout layoutChecklistContainer;
        TextView tvMessageTime;
        ImageView ivMessageImage;
        TextView tvMessageReaction;
        View layoutMessageReaction;
        ImageView ivReactionAvatar;
        View layoutIncomingBubble;
        View layoutIncomingMessageBlock;
        View layoutUnreadHeader;
        View layoutMessageTimeContainer;
        ImageView ivRichBadgeIn;
        WebView wvRichMessage;
        View layoutLinkPreview;
        View layoutMessageProgress;
        com.messenger.prime.PrimeWaterLoadingView pbMessageProgress;
        TextView tvMessageProgressPercent;
        ImageButton btnCancelMessageSending;
        View layoutVoiceContainer;
        ImageButton btnVoicePlayPause;
        VoiceMessageItemView voiceWaveform;
        TextView tvVoiceDuration;
        View layoutMusicContainer;
        View layoutMessageActions;
        TextView btnReactHeart;
        TextView btnReactFire;
        TextView btnReactLike;
        ImageButton btnReplyMsgAction;
        View layoutQuotedReply;
        ImageView ivQuotedThumb;
        TextView tvQuotedSender;
        TextView tvQuotedText;

        View layoutMediaContainer;
        View layoutSingleMedia;
        View layoutGridMedia;
        View layoutSliderMedia;
        ViewPager2 vpMediaSlider;
        TextView tvSliderIndicator;
        ImageView ivVideoPlayBadge;
        TextView tvVideoDuration;
        com.messenger.prime.TextureVideoView videoMessagePreview;
        View layoutFileContainer;
        ImageView ivFileIcon;
        TextView tvFileName;
        TextView tvFileSize;
        ImageButton btnFileDownload;
        View layoutDownloadProgress;
        com.messenger.prime.PrimeWaterLoadingView pbDownloadProgress;
        TextView tvDownloadPercent;
        ImageButton btnCancelDownload;
        View layoutSelectionCircle;
        ImageView ivSelectionCheck;
        View layoutStickerPackTag;
        TextView tvStickerPackTag;
        final BubbleViewRefs refs;
        final float[] lastTouchRaw = new float[2];
        int lastTouchedAttachmentIndex = -1;
        ChatMessage boundMessage;
        int boundPosition = RecyclerView.NO_POSITION;
        final GestureDetector doubleTapDetector;

        IncomingViewHolder(@NonNull View itemView) {
            super(itemView);
            this.refs = new BubbleViewRefs(itemView);
            layoutSelectionCircle = itemView.findViewById(R.id.layoutSelectionCircle);
            ivSelectionCheck = itemView.findViewById(R.id.ivSelectionCheck);
            tvDateHeader = itemView.findViewById(R.id.tvDateHeader);
            tvMessageText = itemView.findViewById(R.id.tvMessageText);
            layoutChecklistContainer = itemView.findViewById(R.id.layoutChecklistContainer);
            tvMessageTime = itemView.findViewById(R.id.tvMessageTime);
            ivMessageImage = itemView.findViewById(R.id.ivMessageImage);
            layoutMessageReaction = itemView.findViewById(R.id.layoutMessageReaction);
            ivReactionAvatar = itemView.findViewById(R.id.ivReactionAvatar);
            tvMessageReaction = itemView.findViewById(R.id.tvMessageReaction);
            layoutIncomingBubble = itemView.findViewById(R.id.layoutIncomingBubble);
            layoutIncomingMessageBlock = itemView.findViewById(R.id.layoutIncomingMessageBlock);
            layoutUnreadHeader = itemView.findViewById(R.id.layoutUnreadHeader);
            layoutMessageTimeContainer = itemView.findViewById(R.id.layoutMessageTimeContainer);
            ivRichBadgeIn = itemView.findViewById(R.id.ivRichBadgeIn);
            wvRichMessage = itemView.findViewById(R.id.wvRichMessage);
            layoutLinkPreview = itemView.findViewById(R.id.layoutLinkPreview);
            layoutMessageProgress = itemView.findViewById(R.id.layoutMessageProgress);
            pbMessageProgress = itemView.findViewById(R.id.pbMessageProgress);
            tvMessageProgressPercent = itemView.findViewById(R.id.tvMessageProgressPercent);
            btnCancelMessageSending = itemView.findViewById(R.id.btnCancelMessageSending);
            layoutVoiceContainer = itemView.findViewById(R.id.layoutVoiceContainer);
            btnVoicePlayPause = itemView.findViewById(R.id.btnVoicePlayPause);
            voiceWaveform = itemView.findViewById(R.id.voiceWaveform);
            tvVoiceDuration = itemView.findViewById(R.id.tvVoiceDuration);
            layoutMusicContainer = itemView.findViewById(R.id.layoutMusicContainer);
            layoutMessageActions = itemView.findViewById(R.id.layoutMessageActions);
            btnReactHeart = itemView.findViewById(R.id.btnReactHeart);
            btnReactFire = itemView.findViewById(R.id.btnReactFire);
            btnReactLike = itemView.findViewById(R.id.btnReactLike);
            btnReplyMsgAction = itemView.findViewById(R.id.btnReplyMsgAction);
            layoutQuotedReply = itemView.findViewById(R.id.layoutQuotedReply);
            ivQuotedThumb = itemView.findViewById(R.id.ivQuotedThumb);
            tvQuotedSender = itemView.findViewById(R.id.tvQuotedSender);
            tvQuotedText = itemView.findViewById(R.id.tvQuotedText);

            layoutMediaContainer = itemView.findViewById(R.id.layoutMediaContainer);
            layoutSingleMedia = itemView.findViewById(R.id.layoutSingleMedia);
            layoutGridMedia = itemView.findViewById(R.id.layoutGridMedia);
            layoutSliderMedia = itemView.findViewById(R.id.layoutSliderMedia);
            vpMediaSlider = itemView.findViewById(R.id.vpMediaSlider);
            tvSliderIndicator = itemView.findViewById(R.id.tvSliderIndicator);
            ivVideoPlayBadge = itemView.findViewById(R.id.ivVideoPlayBadge);
            tvVideoDuration = itemView.findViewById(R.id.tvVideoDuration);
            videoMessagePreview = itemView.findViewById(R.id.videoMessagePreview);
            layoutFileContainer = itemView.findViewById(R.id.layoutFileContainer);
            ivFileIcon = itemView.findViewById(R.id.ivFileIcon);
            tvFileName = itemView.findViewById(R.id.tvFileName);
            tvFileSize = itemView.findViewById(R.id.tvFileSize);
            btnFileDownload = itemView.findViewById(R.id.btnFileDownload);
            layoutDownloadProgress = itemView.findViewById(R.id.layoutDownloadProgress);
            pbDownloadProgress = itemView.findViewById(R.id.pbDownloadProgress);
            tvDownloadPercent = itemView.findViewById(R.id.tvDownloadPercent);
            btnCancelDownload = itemView.findViewById(R.id.btnCancelDownload);
            layoutStickerPackTag = itemView.findViewById(R.id.layoutStickerPackTag);
            tvStickerPackTag = itemView.findViewById(R.id.tvStickerPackTag);

            doubleTapDetector = new GestureDetector(itemView.getContext(), new GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onDoubleTap(@NonNull MotionEvent e) {
                    if (isConnectionActive && !isNotesChat() && actionListener != null && boundMessage != null && boundPosition != RecyclerView.NO_POSITION) {
                        actionListener.onQuickReaction(boundMessage, "❤️", boundPosition);
                        View bubble = layoutIncomingBubble != null ? layoutIncomingBubble : itemView;
                        ChatAnimationHelper.spawnReactionBurst(bubble, "❤️");
                        ChatAnimationHelper.animateBubbleSpring(bubble);
                        return true;
                    }
                    return false;
                }
            });

            View.OnTouchListener touchTracker = (v, event) -> {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    lastTouchRaw[0] = event.getRawX();
                    lastTouchRaw[1] = event.getRawY();
                    lastTouchedAttachmentIndex = resolveAttachmentIndexAtScreenPoint(this, event.getRawX(), event.getRawY());
                }
                doubleTapDetector.onTouchEvent(event);
                return false;
            };

            itemView.setOnTouchListener(touchTracker);
            if (layoutIncomingBubble != null) {
                layoutIncomingBubble.setOnTouchListener(touchTracker);
            }
        }

        void bind(
                ChatMessage message,
                boolean showDateHeader,
                ChatBubbleStyleManager.GroupPosition groupPos,
                OnMessageLongClickListener listener,
                int position
        ) {
            this.boundMessage = message;
            this.boundPosition = position;
            Context ctx = itemView.getContext();
            ensureAppearanceCache(ctx);

            if (layoutUnreadHeader != null) {
                layoutUnreadHeader.setVisibility(message.isFirstUnread() ? View.VISIBLE : View.GONE);
            }

            bindDateHeader(itemView, refs, tvDateHeader, showDateHeader, message.getTimestamp());

            if (layoutQuotedReply != null) {
                if (message.isReply()) {
                    layoutQuotedReply.setVisibility(View.VISIBLE);
                    float quoteR = Math.max(8f * cachedDensity, Math.min(14f * cachedDensity, cachedBubbleRadiusPx - 4f * cachedDensity));
                    applyCardSurfaceWithStroke(
                            layoutQuotedReply,
                            cachedIncomingCardBg,
                            cachedIncomingCardStroke,
                            cachedDensity,
                            quoteR
                    );
                    if (layoutQuotedReply instanceof ViewGroup && ((ViewGroup) layoutQuotedReply).getChildCount() > 0) {
                        ((ViewGroup) layoutQuotedReply).getChildAt(0).setBackgroundColor(cachedAccentColor);
                    }
                    bindQuotedAttachmentThumb(ctx, ivQuotedThumb, message);
                    if (tvQuotedSender != null) {
                        tvQuotedSender.setText(message.getReplyToSender());
                        tvQuotedSender.setTextColor(cachedAccentColor);
                    }
                    if (tvQuotedText != null) {
                        String qText = message.getReplyToText();
                        if (qText != null && (qText.startsWith("VIDEO_NOTE:") || qText.startsWith("vn_"))) {
                            qText = "Видеосообщение";
                        }
                        tvQuotedText.setText(qText != null && !qText.isEmpty() ? qText : "Вложение");
                        tvQuotedText.setTextColor(cachedIncomingTextSecondary);
                    }
                    layoutQuotedReply.setOnClickListener(v -> {
                        if (isMultiSelectionMode) {
                            toggleMessageSelection(message);
                            return;
                        }
                        if (actionListener != null && message.getReplyToMessageId() != null) {
                            actionListener.onJumpToMessage(
                                message.getReplyToMessageId(),
                                message.getReplyToText(),
                                message.getReplyToAttachmentIndex()
                            );
                        }
                    });
                } else {
                    if (ivQuotedThumb != null) ivQuotedThumb.setVisibility(View.GONE);
                    layoutQuotedReply.setVisibility(View.GONE);
                }
            }

            String text = message.getText();
            boolean isVideoNote = message.isVideoNote();
            boolean isSticker = message.isSticker();
            if (isVideoNote) {
                bindVideoNoteMessage(itemView, refs, layoutSelectionCircle, ivSelectionCheck, null, message, false, position);
            } else if (!isSticker) {
                resetBubbleForNormalMessage(itemView, refs, ivMessageImage, videoMessagePreview, false, groupPos);
                if (layoutIncomingBubble != null) {
                    layoutIncomingBubble.setElevation(0f);
                }
            }

            if (message.isRichFormatted() && !isSticker && !isVideoNote) {
                updateLayoutParamsIfChanged(layoutIncomingBubble, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START);
                updateLayoutParamsIfChanged(layoutIncomingMessageBlock, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, -1);
            }

            bindMessageAttachments(
                refs, message, position,
                layoutMediaContainer, ivMessageImage, videoMessagePreview, ivVideoPlayBadge, tvVideoDuration,
                layoutFileContainer, ivFileIcon, tvFileName, tvFileSize,
                btnFileDownload, layoutDownloadProgress, pbDownloadProgress, tvDownloadPercent, btnCancelDownload
            );

            if (layoutStickerPackTag != null) {
                layoutStickerPackTag.setVisibility(View.GONE);
            }

            if (isSticker) {
                final String fPackName = message.getStickerPackName() != null ? message.getStickerPackName() : "";
                final String fPackId = message.getStickerPackId();
                View.OnClickListener stickerOpener = v -> {
                    if (isMultiSelectionMode) {
                        toggleMessageSelection(message);
                        return;
                    }
                    if (stickerPackClickListener != null && ((fPackId != null && !fPackId.isEmpty()) || !fPackName.isEmpty())) {
                        stickerPackClickListener.onStickerPackClicked(fPackId, fPackName);
                    }
                };
                if (layoutIncomingBubble != null) {
                    layoutIncomingBubble.setTag(R.id.tag_bubble_style_key, null);
                    layoutIncomingBubble.setBackgroundColor(Color.TRANSPARENT);
                    layoutIncomingBubble.setElevation(0f);
                    layoutIncomingBubble.setPadding(0, 0, 0, 0);
                    updateLayoutParamsIfChanged(layoutIncomingBubble, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START);
                    layoutIncomingBubble.setOnClickListener(stickerOpener);
                }
                if (layoutIncomingMessageBlock instanceof LinearLayout) {
                    updateLayoutParamsIfChanged(layoutIncomingMessageBlock, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START);
                    ((LinearLayout) layoutIncomingMessageBlock).setGravity(Gravity.START);
                }
                if (layoutMediaContainer != null) {
                    updateLayoutParamsIfChanged(
                            layoutMediaContainer,
                            layoutMediaContainer.getLayoutParams() != null ? layoutMediaContainer.getLayoutParams().width : ViewGroup.LayoutParams.WRAP_CONTENT,
                            layoutMediaContainer.getLayoutParams() != null ? layoutMediaContainer.getLayoutParams().height : ViewGroup.LayoutParams.WRAP_CONTENT,
                            Gravity.START
                    );
                }
            }

            View layoutFileContainerForWidth = layoutFileContainer;
            View layoutMusicContainerForWidth = refs.layoutMusicContainer;
            View layoutVoiceContainerForWidth = refs.layoutVoiceContainer;
            int attachmentConstraintWidthPx = (isSticker || isVideoNote)
                    ? -1
                    : getActiveAttachmentWidthPx(ctx, layoutMediaContainer, layoutFileContainerForWidth, layoutMusicContainerForWidth, layoutVoiceContainerForWidth);

            if (hasDisplayableMessageText(message)) {
                if (ivRichBadgeIn != null) {
                    ivRichBadgeIn.setVisibility(message.isRichFormatted() ? View.VISIBLE : View.GONE);
                    ivRichBadgeIn.setImageTintList(ColorStateList.valueOf(cachedIncomingTextSecondary));
                }

                if (message.isRichFormatted()) {
                    tvMessageText.setVisibility(View.GONE);
                    if (layoutChecklistContainer != null) layoutChecklistContainer.setVisibility(View.GONE);
                    if (wvRichMessage != null) {
                        wvRichMessage.setVisibility(View.VISIBLE);
                        wvRichMessage.getSettings().setJavaScriptEnabled(false);
                        wvRichMessage.setOnTouchListener((v, event) -> {
                            if (event.getActionMasked() == MotionEvent.ACTION_DOWN || event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                                v.getParent().requestDisallowInterceptTouchEvent(true);
                            } else if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                                v.getParent().requestDisallowInterceptTouchEvent(false);
                            }
                            if (isMultiSelectionMode) {
                                if (event.getAction() == MotionEvent.ACTION_UP) {
                                    toggleMessageSelection(message);
                                }
                                return true;
                            }
                            return false;
                        });
                        wvRichMessage.setOnLongClickListener(v -> {
                            if (!isMultiSelectionMode) {
                                showMessageContextMenu(v, message, position, lastTouchRaw[0], lastTouchRaw[1]);
                            } else {
                                handleMultiModeLongPress(v, message, position);
                            }
                            return true;
                        });

                        String htmlContent = message.getCleanText();
                        String textColor = cachedIsDark ? "#F1F5F9" : "#1E293B";
                        String linkColor = cachedIsDark ? "#38BDF8" : "#0284C7";
                        String tableBg = cachedIsDark ? "rgba(30, 41, 59, 0.6)" : "rgba(241, 245, 249, 0.8)";
                        String thBg = cachedIsDark ? "rgba(51, 65, 85, 0.8)" : "rgba(226, 232, 240, 0.9)";
                        String borderColor = cachedIsDark ? "rgba(71, 85, 105, 0.6)" : "rgba(203, 213, 225, 0.8)";

                        String css = "<style>body { margin: 0; padding: 0; font-family: sans-serif; font-size: " + cachedBubbleConfig.getTextSizeSp() + "px; color: " + textColor + "; background-color: transparent; line-height: 1.45; word-wrap: break-word; }" +
                            "h1, h2, h3, h4 { margin: 4px 0; font-weight: 600; line-height: 1.3; } " +
                            "h1 { font-size: 1.35em; } h2 { font-size: 1.2em; } h3 { font-size: 1.1em; } h4 { font-size: 1.0em; } " +
                            "p, div { margin: 2px 0; } " +
                            "ul, ol { margin: 4px 0; padding-left: 20px; } " +
                            "blockquote { border-left: 3px solid " + linkColor + "; margin: 6px 0; padding: 4px 10px; background-color: " + tableBg + "; border-radius: 0 8px 8px 0; opacity: 0.92; } " +
                            "pre { background-color: " + tableBg + "; padding: 8px 10px; border-radius: 8px; border: 1px solid " + borderColor + "; overflow-x: auto; font-family: monospace; font-size: 0.9em; white-space: pre-wrap; margin: 6px 0; } " +
                            "code { font-family: monospace; font-size: 0.9em; background-color: " + tableBg + "; padding: 1px 4px; border-radius: 4px; } " +
                            "img { max-width: 100%; height: auto; border-radius: 8px; margin: 4px 0; } " +
                            "table { width: 100%; border-collapse: collapse; margin: 8px 0; background-color: " + tableBg + "; border-radius: 6px; overflow: hidden; } " +
                            "th, td { border: 1px solid " + borderColor + "; padding: 6px; text-align: left; color: " + textColor + "; } th { background-color: " + thBg + "; font-weight: bold; } " +
                            "a { color: " + linkColor + "; text-decoration: underline; }</style>";
                        String fullHtml = "<html><head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">" + css + "</head><body>" + htmlContent + "</body></html>";
                        wvRichMessage.loadDataWithBaseURL("file:///android_asset/", fullHtml, "text/html", "UTF-8", null);
                        wvRichMessage.setBackgroundColor(0x00000000);
                    }
                } else {
                    if (wvRichMessage != null && wvRichMessage.getVisibility() == View.VISIBLE) {
                        wvRichMessage.setVisibility(View.GONE);
                        wvRichMessage.loadUrl("about:blank");
                    }
                    String cleanText = message.getCleanText();
                    NotesHelper.ParsedChecklist checklist = NotesHelper.parseChecklist(cleanText);
                    if (checklist != null && layoutChecklistContainer != null) {
                        tvMessageText.setVisibility(View.GONE);
                        bindChecklistView(layoutChecklistContainer, message, checklist, position, false, itemView, lastTouchRaw, attachmentConstraintWidthPx);
                        if (layoutLinkPreview != null) layoutLinkPreview.setVisibility(View.GONE);
                    } else {
                        if (layoutChecklistContainer != null) layoutChecklistContainer.setVisibility(View.GONE);
                        tvMessageText.setVisibility(View.VISIBLE);
                        tvMessageText.setTextSize(TypedValue.COMPLEX_UNIT_SP, cachedBubbleConfig.getTextSizeSp());
                        tvMessageText.setTextColor(cachedIncomingTextPrimary);
                        applyAttachmentWidthConstraints(itemView, refs, tvMessageText, ctx, attachmentConstraintWidthPx);
                        bindTextWithHashtags(tvMessageText, cleanText, false);
                        tvMessageText.setPadding((int) (6 * cachedDensity), (int) (4 * cachedDensity), (int) (6 * cachedDensity), (int) (2 * cachedDensity));
                        tvMessageText.setMovementMethod(com.messenger.prime.browser.AppBrowserMovementMethod.getInstance());
                        tvMessageText.setTextIsSelectable(!isMultiSelectionMode);
                        setupCustomTextSelectionActionMode(itemView, tvMessageText, message, position);
                        bindLinkPreview(itemView, refs, text, message, attachmentConstraintWidthPx);
                        tvMessageText.setOnClickListener(v -> {
                            if (SystemClock.uptimeMillis() - lastHashtagClickMs < 350L) {
                                return;
                            }
                            if (isMultiSelectionMode) {
                                toggleMessageSelection(message);
                            } else if (!tvMessageText.hasSelection()) {
                                showMessageContextMenu(v, message, position, lastTouchRaw[0], lastTouchRaw[1]);
                            }
                        });
                        tvMessageText.setOnLongClickListener(v -> {
                            if (isMultiSelectionMode) {
                                handleMultiModeLongPress(v, message, position);
                                return true;
                            }
                            return false;
                        });
                    }
                }
            } else {
                tvMessageText.setVisibility(View.GONE);
                applyAttachmentWidthConstraints(itemView, refs, tvMessageText, ctx, attachmentConstraintWidthPx);
                if (layoutChecklistContainer != null) layoutChecklistContainer.setVisibility(View.GONE);
                if (wvRichMessage != null && wvRichMessage.getVisibility() == View.VISIBLE) {
                    wvRichMessage.setVisibility(View.GONE);
                    wvRichMessage.loadUrl("about:blank");
                }
                if (layoutLinkPreview != null) layoutLinkPreview.setVisibility(View.GONE);
            }

            boolean hasMediaOnly = layoutMediaContainer != null
                    && layoutMediaContainer.getVisibility() == View.VISIBLE
                    && isFramelessMediaOnly(message);
            tvMessageTime.setText(hasMediaOnly ? formatMediaOverlayTimeText(message, layoutMediaContainer) : formatTime(message));
            if (layoutMessageTimeContainer != null) {
                layoutMessageTimeContainer.setVisibility(isVideoNote ? View.GONE : View.VISIBLE);
                if (isSticker) {
                    resetTimeContainerLayout(layoutMessageTimeContainer);
                    layoutMessageTimeContainer.setBackgroundResource(R.drawable.bg_date_bubble);
                    int padH = (int) (7 * cachedDensity);
                    int padV = (int) (2 * cachedDensity);
                    layoutMessageTimeContainer.setPadding(padH, padV, padH, padV);
                    tvMessageTime.setTextColor(Color.parseColor("#F8FAFC"));
                } else if (hasMediaOnly) {
                    bindAdaptiveMediaTimeOverlay(layoutMessageTimeContainer, tvMessageTime, null, message);
                } else {
                    resetTimeContainerLayout(layoutMessageTimeContainer);
                    if (layoutMessageTimeContainer.getBackground() != null) {
                        layoutMessageTimeContainer.setBackground(null);
                    }
                    layoutMessageTimeContainer.setPadding(0, 0, 0, 0);
                    tvMessageTime.setTextColor(cachedIncomingTextSecondary);
                }
            } else {
                tvMessageTime.setVisibility(isVideoNote ? View.GONE : View.VISIBLE);
                tvMessageTime.setTextColor(isSticker ? Color.parseColor("#F8FAFC") : cachedIncomingTextSecondary);
            }

            if (layoutMessageReaction instanceof LinearLayout) {
                bindReactions((LinearLayout) layoutMessageReaction, message, position);
            }

            if (layoutMessageActions != null) {
                layoutMessageActions.setVisibility(View.GONE);
            }

            boolean isSelected = isSelectedInMultiMode(message);

            if (layoutSelectionCircle != null) {
                if (isMultiSelectionMode) {
                    layoutSelectionCircle.setVisibility(View.VISIBLE);
                    if (ivSelectionCheck != null) {
                        if (isSelected) {
                            ivSelectionCheck.setBackgroundResource(R.drawable.bg_circular_mode_active);
                            ivSelectionCheck.setImageResource(R.drawable.ic_done);
                            ivSelectionCheck.setAlpha(1.0f);
                            ivSelectionCheck.setScaleX(1.0f);
                            ivSelectionCheck.setScaleY(1.0f);
                        } else {
                            ivSelectionCheck.setBackgroundResource(R.drawable.bg_circular_mode_idle);
                            ivSelectionCheck.setImageDrawable(null);
                            ivSelectionCheck.setAlpha(0.6f);
                            ivSelectionCheck.setScaleX(1.0f);
                            ivSelectionCheck.setScaleY(1.0f);
                        }
                    }
                } else {
                    layoutSelectionCircle.setVisibility(View.GONE);
                }
            }

            itemView.setAlpha(isSelected ? 0.85f : 1.0f);

            View.OnClickListener bubbleClickListener = v -> {
                if (isMultiSelectionMode) {
                    toggleMessageSelection(message);
                } else {
                    showMessageContextMenu(v, message, position, lastTouchRaw[0], lastTouchRaw[1], lastTouchedAttachmentIndex);
                }
            };

            if (layoutIncomingBubble != null && !isSticker) {
                layoutIncomingBubble.setOnClickListener(bubbleClickListener);
            }

            itemView.setOnClickListener(bubbleClickListener);
            itemView.setOnLongClickListener(v -> {
                if (isMultiSelectionMode) {
                    handleMultiModeLongPress(v, message, position);
                } else {
                    showMessageContextMenu(v, message, position, lastTouchRaw[0], lastTouchRaw[1], lastTouchedAttachmentIndex);
                }
                return true;
            });
        }
    }

    class OutgoingViewHolder extends RecyclerView.ViewHolder {
        TextView tvDateHeader;
        TextView tvMessageText;
        LinearLayout layoutChecklistContainer;
        TextView tvMessageTime;
        ImageView ivMessageImage;
        ImageView ivMessageStatus;
        ImageView ivVideoNoteStatusBadge;
        TextView tvMessageReaction;
        View layoutMessageReaction;
        ImageView ivReactionAvatar;
        View layoutOutgoingBubble;
        View layoutOutgoingMessageBlock;
        View layoutMessageTimeContainer;
        ImageView ivRichBadgeOut;
        WebView wvRichMessage;
        View layoutLinkPreview;
        View layoutMessageProgress;
        com.messenger.prime.PrimeWaterLoadingView pbMessageProgress;
        TextView tvMessageProgressPercent;
        ImageButton btnCancelMessageSending;
        View layoutVoiceContainer;
        ImageButton btnVoicePlayPause;
        VoiceMessageItemView voiceWaveform;
        TextView tvVoiceDuration;
        View layoutMusicContainer;
        View layoutMessageActions;
        TextView btnReactHeart;
        TextView btnReactFire;
        TextView btnReactLike;
        ImageButton btnReplyMsgAction;
        ImageButton btnEditMsgAction;
        ImageButton btnDeleteMsgAction;
        View layoutQuotedReply;
        ImageView ivQuotedThumb;
        TextView tvQuotedSender;
        TextView tvQuotedText;

        View layoutMediaContainer;
        View layoutSingleMedia;
        View layoutGridMedia;
        View layoutSliderMedia;
        ViewPager2 vpMediaSlider;
        TextView tvSliderIndicator;
        ImageView ivVideoPlayBadge;
        TextView tvVideoDuration;
        com.messenger.prime.TextureVideoView videoMessagePreview;
        View layoutFileContainer;
        ImageView ivFileIcon;
        TextView tvFileName;
        TextView tvFileSize;
        ImageButton btnFileDownload;
        View layoutDownloadProgress;
        com.messenger.prime.PrimeWaterLoadingView pbDownloadProgress;
        TextView tvDownloadPercent;
        ImageButton btnCancelDownload;
        View layoutSelectionCircle;
        ImageView ivSelectionCheck;
        View layoutStickerPackTag;
        TextView tvStickerPackTag;
        final BubbleViewRefs refs;
        final float[] lastTouchRaw = new float[2];
        int lastTouchedAttachmentIndex = -1;
        ChatMessage boundMessage;
        int boundPosition = RecyclerView.NO_POSITION;
        final GestureDetector doubleTapDetector;

        OutgoingViewHolder(@NonNull View itemView) {
            super(itemView);
            this.refs = new BubbleViewRefs(itemView);
            layoutSelectionCircle = itemView.findViewById(R.id.layoutSelectionCircle);
            ivSelectionCheck = itemView.findViewById(R.id.ivSelectionCheck);
            tvDateHeader = itemView.findViewById(R.id.tvDateHeader);
            tvMessageText = itemView.findViewById(R.id.tvMessageText);
            layoutChecklistContainer = itemView.findViewById(R.id.layoutChecklistContainer);
            tvMessageTime = itemView.findViewById(R.id.tvMessageTime);
            ivMessageImage = itemView.findViewById(R.id.ivMessageImage);
            ivMessageStatus = itemView.findViewById(R.id.ivMessageStatus);
            ivVideoNoteStatusBadge = itemView.findViewById(R.id.ivVideoNoteStatusBadge);
            tvMessageReaction = itemView.findViewById(R.id.tvMessageReaction);
            layoutMessageReaction = itemView.findViewById(R.id.layoutMessageReaction);
            ivReactionAvatar = itemView.findViewById(R.id.ivReactionAvatar);
            layoutOutgoingBubble = itemView.findViewById(R.id.layoutOutgoingBubble);
            layoutOutgoingMessageBlock = itemView.findViewById(R.id.layoutOutgoingMessageBlock);
            layoutMessageTimeContainer = itemView.findViewById(R.id.layoutMessageTimeContainer);
            ivRichBadgeOut = itemView.findViewById(R.id.ivRichBadgeOut);
            wvRichMessage = itemView.findViewById(R.id.wvRichMessage);
            layoutLinkPreview = itemView.findViewById(R.id.layoutLinkPreview);
            layoutMessageProgress = itemView.findViewById(R.id.layoutMessageProgress);
            pbMessageProgress = itemView.findViewById(R.id.pbMessageProgress);
            tvMessageProgressPercent = itemView.findViewById(R.id.tvMessageProgressPercent);
            btnCancelMessageSending = itemView.findViewById(R.id.btnCancelMessageSending);
            layoutVoiceContainer = itemView.findViewById(R.id.layoutVoiceContainer);
            btnVoicePlayPause = itemView.findViewById(R.id.btnVoicePlayPause);
            voiceWaveform = itemView.findViewById(R.id.voiceWaveform);
            tvVoiceDuration = itemView.findViewById(R.id.tvVoiceDuration);
            layoutMusicContainer = itemView.findViewById(R.id.layoutMusicContainer);
            layoutMessageActions = itemView.findViewById(R.id.layoutMessageActions);
            btnReactHeart = itemView.findViewById(R.id.btnReactHeart);
            btnReactFire = itemView.findViewById(R.id.btnReactFire);
            btnReactLike = itemView.findViewById(R.id.btnReactLike);
            btnReplyMsgAction = itemView.findViewById(R.id.btnReplyMsgAction);
            btnEditMsgAction = itemView.findViewById(R.id.btnEditMsgAction);
            btnDeleteMsgAction = itemView.findViewById(R.id.btnDeleteMsgAction);
            layoutQuotedReply = itemView.findViewById(R.id.layoutQuotedReply);
            ivQuotedThumb = itemView.findViewById(R.id.ivQuotedThumb);
            tvQuotedSender = itemView.findViewById(R.id.tvQuotedSender);
            tvQuotedText = itemView.findViewById(R.id.tvQuotedText);

            layoutMediaContainer = itemView.findViewById(R.id.layoutMediaContainer);
            layoutSingleMedia = itemView.findViewById(R.id.layoutSingleMedia);
            layoutGridMedia = itemView.findViewById(R.id.layoutGridMedia);
            layoutSliderMedia = itemView.findViewById(R.id.layoutSliderMedia);
            vpMediaSlider = itemView.findViewById(R.id.vpMediaSlider);
            tvSliderIndicator = itemView.findViewById(R.id.tvSliderIndicator);
            ivVideoPlayBadge = itemView.findViewById(R.id.ivVideoPlayBadge);
            tvVideoDuration = itemView.findViewById(R.id.tvVideoDuration);
            videoMessagePreview = itemView.findViewById(R.id.videoMessagePreview);
            layoutFileContainer = itemView.findViewById(R.id.layoutFileContainer);
            ivFileIcon = itemView.findViewById(R.id.ivFileIcon);
            tvFileName = itemView.findViewById(R.id.tvFileName);
            tvFileSize = itemView.findViewById(R.id.tvFileSize);
            btnFileDownload = itemView.findViewById(R.id.btnFileDownload);
            layoutDownloadProgress = itemView.findViewById(R.id.layoutDownloadProgress);
            pbDownloadProgress = itemView.findViewById(R.id.pbDownloadProgress);
            tvDownloadPercent = itemView.findViewById(R.id.tvDownloadPercent);
            btnCancelDownload = itemView.findViewById(R.id.btnCancelDownload);
            layoutStickerPackTag = itemView.findViewById(R.id.layoutStickerPackTag);
            tvStickerPackTag = itemView.findViewById(R.id.tvStickerPackTag);

            doubleTapDetector = new GestureDetector(itemView.getContext(), new GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onDoubleTap(@NonNull MotionEvent e) {
                    if (isConnectionActive && !isNotesChat() && actionListener != null && boundMessage != null && boundPosition != RecyclerView.NO_POSITION) {
                        actionListener.onQuickReaction(boundMessage, "❤️", boundPosition);
                        View bubble = layoutOutgoingBubble != null ? layoutOutgoingBubble : itemView;
                        ChatAnimationHelper.spawnReactionBurst(bubble, "❤️");
                        ChatAnimationHelper.animateBubbleSpring(bubble);
                        return true;
                    }
                    return false;
                }
            });

            View.OnTouchListener touchTracker = (v, event) -> {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    lastTouchRaw[0] = event.getRawX();
                    lastTouchRaw[1] = event.getRawY();
                    lastTouchedAttachmentIndex = resolveAttachmentIndexAtScreenPoint(this, event.getRawX(), event.getRawY());
                }
                doubleTapDetector.onTouchEvent(event);
                return false;
            };

            itemView.setOnTouchListener(touchTracker);
            if (layoutOutgoingBubble != null) {
                layoutOutgoingBubble.setOnTouchListener(touchTracker);
            }
        }

        void bind(
                ChatMessage message,
                boolean showDateHeader,
                ChatBubbleStyleManager.GroupPosition groupPos,
                OnMessageLongClickListener listener,
                int position
        ) {
            this.boundMessage = message;
            this.boundPosition = position;
            Context ctx = itemView.getContext();
            ensureAppearanceCache(ctx);

            bindDateHeader(itemView, refs, tvDateHeader, showDateHeader, message.getTimestamp());

            if (layoutQuotedReply != null) {
                if (message.isReply()) {
                    layoutQuotedReply.setVisibility(View.VISIBLE);
                    float quoteR = Math.max(8f * cachedDensity, Math.min(14f * cachedDensity, cachedBubbleRadiusPx - 4f * cachedDensity));
                    int quoteAccent = (cachedOutgoingPalette != null)
                            ? cachedOutgoingPalette.getAccentHighlight()
                            : cachedOnAccentColor;
                    applyCardSurfaceWithStroke(
                            layoutQuotedReply,
                            cachedOnAccentOverlay,
                            cachedOutgoingCardStroke,
                            cachedDensity,
                            quoteR
                    );
                    if (layoutQuotedReply instanceof ViewGroup && ((ViewGroup) layoutQuotedReply).getChildCount() > 0) {
                        ((ViewGroup) layoutQuotedReply).getChildAt(0).setBackgroundColor(quoteAccent);
                    }
                    bindQuotedAttachmentThumb(ctx, ivQuotedThumb, message);
                    if (tvQuotedSender != null) {
                        tvQuotedSender.setText(message.getReplyToSender());
                        tvQuotedSender.setTextColor(quoteAccent);
                    }
                    if (tvQuotedText != null) {
                        String qText = message.getReplyToText();
                        if (qText != null && (qText.startsWith("VIDEO_NOTE:") || qText.startsWith("vn_"))) {
                            qText = "Видеосообщение";
                        }
                        tvQuotedText.setText(qText != null && !qText.isEmpty() ? qText : "Вложение");
                        tvQuotedText.setTextColor(cachedOnAccentSecondary);
                    }
                    layoutQuotedReply.setOnClickListener(v -> {
                        if (isMultiSelectionMode) {
                            toggleMessageSelection(message);
                            return;
                        }
                        if (actionListener != null && message.getReplyToMessageId() != null) {
                            actionListener.onJumpToMessage(
                                message.getReplyToMessageId(),
                                message.getReplyToText(),
                                message.getReplyToAttachmentIndex()
                            );
                        }
                    });
                } else {
                    if (ivQuotedThumb != null) ivQuotedThumb.setVisibility(View.GONE);
                    layoutQuotedReply.setVisibility(View.GONE);
                }
            }

            String text = message.getText();
            boolean isVideoNoteOutgoing = message.isVideoNote();
            boolean isSticker = message.isSticker();
            if (isVideoNoteOutgoing) {
                bindVideoNoteMessage(itemView, refs, layoutSelectionCircle, ivSelectionCheck, ivMessageStatus, message, true, position);
            } else if (!isSticker) {
                resetBubbleForNormalMessage(itemView, refs, ivMessageImage, videoMessagePreview, true, groupPos);
                if (layoutOutgoingBubble != null) {
                    layoutOutgoingBubble.setElevation(0f);
                }
            }

            if (message.isRichFormatted() && !isSticker && !isVideoNoteOutgoing) {
                updateLayoutParamsIfChanged(layoutOutgoingBubble, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END);
                updateLayoutParamsIfChanged(layoutOutgoingMessageBlock, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, -1);
            }

            bindMessageAttachments(
                refs, message, position,
                layoutMediaContainer, ivMessageImage, videoMessagePreview, ivVideoPlayBadge, tvVideoDuration,
                layoutFileContainer, ivFileIcon, tvFileName, tvFileSize,
                btnFileDownload, layoutDownloadProgress, pbDownloadProgress, tvDownloadPercent, btnCancelDownload
            );

            if (layoutStickerPackTag != null) {
                layoutStickerPackTag.setVisibility(View.GONE);
            }

            if (isSticker) {
                final String fPackName = message.getStickerPackName() != null ? message.getStickerPackName() : "";
                final String fPackId = message.getStickerPackId();
                View.OnClickListener stickerOpener = v -> {
                    if (isMultiSelectionMode) {
                        toggleMessageSelection(message);
                        return;
                    }
                    if (stickerPackClickListener != null && ((fPackId != null && !fPackId.isEmpty()) || !fPackName.isEmpty())) {
                        stickerPackClickListener.onStickerPackClicked(fPackId, fPackName);
                    }
                };
                if (layoutOutgoingBubble != null) {
                    layoutOutgoingBubble.setTag(R.id.tag_bubble_style_key, null);
                    layoutOutgoingBubble.setBackgroundColor(Color.TRANSPARENT);
                    layoutOutgoingBubble.setElevation(0f);
                    layoutOutgoingBubble.setPadding(0, 0, 0, 0);
                    updateLayoutParamsIfChanged(layoutOutgoingBubble, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END);
                    layoutOutgoingBubble.setOnClickListener(stickerOpener);
                }
                if (layoutOutgoingMessageBlock instanceof LinearLayout) {
                    updateLayoutParamsIfChanged(layoutOutgoingMessageBlock, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END);
                    ((LinearLayout) layoutOutgoingMessageBlock).setGravity(Gravity.END);
                }
                if (layoutMediaContainer != null) {
                    updateLayoutParamsIfChanged(
                            layoutMediaContainer,
                            layoutMediaContainer.getLayoutParams() != null ? layoutMediaContainer.getLayoutParams().width : ViewGroup.LayoutParams.WRAP_CONTENT,
                            layoutMediaContainer.getLayoutParams() != null ? layoutMediaContainer.getLayoutParams().height : ViewGroup.LayoutParams.WRAP_CONTENT,
                            Gravity.END
                    );
                }
            }

            View layoutFileContainerForWidth = layoutFileContainer;
            View layoutMusicContainerForWidth = refs.layoutMusicContainer;
            View layoutVoiceContainerForWidth = refs.layoutVoiceContainer;
            int attachmentConstraintWidthPx = (isSticker || isVideoNoteOutgoing)
                    ? -1
                    : getActiveAttachmentWidthPx(ctx, layoutMediaContainer, layoutFileContainerForWidth, layoutMusicContainerForWidth, layoutVoiceContainerForWidth);

            if (hasDisplayableMessageText(message)) {
                if (ivRichBadgeOut != null) {
                    ivRichBadgeOut.setVisibility(message.isRichFormatted() ? View.VISIBLE : View.GONE);
                    ivRichBadgeOut.setImageTintList(ColorStateList.valueOf(cachedOnAccentSecondary));
                }

                if (message.isRichFormatted()) {
                    tvMessageText.setVisibility(View.GONE);
                    if (layoutChecklistContainer != null) layoutChecklistContainer.setVisibility(View.GONE);
                    if (wvRichMessage != null) {
                        wvRichMessage.setVisibility(View.VISIBLE);
                        wvRichMessage.getSettings().setJavaScriptEnabled(false);
                        wvRichMessage.setOnTouchListener((v, event) -> {
                            if (event.getActionMasked() == MotionEvent.ACTION_DOWN || event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                                v.getParent().requestDisallowInterceptTouchEvent(true);
                            } else if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                                v.getParent().requestDisallowInterceptTouchEvent(false);
                            }
                            if (isMultiSelectionMode) {
                                if (event.getAction() == MotionEvent.ACTION_UP) {
                                    toggleMessageSelection(message);
                                }
                                return true;
                            }
                            return false;
                        });
                        wvRichMessage.setOnLongClickListener(v -> {
                            if (!isMultiSelectionMode) {
                                showMessageContextMenu(v, message, position, lastTouchRaw[0], lastTouchRaw[1]);
                            } else {
                                handleMultiModeLongPress(v, message, position);
                            }
                            return true;
                        });

                        String htmlContent = message.getCleanText();
                        String textColor = String.format(Locale.US, "#%06X", (0xFFFFFF & cachedOnAccentColor));
                        String linkColor = textColor;
                        boolean darkOnAccent = cachedOnAccentColor != Color.WHITE;
                        String tableBg = darkOnAccent ? "rgba(15, 23, 42, 0.08)" : "rgba(255, 255, 255, 0.15)";
                        String thBg = darkOnAccent ? "rgba(15, 23, 42, 0.16)" : "rgba(255, 255, 255, 0.25)";
                        String borderColor = darkOnAccent ? "rgba(15, 23, 42, 0.24)" : "rgba(255, 255, 255, 0.35)";

                        String css = "<style>body { margin: 0; padding: 0; font-family: sans-serif; font-size: " + cachedBubbleConfig.getTextSizeSp() + "px; color: " + textColor + "; background-color: transparent; line-height: 1.45; word-wrap: break-word; }" +
                            "h1, h2, h3, h4 { margin: 4px 0; font-weight: 600; line-height: 1.3; } " +
                            "h1 { font-size: 1.35em; } h2 { font-size: 1.2em; } h3 { font-size: 1.1em; } h4 { font-size: 1.0em; } " +
                            "p, div { margin: 2px 0; } " +
                            "ul, ol { margin: 4px 0; padding-left: 20px; } " +
                            "blockquote { border-left: 3px solid " + borderColor + "; margin: 6px 0; padding: 4px 10px; background-color: " + tableBg + "; border-radius: 0 8px 8px 0; } " +
                            "pre { background-color: " + tableBg + "; padding: 8px 10px; border-radius: 8px; border: 1px solid " + borderColor + "; overflow-x: auto; font-family: monospace; font-size: 0.9em; white-space: pre-wrap; margin: 6px 0; } " +
                            "code { font-family: monospace; font-size: 0.9em; background-color: " + tableBg + "; padding: 1px 4px; border-radius: 4px; } " +
                            "img { max-width: 100%; height: auto; border-radius: 8px; margin: 4px 0; } " +
                            "table { width: 100%; border-collapse: collapse; margin: 8px 0; background-color: " + tableBg + "; border-radius: 6px; overflow: hidden; } " +
                            "th, td { border: 1px solid " + borderColor + "; padding: 6px; text-align: left; color: " + textColor + "; } th { background-color: " + thBg + "; font-weight: bold; } " +
                            "a { color: " + linkColor + "; text-decoration: underline; }</style>";
                        String fullHtml = "<html><head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">" + css + "</head><body>" + htmlContent + "</body></html>";
                        wvRichMessage.loadDataWithBaseURL("file:///android_asset/", fullHtml, "text/html", "UTF-8", null);
                        wvRichMessage.setBackgroundColor(0x00000000);
                    }
                } else {
                    if (wvRichMessage != null && wvRichMessage.getVisibility() == View.VISIBLE) {
                        wvRichMessage.setVisibility(View.GONE);
                        wvRichMessage.loadUrl("about:blank");
                    }
                    String cleanText = message.getCleanText();
                    NotesHelper.ParsedChecklist checklist = NotesHelper.parseChecklist(cleanText);
                    if (checklist != null && layoutChecklistContainer != null) {
                        tvMessageText.setVisibility(View.GONE);
                        bindChecklistView(layoutChecklistContainer, message, checklist, position, true, itemView, lastTouchRaw, attachmentConstraintWidthPx);
                        if (layoutLinkPreview != null) layoutLinkPreview.setVisibility(View.GONE);
                    } else {
                        if (layoutChecklistContainer != null) layoutChecklistContainer.setVisibility(View.GONE);
                        tvMessageText.setVisibility(View.VISIBLE);
                        tvMessageText.setTextSize(TypedValue.COMPLEX_UNIT_SP, cachedBubbleConfig.getTextSizeSp());
                        tvMessageText.setTextColor(cachedOnAccentColor);
                        applyAttachmentWidthConstraints(itemView, refs, tvMessageText, ctx, attachmentConstraintWidthPx);
                        bindTextWithHashtags(tvMessageText, cleanText, true);
                        tvMessageText.setPadding((int) (6 * cachedDensity), (int) (4 * cachedDensity), (int) (6 * cachedDensity), (int) (2 * cachedDensity));
                        tvMessageText.setMovementMethod(com.messenger.prime.browser.AppBrowserMovementMethod.getInstance());
                        tvMessageText.setTextIsSelectable(!isMultiSelectionMode);
                        setupCustomTextSelectionActionMode(itemView, tvMessageText, message, position);
                        bindLinkPreview(itemView, refs, text, message, attachmentConstraintWidthPx);
                        tvMessageText.setOnClickListener(v -> {
                            if (SystemClock.uptimeMillis() - lastHashtagClickMs < 350L) {
                                return;
                            }
                            if (isMultiSelectionMode) {
                                toggleMessageSelection(message);
                            } else if (!tvMessageText.hasSelection()) {
                                showMessageContextMenu(v, message, position, lastTouchRaw[0], lastTouchRaw[1]);
                            }
                        });
                        tvMessageText.setOnLongClickListener(v -> {
                            if (isMultiSelectionMode) {
                                handleMultiModeLongPress(v, message, position);
                                return true;
                            }
                            return false;
                        });
                    }
                }
            } else {
                tvMessageText.setVisibility(View.GONE);
                applyAttachmentWidthConstraints(itemView, refs, tvMessageText, ctx, attachmentConstraintWidthPx);
                if (layoutChecklistContainer != null) layoutChecklistContainer.setVisibility(View.GONE);
                if (wvRichMessage != null && wvRichMessage.getVisibility() == View.VISIBLE) {
                    wvRichMessage.setVisibility(View.GONE);
                    wvRichMessage.loadUrl("about:blank");
                }
                if (layoutLinkPreview != null) layoutLinkPreview.setVisibility(View.GONE);
            }

            boolean hasMediaOnly = layoutMediaContainer != null
                    && layoutMediaContainer.getVisibility() == View.VISIBLE
                    && isFramelessMediaOnly(message);
            tvMessageTime.setText(hasMediaOnly ? formatMediaOverlayTimeText(message, layoutMediaContainer) : formatTime(message));
            if (layoutMessageTimeContainer != null) {
                layoutMessageTimeContainer.setVisibility(isVideoNoteOutgoing ? View.GONE : View.VISIBLE);
                if (isSticker) {
                    resetTimeContainerLayout(layoutMessageTimeContainer);
                    layoutMessageTimeContainer.setBackgroundResource(R.drawable.bg_date_bubble);
                    int padH = (int) (7 * cachedDensity);
                    int padV = (int) (2 * cachedDensity);
                    layoutMessageTimeContainer.setPadding(padH, padV, padH, padV);
                    tvMessageTime.setTextColor(Color.parseColor("#F8FAFC"));
                } else if (hasMediaOnly) {
                    bindAdaptiveMediaTimeOverlay(layoutMessageTimeContainer, tvMessageTime, ivMessageStatus, message);
                } else {
                    resetTimeContainerLayout(layoutMessageTimeContainer);
                    if (layoutMessageTimeContainer.getBackground() != null) {
                        layoutMessageTimeContainer.setBackground(null);
                    }
                    layoutMessageTimeContainer.setPadding(0, 0, 0, 0);
                    tvMessageTime.setTextColor(cachedOnAccentSecondary);
                }
            } else {
                tvMessageTime.setVisibility(isVideoNoteOutgoing ? View.GONE : View.VISIBLE);
                tvMessageTime.setTextColor(isSticker ? Color.parseColor("#F8FAFC") : cachedOnAccentSecondary);
            }

            if (layoutMessageReaction instanceof LinearLayout) {
                bindReactions((LinearLayout) layoutMessageReaction, message, position);
            }

            if (ivMessageStatus != null) {
                bindMessageStatusIcon(ivMessageStatus, message, position, true, isSticker || hasMediaOnly);
                if (hasMediaOnly) {
                    String mediaPath = getPrimaryMediaPathForOverlay(message);
                    Boolean cachedBright = (mediaPath != null) ? mediaBottomRightBrightCache.get(mediaPath) : null;
                    if (cachedBright != null && cachedBright && message.getMessageStatus() != MessageStatus.READ) {
                        ivMessageStatus.setImageTintList(ColorStateList.valueOf(Color.parseColor("#0F172A")));
                    }
                }
            }

            if (layoutMessageProgress != null) {
                if (message.getMessageStatus() == MessageStatus.SENDING && message.getSendingProgress() > 0 && message.getSendingProgress() < 100) {
                    layoutMessageProgress.setVisibility(View.VISIBLE);
                    if (pbMessageProgress != null) pbMessageProgress.setProgress(message.getSendingProgress());
                    if (tvMessageProgressPercent != null) {
                        tvMessageProgressPercent.setText(message.getSendingProgress() + "%");
                        tvMessageProgressPercent.setTextColor(cachedOnAccentColor);
                    }
                    if (btnCancelMessageSending != null) {
                        btnCancelMessageSending.setImageTintList(ColorStateList.valueOf(cachedOnAccentColor));
                        btnCancelMessageSending.setOnClickListener(v -> {
                            if (actionListener != null) {
                                actionListener.onCancelSending(message, position);
                            }
                        });
                    }
                } else {
                    layoutMessageProgress.setVisibility(View.GONE);
                }
            }

            if (layoutMessageActions != null) {
                layoutMessageActions.setVisibility(View.GONE);
            }

            boolean isSelected = isSelectedInMultiMode(message);

            if (layoutSelectionCircle != null) {
                if (isMultiSelectionMode) {
                    layoutSelectionCircle.setVisibility(View.VISIBLE);
                    if (ivSelectionCheck != null) {
                        if (isSelected) {
                            ivSelectionCheck.setBackgroundResource(R.drawable.bg_circular_mode_active);
                            ivSelectionCheck.setImageResource(R.drawable.ic_done);
                            ivSelectionCheck.setAlpha(1.0f);
                            ivSelectionCheck.setScaleX(1.0f);
                            ivSelectionCheck.setScaleY(1.0f);
                        } else {
                            ivSelectionCheck.setBackgroundResource(R.drawable.bg_circular_mode_idle);
                            ivSelectionCheck.setImageDrawable(null);
                            ivSelectionCheck.setAlpha(0.6f);
                            ivSelectionCheck.setScaleX(1.0f);
                            ivSelectionCheck.setScaleY(1.0f);
                        }
                    }
                } else {
                    layoutSelectionCircle.setVisibility(View.GONE);
                }
            }

            itemView.setAlpha(isSelected ? 0.85f : 1.0f);

            View.OnClickListener bubbleClickListener = v -> {
                if (isMultiSelectionMode) {
                    toggleMessageSelection(message);
                } else {
                    showMessageContextMenu(v, message, position, lastTouchRaw[0], lastTouchRaw[1], lastTouchedAttachmentIndex);
                }
            };

            if (layoutOutgoingBubble != null && !isSticker) {
                layoutOutgoingBubble.setOnClickListener(bubbleClickListener);
            }

            itemView.setOnClickListener(bubbleClickListener);
            itemView.setOnLongClickListener(v -> {
                if (isMultiSelectionMode) {
                    handleMultiModeLongPress(v, message, position);
                } else {
                    showMessageContextMenu(v, message, position, lastTouchRaw[0], lastTouchRaw[1], lastTouchedAttachmentIndex);
                }
                return true;
            });
        }
    }

    private void bindQuotedAttachmentThumb(Context ctx, ImageView ivQuotedThumb, ChatMessage message) {
        if (ivQuotedThumb == null) return;
        int attIdx = message != null ? message.getReplyToAttachmentIndex() : -1;
        String replyMsgId = message != null ? message.getReplyToMessageId() : null;
        if (attIdx < 0 || replyMsgId == null || !isActivityValid(ctx)) {
            ivQuotedThumb.setVisibility(View.GONE);
            return;
        }
        ChatMessage targetMsg = findMessageById(replyMsgId);
        if (targetMsg == null) {
            ivQuotedThumb.setVisibility(View.GONE);
            return;
        }
        List<ChatMessage.MediaItem> targetItems = targetMsg.getMediaItems();
        String thumbPath = null;
        boolean thumbIsVideo = false;
        if (targetItems != null && attIdx < targetItems.size()) {
            ChatMessage.MediaItem mi = targetItems.get(attIdx);
            thumbPath = mi.path;
            thumbIsVideo = mi.isVideo;
        } else if (targetMsg.getImagePath() != null && !targetMsg.getImagePath().isEmpty() && !targetMsg.getImagePath().startsWith("MULTI:")) {
            thumbPath = targetMsg.getImagePath();
            thumbIsVideo = targetMsg.isVideo();
        }
        if (thumbPath == null || thumbPath.isEmpty()) {
            ivQuotedThumb.setVisibility(View.GONE);
            return;
        }
        ivQuotedThumb.setVisibility(View.VISIBLE);
        loadGridThumbnailIntoView(ctx, thumbPath, thumbIsVideo, ivQuotedThumb, 96, 96);
    }

    public int resolveAttachmentIndexAtScreenPoint(RecyclerView.ViewHolder holder, float rawX, float rawY) {
        if (holder == null) return -1;
        View mediaContainer = null;
        View gridMedia = null;
        View sliderMedia = null;
        ViewPager2 vpSlider = null;
        if (holder instanceof IncomingViewHolder) {
            IncomingViewHolder ivh = (IncomingViewHolder) holder;
            mediaContainer = ivh.layoutMediaContainer;
            gridMedia = ivh.layoutGridMedia;
            sliderMedia = ivh.layoutSliderMedia;
            vpSlider = ivh.vpMediaSlider;
        } else if (holder instanceof OutgoingViewHolder) {
            OutgoingViewHolder ovh = (OutgoingViewHolder) holder;
            mediaContainer = ovh.layoutMediaContainer;
            gridMedia = ovh.layoutGridMedia;
            sliderMedia = ovh.layoutSliderMedia;
            vpSlider = ovh.vpMediaSlider;
        }
        if (mediaContainer == null || mediaContainer.getVisibility() != View.VISIBLE) {
            return -1;
        }
        if (gridMedia instanceof AdaptiveMediaGridView && gridMedia.getVisibility() == View.VISIBLE) {
            int idx = ((AdaptiveMediaGridView) gridMedia).findTileIndexAtScreenPoint(rawX, rawY);
            if (idx >= 0) return idx;
        }
        if (sliderMedia != null && sliderMedia.getVisibility() == View.VISIBLE && vpSlider != null) {
            int[] loc = new int[2];
            sliderMedia.getLocationOnScreen(loc);
            if (rawX >= loc[0] && rawX <= loc[0] + sliderMedia.getWidth()
                    && rawY >= loc[1] && rawY <= loc[1] + sliderMedia.getHeight()) {
                return Math.max(0, vpSlider.getCurrentItem());
            }
        }
        return -1;
    }

    public boolean isPointInsideCollageSlider(RecyclerView.ViewHolder holder, float rawX, float rawY) {
        if (holder == null) return false;
        View sliderMedia = null;
        if (holder instanceof IncomingViewHolder) {
            sliderMedia = ((IncomingViewHolder) holder).layoutSliderMedia;
        } else if (holder instanceof OutgoingViewHolder) {
            sliderMedia = ((OutgoingViewHolder) holder).layoutSliderMedia;
        }
        if (sliderMedia != null && sliderMedia.getVisibility() == View.VISIBLE) {
            int[] loc = new int[2];
            sliderMedia.getLocationOnScreen(loc);
            return rawX >= loc[0] && rawX <= loc[0] + sliderMedia.getWidth()
                    && rawY >= loc[1] && rawY <= loc[1] + sliderMedia.getHeight();
        }
        return false;
    }

    public boolean isPointInsideMultiMedia(RecyclerView.ViewHolder holder, float rawX, float rawY) {
        if (holder == null) return false;
        View gridMedia = null;
        View sliderMedia = null;
        if (holder instanceof IncomingViewHolder) {
            IncomingViewHolder ivh = (IncomingViewHolder) holder;
            gridMedia = ivh.layoutGridMedia;
            sliderMedia = ivh.layoutSliderMedia;
        } else if (holder instanceof OutgoingViewHolder) {
            OutgoingViewHolder ovh = (OutgoingViewHolder) holder;
            gridMedia = ovh.layoutGridMedia;
            sliderMedia = ovh.layoutSliderMedia;
        }
        if (gridMedia != null && gridMedia.getVisibility() == View.VISIBLE) {
            int[] loc = new int[2];
            gridMedia.getLocationOnScreen(loc);
            if (rawX >= loc[0] && rawX <= loc[0] + gridMedia.getWidth()
                    && rawY >= loc[1] && rawY <= loc[1] + gridMedia.getHeight()) {
                return true;
            }
        }
        if (sliderMedia != null && sliderMedia.getVisibility() == View.VISIBLE) {
            int[] loc = new int[2];
            sliderMedia.getLocationOnScreen(loc);
            if (rawX >= loc[0] && rawX <= loc[0] + sliderMedia.getWidth()
                    && rawY >= loc[1] && rawY <= loc[1] + sliderMedia.getHeight()) {
                return true;
            }
        }
        return false;
    }

    public boolean isSelectedInMultiMode(ChatMessage message) {
        if (!isMultiSelectionMode || message == null || message.getMessageId() == null) return false;
        String id = message.getMessageId();
        return selectedMessageIds.contains(id) || hasSelectedAttachments(id);
    }

    private void showMessageContextMenu(View anchorView, ChatMessage message, int position, float touchRawX, float touchRawY) {
        showMessageContextMenu(anchorView, message, position, touchRawX, touchRawY, -1);
    }

    private void showMessageContextMenu(View anchorView, ChatMessage message, int position, float touchRawX, float touchRawY, int attachmentIndex) {
        if (anchorView == null || message == null) return;

        Context context = anchorView.getContext();
        View menuView = LayoutInflater.from(context).inflate(R.layout.layout_message_context_menu, null);

        eightbitlab.com.blurview.BlurView blurContextMenu = menuView.findViewById(R.id.blurContextMenu);
        if (blurContextMenu != null) {
            Activity act = getActivityFromContext(context);
            ViewGroup rootView = act != null ? act.findViewById(android.R.id.content) : null;
            if (rootView == null && act != null) rootView = (ViewGroup) act.getWindow().getDecorView();
            android.graphics.drawable.Drawable windowBg = act != null ? act.getWindow().getDecorView().getBackground() : null;
            int overlayColor = com.messenger.prime.BlurViewKt.getDefaultBlurOverlayColor(context);
            eightbitlab.com.blurview.BlurTarget target = com.messenger.prime.BlurViewKt.findBlurTargetForAnchor(anchorView, blurContextMenu, rootView);
            if (target != null) {
                com.messenger.prime.BlurViewKt.setupBlurTarget(blurContextMenu, target, 18f, overlayColor, windowBg);
            } else if (rootView != null) {
                com.messenger.prime.BlurViewKt.setupBlur(blurContextMenu, rootView, 18f, overlayColor, windowBg);
            }
        }

        PopupWindow popupWindow = new PopupWindow(
                menuView,
                (int) (250 * context.getResources().getDisplayMetrics().density),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true
        );

        popupWindow.setElevation(12f * context.getResources().getDisplayMetrics().density);
        popupWindow.setOutsideTouchable(true);
        popupWindow.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popupWindow.setOnDismissListener(() -> com.messenger.prime.BlurViewKt.setBlurAutoUpdateSafe(blurContextMenu, false));

        View layoutReactionsRow = menuView.findViewById(R.id.layoutReactionsRow);
        View btnMenuReply = menuView.findViewById(R.id.btnMenuReply);
        View btnMenuCopy = menuView.findViewById(R.id.btnMenuCopy);
        View btnMenuForward = menuView.findViewById(R.id.btnMenuForward);
        View btnMenuSave = menuView.findViewById(R.id.btnMenuSave);
        View btnMenuShare = menuView.findViewById(R.id.btnMenuShare);
        View btnMenuPin = menuView.findViewById(R.id.btnMenuPin);
        View btnMenuEdit = menuView.findViewById(R.id.btnMenuEdit);
        View btnMenuDelete = menuView.findViewById(R.id.btnMenuDelete);
        View btnMenuSelect = menuView.findViewById(R.id.btnMenuSelect);
        View btnMenuShowPinned = null;

        List<ChatMessage.MediaItem> ctxMediaItems = message.getMediaItems();
        final int ctxAttIdx = (attachmentIndex >= 0 && message.isMultiMedia() && ctxMediaItems != null && attachmentIndex < ctxMediaItems.size())
                ? attachmentIndex
                : -1;
        boolean hasSavableMedia = !message.isSticker() && (
                ctxAttIdx >= 0 ||
                message.getMessageType() == ChatMessage.MessageType.IMAGE ||
                message.getMessageType() == ChatMessage.MessageType.VIDEO ||
                message.isMultiMedia()
        );
        boolean hasShareableFileOrMedia = hasSavableMedia ||
                (message.getImagePath() != null && !message.getImagePath().isEmpty() && !message.isSticker());

        boolean effectiveConnected = isConnectionActive || isNotesChat();
        // Check connection status: when offline/disconnected, only Copy / Save / Share / Pin are available
        if (!effectiveConnected) {
            if (layoutReactionsRow != null) layoutReactionsRow.setVisibility(View.GONE);
            if (btnMenuReply != null) btnMenuReply.setVisibility(View.GONE);
            if (btnMenuForward != null) btnMenuForward.setVisibility(View.GONE);
            if (btnMenuSave != null) btnMenuSave.setVisibility(hasSavableMedia ? View.VISIBLE : View.GONE);
            if (btnMenuShare != null) btnMenuShare.setVisibility(hasShareableFileOrMedia ? View.VISIBLE : View.GONE);
            if (btnMenuPin != null) btnMenuPin.setVisibility(View.VISIBLE);
            if (btnMenuEdit != null) btnMenuEdit.setVisibility(View.GONE);
            if (btnMenuDelete != null) btnMenuDelete.setVisibility(View.GONE);
            if (btnMenuSelect != null) btnMenuSelect.setVisibility(View.GONE);
            if (btnMenuCopy != null) btnMenuCopy.setVisibility(View.VISIBLE);
        } else {
            // Online/Connected state (or Notes)
            if (layoutReactionsRow != null) layoutReactionsRow.setVisibility(isNotesChat() ? View.GONE : View.VISIBLE);
            if (btnMenuReply != null) btnMenuReply.setVisibility(View.VISIBLE);
            if (btnMenuCopy != null) btnMenuCopy.setVisibility(View.VISIBLE);
            if (btnMenuForward != null) btnMenuForward.setVisibility(View.VISIBLE);
            if (btnMenuSave != null) btnMenuSave.setVisibility(hasSavableMedia ? View.VISIBLE : View.GONE);
            if (btnMenuShare != null) btnMenuShare.setVisibility(hasShareableFileOrMedia ? View.VISIBLE : View.GONE);
            if (btnMenuPin != null) btnMenuPin.setVisibility(View.VISIBLE);
            if (btnMenuSelect != null) btnMenuSelect.setVisibility(View.VISIBLE);

            boolean isMyMessage = message.isOutgoing() || isNotesChat();
            boolean isEditableMessage = !message.isSticker()
                    && !message.isVideoNote()
                    && !message.isVoiceMessage()
                    && message.getMessageType() != ChatMessage.MessageType.VOICE;

            if (btnMenuEdit != null) {
                btnMenuEdit.setVisibility((isMyMessage && isEditableMessage) ? View.VISIBLE : View.GONE);
            }
            if (btnMenuDelete != null) {
                btnMenuDelete.setVisibility(isMyMessage ? View.VISIBLE : View.GONE);
            }
        }

        if (btnMenuSave != null && hasSavableMedia) {
            TextView tvSaveText = btnMenuSave.findViewById(R.id.tvMenuSaveText);
            if (tvSaveText != null) {
                if (ctxAttIdx >= 0 && ctxMediaItems != null) {
                    ChatMessage.MediaItem mi = ctxMediaItems.get(ctxAttIdx);
                    tvSaveText.setText("Сохранить · " + (mi.isVideo ? "Видео " : "Фото ") + (ctxAttIdx + 1));
                } else {
                    tvSaveText.setText("Сохранить в галерею");
                }
            }
            btnMenuSave.setOnClickListener(v -> {
                popupWindow.dismiss();
                if (actionListener != null) {
                    actionListener.onSaveAttachment(message, ctxAttIdx);
                }
            });
        }

        if (btnMenuShare != null && hasShareableFileOrMedia) {
            btnMenuShare.setOnClickListener(v -> {
                popupWindow.dismiss();
                if (actionListener != null) {
                    actionListener.onShareAttachment(message, ctxAttIdx);
                }
            });
        }

        if (isNotesChat()) {
            if (layoutReactionsRow != null) layoutReactionsRow.setVisibility(View.GONE);
        }

        // Setup Reactions listeners
        View.OnClickListener reactionClick = v -> {
            popupWindow.dismiss();
            if (actionListener != null) {
                String emoji = "👍";
                int id = v.getId();
                if (id == R.id.btnReactionThumbUp) emoji = "👍";
                else if (id == R.id.btnReactionHeart) emoji = "❤️";
                else if (id == R.id.btnReactionJoy) emoji = "😂";
                else if (id == R.id.btnReactionWow) emoji = "😮";
                else if (id == R.id.btnReactionSad) emoji = "😢";
                else if (id == R.id.btnReactionPray) emoji = "🙏";

                actionListener.onQuickReaction(message, emoji, position);
            }
        };

        View btnThumbUp = menuView.findViewById(R.id.btnReactionThumbUp);
        View btnHeart = menuView.findViewById(R.id.btnReactionHeart);
        View btnJoy = menuView.findViewById(R.id.btnReactionJoy);
        View btnWow = menuView.findViewById(R.id.btnReactionWow);
        View btnSad = menuView.findViewById(R.id.btnReactionSad);
        View btnPray = menuView.findViewById(R.id.btnReactionPray);
        View btnExpand = menuView.findViewById(R.id.btnExpandReactions);

        View[] menuBounceViews = new View[]{
                btnMenuReply, btnMenuCopy, btnMenuForward, btnMenuSave, btnMenuShare, btnMenuPin, btnMenuEdit, btnMenuDelete, btnMenuSelect,
                btnThumbUp, btnHeart, btnJoy, btnWow, btnSad, btnPray, btnExpand
        };
        for (View v : menuBounceViews) {
            if (v != null) {
                UIExtensionsKt.addBounceTouchEffect(v);
            }
        }

        if (btnThumbUp != null) btnThumbUp.setOnClickListener(reactionClick);
        if (btnHeart != null) btnHeart.setOnClickListener(reactionClick);
        if (btnJoy != null) btnJoy.setOnClickListener(reactionClick);
        if (btnWow != null) btnWow.setOnClickListener(reactionClick);
        if (btnSad != null) btnSad.setOnClickListener(reactionClick);
        if (btnPray != null) btnPray.setOnClickListener(reactionClick);

        View layoutExpandedReactionsContainer = menuView.findViewById(R.id.layoutExpandedReactionsContainer);
        GridLayout gridExpandedReactions = menuView.findViewById(R.id.gridExpandedReactions);

        if (btnExpand != null) {
            btnExpand.setRotation(0f); // При открытии меню иконка всегда "+" (0°)

            btnExpand.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);

                boolean isEmojisOpen = layoutExpandedReactionsContainer != null
                        && layoutExpandedReactionsContainer.getVisibility() == View.VISIBLE;

                if (isEmojisOpen) {
                    btnExpand.animate()
                            .rotation(0f)
                            .setDuration(150L)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .start();

                    layoutExpandedReactionsContainer.setVisibility(View.GONE);
                    gridExpandedReactions.setAlpha(0f);

                    View[] allButtons = new View[]{
                            btnMenuReply, btnMenuCopy, btnMenuForward, btnMenuSave, btnMenuShare, btnMenuPin,
                            btnMenuEdit, btnMenuDelete, btnMenuSelect, btnMenuShowPinned
                    };

                    for (View btn : allButtons) {
                        if (btn == null) continue;
                        boolean shouldShow = false;
                        if (btn == btnMenuSave) {
                            shouldShow = hasSavableMedia;
                        } else if (btn == btnMenuShare) {
                            shouldShow = hasShareableFileOrMedia;
                        } else if (!(isConnectionActive || isNotesChat())) {
                            shouldShow = (btn == btnMenuCopy || btn == btnMenuPin);
                        } else {
                            if (btn == btnMenuReply || btn == btnMenuCopy || btn == btnMenuForward || btn == btnMenuPin || btn == btnMenuSelect) {
                                shouldShow = true;
                            } else if (btn == btnMenuEdit) {
                                boolean isMyMessage = message.isOutgoing() || isNotesChat();
                                boolean isEditableMessage = !message.isSticker()
                                        && !message.isVideoNote()
                                        && !message.isVoiceMessage()
                                        && message.getMessageType() != ChatMessage.MessageType.VOICE;
                                shouldShow = isMyMessage && isEditableMessage;
                            } else if (btn == btnMenuDelete) {
                                shouldShow = message.isOutgoing() || isNotesChat();
                            }
                        }
                        if (shouldShow) {
                            btn.setVisibility(View.VISIBLE);
                            btn.setAlpha(0f);
                            btn.animate().alpha(1.0f).setDuration(130L).start();
                        } else {
                            btn.setVisibility(View.GONE);
                        }
                    }

                } else {
                    btnExpand.animate()
                            .rotation(135f)
                            .setDuration(150L)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .start();

                    if (layoutExpandedReactionsContainer != null && gridExpandedReactions != null) {
                        View[] menuButtons = new View[]{
                                btnMenuReply, btnMenuCopy, btnMenuForward, btnMenuSave, btnMenuShare, btnMenuPin,
                                btnMenuEdit, btnMenuDelete, btnMenuSelect, btnMenuShowPinned
                        };

                        for (View btn : menuButtons) {
                            if (btn != null) {
                                btn.animate().cancel();
                                btn.setVisibility(View.GONE);
                            }
                        }

                        gridExpandedReactions.removeAllViews();
                        float density = context.getResources().getDisplayMetrics().density;
                        int sizePx = (int) (36 * density);

                        String[] emojiList = new String[]{
                                "❤️", "🔥", "👍", "👎", "😂", "😮", "😢", "🙏", "👏", "🎉",
                                "💯", "🥰", "🤩", "🥳", "🤡", "💩", "😡", "🤯", "😱", "🥺",
                                "⚡", "🌟", "😴", "🤮", "🤝", "🤖", "🎃", "👑", "🎯", "🚀",
                                "💔", "👀", "🙈", "😜", "😎", "🤔", "🤫", "🙄", "🫠", "💀"
                        };

                        for (String emoji : emojiList) {
                            TextView tv = new TextView(context);
                            tv.setText(emoji);
                            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
                            tv.setGravity(Gravity.CENTER);
                            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sizePx, sizePx);
                            tv.setLayoutParams(lp);
                            tv.setBackgroundResource(R.drawable.bg_emoji_chip);
                            tv.setFocusable(true);
                            tv.setClickable(true);

                            tv.setOnClickListener(emojiView -> {
                                emojiView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                                menuView.animate()
                                        .scaleX(0.92f)
                                        .scaleY(0.92f)
                                        .alpha(0f)
                                        .setDuration(120L)
                                        .withEndAction(popupWindow::dismiss)
                                        .start();

                                if (actionListener != null) {
                                    actionListener.onQuickReaction(message, emoji, position);
                                }
                            });

                            gridExpandedReactions.addView(tv);
                        }

                        layoutExpandedReactionsContainer.setVisibility(View.VISIBLE);
                        gridExpandedReactions.setAlpha(0f);
                        gridExpandedReactions.animate()
                                .alpha(1.0f)
                                .setDuration(140L)
                                .setInterpolator(new FastOutSlowInInterpolator())
                                .start();
                    } else {
                        popupWindow.dismiss();
                        if (actionListener != null) {
                            actionListener.onExpandReactions(message, anchorView, position);
                        }
                    }
                }
            });
        }

        // Setup Item Listeners
        if (btnMenuReply != null) {
            List<ChatMessage.MediaItem> msgMedia = message.getMediaItems();
            final int effectiveAttIndex = (attachmentIndex >= 0 && message.isMultiMedia() && msgMedia != null && attachmentIndex < msgMedia.size())
                    ? attachmentIndex
                    : -1;
            TextView tvMenuReplyText = menuView.findViewById(R.id.tvMenuReplyText);
            if (tvMenuReplyText != null) {
                if (effectiveAttIndex >= 0) {
                    ChatMessage.MediaItem mi = msgMedia.get(effectiveAttIndex);
                    String kind = mi.isVideo ? "Видео" : "Фото";
                    tvMenuReplyText.setText("Ответить · " + kind + " " + (effectiveAttIndex + 1));
                } else {
                    tvMenuReplyText.setText("Ответить");
                }
            }
            btnMenuReply.setOnClickListener(v -> {
                popupWindow.dismiss();
                if (actionListener != null) {
                    if (effectiveAttIndex >= 0) {
                        actionListener.onReplyToAttachment(message, effectiveAttIndex, position);
                    } else {
                        actionListener.onReplyMessage(message, position);
                    }
                }
            });
        }

        if (btnMenuCopy != null) {
            btnMenuCopy.setOnClickListener(v -> {
                popupWindow.dismiss();
                String copyText = message.isRichFormatted()
                        ? NotesHelper.stripFormattingTags(message.getText())
                        : message.getText();
                if (copyText == null || copyText.isEmpty()) {
                    if (ctxAttIdx >= 0 && ctxMediaItems != null) {
                        copyText = ctxMediaItems.get(ctxAttIdx).path;
                    } else {
                        copyText = message.getImagePath() != null ? message.getImagePath() : "";
                    }
                }
                if (copyText != null && !copyText.isEmpty()) {
                    ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard != null) {
                        ClipData clip = ClipData.newPlainText("chat_message", copyText);
                        clipboard.setPrimaryClip(clip);
                        Activity act = getActivityFromContext(context);
                        if (act != null) {
                            PrimeNotification.INSTANCE.show(act, "Сообщение скопировано", null);
                        }
                    }
                }
            });
        }

        if (btnMenuForward != null) {
            btnMenuForward.setOnClickListener(v -> {
                popupWindow.dismiss();
                if (actionListener != null) {
                    if (ctxAttIdx >= 0 && ctxMediaItems != null) {
                        ChatMessage.MediaItem only = ctxMediaItems.get(ctxAttIdx);
                        ChatMessage singleProj = new ChatMessage("", message.getTime(), message.getSenderLogin(), message.isOutgoing(), null, message.getTimestamp(), only.path, message.getMessageId());
                        singleProj.setMessageType(only.isVideo ? ChatMessage.MessageType.VIDEO : ChatMessage.MessageType.IMAGE);
                        singleProj.setVideoDuration(only.durationStr);
                        actionListener.onForwardMessage(singleProj, position);
                    } else {
                        actionListener.onForwardMessage(message, position);
                    }
                }
            });
        }

        if (btnMenuPin != null) {
            ImageView ivPinIcon = btnMenuPin.findViewById(R.id.ivMenuPinIcon);
            TextView tvPinText = btnMenuPin.findViewById(R.id.tvMenuPinText);
            String chatUser = (targetUsername != null && !targetUsername.trim().isEmpty()) ? targetUsername : localUsername;
            boolean isPinned = ChatHistoryManager.isMessagePinned(context, chatUser, message.getMessageId())
                    || (localUsername != null && ChatHistoryManager.isMessagePinned(context, localUsername, message.getMessageId()));
            if (tvPinText != null) {
                tvPinText.setText(isPinned ? "Открепить" : "Закрепить");
            }
            if (ivPinIcon != null) {
                ivPinIcon.setImageResource(isPinned ? R.drawable.ic_unpin : R.drawable.ic_pin);
            }
            btnMenuPin.setOnClickListener(v -> {
                popupWindow.dismiss();
                if (actionListener != null) {
                    if (isPinned) {
                        actionListener.onUnpinMessage(message, position);
                    } else {
                        actionListener.onPinMessage(message, position);
                    }
                }
            });
        }

        if (btnMenuShowPinned != null) {
            String chatUser = (targetUsername != null && !targetUsername.trim().isEmpty()) ? targetUsername : localUsername;
            boolean isBarHidden = ChatHistoryManager.isPinnedBarHidden(context, chatUser, null);
            boolean hasPinnedMessages = !ChatHistoryManager.getPinnedMessages(context, chatUser, null).isEmpty();

            if (isBarHidden && hasPinnedMessages) {
                btnMenuShowPinned.setVisibility(View.VISIBLE);
                btnMenuShowPinned.setOnClickListener(v -> {
                    popupWindow.dismiss();
                    if (actionListener != null) {
                        actionListener.onShowPinnedBar();
                    }
                });
            } else {
                btnMenuShowPinned.setVisibility(View.GONE);
            }
        }

        if (btnMenuEdit != null) {
            btnMenuEdit.setOnClickListener(v -> {
                popupWindow.dismiss();
                if (actionListener != null) {
                    actionListener.onEditMessage(message, position);
                }
            });
        }

        if (btnMenuDelete != null) {
            btnMenuDelete.setOnClickListener(v -> {
                popupWindow.dismiss();
                if (actionListener != null) {
                    actionListener.onDeleteMessage(message, position);
                }
            });
        }

        if (btnMenuSelect != null) {
            btnMenuSelect.setOnClickListener(v -> {
                popupWindow.dismiss();
                setMultiSelectionMode(true);
                if (attachmentIndex >= 0 && message.isMultiMedia()) {
                    toggleAttachmentSelection(message, attachmentIndex);
                } else {
                    toggleMessageSelection(message);
                }
                if (actionListener != null) {
                    actionListener.onSelectMessage(message, position);
                }
            });
        }

        // Anchor & Position calculation from touch point
        menuView.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int menuWidth = menuView.getMeasuredWidth();
        int menuHeight = menuView.getMeasuredHeight();

        int[] location = new int[2];
        anchorView.getLocationOnScreen(location);

        int screenWidth = context.getResources().getDisplayMetrics().widthPixels;
        int screenHeight = context.getResources().getDisplayMetrics().heightPixels;

        float touchX = touchRawX > 0 ? touchRawX : (location[0] + anchorView.getWidth() / 2f);
        float touchY = touchRawY > 0 ? touchRawY : (location[1] + anchorView.getHeight() / 2f);

        int x = (int) (touchX - menuWidth / 2f);
        x = Math.max(16, Math.min(x, screenWidth - menuWidth - 16));

        boolean showAbove = touchY > (screenHeight * 0.55f);

        int y;
        if (showAbove) {
            y = (int) (touchY - menuHeight - (8 * context.getResources().getDisplayMetrics().density));
            if (y < (60 * context.getResources().getDisplayMetrics().density)) {
                y = (int) (touchY + (8 * context.getResources().getDisplayMetrics().density));
            }
        } else {
            y = (int) (touchY + (8 * context.getResources().getDisplayMetrics().density));
            if (y + menuHeight > screenHeight - (60 * context.getResources().getDisplayMetrics().density)) {
                y = (int) (touchY - menuHeight - (8 * context.getResources().getDisplayMetrics().density));
            }
        }

        // Set expansion pivot to exact touch position relative to menu
        float pivotX = Math.max(0f, Math.min(touchX - x, (float) menuWidth));
        float pivotY = (y < touchY) ? (float) menuHeight : 0f;

        menuView.setPivotX(pivotX);
        menuView.setPivotY(pivotY);

        menuView.setScaleX(0.9f);
        menuView.setScaleY(0.9f);
        menuView.setAlpha(0f);

        popupWindow.showAtLocation(anchorView, Gravity.NO_GRAVITY, x, Math.max(80, y));
        if (blurContextMenu != null) {
            blurContextMenu.post(() -> {
                if (popupWindow.isShowing()) {
                    com.messenger.prime.BlurViewKt.setBlurAutoUpdateSafe(blurContextMenu, true);
                    blurContextMenu.invalidate();
                }
            });
        }

        menuView.animate()
                .scaleX(1.0f)
                .scaleY(1.0f)
                .alpha(1.0f)
                .setDuration(150)
                .setInterpolator(new FastOutSlowInInterpolator())
                .start();
    }

    private void setupCustomTextSelectionActionMode(View itemView, TextView textView, ChatMessage message, int position) {
        if (textView == null || itemView == null) return;

        textView.setCustomSelectionActionModeCallback(new ActionMode.Callback() {
            private ActionMode activeMode = null;
            private PopupWindow activePopupWindow = null;
            private boolean isInternalDismiss = false;

            @Override
            public boolean onCreateActionMode(ActionMode mode, Menu menu) {
                activeMode = mode;
                menu.clear();
                return true;
            }

            @Override
            public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
                menu.clear();
                if (activePopupWindow != null && activePopupWindow.isShowing()) {
                    isInternalDismiss = true;
                    try { activePopupWindow.dismiss(); } catch (Exception ignored) {}
                    activePopupWindow = null;
                    isInternalDismiss = false;
                }

                Context context = textView.getContext();
                View menuView = LayoutInflater.from(context).inflate(R.layout.layout_text_selection_menu, null);

                eightbitlab.com.blurview.BlurView blurTextSelectionMenu = menuView.findViewById(R.id.blurTextSelectionMenu);
                if (blurTextSelectionMenu != null) {
                    Activity act = getActivityFromContext(context);
                    ViewGroup rootView = act != null ? act.findViewById(android.R.id.content) : null;
                    if (rootView == null && act != null) rootView = (ViewGroup) act.getWindow().getDecorView();
                    android.graphics.drawable.Drawable windowBg = act != null ? act.getWindow().getDecorView().getBackground() : null;
                    int overlayColor = com.messenger.prime.BlurViewKt.getDefaultBlurOverlayColor(context);
                    eightbitlab.com.blurview.BlurTarget target = com.messenger.prime.BlurViewKt.findBlurTargetForAnchor(textView, blurTextSelectionMenu, rootView);
                    if (target != null) {
                        com.messenger.prime.BlurViewKt.setupBlurTarget(blurTextSelectionMenu, target, 18f, overlayColor, windowBg);
                    } else if (rootView != null) {
                        com.messenger.prime.BlurViewKt.setupBlur(blurTextSelectionMenu, rootView, 18f, overlayColor, windowBg);
                    }
                }

                int menuWidth = (int) (230 * context.getResources().getDisplayMetrics().density);
                int menuHeight = (int) (90 * context.getResources().getDisplayMetrics().density);

                PopupWindow popupWindow = new PopupWindow(
                        menuView,
                        menuWidth,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        false
                );

                popupWindow.setElevation(12f * context.getResources().getDisplayMetrics().density);
                popupWindow.setOutsideTouchable(true);
                popupWindow.setTouchable(true);
                popupWindow.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

                activePopupWindow = popupWindow;

                popupWindow.setOnDismissListener(() -> {
                    com.messenger.prime.BlurViewKt.setBlurAutoUpdateSafe(blurTextSelectionMenu, false);
                    if (!isInternalDismiss) {
                        activePopupWindow = null;
                        if (activeMode != null) {
                            try { activeMode.finish(); } catch (Exception ignored) {}
                        }
                    }
                });

                View btnReply = menuView.findViewById(R.id.btnSelectionReply);
                View btnCopy = menuView.findViewById(R.id.btnSelectionCopy);

                if (btnReply != null) {
                    btnReply.setVisibility(View.VISIBLE);
                    btnReply.setOnClickListener(v -> {
                        String selectedText = getSelectedText(textView);
                        isInternalDismiss = true;
                        if (activePopupWindow != null) {
                            try { activePopupWindow.dismiss(); } catch (Exception ignored) {}
                            activePopupWindow = null;
                        }
                        if (activeMode != null) {
                            try { activeMode.finish(); } catch (Exception ignored) {}
                        }
                        isInternalDismiss = false;
                        if (!selectedText.isEmpty() && actionListener != null) {
                            actionListener.onReplyToSelectedText(message, selectedText, position);
                        }
                    });
                }

                if (btnCopy != null) {
                    btnCopy.setOnClickListener(v -> {
                        String selectedText = getSelectedText(textView);
                        isInternalDismiss = true;
                        if (activePopupWindow != null) {
                            try { activePopupWindow.dismiss(); } catch (Exception ignored) {}
                            activePopupWindow = null;
                        }
                        if (activeMode != null) {
                            try { activeMode.finish(); } catch (Exception ignored) {}
                        }
                        isInternalDismiss = false;
                        if (!selectedText.isEmpty()) {
                            ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                            if (clipboard != null) {
                                ClipData clip = ClipData.newPlainText("selected_text", selectedText);
                                clipboard.setPrimaryClip(clip);
                                Activity act = getActivityFromContext(context);
                                if (act != null) {
                                    PrimeNotification.INSTANCE.show(act, "Текст скопирован", null);
                                }
                            }
                        }
                    });
                }

                int[] location = new int[2];
                textView.getLocationOnScreen(location);

                int screenWidth = context.getResources().getDisplayMetrics().widthPixels;
                int screenHeight = context.getResources().getDisplayMetrics().heightPixels;

                float selectX = location[0] + textView.getWidth() / 2f;
                float selectY = location[1];

                android.text.Layout tvLayout = textView.getLayout();
                if (tvLayout != null) {
                    int selStart = textView.getSelectionStart();
                    if (selStart >= 0 && selStart <= textView.getText().length()) {
                        int line = tvLayout.getLineForOffset(Math.min(selStart, textView.getText().length()));
                        float lineTop = tvLayout.getLineTop(line);
                        float horizontal = tvLayout.getPrimaryHorizontal(Math.min(selStart, textView.getText().length()));

                        selectX = location[0] + textView.getCompoundPaddingLeft() + horizontal;
                        selectY = location[1] + textView.getCompoundPaddingTop() + lineTop;
                    }
                }

                int x = (int) (selectX - menuWidth / 2f);
                x = Math.max(16, Math.min(x, screenWidth - menuWidth - 16));

                boolean showAbove = selectY > (screenHeight * 0.45f);
                int y;
                if (showAbove) {
                    y = (int) (selectY - menuHeight - (10 * context.getResources().getDisplayMetrics().density));
                    if (y < (60 * context.getResources().getDisplayMetrics().density)) {
                        y = (int) (selectY + (32 * context.getResources().getDisplayMetrics().density));
                    }
                } else {
                    y = (int) (selectY + (32 * context.getResources().getDisplayMetrics().density));
                }

                if (textView.isAttachedToWindow()) {
                    try {
                        popupWindow.showAtLocation(textView, Gravity.NO_GRAVITY, x, Math.max(80, y));
                        if (blurTextSelectionMenu != null) {
                            blurTextSelectionMenu.post(() -> {
                                if (popupWindow.isShowing()) {
                                    com.messenger.prime.BlurViewKt.setBlurAutoUpdateSafe(blurTextSelectionMenu, true);
                                    blurTextSelectionMenu.invalidate();
                                }
                            });
                        }
                    } catch (Exception ignored) {}
                }

                return true;
            }

            @Override
            public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
                return false;
            }

            @Override
            public void onDestroyActionMode(ActionMode mode) {
                activeMode = null;
                if (activePopupWindow != null && activePopupWindow.isShowing()) {
                    isInternalDismiss = true;
                    try { activePopupWindow.dismiss(); } catch (Exception ignored) {}
                    activePopupWindow = null;
                    isInternalDismiss = false;
                }
                try {
                    CharSequence cs = textView.getText();
                    if (cs instanceof android.text.Spannable) {
                        android.text.Selection.removeSelection((android.text.Spannable) cs);
                    }
                } catch (Exception ignored) {}
            }
        });
    }

    private String getSelectedText(TextView textView) {
        if (textView == null) return "";
        int start = textView.getSelectionStart();
        int end = textView.getSelectionEnd();
        if (start < 0) start = 0;
        if (end < 0) end = 0;
        if (start > end) {
            int tmp = start;
            start = end;
            end = tmp;
        }
        CharSequence fullText = textView.getText();
        if (fullText != null && start < fullText.length() && end <= fullText.length() && start < end) {
            return fullText.subSequence(start, end).toString();
        }
        return "";
    }

    public void triggerHighlightAnimation(RecyclerView recyclerView, String messageId, String quotedText) {
        triggerHighlightAnimation(recyclerView, messageId, quotedText, -1);
    }

    public void triggerHighlightAnimation(RecyclerView recyclerView, String messageId, String quotedText, int attachmentIndex) {
        if (recyclerView == null || messageId == null) return;

        for (int i = 0; i < recyclerView.getChildCount(); i++) {
            View child = recyclerView.getChildAt(i);
            RecyclerView.ViewHolder holder = recyclerView.getChildViewHolder(child);
            int pos = holder.getAdapterPosition();
            if (pos >= 0 && pos < messages.size()) {
                ChatMessage msg = messages.get(pos);
                if (messageId.equals(msg.getMessageId())) {
                    if (attachmentIndex >= 0) {
                        AdaptiveMediaGridView gridMedia = child.findViewById(R.id.layoutGridMedia);
                        if (gridMedia != null && gridMedia.getVisibility() == View.VISIBLE && attachmentIndex < gridMedia.getActiveCount()) {
                            ensureAppearanceCache(recyclerView.getContext());
                            gridMedia.blinkTile(attachmentIndex, cachedAccentColor);
                            break;
                        }
                        View layoutSliderMedia = child.findViewById(R.id.layoutSliderMedia);
                        ViewPager2 vpSlider = child.findViewById(R.id.vpMediaSlider);
                        TextView tvSliderIndicator = child.findViewById(R.id.tvSliderIndicator);
                        if (layoutSliderMedia != null && layoutSliderMedia.getVisibility() == View.VISIBLE && vpSlider != null) {
                            RecyclerView.Adapter<?> ad = vpSlider.getAdapter();
                            int count = ad != null ? ad.getItemCount() : 0;
                            if (count > 0) {
                                int safeIdx = Math.max(0, Math.min(attachmentIndex, count - 1));
                                vpSlider.setCurrentItem(safeIdx, true);
                                if (tvSliderIndicator != null) {
                                    tvSliderIndicator.setText((safeIdx + 1) + " из " + count);
                                }
                                ensureAppearanceCache(recyclerView.getContext());
                                final int accent = cachedAccentColor;
                                vpSlider.postDelayed(() -> blinkSliderPage(vpSlider, layoutSliderMedia, safeIdx, accent), 240);
                                break;
                            }
                        }
                        View layoutSingleMedia = child.findViewById(R.id.layoutSingleMedia);
                        if (layoutSingleMedia != null && layoutSingleMedia.getVisibility() == View.VISIBLE) {
                            animateBubbleHighlight(layoutSingleMedia);
                            break;
                        }
                    }

                    TextView tvMessageText = child.findViewById(R.id.tvMessageText);
                    View bubble = child.findViewById(R.id.layoutIncomingBubble);
                    if (bubble == null) bubble = child.findViewById(R.id.layoutOutgoingBubble);

                    if (tvMessageText != null && tvMessageText.getVisibility() == View.VISIBLE && quotedText != null && !quotedText.isEmpty()) {
                        String fullText = tvMessageText.getText().toString();
                        int start = fullText.indexOf(quotedText);
                        if (start == -1) {
                            start = fullText.toLowerCase(Locale.getDefault()).indexOf(quotedText.toLowerCase(Locale.getDefault()));
                        }
                        if (start >= 0) {
                            int end = start + quotedText.length();
                            animateTextHighlight(tvMessageText, fullText, start, end);
                        } else {
                            animateBubbleHighlight(bubble != null ? bubble : child);
                        }
                    } else {
                        animateBubbleHighlight(bubble != null ? bubble : child);
                    }
                    break;
                }
            }
        }
    }

    private void blinkSliderPage(ViewPager2 vpSlider, View fallbackContainer, int pageIndex, int accentColor) {
        if (vpSlider == null) return;
        View internalChild = vpSlider.getChildAt(0);
        if (internalChild instanceof RecyclerView) {
            RecyclerView.ViewHolder pageVh = ((RecyclerView) internalChild).findViewHolderForAdapterPosition(pageIndex);
            if (pageVh instanceof MediaSliderAdapter.SliderViewHolder) {
                View overlay = ((MediaSliderAdapter.SliderViewHolder) pageVh).vSliderHighlightOverlay;
                if (overlay != null) {
                    Object prevAnim = overlay.getTag(R.id.tag_highlight_animator);
                    if (prevAnim instanceof android.animation.Animator) {
                        ((android.animation.Animator) prevAnim).cancel();
                    }
                    Context ctx = vpSlider.getContext();
                    float density = ctx.getResources().getDisplayMetrics().density;
                    android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
                    gd.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
                    gd.setCornerRadius(12f * density);
                    gd.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(accentColor, 95));
                    gd.setStroke(Math.max(2, Math.round(2.5f * density)), androidx.core.content.ContextCompat.getColor(ctx, R.color.white));
                    overlay.setBackground(gd);
                    overlay.setVisibility(View.VISIBLE);
                    overlay.setAlpha(0f);

                    if (PrimeTransitions.areAnimationsDisabled(ctx)) {
                        overlay.setAlpha(0.75f);
                        overlay.postDelayed(() -> {
                            overlay.setAlpha(0f);
                            overlay.setVisibility(View.GONE);
                        }, 600);
                        return;
                    }

                    ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f, 0.15f, 1f, 0f);
                    animator.setDuration(1500);
                    animator.addUpdateListener(anim -> overlay.setAlpha((float) anim.getAnimatedValue()));
                    animator.addListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            overlay.setAlpha(0f);
                            overlay.setVisibility(View.GONE);
                            overlay.setTag(R.id.tag_highlight_animator, null);
                        }

                        @Override
                        public void onAnimationCancel(Animator animation) {
                            overlay.setAlpha(0f);
                            overlay.setVisibility(View.GONE);
                            overlay.setTag(R.id.tag_highlight_animator, null);
                        }
                    });
                    overlay.setTag(R.id.tag_highlight_animator, animator);
                    animator.start();
                    return;
                }
            }
        }
        animateBubbleHighlight(fallbackContainer);
    }

    private void animateTextHighlight(TextView textView, String fullText, int start, int end) {
        if (textView == null || fullText == null || start < 0 || end > fullText.length() || start >= end) return;

        SpannableString spannable = new SpannableString(fullText);
        int highlightColor = Color.parseColor("#803EB489");
        BackgroundColorSpan colorSpan = new BackgroundColorSpan(highlightColor);

        ValueAnimator animator = ValueAnimator.ofInt(0, 1, 0, 1, 0, 1, 0);
        animator.setDuration(2000);
        animator.addUpdateListener(animation -> {
            int val = (int) animation.getAnimatedValue();
            if (val == 1) {
                spannable.setSpan(colorSpan, start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                spannable.removeSpan(colorSpan);
            }
            textView.setText(spannable);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                textView.setText(fullText);
            }
        });
        animator.start();
    }

    private void animateBubbleHighlight(View bubbleView) {
        if (bubbleView == null) return;
        ValueAnimator animator = ValueAnimator.ofFloat(1f, 0.3f, 1f, 0.3f, 1f);
        animator.setDuration(2000);
        animator.addUpdateListener(anim -> {
            float alpha = (float) anim.getAnimatedValue();
            bubbleView.setAlpha(alpha);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                bubbleView.setAlpha(1f);
            }
        });
        animator.start();
    }

    private void bindDateHeader(
            View itemView,
            BubbleViewRefs refs,
            TextView tvDateHeader,
            boolean showDateHeader,
            long timestamp
    ) {
        View layoutDateHeader = refs != null ? refs.layoutDateHeader : itemView.findViewById(R.id.layoutDateHeader);

        if (showDateHeader && timestamp > 0) {
            if (layoutDateHeader != null) layoutDateHeader.setVisibility(View.VISIBLE);
            else if (tvDateHeader != null) tvDateHeader.setVisibility(View.VISIBLE);

            String dateStr = getDateHeaderString(timestamp);
            if (tvDateHeader != null) {
                tvDateHeader.setText(dateStr);
            }
        } else {
            if (layoutDateHeader != null) layoutDateHeader.setVisibility(View.GONE);
            else if (tvDateHeader != null) tvDateHeader.setVisibility(View.GONE);
        }
    }

    public void showExpandedReactionsPopup(View anchorView, ChatMessage message, int position) {
        if (isNotesChat()) return;
        if (anchorView == null || anchorView.getContext() == null) return;
        Context context = anchorView.getContext();

        View popupView = LayoutInflater.from(context).inflate(R.layout.layout_reactions_popup, null);

        BlurView blurReactionsPopup = popupView.findViewById(R.id.blurReactionsPopup);
        if (blurReactionsPopup != null) {
            Activity act = getActivityFromContext(context);
            ViewGroup rootView = act != null ? act.findViewById(android.R.id.content) : null;
            if (rootView == null && act != null) rootView = (ViewGroup) act.getWindow().getDecorView();
            android.graphics.drawable.Drawable windowBg = act != null ? act.getWindow().getDecorView().getBackground() : null;
            int overlayColor = com.messenger.prime.BlurViewKt.getDefaultBlurOverlayColor(context);
            eightbitlab.com.blurview.BlurTarget target = com.messenger.prime.BlurViewKt.findBlurTargetForAnchor(anchorView, blurReactionsPopup, rootView);
            if (target != null) {
                com.messenger.prime.BlurViewKt.setupBlurTarget(blurReactionsPopup, target, 18f, overlayColor, windowBg);
            } else if (rootView != null) {
                com.messenger.prime.BlurViewKt.setupBlur(blurReactionsPopup, rootView, 18f, overlayColor, windowBg);
            }
        }

        PopupWindow popupWindow = new PopupWindow(
                popupView,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true
        );
        popupWindow.setElevation(12f * context.getResources().getDisplayMetrics().density);
        popupWindow.setOutsideTouchable(true);
        popupWindow.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popupWindow.setOnDismissListener(() -> com.messenger.prime.BlurViewKt.setBlurAutoUpdateSafe(blurReactionsPopup, false));

        GridLayout flexGrid = popupView.findViewById(R.id.gridReactionsEmoji);
        String[] emojiList = new String[]{
                "❤️", "🔥", "👍", "👎", "😂", "😮", "😢", "🙏", "👏", "🎉",
                "💯", "🥰", "🤩", "🥳", "🤡", "💩", "😡", "🤯", "😱", "🥺",
                "⚡", "🌟", "😴", "🤮", "🤝", "🤖", "🎃", "👑", "🎯", "🚀",
                "💔", "👀", "🙈", "😜", "😎", "🤔", "🤫", "🙄", "🫠", "💀"
        };

        float density = context.getResources().getDisplayMetrics().density;
        int sizePx = (int) (38 * density);

        if (flexGrid != null) {
            flexGrid.removeAllViews();
        }

        for (String emoji : emojiList) {
            TextView tv = new TextView(context);
            tv.setText(emoji);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            tv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sizePx, sizePx);
            tv.setLayoutParams(lp);
            tv.setBackgroundResource(R.drawable.bg_emoji_chip);
            tv.setFocusable(true);
            tv.setClickable(true);

            tv.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                popupView.animate()
                        .scaleX(0.92f)
                        .scaleY(0.92f)
                        .alpha(0f)
                        .setDuration(120L)
                        .withEndAction(popupWindow::dismiss)
                        .start();

                if (actionListener != null) {
                    actionListener.onQuickReaction(message, emoji, position);
                }
            });

            if (flexGrid != null) {
                flexGrid.addView(tv);
            }
        }

        popupView.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int popupWidth = popupView.getMeasuredWidth();
        int popupHeight = popupView.getMeasuredHeight();

        int[] location = new int[2];
        anchorView.getLocationOnScreen(location);
        int x = location[0] + (anchorView.getWidth() / 2) - (popupWidth / 2);
        int y = location[1] - popupHeight - (int) (8 * density);

        if (y < 100) {
            y = location[1] + anchorView.getHeight() + (int) (8 * density);
        }

        popupView.setPivotX(popupWidth / 2f);
        popupView.setPivotY(y < location[1] ? (float) popupHeight : 0f);
        popupView.setAlpha(0f);
        popupView.setScaleX(0.9f);
        popupView.setScaleY(0.9f);

        popupWindow.showAtLocation(anchorView, Gravity.NO_GRAVITY, x, y);
        if (blurReactionsPopup != null) {
            blurReactionsPopup.post(() -> {
                if (popupWindow.isShowing()) {
                    com.messenger.prime.BlurViewKt.setBlurAutoUpdateSafe(blurReactionsPopup, true);
                    blurReactionsPopup.invalidate();
                }
            });
        }

        popupView.animate()
                .scaleX(1.0f)
                .scaleY(1.0f)
                .alpha(1.0f)
                .setDuration(150L)
                .setInterpolator(new FastOutSlowInInterpolator())
                .start();
    }

    private void bindReactions(LinearLayout layoutMessageReaction, ChatMessage message, int position) {
        if (layoutMessageReaction == null) return;

        if (isNotesChat()) {
            layoutMessageReaction.setTag(R.id.tag_reactions_key, null);
            layoutMessageReaction.setVisibility(View.GONE);
            layoutMessageReaction.removeAllViews();
            return;
        }

        Map<String, String> reactions = message.getReactionsMap();
        if (reactions == null || reactions.isEmpty()) {
            layoutMessageReaction.setTag(R.id.tag_reactions_key, null);
            layoutMessageReaction.setVisibility(View.GONE);
            layoutMessageReaction.removeAllViews();
            return;
        }

        Context context = layoutMessageReaction.getContext();
        ensureAppearanceCache(context);

        StringBuilder keyBuilder = new StringBuilder();
        keyBuilder.append(cachedDensity).append('|').append(cachedCurrentUser).append('|');
        for (Map.Entry<String, String> entry : reactions.entrySet()) {
            if (entry.getValue() != null && !entry.getValue().trim().isEmpty()) {
                keyBuilder.append(entry.getKey()).append('=').append(entry.getValue()).append(';');
            }
        }
        String reactionsKey = keyBuilder.toString();
        if (layoutMessageReaction.getVisibility() == View.VISIBLE
                && reactionsKey.equals(layoutMessageReaction.getTag(R.id.tag_reactions_key))) {
            return;
        }
        layoutMessageReaction.setTag(R.id.tag_reactions_key, reactionsKey);

        layoutMessageReaction.setVisibility(View.VISIBLE);
        layoutMessageReaction.removeAllViews();

        float density = cachedDensity;
        int chipPaddingH = (int) (6 * density);
        int chipPaddingV = (int) (3 * density);
        int marginEndPx = (int) (4 * density);
        int avatarSize = (int) (16 * density);

        if (cachedReactionAvatarShape == null || Math.abs(cachedReactionAvatarSize - avatarSize) > 0.5f) {
            cachedReactionAvatarSize = avatarSize;
            cachedReactionAvatarShape = ShapeAppearanceModel.builder()
                    .setAllCornerSizes(avatarSize / 2f)
                    .build();
        }

        for (Map.Entry<String, String> entry : reactions.entrySet()) {
            String author = entry.getKey();
            String emoji = entry.getValue();

            if (emoji == null || emoji.trim().isEmpty()) continue;

            LinearLayout chip = new LinearLayout(context);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setPadding(chipPaddingH, chipPaddingV, chipPaddingH, chipPaddingV);
            chip.setBackgroundResource(R.drawable.bg_floating_island);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginEnd(marginEndPx);
            chip.setLayoutParams(lp);

            ShapeableImageView ivAvatar = new ShapeableImageView(context);
            LinearLayout.LayoutParams avatarLp = new LinearLayout.LayoutParams(avatarSize, avatarSize);
            avatarLp.setMarginEnd((int) (4 * density));
            ivAvatar.setLayoutParams(avatarLp);
            ivAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ivAvatar.setShapeAppearanceModel(cachedReactionAvatarShape);

            bindReactionAvatarAsync(context, ivAvatar, author);

            TextView tvEmoji = new TextView(context);
            tvEmoji.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tvEmoji.setText(emoji);

            chip.addView(ivAvatar);
            chip.addView(tvEmoji);
            ChatAnimationHelper.animateReactionChip(chip);

            String currentUser = cachedCurrentUser != null ? cachedCurrentUser : "";
            boolean isLocalAuthor = author == null || author.isEmpty() ||
                    author.equalsIgnoreCase("my") || author.equalsIgnoreCase("me") ||
                    (localUsername != null && author.equalsIgnoreCase(localUsername)) ||
                    (!currentUser.isEmpty() && author.equalsIgnoreCase(currentUser));

            chip.setOnClickListener(v -> {
                if (isMultiSelectionMode) {
                    toggleMessageSelection(message);
                    return;
                }
                if (isLocalAuthor) {
                    if (actionListener != null) {
                        actionListener.onQuickReaction(message, null, position);
                    }
                } else {
                    if (actionListener != null) {
                        String myCurrentRx = message.getReactionForUser(localUsername);
                        if (emoji.equalsIgnoreCase(myCurrentRx)) {
                            actionListener.onQuickReaction(message, null, position);
                        } else {
                            actionListener.onQuickReaction(message, emoji, position);
                        }
                    }
                }
            });

            layoutMessageReaction.addView(chip);
        }
    }

    private void bindReactionAvatarAsync(Context context, ImageView ivAvatar, String author) {
        if (context == null || ivAvatar == null) return;
        boolean isLocal = author == null || author.isEmpty() ||
                AvatarManager.isLocalUserIdentity(context, author);
        String avatarUri = isLocal
                ? AvatarManager.getMyAvatarUri(context)
                : AvatarManager.getContactAvatarUriOrFile(context, author, author, null);
        if (avatarUri == null || avatarUri.isEmpty()) {
            ivAvatar.setTag(R.id.tag_avatar_load_key, null);
            ivAvatar.setImageResource(R.drawable.ic_person);
            return;
        }

        String requestKey = (author != null ? author : "") + ":" + avatarUri;
        Bitmap quickCached = reactionAvatarCache.get(requestKey);
        if (quickCached != null && !quickCached.isRecycled()) {
            ivAvatar.setTag(R.id.tag_avatar_load_key, requestKey);
            ivAvatar.setImageBitmap(quickCached);
            return;
        }

        ivAvatar.setTag(R.id.tag_avatar_load_key, requestKey);
        ivAvatar.setImageResource(R.drawable.ic_person);
        final Context appCtx = context.getApplicationContext();
        ioExecutor.execute(() -> {
            long lastModified = 0L;
            if (!avatarUri.startsWith("content://") && !avatarUri.startsWith("http")) {
                String path = avatarUri.startsWith("file://") ? Uri.parse(avatarUri).getPath() : avatarUri;
                if (path != null) {
                    File f = new File(path);
                    if (f.exists()) lastModified = f.lastModified();
                }
            }
            String fullKey = requestKey + ":" + lastModified;
            Bitmap bmp = reactionAvatarCache.get(fullKey);
            if (bmp == null || bmp.isRecycled()) {
                bmp = loadBitmapFromUriString(appCtx, avatarUri);
                if (bmp != null) {
                    reactionAvatarCache.put(fullKey, bmp);
                    reactionAvatarCache.put(requestKey, bmp);
                }
            } else {
                reactionAvatarCache.put(requestKey, bmp);
            }
            if (bmp != null) {
                final Bitmap loadedBmp = bmp;
                mainDimensionHandler.post(() -> {
                    if (requestKey.equals(ivAvatar.getTag(R.id.tag_avatar_load_key))) {
                        ivAvatar.setImageBitmap(loadedBmp);
                    }
                });
            }
        });
    }

    private Bitmap loadBitmapFromUriString(Context context, String uriStr) {
        if (uriStr == null || uriStr.isEmpty()) return null;
        try {
            Uri uri;
            if (uriStr.startsWith("content://") || uriStr.startsWith("file://") || uriStr.startsWith("http")) {
                uri = Uri.parse(uriStr);
            } else {
                uri = Uri.fromFile(new File(uriStr));
            }

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            if ("file".equals(uri.getScheme()) && uri.getPath() != null) {
                File f = new File(uri.getPath());
                if (!f.exists()) return null;
                BitmapFactory.decodeFile(f.getAbsolutePath(), bounds);
                int sampleSize = 1;
                while ((bounds.outWidth / sampleSize) > 96 && (bounds.outHeight / sampleSize) > 96) {
                    sampleSize *= 2;
                }
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = sampleSize;
                return BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
            } else {
                try (InputStream is = context.getContentResolver().openInputStream(uri)) {
                    if (is != null) BitmapFactory.decodeStream(is, null, bounds);
                }
                int sampleSize = 1;
                while ((bounds.outWidth / sampleSize) > 96 && (bounds.outHeight / sampleSize) > 96) {
                    sampleSize *= 2;
                }
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = sampleSize;
                try (InputStream is = context.getContentResolver().openInputStream(uri)) {
                    if (is != null) {
                        return BitmapFactory.decodeStream(is, null, opts);
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }
}
