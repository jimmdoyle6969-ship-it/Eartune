package com.eartune.app;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import androidx.annotation.RequiresApi;

/**
 * Quick Settings tile: one tap in the pull-down shade starts/stops Live Assist.
 * The tile never guesses state — it shows what the engine last reported
 * through EarTuneState, and tapping only sends the toggle command to
 * MainActivity, which forwards it to the WebView engine.
 */
@RequiresApi(Build.VERSION_CODES.N)
public class EarTuneTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    @Override
    public void onClick() {
        super.onClick();
        // Toggle in place first: if the engine is alive, Live Assist
        // starts/stops without opening the app. The shade stays open so
        // she can see the tile flip.
        if (MainActivity.requestToggleFromBackground()) {
            return;
        }
        // App process is dead — nothing to toggle. Open the app, which
        // starts Live Assist once the page loads.
        Intent intent = new Intent(this, MainActivity.class);
        intent.setAction(EarTuneState.ACTION_TOGGLE);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    this, 0, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            startActivityAndCollapse(pendingIntent);
        } else {
            //noinspection deprecation
            startActivityAndCollapse(intent);
        }
        // State label updates when the engine reports back via EarTuneState.
    }

    private void updateTileState() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean active = EarTuneState.isListening(this);
        tile.setState(active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel(active ? "EarTune: ON" : "EarTune: OFF");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(active ? "Listening" : "Tap to start");
        }
        tile.updateTile();
    }
}
