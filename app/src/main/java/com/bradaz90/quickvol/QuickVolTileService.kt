package com.bradaz90.quickvol

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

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
        val intent = Intent(this, VolumePopupActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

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
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val controller = VolumeController(this)
        val primary = Prefs.primaryStream(this)

        val iconRes = when (controller.ringerMode()) {
            RingerMode.NORMAL -> R.drawable.ic_tile_volume
            RingerMode.VIBRATE -> R.drawable.ic_vibrate
            RingerMode.SILENT -> R.drawable.ic_silent
        }

        tile.state = Tile.STATE_ACTIVE
        tile.icon = Icon.createWithResource(this, iconRes)
        tile.label = getString(R.string.tile_label)
        tile.subtitle = "${getString(primary.label)} ${controller.percent(primary)}%"
        tile.updateTile()
    }
}
