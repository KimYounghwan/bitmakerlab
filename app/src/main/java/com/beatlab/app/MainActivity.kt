package com.beatlab.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import com.beatlab.app.ui.BeatlabNavHost
import com.beatlab.app.ui.theme.BL
import com.beatlab.app.ui.theme.BeatlabTheme

class MainActivity : ComponentActivity() {
    private val container get() = (application as BeatlabApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BeatlabTheme {
                Box(Modifier.fillMaxSize().background(BL.Bg).safeDrawingPadding()) {
                    BeatlabNavHost()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        container.engine.start()
    }

    override fun onStop() {
        // Stop audio in the background (no background playback in this version).
        container.engine.stop()
        super.onStop()
    }
}
