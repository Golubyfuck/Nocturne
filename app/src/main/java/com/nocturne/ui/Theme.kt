package com.nocturne.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/**
 * Mode picks the overall palette (background gradient + aurora hues + art placeholder gradient).
 * Mono keeps the original monochrome black/white look; the others tint the chrome in a single
 * directional way without straying so far that white text becomes unreadable.
 */
enum class ThemeMode(val storageKey: String) {
    Mono("mono"),
    AuroraTheme("aurora"),
    Sunset("sunset"),
    Midnight("midnight");

    companion object {
        fun fromKey(k: String): ThemeMode = values().firstOrNull { it.storageKey == k } ?: Mono
    }
}

enum class FontChoice(val storageKey: String) {
    Sans("sans"),
    Serif("serif"),
    Mono("mono");

    companion object {
        fun fromKey(k: String): FontChoice = values().firstOrNull { it.storageKey == k } ?: Sans
    }
}

/**
 * Concrete palette derived from a [ThemeMode] and an accent color. The accent is what the play
 * button, active toggles and section dots tint themselves with. Background/text colors stay
 * neutral so light covers (and dark backdrops) keep working without further intervention.
 */
data class AppTheme(
    val mode: ThemeMode,
    val accent: Color,
    val font: FontFamily,
    val bg: Color,
    val auroraPalette: AuroraPalette,
)

val LocalTheme = compositionLocalOf {
    AppTheme(
        mode = ThemeMode.Mono,
        accent = Color.White,
        font = FontFamily.SansSerif,
        bg = Color(0xFF050505),
        auroraPalette = AuroraPalette.Default,
    )
}

fun themeFor(mode: ThemeMode, accent: Color, font: FontChoice): AppTheme {
    val family = when (font) {
        FontChoice.Sans -> FontFamily.SansSerif
        FontChoice.Serif -> FontFamily.Serif
        FontChoice.Mono -> FontFamily.Monospace
    }
    val palette = when (mode) {
        ThemeMode.Mono -> AuroraPalette.Default
        ThemeMode.AuroraTheme -> AuroraPalette.Default
        ThemeMode.Sunset -> AuroraPalette.Sunset
        ThemeMode.Midnight -> AuroraPalette.Midnight
    }
    val bg = when (mode) {
        ThemeMode.Mono -> Color(0xFF050505)
        ThemeMode.AuroraTheme -> Color(0xFF050505)
        ThemeMode.Sunset -> Color(0xFF130607)
        ThemeMode.Midnight -> Color(0xFF050818)
    }
    return AppTheme(mode = mode, accent = accent, font = family, bg = bg, auroraPalette = palette)
}

/** A handful of accent presets shown as colour chips in Account. */
val AccentSwatches: List<Color> = listOf(
    Color(0xFFFFFFFF),
    Color(0xFFFF6A00),
    Color(0xFFFF3D81),
    Color(0xFFAE60FF),
    Color(0xFF00E5C0),
    Color(0xFF00FF87),
    Color(0xFFFFD93D),
)
