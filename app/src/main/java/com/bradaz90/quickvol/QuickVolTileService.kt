package com.bradaz90.quickvol

import android.app.Dialog
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * The Quick Settings tile. Tapping it shows the volume card as a dialog over the shade;
 * its icon reflects the ringer mode and its subtitle shows the main volume.
 */
class QuickVolTileService : TileService() {

    private var dialog: Dialog? = null

    override fun onTileAdded() {
        super.onTileAdded()
        DebugLog.i("Tile added")
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onStopListening() {
        super.onStopListening()
        DebugLog.d("Tile stop listening (dialog showing=${dialog?.isShowing == true})")
    }

    override fun onClick() {
        super.onClick()
        DebugLog.d("Tile onClick (locked=$isLocked, secure=$isSecure)")

        if (dialog?.isShowing == true) {
            DebugLog.d("Dialog already showing")
            return
        }

        // Preferred: a dialog owned by the tile. No activity launch, so Android
        // can't silently block it (the cause of taps that did nothing in 0.2.0).
        try {
            val newDialog = VolumeDialog.create(this)
            newDialog.setOnShowListener { DebugLog.d("Dialog shown") }
            newDialog.setOnDismissListener {
                DebugLog.d("Dialog dismissed")
                dialog = null
                updateTile()
            }
            showDialog(newDialog)
            dialog = newDialog
            return
        } catch (e: Exception) {
            DebugLog.e("showDialog failed, falling back to popup activity", e)
        }

        launchPopupActivity()
    }

    private fun launchPopupActivity() {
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
            DebugLog.d("Requested popup activity")
        } catch (e: Exception) {
            DebugLog.e("Failed to open popup activity", e)
        }
    }

    override fun onDestroy() {
        DebugLog.d("Tile service destroyed")
        dialog?.dismiss()
        dialog = null
        super.onDestroy()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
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
        tile.updateTile()

        DebugLog.d("Tile update: ${controller.describe(primary)} -> \"${tile.subtitle}\" | ${controller.audioContext()}")
    }
}
