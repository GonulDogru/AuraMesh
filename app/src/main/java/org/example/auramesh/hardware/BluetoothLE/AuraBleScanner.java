package org.example.auramesh.hardware.BluetoothLE;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.util.Log;

import org.example.auramesh.data.models.NeighborDevice;
import org.example.auramesh.events.HardwareToRouterEvents.BluetoothDisconnectedGracefulEvent;
import org.example.auramesh.events.HardwareToRouterEvents.BluetoothDisconnectedUngracefulEvent;
import org.example.auramesh.utils.AppConstants;
import org.example.auramesh.utils.HardwareUtil;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

@SuppressLint("MissingPermission")
public class AuraBleScanner {

    private static final String TAG = "AuraScanner";
    private static final ParcelUuid AURA_MESH_UUID = AppConstants.AURA_MESH_UUID;
    private static final long SCAN_SYNC_INTERVAL = 50000L;

    private final BluetoothLeScanner scanner;

    // Normal Thread'de (MainLooper) çalışıyor
    private final Handler syncHandler;
    private final Map<String, NeighborDevice> temporaryBuffer = new ConcurrentHashMap<>();

    // --- ANTEN SUSTURUCU BAYRAKLARI ---
    private boolean isPausedByRouter = false;
    private boolean isScanning = false;

    public AuraBleScanner() {
        this.scanner = BluetoothAdapter.getDefaultAdapter().getBluetoothLeScanner();
        this.syncHandler = new Handler(Looper.getMainLooper());

        if (!EventBus.getDefault().isRegistered(this)) {
            EventBus.getDefault().register(this);
        }
    }

    private final Runnable syncRunnable = new Runnable() {
        @Override
        public void run() {
            if (!temporaryBuffer.isEmpty()) {
                HardwareUtil.SyncNeighborList(new HashMap<>(temporaryBuffer));
                temporaryBuffer.clear();
            }
            syncHandler.postDelayed(this, SCAN_SYNC_INTERVAL);
        }
    };

    public void start() {
        // SUSTURUCU AKTİFSE FİZİKSEL OLARAK BAŞLAMA!
        if (scanner == null || isPausedByRouter || isScanning) return;

        ScanFilter filter = new ScanFilter.Builder()
                .setServiceData(AURA_MESH_UUID, null)
                .build();

        ScanSettings settings = new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_POWER)
                .build();

        scanner.startScan(Collections.singletonList(filter), settings, scanCallback);
        isScanning = true;
        Log.d(TAG, "BLE Dinleyici FİZİKSEL OLARAK başlatıldı.");

        syncHandler.post(syncRunnable);
    }

    public void stop() {
        // FİZİKSEL OLARAK ANTENİ DURDUR!
        if (scanner != null && isScanning) {
            scanner.stopScan(scanCallback);
            isScanning = false;
            Log.d(TAG, "BLE Dinleyici FİZİKSEL OLARAK durduruldu.");
        }
        if (syncHandler != null) {
            syncHandler.removeCallbacksAndMessages(null);
        }
    }

    public void destroy() {
        stop();
        if (EventBus.getDefault().isRegistered(this)) {
            EventBus.getDefault().unregister(this);
        }
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override
        public void onScanResult(int callbackType, ScanResult result) {
            if (result.getScanRecord() == null) {
                return;
            }

            byte[] payload = result.getScanRecord().getServiceData(AURA_MESH_UUID);

            if (payload == null || payload.length < 18) return;

            ByteBuffer buffer = ByteBuffer.wrap(payload);

            byte[] nodeBytes = new byte[6];
            buffer.get(nodeBytes);
            String targetNodeId = byteArrayToHexString(nodeBytes);

            long hashLong = buffer.getLong();
            String targetHash = String.format("%016X", hashLong);

            int targetCount = buffer.getInt();
            int rssi = result.getRssi();
            BluetoothDevice physicalDevice = result.getDevice();

            NeighborDevice device = new NeighborDevice(
                    targetNodeId,
                    rssi,
                    targetCount,
                    targetHash,
                    physicalDevice
            );

            // Anında HardwareUtil'e yollama mantığı
            if (!temporaryBuffer.containsKey(targetNodeId) || !Objects.requireNonNull(temporaryBuffer.get(targetNodeId)).messageHash.equals(targetHash) || Objects.requireNonNull(temporaryBuffer.get(targetNodeId)).messageCount != targetCount || !Objects.requireNonNull(temporaryBuffer.get(targetNodeId)).physicalDevice.getAddress().equals(physicalDevice.getAddress())) {
                if (temporaryBuffer.containsKey(targetNodeId)) {
                    Log.d(TAG, "Güncellenen cihaz: " + targetNodeId + " mac: " + physicalDevice.getAddress() + " Count: " + targetCount + " Hash: " + targetHash);
                } else {
                    Log.d(TAG, "Yeni cihaz: " + targetNodeId + " mac: " + physicalDevice.getAddress() + " Count: " + targetCount + " Hash: " + targetHash);
                }
                temporaryBuffer.put(targetNodeId, device);
                HardwareUtil.SyncNeighborList(new HashMap<>(temporaryBuffer));
            }
        }
    };

    private String byteArrayToHexString(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02X", b));
        }
        return sb.toString();
    }

    // ==========================================
    // ANTEN SUSTURUCU (FİZİKSEL MÜDAHALE)
    // ==========================================
    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onBluetoothConnecting(org.example.auramesh.events.HardwareToRouterEvents.Client.BluetoothConnectingAsClientEvent event) {
        pauseForConnection();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onIncomingConnection(org.example.auramesh.events.HardwareToRouterEvents.Server.IncomingBluetoothConnectionEvent event) {
        pauseForConnection();
    }

    private void pauseForConnection() {
        Log.w(TAG, "Router tünel açıyor! Anteni rahatlatmak için Scanner FİZİKSEL OLARAK DURDURULUYOR.");
        isPausedByRouter = true;
        stop();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onDisconnectedGraceful(BluetoothDisconnectedGracefulEvent event) { resumeAfterConnection(); }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onDisconnectedUngraceful(BluetoothDisconnectedUngracefulEvent event) { resumeAfterConnection(); }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onConnectionFailed(org.example.auramesh.events.HardwareToRouterEvents.BluetoothConnectionFailedEvent event) { resumeAfterConnection(); }

    private void resumeAfterConnection() {
        if (!isPausedByRouter) return;
        Log.w(TAG, "Router işini bitirdi! Scanner FİZİKSEL OLARAK YENİDEN BAŞLATILIYOR.");
        isPausedByRouter = false;
        start();
    }
}