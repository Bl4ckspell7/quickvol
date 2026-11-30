package com.bradaz90.quickvol

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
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
        audio.setStreamVolume(stream.stream, target, 0)
        DebugLog.d("Set ${stream.name} -> $target (now ${volume(stream)})")
        true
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

    /** One-line state dump for logcat. */
    fun describe(stream: VolumeStream): String {
        val r = range(stream)
        return "${stream.name}: vol=${volume(stream)} range=${r.first}..${r.last} " +
            "ringer=${ringerMode().name} muted=${isMutedByRinger(stream)} pct=${percent(stream)}"
    }

    companion object {
        /** Undocumented but long-standing system broadcast sent on any volume change. */
        const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
    }
}
