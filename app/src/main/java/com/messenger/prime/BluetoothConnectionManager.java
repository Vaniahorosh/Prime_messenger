package com.messenger.prime;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Единый потокобезопасный менеджер соединений Bluetooth Classic (RFCOMM) с пулом подключений (Multi-Peer).
 */
public class BluetoothConnectionManager {

    private static final String TAG = "BTConnectionManager";

    public enum ConnectionState {
        DISCONNECTED,
        LISTENING,
        CONNECTING,
        CONNECTED
    }

    public interface ConnectionCallback {
        void onStateChanged(String deviceAddress, ConnectionState state, String deviceName);
        void onPacketReceived(String fromAddress, byte type, byte[] payload);
        void onSendProgress(String deviceAddress, int progress);
        void onError(String deviceAddress, String errorMessage);
    }

    private static BluetoothConnectionManager instance;

    private final CopyOnWriteArrayList<ConnectionCallback> callbacks = new CopyOnWriteArrayList<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private AcceptThread acceptThread;
    
    // Пул активных соединений и их статусов
    private final ConcurrentHashMap<String, ConnectedThread> connectionPool = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ConnectionState> deviceStates = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> deviceNames = new ConcurrentHashMap<>();
    // Также храним исходящие потоки ConnectThread, чтобы избежать параллельных коннектов к одному устройству
    private final ConcurrentHashMap<String, ConnectThread> connectingThreads = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Handler> connectRetryHandlers = new ConcurrentHashMap<>();

    // =========================================================================
    // MAC Address Cooldown & Flood Guard (Time-limited after chat deletion)
    // =========================================================================

    public static final long DEFAULT_DELETE_COOLDOWN_MS = 12_000L;
    private final ConcurrentHashMap<String, Long> blockedMacExpirations = new ConcurrentHashMap<>();
    private volatile boolean blockedMacsLoaded = false;

    private void loadBlockedMacsFromPrefs() {
        blockedMacsLoaded = true;
        Context ctx = PrimeApplication.getAppContext();
        if (ctx != null) {
            try {
                SharedPreferences sp = ctx.getSharedPreferences("PrimeDeletedChats", Context.MODE_PRIVATE);
                if (sp.contains("blocked_macs")) {
                    // Migrate away from legacy permanent blocks so previously deleted devices can start fresh chats
                    sp.edit().remove("blocked_macs").apply();
                }
                Set<String> saved = sp.getStringSet("blocked_macs_timed", Collections.emptySet());
                long now = System.currentTimeMillis();
                boolean pruned = false;
                if (saved != null) {
                    for (String entry : saved) {
                        if (entry == null) continue;
                        int sep = entry.lastIndexOf('|');
                        if (sep <= 0) {
                            pruned = true;
                            continue;
                        }
                        String mac = entry.substring(0, sep).trim().toUpperCase(Locale.US);
                        try {
                            long expiry = Long.parseLong(entry.substring(sep + 1).trim());
                            if (expiry > now && !mac.isEmpty()) {
                                blockedMacExpirations.put(mac, expiry);
                            } else {
                                pruned = true;
                            }
                        } catch (NumberFormatException ignored) {
                            pruned = true;
                        }
                    }
                }
                if (pruned) {
                    saveBlockedMacsToPrefs();
                }
            } catch (Exception ignored) {}
        }
    }

    private void saveBlockedMacsToPrefs() {
        Context ctx = PrimeApplication.getAppContext();
        if (ctx != null) {
            try {
                SharedPreferences sp = ctx.getSharedPreferences("PrimeDeletedChats", Context.MODE_PRIVATE);
                Set<String> encoded = new HashSet<>();
                long now = System.currentTimeMillis();
                for (Map.Entry<String, Long> entry : blockedMacExpirations.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > now) {
                        encoded.add(entry.getKey() + "|" + entry.getValue());
                    }
                }
                sp.edit().putStringSet("blocked_macs_timed", encoded).apply();
            } catch (Exception ignored) {}
        }
    }

    public boolean isMacBlocked(String macAddress) {
        if (macAddress == null || macAddress.isEmpty()) return false;
        if (!blockedMacsLoaded) {
            loadBlockedMacsFromPrefs();
        }
        String clean = macAddress.trim().toUpperCase(Locale.US);
        Long expiry = blockedMacExpirations.get(clean);
        if (expiry == null) {
            return false;
        }
        if (System.currentTimeMillis() >= expiry) {
            blockedMacExpirations.remove(clean);
            saveBlockedMacsToPrefs();
            return false;
        }
        return true;
    }

    public void blockMacAddress(String macAddress, long durationMs, String reason) {
        if (macAddress == null || macAddress.isEmpty()) return;
        if (!blockedMacsLoaded) {
            loadBlockedMacsFromPrefs();
        }
        long effectiveDuration = (durationMs <= 0L) ? DEFAULT_DELETE_COOLDOWN_MS : durationMs;
        long expiry = (effectiveDuration == Long.MAX_VALUE)
                ? Long.MAX_VALUE
                : (System.currentTimeMillis() + effectiveDuration);
        String clean = macAddress.trim().toUpperCase(Locale.US);
        blockedMacExpirations.put(clean, expiry);
        saveBlockedMacsToPrefs();

        disconnect(macAddress);
        if (!clean.equals(macAddress)) {
            disconnect(clean);
        }

        Context ctx = PrimeApplication.getAppContext();
        if (ctx != null) {
            try {
                PrimeBluetoothService.cancelReconnect(ctx, macAddress);
                PrimeBluetoothService.cancelReconnect(ctx, clean);
                ChatHistoryManager.recordChatDeletedTombstone(ctx, macAddress);
                ChatHistoryManager.recordChatDeletedTombstone(ctx, clean);
            } catch (Exception ignored) {}
        }
    }

    public void unblockMacAddress(String macAddress) {
        if (macAddress == null || macAddress.isEmpty()) return;
        if (!blockedMacsLoaded) {
            loadBlockedMacsFromPrefs();
        }
        String clean = macAddress.trim().toUpperCase(Locale.US);
        blockedMacExpirations.remove(clean);
        saveBlockedMacsToPrefs();

        Context ctx = PrimeApplication.getAppContext();
        if (ctx != null) {
            try {
                PrimeBluetoothService.allowReconnect(ctx, macAddress);
                PrimeBluetoothService.allowReconnect(ctx, clean);
                ChatHistoryManager.clearChatDeletedTombstone(ctx, macAddress);
                ChatHistoryManager.clearChatDeletedTombstone(ctx, clean);
                ChatHistoryManager.unmarkDeviceForgotten(ctx, macAddress);
                ChatHistoryManager.setPendingDeleteSync(ctx, macAddress, false);
                ChatHistoryManager.setPendingDeleteSync(ctx, clean, false);
            } catch (Exception ignored) {}
        }
    }

    public static synchronized BluetoothConnectionManager getInstance() {
        if (instance == null) {
            instance = new BluetoothConnectionManager();
        }
        return instance;
    }

    private BluetoothConnectionManager() {}

    public void registerCallback(ConnectionCallback callback) {
        if (callback != null && !callbacks.contains(callback)) {
            callbacks.add(callback);
            // Пробрасываем текущие статусы всех активных устройств
            mainHandler.post(() -> {
                for (String address : deviceStates.keySet()) {
                    ConnectionState state = deviceStates.get(address);
                    String name = deviceNames.get(address);
                    if (state != null) {
                        callback.onStateChanged(address, state, name);
                    }
                }
            });
        }
    }

    public void unregisterCallback(ConnectionCallback callback) {
        if (callback != null) {
            callbacks.remove(callback);
        }
    }

    public void setCallback(ConnectionCallback callback) {
        registerCallback(callback);
    }

    public void removeCallback(ConnectionCallback callback) {
        unregisterCallback(callback);
    }

    public synchronized ConnectionState getState() {
        if (!connectionPool.isEmpty()) {
            return ConnectionState.CONNECTED;
        }
        return ConnectionState.DISCONNECTED;
    }

    private static String normalizeKey(String key) {
        return key == null ? "" : key.trim().toUpperCase(Locale.US);
    }

    public synchronized ConnectionState getState(String deviceAddress) {
        if (deviceAddress == null) return getState();
        String norm = normalizeKey(deviceAddress);
        ConnectionState st = deviceStates.get(norm);
        return st != null ? st : deviceStates.getOrDefault(deviceAddress, ConnectionState.DISCONNECTED);
    }

    public synchronized boolean isConnected(String deviceAddress) {
        if (deviceAddress == null || deviceAddress.isEmpty()) {
            for (ConnectedThread t : new HashSet<>(connectionPool.values())) {
                if (t != null && t.isSocketConnected()) return true;
            }
            return false;
        }
        ConnectedThread thread = getThreadFor(deviceAddress);
        return thread != null && thread.isSocketConnected();
    }

    public synchronized int getConnectedDeviceCount() {
        int count = 0;
        for (ConnectedThread t : new HashSet<>(connectionPool.values())) {
            if (t != null && t.isSocketConnected()) count++;
        }
        return count;
    }

    private synchronized void setState(String deviceAddress, ConnectionState newState, String deviceName) {
        if (deviceAddress == null || deviceAddress.isEmpty()) return;
        String key = normalizeKey(deviceAddress);

        deviceStates.put(key, newState);
        if (deviceName != null && !deviceName.isEmpty()) {
            deviceNames.put(key, deviceName);
        }

        final String finalName = deviceNames.getOrDefault(key, "Prime User");

        mainHandler.post(() -> {
            for (ConnectionCallback cb : callbacks) {
                try {
                    cb.onStateChanged(deviceAddress, newState, finalName);
                } catch (Exception e) {
                    Log.e(TAG, "Error in onStateChanged callback", e);
                }
            }
        });
    }

    private void notifyPacketReceived(String deviceAddress, byte type, byte[] payload) {
        final byte[] data = payload != null ? payload : new byte[0];
        if (type == 0x01 && data.length > 0) { // TYPE_TEXT
            try {
                String str = new String(data, StandardCharsets.UTF_8);
                String remoteName = null;
                if (str.startsWith("HANDSHAKE:")) {
                    String sub = str.substring(10).trim();
                    if (sub.contains("name=")) {
                        for (String p : sub.split(";")) {
                            if (p.startsWith("name=")) remoteName = p.substring(5);
                        }
                    } else if (!sub.isEmpty()) remoteName = sub;
                } else if (str.startsWith("HANDSHAKE_ACK:")) {
                    String sub = str.substring(14).trim();
                    if (sub.contains("name=")) {
                        for (String p : sub.split(";")) {
                            if (p.startsWith("name=")) remoteName = p.substring(5);
                        }
                    } else if (!sub.isEmpty()) remoteName = sub;
                }
                if (remoteName != null && !remoteName.isEmpty()) {
                    setRemoteUsername(deviceAddress, remoteName);
                }
            } catch (Exception ignored) {}
        }
        mainHandler.post(() -> {
            for (ConnectionCallback cb : callbacks) {
                try {
                    cb.onPacketReceived(deviceAddress, type, data);
                } catch (Exception e) {
                    Log.e(TAG, "Error in onPacketReceived callback", e);
                }
            }
        });
    }

    private void notifyError(String deviceAddress, String errorMsg) {
        mainHandler.post(() -> {
            for (ConnectionCallback cb : callbacks) {
                try {
                    cb.onError(deviceAddress, errorMsg);
                } catch (Exception e) {
                    Log.e(TAG, "Error in onError callback", e);
                }
            }
        });
    }

    private void notifySendProgress(String deviceAddress, int progress) {
        mainHandler.post(() -> {
            for (ConnectionCallback cb : callbacks) {
                try {
                    cb.onSendProgress(deviceAddress, progress);
                } catch (Exception e) {
                    Log.e(TAG, "Error in onSendProgress callback", e);
                }
            }
        });
    }

    /**
     * Арбитраж ролей по именам пользователей/устройств (localName vs remoteName).
     * Избегает возврата "02:00:00:00:00:00" на Android 6.0+.
     */
    public static boolean isClientInitiator(String localName, String remoteName) {
        if (localName == null || remoteName == null || localName.trim().isEmpty() || remoteName.trim().isEmpty()) {
            return true;
        }
        String loc = localName.trim().toUpperCase(Locale.ROOT);
        String rem = remoteName.trim().toUpperCase(Locale.ROOT);
        int comp = loc.compareTo(rem);
        if (comp != 0) {
            return comp > 0;
        }
        return loc.hashCode() >= rem.hashCode();
    }

    /**
     * Запуск сервера (AcceptThread) для прослушивания входящих подключений.
     */
    @SuppressLint("MissingPermission")
    public synchronized void startServer(BluetoothAdapter adapter, UUID serviceUuid) {
        if (adapter == null || !adapter.isEnabled()) return;
        if (acceptThread == null || !acceptThread.isAlive()) {
            acceptThread = new AcceptThread(adapter, serviceUuid);
            acceptThread.start();
        }
    }

    public synchronized void connectToDevice(BluetoothAdapter adapter, BluetoothDevice device, UUID serviceUuid, String localIdentifier, String remoteIdentifier) {
        connectToDevice(adapter, device, serviceUuid, localIdentifier, remoteIdentifier, false);
    }

    /**
     * Подключение к устройству с детерминированным сравнением имен и поддержкой принудительного флага forceClient.
     */
    @SuppressLint("MissingPermission")
    public synchronized void connectToDevice(BluetoothAdapter adapter, BluetoothDevice device, UUID serviceUuid, String localIdentifier, String remoteIdentifier, boolean forceClient) {
        if (adapter == null || !adapter.isEnabled() || device == null) return;

        if (isMacBlocked(device.getAddress())) {
            Log.w(TAG, "DDoS Guard: Connect request blocked for MAC: " + device.getAddress());
            return;
        }

        if (isConnected(device.getAddress())) {
            Log.d(TAG, "Already connected to target device: " + device.getAddress());
            setState(device.getAddress(), ConnectionState.CONNECTED, device.getName());
            return;
        }

        // Всегда запускаем сервер прослушивания на обоих устройствах
        startServer(adapter, serviceUuid);

        String localName = localIdentifier;
        if (localName == null || localName.isEmpty()) {
            try { localName = adapter.getName(); } catch (SecurityException ignored) {}
        }
        if (localName == null || localName.isEmpty()) localName = "Device_A";

        String remoteName = remoteIdentifier;
        if (remoteName == null || remoteName.isEmpty()) {
            try { remoteName = device.getName(); } catch (SecurityException ignored) {}
        }
        if (remoteName == null || remoteName.isEmpty()) {
            remoteName = device.getAddress();
        }

        boolean shouldBeClient = forceClient || isClientInitiator(localName, remoteName);

        Log.d(TAG, "Role arbitration: Local='" + localName + "' vs Remote='" + remoteName + "', forceClient=" + forceClient + " -> shouldBeClient=" + shouldBeClient);

        if (!shouldBeClient) {
            Log.d(TAG, "Role arbitration: Local device (" + localName + ") acts as Server, waiting for client connection...");
            Handler retryHandler = connectRetryHandlers.get(device.getAddress());
            if (retryHandler == null) {
                retryHandler = new Handler(Looper.getMainLooper());
                connectRetryHandlers.put(device.getAddress(), retryHandler);
            } else {
                retryHandler.removeCallbacksAndMessages(null);
            }
            final BluetoothAdapter adp = adapter;
            final BluetoothDevice dev = device;
            final UUID uuid = serviceUuid;
            retryHandler.postDelayed(() -> {
                if (isMacBlocked(dev.getAddress())) {
                    Log.d(TAG, "Server wait timeout fallback aborted: device " + dev.getAddress() + " is blocked/deleted.");
                    return;
                }
                if (!isConnected(dev.getAddress())) {
                    synchronized (BluetoothConnectionManager.this) {
                        ConnectThread existing = connectingThreads.get(dev.getAddress());
                        if (existing != null && existing.isRecentAndAlive()) {
                            Log.d(TAG, "Server wait timeout fallback: reusing active ConnectThread for " + dev.getAddress());
                            return;
                        }
                        if (existing != null && existing.isAlive()) {
                            existing.cancel();
                        }
                        Log.d(TAG, "Server wait timeout fallback: forcing client connection to " + dev.getAddress());
                        ConnectThread ct = new ConnectThread(adp, dev, uuid);
                        connectingThreads.put(dev.getAddress(), ct);
                        ct.start();
                    }
                    setState(dev.getAddress(), ConnectionState.CONNECTING, dev.getName());
                }
            }, 1200L);
            return;
        }

        ConnectThread currentCT = connectingThreads.get(device.getAddress());
        if (currentCT != null && currentCT.isRecentAndAlive()) {
            Log.d(TAG, "Connection attempt already active for " + device.getAddress() + ", reusing existing ConnectThread.");
            return;
        }
        if (currentCT != null && currentCT.isAlive()) {
            currentCT.cancel();
        }
        
        ConnectThread newCT = new ConnectThread(adapter, device, serviceUuid);
        connectingThreads.put(device.getAddress(), newCT);
        newCT.start();
        setState(device.getAddress(), ConnectionState.CONNECTING, device.getName());
    }

    /**
     * Переход в состояние активного соединения после успешного коннекта.
     */
    @SuppressLint("MissingPermission")
    public synchronized void onSocketConnected(BluetoothSocket socket, BluetoothDevice device) {
        if (socket == null || !socket.isConnected() || device == null) return;

        String devAddr = device.getAddress();
        String devAddrUpper = normalizeKey(devAddr);

        if (isMacBlocked(devAddr) || isMacBlocked(devAddrUpper)) {
            Log.w(TAG, "Socket connected from blocked/deleted MAC: " + devAddr + ", closing socket.");
            try { socket.close(); } catch (Exception ignored) {}
            return;
        }

        String devName = "";
        try {
            devName = device.getName() != null ? device.getName() : "Prime User";
        } catch (SecurityException ignored) {}

        ConnectThread ct = connectingThreads.remove(devAddrUpper);
        if (ct == null && devAddr != null) ct = connectingThreads.remove(devAddr);
        if (ct != null) ct.cancel();

        Handler rh = connectRetryHandlers.remove(devAddrUpper);
        if (rh != null) rh.removeCallbacksAndMessages(null);
        if (devAddr != null) {
            Handler rh2 = connectRetryHandlers.remove(devAddr);
            if (rh2 != null) rh2.removeCallbacksAndMessages(null);
        }

        ConnectedThread oldCt = connectionPool.get(devAddrUpper);
        if (oldCt == null && devAddr != null) oldCt = connectionPool.get(devAddr);
        if (oldCt != null && oldCt.isAlive()) {
            if (oldCt.isSocketConnected()) {
                Log.d(TAG, "Already connected to " + devAddr + ", keeping active connection.");
                closeSocketQuietly(socket);
                setState(devAddr, ConnectionState.CONNECTED, devName);
                return;
            } else {
                Log.d(TAG, "Stale thread found in pool for " + devAddr + ", replacing with active connection.");
                oldCt.cancel();
            }
        }

        ConnectedThread newThread = new ConnectedThread(socket);
        String canonicalKey = !devAddrUpper.isEmpty() ? devAddrUpper : normalizeKey(devName);
        if (!canonicalKey.isEmpty()) {
            connectionPool.put(canonicalKey, newThread);
        }
        BluetoothSocketHolder.registerConnection(devAddr, devName, socket, newThread);
        newThread.start();

        setState(devAddr, ConnectionState.CONNECTED, devName);
    }

    public synchronized ConnectedThread getThreadFor(String addressOrName) {
        Set<ConnectedThread> uniqueThreads = new HashSet<>(connectionPool.values());
        if (addressOrName == null || addressOrName.isEmpty()) {
            ConnectedThread single = null;
            int aliveCount = 0;
            for (ConnectedThread t : uniqueThreads) {
                if (t != null && t.isSocketConnected()) {
                    single = t;
                    aliveCount++;
                }
            }
            return aliveCount == 1 ? single : null;
        }

        String upperAddr = normalizeKey(addressOrName);
        ConnectedThread r = connectionPool.get(upperAddr);
        if (r != null && r.isSocketConnected()) return r;

        r = connectionPool.get(addressOrName);
        if (r != null && r.isSocketConnected()) return r;

        for (ConnectedThread thread : uniqueThreads) {
            if (thread != null && thread.isSocketConnected()) {
                if (addressOrName.equalsIgnoreCase(thread.getThreadDeviceAddress()) ||
                    addressOrName.equalsIgnoreCase(thread.getThreadRemoteUsername())) {
                    return thread;
                }
            }
        }

        boolean isGeneric = "Собеседник".equalsIgnoreCase(addressOrName) ||
                            "Prime Собеседник".equalsIgnoreCase(addressOrName) ||
                            "Устройство".equalsIgnoreCase(addressOrName);

        if (isGeneric) {
            ConnectedThread single = null;
            int aliveCount = 0;
            for (ConnectedThread thread : uniqueThreads) {
                if (thread != null && thread.isSocketConnected()) {
                    single = thread;
                    aliveCount++;
                }
            }
            if (aliveCount == 1) return single;
        }

        return null;
    }

    public synchronized void setRemoteUsername(String deviceAddress, String username) {
        if (username == null || username.isEmpty()) return;
        ConnectedThread t = getThreadFor(deviceAddress);
        if (t != null) {
            t.setThreadRemoteUsername(username);
        }
    }

    public synchronized String getThreadRemoteUsername(String deviceAddress) {
        ConnectedThread t = getThreadFor(deviceAddress);
        return t != null ? t.getThreadRemoteUsername() : null;
    }

    /**
     * Отправка пакета через активный сокет.
     */
    public synchronized void sendPacket(String deviceAddress, byte type, byte[] payload) {
        ConnectedThread r = getThreadFor(deviceAddress);
        if (r != null && r.isAlive()) {
            r.sendPacket(type, payload);
        } else {
            Log.w(TAG, "Cannot send packet, no active connected thread for " + deviceAddress);
        }
    }

    /**
     * Синхронная отправка пакета с ожиданием записи и flush() в RFCOMM поток перед закрытием сокета.
     */
    public boolean sendPacketAndWait(String deviceAddress, byte type, byte[] payload, long timeoutMs) {
        ConnectedThread r;
        synchronized (this) {
            r = getThreadFor(deviceAddress);
        }
        if (r != null && r.isSocketConnected()) {
            return r.sendPacketAndWait(type, payload, timeoutMs);
        }
        return false;
    }

    public synchronized void streamFilePacket(String deviceAddress, byte type, byte[] header, java.io.File file) {
        ConnectedThread r = getThreadFor(deviceAddress);
        if (r != null && r.isAlive()) {
            r.streamFilePacket(type, header, file);
        } else {
            Log.w(TAG, "Cannot stream file packet, no active connected thread for " + deviceAddress);
        }
    }

    public synchronized void broadcastPacket(byte type, byte[] payload) {
        for (ConnectedThread r : new HashSet<>(connectionPool.values())) {
            if (r != null && r.isAlive()) {
                r.sendPacket(type, payload);
            }
        }
    }

    public synchronized void cancelCurrentMediaSend(String deviceAddress) {
        ConnectedThread r = getThreadFor(deviceAddress);
        if (r != null) {
            r.cancelCurrentMediaSend();
        }
    }

    /**
     * Отключение активного соединения.
     */
    public synchronized void disconnect(String deviceAddress) {
        if (deviceAddress == null) {
            disconnect();
            return;
        }
        String upperAddr = deviceAddress.toUpperCase(Locale.US);

        Handler rh = connectRetryHandlers.remove(deviceAddress);
        if (rh != null) rh.removeCallbacksAndMessages(null);
        Handler rhu = connectRetryHandlers.remove(upperAddr);
        if (rhu != null) rhu.removeCallbacksAndMessages(null);

        ConnectThread ct = connectingThreads.remove(deviceAddress);
        if (ct != null) ct.cancel();
        ConnectThread ctu = connectingThreads.remove(upperAddr);
        if (ctu != null) ctu.cancel();

        ConnectedThread ctd = connectionPool.remove(deviceAddress);
        if (ctd != null) ctd.cancel();
        ConnectedThread ctdu = connectionPool.remove(upperAddr);
        if (ctdu != null) ctdu.cancel();

        setState(deviceAddress, ConnectionState.DISCONNECTED, null);
    }

    public synchronized void disconnect() {
        stopAll();
    }

    /**
     * Полный сброс всех потоков и ресурсов.
     */
    public synchronized void stopAll() {
        for (Handler h : connectRetryHandlers.values()) {
            if (h != null) h.removeCallbacksAndMessages(null);
        }
        connectRetryHandlers.clear();

        for (ConnectThread ct : connectingThreads.values()) {
            ct.cancel();
        }
        connectingThreads.clear();

        for (String addr : connectionPool.keySet()) {
            ConnectedThread ctd = connectionPool.get(addr);
            if (ctd != null) ctd.cancel();
            setState(addr, ConnectionState.DISCONNECTED, null);
        }
        connectionPool.clear();
        deviceStates.clear();
        deviceNames.clear();

        stopAcceptThread();
    }

    private synchronized void stopAcceptThread() {
        if (acceptThread != null) {
            acceptThread.cancel();
            acceptThread = null;
        }
    }

    private static void closeSocketQuietly(BluetoothSocket socket) {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {}
        }
    }

    // =========================================================================
    // Inner Thread Classes
    // =========================================================================

    @SuppressLint("MissingPermission")
    private class AcceptThread extends Thread {
        private BluetoothServerSocket mmServerSocket;
        private final BluetoothAdapter mmAdapter;
        private final UUID mmUuid;
        private volatile boolean isRunning = true;

        public AcceptThread(BluetoothAdapter adapter, UUID uuid) {
            mmAdapter = adapter;
            mmUuid = uuid;
        }

        public void run() {
            while (isRunning) {
                if (mmServerSocket == null) {
                    if (mmAdapter != null && mmAdapter.isEnabled()) {
                        try {
                            mmServerSocket = mmAdapter.listenUsingInsecureRfcommWithServiceRecord("PrimeChat", mmUuid);
                        } catch (Exception e) {
                            Log.w(TAG, "Failed to create server socket, retrying in 1000ms...", e);
                            try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
                            continue;
                        }
                    } else {
                        try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
                        continue;
                    }
                }

                if (mmServerSocket == null) {
                    try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
                    continue;
                }

                BluetoothSocket socket = null;
                try {
                    socket = mmServerSocket.accept();
                } catch (Exception e) {
                    if (!isRunning) break;
                    Log.w(TAG, "Server accept() failed, recreating server socket...", e);
                    try {
                        if (mmServerSocket != null) mmServerSocket.close();
                    } catch (Exception ignored) {}
                    mmServerSocket = null;
                    try { Thread.sleep(500); } catch (InterruptedException ignored) {}
                    continue;
                }

                if (socket != null && socket.isConnected()) {
                    BluetoothDevice remoteDevice = null;
                    try {
                        remoteDevice = socket.getRemoteDevice();
                    } catch (Exception ignored) {}

                    if (remoteDevice == null) {
                        closeSocketQuietly(socket);
                        continue;
                    }

                    String devAddr = remoteDevice.getAddress();
                    if (isMacBlocked(devAddr)) {
                        Log.w(TAG, "AcceptThread: rejecting incoming socket from blocked/deleted MAC: " + devAddr);
                        closeSocketQuietly(socket);
                        continue;
                    }
                    onSocketConnected(socket, remoteDevice);
                }
            }
        }

        public void cancel() {
            isRunning = false;
            if (mmServerSocket != null) {
                try {
                    mmServerSocket.close();
                } catch (IOException ignored) {}
                mmServerSocket = null;
            }
        }
    }

    @SuppressLint("MissingPermission")
    private class ConnectThread extends Thread {
        private final BluetoothAdapter mmAdapter;
        private final BluetoothDevice mmDevice;
        private final UUID mmUuid;
        private final long creationTime;
        private BluetoothSocket mmSocket;
        private volatile boolean isHandedOff = false;
        private volatile boolean isCancelled = false;

        public ConnectThread(BluetoothAdapter adapter, BluetoothDevice device, UUID uuid) {
            mmAdapter = adapter;
            mmDevice = device;
            mmUuid = uuid;
            creationTime = System.currentTimeMillis();
        }

        public boolean isRecentAndAlive() {
            return isAlive() && !isCancelled && (System.currentTimeMillis() - creationTime < 8000L);
        }

        public void run() {
            try {
                if (isCancelled || isMacBlocked(mmDevice.getAddress())) return;
                if (mmAdapter != null && mmAdapter.isDiscovering()) {
                    try {
                        mmAdapter.cancelDiscovery();
                        Thread.sleep(80);
                    } catch (Exception ignored) {}
                }

                BluetoothSocket socket = null;

                boolean isComputer = false;
                try {
                    if (mmDevice.getBluetoothClass() != null && mmDevice.getBluetoothClass().getMajorDeviceClass() == android.bluetooth.BluetoothClass.Device.Major.COMPUTER) {
                        isComputer = true;
                    }
                } catch (Exception ignored) {}

                boolean isBonded = false;
                try {
                    isBonded = mmDevice.getBondState() == BluetoothDevice.BOND_BONDED;
                } catch (Exception ignored) {}

                // Stage 1: Fast Direct RFCOMM Channel 1 (Instant phone-to-phone connection across all app versions)
                if (socket == null && !isCancelled && !isComputer) {
                    try {
                        socket = (BluetoothSocket) mmDevice.getClass()
                                .getMethod("createRfcommSocket", int.class)
                                .invoke(mmDevice, 1);
                        if (socket != null) {
                            this.mmSocket = socket;
                            socket.connect();
                        }
                    } catch (Exception eFallback) {
                        Log.w(TAG, "Stage 1 (Direct Channel 1 RFCOMM) failed: " + eFallback.getMessage());
                        closeSocketQuietly(socket);
                        socket = null;
                    }
                }

                // Stage 2: Standard Insecure RFCOMM (SDP Search)
                if (socket == null && !isCancelled) {
                    try {
                        socket = mmDevice.createInsecureRfcommSocketToServiceRecord(mmUuid);
                        if (socket != null) {
                            this.mmSocket = socket;
                            socket.connect();
                        }
                    } catch (Exception e1) {
                        Log.w(TAG, "Stage 2 (Insecure RFCOMM SDP) failed: " + e1.getMessage());
                        closeSocketQuietly(socket);
                        socket = null;
                    }
                }

                // Stage 3: Reflection Insecure RFCOMM
                if (socket == null && !isCancelled) {
                    try {
                        socket = (BluetoothSocket) mmDevice.getClass()
                                .getMethod("createInsecureRfcommSocketToServiceRecord", UUID.class)
                                .invoke(mmDevice, mmUuid);
                        if (socket != null) {
                            this.mmSocket = socket;
                            socket.connect();
                        }
                    } catch (Exception e3) {
                        Log.w(TAG, "Stage 3 (Reflection Insecure RFCOMM) failed: " + e3.getMessage());
                        closeSocketQuietly(socket);
                        socket = null;
                    }
                }

                // Stage 4: Secure RFCOMM (If Bonded)
                if (socket == null && !isCancelled && isBonded) {
                    try {
                        socket = mmDevice.createRfcommSocketToServiceRecord(mmUuid);
                        if (socket != null) {
                            this.mmSocket = socket;
                            socket.connect();
                        }
                    } catch (Exception eSecure) {
                        Log.w(TAG, "Stage 4 (Secure RFCOMM Bonded) failed: " + eSecure.getMessage());
                        closeSocketQuietly(socket);
                        socket = null;
                    }
                }

                if (isCancelled) {
                    closeSocketQuietly(socket);
                    return;
                }

                if (socket != null && socket.isConnected()) {
                    this.isHandedOff = true;
                    onSocketConnected(socket, mmDevice);
                } else {
                    notifyError(mmDevice.getAddress(), "Не удалось установить прямое соединение с устройством");
                    setState(mmDevice.getAddress(), ConnectionState.DISCONNECTED, null);
                }
            } finally {
                connectingThreads.remove(mmDevice.getAddress());
            }
        }

        public void cancel() {
            if (isHandedOff) return;
            isCancelled = true;
            closeSocketQuietly(mmSocket);
        }
    }

    private class ConnectedThread extends Thread {
        private final BluetoothSocket mmSocket;
        private final DataInputStream mmInStream;
        private final DataOutputStream mmOutStream;
        private final ExecutorService writeExecutor = Executors.newSingleThreadExecutor();
        private volatile boolean isRunning = true;
        private final String threadDeviceAddress;
        private volatile String threadRemoteUsername;

        public boolean isSocketConnected() {
            return isRunning && mmSocket != null && mmSocket.isConnected();
        }

        public String getThreadDeviceAddress() {
            return threadDeviceAddress;
        }

        public String getThreadRemoteUsername() {
            return threadRemoteUsername;
        }

        public void setThreadRemoteUsername(String username) {
            if (username != null && !username.isEmpty()) {
                this.threadRemoteUsername = username;
            }
        }

        @SuppressLint("MissingPermission")
        public ConnectedThread(BluetoothSocket socket) {
            mmSocket = socket;
            String addr = "";
            String name = "";
            try {
                if (socket != null && socket.getRemoteDevice() != null) {
                    addr = socket.getRemoteDevice().getAddress();
                    name = socket.getRemoteDevice().getName();
                }
            } catch (Exception ignored) {}
            this.threadDeviceAddress = addr;
            this.threadRemoteUsername = name;
            
            DataInputStream tmpIn = null;
            DataOutputStream tmpOut = null;
            try {
                if (socket != null) {
                    tmpIn = new DataInputStream(new BufferedInputStream(socket.getInputStream(), 65536));
                    tmpOut = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(), 65536));
                }
            } catch (IOException e) {
                Log.e(TAG, "Sockets streams create failed", e);
            }
            mmInStream = tmpIn;
            mmOutStream = tmpOut;
        }

        private volatile boolean isMediaSendingCancelled = false;
        private final AtomicBoolean isDisconnectNotified = new AtomicBoolean(false);

        private void handleThreadDisconnect(String errorMsg, boolean isMediaPacket) {
            if (isDisconnectNotified.compareAndSet(false, true)) {
                if (isMediaPacket) {
                    notifySendProgress(threadDeviceAddress, -1);
                }
                notifyError(threadDeviceAddress, errorMsg);
                setState(threadDeviceAddress, ConnectionState.DISCONNECTED, null);
                cancel();
            }
        }

        private static final long KEEP_ALIVE_INTERVAL_MS = 12_000L;
        private static final long RX_INACTIVITY_TIMEOUT_MS = 75_000L;
        private volatile long lastRxElapsedRealtime = SystemClock.elapsedRealtime();

        private final Handler keepAliveHandler = new Handler(Looper.getMainLooper());
        private final Runnable keepAliveRunnable = new Runnable() {
            @Override
            public void run() {
                if (isRunning && mmOutStream != null) {
                    long idleMs = SystemClock.elapsedRealtime() - lastRxElapsedRealtime;
                    if (idleMs > RX_INACTIVITY_TIMEOUT_MS) {
                        Log.w(TAG, "RX inactivity timeout (" + idleMs + "ms) for " + threadDeviceAddress + ", closing dead socket");
                        handleThreadDisconnect("Таймаут соединения", false);
                        return;
                    }
                    sendPacket((byte) 0x03, new byte[0]); // TYPE_PING (0x03)
                    keepAliveHandler.postDelayed(this, KEEP_ALIVE_INTERVAL_MS);
                }
            }
        };

        public void run() {
            if (mmInStream == null) return;
            lastRxElapsedRealtime = SystemClock.elapsedRealtime();
            keepAliveHandler.postDelayed(keepAliveRunnable, KEEP_ALIVE_INTERVAL_MS);
            try {
                while (isRunning) {
                    try {
                        byte type = mmInStream.readByte();
                        int length = mmInStream.readInt();

                        if (length < 0 || length > 50 * 1024 * 1024) {
                            throw new IOException("Invalid or excessive packet length: " + length);
                        }

                        byte[] payloadData;
                        try {
                            payloadData = new byte[length];
                        } catch (OutOfMemoryError oom) {
                            throw new IOException("OOM allocating payload buffer: " + length);
                        }

                        if (length > 0) {
                            mmInStream.readFully(payloadData);
                        }

                        lastRxElapsedRealtime = SystemClock.elapsedRealtime();

                        if (type == 0x03) { // TYPE_PING -> reply with TYPE_ACK (0x06) immediately even in background
                            sendPacket((byte) 0x06, new byte[0]);
                            continue;
                        }
                        if (type == 0x06) { // TYPE_ACK -> keep-alive/receipt ack updates RX timestamp
                            continue;
                        }

                        notifyPacketReceived(threadDeviceAddress, type, payloadData);
                    } catch (IOException e) {
                        if (isRunning) {
                            Log.e(TAG, "Connection lost during read", e);
                            handleThreadDisconnect("Соединение сброшено", false);
                        }
                        break;
                    }
                }
            } finally {
                keepAliveHandler.removeCallbacks(keepAliveRunnable);
            }
        }

        public void cancelCurrentMediaSend() {
            isMediaSendingCancelled = true;
        }

        public void sendPacket(byte type, byte[] payload) {
            if (!isRunning || mmOutStream == null) return;
            boolean isMediaPacket = (type == 0x02 || type == 0x0E); // TYPE_PHOTO (0x02), TYPE_FILE (0x0E)
            if (isMediaPacket) {
                isMediaSendingCancelled = false;
            }
            writeExecutor.execute(() -> writePacketSync(type, payload, isMediaPacket));
        }

        public boolean sendPacketAndWait(byte type, byte[] payload, long timeoutMs) {
            if (!isRunning || mmOutStream == null) return false;
            boolean isMediaPacket = (type == 0x02 || type == 0x0E);
            try {
                Future<Boolean> future = writeExecutor.submit(() -> writePacketSync(type, payload, isMediaPacket));
                return future.get(Math.max(150L, timeoutMs), TimeUnit.MILLISECONDS);
            } catch (Exception e) {
                Log.w(TAG, "sendPacketAndWait failed or timed out for type " + type + ": " + e.getMessage());
                return false;
            }
        }

        private boolean writePacketSync(byte type, byte[] payload, boolean isMediaPacket) {
            try {
                synchronized (this) {
                    if (!isRunning || mmOutStream == null) return false;
                    mmOutStream.writeByte(type);
                    int len = payload != null ? payload.length : 0;
                    mmOutStream.writeInt(len);
                    if (len > 0 && payload != null) {
                        int offset = 0;
                        int chunkSize = 16384; // 16 KB for stability (prevents BT stack buffer overflow)
                        long lastProgressReportTime = 0L;
                        int lastReportedProgress = -1;

                        while (offset < len) {
                            if (!isRunning) return false;
                            if (isMediaPacket && isMediaSendingCancelled) {
                                Log.d(TAG, "Media send cancelled by user");
                                isMediaSendingCancelled = false;
                                notifySendProgress(threadDeviceAddress, -1);
                                throw new IOException("Media send cancelled by user - socket desynced, forcing reconnect.");
                            }
                            int bytesToWrite = Math.min(chunkSize, len - offset);
                            mmOutStream.write(payload, offset, bytesToWrite);
                            mmOutStream.flush();
                            offset += bytesToWrite;

                            if (isMediaPacket) {
                                int progress = (int) ((offset * 100L) / len);
                                long now = SystemClock.elapsedRealtime();
                                if (progress != lastReportedProgress && (now - lastProgressReportTime > 80L || progress == 100)) {
                                    lastReportedProgress = progress;
                                    lastProgressReportTime = now;
                                    notifySendProgress(threadDeviceAddress, progress);
                                }
                            }
                        }
                        mmOutStream.flush();
                        if (isMediaPacket && !isMediaSendingCancelled) {
                            notifySendProgress(threadDeviceAddress, 100);
                        }
                    } else {
                        mmOutStream.flush();
                    }
                }
                return true;
            } catch (IOException e) {
                Log.e(TAG, "Error writing packet type " + type, e);
                if (isRunning) {
                    handleThreadDisconnect("Ошибка отправки данных: " + e.getMessage(), isMediaPacket);
                }
                return false;
            }
        }
        
        public void streamFilePacket(byte type, byte[] header, java.io.File file) {
            if (!isRunning || mmOutStream == null) return;
            if (file == null || !file.exists() || !file.canRead()) {
                Log.w(TAG, "streamFilePacket: file does not exist or unreadable, skipping send");
                notifySendProgress(threadDeviceAddress, -1);
                return;
            }
            boolean isMediaPacket = (type == 0x02 || type == 0x0E); // TYPE_PHOTO (0x02), TYPE_FILE (0x0E)
            if (isMediaPacket) {
                isMediaSendingCancelled = false;
            }
            writeExecutor.execute(() -> {
                try {
                    synchronized (this) {
                        if (file == null || !file.exists() || !file.canRead()) {
                            Log.w(TAG, "streamFilePacket async: file missing before write");
                            notifySendProgress(threadDeviceAddress, -1);
                            return;
                        }
                        mmOutStream.writeByte(type);
                        long fileLength = file.length();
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
                            try (java.io.FileInputStream fis = new java.io.FileInputStream(file)) {
                                byte[] buf = new byte[16384];
                                int read;
                                long offset = 0;
                                long lastProgressReportTime = 0L;
                                int lastReportedProgress = -1;

                                while ((read = fis.read(buf)) != -1) {
                                    if (!isRunning) break;
                                    if (isMediaPacket && isMediaSendingCancelled) {
                                        Log.d(TAG, "Media send cancelled by user");
                                        isMediaSendingCancelled = false;
                                        notifySendProgress(threadDeviceAddress, -1);
                                        throw new IOException("Media send cancelled by user - socket desynced, forcing reconnect.");
                                    }
                                    mmOutStream.write(buf, 0, read);
                                    mmOutStream.flush();
                                    offset += read;

                                    if (isMediaPacket) {
                                        int progress = (int) ((offset * 100L) / fileLength);
                                        long now = SystemClock.elapsedRealtime();
                                        if (progress != lastReportedProgress && (now - lastProgressReportTime > 80L || progress == 100)) {
                                            lastReportedProgress = progress;
                                            lastProgressReportTime = now;
                                            notifySendProgress(threadDeviceAddress, progress);
                                        }
                                    }
                                }
                            }
                            mmOutStream.flush();
                            if (isMediaPacket && !isMediaSendingCancelled) {
                                notifySendProgress(threadDeviceAddress, 100);
                            }
                        } else {
                            mmOutStream.flush();
                        }
                    }
                } catch (IOException e) {
                    Log.e(TAG, "Error streaming packet type " + type, e);
                    if (isRunning) {
                        handleThreadDisconnect("Ошибка отправки данных: " + e.getMessage(), isMediaPacket);
                    }
                }
            });
        }

        public void cancel() {
            isRunning = false;
            isDisconnectNotified.set(true);
            keepAliveHandler.removeCallbacks(keepAliveRunnable);
            writeExecutor.shutdownNow();
            closeSocketQuietly(mmSocket);
            String upperAddr = normalizeKey(threadDeviceAddress);
            if (!upperAddr.isEmpty()) {
                connectionPool.remove(upperAddr, this);
                connectingThreads.remove(upperAddr);
            }
            if (threadDeviceAddress != null && !threadDeviceAddress.isEmpty()) {
                connectionPool.remove(threadDeviceAddress, this);
                connectingThreads.remove(threadDeviceAddress);
            }
            BluetoothSocketHolder.removeConnection(threadDeviceAddress, threadRemoteUsername);
        }
    }
}
