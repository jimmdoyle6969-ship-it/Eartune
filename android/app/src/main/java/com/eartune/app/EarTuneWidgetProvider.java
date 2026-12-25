package com.eartune.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/**
 * Home-screen widget: one big tap target to start/stop Live Assist.
 * Shows the engine's real reported state (EarTuneState), never a guess.
 */
public class EarTuneWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        boolean active = EarTuneState.isListening(context);
        for (int appWidgetId : appWidgetIds) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_eartune);
            views.setTextViewText(R.id.widget_status_text, active ? "LISTENING" : "TAP TO START");

            // Broadcast, not activity: tapping toggles Live Assist in place
            // without opening the app. The receiver only launches the app
            // if the engine process is dead.
            Intent intent = new Intent(context, EarTuneToggleReceiver.class);
            intent.setAction(EarTuneState.ACTION_TOGGLE);

            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context, appWidgetId, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent);
            appWidgetManager.updateAppWidget(appWidgetId, views);
        }
    }
}
