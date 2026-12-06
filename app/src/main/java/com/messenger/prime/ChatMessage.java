package com.messenger.prime;

import android.graphics.Bitmap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class ChatMessage {

    public enum MessageType {
        TEXT, IMAGE, VIDEO, FILE, VOICE, MUSIC, STICKER
    }

    public static String getSummaryDescription(ChatMessage msg) {
        if (msg == null) return "";
        if (msg.isSticker() || msg.getMessageType() == MessageType.STICKER) {
            return "Стикер";
        }
        if (msg.isVideoNote()) {
            return "Видеосообщение";
        }
        if (msg.isMultiMedia()) {
            List<MediaItem> items = msg.getMediaItems();
            int count = items.size();
            boolean allVideo = true;
            boolean allPhoto = true;
            for (MediaItem item : items) {
                if (item.isVideo) {
                    allPhoto = false;
                } else {
                    allVideo = false;
                }
            }
            if (allVideo) return "Видео";
            if (allPhoto) return "Фото";
            return "Коллаж";
        }
        MessageType type = msg.getMessageType();
        if (type == MessageType.MUSIC) {
            String title = msg.getTrackTitle();
            String artist = msg.getArtistName();
            if (title != null && !title.isEmpty()) {
                return (artist != null && !artist.isEmpty() ? artist + " - " : "") + title;
            }
            return "Аудиозапись";
        }
        if (type == MessageType.VIDEO) return "Видео";
        if (type == MessageType.FILE) return "Файл";
        if (type == MessageType.IMAGE) return "Фото";
        if (type == MessageType.VOICE) return "Голосовое сообщение";
        return formatSummaryText(msg.getText());
    }

    public static String formatSummaryText(String text) {
        if (text == null) return "";
        String trimmed = text.trim();
        if (trimmed.startsWith("STICKER:")) {
            return "Стикер";
        }
        if (trimmed.startsWith("VIDEO_NOTE:") || trimmed.startsWith("vn_") || trimmed.contains("Видеосообщение")) {
            return "Видеосообщение";
        }
        if (trimmed.startsWith("VOICE:") || trimmed.startsWith("voice_") || trimmed.contains("Голосовое сообщение")) {
            return "Голосовое сообщение";
        }
        if (trimmed.startsWith("Видео:") || trimmed.startsWith("Видео ") || trimmed.equalsIgnoreCase("Видео") || trimmed.equals("📹 Видео")) {
            return "Видео";
        }
        if (trimmed.startsWith("Файл:") || trimmed.startsWith("Файл ") || trimmed.equalsIgnoreCase("Файл")) {
            return "Файл";
        }
        if (trimmed.startsWith("Фотография") || trimmed.startsWith("Фото:") || trimmed.startsWith("Фото ") || trimmed.equalsIgnoreCase("Фото")) {
            return "Фото";
        }
        if (NotesHelper.isChecklistText(trimmed)) {
            return NotesHelper.formatChecklistSummary(trimmed);
        }
        String cleaned = NotesHelper.stripFormattingTags(trimmed);
        return cleaned.isEmpty() ? trimmed : cleaned;
    }

    public static class MediaItem {
        public String path;
        public boolean isVideo;
        public String durationStr;

        public MediaItem(String path, boolean isVideo, String durationStr) {
            this.path = path;
            this.isVideo = isVideo;
            this.durationStr = durationStr != null ? durationStr : "00:00";
        }
    }

    private List<MediaItem> mediaItems = null;

    private String messageId;
    private String text;
    private String time;
    private String senderLogin;
    private boolean isOutgoing;
    private Bitmap imageBitmap;
    private long timestamp;
    private String imagePath;
    private boolean isEdited;
    private MessageStatus messageStatus = MessageStatus.SENT;
    private String reaction = null;
    private String reactionSenderLogin = null;
    private final Map<String, String> reactionsMap = new LinkedHashMap<>();

    private MessageType messageType = MessageType.TEXT;
    private String fileName;
    private long fileSize;
    private String videoDuration;
    private String trackTitle;
    private String artistName;
    private String audioDuration;
    private int downloadProgress = 0;
    private boolean isDownloading = false;
    private int sendingProgress = 0;

    private String stickerPackId;
    private String stickerPackName;

    public String getStickerPackId() {
        return stickerPackId;
    }

    public void setStickerPackId(String stickerPackId) {
        this.stickerPackId = stickerPackId;
    }

    public String getStickerPackName() {
        return stickerPackName;
    }

    public void setStickerPackName(String stickerPackName) {
        this.stickerPackName = stickerPackName;
    }

    public boolean hasAttachment() {
        if (imagePath != null && !imagePath.trim().isEmpty()) return true;
        if (imageBitmap != null) return true;
        if (fileName != null && !fileName.trim().isEmpty()) return true;
        if (mediaItems != null && !mediaItems.isEmpty()) return true;
        return false;
    }

    public static boolean hasDisplayableText(ChatMessage message) {
        if (message == null) return false;
        if (message.isSticker() || message.isVideoNote() || message.isVoiceMessage()
                || message.getMessageType() == MessageType.VOICE) {
            return false;
        }
        String text = message.getText();
        if (text == null) return false;
        String trimmed = text.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("STICKER:")) {
            return false;
        }
        if (message.hasAttachment()) {
            if ("Фото".equals(trimmed)
                    || "Фото отправлено".equals(trimmed)
                    || "Фотография".equals(trimmed)
                    || "Видео".equals(trimmed)
                    || "Видеозапись".equals(trimmed)
                    || "Видео отправлено".equals(trimmed)
                    || "Файл".equals(trimmed)
                    || "Голосовое сообщение".equals(trimmed)
                    || "Аудиозапись".equals(trimmed)) {
                return false;
            }
        }
        return true;
    }

    public boolean isSticker() {
        if (messageType == MessageType.STICKER) return true;
        if ((stickerPackId != null && !stickerPackId.isEmpty()) ||
            (stickerPackName != null && !stickerPackName.isEmpty())) {
            return true;
        }
        if (imagePath != null) {
            String lower = imagePath.toLowerCase(Locale.ROOT);
            if (lower.contains("/stickers/") || lower.contains("/received_stickers/") ||
                lower.contains("sticker_") || lower.startsWith("sticker:") ||
                lower.contains("prime_stickers")) {
                return true;
            }
        }
        if (hasAttachment() && text != null && text.startsWith("STICKER:")) {
            return true;
        }
        return false;
    }

    public ChatMessage(String text, String time, String senderLogin, boolean isOutgoing) {
        this(text, time, senderLogin, isOutgoing, null, System.currentTimeMillis(), null, null);
    }

    public ChatMessage(String text, String time, String senderLogin, boolean isOutgoing, Bitmap imageBitmap) {
        this(text, time, senderLogin, isOutgoing, imageBitmap, System.currentTimeMillis(), null, null);
    }

    public ChatMessage(String text, String time, String senderLogin, boolean isOutgoing, Bitmap imageBitmap, long timestamp, String imagePath) {
        this(text, time, senderLogin, isOutgoing, imageBitmap, timestamp, imagePath, null);
    }

    public ChatMessage(String text, String time, String senderLogin, boolean isOutgoing, Bitmap imageBitmap, long timestamp, String imagePath, String messageId) {
        this.text = text;
        this.time = time;
        this.senderLogin = senderLogin;
        this.isOutgoing = isOutgoing;
        this.imageBitmap = imageBitmap;
        this.timestamp = timestamp;
        this.imagePath = imagePath;
        this.isEdited = false;
        this.messageId = messageId != null && !messageId.isEmpty() ? messageId : (senderLogin + "_" + timestamp + "_" + UUID.randomUUID().toString().substring(0, 4));
        
        if ((imagePath != null && !imagePath.isEmpty()) || imageBitmap != null || (fileName != null && !fileName.isEmpty())) {
            this.messageType = detectSmartMessageType(imagePath, fileName, null, text, imageBitmap, this.messageType);
        }
    }

    private static String stripUriQueryAndFragment(String value) {
        if (value == null) return "";
        String clean = value.trim().toLowerCase(Locale.ROOT);
        int qIdx = clean.indexOf('?');
        if (qIdx >= 0) clean = clean.substring(0, qIdx);
        int hIdx = clean.indexOf('#');
        if (hIdx >= 0) clean = clean.substring(0, hIdx);
        return clean;
    }

    private static boolean hasImageExtension(String cleanLower) {
        return cleanLower.endsWith(".jpg") || cleanLower.endsWith(".jpeg") || cleanLower.endsWith(".png")
                || cleanLower.endsWith(".webp") || cleanLower.endsWith(".gif") || cleanLower.endsWith(".heic")
                || cleanLower.endsWith(".heif") || cleanLower.endsWith(".bmp") || cleanLower.endsWith(".avif");
    }

    private static boolean hasVideoExtension(String cleanLower) {
        return cleanLower.endsWith(".mp4") || cleanLower.endsWith(".mkv") || cleanLower.endsWith(".3gp")
                || cleanLower.endsWith(".webm") || cleanLower.endsWith(".mov") || cleanLower.endsWith(".avi")
                || cleanLower.endsWith(".m4v") || cleanLower.endsWith(".ts") || cleanLower.endsWith(".flv");
    }

    private static boolean hasAudioExtension(String cleanLower) {
        return cleanLower.endsWith(".mp3") || cleanLower.endsWith(".m4a") || cleanLower.endsWith(".aac")
                || cleanLower.endsWith(".wav") || cleanLower.endsWith(".ogg") || cleanLower.endsWith(".flac")
                || cleanLower.endsWith(".opus") || cleanLower.endsWith(".wma") || cleanLower.endsWith(".amr");
    }

    private static boolean hasDocumentOrArchiveExtension(String cleanLower) {
        return cleanLower.endsWith(".pdf") || cleanLower.endsWith(".doc") || cleanLower.endsWith(".docx")
                || cleanLower.endsWith(".xls") || cleanLower.endsWith(".xlsx") || cleanLower.endsWith(".ppt")
                || cleanLower.endsWith(".pptx") || cleanLower.endsWith(".txt") || cleanLower.endsWith(".csv")
                || cleanLower.endsWith(".json") || cleanLower.endsWith(".xml") || cleanLower.endsWith(".html")
                || cleanLower.endsWith(".htm") || cleanLower.endsWith(".zip") || cleanLower.endsWith(".rar")
                || cleanLower.endsWith(".7z") || cleanLower.endsWith(".tar") || cleanLower.endsWith(".gz")
                || cleanLower.endsWith(".apk") || cleanLower.endsWith(".exe") || cleanLower.endsWith(".bin")
                || cleanLower.endsWith(".log") || cleanLower.endsWith(".md") || cleanLower.endsWith(".rtf")
                || cleanLower.endsWith(".odt") || cleanLower.endsWith(".ods") || cleanLower.endsWith(".odp")
                || cleanLower.endsWith(".iso") || cleanLower.endsWith(".dmg") || cleanLower.endsWith(".epub")
                || cleanLower.endsWith(".fb2") || cleanLower.endsWith(".svg");
    }

    public static MessageType detectSmartMessageType(
            String path,
            String fileName,
            String mimeType,
            String text,
            Bitmap bitmap,
            MessageType explicitHint
    ) {
        boolean hasPath = path != null && !path.trim().isEmpty();
        boolean hasFileName = fileName != null && !fileName.trim().isEmpty();
        boolean hasMedia = hasPath || hasFileName || bitmap != null;

        if (!hasMedia) {
            return (explicitHint != null && explicitHint != MessageType.TEXT) ? explicitHint : MessageType.TEXT;
        }

        if (hasPath && path.startsWith("MULTI:")) {
            List<MediaItem> parsed = parseMultiMediaString(path);
            if (!parsed.isEmpty()) {
                boolean allVideo = true;
                for (MediaItem mi : parsed) {
                    if (!mi.isVideo) {
                        allVideo = false;
                        break;
                    }
                }
                return allVideo ? MessageType.VIDEO : MessageType.IMAGE;
            }
            return MessageType.IMAGE;
        }

        String lowerPath = stripUriQueryAndFragment(path);
        String lowerName = stripUriQueryAndFragment(fileName);
        String lowerMime = mimeType != null ? mimeType.trim().toLowerCase(Locale.ROOT) : "";

        boolean isStickerMarker = explicitHint == MessageType.STICKER
                || (text != null && text.startsWith("STICKER:"))
                || lowerPath.contains("/stickers/") || lowerPath.contains("/received_stickers/")
                || lowerPath.contains("sticker_") || lowerPath.startsWith("sticker:")
                || lowerPath.contains("prime_stickers")
                || lowerName.contains("sticker_");
        if (isStickerMarker) {
            return MessageType.STICKER;
        }

        boolean isVoiceMarker = explicitHint == MessageType.VOICE
                || lowerPath.contains("/voices/") || lowerPath.contains("voice_") || lowerPath.contains("vn_voice_")
                || lowerName.contains("voice_") || lowerName.contains("vn_voice_")
                || (text != null && (text.startsWith("VOICE:") || text.startsWith("voice_") || text.startsWith("vn_voice_")));
        if (isVoiceMarker) {
            return MessageType.VOICE;
        }

        if (lowerMime.startsWith("image/")) return MessageType.IMAGE;
        if (lowerMime.startsWith("video/")) return MessageType.VIDEO;
        if (lowerMime.startsWith("audio/")) return MessageType.MUSIC;

        if (hasVideoExtension(lowerName) || hasVideoExtension(lowerPath)) {
            return MessageType.VIDEO;
        }
        if (hasImageExtension(lowerName) || hasImageExtension(lowerPath)) {
            return MessageType.IMAGE;
        }
        if (hasAudioExtension(lowerName) || hasAudioExtension(lowerPath)) {
            return MessageType.MUSIC;
        }
        if (hasDocumentOrArchiveExtension(lowerName) || hasDocumentOrArchiveExtension(lowerPath)) {
            return MessageType.FILE;
        }

        if (lowerPath.contains("/video/") || (lowerPath.contains("video") && !lowerPath.contains("/images/") && !lowerPath.contains("photo") && !lowerPath.contains("file"))) {
            return MessageType.VIDEO;
        }
        if (lowerPath.contains("/audio/") || lowerPath.contains("sent_music_") || lowerPath.contains("rec_music_")) {
            return MessageType.MUSIC;
        }
        if (lowerPath.contains("/images/") || lowerPath.contains("sent_photo_") || lowerPath.contains("rec_photo_") || lowerPath.contains("avatar") || lowerPath.contains("cover")) {
            return MessageType.IMAGE;
        }

        if (bitmap != null) {
            return MessageType.IMAGE;
        }

        if (explicitHint != null && explicitHint != MessageType.TEXT) {
            return explicitHint;
        }

        if (hasFileName) {
            return MessageType.FILE;
        }

        return MessageType.FILE;
    }

    public void refreshSmartMessageType() {
        MessageType detected = detectSmartMessageType(imagePath, fileName, null, text, imageBitmap, messageType);
        if (detected != null) {
            this.messageType = detected;
        }
    }

    private static MessageType inferTypeFromPath(String path, MessageType fallback) {
        return detectSmartMessageType(path, null, null, null, null, fallback);
    }

    private boolean isFirstUnread = false;

    public boolean isFirstUnread() {
        return isFirstUnread;
    }

    public void setFirstUnread(boolean firstUnread) {
        isFirstUnread = firstUnread;
    }

    public MessageType getMessageType() {
        return messageType;
    }

    public void setMessageType(MessageType messageType) {
        this.messageType = messageType;
        if (this.mediaItems != null && this.mediaItems.size() <= 1) {
            this.mediaItems = null;
        }
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public long getFileSize() {
        return fileSize;
    }

    public void setFileSize(long fileSize) {
        this.fileSize = fileSize;
    }

    public String getVideoDuration() {
        return videoDuration;
    }

    public void setVideoDuration(String videoDuration) {
        this.videoDuration = videoDuration;
        if (this.mediaItems != null && this.mediaItems.size() == 1) {
            this.mediaItems.get(0).durationStr = videoDuration != null ? videoDuration : "00:00";
        }
    }

    public int getDownloadProgress() {
        return downloadProgress;
    }

    public void setDownloadProgress(int downloadProgress) {
        this.downloadProgress = downloadProgress;
    }

    public int getSendingProgress() {
        return sendingProgress;
    }

    public void setSendingProgress(int sendingProgress) {
        this.sendingProgress = sendingProgress;
    }

    public boolean isDownloading() {
        return isDownloading;
    }

    public void setDownloading(boolean downloading) {
        isDownloading = downloading;
    }

    public List<MediaItem> getMediaItems() {
        if (mediaItems != null && !mediaItems.isEmpty()) {
            return mediaItems;
        }
        List<MediaItem> list = new ArrayList<>();
        if (imagePath != null && !imagePath.isEmpty()) {
            if (imagePath.startsWith("MULTI:")) {
                list.addAll(parseMultiMediaString(imagePath));
            } else {
                list.add(new MediaItem(imagePath, isVideo(), videoDuration));
            }
        }
        this.mediaItems = list;
        return list;
    }

    public void setMediaItems(List<MediaItem> items) {
        this.mediaItems = items != null ? items : new ArrayList<>();
        if (this.mediaItems.size() == 1) {
            MediaItem first = this.mediaItems.get(0);
            this.imagePath = first.path;
            this.videoDuration = first.durationStr;
            this.messageType = first.isVideo ? MessageType.VIDEO : MessageType.IMAGE;
        } else if (this.mediaItems.size() > 1) {
            this.imagePath = buildMultiMediaString(this.mediaItems);
            boolean allVideo = true;
            for (MediaItem mi : this.mediaItems) {
                if (!mi.isVideo) { allVideo = false; break; }
            }
            this.messageType = allVideo ? MessageType.VIDEO : MessageType.IMAGE;
        }
    }

    public static final String MULTI_STYLE_GRID = "grid";
    public static final String MULTI_STYLE_COLLAGE = "collage";

    private String multiMediaStyle = null;
    private int replyToAttachmentIndex = -1;

    public String getMultiMediaStyle() {
        return multiMediaStyle;
    }

    public void setMultiMediaStyle(String multiMediaStyle) {
        this.multiMediaStyle = multiMediaStyle;
    }

    public boolean isGridMediaLayout() {
        List<MediaItem> items = getMediaItems();
        int count = items != null ? items.size() : 0;
        if (count <= 1) return false;
        return MULTI_STYLE_GRID.equals(MultiMediaLayoutHelper.resolveMultiLayoutStyle(multiMediaStyle, count));
    }

    public int getReplyToAttachmentIndex() {
        return replyToAttachmentIndex;
    }

    public void setReplyToAttachmentIndex(int replyToAttachmentIndex) {
        this.replyToAttachmentIndex = replyToAttachmentIndex >= 0 ? replyToAttachmentIndex : -1;
    }

    public String getMediaItemSummary(int attachmentIndex) {
        List<MediaItem> items = getMediaItems();
        if (items != null && !items.isEmpty() && attachmentIndex >= 0 && attachmentIndex < items.size()) {
            MediaItem mi = items.get(attachmentIndex);
            return MultiMediaLayoutHelper.formatAttachmentReplyLabel(mi.isVideo, attachmentIndex, items.size(), getText());
        }
        return getSummaryDescription(this);
    }

    public boolean isMultiMedia() {
        return getMediaItems().size() > 1;
    }

    public static String buildMultiMediaString(List<MediaItem> items) {
        if (items == null || items.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("MULTI:");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(";");
            MediaItem item = items.get(i);
            sb.append(item.path != null ? item.path : "")
              .append("|")
              .append(item.isVideo ? "1" : "0")
              .append("|")
              .append(item.durationStr != null ? item.durationStr : "");
        }
        return sb.toString();
    }

    public static List<MediaItem> parseMultiMediaString(String multiStr) {
        List<MediaItem> list = new ArrayList<>();
        if (multiStr == null || !multiStr.startsWith("MULTI:")) return list;
        String data = multiStr.substring(6);
        String[] parts = data.split(";");
        for (String part : parts) {
            String[] fields = part.split("\\|", -1);
            if (fields.length >= 2) {
                String path = fields[0];
                boolean isVideo = "1".equals(fields[1]);
                String duration = fields.length >= 3 ? fields[2] : "";
                if (!path.isEmpty()) {
                    list.add(new MediaItem(path, isVideo, duration));
                }
            }
        }
        return list;
    }

    public boolean isVoiceMessage() {
        if (messageType == MessageType.VOICE) return true;
        if (imagePath != null) {
            String lower = imagePath.toLowerCase(Locale.US);
            if (lower.contains("/voices/") || lower.contains("voice_") || lower.endsWith(".aac") || lower.endsWith(".ogg") || lower.endsWith(".opus") || lower.endsWith(".amr")) {
                return true;
            }
        }
        if (hasAttachment() && text != null && (text.startsWith("VOICE:") || text.startsWith("voice_") || text.startsWith("vn_voice_"))) return true;
        return false;
    }

    public boolean isMusic() {
        if (messageType == MessageType.VOICE) return false;
        if (messageType == MessageType.MUSIC) return true;
        if (messageType == MessageType.VIDEO || messageType == MessageType.IMAGE || messageType == MessageType.STICKER) return false;
        if (imagePath != null && !imagePath.startsWith("MULTI:")) {
            String lower = stripUriQueryAndFragment(imagePath);
            if (lower.contains("/voices/") || lower.contains("voice_")) return false;
            return hasAudioExtension(lower);
        }
        return false;
    }

    public String getTrackTitle() {
        return trackTitle;
    }

    public void setTrackTitle(String trackTitle) {
        this.trackTitle = trackTitle;
    }

    public String getArtistName() {
        return artistName;
    }

    public void setArtistName(String artistName) {
        this.artistName = artistName;
    }

    public String getAudioDuration() {
        return audioDuration;
    }

    public void setAudioDuration(String audioDuration) {
        this.audioDuration = audioDuration;
    }

    public boolean isVideoNote() {
        if (fileName != null) {
            String lowerFn = fileName.toLowerCase(Locale.US);
            if (lowerFn.contains("video_note") || lowerFn.contains("video_notes") || lowerFn.contains("vn_")) {
                return true;
            }
        }
        if (imagePath != null) {
            String lowerPath = imagePath.toLowerCase(Locale.US);
            if (lowerPath.contains("video_note") || lowerPath.contains("video_notes") || lowerPath.contains("/vn_") || lowerPath.contains("_vn_")) {
                return true;
            }
        }
        if (hasAttachment() && text != null && (text.startsWith("VIDEO_NOTE:") || text.startsWith("vn_") || text.equals("📹 Видеосообщение"))) {
            return true;
        }
        return false;
    }

    public String getVideoNoteShapeTag() {
        if (text != null && text.startsWith("VIDEO_NOTE:")) {
            return text.substring("VIDEO_NOTE:".length()).trim();
        }
        if (fileName != null && fileName.startsWith("vn_")) {
            String[] parts = fileName.replace(".mp4", "").split("_");
            if (parts.length >= 3) {
                return parts[2].trim();
            }
        }
        if (imagePath != null && imagePath.contains("vn_")) {
            int idx = imagePath.lastIndexOf("vn_");
            String sub = imagePath.substring(idx);
            String[] parts = sub.replace(".mp4", "").split("_");
            if (parts.length >= 3) {
                return parts[2].trim();
            }
        }
        return "50";
    }

    public boolean isVideo() {
        if (isVideoNote()) return false;
        if (messageType == MessageType.VIDEO) return true;
        if (messageType == MessageType.MUSIC || messageType == MessageType.FILE || messageType == MessageType.VOICE || messageType == MessageType.IMAGE || messageType == MessageType.STICKER) return false;
        if (imagePath != null && !imagePath.startsWith("MULTI:")) {
            return hasVideoExtension(stripUriQueryAndFragment(imagePath));
        }
        return false;
    }

    public boolean isFile() {
        if (isVideoNote() || isSticker() || isVoiceMessage()) return false;
        if (messageType == MessageType.FILE) return true;
        return fileName != null && !fileName.isEmpty() && !isVideo() && !isMusic() && messageType != MessageType.IMAGE;
    }

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public String getTime() {
        return time;
    }

    public String getSenderLogin() {
        return senderLogin;
    }

    public boolean isOutgoing() {
        return isOutgoing;
    }

    public Bitmap getImageBitmap() {
        return imageBitmap;
    }

    public void setImageBitmap(Bitmap imageBitmap) {
        this.imageBitmap = imageBitmap;
        if (imageBitmap != null && (this.messageType == MessageType.TEXT || this.messageType == MessageType.FILE)) {
            this.messageType = MessageType.IMAGE;
        }
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
        this.mediaItems = null;
        if (imagePath != null && !imagePath.isEmpty()) {
            this.messageType = detectSmartMessageType(imagePath, fileName, null, text, imageBitmap, this.messageType);
        } else if (imageBitmap == null && (fileName == null || fileName.isEmpty())) {
            this.messageType = MessageType.TEXT;
        }
    }

    public boolean isEdited() {
        return isEdited;
    }

    public void setEdited(boolean edited) {
        isEdited = edited;
    }

    public MessageStatus getMessageStatus() {
        return messageStatus;
    }

    public void setMessageStatus(MessageStatus messageStatus) {
        this.messageStatus = messageStatus;
    }

    public synchronized Map<String, String> getReactionsMap() {
        return new LinkedHashMap<>(reactionsMap);
    }

    public synchronized String getReactionForUser(String authorLogin) {
        if (authorLogin == null) return null;
        return reactionsMap.get(authorLogin);
    }

    public synchronized void setReactionForUser(String authorLogin, String reaction) {
        if (authorLogin == null || authorLogin.trim().isEmpty()) {
            authorLogin = senderLogin != null ? senderLogin : "unknown";
        }
        if (reaction == null || reaction.trim().isEmpty() || "REMOVE".equalsIgnoreCase(reaction)) {
            reactionsMap.remove(authorLogin);
        } else {
            reactionsMap.put(authorLogin, reaction);
        }
        updateLegacyReactionFields();
    }

    private synchronized void updateLegacyReactionFields() {
        if (reactionsMap.isEmpty()) {
            this.reaction = null;
            this.reactionSenderLogin = null;
        } else {
            Map.Entry<String, String> first = reactionsMap.entrySet().iterator().next();
            this.reactionSenderLogin = first.getKey();
            this.reaction = first.getValue();
        }
    }

    public synchronized String getReaction() {
        return reaction;
    }

    public synchronized void setReaction(String reaction) {
        if (reactionSenderLogin != null && !reactionSenderLogin.isEmpty()) {
            setReactionForUser(reactionSenderLogin, reaction);
        } else if (reaction != null && !reaction.isEmpty()) {
            setReactionForUser(senderLogin != null ? senderLogin : "me", reaction);
        } else {
            this.reaction = null;
        }
    }

    public String getReactionSenderLogin() {
        return reactionSenderLogin;
    }

    public void setReactionSenderLogin(String reactionSenderLogin) {
        this.reactionSenderLogin = reactionSenderLogin;
        if (this.reaction != null && !this.reaction.isEmpty() && reactionSenderLogin != null) {
            reactionsMap.put(reactionSenderLogin, this.reaction);
        }
    }

    private String replyToMessageId = null;
    private String replyToSender = null;
    private String replyToText = null;
    private List<Integer> waveformChunks;
    private String minAppVersion;

    public String getReplyToMessageId() {
        return replyToMessageId;
    }

    public void setReplyToMessageId(String replyToMessageId) {
        this.replyToMessageId = replyToMessageId;
    }

    public String getReplyToSender() {
        return replyToSender;
    }

    public void setReplyToSender(String replyToSender) {
        this.replyToSender = replyToSender;
    }

    public List<Integer> getWaveformChunks() {
        return waveformChunks;
    }

    public void setWaveformChunks(List<Integer> waveformChunks) {
        this.waveformChunks = waveformChunks;
    }

    public String getMinAppVersion() {
        return minAppVersion;
    }

    public void setMinAppVersion(String minAppVersion) {
        this.minAppVersion = minAppVersion;
    }

    private transient String cachedFormattedTime = null;

    public String getCachedFormattedTime() {
        return cachedFormattedTime;
    }

    public void setCachedFormattedTime(String cachedFormattedTime) {
        this.cachedFormattedTime = cachedFormattedTime;
    }

    public String getReplyToText() {
        return replyToText;
    }

    public void setReplyToText(String replyToText) {
        this.replyToText = replyToText;
    }

    public boolean isReply() {
        return replyToMessageId != null && !replyToMessageId.trim().isEmpty();
    }

    private boolean isRichFormatted = false;

    public boolean isRichFormatted() {
        if (messageType != null && messageType != MessageType.TEXT) {
            return false;
        }
        if (isVideoNote() || isVideo() || isMusic() || isFile() || isMultiMedia()) {
            return false;
        }
        if (imagePath != null && !imagePath.isEmpty()) {
            return false;
        }
        if (isRichFormatted) return true;
        if (text != null) {
            String trimmed = text.trim();
            if (trimmed.startsWith("[RICH]")) {
                return true;
            }
        }
        return false;
    }

    public void setRichFormatted(boolean richFormatted) {
        this.isRichFormatted = richFormatted;
    }

    public String getColorHex() {
        if (text == null) return null;
        if (text.startsWith("[COLOR:#")) {
            int end = text.indexOf("]");
            if (end > 7) {
                return text.substring(7, end);
            }
        }
        return null;
    }

    public String getCleanText() {
        if (text == null) return "";
        String res = text;
        if (res.startsWith("[RICH]")) {
            res = res.substring(6);
        }
        if (res.startsWith("[COLOR:#")) {
            int end = res.indexOf("]");
            if (end != -1) {
                res = res.substring(end + 1).trim();
            }
        }
        return res;
    }
}
