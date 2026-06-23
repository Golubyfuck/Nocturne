package com.nocturne

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nocturne.ui.CrashBanner
import com.nocturne.ui.CrashReporter
import com.nocturne.ui.NocturneApp
import com.nocturne.ui.PlayerViewModel
import com.nocturne.ui.theme.NocturneTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(this)
        enableEdgeToEdge()
        setContent {
            val vm: PlayerViewModel = viewModel()
            NocturneTheme {
                Box(Modifier.fillMaxSize()) {
                    NocturneApp(vm)
                    CrashBanner()
                }
            }
        }
    }
}
