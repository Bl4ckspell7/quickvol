package com.bradaz90.quickvol.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.bradaz90.quickvol.RingerMode
import com.bradaz90.quickvol.DebugLog
import com.bradaz90.quickvol.Prefs
import com.bradaz90.quickvol.VolumeController
import com.bradaz90.quickvol.VolumeStream
import kotlin.math.roundToInt

/**
 * A counter that bumps whenever the system reports a volume or ringer change
 * (e.g. hardware buttons pressed while the popup is open). Use it as a key to re-read state.
 */
@Composable
fun rememberAudioChangeTick(): Int {
    val context = LocalContext.current
    val tick = remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                tick.intValue++
                if (c != null && intent?.action == VolumeController.ACTION_VOLUME_CHANGED) {
                    logOutsideChange(c, intent)
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(VolumeController.ACTION_VOLUME_CHANGED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        }
        // These come from the system. Receiving one only triggers a re-read, so exporting is harmless.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return tick.intValue
}

/** Logs volume broadcasts that don't match what QuickVol itself just set. */
private fun logOutsideChange(context: Context, intent: Intent) {
    val type = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
    val value = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", -1)
    val previous = intent.getIntExtra("android.media.EXTRA_PREV_VOLUME_STREAM_VALUE", -1)
    val stream = VolumeStream.entries.firstOrNull { it.stream == type } ?: return
    // During a fast drag, broadcasts for earlier steps arrive after newer sets; those are ours.
    val sinceOurSet = SystemClock.elapsedRealtime() - VolumeController.lastSetAt
    if (sinceOurSet > 1000 && value != Prefs.lastSet(context, stream)) {
        DebugLog.i("Volume broadcast: ${stream.name} $previous -> $value (not from QuickVol)")
    }
}

/** Icon + continuous slider + percentage, like the system brightness slider. */
@Composable
fun StreamSlider(
    controller: VolumeController,
    stream: VolumeStream,
    refreshTick: Int,
    modifier: Modifier = Modifier,
) {
    val range = remember(stream) { controller.range(stream) }
    val enabled = range.last > range.first
    val min = range.first.toFloat()
    val max = if (enabled) range.last.toFloat() else min + 1f

    var value by remember(stream) { mutableFloatStateOf(controller.volume(stream).toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var lastSet by remember { mutableIntStateOf(-1) }
    var mutedBy by remember(stream) { mutableStateOf<RingerMode?>(null) }

    // Pick up external changes (hardware buttons, other apps) unless the user is mid-drag.
    LaunchedEffect(refreshTick, stream) {
        mutedBy = if (controller.isMutedByRinger(stream)) controller.ringerMode() else null
        if (!dragging) {
            value = controller.volume(stream).toFloat()
            DebugLog.d("Slider refresh: ${controller.describe(stream)}")
        }
    }

    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(stream.icon),
            contentDescription = stringResource(stream.label),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(12.dp))
        Slider(
            value = value.coerceIn(min, max),
            onValueChange = { v ->
                dragging = true
                value = v
                val index = v.roundToInt()
                if (index != lastSet) {
                    lastSet = index
                    controller.setVolume(stream, index)
                }
            },
            onValueChangeFinished = {
                dragging = false
                value = value.roundToInt().toFloat()
            },
            valueRange = min..max,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        val muted = mutedBy
        if (muted != null && !dragging) {
            // Ring/Notifications read as 0 on Vibrate/Silent; show the mode instead of "0%".
            Box(Modifier.width(44.dp), contentAlignment = Alignment.CenterEnd) {
                Icon(
                    painter = painterResource(muted.icon),
                    contentDescription = stringResource(muted.label),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            Text(
                text = "${controller.percent(stream, value.roundToInt())}%",
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.End,
                modifier = Modifier.width(44.dp),
            )
        }
    }
}

/** Ring / Vibrate / Silent segmented buttons. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RingerButtons(
    selected: RingerMode,
    onSelect: (RingerMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val modes = RingerMode.entries
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        modes.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                icon = {
                    Icon(
                        painter = painterResource(mode.icon),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            ) {
                Text(stringResource(mode.label), maxLines = 1)
            }
        }
    }
}
