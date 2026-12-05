package com.bradaz90.quickvol

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import androidx.core.content.edit

object Prefs {
    private const val FILE = "quickvol"
    private const val KEY_PRIMARY_STREAM = "primary_stream"
    private const val KEY_SHOW_RINGER = "show_ringer"
    private const val KEY_DEBUG_LOGGING = "debug_logging"
    private const val KEY_SYSTEM_PANEL = "system_panel"

    private fun Context.prefs(): SharedPreferences =
        getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun primaryStream(context: Context): VolumeStream =
        VolumeStream.from(context.prefs().getInt(KEY_PRIMARY_STREAM, AudioManager.STREAM_MUSIC))

    fun setPrimaryStream(context: Context, stream: VolumeStream) =
        context.prefs().edit { putInt(KEY_PRIMARY_STREAM, stream.stream) }

    /** The volume QuickVol last set for a stream, used to spot outside changes. */
    fun lastSet(context: Context, stream: VolumeStream): Int? =
        context.prefs().getInt("last_set_${stream.stream}", -1).takeIf { it >= 0 }

    fun setLastSet(context: Context, stream: VolumeStream, value: Int) =
        context.prefs().edit { putInt("last_set_${stream.stream}", value) }

    // On by default while QuickVol is in early testing.
    fun debugLogging(context: Context): Boolean =
        context.prefs().getBoolean(KEY_DEBUG_LOGGING, true)

    fun setDebugLogging(context: Context, on: Boolean) =
        context.prefs().edit { putBoolean(KEY_DEBUG_LOGGING, on) }

    fun showRinger(context: Context): Boolean =
        context.prefs().getBoolean(KEY_SHOW_RINGER, true)

    fun setShowRinger(context: Context, show: Boolean) =
        context.prefs().edit { putBoolean(KEY_SHOW_RINGER, show) }

    /** Tile opens Android's volume panel instead of QuickVol's popup. */
    fun systemPanel(context: Context): Boolean =
        context.prefs().getBoolean(KEY_SYSTEM_PANEL, false)

    fun setSystemPanel(context: Context, on: Boolean) =
        context.prefs().edit { putBoolean(KEY_SYSTEM_PANEL, on) }
}
