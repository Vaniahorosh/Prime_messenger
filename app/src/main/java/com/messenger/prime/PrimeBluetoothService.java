package com.messenger.prime;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;
import android.bluetooth.BluetoothDevice;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.Person;
import androidx.core.app.RemoteInput;
import androidx.core.graphics.drawable.IconCompat;

import com.messenger.prime.events.ChatEvent;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Set;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.Objects;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiFunction;

public class PrimeBluetoothService extends Service implements BluetoothConnectionManager.ConnectionCallback {

    public static final String CHANNEL_ID = "prime_bt_channel";
    public static final int NOTIFICATION_ID = 1001;
    public static final String ACTION_STOP_SERVICE = "com.messenger.prime.action.STOP_SERVICE";
    private static final String TAG = "PrimeBluetoothService";

    private PowerManager.WakeLock wakeLock;
    private final Handler reconnectHandler = new Handler(Looper.getMainLooper());
    private final ConcurrentHashMap<String, Integer> reconnectAttempts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Runnable> pendingReconnects = new ConcurrentHashMap<>();
    private static final Set<String> cancelledReconnectAddresses = ConcurrentHashMap.newKeySet();
    private final ExecutorService packetExecutor = Executors.newSingleThreadExecutor();
    private volatile String lastStatusText = null;

    @Override
    public void onCreate() {
        super.onCreate();
        initWakeLock();
        createNotificationChannel();
        promoteToForeground();
        BluetoothConnectionManager.getInstance().registerCallback(this);
        PrimeCompanionServer.INSTANCE.start(this);
        PrimeCompanionServer.INSTANCE.setOnPacketReceived((type, payload) -> {
            onPacketReceived("PrimeDesktop", type, payload);
            return kotlin.Unit.INSTANCE;
        });
    }

    @Override
    public void onDestroy() {
        PrimeCompanionServer.INSTANCE.stop();
        BluetoothConnectionManager.getInstance().unregisterCallback(this);
        reconnectHandler.removeCallbacksAndMessages(null);
        pendingReconnects.clear();
        reconnectAttempts.clear();
        packetExecutor.shutdownNow();
        if (wakeLock != null && wakeLock.isHeld()) {
            try { wakeLock.release(); } catch (Throwable ignored) {}
        }
        super.onDestroy();
    }

    private void initWakeLock() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Prime:BluetoothServiceWakeLock");
                wakeLock.setReferenceCounted(false);
            }
        } catch (Throwable e) {
            Log.e(TAG, "Failed to initialize WakeLock", e);
        }
    }

    private synchronized void acquireBriefWakeLock(long timeoutMs) {
        try {
            if (wakeLock != null) {
                wakeLock.acquire(timeoutMs);
            }
        } catch (Throwable ignored) {}
    }

    private synchronized void releaseWakeLockIfHeld() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        } catch (Throwable ignored) {}
    }

    private void resetReconnectAttempts(String address) {
        if (address != null) {
            reconnectAttempts.remove(address);
            Runnable old = pendingReconnects.remove(address);
            if (old != null) {
                reconnectHandler.removeCallbacks(old);
            }
        }
    }

    public static void cancelReconnect(Context context, String address) {
        if (address == null || address.trim().isEmpty()) return;
        String clean = address.trim().toUpperCase(Locale.US);
        cancelledReconnectAddresses.add(clean);
        cancelledReconnectAddresses.add(address.trim());
        if (context == null) return;
        try {
            Intent intent = new Intent(context, PrimeBluetoothService.class);
            intent.setAction("CANCEL_RECONNECT");
            intent.putExtra("EXTRA_ADDRESS", address);
            context.startService(intent);
        } catch (Exception ignored) {}
    }

    public static void allowReconnect(Context context, String address) {
        if (address == null || address.trim().isEmpty()) return;
        String clean = address.trim().toUpperCase(Locale.US);
        cancelledReconnectAddresses.remove(clean);
        cancelledReconnectAddresses.remove(address.trim());
        if (context == null) return;
        try {
            Intent intent = new Intent(context, PrimeBluetoothService.class);
            intent.setAction("ALLOW_RECONNECT");
            intent.putExtra("EXTRA_ADDRESS", address);
            context.startService(intent);
        } catch (Exception ignored) {}
    }

    private void scheduleReconnect(String address) {
        if (address == null || address.isEmpty() || !BluetoothAdapter.checkBluetoothAddress(address)) return;

        String clean = address.trim().toUpperCase(Locale.US);
        if (cancelledReconnectAddresses.contains(clean) || cancelledReconnectAddresses.contains(address.trim())) {
            Log.d(TAG, "Reconnect for " + address + " is cancelled/blocked, skipping auto-reconnect.");
            return;
        }

        if (BluetoothConnectionManager.getInstance().isMacBlocked(address)) {
            Log.d(TAG, "Address " + address + " is blocked/deleted, skipping background auto-reconnect.");
            return;
        }

        if (!ChatHistoryManager.hasChat(this, address)) {
            Log.d(TAG, "Address " + address + " is not in active chat list, skipping background auto-reconnect.");
            return;
        }

        int attempts = reconnectAttempts.getOrDefault(address, 0) + 1;
        if (attempts > 3) {
            Log.d(TAG, "Max reconnect attempts (3) reached for " + address + ", stopping auto-reconnect.");
            return;
        }

        BluetoothManager manager = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = manager != null ? manager.getAdapter() : null;
        if (adapter != null) {
            try {
                BluetoothDevice dev = adapter.getRemoteDevice(address);
                int bondState = BluetoothDevice.BOND_NONE;
                try {
                    bondState = dev.getBondState();
                } catch (SecurityException ignored) {}

                if (dev == null || bondState != BluetoothDevice.BOND_BONDED) {
                    Log.d(TAG, "Device " + address + " is not bonded, skipping background auto-reconnect.");
                    return;
                }
            } catch (Exception ignored) {}
        }

        reconnectAttempts.put(address, attempts);

        Runnable existing = pendingReconnects.remove(address);
        if (existing != null) {
            reconnectHandler.removeCallbacks(existing);
        }

        long delayMs = attempts == 1 ? 3000L : (attempts == 2 ? 8000L : 20000L);

        Log.d(TAG, "Scheduling exponential reconnect for " + address + " (Attempt #" + attempts + " in " + (delayMs/1000) + "s)");

        Runnable reconnectTask = () -> {
            pendingReconnects.remove(address);
            String cleanTask = address.trim().toUpperCase(Locale.US);
            if (cancelledReconnectAddresses.contains(cleanTask) || cancelledReconnectAddresses.contains(address.trim()) ||
                BluetoothConnectionManager.getInstance().isMacBlocked(address) ||
                !ChatHistoryManager.hasChat(this, address)) {
                Log.d(TAG, "Chat was deleted or blocked during reconnect backoff, aborting reconnect to " + address);
                return;
            }
            if (!BluetoothConnectionManager.getInstance().isConnected(address)) {
                if (adapter != null && adapter.isEnabled()) {
                    try {
                        acquireBriefWakeLock(10_000L);
                        BluetoothDevice device = adapter.getRemoteDevice(address);
                        String displayName = ChatHistoryManager.getDisplayNameForAddress(this, address);
                        String localId = resolveLocalUsername();
                        BluetoothConnectionManager.getInstance().connectToDevice(
                                adapter, device, UUID.fromString("fa87c0d0-afac-11de-8a39-0800200c9a66"),
                                localId, displayName, false
                        );
                    } catch (Exception e) {
                        Log.e(TAG, "Failed reconnect to " + address, e);
                    }
                }
            }
        };

        pendingReconnects.put(address, reconnectTask);
        reconnectHandler.postDelayed(reconnectTask, delayMs);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        promoteToForeground();
        if (intent != null) {
            String action = intent.getAction();
            if ("CANCEL_RECONNECT".equals(action)) {
                String addr = intent.getStringExtra("EXTRA_ADDRESS");
                if (addr != null && !addr.isEmpty()) {
                    String clean = addr.trim().toUpperCase(Locale.US);
                    cancelledReconnectAddresses.add(clean);
                    cancelledReconnectAddresses.add(addr.trim());
                    resetReconnectAttempts(addr);
                }
            } else if ("ALLOW_RECONNECT".equals(action)) {
                String addr = intent.getStringExtra("EXTRA_ADDRESS");
                if (addr != null && !addr.isEmpty()) {
                    String clean = addr.trim().toUpperCase(Locale.US);
                    cancelledReconnectAddresses.remove(clean);
                    cancelledReconnectAddresses.remove(addr.trim());
                    reconnectAttempts.remove(addr);
                    reconnectAttempts.remove(clean);
                }
            } else if (ACTION_STOP_SERVICE.equals(action)) {
                Log.d(TAG, "Stop service requested from notification shade");
                shutdownAllBluetoothOperations();
                stopForeground(STOP_FOREGROUND_REMOVE);
                stopSelf();
                return START_NOT_STICKY;
            }
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        Log.d(TAG, "App task removed from Recents, shutting down Bluetooth operations...");
        shutdownAllBluetoothOperations();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @SuppressWarnings("MissingPermission")
    private void shutdownAllBluetoothOperations() {
        try {
            reconnectHandler.removeCallbacksAndMessages(null);
            pendingReconnects.clear();
            reconnectAttempts.clear();
        } catch (Throwable ignored) {}

        try {
            BluetoothManager manager = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter adapter = manager != null ? manager.getAdapter() : null;
            if (adapter != null && adapter.isEnabled()) {
                adapter.cancelDiscovery();
            }
        } catch (Throwable ignored) {}

        BluetoothConnectionManager.getInstance().disconnect();
        BluetoothSocketHolder.clearSocket();

        try {
            Intent stopSearchIntent = new Intent("com.messenger.prime.STOP_ALL_SEARCH").setPackage(getPackageName());
            sendBroadcast(stopSearchIntent);
        } catch (Throwable ignored) {}

        try {
            Intent disconnectIntent = new Intent("com.messenger.prime.DISCONNECT_REQUESTED").setPackage(getPackageName());
            sendBroadcast(disconnectIntent);
        } catch (Throwable ignored) {}

        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.cancel(NOTIFICATION_ID);
            }
        } catch (Throwable ignored) {}
    }

    private String buildStatusText() {
        int activeCount = BluetoothConnectionManager.getInstance().getConnectedDeviceCount();
        if (activeCount > 0) {
            return "Подключено устройств: " + activeCount;
        }
        return "Служба Bluetooth активна";
    }

    private synchronized void promoteToForeground() {
        createNotificationChannel();
        try {
            String statusText = buildStatusText();
            lastStatusText = statusText;
            Notification notification = buildForegroundNotification(statusText);

            if (Build.VERSION.SDK_INT >= 34) {
                try {
                    startForeground(
                            NOTIFICATION_ID,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                    );
                } catch (Throwable t) {
                    Log.e(TAG, "Failed typed startForeground, trying standard startForeground", t);
                    try {
                        startForeground(NOTIFICATION_ID, notification);
                    } catch (Throwable t2) {
                        Log.e(TAG, "Standard startForeground also failed", t2);
                    }
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    startForeground(
                            NOTIFICATION_ID,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                    );
                } catch (Throwable t) {
                    try {
                        startForeground(NOTIFICATION_ID, notification);
                    } catch (Throwable t2) {
                        Log.e(TAG, "Standard startForeground also failed", t2);
                    }
                }
            } else {
                try {
                    startForeground(NOTIFICATION_ID, notification);
                } catch (Throwable t) {
                    Log.e(TAG, "startForeground failed", t);
                }
            }
        } catch (Throwable e) {
            Log.e(TAG, "Fatal failure in promoteToForeground", e);
            try {
                Notification emptyNotification = new NotificationCompat.Builder(this, CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_prime_statusbar)
                        .setContentTitle("Prime")
                        .build();
                if (Build.VERSION.SDK_INT >= 34) {
                    startForeground(NOTIFICATION_ID, emptyNotification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
                } else {
                    startForeground(NOTIFICATION_ID, emptyNotification);
                }
            } catch (Throwable t) {
                Log.e(TAG, "Failed fallback startForeground", t);
            }
        }
    }

    private Notification buildForegroundNotification(String contentText) {
        Intent notificationIntent = new Intent(this, ChatListActivity.class);
        notificationIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, notificationIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        Intent stopIntent = new Intent(this, PrimeBluetoothService.class);
        stopIntent.setAction(ACTION_STOP_SERVICE);
        PendingIntent stopPendingIntent = PendingIntent.getService(
                this, 1, stopIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Prime Messenger")
                .setContentText(contentText != null ? contentText : "Служба Bluetooth активна")
                .setSmallIcon(R.drawable.ic_prime_statusbar)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .addAction(R.drawable.ic_cancel, "Отключить фоновую работу", stopPendingIntent)
                .build();
    }

    private synchronized void updateForegroundStatusNotification() {
        String statusText = buildStatusText();
        if (Objects.equals(statusText, lastStatusText)) return;
        lastStatusText = statusText;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(NOTIFICATION_ID, buildForegroundNotification(statusText));
            }
        } catch (Throwable ignored) {}
    }

    private String resolveLocalUsername() {
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE);
        String currentUser = sp.getString("current_user", "");
        String myName = sp.getString("my_name", null);
        if (myName == null || myName.isEmpty()) myName = sp.getString("my_local_name", null);
        if (myName == null || myName.isEmpty()) myName = sp.getString("current_user_name", null);
        if (myName == null || myName.isEmpty()) myName = sp.getString(currentUser + "_name", "");
        return !myName.isEmpty() ? myName : "Prime User";
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                NotificationManager manager = getSystemService(NotificationManager.class);
                if (manager != null && manager.getNotificationChannel(CHANNEL_ID) == null) {
                    NotificationChannel serviceChannel = new NotificationChannel(
                            CHANNEL_ID,
                            "Служба Bluetooth Prime",
                            NotificationManager.IMPORTANCE_LOW
                    );
                    serviceChannel.setDescription("Уведомления о работе фоновой службы соединения");
                    serviceChannel.setSound(null, null);
                    serviceChannel.enableVibration(false);
                    manager.createNotificationChannel(serviceChannel);
                }
            } catch (Throwable e) {
                Log.e(TAG, "Failed to create notification channel", e);
            }
        }
    }

    private static File getAvatarFileFor(Context context, String senderName, String deviceAddress) {
        if (context == null) return null;
        File[] candidates = new File[]{
                deviceAddress != null ? new File(context.getFilesDir(), "rec_avatar_" + deviceAddress + ".gif") : null,
                deviceAddress != null ? new File(context.getFilesDir(), "rec_avatar_" + deviceAddress + ".jpg") : null,
                deviceAddress != null ? new File(context.getFilesDir(), "avatar_" + deviceAddress + ".gif") : null,
                deviceAddress != null ? new File(context.getFilesDir(), "avatar_" + deviceAddress + ".jpg") : null,
                senderName != null ? new File(context.getFilesDir(), "rec_avatar_" + senderName + ".gif") : null,
                senderName != null ? new File(context.getFilesDir(), "rec_avatar_" + senderName + ".jpg") : null,
                senderName != null ? new File(context.getFilesDir(), "avatar_" + senderName + ".gif") : null,
                senderName != null ? new File(context.getFilesDir(), "avatar_" + senderName + ".jpg") : null
        };
        for (File f : candidates) {
            if (f != null && f.exists() && f.length() > 0) return f;
        }
        return null;
    }

    public static void showMessageNotification(Context context, String senderName, String messageText, String deviceAddress) {
        showMessageNotification(context, senderName, messageText, deviceAddress, null, null);
    }

    public static void showMessageNotification(Context context, String senderName, String messageText, String deviceAddress, String mediaPath) {
        showMessageNotification(context, senderName, messageText, deviceAddress, mediaPath, null);
    }

    public static void showMessageNotification(Context context, String senderName, String messageText, String deviceAddress, String mediaPath, String messageId) {
        PrimeNotification.postMessageNotification(context, senderName, messageText, deviceAddress, mediaPath, messageId);
    }

    @Override
    public void onStateChanged(String deviceAddress, BluetoothConnectionManager.ConnectionState state, String deviceName) {
        updateForegroundStatusNotification();

        boolean isConnected = (state == BluetoothConnectionManager.ConnectionState.CONNECTED);
        if (isConnected) {
            resetReconnectAttempts(deviceAddress);
        } else if (state == BluetoothConnectionManager.ConnectionState.DISCONNECTED) {
            if (deviceAddress != null && !BluetoothConnectionManager.getInstance().isMacBlocked(deviceAddress) && ChatHistoryManager.hasChat(this, deviceAddress)) {
                scheduleReconnect(deviceAddress);
            } else {
                Log.d(TAG, "Device " + deviceAddress + " disconnected but blocked or chat deleted, skipping auto-reconnect.");
            }
        }

        packetExecutor.execute(() -> saveBackgroundPresenceToChatList(deviceName, deviceAddress, isConnected));
    }

    private void saveBackgroundTypingStateToChatList(String targetName, String deviceAddr, String textData) {
        if (targetName == null || targetName.isEmpty()) return;
        try {
            String json = ChatHistoryManager.getPersistedChatsJson(this);
            JSONArray array = new JSONArray(json);
            JSONArray newArray = new JSONArray();
            boolean updated = false;

            boolean isTyping = textData != null && (textData.contains("TYPING") || textData.contains("SENDING_PHOTO") || textData.contains("RECORDING"));
            long typingUntil = isTyping ? (System.currentTimeMillis() + 6000L) : 0L;
            String actState = textData != null && textData.startsWith("STATE:") ? textData.substring(6) : (isTyping ? "TYPING" : "IDLE");

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String user = obj.optString("name", "");
                String id = obj.optString("id", "");

                boolean isMatch = (deviceAddr != null && !deviceAddr.isEmpty() && deviceAddr.equalsIgnoreCase(id))
                        || (user.equalsIgnoreCase(targetName) && !BluetoothAdapter.checkBluetoothAddress(user));

                if (isMatch) {
                    obj.put("isTyping", isTyping);
                    obj.put("typingUntil", typingUntil);
                    obj.put("activityState", actState);
                    updated = true;
                }
                newArray.put(obj);
            }

            if (updated) {
                ChatHistoryManager.savePersistedChatsJson(this, newArray.toString());
                ChatListNotifier.INSTANCE.notifyChanged();
            }
        } catch (Throwable e) {
            Log.e(TAG, "Failed to save background typing state", e);
        }
    }

    private void saveBackgroundReadReceiptToChatList(String targetName, String deviceAddr, String readMsgId) {
        if (targetName == null || targetName.isEmpty()) return;
        try {
            String json = ChatHistoryManager.getPersistedChatsJson(this);
            JSONArray array = new JSONArray(json);
            JSONArray newArray = new JSONArray();
            boolean updated = false;

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String user = obj.optString("name", "");
                String id = obj.optString("id", "");

                boolean isMatch = (deviceAddr != null && !deviceAddr.isEmpty() && deviceAddr.equalsIgnoreCase(id))
                        || (user.equalsIgnoreCase(targetName) && !BluetoothAdapter.checkBluetoothAddress(user));

                if (isMatch) {
                    obj.put("messageStatus", "READ");
                    obj.put("unreadCount", 0);
                    updated = true;
                }
                newArray.put(obj);
            }

            if (updated) {
                ChatHistoryManager.savePersistedChatsJson(this, newArray.toString());
                ChatListNotifier.INSTANCE.notifyChanged();
            }
        } catch (Throwable e) {
            Log.e(TAG, "Failed to save background read receipt", e);
        }
    }

    private void saveBackgroundPresenceToChatList(String targetName, String deviceAddr, boolean isOnline) {
        if (targetName == null || targetName.isEmpty()) return;
        try {
            String json = ChatHistoryManager.getPersistedChatsJson(this);
            JSONArray array = new JSONArray(json);
            JSONArray newArray = new JSONArray();
            boolean updated = false;

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String user = obj.optString("name", "");
                String id = obj.optString("id", "");

                boolean isMatch = (deviceAddr != null && !deviceAddr.isEmpty() && deviceAddr.equalsIgnoreCase(id))
                        || (user.equalsIgnoreCase(targetName) && !BluetoothAdapter.checkBluetoothAddress(user));

                if (isMatch) {
                    obj.put("onlineStatus", isOnline ? "ONLINE" : "OFFLINE");
                    updated = true;
                }
                newArray.put(obj);
            }

            if (updated) {
                ChatHistoryManager.savePersistedChatsJson(this, newArray.toString());
                ChatListNotifier.INSTANCE.notifyChanged();
            }
        } catch (Throwable e) {
            Log.e(TAG, "Failed to save background presence", e);
        }
    }

    public static final int PROGRESS_NOTIFICATION_ID = 1002;

    @Override
    public void onSendProgress(String deviceAddress, int progress) {
        if (progress >= 100) {
            if (ChatPersonActivity.activeSendingMessageId != null && ChatPersonActivity.activeSendingTargetUsername != null) {
                ChatHistoryManager.updateMessageStatus(this, ChatPersonActivity.activeSendingTargetUsername, ChatPersonActivity.activeSendingMessageId, MessageStatus.SENT);
                ChatPersonActivity.activeSendingMessageId = null;
                ChatPersonActivity.activeSendingTargetUsername = null;
            }
        } else if (progress < 0) {
            ChatPersonActivity.activeSendingMessageId = null;
            ChatPersonActivity.activeSendingTargetUsername = null;
        }
        updateSendProgressNotification(deviceAddress, progress);
    }

    private void updateSendProgressNotification(String deviceAddress, int progress) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            if (progress >= 100 || progress < 0) {
                nm.cancel(PROGRESS_NOTIFICATION_ID);
                return;
            }

            Intent cancelIntent = new Intent(this, NotificationActionReceiver.class);
            cancelIntent.setAction(NotificationActionReceiver.ACTION_CANCEL_UPLOAD);
            cancelIntent.putExtra("EXTRA_DEVICE_ADDRESS", deviceAddress);
            cancelIntent.putExtra("EXTRA_NOTIFICATION_ID", PROGRESS_NOTIFICATION_ID);

            PendingIntent cancelPendingIntent = PendingIntent.getBroadcast(
                    this, 1002, cancelIntent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
            );

            String peerName = ChatHistoryManager.getDisplayNameForAddress(this, deviceAddress);
            if (peerName == null || peerName.isEmpty() || BluetoothAdapter.checkBluetoothAddress(peerName)) peerName = "Собеседнику";

            Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.stat_sys_upload)
                    .setContentTitle("Отправка файла...")
                    .setContentText(progress + "% (" + peerName + ")")
                    .setProgress(100, progress, false)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .addAction(R.drawable.ic_cancel, "Отменить", cancelPendingIntent)
                    .build();

            nm.notify(PROGRESS_NOTIFICATION_ID, notification);
        } catch (Throwable e) {
            Log.e(TAG, "Failed to update send progress notification", e);
        }
    }

    @Override
    public void onPacketReceived(String fromAddress, byte type, byte[] payload) {
        if (type == 0x03 || type == 0x06) { // TYPE_PING / TYPE_ACK handled in ConnectedThread
            return;
        }
        final byte[] payloadCopy = payload != null ? payload : new byte[0];
        packetExecutor.execute(() -> handlePacketBackground(fromAddress, type, payloadCopy));
    }

    private void handlePacketBackground(String fromAddress, byte type, byte[] payload) {
        acquireBriefWakeLock(15_000L);
        try {
            boolean isHandshakePacket = false;
            if (type == 0x01 && payload != null && payload.length > 0) {
                String preview = new String(payload, StandardCharsets.UTF_8);
                isHandshakePacket = preview.startsWith("HANDSHAKE:") || preview.startsWith("HANDSHAKE_ACK:");
            }
            if (type != 0x08 && !isHandshakePacket) {
                if (ChatHistoryManager.isDeviceForgotten(this, fromAddress) ||
                    ChatHistoryManager.isDeviceForgotten(this, resolveBackgroundDisplayName(fromAddress)) ||
                    ChatHistoryManager.isChatDeletedTombstone(this, fromAddress) ||
                    ChatHistoryManager.isChatDeletedTombstone(this, resolveBackgroundDisplayName(fromAddress))) {
                    return;
                }
            }

            resetReconnectAttempts(fromAddress);
            boolean isFromDesktop = "PrimeDesktop".equalsIgnoreCase(fromAddress);
            if (!isFromDesktop && AvatarManager.isDesktopContact(this, fromAddress, fromAddress)) {
                PrimeCompanionServer.INSTANCE.broadcastPacket(type, payload);
            }

            if (type == 0x01) { // TYPE_TEXT
                String textData = new String(payload, StandardCharsets.UTF_8);
                if (textData.startsWith("HANDSHAKE:") || textData.startsWith("HANDSHAKE_ACK:")) {
                    processBackgroundHandshake(fromAddress, textData);
                    return;
                }
            }

            String displayName = resolveBackgroundDisplayName(fromAddress);

            if (type != 0x08 && (ChatPersonActivity.isForegroundWithAddress(fromAddress) ||
                    PrimeApplication.isChatActive(fromAddress, displayName))) {
                return;
            }

            if (type == 0x01) { // TYPE_TEXT
                String textData = new String(payload, StandardCharsets.UTF_8);
                ChatPersonActivity.ParsedMessagePayload parsed = ChatPersonActivity.ParsedMessagePayload.parse(textData);
                long ts = System.currentTimeMillis();
                String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(ts));
                ChatMessage msg = new ChatMessage(parsed.realText, time, displayName, false, null, ts, null, parsed.msgId);
                if (parsed.replyToId != null) {
                    msg.setReplyToMessageId(parsed.replyToId);
                    msg.setReplyToSender(parsed.replyToSender);
                    msg.setReplyToText(parsed.replyToText);
                    msg.setReplyToAttachmentIndex(parsed.replyToAttachmentIndex);
                }

                ChatHistoryManager.saveMessage(this, displayName, msg);
                if (fromAddress != null && !fromAddress.isEmpty() && !fromAddress.equalsIgnoreCase(displayName)) {
                    ChatHistoryManager.saveMessage(this, fromAddress, msg);
                }
                PluginRuntime.dispatchIncomingMessage(
                    this,
                    displayName,
                    fromAddress != null && !fromAddress.isEmpty() ? fromAddress : displayName,
                    parsed.realText,
                    parsed.msgId
                );
                saveBackgroundLastMessageToChatList(displayName, fromAddress, parsed.realText);
                showMessageNotification(this, displayName, parsed.realText, fromAddress, null, parsed.msgId);
            } else if (type == 0x02) { // TYPE_PHOTO
                long ts = System.currentTimeMillis();
                String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(ts));
                ChatMessage msg = parseBackgroundPhotoMessage(this, payload, displayName, ts, time);
                if (msg != null && msg.isEdited()) {
                    ChatHistoryManager.updateEditedMessage(this, displayName, msg);
                    if (fromAddress != null && !fromAddress.isEmpty() && !fromAddress.equalsIgnoreCase(displayName)) {
                        ChatHistoryManager.updateEditedMessage(this, fromAddress, msg);
                    }
                } else {
                    ChatHistoryManager.saveMessage(this, displayName, msg);
                    if (fromAddress != null && !fromAddress.isEmpty() && !fromAddress.equalsIgnoreCase(displayName)) {
                        ChatHistoryManager.saveMessage(this, fromAddress, msg);
                    }

                    String summaryStr = ChatMessage.getSummaryDescription(msg);
                    String mediaPath = msg != null ? msg.getImagePath() : null;
                    if ((mediaPath == null || mediaPath.isEmpty()) && msg != null && msg.getMediaItems() != null && !msg.getMediaItems().isEmpty()) {
                        mediaPath = msg.getMediaItems().get(0).path;
                    }
                    String msgId = msg != null ? msg.getMessageId() : null;
                    saveBackgroundLastMessageToChatList(displayName, fromAddress, summaryStr);
                    showMessageNotification(this, displayName, summaryStr, fromAddress, mediaPath, msgId);
                }
            } else if (type == 0x0E) { // TYPE_FILE
                long ts = System.currentTimeMillis();
                String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(ts));
                ChatMessage msg = parseBackgroundFileMessage(this, payload, displayName, ts, time);
                if (msg != null && msg.isEdited()) {
                    ChatHistoryManager.updateEditedMessage(this, displayName, msg);
                    if (fromAddress != null && !fromAddress.isEmpty() && !fromAddress.equalsIgnoreCase(displayName)) {
                        ChatHistoryManager.updateEditedMessage(this, fromAddress, msg);
                    }
                } else {
                    ChatHistoryManager.saveMessage(this, displayName, msg);
                    if (fromAddress != null && !fromAddress.isEmpty() && !fromAddress.equalsIgnoreCase(displayName)) {
                        ChatHistoryManager.saveMessage(this, fromAddress, msg);
                    }

                    String summaryStr = ChatMessage.getSummaryDescription(msg);
                    String mediaPath = msg != null ? msg.getImagePath() : null;
                    String msgId = msg != null ? msg.getMessageId() : null;
                    saveBackgroundLastMessageToChatList(displayName, fromAddress, summaryStr);
                    showMessageNotification(this, displayName, summaryStr, fromAddress, mediaPath, msgId);
                }
            } else if (type == 0x04) { // TYPE_TYPING
                String textData = new String(payload, StandardCharsets.UTF_8);
                saveBackgroundTypingStateToChatList(displayName, fromAddress, textData);
            } else if (type == 0x05) { // TYPE_EDIT
                String editData = new String(payload, StandardCharsets.UTF_8);
                int editSep = editData.indexOf(":::");
                if (editSep != -1) {
                    String editMsgId = editData.substring(0, editSep).trim();
                    String updatedText = editData.substring(editSep + 3);
                    final String clearAttTag = ":::EDIT_CLEAR_ATT:::";
                    boolean clearAttachments = updatedText.endsWith(clearAttTag);
                    if (clearAttachments) {
                        updatedText = updatedText.substring(0, updatedText.length() - clearAttTag.length());
                    }
                    if (clearAttachments) {
                        long ts = System.currentTimeMillis();
                        String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(ts));
                        ChatMessage cleared = new ChatMessage(updatedText, time, displayName, false, null, ts, null, editMsgId);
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
                        ChatHistoryManager.updateEditedMessage(this, displayName, cleared);
                        if (fromAddress != null && !fromAddress.isEmpty() && !fromAddress.equalsIgnoreCase(displayName)) {
                            ChatHistoryManager.updateEditedMessage(this, fromAddress, cleared);
                        }
                    } else {
                        List<ChatMessage> history = ChatHistoryManager.loadMessages(this, displayName);
                        String preview = updatedText;
                        for (ChatMessage m : history) {
                            if (Objects.equals(editMsgId, m.getMessageId())) {
                                m.setEdited(true);
                                m.setText(updatedText);
                                ChatHistoryManager.saveMessage(this, displayName, m);
                                preview = ChatMessage.getSummaryDescription(m);
                                break;
                            }
                        }
                        saveBackgroundLastMessageToChatList(displayName, fromAddress, preview);
                    }
                }
            } else if (type == 0x08) { // TYPE_CHAT_DELETED
                String data = new String(payload, StandardCharsets.UTF_8);
                String deletedByName = displayName;
                String deletedByLogin = null;
                String deletedByMac = null;
                if (data.startsWith("DELETE_CHAT:")) {
                    String[] parts = data.substring(12).split(";");
                    for (String p : parts) {
                        if (p.startsWith("name=")) {
                            deletedByName = p.substring(5);
                        } else if (p.startsWith("login=")) {
                            deletedByLogin = p.substring(6);
                        } else if (p.startsWith("mac=")) {
                            deletedByMac = p.substring(4);
                        }
                    }
                }
                boolean hasValidFromMac = fromAddress != null && BluetoothAdapter.checkBluetoothAddress(fromAddress.toUpperCase(Locale.US));
                if (hasValidFromMac) {
                    // Do not trust mac= from payload when we already have the real RFCOMM peer MAC (older clients sent recipient's own MAC in mac=)
                    deletedByMac = null;
                }
                String resolvedMac = hasValidFromMac ? fromAddress : DeviceBindingManager.getSecureDeviceMac(this, displayName);
                if ((resolvedMac == null || resolvedMac.isEmpty()) && deletedByName != null && !deletedByName.isEmpty()) {
                    resolvedMac = DeviceBindingManager.getSecureDeviceMac(this, deletedByName);
                }
                if ((resolvedMac == null || resolvedMac.isEmpty()) && deletedByLogin != null && !deletedByLogin.isEmpty()) {
                    resolvedMac = DeviceBindingManager.getSecureDeviceMac(this, deletedByLogin);
                }
                if (fromAddress != null && !fromAddress.isEmpty()) {
                    ChatHistoryManager.setPendingDeleteSync(this, fromAddress, false);
                    BluetoothConnectionManager.getInstance().blockMacAddress(fromAddress, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted by peer");
                    cancelReconnect(this, fromAddress);
                }
                if (resolvedMac != null && !resolvedMac.isEmpty() && !resolvedMac.equalsIgnoreCase(fromAddress)) {
                    ChatHistoryManager.setPendingDeleteSync(this, resolvedMac, false);
                    BluetoothConnectionManager.getInstance().blockMacAddress(resolvedMac, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted by peer");
                    cancelReconnect(this, resolvedMac);
                }
                if (deletedByMac != null && !deletedByMac.isEmpty() && !deletedByMac.equalsIgnoreCase(fromAddress)) {
                    ChatHistoryManager.setPendingDeleteSync(this, deletedByMac, false);
                    BluetoothConnectionManager.getInstance().blockMacAddress(deletedByMac, BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS, "Chat deleted by peer");
                    cancelReconnect(this, deletedByMac);
                }
                if (deletedByName != null && !deletedByName.isEmpty()) {
                    ChatHistoryManager.setPendingDeleteSync(this, deletedByName, false);
                    cancelReconnect(this, deletedByName);
                }
                if (deletedByLogin != null && !deletedByLogin.isEmpty()) {
                    ChatHistoryManager.setPendingDeleteSync(this, deletedByLogin, false);
                    cancelReconnect(this, deletedByLogin);
                }
                ChatHistoryManager.setPendingDeleteSync(this, displayName, false);
                cancelReconnect(this, displayName);

                if (deletedByLogin != null && !deletedByLogin.isEmpty()) {
                    ChatHistoryManager.deleteHistoryCompletely(this, deletedByLogin, fromAddress);
                    DeviceBindingManager.unbindDeviceSecurely(this, deletedByLogin, fromAddress);
                    PrimeNotification.cancelNotificationForUser(this, deletedByLogin, fromAddress);
                }
                if (deletedByMac != null && !deletedByMac.isEmpty()) {
                    ChatHistoryManager.deleteHistoryCompletely(this, deletedByMac, deletedByMac);
                    DeviceBindingManager.unbindDeviceSecurely(this, deletedByMac, deletedByMac);
                    PrimeNotification.cancelNotificationForUser(this, deletedByMac, deletedByMac);
                }
                if (resolvedMac != null && !resolvedMac.isEmpty() && !resolvedMac.equalsIgnoreCase(fromAddress)) {
                    ChatHistoryManager.deleteHistoryCompletely(this, resolvedMac, resolvedMac);
                    DeviceBindingManager.unbindDeviceSecurely(this, displayName, resolvedMac);
                    PrimeNotification.cancelNotificationForUser(this, displayName, resolvedMac);
                }
                ChatHistoryManager.deleteHistoryCompletely(this, deletedByName, fromAddress);
                ChatHistoryManager.deleteHistoryCompletely(this, displayName, fromAddress);
                DeviceBindingManager.unbindDeviceSecurely(this, deletedByName, fromAddress);
                DeviceBindingManager.unbindDeviceSecurely(this, displayName, fromAddress);
                AvatarManager.clearContactAvatar(this, deletedByName, displayName, fromAddress);
                BluetoothSocketHolder.removeConnection(fromAddress, displayName);
                if (resolvedMac != null && !resolvedMac.isEmpty() && !resolvedMac.equalsIgnoreCase(fromAddress)) {
                    BluetoothSocketHolder.removeConnection(resolvedMac, displayName);
                }
                try {
                    BluetoothConnectionManager.getInstance().disconnect(fromAddress);
                    if (resolvedMac != null && !resolvedMac.isEmpty() && !resolvedMac.equalsIgnoreCase(fromAddress)) {
                        BluetoothConnectionManager.getInstance().disconnect(resolvedMac);
                    }
                } catch (Throwable ignored) {}

                try {
                    android.bluetooth.BluetoothManager bManager = (android.bluetooth.BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
                    android.bluetooth.BluetoothAdapter bAdapter = bManager != null ? bManager.getAdapter() : null;
                    String macToUnbond = hasValidFromMac ? fromAddress : resolvedMac;
                    if (bAdapter != null && bAdapter.isEnabled() && macToUnbond != null && android.bluetooth.BluetoothAdapter.checkBluetoothAddress(macToUnbond)) {
                        android.bluetooth.BluetoothDevice device = bAdapter.getRemoteDevice(macToUnbond);
                        java.lang.reflect.Method removeBondMethod = device.getClass().getMethod("removeBond");
                        removeBondMethod.invoke(device);
                    }
                } catch (Throwable ignored) {}

                PrimeNotification.cancelNotificationForUser(this, deletedByName, fromAddress);
                PrimeNotification.cancelNotificationForUser(this, displayName, fromAddress);

                Intent chatDeletedIntent = new Intent("com.messenger.prime.CHAT_DELETED");
                chatDeletedIntent.setPackage(getPackageName());
                if (fromAddress != null) chatDeletedIntent.putExtra("EXTRA_ADDRESS", fromAddress);
                if (deletedByName != null) chatDeletedIntent.putExtra("EXTRA_NAME", deletedByName);
                if (deletedByLogin != null) chatDeletedIntent.putExtra("EXTRA_LOGIN", deletedByLogin);
                if (!displayName.isEmpty()) chatDeletedIntent.putExtra("EXTRA_LOCAL_NAME", displayName);
                if (resolvedMac != null && !resolvedMac.isEmpty()) chatDeletedIntent.putExtra("EXTRA_RESOLVED_MAC", resolvedMac);
                chatDeletedIntent.putExtra("EXTRA_FROM_PEER", true);
                sendBroadcast(chatDeletedIntent);

                ChatListNotifier.INSTANCE.notifyChanged();
                ChatListNotifier.emitEvent(ChatEvent.GeneralUpdate.INSTANCE);
            } else if (type == 0x0A) { // TYPE_READ_RECEIPT
                String readMsgId = new String(payload, StandardCharsets.UTF_8);
                ChatHistoryManager.markOutgoingMessagesAsRead(this, displayName, readMsgId);
                saveBackgroundReadReceiptToChatList(displayName, fromAddress, readMsgId);
            } else if (type == 0x0B) { // TYPE_DELETE_MSG
                String deletedMsgId = new String(payload, StandardCharsets.UTF_8);
                ChatHistoryManager.deleteSingleMessage(this, displayName, deletedMsgId);
                if (fromAddress != null && !fromAddress.isEmpty()) {
                    ChatHistoryManager.deleteSingleMessage(this, fromAddress, deletedMsgId);
                }
            } else if (type == 0x10) { // TYPE_SYNC_DELETIONS
                String syncPayload = new String(payload, StandardCharsets.UTF_8);
                if (!syncPayload.isEmpty()) {
                    String[] ids = syncPayload.split(",");
                    for (String id : ids) {
                        if (id != null && !id.trim().isEmpty()) {
                            ChatHistoryManager.deleteSingleMessage(this, displayName, id.trim());
                            if (fromAddress != null && !fromAddress.isEmpty()) {
                                ChatHistoryManager.deleteSingleMessage(this, fromAddress, id.trim());
                            }
                        }
                    }
                }
            } else if (type == 0x0C) { // TYPE_PRESENCE
                String pData = new String(payload, StandardCharsets.UTF_8);
                saveBackgroundPresenceToChatList(displayName, fromAddress, pData.startsWith("ONLINE"));
            } else if (type == 0x07) { // TYPE_AVATAR
                if (payload != null && payload.length > 0) {
                    try {
                        boolean isGif = payload.length > 3 && payload[0] == (byte)'G' && payload[1] == (byte)'I' && payload[2] == (byte)'F';
                        java.util.List<String> keys = new java.util.ArrayList<>();
                        if (fromAddress != null && !fromAddress.isEmpty()) keys.add(fromAddress);
                        if (displayName != null && !displayName.isEmpty()) keys.add(displayName);
                        String newUri = AvatarHistoryManager.saveReceivedContactAvatar(this, keys, payload, isGif);
                        if (newUri != null) {
                            ChatHistoryManager.updatePersistedChatAvatar(this, displayName, fromAddress, newUri);
                            sendBroadcast(new Intent("com.messenger.prime.AVATAR_CHANGED").setPackage(getPackageName()));
                            ChatListNotifier.INSTANCE.notifyChanged();
                            ChatListNotifier.emitEvent(ChatEvent.GeneralUpdate.INSTANCE);
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Error saving background avatar", e);
                    }
                }
            } else if (type == 0x11) { // TYPE_COVER
                try {
                    SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                    SharedPreferences.Editor ed = sp.edit();
                    if (payload == null || payload.length == 0) {
                        if (!displayName.isEmpty()) {
                            ed.remove("contact_cover_" + displayName);
                            AvatarManager.saveContactPreferenceSafely(this, displayName, "contact_cover", null);
                        }
                        if (fromAddress != null && !fromAddress.isEmpty()) {
                            ed.remove("contact_cover_" + fromAddress);
                            AvatarManager.saveContactPreferenceSafely(this, fromAddress, "contact_cover", null);
                        }
                        ed.apply();
                        sendBroadcast(new Intent("com.messenger.prime.COVER_CHANGED").setPackage(getPackageName()));
                    } else {
                        String safeKey = !displayName.isEmpty() ? displayName : (fromAddress != null ? fromAddress : "peer");
                        File coverFile = ChatHistoryManager.saveBytesToAtomicFile(this, "rec_cover_" + safeKey + ".jpg", payload);
                        if (coverFile != null) {
                            String newUri = Uri.fromFile(coverFile).toString();
                            if (!displayName.isEmpty()) {
                                ed.putString("contact_cover_" + displayName, newUri);
                                AvatarManager.saveContactPreferenceSafely(this, displayName, "contact_cover", newUri);
                            }
                            if (fromAddress != null && !fromAddress.isEmpty()) {
                                ed.putString("contact_cover_" + fromAddress, newUri);
                                AvatarManager.saveContactPreferenceSafely(this, fromAddress, "contact_cover", newUri);
                            }
                            ed.apply();
                            sendBroadcast(new Intent("com.messenger.prime.COVER_CHANGED").setPackage(getPackageName()));
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error saving background cover", e);
                }
            } else if (type == 0x0D) { // TYPE_REACTION
                String rxData = new String(payload, StandardCharsets.UTF_8);
                String[] rxParts = rxData.split(":::");
                if (rxParts.length >= 2) {
                    String rxMsgId = rxParts[0];
                    String reactionStr = rxParts[1];
                    String authorLogin = rxParts.length >= 3 ? rxParts[2] : displayName;
                    String finalReaction = "REMOVE".equalsIgnoreCase(reactionStr) ? null : reactionStr;
                    List<ChatMessage> history = ChatHistoryManager.loadMessages(this, displayName);
                    for (ChatMessage m : history) {
                        if (Objects.equals(rxMsgId, m.getMessageId())) {
                            m.setReactionForUser(authorLogin, finalReaction);
                            ChatHistoryManager.saveMessage(this, displayName, m);
                            break;
                        }
                    }
                }
            } else if (type == 0x0F) { // TYPE_PROFILE_UPDATE
                String profileData = new String(payload, StandardCharsets.UTF_8);
                RemoteProfileData profile = AccountManager.parseProfilePayload(profileData, displayName);
                String remoteName = profile.getName().isEmpty() ? displayName : profile.getName();
                String remoteLogin = profile.getLogin();

                AccountManager.saveRemoteProfileMetadata(this, fromAddress, remoteLogin, remoteName, profile);

                if (remoteName != null && !remoteName.isEmpty() && !remoteName.equals("1") && !"Собеседник".equalsIgnoreCase(remoteName) && !"Prime User".equalsIgnoreCase(remoteName)) {
                    SharedPreferences sp = getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE);
                    SharedPreferences.Editor ed = sp.edit();
                    if (fromAddress != null && !fromAddress.isEmpty() && !"PrimeDesktop".equalsIgnoreCase(fromAddress)) {
                        ed.putString("contact_name_" + fromAddress, remoteName);
                        ed.putString(fromAddress + "_name", remoteName);
                    }
                    if (!remoteLogin.isEmpty()) {
                        ed.putString("contact_name_" + remoteLogin, remoteName);
                        ed.putString(remoteLogin + "_name", remoteName);
                    }
                    ed.apply();

                    BluetoothSocketHolder.registerConnection(fromAddress, remoteName, null, null);
                    ChatListNotifier.INSTANCE.notifyChanged();
                    ChatListNotifier.emitEvent(ChatEvent.GeneralUpdate.INSTANCE);
                } else if (profile.getHasAvatarFrameField() || profile.getHasStatusField()) {
                    ChatListNotifier.INSTANCE.notifyChanged();
                    ChatListNotifier.emitEvent(ChatEvent.GeneralUpdate.INSTANCE);
                }
                if (profile.getHasAvatarFrameField()) {
                    sendBroadcast(new Intent(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED).setPackage(getPackageName()));
                }
                sendBroadcast(new Intent("com.messenger.prime.STATUS_UPDATED").setPackage(getPackageName()));
            } else if (type == 0x12) { // TYPE_STICKER_PACK
                com.messenger.prime.emoji.StickerManager.INSTANCE.parseAndSaveStickerPackPayload(getApplicationContext(), payload);
            } else if (type == 0x13) { // TYPE_STICKER_PACK_REQ
                String reqPackId = payload != null ? new String(payload, StandardCharsets.UTF_8).trim() : "";
                if (!reqPackId.isEmpty()) {
                    byte[] packPayload = com.messenger.prime.emoji.StickerManager.INSTANCE.buildStickerPackPayload(getApplicationContext(), reqPackId);
                    if (packPayload != null && packPayload.length > 0) {
                        if ("PrimeDesktop".equalsIgnoreCase(fromAddress)) {
                            PrimeCompanionServer.INSTANCE.broadcastPacket((byte) 0x12, packPayload);
                        } else if (fromAddress != null && !fromAddress.isEmpty()) {
                            BluetoothConnectionManager.getInstance().sendPacket(fromAddress, (byte) 0x12, packPayload);
                        }
                    }
                }
            }
        } catch (Throwable e) {
            Log.e(TAG, "Error handling background packet in PrimeBluetoothService", e);
        } finally {
            releaseWakeLockIfHeld();
        }
    }

    @Override
    public void onError(String deviceAddress, String errorMessage) {
        Log.w(TAG, "Service Connection Error (" + deviceAddress + "): " + errorMessage);
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(PROGRESS_NOTIFICATION_ID);
        } catch (Throwable ignored) {}
    }

    private String resolveBackgroundDisplayName(String fromAddress) {
        if (fromAddress == null || fromAddress.isEmpty()) return "Собеседник";
        if ("PrimeDesktop".equalsIgnoreCase(fromAddress)) {
            SharedPreferences sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE);
            String name = sp.getString("contact_name_PrimeDesktop", null);
            if (name == null || name.isEmpty()) name = sp.getString("PrimeDesktop_name", null);
            if (name != null && !name.isEmpty() && !AvatarManager.isGenericIdentity(name)) {
                return name;
            }
            return "Prime Desktop";
        }
        SharedPreferences sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE);
        String name = sp.getString("contact_name_" + fromAddress, null);
        if (name == null || name.isEmpty()) name = sp.getString(fromAddress + "_name", null);
        if (name != null && !name.isEmpty() && !BluetoothAdapter.checkBluetoothAddress(name)) {
            return name;
        }
        String hName = ChatHistoryManager.getDisplayNameForAddress(this, fromAddress);
        if (hName != null && !hName.isEmpty() && !BluetoothAdapter.checkBluetoothAddress(hName)) {
            return hName;
        }
        return "Собеседник";
    }

    private void processBackgroundHandshake(String fromAddress, String textData) {
        try {
            boolean isAck = textData.startsWith("HANDSHAKE_ACK:");
            RemoteProfileData profile = AccountManager.parseProfilePayload(textData, null);
            String remoteName = profile.getName().isEmpty() ? null : profile.getName();
            String remoteLogin = profile.getLogin().isEmpty() ? null : profile.getLogin();
            boolean isFromDesktop = "PrimeDesktop".equalsIgnoreCase(fromAddress);
            boolean isDesktop = profile.isDesktop();

            String resolvedMac = (fromAddress != null && BluetoothAdapter.checkBluetoothAddress(fromAddress.toUpperCase(Locale.US)))
                    ? fromAddress
                    : (remoteName != null ? DeviceBindingManager.getSecureDeviceMac(this, remoteName) : null);
            boolean hasPendingDelete = ChatHistoryManager.hasPendingDeleteSync(this, fromAddress)
                    || (remoteName != null && ChatHistoryManager.hasPendingDeleteSync(this, remoteName))
                    || (remoteLogin != null && ChatHistoryManager.hasPendingDeleteSync(this, remoteLogin))
                    || (resolvedMac != null && !resolvedMac.isEmpty() && ChatHistoryManager.hasPendingDeleteSync(this, resolvedMac));

            if (hasPendingDelete && !profile.isCleanStart()) {
                Log.d(TAG, "Offline peer reconnected with stale chat; delivering pending TYPE_CHAT_DELETED to " + fromAddress);
                SharedPreferences sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE);
                String currentUser = sp.getString("current_user", "");
                String myDisplayName = AvatarManager.getMyDisplayName(this);
                String delPayload = "DELETE_CHAT:login=" + currentUser + ";name=" + myDisplayName;
                byte[] delBytes = delPayload.getBytes(StandardCharsets.UTF_8);
                if (isFromDesktop) {
                    PrimeCompanionServer.INSTANCE.broadcastPacket((byte) 0x08, delBytes);
                } else {
                    BluetoothConnectionManager.getInstance().sendPacketAndWait(fromAddress, (byte) 0x08, delBytes, 1200L);
                    try { Thread.sleep(300L); } catch (InterruptedException ignored) {}
                }
                ChatHistoryManager.setPendingDeleteSync(this, fromAddress, false);
                if (remoteName != null) {
                    ChatHistoryManager.setPendingDeleteSync(this, remoteName, false);
                    cancelReconnect(this, remoteName);
                }
                if (remoteLogin != null) ChatHistoryManager.setPendingDeleteSync(this, remoteLogin, false);
                if (resolvedMac != null && !resolvedMac.isEmpty()) {
                    ChatHistoryManager.setPendingDeleteSync(this, resolvedMac, false);
                    cancelReconnect(this, resolvedMac);
                }
                if (fromAddress != null) cancelReconnect(this, fromAddress);
                if (!isFromDesktop && fromAddress != null) {
                    BluetoothConnectionManager.getInstance().blockMacAddress(
                            fromAddress,
                            BluetoothConnectionManager.DEFAULT_DELETE_COOLDOWN_MS,
                            "Synced pending chat deletion"
                    );
                    try {
                        BluetoothConnectionManager.getInstance().disconnect(fromAddress);
                    } catch (Throwable ignored) {}
                }
                return;
            }

            if (profile.isCleanStart()) {
                ChatHistoryManager.clearDeletionStateForFreshChat(this, remoteName, fromAddress);
                if (remoteLogin != null && !remoteLogin.isEmpty()) {
                    ChatHistoryManager.clearDeletionStateForFreshChat(this, remoteLogin, fromAddress);
                }
            }

            if (remoteName != null && !remoteName.trim().isEmpty() && !remoteName.equals("1")) {
                if (!profile.isCleanStart() && (
                        ChatHistoryManager.isDeviceForgotten(this, fromAddress)
                        || ChatHistoryManager.isDeviceForgotten(this, remoteName)
                        || (remoteLogin != null && ChatHistoryManager.isDeviceForgotten(this, remoteLogin))
                        || ChatHistoryManager.isChatDeletedTombstone(this, fromAddress))) {
                    Log.d(TAG, "Skipping background handshake for forgotten/deleted device: " + fromAddress);
                    return;
                }
                AccountManager.saveRemoteProfileMetadata(this, fromAddress, remoteLogin, remoteName, profile);
                if (fromAddress != null && !fromAddress.isEmpty()) {
                    AvatarManager.saveContactPreferenceSafely(this, fromAddress, "contact_name", remoteName);
                    AvatarManager.saveContactPreferenceSafely(this, remoteName, "mac", fromAddress);
                    if (isDesktop) {
                        AvatarManager.saveContactPreferenceSafely(this, fromAddress, "is_desktop", "true");
                        AvatarManager.saveContactPreferenceSafely(this, remoteName, "is_desktop", "true");
                    }
                }
                if (remoteLogin != null && !remoteLogin.isEmpty()) {
                    AvatarManager.saveContactPreferenceSafely(this, remoteLogin, "contact_name", remoteName);
                    if (isDesktop) {
                        AvatarManager.saveContactPreferenceSafely(this, remoteLogin, "is_desktop", "true");
                    }
                }

                BluetoothConnectionManager.getInstance().setRemoteUsername(fromAddress, remoteName);

                if (!isAck) {
                    String ackStr = AccountManager.buildHandshakePayload(this, "HANDSHAKE_ACK:", null, "Prime User", false);
                    if (isFromDesktop) {
                        PrimeCompanionServer.INSTANCE.broadcastPacket((byte) 0x01, ackStr.getBytes(StandardCharsets.UTF_8));
                    } else {
                        BluetoothConnectionManager.getInstance().sendPacket(fromAddress, (byte) 0x01, ackStr.getBytes(StandardCharsets.UTF_8));
                        if (isDesktop) {
                            PrimeCompanionServer.INSTANCE.broadcastPacket((byte) 0x01, ackStr.getBytes(StandardCharsets.UTF_8));
                        }
                    }
                }

                if (isFromDesktop) {
                    PrimeCompanionServer.INSTANCE.broadcastPacket((byte) 0x0C, "ONLINE".getBytes(StandardCharsets.UTF_8));
                } else {
                    BluetoothConnectionManager.getInstance().sendPacket(fromAddress, (byte) 0x0C, "ONLINE".getBytes(StandardCharsets.UTF_8));
                    if (isDesktop) {
                        PrimeCompanionServer.INSTANCE.broadcastPacket((byte) 0x0C, "ONLINE".getBytes(StandardCharsets.UTF_8));
                    }
                }

                sendBackgroundAvatar(fromAddress);

                if (fromAddress != null && !fromAddress.isEmpty()) {
                    try {
                        java.util.List<MessageDeliveryQueue.PendingPacket> pending =
                                MessageDeliveryQueue.getPendingForPeer(this, fromAddress, System.currentTimeMillis());
                        for (MessageDeliveryQueue.PendingPacket pkt : pending) {
                            byte[] pktBytes = pkt.getPayload().getBytes(StandardCharsets.UTF_8);
                            if (isFromDesktop) {
                                PrimeCompanionServer.INSTANCE.broadcastPacket((byte) 0x01, pktBytes);
                                MessageDeliveryQueue.markAcked(this, fromAddress, pkt.getMsgId());
                            } else {
                                boolean sent = BluetoothConnectionManager.getInstance()
                                        .sendPacketAndWait(fromAddress, (byte) 0x01, pktBytes, 1200L);
                                if (sent) {
                                    MessageDeliveryQueue.markAcked(this, fromAddress, pkt.getMsgId());
                                }
                            }
                        }
                    } catch (Throwable ignored) {}
                }

                if (profile.getHasAvatarFrameField()) {
                    sendBroadcast(new Intent(AvatarFrameHelper.ACTION_AVATAR_FRAME_CHANGED).setPackage(getPackageName()));
                }
                saveBackgroundPresenceToChatList(remoteName, fromAddress, true);
                ChatListNotifier.INSTANCE.notifyChanged();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error processing background handshake", e);
        }
    }

    private void sendBackgroundAvatar(String targetAddress) {
        if (targetAddress == null || targetAddress.isEmpty()) return;
        new Thread(() -> {
            try {
                SharedPreferences sp = getSharedPreferences("PrimeLocalDB", MODE_PRIVATE);
                String currentUser = sp.getString("current_user", "");
                String avatarUriStr = sp.getString("user_avatar_" + currentUser, null);
                if (avatarUriStr == null || avatarUriStr.isEmpty()) {
                    avatarUriStr = sp.getString("my_avatar", null);
                }
                if (avatarUriStr != null && !avatarUriStr.isEmpty()) {
                    byte[] bytes = null;
                    if (avatarUriStr.startsWith("file://")) {
                        File f = new File(android.net.Uri.parse(avatarUriStr).getPath());
                        if (f.exists()) {
                            bytes = ChatHistoryManager.readFileToBytes(f);
                        }
                    } else if (avatarUriStr.startsWith("/")) {
                        File f = new File(avatarUriStr);
                        if (f.exists()) {
                            bytes = ChatHistoryManager.readFileToBytes(f);
                        }
                    }
                    if (bytes != null && bytes.length > 0) {
                        if ("PrimeDesktop".equalsIgnoreCase(targetAddress)) {
                            PrimeCompanionServer.INSTANCE.broadcastPacket((byte) 0x07, bytes);
                        } else {
                            BluetoothConnectionManager.getInstance().sendPacket(targetAddress, (byte) 0x07, bytes);
                            if (AvatarManager.isDesktopContact(PrimeBluetoothService.this, targetAddress, targetAddress)) {
                                PrimeCompanionServer.INSTANCE.broadcastPacket((byte) 0x07, bytes);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error sending background avatar", e);
            }
        }).start();
    }


    private void saveBackgroundLastMessageToChatList(String targetName, String deviceAddr, String lastMsg) {
        if (targetName == null || targetName.isEmpty()) return;
        if (ChatHistoryManager.isDeviceForgotten(this, deviceAddr) || ChatHistoryManager.isDeviceForgotten(this, targetName)) return;
        try {
            String json = ChatHistoryManager.getPersistedChatsJson(this);
            JSONArray array = new JSONArray(json);
            JSONArray newArray = new JSONArray();
            JSONObject updatedObj = null;
            boolean foundMatch = false;

            long nowTs = System.currentTimeMillis();
            String timeStr = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(nowTs));

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String user = obj.optString("name", "");
                String id = obj.optString("id", "");

                boolean isGenericName = "Собеседник".equalsIgnoreCase(targetName) || "Prime Собеседник".equalsIgnoreCase(targetName) || "Контакт".equalsIgnoreCase(targetName);
                boolean isMatch = !foundMatch && ((deviceAddr != null && !deviceAddr.isEmpty() && deviceAddr.equalsIgnoreCase(id))
                        || (targetName != null && !targetName.isEmpty() && targetName.equalsIgnoreCase(id))
                        || (!isGenericName && user.equalsIgnoreCase(targetName) && !BluetoothAdapter.checkBluetoothAddress(user)));

                if (isMatch) {
                    foundMatch = true;
                    obj.put("lastMessage", lastMsg);
                    obj.put("time", timeStr);
                    obj.put("timestamp", nowTs);
                    String currentOnline = obj.optString("onlineStatus", "OFFLINE");
                    obj.put("onlineStatus", currentOnline);
                    
                    int currentUnread = obj.optInt("unreadCount", 0);
                    obj.put("unreadCount", currentUnread + 1);
                    
                    if (deviceAddr != null && !deviceAddr.isEmpty() && BluetoothAdapter.checkBluetoothAddress(deviceAddr)) {
                        obj.put("id", deviceAddr);
                    }
                    if (targetName != null && !targetName.isEmpty() && !BluetoothAdapter.checkBluetoothAddress(targetName) && !isGenericName) {
                        obj.put("name", targetName);
                    }
                    updatedObj = obj;
                } else {
                    newArray.put(obj);
                }
            }

            if (updatedObj == null) {
                updatedObj = new JSONObject();
                updatedObj.put("id", deviceAddr != null ? deviceAddr : targetName);
                String saveName = (targetName != null && !BluetoothAdapter.checkBluetoothAddress(targetName)) ? targetName : "Собеседник";
                updatedObj.put("name", saveName);
                updatedObj.put("lastMessage", lastMsg);
                updatedObj.put("time", timeStr);
                updatedObj.put("timestamp", nowTs);
                updatedObj.put("onlineStatus", "OFFLINE");
                updatedObj.put("messageStatus", "NONE");
                updatedObj.put("unreadCount", 1);
            }
            newArray.put(updatedObj);

            ChatHistoryManager.savePersistedChatsJson(this, newArray.toString());
            ChatListNotifier.INSTANCE.notifyChanged();
        } catch (Throwable e) {
            Log.e(TAG, "Failed to save background last message", e);
        }
    }

    private static ChatMessage parseBackgroundPhotoMessage(Context context, byte[] fullPayload, String sender, long photoTs, String photoTime) {
        if (fullPayload == null || fullPayload.length == 0) {
            return new ChatMessage("Фотография", photoTime, sender, false, null, photoTs, null, null);
        }
        try {
            String metaCheck = new String(fullPayload, 0, Math.min(fullPayload.length, 300), StandardCharsets.UTF_8);
            if (metaCheck.contains(":::MULTI:")) {
                ChatMessage multiMsg = ChatPersonActivity.parseMultiMediaPayload(context, fullPayload, sender, photoTs, photoTime);
                if (multiMsg != null) {
                    return multiMsg;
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
            if (photoBytes.length > 0) {
                try {
                    String ext = ".jpg";
                    if (photoBytes.length >= 12) {
                        if (photoBytes[0] == (byte) 'G' && photoBytes[1] == (byte) 'I' && photoBytes[2] == (byte) 'F') {
                            ext = ".gif";
                        } else if ((photoBytes[0] & 0xFF) == 0x89 && photoBytes[1] == 0x50 && photoBytes[2] == 0x4E && photoBytes[3] == 0x47) {
                            ext = ".png";
                        } else if (photoBytes[0] == 'R' && photoBytes[1] == 'I' && photoBytes[2] == 'F' && photoBytes[3] == 'F'
                                && photoBytes[8] == 'W' && photoBytes[9] == 'E' && photoBytes[10] == 'B' && photoBytes[11] == 'P') {
                            ext = ".webp";
                        }
                    }
                    String prefix = isStickerCaption ? "rec_sticker_" : "rec_photo_";
                    File photoFile = ChatHistoryManager.saveBytesToAtomicFile(context, prefix + (photoMsgId != null ? photoMsgId : photoTs) + ext, photoBytes);
                    if (photoFile != null) {
                        savedPhotoPath = photoFile.getAbsolutePath();
                    }
                } catch (Exception e) {
                    Log.e("PrimeBluetoothService", "Failed to save received photo in background", e);
                }
            }

            ChatMessage photoMsg = new ChatMessage(captionText, photoTime, sender, false, null, photoTs, savedPhotoPath, photoMsgId);
            photoMsg.setEdited(isEditedPhotoPacket);
            if (isStickerCaption) {
                photoMsg.setMessageType(ChatMessage.MessageType.STICKER);
                String[] parts = captionText.split(":", 3);
                if (parts.length > 1 && !parts[1].trim().isEmpty()) photoMsg.setStickerPackId(parts[1].trim());
                if (parts.length > 2 && !parts[2].trim().isEmpty()) photoMsg.setStickerPackName(parts[2].trim());
            } else {
                photoMsg.setMessageType(ChatMessage.MessageType.IMAGE);
            }
            photoMsg.refreshSmartMessageType();
            return photoMsg;
        } catch (Throwable e) {
            Log.e("PrimeBluetoothService", "Failed to parse background photo message", e);
            return new ChatMessage("Фотография", photoTime, sender, false, null, photoTs, null, null);
        }
    }

    private static ChatMessage parseBackgroundFileMessage(Context context, byte[] fullPayload, String sender, long timestamp, String time) {
        if (fullPayload == null || fullPayload.length == 0) {
            return new ChatMessage("Файл", time, sender, false, null, timestamp, null, null);
        }
        try {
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

            BiFunction<String, String, String> extractTag = (header, tag) -> {
                int idx = header.indexOf(tag);
                if (idx == -1) return null;
                int start = idx + tag.length();
                int end = header.indexOf(":::", start);
                if (end == -1) end = header.length();
                return header.substring(start, end).trim();
            };

            videoDuration = extractTag.apply(headerStr, ":::DURATION:::");
            String isVideoStr = extractTag.apply(headerStr, ":::IS_VIDEO:::");
            boolean isVideoFlag = "1".equals(isVideoStr);
            boolean isEditedFile = "1".equals(extractTag.apply(headerStr, ":::EDIT_MSG:::"));

            String[] parts = headerStr.split(":::");
            if (parts.length >= 1) msgId = parts[0];
            if (parts.length >= 2) fileName = parts[1];
            if (parts.length >= 3) {
                try { fileSize = Long.parseLong(parts[2]); } catch (Exception ignored) {}
            }
            if (parts.length >= 4) text = parts[3];

            String localSavedPath = null;
            if (fileDataBytes.length > 0) {
                try {
                    File localFile = ChatHistoryManager.saveBytesToAtomicFile(context, "rec_file_" + (msgId != null ? msgId : timestamp) + "_" + fileName, fileDataBytes);
                    if (localFile != null) {
                        localSavedPath = localFile.getAbsolutePath();
                    }
                } catch (Exception e) {
                    Log.e("PrimeBluetoothService", "Failed to save received file in background", e);
                }
            }

            ChatMessage msg = new ChatMessage(text, time, sender, false, null, timestamp, localSavedPath, msgId);
            msg.setEdited(isEditedFile);

            String msgTypeStr = extractTag.apply(headerStr, ":::MSG_TYPE:::");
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
            if (parsedType == ChatMessage.MessageType.VIDEO || (parsedType == ChatMessage.MessageType.STICKER && isVideoFlag)) {
                msg.setVideoDuration(videoDuration != null ? videoDuration : "00:00");
            } else if (parsedType == ChatMessage.MessageType.MUSIC) {
                msg.setAudioDuration(videoDuration != null ? videoDuration : "00:00");
                if (fileName.contains(" - ")) {
                    String[] tParts = fileName.split(" - ", 2);
                    msg.setArtistName(tParts[0].trim());
                    msg.setTrackTitle(tParts[1].trim());
                } else {
                    msg.setTrackTitle(fileName);
                }
            }

            msg.setFileName(fileName);
            msg.setFileSize(fileSize > 0 ? fileSize : fileDataBytes.length);
            msg.refreshSmartMessageType();

            return msg;
        } catch (Throwable e) {
            Log.e("PrimeBluetoothService", "Failed to parse background file message", e);
            return new ChatMessage("Файл", time, sender, false, null, timestamp, null, null);
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    public static void startService(Context context) {
        if (context == null) return;
        try {
            Intent serviceIntent = new Intent(context, PrimeBluetoothService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    context.startForegroundService(serviceIntent);
                } catch (Throwable bgError) {
                    Log.w(TAG, "Foreground service start disallowed, falling back to standard startService", bgError);
                    try { context.startService(serviceIntent); } catch (Throwable ignored) {}
                }
            } else {
                context.startService(serviceIntent);
            }
        } catch (Throwable e) {
            Log.e(TAG, "Failed to start service", e);
        }
    }

    public static void updateStatus(Context context, String contentText) {
        if (context == null) return;
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            Intent notificationIntent = new Intent(context, ChatListActivity.class);
            notificationIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    context, 0, notificationIntent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
            );

            Intent stopIntent = new Intent(context, PrimeBluetoothService.class);
            stopIntent.setAction(ACTION_STOP_SERVICE);
            PendingIntent stopPendingIntent = PendingIntent.getService(
                    context, 1, stopIntent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
            );

            Notification notification = new NotificationCompat.Builder(context, CHANNEL_ID)
                    .setContentTitle("Prime Messenger")
                    .setContentText(contentText != null ? contentText : "Служба Bluetooth активна")
                    .setSmallIcon(R.drawable.ic_prime_statusbar)
                    .setContentIntent(pendingIntent)
                    .setOngoing(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .addAction(R.drawable.ic_cancel, "Отключить фоновую работу", stopPendingIntent)
                    .build();

            nm.notify(NOTIFICATION_ID, notification);
        } catch (Throwable e) {
            Log.e(TAG, "Failed to update notification status", e);
        }
    }

    public static void stopService(Context context) {
        if (context == null) return;
        try {
            Intent serviceIntent = new Intent(context, PrimeBluetoothService.class);
            context.stopService(serviceIntent);
        } catch (Throwable e) {
            Log.e(TAG, "Failed to stop service", e);
        }
    }
}
