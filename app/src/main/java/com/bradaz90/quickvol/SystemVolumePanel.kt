package com.bradaz90.quickvol

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

/**
 * Opens Android's own volume panel through SystemUI.
 *
 * The receiver is internal to AOSP SystemUI, not a public API: many phones lack it and an
 * update could change it, so callers check [isAvailable] and fall back to QuickVol's popup.
 */
object SystemVolumePanel {
    private val RECEIVER = ComponentName(
        "com.android.systemui",
        "com.android.systemui.volume.VolumePanelDialogReceiver",
    )

    /** False if the receiver is missing, not exported, or needs a permission QuickVol lacks. */
    fun isAvailable(context: Context): Boolean = try {
        val info = receiverInfo(context.packageManager)
        info.exported && (
            info.permission == null ||
                context.checkSelfPermission(info.permission) == PackageManager.PERMISSION_GRANTED
            )
    } catch (_: PackageManager.NameNotFoundException) {
        false
    } catch (e: RuntimeException) {
        DebugLog.e("System volume panel check failed", e)
        false
    }

    /**
     * Returns false if the panel isn't available or the broadcast was refused.
     * True only means the broadcast was sent; SystemUI doesn't confirm it opened the panel.
     */
    fun open(context: Context): Boolean {
        if (!isAvailable(context)) {
            DebugLog.d("System volume panel not available")
            return false
        }
        return try {
            // Foreground queue: it answers a tap, so it must not wait behind background broadcasts.
            context.sendBroadcast(
                Intent(Settings.Panel.ACTION_VOLUME)
                    .setComponent(RECEIVER)
                    .addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
            )
            DebugLog.d("Sent system volume panel broadcast")
            true
        } catch (e: RuntimeException) {
            DebugLog.e("System volume panel broadcast refused", e)
            false
        }
    }

    private fun receiverInfo(pm: PackageManager): ActivityInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getReceiverInfo(RECEIVER, PackageManager.ComponentInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getReceiverInfo(RECEIVER, 0)
        }
}
