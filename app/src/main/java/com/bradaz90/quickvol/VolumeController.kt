package com.bradaz90.quickvol

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import kotlin.math.roundToInt

/** The audio streams QuickVol can control. */
enum class VolumeStream(
    val stream: Int,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    MEDIA(AudioManager.STREAM_MUSIC, R.string.stream_media, R.drawable.ic_music),
    RING(AudioManager.STREAM_RING, R.string.stream_ring, R.drawable.ic_ring),
    NOTIFICATION(AudioManager.STREAM_NOTIFICATION, R.string.stream_notification, R.drawable.ic_notification),
    ALARM(AudioManager.STREAM_ALARM, R.string.stream_alarm, R.drawable.ic_alarm),
    CALL(AudioManager.STREAM_VOICE_CALL, R.string.stream_call, R.drawable.ic_call);

    companion object {
        fun from(stream: Int): VolumeStream = entries.firstOrNull { it.stream == stream } ?: MEDIA
    }
}

/** Ring / Vibrate / Silent. */
enum class RingerMode(
    val value: Int,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    NORMAL(AudioManager.RINGER_MODE_NORMAL, R.string.ringer_ring, R.drawable.ic_ring),
    VIBRATE(AudioManager.RINGER_MODE_VIBRATE, R.string.ringer_vibrate, R.drawable.ic_vibrate),
    SILENT(AudioManager.RINGER_MODE_SILENT, R.string.ringer_silent, R.drawable.ic_silent);

    companion object {
        fun from(value: Int): RingerMode = entries.firstOrNull { it.value == value } ?: NORMAL
    }
}

/** Thin wrapper over AudioManager. Never throws: failures return false. */
class VolumeController(context: Context) {

    private val appContext = context.applicationContext
    private val audio = context.applicationContext.getSystemService(AudioManager::class.java)
    private val notifications = context.applicationContext.getSystemService(NotificationManager::class.java)

    fun range(stream: VolumeStream): IntRange {
        val max = audio.getStreamMaxVolume(stream.stream)
        var min = audio.getStreamMinVolume(stream.stream)
        // Dragging Ring/Notifications to 0 would silently flip the ringer mode
        // (and throws without DND access). Leave that to the ringer buttons.
        if (stream == VolumeStream.RING || stream == VolumeStream.NOTIFICATION) {
            min = maxOf(min, 1)
        }
        return min..max
    }

    fun volume(stream: VolumeStream): Int = audio.getStreamVolume(stream.stream)

    fun setVolume(stream: VolumeStream, index: Int): Boolean = try {
        val target = index.coerceIn(range(stream))
        // Record the target first so the resulting volume broadcast isn't flagged as an outside change.
        Prefs.setLastSet(appContext, stream, target)
        lastSetAt = SystemClock.elapsedRealtime()
        audio.setStreamVolume(stream.stream, target, 0)
        val now = volume(stream)
        if (now != target) {
            // Android 17 silently ignores volume changes from apps without a visible activity.
            Prefs.setLastSet(appContext, stream, now)
            DebugLog.e("Set ${stream.name} -> $target IGNORED by Android (still $now)")
            false
        } else {
            DebugLog.d("Set ${stream.name} -> $target")
            true
        }
    } catch (e: SecurityException) {
        DebugLog.e("Set ${stream.name} -> $index refused", e)
        false
    }

    fun percent(stream: VolumeStream, index: Int = volume(stream)): Int {
        val r = range(stream)
        val span = r.last - r.first
        if (span <= 0) return 0
        return ((index - r.first) * 100f / span).roundToInt().coerceIn(0, 100)
    }

    fun ringerMode(): RingerMode = RingerMode.from(audio.ringerMode)

    val hasDndAccess: Boolean
        get() = notifications.isNotificationPolicyAccessGranted

    /** Returns false if Android refused, usually because DND access is missing. */
    fun setRingerMode(mode: RingerMode): Boolean = try {
        audio.ringerMode = mode.value
        DebugLog.d("Ringer -> ${mode.name} (now ${ringerMode().name})")
        true
    } catch (e: SecurityException) {
        DebugLog.e("Ringer -> ${mode.name} refused (DND access=$hasDndAccess)", e)
        false
    }

    /**
     * Android reports Ring/Notification volume as 0 while on Vibrate or Silent,
     * even though the user's level is remembered. Treat those as "muted", not 0%.
     */
    fun isMutedByRinger(stream: VolumeStream): Boolean =
        (stream == VolumeStream.RING || stream == VolumeStream.NOTIFICATION) &&
            ringerMode() != RingerMode.NORMAL

    /**
     * Logs when a stream's volume no longer matches what QuickVol last set,
     * i.e. something else (hardware buttons, another app, an output switch) changed it.
     */
    fun checkExternalChange(stream: VolumeStream, where: String) {
        val last = Prefs.lastSet(appContext, stream) ?: return
        val now = volume(stream)
        if (last != now) {
            DebugLog.i("${stream.name} changed outside QuickVol ($where): last set $last, now $now | ${audioContext()}")
            Prefs.setLastSet(appContext, stream, now)
        }
    }

    /** Where media is playing and what outputs are connected — volume is tracked per output. */
    fun audioContext(): String {
        val outputs = try {
            audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .filter { it.type != AudioDeviceInfo.TYPE_TELEPHONY && it.type != AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                .joinToString { "${deviceType(it.type)}:${it.productName}" }
        } catch (e: Exception) {
            "error(${e.javaClass.simpleName})"
        }
        val route = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                val media = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
                audio.getAudioDevicesForAttributes(media).joinToString { deviceType(it.type) }
            } catch (e: Exception) {
                "error(${e.javaClass.simpleName})"
            }
        } else {
            "n/a"
        }
        return "musicActive=${audio.isMusicActive} mediaRoute=[$route] outputs=[$outputs]"
    }

    private fun deviceType(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "speaker"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "wired-headphones"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "wired-headset"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "bt-a2dp"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "bt-sco"
        AudioDeviceInfo.TYPE_BLE_HEADSET -> "ble-headset"
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> "ble-speaker"
        AudioDeviceInfo.TYPE_BLE_BROADCAST -> "ble-broadcast"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "usb-headset"
        AudioDeviceInfo.TYPE_USB_DEVICE -> "usb-device"
        AudioDeviceInfo.TYPE_HDMI -> "hdmi"
        AudioDeviceInfo.TYPE_HEARING_AID -> "hearing-aid"
        AudioDeviceInfo.TYPE_REMOTE_SUBMIX -> "remote-submix"
        else -> "type$type"
    }

    /** One-line state dump for logcat. */
    fun describe(stream: VolumeStream): String {
        val r = range(stream)
        return "${stream.name}: vol=${volume(stream)} range=${r.first}..${r.last} " +
            "ringer=${ringerMode().name} muted=${isMutedByRinger(stream)} pct=${percent(stream)}"
    }

    companion object {
        /** Undocumented but long-standing system broadcast sent on any volume change. */
        const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"

        /** When QuickVol last changed a volume; broadcasts shortly after are our own. */
        @Volatile
        var lastSetAt: Long = 0L
            private set
    }
}
