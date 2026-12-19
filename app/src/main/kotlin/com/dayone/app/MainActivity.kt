package com.dayone.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dayone.app.ui.DayOneApp

/**
 * Single-activity Compose host enabling edge-to-edge rendering and mounting [DayOneApp].
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as DayOneApplication).container
        setContent {
            DayOneApp(container = appContainer)
        }
    }
}
