package com.bradaz90.quickvol

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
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
 */
class QuickVolTileService : TileService() {

    private val handler = Handler(Looper.getMainLooper())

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
        DebugLog.d("Tile stop listening")
    }

    override fun onClick() {
        super.onClick()
        DebugLog.d("Tile onClick (locked=$isLocked, secure=$isSecure)")
        launchPopup(attempt = 1, clickedAt = SystemClock.elapsedRealtime())
    }

    private fun launchPopup(attempt: Int, clickedAt: Long) {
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
            DebugLog.d("Requested popup (attempt $attempt)")
        } catch (e: Exception) {
            DebugLog.e("Popup request failed (attempt $attempt)", e)
        }

        // Android occasionally drops the launch without any error, typically when the
        // tile is tapped just as the app is starting. Check, and retry once.
        handler.postDelayed({
            if (VolumePopupActivity.lastCreatedAt >= clickedAt) return@postDelayed
            if (attempt < MAX_ATTEMPTS) {
                DebugLog.e("Popup didn't open within ${CHECK_DELAY_MS}ms, retrying")
                launchPopup(attempt + 1, clickedAt)
            } else {
                DebugLog.e("Popup didn't open after $attempt attempts")
            }
        }, CHECK_DELAY_MS)
    }

    override fun onDestroy() {
        DebugLog.d("Tile service destroyed")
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

    private companion object {
        const val CHECK_DELAY_MS = 1500L
        const val MAX_ATTEMPTS = 2
    }
}
