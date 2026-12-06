package com.messenger.prime;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.util.Log;

import com.messenger.prime.events.ChatEvent;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ChatHistoryManager {

    private static final String PREF_NAME = "PrimeChatHistory";
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Map<String, List<ChatMessage>> memoryCache = new java.util.concurrent.ConcurrentHashMap<>();
    
    // Throttling for saving history
    private static final Map<String, Runnable> pendingSaves = new java.util.concurrent.ConcurrentHashMap<>();
    private static final android.os.Handler saveHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    public static byte[] readFileToBytes(File file) {
        if (file == null || !file.exists()) return null;
        try {
            return java.nio.file.Files.readAllBytes(file.toPath());
        } catch (Exception e) {
            return null;
        }
    }

    public static void clearMemoryCache() {
        synchronized (memoryCache) {
            memoryCache.clear();
        }
    }

    public static void trimMemoryCache(int maxEntries) {
        synchronized (memoryCache) {
            if (maxEntries <= 0) {
                memoryCache.clear();
                return;
            }
            if (memoryCache.size() <= maxEntries) return;
            Iterator<String> it = memoryCache.keySet().iterator();
            while (it.hasNext() && memoryCache.size() > maxEntries) {
                it.next();
                it.remove();
            }
        }
    }

    public static String getCurrentUser(Context context) {
        if (context == null) return "";
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        return sp.getString("current_user", "");
    }

    public static String getPersistedChatsKey(Context context) {
        if (context == null) return "persisted_chats";
        String user = getCurrentUser(context);
        return (user != null && !user.trim().isEmpty()) ? ("persisted_chats_" + user.trim()) : "persisted_chats";
    }

    public static String getPersistedChatsJson(Context context) {
        if (context == null) return "[]";
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        String userKey = getPersistedChatsKey(context);
        String currentUser = getCurrentUser(context);

        if (currentUser != null && !currentUser.trim().isEmpty()) {
            String json = sp.getString(userKey, null);
            boolean needsCleanupCheck = sp.getBoolean("cleaned_chats_v3_" + currentUser.trim(), false);
            if (!needsCleanupCheck) {
                if (json != null && !json.trim().isEmpty() && !"[]".equals(json.trim())) {
                    json = sanitizeAndCleanupCopiedChats(context, currentUser.trim(), json);
                    sp.edit().putString(userKey, json).putBoolean("cleaned_chats_v3_" + currentUser.trim(), true).apply();
                } else {
                    sp.edit().putBoolean("cleaned_chats_v3_" + currentUser.trim(), true).apply();
                }
            }

            if (json != null && !json.trim().isEmpty()) {
                return json;
            }
            return "[]";
        }

        String json = sp.getString("persisted_chats", "[]");
        return (json != null && !json.trim().isEmpty()) ? json : "[]";
    }

    public static boolean hasChat(Context context, String addressOrName) {
        if (context == null || addressOrName == null || addressOrName.trim().isEmpty()) return false;
        String target = addressOrName.trim();
        if (isChatDeletedTombstone(context, target)) return false;
        try {
            String json = getPersistedChatsJson(context);
            if (json == null || json.trim().isEmpty() || "[]".equals(json.trim())) return false;
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String id = obj.optString("id", "").trim();
                String name = obj.optString("name", "").trim();
                if (id.equalsIgnoreCase(target) || name.equalsIgnoreCase(target)) {
                    return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private static String sanitizeAndCleanupCopiedChats(Context context, String currentUser, String jsonStr) {
        if (context == null || currentUser == null || jsonStr == null || jsonStr.trim().isEmpty()) {
            return "[]";
        }
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        String globalLegacy = sp.getString("persisted_chats", null);

        boolean matchesLegacy = globalLegacy != null && jsonStr.trim().equals(globalLegacy.trim());

        try {
            JSONArray array = new JSONArray(jsonStr);
            JSONArray cleanedArray = new JSONArray();
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String id = obj.optString("id", "").trim();
                String name = obj.optString("name", "").trim();

                if (id.equalsIgnoreCase(currentUser) || name.equalsIgnoreCase(currentUser)) {
                    continue;
                }

                if (matchesLegacy) {
                    boolean userHasHistory = hasUserSpecificHistory(context, currentUser, id, name);
                    if (!userHasHistory) {
                        continue;
                    }
                }
                cleanedArray.put(obj);
            }
            return cleanedArray.toString();
        } catch (Exception e) {
            return jsonStr;
        }
    }

    private static boolean hasUserSpecificHistory(Context context, String user, String id, String name) {
        if (context == null || user == null) return false;
        String userKeyId = user.trim() + "_" + id.trim();
        String userKeyName = user.trim() + "_" + name.trim();

        File f1 = new File(context.getFilesDir(), "history_" + userKeyId + ".json");
        if (f1.exists() && f1.length() > 2) return true;

        File f2 = new File(context.getFilesDir(), "history_" + userKeyName + ".json");
        if (f2.exists() && f2.length() > 2) return true;

        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String j1 = prefs.getString("history_" + userKeyId, null);
        if (j1 != null && j1.length() > 2) return true;

        String j2 = prefs.getString("history_" + userKeyName, null);
        if (j2 != null && j2.length() > 2) return true;

        return false;
    }

    public static synchronized void savePersistedChatsJson(Context context, String jsonStr) {
        if (context == null || jsonStr == null) return;
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        String userKey = getPersistedChatsKey(context);
        SharedPreferences.Editor editor = sp.edit();
        editor.putString(userKey, jsonStr);
        editor.apply();
    }

    public static String getHistoryStorageKey(Context context, String nameOrAddress) {
        if (context == null || nameOrAddress == null || nameOrAddress.trim().isEmpty()) return "";
        String baseKey = getStorageKey(context, nameOrAddress);
        String user = getCurrentUser(context);
        if (user != null && !user.trim().isEmpty()) {
            return user.trim() + "_" + baseKey;
        }
        return baseKey;
    }

    public static File saveBytesToAtomicFile(Context context, String fileName, byte[] bytes) {
        if (context == null || fileName == null || bytes == null || bytes.length == 0) return null;
        try {
            File targetFile = new File(context.getFilesDir(), fileName);
            File tempFile = new File(context.getFilesDir(), "tmp_" + UUID.randomUUID().toString() + "_" + fileName);
            try (FileOutputStream fos = new FileOutputStream(tempFile)) {
                fos.write(bytes);
                fos.flush();
            }
            File savedFile = null;
            try {
                Files.move(tempFile.toPath(), targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                savedFile = targetFile;
            } catch (Exception ignored) {}
            if (savedFile == null) {
                if (targetFile.exists()) {
                    targetFile.delete();
                }
                if (tempFile.renameTo(targetFile)) {
                    savedFile = targetFile;
                } else {
                    savedFile = tempFile;
                }
            }
            if (fileName.startsWith("rec_avatar_") || fileName.startsWith("avatar_")) {
                AvatarManager.invalidateAvatarFileCache(targetFile);
            }
            return savedFile;
        } catch (Exception e) {
            Log.e("AtomicFileSave", "Failed to save atomic file " + fileName, e);
            return null;
        }
    }

    public static void markDeviceForgotten(Context context, String addressOrName) {
        if (context == null || addressOrName == null || addressOrName.trim().isEmpty()) return;
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        Set<String> set = new HashSet<>(sp.getStringSet("forgotten_devices", new HashSet<>()));
        set.add(addressOrName.trim().toLowerCase(Locale.US));
        sp.edit().putStringSet("forgotten_devices", set).apply();
    }

    public static void unmarkDeviceForgotten(Context context, String addressOrName) {
        if (context == null || addressOrName == null || addressOrName.trim().isEmpty()) return;
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        Set<String> set = sp.getStringSet("forgotten_devices", null);
        if (set != null && !set.isEmpty()) {
            Set<String> newSet = new HashSet<>(set);
            String clean = addressOrName.trim();
            boolean changed = newSet.remove(clean.toLowerCase(Locale.US));
            String sk = getStorageKey(context, clean);
            if (sk != null && !sk.isEmpty()) changed |= newSet.remove(sk.toLowerCase(Locale.US));
            String hk = getHistoryStorageKey(context, clean);
            if (hk != null && !hk.isEmpty()) changed |= newSet.remove(hk.toLowerCase(Locale.US));
            String mac = DeviceBindingManager.getSecureDeviceMac(context, clean);
            if (mac != null && !mac.isEmpty()) changed |= newSet.remove(mac.toLowerCase(Locale.US));
            if (changed) {
                sp.edit().putStringSet("forgotten_devices", newSet).apply();
            }
        }
    }

    public static boolean isDeviceForgotten(Context context, String addressOrName) {
        if (context == null || addressOrName == null || addressOrName.trim().isEmpty()) return false;
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        Set<String> set = sp.getStringSet("forgotten_devices", null);
        return set != null && set.contains(addressOrName.trim().toLowerCase(Locale.US));
    }

    public static void recordDeletedMessageTombstone(Context context, String targetUsername, String messageId) {
        if (context == null || targetUsername == null || messageId == null || messageId.trim().isEmpty()) return;
        try {
            SharedPreferences sp = context.getSharedPreferences("PrimeTombstones", Context.MODE_PRIVATE);
            String userKey = getHistoryStorageKey(context, targetUsername);
            Set<String> set = new HashSet<>(sp.getStringSet("deleted_ids_" + userKey, new HashSet<>()));
            set.add(messageId.trim());
            sp.edit().putStringSet("deleted_ids_" + userKey, set).apply();
        } catch (Exception e) {
            Log.e("ChatHistoryManager", "Failed to record tombstone", e);
        }
    }

    public static Set<String> getDeletedMessageTombstones(Context context, String targetUsername) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return new HashSet<>();
        try {
            SharedPreferences sp = context.getSharedPreferences("PrimeTombstones", Context.MODE_PRIVATE);
            String userKey = getHistoryStorageKey(context, targetUsername);
            return new HashSet<>(sp.getStringSet("deleted_ids_" + userKey, new HashSet<>()));
        } catch (Exception e) {
            return new HashSet<>();
        }
    }

    public static void clearDeletedMessageTombstones(Context context, String targetUsername) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return;
        try {
            SharedPreferences sp = context.getSharedPreferences("PrimeTombstones", Context.MODE_PRIVATE);
            String userKey = getHistoryStorageKey(context, targetUsername);
            sp.edit().remove("deleted_ids_" + userKey).apply();
        } catch (Exception ignored) {}
    }

    public static void recordChatDeletedTombstone(Context context, String targetUsername) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return;
        try {
            SharedPreferences sp = context.getSharedPreferences("PrimeTombstones", Context.MODE_PRIVATE);
            String userKey = getHistoryStorageKey(context, targetUsername);
            sp.edit()
                    .putBoolean("chat_deleted_" + userKey, true)
                    .putLong("chat_deleted_at_" + userKey, System.currentTimeMillis())
                    .apply();
        } catch (Exception ignored) {}
    }

    public static boolean isChatDeletedTombstone(Context context, String targetUsername) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return false;
        try {
            SharedPreferences sp = context.getSharedPreferences("PrimeTombstones", Context.MODE_PRIVATE);
            String userKey = getHistoryStorageKey(context, targetUsername);
            return sp.getBoolean("chat_deleted_" + userKey, false);
        } catch (Exception e) {
            return false;
        }
    }

    public static long getChatDeletedAt(Context context, String targetUsername) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return 0L;
        try {
            SharedPreferences sp = context.getSharedPreferences("PrimeTombstones", Context.MODE_PRIVATE);
            String userKey = getHistoryStorageKey(context, targetUsername);
            return sp.getLong("chat_deleted_at_" + userKey, 0L);
        } catch (Exception e) {
            return 0L;
        }
    }

    public static void clearChatDeletedTombstone(Context context, String targetUsername) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return;
        try {
            SharedPreferences sp = context.getSharedPreferences("PrimeTombstones", Context.MODE_PRIVATE);
            String userKey = getHistoryStorageKey(context, targetUsername);
            sp.edit()
                    .remove("chat_deleted_" + userKey)
                    .remove("chat_deleted_at_" + userKey)
                    .apply();
        } catch (Exception ignored) {}
    }

    public static void setPendingDeleteSync(Context context, String key, boolean pending) {
        if (context == null || key == null || key.trim().isEmpty()) return;
        try {
            SharedPreferences sp = context.getSharedPreferences("PrimeTombstones", Context.MODE_PRIVATE);
            String userKey = getHistoryStorageKey(context, key);
            String rawKey = key.trim().toLowerCase(Locale.US);
            SharedPreferences.Editor ed = sp.edit();
            if (pending) {
                ed.putBoolean("pending_delete_sync_" + userKey, true);
                ed.putBoolean("pending_delete_sync_" + rawKey, true);
            } else {
                ed.remove("pending_delete_sync_" + userKey);
                ed.remove("pending_delete_sync_" + rawKey);
            }
            ed.apply();
        } catch (Exception ignored) {}
    }

    public static boolean hasPendingDeleteSync(Context context, String key) {
        if (context == null || key == null || key.trim().isEmpty()) return false;
        try {
            SharedPreferences sp = context.getSharedPreferences("PrimeTombstones", Context.MODE_PRIVATE);
            String userKey = getHistoryStorageKey(context, key);
            String rawKey = key.trim().toLowerCase(Locale.US);
            return sp.getBoolean("pending_delete_sync_" + userKey, false)
                    || sp.getBoolean("pending_delete_sync_" + rawKey, false);
        } catch (Exception e) {
            return false;
        }
    }

    public static void clearDeletionStateForFreshChat(Context context, String targetUsername, String deviceAddress) {
        if (context == null) return;
        Context appContext = context.getApplicationContext();
        if (targetUsername != null && !targetUsername.trim().isEmpty()) {
            unmarkDeviceForgotten(appContext, targetUsername);
            clearChatDeletedTombstone(appContext, targetUsername);
            setPendingDeleteSync(appContext, targetUsername, false);
            PrimeBluetoothService.allowReconnect(appContext, targetUsername);
        }
        if (deviceAddress != null && !deviceAddress.trim().isEmpty()) {
            unmarkDeviceForgotten(appContext, deviceAddress);
            clearChatDeletedTombstone(appContext, deviceAddress);
            setPendingDeleteSync(appContext, deviceAddress, false);
            PrimeBluetoothService.allowReconnect(appContext, deviceAddress);
            BluetoothConnectionManager.getInstance().unblockMacAddress(deviceAddress);
        }
    }

    public static void deleteHistory(Context context, String targetUsername) {
        deleteHistoryCompletely(context, targetUsername, null);
    }

    public static void deleteHistoryCompletely(Context context, String targetUsername, String deviceAddress) {
        if (context == null) return;
        Context appContext = context.getApplicationContext();
        if (targetUsername != null && !targetUsername.isEmpty()) {
            recordChatDeletedTombstone(appContext, targetUsername);
            PrimeBluetoothService.cancelReconnect(appContext, targetUsername);
        }
        if (deviceAddress != null && !deviceAddress.isEmpty()) {
            recordChatDeletedTombstone(appContext, deviceAddress);
            BluetoothConnectionManager.getInstance().blockMacAddress(deviceAddress, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted completely");
            PrimeBluetoothService.cancelReconnect(appContext, deviceAddress);
        }

        List<String> keysToDelete = new ArrayList<>();
        if (targetUsername != null && !targetUsername.trim().isEmpty()) {
            String tu = targetUsername.trim();
            keysToDelete.add(tu);
            String sk = getStorageKey(appContext, tu);
            if (sk != null && !sk.isEmpty() && !keysToDelete.contains(sk)) keysToDelete.add(sk);
            String hk = getHistoryStorageKey(appContext, tu);
            if (hk != null && !hk.isEmpty() && !keysToDelete.contains(hk)) keysToDelete.add(hk);
            String secureMac = DeviceBindingManager.getSecureDeviceMac(appContext, tu);
            if (secureMac != null && !secureMac.isEmpty() && !keysToDelete.contains(secureMac)) keysToDelete.add(secureMac);
        }
        if (deviceAddress != null && !deviceAddress.trim().isEmpty()) {
            String da = deviceAddress.trim();
            if (!keysToDelete.contains(da)) keysToDelete.add(da);
            String sk = getStorageKey(appContext, da);
            if (sk != null && !sk.isEmpty() && !keysToDelete.contains(sk)) keysToDelete.add(sk);
            String hk = getHistoryStorageKey(appContext, da);
            if (hk != null && !hk.isEmpty() && !keysToDelete.contains(hk)) keysToDelete.add(hk);
            String secureMac = DeviceBindingManager.getSecureDeviceMac(appContext, da);
            if (secureMac != null && !secureMac.isEmpty() && !keysToDelete.contains(secureMac)) keysToDelete.add(secureMac);
        }

        for (String k : keysToDelete) {
            markDeviceForgotten(appContext, k);
            recordChatDeletedTombstone(appContext, k);
            clearDraft(appContext, k);
            clearPinnedMessage(appContext, k);
        }

        // 0. Synchronously clear memoryCache, history prefs, localDb contact metadata, and persisted_chats JSON
        // so ChatListActivity.reloadChatsFromDb() never reads stale data after CHAT_DELETED broadcast.
        synchronized (memoryCache) {
            for (String key : keysToDelete) {
                if (key == null || key.isEmpty()) continue;
                memoryCache.remove(key);
                Iterator<String> it = memoryCache.keySet().iterator();
                while (it.hasNext()) {
                    String k = it.next();
                    if (k != null && k.equalsIgnoreCase(key)) {
                        it.remove();
                    }
                }
            }
        }

        SharedPreferences historyPrefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor historyEdit = historyPrefs.edit();
        for (String key : keysToDelete) {
            historyEdit.remove("history_" + key);
        }
        String currentUser = getCurrentUser(appContext);
        Map<String, ?> allHistoryKeys = historyPrefs.getAll();
        for (String key : allHistoryKeys.keySet()) {
            for (String tKey : keysToDelete) {
                if (tKey != null && !tKey.isEmpty()) {
                    if (key.equalsIgnoreCase("history_" + tKey) ||
                        (currentUser != null && !currentUser.isEmpty() && key.equalsIgnoreCase("history_" + currentUser + "_" + tKey))) {
                        historyEdit.remove(key);
                    }
                }
            }
        }
        historyEdit.apply();

        SharedPreferences localDb = appContext.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        SharedPreferences.Editor dbEdit = localDb.edit();
        for (String tKey : keysToDelete) {
            if (tKey == null || tKey.isEmpty()) continue;
            dbEdit.remove("last_seen_" + tKey);
            dbEdit.remove("typing_until_" + tKey);
            dbEdit.remove("activity_state_" + tKey);
            dbEdit.remove("contact_name_" + tKey);
            dbEdit.remove("contact_avatar_" + tKey);
            dbEdit.remove("contact_avatar_history_" + tKey);
            dbEdit.remove("contact_cover_" + tKey);
            dbEdit.remove("contact_username_" + tKey);
            dbEdit.remove("contact_status_" + tKey);
            dbEdit.remove("mute_until_" + tKey);
            dbEdit.remove("is_pinned_" + tKey);
            dbEdit.remove("pinned_order_" + tKey);
            dbEdit.remove("reader_mode_" + tKey);
            dbEdit.remove("chat_wallpaper_for_" + tKey.toLowerCase(Locale.US));
            dbEdit.remove(tKey + "_avatar");
            dbEdit.remove(tKey + "_avatarUri");
            dbEdit.remove(tKey + "_name");
            DeviceBindingManager.removeSecureDeviceMac(appContext, tKey);
        }
        dbEdit.apply();

        try {
            String json = getPersistedChatsJson(appContext);
            JSONArray array = new JSONArray(json);
            JSONArray newArray = new JSONArray();
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String objName = obj.optString("name", "");
                String objId = obj.optString("id", "");

                boolean matchesKey = false;
                for (String tKey : keysToDelete) {
                    if (tKey != null && !tKey.isEmpty()) {
                        if (tKey.equalsIgnoreCase(objName) || tKey.equalsIgnoreCase(objId)) {
                            matchesKey = true;
                            break;
                        }
                    }
                }

                if (!matchesKey) {
                    newArray.put(obj);
                }
            }
            savePersistedChatsJson(appContext, newArray.toString());
        } catch (Exception e) {
            e.printStackTrace();
        }

        DeviceBindingManager.unbindDeviceSecurely(appContext, targetUsername, deviceAddress);
        ChatListNotifier.INSTANCE.notifyChanged();
        ChatListNotifier.emitEvent(ChatEvent.GeneralUpdate.INSTANCE);

        // Asynchronous physical file cleanup on disk
        executor.execute(() -> {
            for (String key : keysToDelete) {
                List<ChatMessage> history = loadMessagesFromDisk(appContext, key);
                for (ChatMessage msg : history) {
                    if (msg.getImagePath() != null && !msg.getImagePath().isEmpty()) {
                        try {
                            File file = new File(msg.getImagePath());
                            if (file.exists()) file.delete();
                        } catch (Exception ignored) {}
                    }
                    List<ChatMessage.MediaItem> items = msg.getMediaItems();
                    if (items != null) {
                        for (ChatMessage.MediaItem item : items) {
                            if (item != null && item.path != null && !item.path.isEmpty()) {
                                try {
                                    File f = new File(item.path);
                                    if (f.exists()) f.delete();
                                } catch (Exception ignored) {}
                            }
                        }
                    }
                }
                File jsonFile = new File(appContext.getFilesDir(), "history_" + key + ".json");
                if (jsonFile.exists()) jsonFile.delete();
            }

            try {
                File[] files = appContext.getFilesDir().listFiles();
                if (files != null) {
                    for (File f : files) {
                        String name = f.getName().toLowerCase(Locale.US);
                        for (String tKey : keysToDelete) {
                            if (tKey != null && !tKey.isEmpty()) {
                                String lowerKey = tKey.toLowerCase(Locale.US);
                                if (name.equals("history_" + lowerKey + ".json") ||
                                    name.startsWith("rec_avatar_" + lowerKey) ||
                                    name.startsWith("rec_cover_" + lowerKey) ||
                                    name.startsWith("avatar_" + lowerKey)) {
                                    f.delete();
                                }
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}

            try {
                File[] cacheFiles = appContext.getCacheDir().listFiles();
                if (cacheFiles != null) {
                    for (File f : cacheFiles) {
                        String name = f.getName().toLowerCase(Locale.US);
                        for (String tKey : keysToDelete) {
                            if (tKey != null && !tKey.isEmpty()) {
                                String lowerKey = tKey.toLowerCase(Locale.US);
                                if (name.startsWith("cache_img_" + lowerKey) || name.startsWith("rec_avatar_" + lowerKey)) {
                                    f.delete();
                                }
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
        });
    }

    public static void unpairBluetoothDevice(Context context, String targetUsername, String deviceAddress) {
        DeviceBindingManager.unbindDeviceSecurely(context, targetUsername, deviceAddress);
    }

    public static void updatePersistedChatAvatar(Context context, String username, String deviceAddress, String avatarUri) {
        if (context == null) return;
        if ((username == null || username.isEmpty()) && (deviceAddress == null || deviceAddress.isEmpty())) return;
        try {
            String json = getPersistedChatsJson(context);
            org.json.JSONArray array = new org.json.JSONArray(json);
            boolean updated = false;
            for (int i = 0; i < array.length(); i++) {
                org.json.JSONObject obj = array.getJSONObject(i);
                String objName = obj.optString("name", "");
                String objId = obj.optString("id", "");
                if ((username != null && !username.isEmpty() && (username.equalsIgnoreCase(objName) || username.equalsIgnoreCase(objId))) ||
                    (deviceAddress != null && !deviceAddress.isEmpty() && (deviceAddress.equalsIgnoreCase(objId) || deviceAddress.equalsIgnoreCase(objName)))) {
                    if (avatarUri != null) {
                        obj.put("avatarUri", avatarUri);
                    } else {
                        obj.remove("avatarUri");
                    }
                    updated = true;
                }
            }
            if (updated) {
                savePersistedChatsJson(context, array.toString());
                ChatListNotifier.INSTANCE.notifyChanged();
            }
        } catch (Exception e) {
            Log.e("ChatHistoryManager", "Failed to update persisted_chats avatar", e);
        }
    }

    public static void syncPersistedChatPreview(Context context, String targetUsername, ChatMessage lastMsg, boolean incrementUnread) {
        if (context == null || targetUsername == null || targetUsername.trim().isEmpty()) return;
        try {
            Context appContext = context.getApplicationContext();
            String json = getPersistedChatsJson(appContext);
            JSONArray array = new JSONArray(json);
            JSONArray newArray = new JSONArray();
            boolean updated = false;

            String timeStr = lastMsg != null && lastMsg.getTime() != null ? lastMsg.getTime() : new java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(new java.util.Date());
            String textStr = lastMsg != null ? ChatMessage.getSummaryDescription(lastMsg) : "";
            long timestamp = lastMsg != null ? lastMsg.getTimestamp() : System.currentTimeMillis();
            String msgStatus = lastMsg != null && lastMsg.getMessageStatus() != null ? lastMsg.getMessageStatus().name() : "SENT";

            String resolvedMac = DeviceBindingManager.getSecureDeviceMac(appContext, targetUsername);
            String storageKey = getStorageKey(appContext, targetUsername);

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String name = obj.optString("name", "");
                String id = obj.optString("id", "");

                boolean isMatch = targetUsername.equalsIgnoreCase(name) || targetUsername.equalsIgnoreCase(id) ||
                                  (storageKey != null && !storageKey.isEmpty() && (storageKey.equalsIgnoreCase(name) || storageKey.equalsIgnoreCase(id))) ||
                                  (resolvedMac != null && !resolvedMac.isEmpty() && (resolvedMac.equalsIgnoreCase(id) || resolvedMac.equalsIgnoreCase(name)));

                if (isMatch) {
                    obj.put("lastMessage", textStr);
                    obj.put("time", timeStr);
                    obj.put("timestamp", timestamp);
                    obj.put("messageStatus", msgStatus);
                    if (incrementUnread) {
                        int count = obj.optInt("unreadCount", 0);
                        obj.put("unreadCount", count + 1);
                    }
                    String mediaPath = getLastMediaPreviewPath(appContext, targetUsername, id);
                    if (mediaPath != null && !mediaPath.isEmpty()) {
                        obj.put("mediaPreviewPath", mediaPath);
                    } else {
                        obj.remove("mediaPreviewPath");
                    }
                    newArray.put(obj);
                    updated = true;
                } else {
                    newArray.put(obj);
                }
            }

            if (updated) {
                savePersistedChatsJson(appContext, newArray.toString());
                ChatListNotifier.INSTANCE.notifyChanged();
            }
        } catch (Exception e) {
            Log.e("ChatHistoryManager", "Failed to sync persisted chat preview", e);
        }
    }

    public static void deleteSingleMessage(Context context, String targetUsername, String messageId) {
        if (targetUsername == null || targetUsername.isEmpty() || messageId == null || messageId.isEmpty()) return;
        Context appContext = context.getApplicationContext();
        String userKey = getHistoryStorageKey(appContext, targetUsername);
        String cleanId = messageId.trim();

        recordDeletedMessageTombstone(appContext, targetUsername, cleanId);

        synchronized (memoryCache) {
            List<ChatMessage> history = memoryCache.get(userKey);
            if (history == null) {
                history = loadMessagesFromDisk(appContext, targetUsername);
            }
            boolean removed = false;
            for (int i = 0; i < history.size(); i++) {
                ChatMessage m = history.get(i);
                if (m != null && m.getMessageId() != null && cleanId.equalsIgnoreCase(m.getMessageId().trim())) {
                    ChatMessage msg = history.remove(i);
                    removed = true;
                    if (msg.getImagePath() != null && !msg.getImagePath().isEmpty()) {
                        try {
                            File file = new File(msg.getImagePath());
                            if (file.exists()) file.delete();
                        } catch (Exception ignored) {}
                    }
                    break;
                }
            }
            if (!removed) {
                for (int i = 0; i < history.size(); i++) {
                    ChatMessage m = history.get(i);
                    if (m != null && m.getMessageId() != null && (m.getMessageId().contains(cleanId) || cleanId.contains(m.getMessageId()))) {
                        ChatMessage msg = history.remove(i);
                        if (msg.getImagePath() != null && !msg.getImagePath().isEmpty()) {
                            try {
                                File file = new File(msg.getImagePath());
                                if (file.exists()) file.delete();
                            } catch (Exception ignored) {}
                        }
                        break;
                    }
                }
            }
            memoryCache.put(userKey, new ArrayList<>(history));
        }

        removePinnedMessage(appContext, targetUsername, null, cleanId);

        executor.execute(() -> {
            List<ChatMessage> snapshot;
            synchronized (memoryCache) {
                List<ChatMessage> cached = memoryCache.get(userKey);
                snapshot = cached != null ? new ArrayList<>(cached) : new ArrayList<>();
            }
            Runnable existing = pendingSaves.remove(userKey);
            if (existing != null) {
                saveHandler.removeCallbacks(existing);
            }
            flushHistoryToDisk(appContext, targetUsername, snapshot);
            ChatMessage lastMsg = snapshot.isEmpty() ? null : snapshot.get(snapshot.size() - 1);
            syncPersistedChatPreview(appContext, targetUsername, lastMsg, false);
            ChatListNotifier.emitEvent(new ChatEvent.ChatHistoryUpdated(targetUsername, null));
        });
    }

    public static void saveMessage(Context context, String targetUsername, ChatMessage message) {
        if (context == null || targetUsername == null || targetUsername.isEmpty() || message == null) return;

        Context appContext = context.getApplicationContext();
        unmarkDeviceForgotten(appContext, targetUsername);
        clearChatDeletedTombstone(appContext, targetUsername);
        String userKey = getHistoryStorageKey(appContext, targetUsername);

        synchronized (memoryCache) {
            List<ChatMessage> history = memoryCache.get(userKey);
            if (history != null) {
                upsertMessageInList(history, message);
                history = deduplicateMessagesList(history);
                memoryCache.put(userKey, new ArrayList<>(history));
            }
        }

        executor.execute(() -> {
            if (message.getImageBitmap() != null && (message.getImagePath() == null || message.getImagePath().isEmpty())) {
                String path = saveBitmapToFile(appContext, message.getImageBitmap(), message.getTimestamp());
                if (path != null) {
                    message.setImagePath(path);
                }
            }

            List<ChatMessage> snapshot;
            synchronized (memoryCache) {
                List<ChatMessage> cached = memoryCache.get(userKey);
                if (cached == null) {
                    cached = loadMessagesFromDisk(appContext, targetUsername);
                    upsertMessageInList(cached, message);
                    cached = deduplicateMessagesList(cached);
                    memoryCache.put(userKey, new ArrayList<>(cached));
                }
                snapshot = new ArrayList<>(cached);
            }
            saveHistoryList(appContext, targetUsername, snapshot);
            syncPersistedChatPreview(appContext, targetUsername, message, false);

            if (message.isOutgoing()) {
                ChatListNotifier.emitEvent(new ChatEvent.MessageSent(targetUsername, message));
            } else {
                ChatListNotifier.emitEvent(new ChatEvent.MessageReceived(targetUsername, message));
            }
        });
    }

    private static void upsertMessageInList(List<ChatMessage> history, ChatMessage message) {
        boolean updated = false;
        String msgId = message.getMessageId();
        boolean hasId = msgId != null && !msgId.trim().isEmpty();
        if (hasId) {
            String cleanId = msgId.trim();
            for (int i = 0; i < history.size(); i++) {
                ChatMessage existing = history.get(i);
                if (existing != null && existing.getMessageId() != null && cleanId.equals(existing.getMessageId().trim())) {
                    history.set(i, message);
                    updated = true;
                    break;
                }
            }
        } else {
            for (int i = 0; i < history.size(); i++) {
                ChatMessage existing = history.get(i);
                if (existing != null && existing.getTimestamp() == message.getTimestamp() &&
                    java.util.Objects.equals(existing.getSenderLogin(), message.getSenderLogin()) &&
                    java.util.Objects.equals(existing.getText(), message.getText())) {
                    history.set(i, message);
                    updated = true;
                    break;
                }
            }
        }
        if (!updated) {
            history.add(message);
        }
    }

    public static void updateMessageText(Context context, String targetUsername, String messageId, String newText) {
        if (context == null || targetUsername == null || targetUsername.isEmpty() || messageId == null || messageId.isEmpty()) return;

        executor.execute(() -> {
            Context appContext = context.getApplicationContext();
            List<ChatMessage> history = loadMessages(appContext, targetUsername);
            boolean updated = false;
            String cleanId = messageId.trim();
            ChatMessage updatedMsg = null;
            for (int i = 0; i < history.size(); i++) {
                ChatMessage m = history.get(i);
                if (cleanId.equals(m.getMessageId()) || (m.getMessageId() != null && m.getMessageId().trim().equals(cleanId))) {
                    m.setEdited(true);
                    m.setText(newText);
                    updated = true;
                    updatedMsg = m;
                    break;
                }
            }
            if (!updated) {
                for (int i = 0; i < history.size(); i++) {
                    ChatMessage m = history.get(i);
                    if (m.getMessageId() != null && (cleanId.contains(m.getMessageId()) || m.getMessageId().contains(cleanId))) {
                        m.setEdited(true);
                        m.setText(newText);
                        updated = true;
                        updatedMsg = m;
                        break;
                    }
                }
            }
            if (!updated && !history.isEmpty()) {
                for (int i = history.size() - 1; i >= 0; i--) {
                    ChatMessage m = history.get(i);
                    if (!m.isOutgoing()) {
                        m.setEdited(true);
                        m.setText(newText);
                        updated = true;
                        updatedMsg = m;
                        break;
                    }
                }
            }
            if (updated) {
                saveHistoryList(appContext, targetUsername, history);
                String preview = NotesHelper.isNotesTarget(targetUsername)
                        ? NotesHelper.formatChecklistSummary(updatedMsg.getText())
                        : ChatMessage.getSummaryDescription(updatedMsg);
                updatePinnedMessageText(appContext, targetUsername, null, updatedMsg.getMessageId(), preview);
                if (history.get(history.size() - 1) == updatedMsg) {
                    syncPersistedChatPreview(appContext, targetUsername, updatedMsg, false);
                }
                ChatListNotifier.emitEvent(ChatEvent.GeneralUpdate.INSTANCE);
                ChatListNotifier.INSTANCE.notifyChanged();
            }
        });
    }

    public static void updateEditedMessage(Context context, String targetUsername, ChatMessage editedMessage) {
        if (context == null || targetUsername == null || targetUsername.isEmpty() || editedMessage == null || editedMessage.getMessageId() == null) return;
        final String cleanId = editedMessage.getMessageId().trim();
        if (cleanId.isEmpty()) return;

        executor.execute(() -> {
            Context appContext = context.getApplicationContext();
            List<ChatMessage> history = loadMessages(appContext, targetUsername);
            ChatMessage updatedMsg = null;
            for (int i = 0; i < history.size(); i++) {
                ChatMessage m = history.get(i);
                if (m != null && m.getMessageId() != null && cleanId.equals(m.getMessageId().trim())) {
                    m.setEdited(true);
                    m.setText(editedMessage.getText());
                    m.setImagePath(editedMessage.getImagePath());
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
                    updatedMsg = m;
                    break;
                }
            }
            if (updatedMsg == null) {
                editedMessage.setEdited(true);
                upsertMessageInList(history, editedMessage);
                updatedMsg = editedMessage;
            }
            saveHistoryList(appContext, targetUsername, history);
            String preview = NotesHelper.isNotesTarget(targetUsername)
                    ? NotesHelper.formatNotePreview(updatedMsg)
                    : ChatMessage.getSummaryDescription(updatedMsg);
            updatePinnedMessageText(appContext, targetUsername, null, updatedMsg.getMessageId(), preview);
            if (!history.isEmpty() && history.get(history.size() - 1) == updatedMsg) {
                syncPersistedChatPreview(appContext, targetUsername, updatedMsg, false);
            }
            ChatListNotifier.emitEvent(ChatEvent.GeneralUpdate.INSTANCE);
            ChatListNotifier.INSTANCE.notifyChanged();
        });
    }

    public static void markOutgoingMessagesAsRead(Context context, String targetUsername, String readMsgId) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return;
        executor.execute(() -> {
            Context appContext = context.getApplicationContext();
            List<ChatMessage> history = loadMessages(appContext, targetUsername);
            if (history.isEmpty()) return;

            String cleanId = readMsgId;
            boolean markAll = (readMsgId == null || readMsgId.isEmpty() || "READ_ALL".equalsIgnoreCase(readMsgId));
            if (readMsgId != null && readMsgId.startsWith("READ_ALL:::")) {
                cleanId = readMsgId.substring(11);
            }

            int targetIdx = history.size() - 1;
            if (!markAll && cleanId != null && !cleanId.isEmpty()) {
                for (int i = 0; i < history.size(); i++) {
                    if (cleanId.equals(history.get(i).getMessageId())) {
                        targetIdx = i;
                        break;
                    }
                }
            }

            boolean changed = false;
            for (int i = 0; i <= targetIdx && i < history.size(); i++) {
                ChatMessage m = history.get(i);
                if (m.isOutgoing() && m.getMessageStatus() != MessageStatus.READ) {
                    m.setMessageStatus(MessageStatus.READ);
                    changed = true;
                }
            }

            if (changed) {
                saveHistoryList(appContext, targetUsername, history);
                ChatListNotifier.emitEvent(ChatEvent.GeneralUpdate.INSTANCE);
            }
        });
    }

    public static void markIncomingMessagesAsRead(Context context, String targetUsername, String readMsgId) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return;
        executor.execute(() -> {
            Context appContext = context.getApplicationContext();
            List<ChatMessage> history = loadMessages(appContext, targetUsername);
            if (history.isEmpty()) return;

            String cleanId = readMsgId;
            boolean markAll = (readMsgId == null || readMsgId.isEmpty() || "READ_ALL".equalsIgnoreCase(readMsgId));
            if (readMsgId != null && readMsgId.startsWith("READ_ALL:::")) {
                cleanId = readMsgId.substring(11);
            }

            int targetIdx = history.size() - 1;
            if (!markAll && cleanId != null && !cleanId.isEmpty()) {
                for (int i = 0; i < history.size(); i++) {
                    if (cleanId.equals(history.get(i).getMessageId())) {
                        targetIdx = i;
                        break;
                    }
                }
            }

            boolean changed = false;
            for (int i = 0; i <= targetIdx && i < history.size(); i++) {
                ChatMessage m = history.get(i);
                if (!m.isOutgoing() && m.getMessageStatus() != MessageStatus.READ) {
                    m.setMessageStatus(MessageStatus.READ);
                    changed = true;
                }
            }

            if (changed) {
                saveHistoryList(appContext, targetUsername, history);
            }
            clearUnreadCountInPersistedChats(appContext, targetUsername);
            ChatListNotifier.emitEvent(ChatEvent.GeneralUpdate.INSTANCE);
        });
    }

    public static void clearUnreadCountInPersistedChats(Context context, String targetUsername) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return;
        try {
            SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
            String userKey = getPersistedChatsKey(context);
            String json = getPersistedChatsJson(context);
            JSONArray array = new JSONArray(json);
            JSONArray newArray = new JSONArray();
            boolean updated = false;

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String name = obj.optString("name", "");
                String id = obj.optString("id", "");

                if (targetUsername.equalsIgnoreCase(name) || targetUsername.equalsIgnoreCase(id)) {
                    obj.put("unreadCount", 0);
                    updated = true;
                }
                newArray.put(obj);
            }

            if (updated) {
                sp.edit().putString(userKey, newArray.toString()).apply();
            }
            PrimeNotification.cancelNotificationForUser(context, targetUsername, null);
        } catch (Exception e) {
            Log.e("ChatHistoryManager", "Failed to clear unread count in persisted_chats", e);
        }
    }

    public static void updateMessageStatus(Context context, String targetUsername, String messageId, MessageStatus newStatus) {
        if (context == null || targetUsername == null || targetUsername.isEmpty() || messageId == null || newStatus == null) return;
        executor.execute(() -> {
            Context appContext = context.getApplicationContext();
            List<ChatMessage> history = loadMessages(appContext, targetUsername);
            boolean changed = false;
            for (ChatMessage m : history) {
                if (messageId.equals(m.getMessageId())) {
                    m.setMessageStatus(newStatus);
                    changed = true;
                    break;
                }
            }
            if (changed) {
                saveHistoryList(appContext, targetUsername, history);
                ChatListNotifier.emitEvent(new ChatEvent.MessageStatusChanged(targetUsername, messageId, newStatus));
            }
        });
    }

    public static String getStorageKey(Context context, String nameOrAddress) {
        if (context == null || nameOrAddress == null || nameOrAddress.trim().isEmpty()) return "";
        String clean = nameOrAddress.trim();
        if (NotesHelper.isNotesTarget(clean)) {
            return NotesHelper.NOTES_CANONICAL_NAME;
        }

        if (BluetoothAdapter.checkBluetoothAddress(clean.toUpperCase(Locale.US))) {
            String currentUser = getCurrentUser(context);
            SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
            String upperMac = clean.toUpperCase(Locale.US);
            String mappedName = null;
            if (currentUser != null && !currentUser.trim().isEmpty()) {
                mappedName = sp.getString("contact_name_" + currentUser.trim() + "_" + upperMac, null);
                if (mappedName == null || mappedName.trim().isEmpty()) {
                    mappedName = sp.getString("contact_name_" + currentUser.trim() + "_" + clean, null);
                }
            }
            if (mappedName == null || mappedName.trim().isEmpty()) {
                mappedName = sp.getString("contact_name_" + upperMac, null);
            }
            if (mappedName == null || mappedName.trim().isEmpty()) {
                mappedName = sp.getString("contact_name_" + clean, null);
            }
            if (mappedName == null || mappedName.trim().isEmpty()) {
                mappedName = AvatarManager.getContactDisplayName(context, clean, clean, null);
            }
            if (mappedName != null && !mappedName.trim().isEmpty() && !BluetoothAdapter.checkBluetoothAddress(mappedName.trim()) && !"Собеседник".equals(mappedName.trim())) {
                String canonicalName = mappedName.trim();
                try {
                    String prefix = currentUser != null && !currentUser.trim().isEmpty() ? currentUser.trim() + "_" : "";
                    File macFile = new File(context.getFilesDir(), "history_" + prefix + clean + ".json");
                    File nameFile = new File(context.getFilesDir(), "history_" + prefix + canonicalName + ".json");
                    if (macFile.exists() && !nameFile.exists()) {
                        macFile.renameTo(nameFile);
                    }
                } catch (Exception ignored) {}
                return canonicalName;
            }
        }
        return clean;
    }

    public static String getDisplayNameForAddress(Context context, String addressOrName) {
        if (context == null || addressOrName == null || addressOrName.trim().isEmpty()) return "Собеседник";
        String clean = addressOrName.trim();

        if (BluetoothAdapter.checkBluetoothAddress(clean.toUpperCase(Locale.US))) {
            String currentUser = getCurrentUser(context);
            SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
            String upperMac = clean.toUpperCase(Locale.US);
            String mappedName = null;
            if (currentUser != null && !currentUser.trim().isEmpty()) {
                mappedName = sp.getString("contact_name_" + currentUser.trim() + "_" + upperMac, null);
                if (mappedName == null || mappedName.trim().isEmpty()) {
                    mappedName = sp.getString("contact_name_" + currentUser.trim() + "_" + clean, null);
                }
            }
            if (mappedName == null || mappedName.trim().isEmpty()) {
                mappedName = sp.getString("contact_name_" + upperMac, null);
            }
            if (mappedName == null || mappedName.trim().isEmpty()) {
                mappedName = sp.getString("contact_name_" + clean, null);
            }
            if (mappedName == null || mappedName.trim().isEmpty()) {
                mappedName = AvatarManager.getContactDisplayName(context, clean, clean, null);
            }
            if (mappedName != null && !mappedName.trim().isEmpty() && !BluetoothAdapter.checkBluetoothAddress(mappedName.trim())) {
                return mappedName.trim();
            }
            try {
                String json = getPersistedChatsJson(context);
                JSONArray array = new JSONArray(json);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject obj = array.getJSONObject(i);
                    String id = obj.optString("id", "");
                    String name = obj.optString("name", "");
                    if (clean.equalsIgnoreCase(id) && !name.trim().isEmpty() && !BluetoothAdapter.checkBluetoothAddress(name.trim())) {
                        return name.trim();
                    }
                }
            } catch (Exception ignored) {}
        }
        return clean;
    }

    private static void migrateLegacyHistoryFileIfNeeded(Context context, String userKey, String baseKey) {
        if (context == null || userKey == null || baseKey == null || userKey.equalsIgnoreCase(baseKey)) return;
        try {
            File userFile = new File(context.getFilesDir(), "history_" + userKey + ".json");
            File baseFile = new File(context.getFilesDir(), "history_" + baseKey + ".json");
            if (!userFile.exists() && baseFile.exists()) {
                baseFile.renameTo(userFile);
            }
            SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            if (!prefs.contains("history_" + userKey) && prefs.contains("history_" + baseKey)) {
                String val = prefs.getString("history_" + baseKey, null);
                if (val != null) {
                    prefs.edit().putString("history_" + userKey, val).remove("history_" + baseKey).apply();
                }
            }
        } catch (Exception ignored) {}
    }

    public static boolean hasHistory(Context context, String targetUsername) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return false;

        String userKey = getHistoryStorageKey(context, targetUsername);
        String baseKey = getStorageKey(context, targetUsername);
        String currentUser = getCurrentUser(context);

        if (currentUser != null && !currentUser.trim().isEmpty() && !userKey.equalsIgnoreCase(baseKey)) {
            migrateLegacyHistoryFileIfNeeded(context, userKey, baseKey);
        }

        File file = new File(context.getFilesDir(), "history_" + userKey + ".json");
        if (file.exists() && file.length() > 2) return true;

        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String json = prefs.getString("history_" + userKey, null);

        if (json == null || json.isEmpty()) {
            if (currentUser == null || currentUser.trim().isEmpty()) {
                File altFile = new File(context.getFilesDir(), "history_" + baseKey + ".json");
                if (altFile.exists() && altFile.length() > 2) return true;
                json = prefs.getString("history_" + baseKey, null);
            }
        }

        return json != null && json.length() > 2;
    }

    public static List<ChatMessage> loadMessagesFromCacheOnly(Context context, String targetUsername) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return null;
        String userKey = getHistoryStorageKey(context, targetUsername);
        synchronized (memoryCache) {
            List<ChatMessage> cached = memoryCache.get(userKey);
            if (cached != null) {
                return new ArrayList<>(cached);
            }
        }
        return null;
    }

    public static List<ChatMessage> loadMessages(Context context, String targetUsername) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return new ArrayList<>();

        String userKey = getHistoryStorageKey(context, targetUsername);
        synchronized (memoryCache) {
            List<ChatMessage> cached = memoryCache.get(userKey);
            if (cached != null) {
                return new ArrayList<>(cached);
            }
        }

        List<ChatMessage> diskList = loadMessagesFromDisk(context, targetUsername);
        synchronized (memoryCache) {
            memoryCache.put(userKey, new ArrayList<>(diskList));
        }
        return new ArrayList<>(diskList);
    }

    private static List<ChatMessage> loadMessagesFromDisk(Context context, String targetUsername) {
        List<ChatMessage> list = new ArrayList<>();
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return list;

        String userKey = getHistoryStorageKey(context, targetUsername);
        String baseKey = getStorageKey(context, targetUsername);
        String currentUser = getCurrentUser(context);

        if (currentUser != null && !currentUser.trim().isEmpty() && !userKey.equalsIgnoreCase(baseKey)) {
            migrateLegacyHistoryFileIfNeeded(context, userKey, baseKey);
        }

        String json = null;

        File file = new File(context.getFilesDir(), "history_" + userKey + ".json");
        if (file.exists()) {
            try {
                android.util.AtomicFile atomicFile = new android.util.AtomicFile(file);
                json = new String(atomicFile.readFully(), java.nio.charset.StandardCharsets.UTF_8);
            } catch (Exception e) {
                Log.e("ChatHistoryManager", "Failed to read history file", e);
            }
        }

        if ((json == null || json.isEmpty()) && (currentUser == null || currentUser.trim().isEmpty())) {
            File altFile = new File(context.getFilesDir(), "history_" + baseKey + ".json");
            if (altFile.exists()) {
                try {
                    android.util.AtomicFile atomicFile = new android.util.AtomicFile(altFile);
                    json = new String(atomicFile.readFully(), java.nio.charset.StandardCharsets.UTF_8);
                } catch (Exception e) {
                    Log.e("ChatHistoryManager", "Failed to read alt history file", e);
                }
            }
        }

        if (json == null || json.isEmpty()) {
            SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            json = prefs.getString("history_" + userKey, null);

            if ((json == null || json.isEmpty()) && (currentUser == null || currentUser.trim().isEmpty())) {
                json = prefs.getString("history_" + baseKey, null);
            }
        }

        if (json != null && !json.isEmpty()) {
            try {
                JSONArray array = new JSONArray(json);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject obj = array.getJSONObject(i);
                    String text = obj.optString("text", "");
                    if (text.startsWith("HANDSHAKE:")) continue;
                    String time = obj.optString("time", "");
                    String senderLogin = obj.optString("senderLogin", "");
                    boolean isOutgoing = obj.optBoolean("isOutgoing", false);
                    long timestamp = obj.optLong("timestamp", System.currentTimeMillis());
                    String imagePath = obj.isNull("imagePath") ? null : obj.optString("imagePath", null);
                    if (imagePath != null && imagePath.trim().isEmpty()) imagePath = null;
                    String messageId = obj.isNull("messageId") ? null : obj.optString("messageId", null);
                    if (messageId != null && messageId.trim().isEmpty()) {
                        messageId = null;
                    }
                    boolean isEdited = obj.optBoolean("isEdited", false);
                    String msgStatusStr = obj.optString("messageStatus", MessageStatus.SENT.name());
                    String msgTypeStr = obj.optString("messageType", ChatMessage.MessageType.TEXT.name());
                    String fileName = obj.isNull("fileName") ? null : obj.optString("fileName", null);
                    if (fileName != null && fileName.trim().isEmpty()) fileName = null;
                    long fileSize = obj.optLong("fileSize", 0L);
                    String videoDuration = obj.isNull("videoDuration") ? null : obj.optString("videoDuration", null);
                    if (videoDuration != null && videoDuration.trim().isEmpty()) videoDuration = null;

                    // Avoid decoding full bitmaps into memory synchronously for all history messages to prevent OOM
                    ChatMessage msg = new ChatMessage(text, time, senderLogin, isOutgoing, null, timestamp, imagePath, messageId);
                    msg.setEdited(isEdited);
                    msg.setFileName(fileName);
                    msg.setFileSize(fileSize);
                    msg.setVideoDuration(videoDuration);
                    String packId = obj.isNull("stickerPackId") ? null : obj.optString("stickerPackId", null);
                    String packName = obj.isNull("stickerPackName") ? null : obj.optString("stickerPackName", null);
                    msg.setStickerPackId(packId != null && !packId.trim().isEmpty() ? packId : null);
                    msg.setStickerPackName(packName != null && !packName.trim().isEmpty() ? packName : null);
                    String trackTitle = obj.isNull("trackTitle") ? null : obj.optString("trackTitle", null);
                    String artistName = obj.isNull("artistName") ? null : obj.optString("artistName", null);
                    String audioDuration = obj.isNull("audioDuration") ? null : obj.optString("audioDuration", null);
                    if (trackTitle != null && !trackTitle.trim().isEmpty()) msg.setTrackTitle(trackTitle);
                    if (artistName != null && !artistName.trim().isEmpty()) msg.setArtistName(artistName);
                    if (audioDuration != null && !audioDuration.trim().isEmpty()) msg.setAudioDuration(audioDuration);
                    try {
                        msg.setMessageType(ChatMessage.MessageType.valueOf(msgTypeStr));
                    } catch (Exception ignored) {}
                    msg.refreshSmartMessageType();

                    JSONObject reactionsObj = obj.optJSONObject("reactions");
                    if (reactionsObj != null) {
                        Iterator<String> keys = reactionsObj.keys();
                        while (keys.hasNext()) {
                            String rxAuthor = keys.next();
                            String emoji = reactionsObj.optString(rxAuthor, "");
                            if (!emoji.isEmpty()) {
                                msg.setReactionForUser(rxAuthor, emoji);
                            }
                        }
                    } else {
                        String reactionStr = obj.optString("reaction", "");
                        String reactionAuthor = obj.optString("reactionSenderLogin", "");
                        if (!reactionStr.isEmpty()) {
                            msg.setReactionForUser(!reactionAuthor.isEmpty() ? reactionAuthor : senderLogin, reactionStr);
                        }
                    }

                    String replyToMessageId = obj.optString("replyToMessageId", null);
                    String replyToSender = obj.optString("replyToSender", null);
                    String replyToText = obj.optString("replyToText", null);
                    if (replyToMessageId != null && !replyToMessageId.isEmpty()) {
                        msg.setReplyToMessageId(replyToMessageId);
                        msg.setReplyToSender(replyToSender);
                        msg.setReplyToText(replyToText);
                        msg.setReplyToAttachmentIndex(obj.optInt("replyToAttachmentIndex", -1));
                    }
                    String multiStyle = obj.optString("multiMediaStyle", "");
                    if (!multiStyle.isEmpty()) {
                        msg.setMultiMediaStyle(multiStyle);
                    }

                    org.json.JSONArray ampsArray = obj.optJSONArray("waveformChunks");
                    if (ampsArray != null) {
                        List<Integer> ampsList = new ArrayList<>();
                        for (int k = 0; k < ampsArray.length(); k++) {
                            ampsList.add(ampsArray.optInt(k));
                        }
                        msg.setWaveformChunks(ampsList);
                    }

                    try {
                        MessageStatus status = MessageStatus.valueOf(msgStatusStr);
                        if (status == MessageStatus.SENDING) {
                            status = MessageStatus.SENT;
                        }
                        msg.setMessageStatus(status);
                    } catch (Exception ignored) {
                        msg.setMessageStatus(MessageStatus.SENT);
                    }
                    list.add(msg);
                }
            } catch (Exception e) {
                Log.e("ChatHistoryManager", "Failed to load history", e);
            }
        }
        return deduplicateMessagesList(list);
    }

    public static boolean isSameMessage(ChatMessage m1, ChatMessage m2) {
        if (m1 == m2) return true;
        if (m1 == null || m2 == null) return false;

        // 1. Direct ID match: if both messages carry distinct IDs, they are distinct messages
        String id1 = m1.getMessageId();
        String id2 = m2.getMessageId();
        boolean hasId1 = id1 != null && !id1.trim().isEmpty();
        boolean hasId2 = id2 != null && !id2.trim().isEmpty();

        if (hasId1 && hasId2) {
            return id1.trim().equalsIgnoreCase(id2.trim());
        }

        // 2. Sender + Content + Timestamp window (within 2 seconds) - fallback only when IDs are missing
        String sender1 = m1.getSenderLogin() != null ? m1.getSenderLogin().trim() : "";
        String sender2 = m2.getSenderLogin() != null ? m2.getSenderLogin().trim() : "";
        if (java.util.Objects.equals(sender1, sender2)) {
            long ts1 = m1.getTimestamp();
            long ts2 = m2.getTimestamp();
            long diff = Math.abs(ts1 - ts2);

            String text1 = m1.getText() != null ? m1.getText().trim() : "";
            String text2 = m2.getText() != null ? m2.getText().trim() : "";

            if (!text1.isEmpty() && java.util.Objects.equals(text1, text2) && diff <= 2000L) {
                return true;
            }

            // Media item path check
            String img1 = m1.getImagePath() != null ? m1.getImagePath().trim() : "";
            String img2 = m2.getImagePath() != null ? m2.getImagePath().trim() : "";
            if (!img1.isEmpty() && java.util.Objects.equals(img1, img2) && diff <= 5000L) {
                return true;
            }
        }

        return false;
    }

    public static List<ChatMessage> deduplicateMessagesList(List<ChatMessage> rawList) {
        if (rawList == null || rawList.isEmpty()) return new ArrayList<>();
        if (rawList.size() == 1) return new ArrayList<>(rawList);

        java.util.Map<String, ChatMessage> idMap = new java.util.HashMap<>(rawList.size());
        java.util.Map<String, ChatMessage> fallbackMap = new java.util.HashMap<>(rawList.size());
        List<ChatMessage> result = new ArrayList<>(rawList.size());

        for (ChatMessage msg : rawList) {
            if (msg == null) continue;
            String msgId = msg.getMessageId();
            if (msgId != null && !msgId.trim().isEmpty()) {
                String cleanId = msgId.trim();
                ChatMessage existing = idMap.get(cleanId);
                if (existing != null) {
                    continue;
                }
                idMap.put(cleanId, msg);
                result.add(msg);
            } else {
                String fallbackKey = (msg.getSenderLogin() != null ? msg.getSenderLogin() : "") + "_" +
                        msg.getTimestamp() + "_" + (msg.getText() != null ? msg.getText() : "");
                if (fallbackMap.containsKey(fallbackKey)) {
                    continue;
                }
                fallbackMap.put(fallbackKey, msg);
                result.add(msg);
            }
        }
        return result;
    }

    public static void saveHistoryList(Context context, String targetUsername, List<ChatMessage> history) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return;
        final Context appContext = context.getApplicationContext();
        List<ChatMessage> deduplicatedHistory = deduplicateMessagesList(history);
        String userKey = getHistoryStorageKey(appContext, targetUsername);

        // Быстро обновляем кэш
        synchronized (memoryCache) {
            memoryCache.put(userKey, new ArrayList<>(deduplicatedHistory));
        }

        // Откладываем запись на диск в фоновом потоке
        final Runnable[] taskHolder = new Runnable[1];
        Runnable saveTask = () -> {
            pendingSaves.remove(userKey, taskHolder[0]);
            executor.execute(() -> flushHistoryToDisk(appContext, targetUsername, deduplicatedHistory));
        };
        taskHolder[0] = saveTask;

        Runnable existing = pendingSaves.get(userKey);
        if (existing != null) {
            saveHandler.removeCallbacks(existing);
        }

        pendingSaves.put(userKey, saveTask);
        saveHandler.postDelayed(saveTask, 1500); // 1.5 seconds debounce
    }

    public static void saveHistoryListImmediate(Context context, String targetUsername, List<ChatMessage> history) {
        if (context == null || targetUsername == null || targetUsername.isEmpty()) return;
        Context appContext = context.getApplicationContext();
        List<ChatMessage> deduplicatedHistory = deduplicateMessagesList(history);
        String userKey = getHistoryStorageKey(appContext, targetUsername);

        synchronized (memoryCache) {
            memoryCache.put(userKey, new ArrayList<>(deduplicatedHistory));
        }

        Runnable existing = pendingSaves.remove(userKey);
        if (existing != null) {
            saveHandler.removeCallbacks(existing);
        }

        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            executor.execute(() -> flushHistoryToDisk(appContext, targetUsername, deduplicatedHistory));
        } else {
            flushHistoryToDisk(appContext, targetUsername, deduplicatedHistory);
        }
    }

    private static void flushHistoryToDisk(Context context, String targetUsername, List<ChatMessage> history) {
        String userKey = getHistoryStorageKey(context, targetUsername);
        String baseKey = getStorageKey(context, targetUsername);
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        JSONArray array = new JSONArray();
        try {
            for (ChatMessage msg : history) {
                JSONObject obj = new JSONObject();
                obj.put("messageId", msg.getMessageId() != null ? msg.getMessageId() : "");
                obj.put("text", msg.getText() != null ? msg.getText() : "");
                obj.put("time", msg.getTime() != null ? msg.getTime() : "");
                obj.put("senderLogin", msg.getSenderLogin() != null ? msg.getSenderLogin() : "");
                obj.put("isOutgoing", msg.isOutgoing());
                obj.put("timestamp", msg.getTimestamp());
                obj.put("imagePath", msg.getImagePath() != null ? msg.getImagePath() : "");
                obj.put("isEdited", msg.isEdited());
                obj.put("messageStatus", msg.getMessageStatus() != null ? msg.getMessageStatus().name() : MessageStatus.SENT.name());
                obj.put("messageType", msg.getMessageType() != null ? msg.getMessageType().name() : ChatMessage.MessageType.TEXT.name());
                obj.put("stickerPackId", msg.getStickerPackId() != null ? msg.getStickerPackId() : "");
                obj.put("stickerPackName", msg.getStickerPackName() != null ? msg.getStickerPackName() : "");
                obj.put("fileName", msg.getFileName() != null ? msg.getFileName() : "");
                obj.put("fileSize", msg.getFileSize());
                obj.put("videoDuration", msg.getVideoDuration() != null ? msg.getVideoDuration() : "");
                obj.put("trackTitle", msg.getTrackTitle() != null ? msg.getTrackTitle() : "");
                obj.put("artistName", msg.getArtistName() != null ? msg.getArtistName() : "");
                obj.put("audioDuration", msg.getAudioDuration() != null ? msg.getAudioDuration() : "");
                obj.put("replyToMessageId", msg.getReplyToMessageId() != null ? msg.getReplyToMessageId() : "");
                obj.put("replyToSender", msg.getReplyToSender() != null ? msg.getReplyToSender() : "");
                obj.put("replyToText", msg.getReplyToText() != null ? msg.getReplyToText() : "");
                obj.put("replyToAttachmentIndex", msg.getReplyToAttachmentIndex());
                obj.put("multiMediaStyle", msg.getMultiMediaStyle() != null ? msg.getMultiMediaStyle() : "");
                
                if (msg.getWaveformChunks() != null && !msg.getWaveformChunks().isEmpty()) {
                    org.json.JSONArray ampsArray = new org.json.JSONArray();
                    for (int amp : msg.getWaveformChunks()) {
                        ampsArray.put(amp);
                    }
                    obj.put("waveformChunks", ampsArray);
                }
                
                JSONObject reactionsObj = new JSONObject();
                for (Map.Entry<String, String> entry : msg.getReactionsMap().entrySet()) {
                    reactionsObj.put(entry.getKey(), entry.getValue());
                }
                obj.put("reactions", reactionsObj);
                obj.put("reaction", msg.getReaction() != null ? msg.getReaction() : "");
                obj.put("reactionSenderLogin", msg.getReactionSenderLogin() != null ? msg.getReactionSenderLogin() : "");
                array.put(obj);
            }
            
            String jsonStr = array.toString();
            saveBytesToAtomicFile(context, "history_" + userKey + ".json", jsonStr.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            
            if (prefs.contains("history_" + userKey)) {
                prefs.edit().remove("history_" + userKey).apply();
            }
            if (!userKey.equalsIgnoreCase(baseKey) && prefs.contains("history_" + baseKey)) {
                prefs.edit().remove("history_" + baseKey).apply();
            }
        } catch (Exception e) {
            Log.e("ChatHistoryManager", "Failed to save history to file", e);
        }
    }

    public static String saveBitmapToFile(Context context, Bitmap bitmap, long timestamp) {
        try {
            File file = new File(context.getFilesDir(), "cache_img_" + timestamp + ".jpg");
            try (FileOutputStream fos = new FileOutputStream(file)) {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 80, fos);
                fos.flush();
            }
            return file.getAbsolutePath();
        } catch (Exception e) {
            Log.e("ChatHistoryManager", "Failed to save bitmap", e);
            return null;
        }
    }

    public static String getLastMediaPreviewPath(Context context, String targetUsername, String deviceAddress) {
        if (context == null) return null;
        String key = (targetUsername != null && !targetUsername.isEmpty()) ? targetUsername : deviceAddress;
        if (key == null || key.isEmpty()) return null;
        List<ChatMessage> history = loadMessages(context, key);
        if (history == null || history.isEmpty()) return null;

        // Inspect ONLY the VERY LAST message in history
        ChatMessage lastMsg = history.get(history.size() - 1);
        List<ChatMessage.MediaItem> items = lastMsg.getMediaItems();
        if (items != null && !items.isEmpty()) {
            for (ChatMessage.MediaItem item : items) {
                if (item != null && item.path != null && !item.path.isEmpty() && new File(item.path).exists()) {
                    return item.path;
                }
            }
        }
        if (lastMsg.getImagePath() != null && !lastMsg.getImagePath().isEmpty() && !lastMsg.getImagePath().startsWith("MULTI:") && new File(lastMsg.getImagePath()).exists()) {
            return lastMsg.getImagePath();
        }

        return null;
    }

    public static class PinnedMessageItem {
        public String id;
        public String text;
        public long timestamp;

        public PinnedMessageItem(String id, String text, long timestamp) {
            this.id = id;
            this.text = text;
            this.timestamp = timestamp;
        }
    }

    private static String getNormalizedPinnedUserKey(String targetUser) {
        if (targetUser == null || targetUser.trim().isEmpty()) return "";
        if (NotesHelper.isNotesTarget(targetUser)) {
            return NotesHelper.NOTES_DEVICE_ID;
        }
        return targetUser.trim().toLowerCase(java.util.Locale.US);
    }

    public static List<PinnedMessageItem> getPinnedMessages(Context context, String targetUser) {
        return getPinnedMessages(context, targetUser, null);
    }

    public static List<PinnedMessageItem> getPinnedMessages(Context context, String targetUser, String deviceAddress) {
        List<PinnedMessageItem> list = new ArrayList<>();
        if (context == null) return list;
        
        String key = getNormalizedPinnedUserKey(targetUser);
        if (key.isEmpty() && deviceAddress != null) {
            key = getNormalizedPinnedUserKey(deviceAddress);
        }
        if (key.isEmpty()) return list;

        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        String jsonStr = sp.getString("pinned_messages_json_" + key, null);
        
        if ((jsonStr == null || jsonStr.isEmpty()) && deviceAddress != null && !deviceAddress.isEmpty()) {
            String altKey = getNormalizedPinnedUserKey(deviceAddress);
            if (!altKey.equals(key)) {
                jsonStr = sp.getString("pinned_messages_json_" + altKey, null);
            }
        }

        if (jsonStr != null && !jsonStr.isEmpty()) {
            try {
                org.json.JSONArray array = new org.json.JSONArray(jsonStr);
                for (int i = 0; i < array.length(); i++) {
                    org.json.JSONObject obj = array.getJSONObject(i);
                    String id = obj.optString("id", "");
                    String text = obj.optString("text", "");
                    long ts = obj.optLong("timestamp", System.currentTimeMillis());
                    if (!id.isEmpty()) {
                        list.add(new PinnedMessageItem(id, text, ts));
                    }
                }
            } catch (Exception e) {
                Log.e("ChatHistoryManager", "Failed to parse pinned messages", e);
            }
        } else {
            String oldId = sp.getString("pinned_msg_id_" + key, null);
            String oldText = sp.getString("pinned_msg_text_" + key, null);
            if (oldId != null && !oldId.isEmpty()) {
                list.add(new PinnedMessageItem(oldId, oldText != null ? oldText : "Сообщение", System.currentTimeMillis()));
            }
        }
        return list;
    }

    public static void addPinnedMessage(Context context, String targetUser, String msgId, String msgText) {
        addPinnedMessage(context, targetUser, null, msgId, msgText);
    }

    public static void addPinnedMessage(Context context, String targetUser, String deviceAddress, String msgId, String msgText) {
        if (context == null || msgId == null || msgId.isEmpty()) return;
        List<PinnedMessageItem> list = getPinnedMessages(context, targetUser, deviceAddress);
        for (PinnedMessageItem item : list) {
            if (java.util.Objects.equals(item.id, msgId)) return;
        }
        list.add(new PinnedMessageItem(msgId, msgText != null ? msgText : "Сообщение", System.currentTimeMillis()));
        savePinnedMessagesList(context, targetUser, deviceAddress, list);
    }

    public static void updatePinnedMessageText(Context context, String targetUser, String deviceAddress, String msgId, String msgText) {
        if (context == null || msgId == null || msgId.isEmpty()) return;
        List<PinnedMessageItem> list = getPinnedMessages(context, targetUser, deviceAddress);
        boolean changed = false;
        for (PinnedMessageItem item : list) {
            if (java.util.Objects.equals(item.id, msgId)) {
                item.text = (msgText != null && !msgText.isEmpty()) ? msgText : "Сообщение";
                changed = true;
                break;
            }
        }
        if (changed) {
            savePinnedMessagesList(context, targetUser, deviceAddress, list);
        }
    }

    public static void removePinnedMessage(Context context, String targetUser, String msgId) {
        removePinnedMessage(context, targetUser, null, msgId);
    }

    public static void removePinnedMessage(Context context, String targetUser, String deviceAddress, String msgId) {
        if (context == null || msgId == null || msgId.isEmpty()) return;
        List<PinnedMessageItem> list = getPinnedMessages(context, targetUser, deviceAddress);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            list.removeIf(item -> java.util.Objects.equals(item.id, msgId));
        } else {
            Iterator<PinnedMessageItem> it = list.iterator();
            while (it.hasNext()) {
                if (java.util.Objects.equals(it.next().id, msgId)) {
                    it.remove();
                }
            }
        }
        savePinnedMessagesList(context, targetUser, deviceAddress, list);
    }

    public static boolean isMessagePinned(Context context, String targetUser, String msgId) {
        return isMessagePinned(context, targetUser, null, msgId);
    }

    public static boolean isMessagePinned(Context context, String targetUser, String deviceAddress, String msgId) {
        if (context == null || msgId == null || msgId.isEmpty()) return false;
        List<PinnedMessageItem> list = getPinnedMessages(context, targetUser, deviceAddress);
        for (PinnedMessageItem item : list) {
            if (java.util.Objects.equals(item.id, msgId)) return true;
        }
        return false;
    }

    private static void savePinnedMessagesList(Context context, String targetUser, String deviceAddress, List<PinnedMessageItem> list) {
        if (context == null) return;
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        org.json.JSONArray array = new org.json.JSONArray();
        for (PinnedMessageItem item : list) {
            try {
                org.json.JSONObject obj = new org.json.JSONObject();
                obj.put("id", item.id);
                obj.put("text", item.text);
                obj.put("timestamp", item.timestamp);
                array.put(obj);
            } catch (Exception ignored) {}
        }
        SharedPreferences.Editor editor = sp.edit();
        String jsonStr = array.toString();

        String key1 = getNormalizedPinnedUserKey(targetUser);
        if (!key1.isEmpty()) {
            editor.putString("pinned_messages_json_" + key1, jsonStr);
        }

        String key2 = getNormalizedPinnedUserKey(deviceAddress);
        if (!key2.isEmpty() && !key2.equals(key1)) {
            editor.putString("pinned_messages_json_" + key2, jsonStr);
        }

        editor.apply();
    }

    public static boolean isPinnedBarHidden(Context context, String targetUser, String deviceAddress) {
        if (context == null) return false;
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        String key1 = getNormalizedPinnedUserKey(targetUser);
        if (!key1.isEmpty() && sp.getBoolean("pinned_bar_hidden_" + key1, false)) return true;
        String key2 = getNormalizedPinnedUserKey(deviceAddress);
        if (!key2.isEmpty() && sp.getBoolean("pinned_bar_hidden_" + key2, false)) return true;
        return false;
    }

    public static void setPinnedBarHidden(Context context, String targetUser, String deviceAddress, boolean hidden) {
        if (context == null) return;
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sp.edit();
        String key1 = getNormalizedPinnedUserKey(targetUser);
        if (!key1.isEmpty()) editor.putBoolean("pinned_bar_hidden_" + key1, hidden);
        String key2 = getNormalizedPinnedUserKey(deviceAddress);
        if (!key2.isEmpty()) editor.putBoolean("pinned_bar_hidden_" + key2, hidden);
        editor.apply();
    }

    public static void setPinnedMessage(Context context, String targetUser, String msgId, String msgText) {
        addPinnedMessage(context, targetUser, msgId, msgText);
    }

    public static String getPinnedMessageId(Context context, String targetUser) {
        List<PinnedMessageItem> list = getPinnedMessages(context, targetUser);
        return !list.isEmpty() ? list.get(0).id : null;
    }

    public static String getPinnedMessageText(Context context, String targetUser) {
        List<PinnedMessageItem> list = getPinnedMessages(context, targetUser);
        return !list.isEmpty() ? list.get(0).text : null;
    }

    public static void clearPinnedMessage(Context context, String targetUser) {
        if (context == null || targetUser == null || targetUser.isEmpty()) return;
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        sp.edit()
                .remove("pinned_messages_json_" + targetUser.toLowerCase(java.util.Locale.US))
                .remove("pinned_msg_id_" + targetUser.toLowerCase(java.util.Locale.US))
                .remove("pinned_msg_text_" + targetUser.toLowerCase(java.util.Locale.US))
                .apply();
    }

    public static void saveDraft(Context context, String targetUser, String draftText) {
        if (context == null || targetUser == null || targetUser.isEmpty()) return;
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        if (draftText == null || draftText.trim().isEmpty()) {
            sp.edit().remove("draft_text_" + targetUser.toLowerCase(java.util.Locale.US)).apply();
        } else {
            sp.edit().putString("draft_text_" + targetUser.toLowerCase(java.util.Locale.US), draftText.trim()).apply();
        }
    }

    public static String getDraft(Context context, String targetUser) {
        if (context == null || targetUser == null || targetUser.isEmpty()) return null;
        SharedPreferences sp = context.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
        return sp.getString("draft_text_" + targetUser.toLowerCase(java.util.Locale.US), null);
    }

    public static void clearDraft(Context context, String targetUser) {
        saveDraft(context, targetUser, null);
    }
}
