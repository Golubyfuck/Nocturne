package com.nocturne.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.nocturne.ui.Bg0

private val scheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color(0xFF111111),
    background = Bg0,
    onBackground = Color.White,
    surface = Bg0,
    onSurface = Color.White,
)

@Composable
fun NocturneTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
