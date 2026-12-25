package com.eartune.app;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.service.quicksettings.TileService;

/**
 * Single source of truth for whether Live Assist is actually running.
 * The WebView engine reports its real state through EarTuneNative.reportEngineState();
 * the Quick Settings tile and home-screen widget only ever read it.
 */
public final class EarTuneState {
    public static final String PREFS = "eartune_prefs";
    public static final String KEY_LISTENING = "is_listening";
    public static final String ACTION_TOGGLE = "com.eartune.TOGGLE_ASSIST";

    private EarTuneState() {}

    public static boolean isListening(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_LISTENING, false);
    }

    /** Called from the WebView whenever the engine starts, stops, or pauses for a call. */
    public static void setListening(Context context, boolean listening) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(KEY_LISTENING, false) == listening) {
            // Still refresh surfaces on first report after install/update.
            refreshSurfaces(context);
            return;
        }
        prefs.edit().putBoolean(KEY_LISTENING, listening).apply();
        refreshSurfaces(context);
    }

    public static void refreshSurfaces(Context context) {
        // Home-screen widget(s)
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            ComponentName widget = new ComponentName(context, EarTuneWidgetProvider.class);
            int[] ids = manager.getAppWidgetIds(widget);
            if (ids != null && ids.length > 0) {
                Intent update = new Intent(context, EarTuneWidgetProvider.class);
                update.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
                update.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
                context.sendBroadcast(update);
            }
        } catch (Exception ignored) {}

        // Quick Settings tile (API 24+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                TileService.requestListeningState(
                        context, new ComponentName(context, EarTuneTileService.class));
            } catch (Exception ignored) {}
        }
    }
}
