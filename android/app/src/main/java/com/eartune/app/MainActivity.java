package com.eartune.app;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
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
        handleEarTuneIntent(getIntent());
    }

    @Override
    protected void onDestroy() {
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
