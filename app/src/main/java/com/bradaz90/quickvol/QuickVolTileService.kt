package com.bradaz90.quickvol

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log

/**
 * The Quick Settings tile. Tapping it opens [VolumePopupActivity];
 * its icon reflects the ringer mode and its subtitle shows the main volume.
 */
class QuickVolTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        Log.d(TAG, "Tile onClick (locked=$isLocked, secure=$isSecure)")

        // Always start a fresh popup in a clean task. Reusing an instance that is
        // still closing was the cause of taps that did nothing.
        val intent = Intent(this, VolumePopupActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pending = PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                startActivityAndCollapse(pending)
            } else {
                @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
                startActivityAndCollapse(intent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open popup", e)
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val controller = VolumeController(this)
        val primary = Prefs.primaryStream(this)
        val ringer = controller.ringerMode()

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
        tile.updateTile()

        Log.d(TAG, "Tile update: ${controller.describe(primary)} -> \"${tile.subtitle}\"")
    }
}
