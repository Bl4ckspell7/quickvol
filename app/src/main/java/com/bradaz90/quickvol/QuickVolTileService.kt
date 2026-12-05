package com.bradaz90.quickvol

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.SystemClock
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * The Quick Settings tile. Tapping it opens [VolumePopupActivity];
 * its icon reflects the ringer mode and its subtitle shows the main volume.
 *
 * The popup must be an activity: from Android 17, volume changes from apps
 * without a visible activity are silently ignored (a dialog over the shade
 * doesn't count).
 *
 * On Android 15+ the tile hands SystemUI the popup's PendingIntent up front
 * (Tile.setActivityLaunchForClick), so SystemUI opens it directly on tap.
 * Launching from onClick() instead races SystemUI: if the tile was asleep when
 * tapped, SystemUI wakes it, delivers the click and puts it back to sleep within
 * a few ms, and the launch request arrives too late and is dropped.
 *
 * With [Prefs.systemPanel] on, the tile is static and onClick() opens Android's own
 * volume panel instead ([SystemVolumePanel]). That is a broadcast, not a launch
 * through the tile, so the race above doesn't apply.
 */
class QuickVolTileService : TileService() {

    private var listeningSince = 0L

    override fun onTileAdded() {
        super.onTileAdded()
        DebugLog.i("Tile added")
    }

    override fun onStartListening() {
        super.onStartListening()
        listeningSince = SystemClock.elapsedRealtime()
        val sinceRequest = listeningSince - lastRefreshRequestAt
        DebugLog.d("Tile start listening" + if (sinceRequest < 3000) " (${sinceRequest}ms after refresh request)" else "")
        updateTile()
    }

    override fun onStopListening() {
        super.onStopListening()
        DebugLog.d("Tile stop listening")
    }

    // Only called when SystemUI didn't launch the popup itself
    // (system panel mode, Android 14 and older, or before the first tile update).
    override fun onClick() {
        super.onClick()
        val awakeMs = SystemClock.elapsedRealtime() - listeningSince
        DebugLog.d("Tile onClick (awake ${awakeMs}ms, locked=$isLocked)")
        if (Prefs.systemPanel(this) && SystemVolumePanel.open(this)) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(popupPendingIntent(this))
            } else {
                @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
                startActivityAndCollapse(popupIntent(this))
            }
            DebugLog.d("Requested popup from onClick")
        } catch (e: Exception) {
            DebugLog.e("Popup request failed", e)
        }
    }

    override fun onDestroy() {
        DebugLog.d("Tile service destroyed")
        super.onDestroy()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        if (Prefs.systemPanel(this) && SystemVolumePanel.isAvailable(this)) {
            showPanelTile(tile)
            return
        }
        val controller = VolumeController(this)
        val primary = Prefs.primaryStream(this)
        val ringer = controller.ringerMode()

        controller.checkExternalChange(primary, "tile")

        val iconRes = when (ringer) {
            RingerMode.NORMAL -> R.drawable.ic_tile_volume
            RingerMode.VIBRATE -> R.drawable.ic_vibrate
            RingerMode.SILENT -> R.drawable.ic_silent
        }

        val level = if (controller.isMutedByRinger(primary)) {
            getString(ringer.label)
        } else {
            "${controller.percent(primary)}%"
        }

        tile.state = Tile.STATE_ACTIVE
        tile.icon = Icon.createWithResource(this, iconRes)
        tile.label = getString(R.string.tile_label)
        tile.subtitle = "${getString(primary.label)} $level"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            tile.setActivityLaunchForClick(popupPendingIntent(this))
        }
        tile.updateTile()

        DebugLog.d("Tile update: ${controller.describe(primary)} -> \"${tile.subtitle}\" | ${controller.audioContext()}")
    }

    // Static, and without a launch intent so SystemUI calls onClick() instead of opening the popup.
    private fun showPanelTile(tile: Tile) {
        tile.state = Tile.STATE_INACTIVE
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_volume)
        tile.label = getString(R.string.tile_label)
        tile.subtitle = getString(R.string.tile_subtitle_panel)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            tile.setActivityLaunchForClick(null)
        }
        tile.updateTile()
        DebugLog.d("Tile update: system panel mode")
    }

    companion object {
        @Volatile
        private var lastRefreshRequestAt = 0L

        /**
         * Asks SystemUI to wake the tile so it can show the new volume.
         * Documented for "active" tiles; this checks whether Android 17 honours it for ours.
         */
        fun requestRefresh(context: Context, reason: String) {
            try {
                lastRefreshRequestAt = SystemClock.elapsedRealtime()
                requestListeningState(context, ComponentName(context, QuickVolTileService::class.java))
                DebugLog.d("Requested tile refresh ($reason)")
            } catch (e: Exception) {
                DebugLog.e("Tile refresh request failed ($reason)", e)
            }
        }

        fun popupIntent(context: Context): Intent =
            Intent(context, VolumePopupActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

        fun popupPendingIntent(context: Context): PendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                popupIntent(context),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}
