package com.eartune.app;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    // Set when the Quick Settings tile / home-screen widget asked for a toggle
    // before the WebView page finished loading. The page calls
    // EarTuneNative.pageReady() on DOMContentLoaded; if a toggle is waiting,
    // it fires then instead of being lost.
    private volatile boolean pendingToggle = false;
    private volatile boolean pageReady = false;

    // Live instance, so the tile/widget can toggle the engine in place
    // without bringing the app to the foreground.
    private static volatile MainActivity instance = null;

    // Run 42/43: headset disconnect kill-switch receiver + device callback.
    private BroadcastReceiver audioDisconnectReceiver;
    private AudioDeviceCallback audioDeviceCallback;

    /**
     * Toggle Live Assist without opening the app UI.
     * Returns true if a live engine handled it; false if the app process
     * is dead and the caller must launch the activity instead.
     */
    public static boolean requestToggleFromBackground() {
        MainActivity activity = instance;
        if (activity == null || !activity.pageReady) return false;
        activity.fireToggle();
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        instance = this;
        requestAudioAndNotificationPermissions();
        // Expose media-volume control so EarTune's Media Volume slider can
        // set the phone's STREAM_MUSIC level independently of conversation gain.
        // Same bridge also carries engine-state reports for the tile/widget.
        try {
            getBridge().getWebView().addJavascriptInterface(new EarTuneBridge(), "EarTuneNative");
        } catch (Exception ignored) {}
        registerAudioSafetyReceivers();
        registerAudioDeviceCallback();
        handleEarTuneIntent(getIntent());
    }

    @Override
    public void onDestroy() {
        if (audioDisconnectReceiver != null) {
            try { unregisterReceiver(audioDisconnectReceiver); } catch (Exception ignored) {}
            audioDisconnectReceiver = null;
        }
        if (audioDeviceCallback != null) {
            try {
                AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                if (am != null) am.unregisterAudioDeviceCallback(audioDeviceCallback);
            } catch (Exception ignored) {}
            audioDeviceCallback = null;
        }
        if (instance == this) instance = null;
        pageReady = false;
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleEarTuneIntent(intent);
    }

    private void handleEarTuneIntent(Intent intent) {
        if (intent == null || !EarTuneState.ACTION_TOGGLE.equals(intent.getAction())) return;
        if (pageReady) {
            fireToggle();
        } else {
            pendingToggle = true;
            // Safety net: if the page never signals ready (e.g. load hiccup),
            // try anyway after a few seconds rather than swallowing the tap.
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (pendingToggle) {
                    pendingToggle = false;
                    fireToggle();
                }
            }, 4000);
        }
    }

    private void fireToggle() {
        try {
            getBridge().getWebView().post(() ->
                getBridge().getWebView().evaluateJavascript(
                    "if (typeof toggleAudioEngine === 'function') { toggleAudioEngine(); }",
                    null));
        } catch (Exception ignored) {}
    }

    // Run 43: layered headset-disconnect kill-switch. Run 42's single
    // receiver failed on all three test phones. Likely causes, all fixed:
    // (1) RECEIVER_NOT_EXPORTED can block this system broadcast on
    //     Android 13/14+ (not exempt) -> register EXPORTED. Spoofing risk
    //     is only that another app could stop EarTune; acceptable.
    // (2) Race: getDevices() may still list the dying Bluetooth device
    //     at broadcast time, so the external check passed and nothing
    //     fired, with no recheck -> BECOMING_NOISY now fires JS
    //     unconditionally (it means audio rerouted to speaker; stopping
    //     is the safe direction even on a wired->Bluetooth switch), and
    //     delayed rechecks cover the device-callback path.
    // (3) Broadcast may not fire at all for WebView audio -> independent
    //     AudioDeviceCallback layer below + JS watchdog polling bridge.
    private void registerAudioSafetyReceivers() {
        if (audioDisconnectReceiver != null) return;
        audioDisconnectReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) {
                    fireHeadsetDisconnected();
                }
            }
        };
        IntentFilter filter = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        ContextCompat.registerReceiver(this, audioDisconnectReceiver, filter,
                ContextCompat.RECEIVER_EXPORTED);
    }

    // OS hardware event: fires when an audio device is removed, no
    // broadcast/export/permission issues. Only stop if no external
    // output remains, with delayed rechecks for the dying-device race.
    private void registerAudioDeviceCallback() {
        if (audioDeviceCallback != null) return;
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            audioDeviceCallback = new AudioDeviceCallback() {
                @Override
                public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
                    boolean removedExternal = false;
                    for (AudioDeviceInfo d : removedDevices) {
                        if (isExternalType(d.getType())) removedExternal = true;
                    }
                    if (!removedExternal) return;
                    if (!isExternalAudioConnectedInternal()) {
                        fireHeadsetDisconnected();
                    } else {
                        // Dying device may still be listed; recheck.
                        Handler h = new Handler(Looper.getMainLooper());
                        h.postDelayed(() -> {
                            if (!isExternalAudioConnectedInternal()) fireHeadsetDisconnected();
                        }, 600);
                        h.postDelayed(() -> {
                            if (!isExternalAudioConnectedInternal()) fireHeadsetDisconnected();
                        }, 1600);
                    }
                }
            };
            am.registerAudioDeviceCallback(audioDeviceCallback,
                    new Handler(Looper.getMainLooper()));
        } catch (Exception ignored) {}
    }

    private boolean isExternalType(int type) {
        return type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            type == AudioDeviceInfo.TYPE_USB_HEADSET;
    }

    private void fireHeadsetDisconnected() {
        fireJs("if (typeof window.onHeadsetDisconnected === 'function') { window.onHeadsetDisconnected(); }");
    }

    private boolean isExternalAudioConnectedInternal() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return false;
            AudioDeviceInfo[] outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
            for (AudioDeviceInfo device : outputs) {
                int type = device.getType();
                if (isExternalType(type)) {
                    return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private void fireJs(String script) {
        try {
            if (getBridge() == null || getBridge().getWebView() == null) return;
            getBridge().getWebView().post(() -> {
                try {
                    if (getBridge() != null && getBridge().getWebView() != null) {
                        getBridge().getWebView().evaluateJavascript(script, null);
                    }
                } catch (Exception ignored) {}
            });
        } catch (Exception ignored) {}
    }

    public class EarTuneBridge {
        @JavascriptInterface
        public void setMediaVolumePercent(int percent) {
            try {
                AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                int target = Math.round((percent / 100f) * max);
                am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public int getMediaVolumePercent() {
            try {
                AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
                if (max <= 0) return -1;
                return Math.round((cur / (float) max) * 100f);
            } catch (Exception e) {
                return -1;
            }
        }

        /** Run 42: JS auto-resume checks this so it never restarts onto speakers. */
        @JavascriptInterface
        public boolean isExternalAudioConnected() {
            return isExternalAudioConnectedInternal();
        }

        /** Engine reports its real state so tile/widget never lie. */
        @JavascriptInterface
        public void reportEngineState(boolean listening) {
            EarTuneState.setListening(MainActivity.this, listening);
        }

        /** Page finished loading; deliver any toggle that arrived early. */
        @JavascriptInterface
        public void pageReady() {
            pageReady = true;
            if (pendingToggle) {
                pendingToggle = false;
                fireToggle();
            }
        }
    }

    private void requestAudioAndNotificationPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.RECORD_AUDIO}, 201);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 202);
        }
    }
}
