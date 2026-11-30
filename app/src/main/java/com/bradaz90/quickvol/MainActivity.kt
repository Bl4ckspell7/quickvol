package com.bradaz90.quickvol

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bradaz90.quickvol.ui.SettingsScreen
import com.bradaz90.quickvol.ui.theme.QuickVolTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QuickVolTheme {
                SettingsScreen()
            }
        }
    }
}
