package com.nocturne

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.nocturne.ui.CrashBanner
import com.nocturne.ui.CrashReporter
import com.nocturne.ui.NocturneApp
import com.nocturne.ui.PlayerViewModel
import com.nocturne.ui.theme.NocturneTheme
import com.nocturne.widget.PlayerWidgetProvider

class MainActivity : ComponentActivity() {
    private val vm: PlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(this)
        enableEdgeToEdge()
        PlaybackHolder.set(vm)
        setContent {
            NocturneTheme {
                Box(Modifier.fillMaxSize()) {
                    NocturneApp(vm)
                    CrashBanner()
                }
            }
        }
        handleWidgetIntent(intent)
    }

    override fun onDestroy() {
        PlaybackHolder.clear()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWidgetIntent(intent)
    }

    /** Routes widget action intents (play/pause, next, prev) into the live ViewModel. */
    private fun handleWidgetIntent(intent: Intent?) {
        when (intent?.action) {
            PlayerWidgetProvider.ACTION_PLAY_PAUSE -> vm.togglePlay()
            PlayerWidgetProvider.ACTION_NEXT -> vm.next()
            PlayerWidgetProvider.ACTION_PREV -> vm.prev()
        }
    }
}
