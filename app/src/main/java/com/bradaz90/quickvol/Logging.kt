package com.bradaz90.quickvol

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Logcat tag. Capture with: adb logcat -s QuickVol */
const val TAG = "QuickVol"

/**
 * Logs to logcat and, when enabled, to a small rotating file on the phone
 * that can be exported from Settings. Nothing leaves the device unless shared.
 */
object DebugLog {
    private const val MAX_BYTES = 512 * 1024L
    private const val FILE_PROVIDER_SUFFIX = ".logs"

    private val lock = Any()
    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.UK)

    private var dir: File? = null

    @Volatile
    var enabled: Boolean = true
        private set

    fun init(context: Context) {
        dir = File(context.filesDir, "logs").apply { mkdirs() }
        enabled = Prefs.debugLogging(context)
    }

    fun setEnabled(context: Context, on: Boolean) {
        Prefs.setDebugLogging(context, on)
        if (on) {
            enabled = true
            i("Debug logging enabled")
        } else {
            i("Debug logging disabled")
            enabled = false
        }
    }

    fun d(message: String) = write('D', message, null)
    fun i(message: String) = write('I', message, null)
    fun e(message: String, error: Throwable? = null) = write('E', message, error)

    private fun write(level: Char, message: String, error: Throwable?) {
        when (level) {
            'E' -> Log.e(TAG, message, error)
            'I' -> Log.i(TAG, message)
            else -> Log.d(TAG, message)
        }
        val logDir = dir ?: return
        if (!enabled) return

        synchronized(lock) {
            try {
                val line = buildString {
                    append(timeFormat.format(Date())).append(' ')
                    append(level).append(' ')
                    append('[').append(Thread.currentThread().name).append("] ")
                    append(message).append('\n')
                    if (error != null) append(Log.getStackTraceString(error)).append('\n')
                }
                val current = File(logDir, "quickvol.log")
                if (current.length() > MAX_BYTES) {
                    val previous = File(logDir, "quickvol.1.log")
                    previous.delete()
                    current.renameTo(previous)
                }
                File(logDir, "quickvol.log").appendText(line)
            } catch (e: IOException) {
                Log.w(TAG, "Couldn't write debug log", e)
            }
        }
    }

    private fun files(): List<File> {
        val logDir = dir ?: return emptyList()
        return listOf(File(logDir, "quickvol.1.log"), File(logDir, "quickvol.log")).filter { it.exists() }
    }

    fun sizeBytes(): Long = synchronized(lock) { files().sumOf { it.length() } }

    fun clear() = synchronized(lock) { files().forEach { it.delete() } }

    /** A shareable copy of the log: its content URI and base name (no extension). */
    data class Export(val uri: Uri, val name: String)

    /**
     * Writes a shareable copy (device info + current audio state + log).
     * Named quickvol_debug_log_<version>_<yyyyMMdd_HHmmss>.txt so exports sort by version, then time.
     */
    fun export(context: Context): Export {
        val exportDir = File(context.cacheDir, "exports").apply {
            mkdirs()
            listFiles()?.forEach { it.delete() }
        }
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.UK).format(Date())
        val name = "quickvol_debug_log_${version}_$stamp"
        val out = File(exportDir, "$name.txt")

        val header = buildHeader(context)
        synchronized(lock) {
            out.bufferedWriter().use { writer ->
                writer.write(header)
                val logs = files()
                if (logs.isEmpty()) writer.write("(log is empty)\n")
                logs.forEach { writer.write(it.readText()) }
            }
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + FILE_PROVIDER_SUFFIX, out)
        return Export(uri, name)
    }

    private fun buildHeader(context: Context): String {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val controller = VolumeController(context)
        return buildString {
            appendLine("QuickVol ${info.versionName} (${info.longVersionCode})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), build ${Build.DISPLAY}")
            appendLine("Exported: ${timeFormat.format(Date())}")
            appendLine("DND access: ${controller.hasDndAccess}")
            appendLine("Main slider: ${Prefs.primaryStream(context).name}")
            appendLine("Audio: ${controller.audioContext()}")
            appendLine()
            appendLine("Audio state at export:")
            VolumeStream.entries.forEach { appendLine("  " + controller.describe(it)) }
            appendLine()
            appendLine("---- log ----")
        }
    }
}
