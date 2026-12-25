package com.eartune.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Receives toggle taps from the home-screen widget without opening the app.
 * If MainActivity is alive, the toggle goes straight to the WebView engine.
 * If the app process is dead, there is no engine to toggle, so we open the
 * app (which then starts Live Assist via the pending-toggle path).
 */
public class EarTuneToggleReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !EarTuneState.ACTION_TOGGLE.equals(intent.getAction())) return;
        if (MainActivity.requestToggleFromBackground()) {
            return; // Engine toggled in place, app stays closed.
        }
        Intent launch = new Intent(context, MainActivity.class);
        launch.setAction(EarTuneState.ACTION_TOGGLE);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        context.startActivity(launch);
    }
}
