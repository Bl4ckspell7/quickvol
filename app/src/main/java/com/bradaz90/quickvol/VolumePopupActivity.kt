package com.bradaz90.quickvol

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bradaz90.quickvol.ui.VolumePopup
import com.bradaz90.quickvol.ui.theme.QuickVolTheme

/** Transparent activity that shows the slider card near the top of the screen. */
class VolumePopupActivity : ComponentActivity() {

    private var hasBeenResumed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lastCreatedAt = SystemClock.elapsedRealtime()
        DebugLog.d("Popup onCreate (task ${taskId})")
        enableEdgeToEdge()
        setContent {
            QuickVolTheme {
                VolumePopup(onDismiss = ::finish)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        DebugLog.d("Popup onNewIntent (reused instance, finishing=$isFinishing)")
    }

    override fun onResume() {
        super.onResume()
        hasBeenResumed = true
        DebugLog.d("Popup onResume")
    }

    // Behave like a system popup: gone as soon as it leaves the screen.
    // Guarded so it doesn't close itself during launch or on rotation / theme changes.
    override fun onStop() {
        super.onStop()
        DebugLog.d("Popup onStop (resumed=$hasBeenResumed, configChange=$isChangingConfigurations)")
        if (hasBeenResumed && !isChangingConfigurations) {
            finish()
            // Push the new volume to the tile while our process is still alive.
            QuickVolTileService.requestRefresh(this, "popup closed")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        DebugLog.d("Popup onDestroy")
    }

    companion object {
        /** Used by the tile to check whether a launch actually happened. */
        @Volatile
        var lastCreatedAt: Long = 0L
            private set
    }
}
