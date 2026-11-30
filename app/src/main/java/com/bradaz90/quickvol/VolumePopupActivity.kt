package com.bradaz90.quickvol

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bradaz90.quickvol.ui.VolumePopup
import com.bradaz90.quickvol.ui.theme.QuickVolTheme

/** Transparent activity that shows the slider card near the top of the screen. */
class VolumePopupActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QuickVolTheme {
                VolumePopup(onDismiss = ::finish)
            }
        }
    }

    // Behave like a system popup: gone as soon as it leaves the screen.
    override fun onStop() {
        super.onStop()
        finish()
    }
}
