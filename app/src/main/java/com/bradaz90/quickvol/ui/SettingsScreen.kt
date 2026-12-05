package com.bradaz90.quickvol.ui

import android.app.StatusBarManager
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.text.format.Formatter
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.bradaz90.quickvol.DebugLog
import com.bradaz90.quickvol.Prefs
import com.bradaz90.quickvol.QuickVolTileService
import com.bradaz90.quickvol.R
import com.bradaz90.quickvol.SystemVolumePanel
import com.bradaz90.quickvol.VolumeController
import com.bradaz90.quickvol.VolumePopupActivity
import com.bradaz90.quickvol.VolumeStream

private val PRIMARY_CHOICES = listOf(VolumeStream.MEDIA, VolumeStream.RING, VolumeStream.ALARM)

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val controller = remember { VolumeController(context) }

    var hasDnd by remember { mutableStateOf(controller.hasDndAccess) }
    var primary by remember { mutableStateOf(Prefs.primaryStream(context)) }
    var showRinger by remember { mutableStateOf(Prefs.showRinger(context)) }
    var panelAvailable by remember { mutableStateOf(SystemVolumePanel.isAvailable(context)) }
    var systemPanel by remember { mutableStateOf(Prefs.systemPanel(context)) }
    var tileMessage by remember { mutableStateOf<String?>(null) }
    var logging by remember { mutableStateOf(DebugLog.enabled) }
    var logSize by remember { mutableLongStateOf(DebugLog.sizeBytes()) }

    // Re-check DND access, panel availability and log size when returning to the screen.
    LifecycleResumeEffect(Unit) {
        hasDnd = controller.hasDndAccess
        panelAvailable = SystemVolumePanel.isAvailable(context)
        logSize = DebugLog.sizeBytes()
        onPauseOrDispose { }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
            Text(
                stringResource(R.string.settings_tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionCard(stringResource(R.string.settings_add_tile_title)) {
                Text(stringResource(R.string.settings_add_tile_body), style = MaterialTheme.typography.bodyMedium)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Button(onClick = {
                        requestAddTile(context) { result ->
                            DebugLog.i("Add tile request result: $result")
                            tileMessage = context.getString(
                                when (result) {
                                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> R.string.settings_tile_added
                                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> R.string.settings_tile_already_added
                                    else -> R.string.settings_tile_not_added
                                },
                            )
                        }
                    }) {
                        Text(stringResource(R.string.settings_add_tile_button))
                    }
                }
                tileMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }

            SectionCard(stringResource(R.string.settings_dnd_title)) {
                Text(stringResource(R.string.settings_dnd_body), style = MaterialTheme.typography.bodyMedium)
                if (hasDnd) {
                    Text(
                        "✓ " + stringResource(R.string.settings_dnd_granted),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                } else {
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    }) {
                        Text(stringResource(R.string.settings_dnd_button))
                    }
                }
            }

            SectionCard(stringResource(R.string.settings_options_title)) {
                Text(stringResource(R.string.settings_primary_stream), style = MaterialTheme.typography.titleSmall)
                PRIMARY_CHOICES.forEach { stream ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = primary == stream,
                                onClick = {
                                    primary = stream
                                    Prefs.setPrimaryStream(context, stream)
                                },
                                role = Role.RadioButton,
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = primary == stream, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(stream.label))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = showRinger,
                            onValueChange = {
                                showRinger = it
                                Prefs.setShowRinger(context, it)
                            },
                            role = Role.Switch,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.settings_show_ringer), modifier = Modifier.weight(1f))
                    Switch(checked = showRinger, onCheckedChange = null)
                }
                // Also shown when on but unavailable (OTA, restored backup), so it can be turned off.
                if (panelAvailable || systemPanel) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = systemPanel,
                                onValueChange = {
                                    systemPanel = it
                                    Prefs.setSystemPanel(context, it)
                                    QuickVolTileService.requestRefresh(context, "system panel setting")
                                },
                                role = Role.Switch,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.settings_system_panel), modifier = Modifier.weight(1f))
                        Switch(checked = systemPanel, onCheckedChange = null)
                    }
                    Text(stringResource(R.string.settings_system_panel_body), style = MaterialTheme.typography.bodySmall)
                    if (!panelAvailable) {
                        Text(
                            stringResource(R.string.settings_system_panel_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Button(
                onClick = { context.startActivity(Intent(context, VolumePopupActivity::class.java)) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_try_it))
            }

            SectionCard(stringResource(R.string.debug_title)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = logging,
                            onValueChange = {
                                logging = it
                                DebugLog.setEnabled(context, it)
                                logSize = DebugLog.sizeBytes()
                            },
                            role = Role.Switch,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.debug_logging), modifier = Modifier.weight(1f))
                    Switch(checked = logging, onCheckedChange = null)
                }
                Text(stringResource(R.string.debug_body), style = MaterialTheme.typography.bodySmall)
                Text(
                    stringResource(R.string.debug_size, Formatter.formatShortFileSize(context, logSize)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { shareLogs(context) }) {
                        Text(stringResource(R.string.debug_share))
                    }
                    OutlinedButton(onClick = {
                        DebugLog.clear()
                        logSize = DebugLog.sizeBytes()
                    }) {
                        Text(stringResource(R.string.debug_clear))
                    }
                }
            }
        }
    }
}

private fun shareLogs(context: Context) {
    try {
        DebugLog.i("Exporting log")
        val export = DebugLog.export(context)
        val uri = export.uri
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            // Some apps (Drive, Files, email) name the saved file after the subject/title.
            putExtra(Intent.EXTRA_SUBJECT, export.name)
            putExtra(Intent.EXTRA_TITLE, export.name)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.debug_share_title)))
    } catch (e: Exception) {
        DebugLog.e("Log export failed", e)
        Toast.makeText(context, R.string.debug_export_failed, Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/** Android 13+ can prompt the user to add the tile directly, no shade editing needed. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun requestAddTile(context: Context, onResult: (Int) -> Unit) {
    val statusBar = context.getSystemService(StatusBarManager::class.java)
    statusBar.requestAddTileService(
        ComponentName(context, QuickVolTileService::class.java),
        context.getString(R.string.tile_label),
        Icon.createWithResource(context, R.drawable.ic_tile_volume),
        context.mainExecutor,
    ) { result -> onResult(result) }
}
