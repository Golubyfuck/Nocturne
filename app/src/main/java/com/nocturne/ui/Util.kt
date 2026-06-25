package com.nocturne.ui

import android.content.res.Configuration
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Apple-style ease-in-out-sine curve. Used for every animation in the app. */
val SineEasing = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)

/**
 * Softly fades the content to transparent at the top and bottom edges (alpha gradient
 * via an offscreen layer + DstIn). Used to make the lyrics blur away at the edges.
 */
fun Modifier.fadingEdges(top: Dp = 64.dp, bottom: Dp = 80.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val t = top.toPx()
        val b = bottom.toPx()
        if (t > 0f) {
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = t),
                blendMode = BlendMode.DstIn,
            )
        }
        if (b > 0f) {
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - b, endY = size.height),
                blendMode = BlendMode.DstIn,
            )
        }
    }

// Monochrome palette: black UI, white accent.
val Accent = Color.White
val Bg0 = Color(0xFF050505)
val TextDim = Color(0x9EFFFFFF)
val TextFaint = Color(0x66FFFFFF)

/** Neutral dark placeholder gradient for missing album art (monochrome theme). */
val ArtGradient = listOf(Color(0xFF2A2A30), Color(0xFF16161C), Color(0xFF0B0B0E))

fun fmtTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

/** True when the device is currently in landscape. Recomposes on rotation. */
@Composable
fun isLandscape(): Boolean =
    LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
