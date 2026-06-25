package com.nocturne.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Short-lived particle burst — useful as a "you liked it!" celebration over the Like button.
 * Spawns N particles with random angles + colours; each animates outward and falls under
 * gravity for ~900 ms then disappears. The burst itself is keyed by [trigger] — every change
 * to that value restarts the animation. Pass the same value to disable.
 */
@Composable
fun Confetti(
    trigger: Int,
    modifier: Modifier = Modifier,
    count: Int = 28,
    palette: List<Color> = DefaultConfettiPalette,
) {
    var startTime by remember { mutableLongStateOf(0L) }
    val particles = remember(trigger) {
        val rng = Random(trigger * 1009 + 7)
        List(count) { Particle.random(rng, palette) }
    }
    LaunchedEffect(trigger) {
        startTime = System.nanoTime()
        // Force recomposition every frame for ~900 ms.
        val end = startTime + 900_000_000L
        while (System.nanoTime() < end) {
            kotlinx.coroutines.delay(16)
        }
    }
    val now = System.nanoTime()
    val t = ((now - startTime) / 1_000_000_000f).coerceIn(0f, 0.9f)
    if (t >= 0.9f) return
    Canvas(modifier.fillMaxSize()) {
        for (p in particles) p.draw(this, t)
    }
}

private val DefaultConfettiPalette = listOf(
    Color(0xFFFF6A00),
    Color(0xFFFF3D81),
    Color(0xFFAE60FF),
    Color(0xFF00E5C0),
    Color(0xFF00FF87),
    Color(0xFFFFD93D),
)

private data class Particle(
    val angle: Float,
    val speed: Float,
    val color: Color,
    val sizePx: Float,
    val rotation: Float,
    val spin: Float,
) {
    fun draw(scope: DrawScope, t: Float) = with(scope) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val gravity = 1400f
        val dist = speed * t
        val x = cx + cos(angle) * dist
        val y = cy + sin(angle) * dist + 0.5f * gravity * t * t
        val alpha = (1f - (t / 0.9f)).coerceIn(0f, 1f)
        rotate(degrees = rotation + spin * t * 360f, pivot = Offset(x, y)) {
            drawRect(
                color = color.copy(alpha = alpha),
                topLeft = Offset(x - sizePx / 2f, y - sizePx / 2f),
                size = Size(sizePx, sizePx * 0.45f),
                style = Stroke(width = 0f),
            )
        }
    }

    companion object {
        fun random(rng: Random, palette: List<Color>): Particle {
            val angle = (rng.nextFloat() * 2f * Math.PI.toFloat())
            // Bias slightly upward — feels more celebratory than evenly radial.
            val speedBase = 280f + rng.nextFloat() * 420f
            return Particle(
                angle = angle,
                speed = speedBase,
                color = palette[rng.nextInt(palette.size)],
                sizePx = 6f + rng.nextFloat() * 10f,
                rotation = rng.nextFloat() * 360f,
                spin = rng.nextFloat() * 2f - 1f,
            )
        }
    }
}
