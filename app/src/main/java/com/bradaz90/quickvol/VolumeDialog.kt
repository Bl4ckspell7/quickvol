package com.bradaz90.quickvol

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import com.bradaz90.quickvol.ui.VolumePanelCard
import com.bradaz90.quickvol.ui.theme.QuickVolTheme

/**
 * The volume card as a Dialog, shown from the tile via TileService.showDialog().
 * Unlike launching an activity, this can't be silently blocked by Android,
 * and it appears straight over the Quick Settings shade.
 */
object VolumeDialog {

    fun create(context: Context): ComponentDialog {
        val themed = ContextThemeWrapper(context, R.style.Theme_QuickVol_Dialog)
        val dialog = ComponentDialog(themed, R.style.Theme_QuickVol_Dialog)

        val content = ComposeView(dialog.context).apply {
            setContent {
                QuickVolTheme {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        VolumePanelCard(onDismiss = { dialog.dismiss() })
                    }
                }
            }
        }

        // ComponentDialog wires up the lifecycle/saved-state owners Compose needs.
        dialog.setContentView(content)
        dialog.setCanceledOnTouchOutside(true)
        dialog.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.TOP)
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.32f)
        }
        return dialog
    }
}
