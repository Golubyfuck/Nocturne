package com.nocturne.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real-aurora glow drawn into a Canvas. Six tall, narrow curtains of emerald/teal/violet/pink
 * sway and flow side-to-side while their hues drift around the wheel. Intended to be wrapped
 * in a heavy [androidx.compose.ui.draw.blur] with [androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded]
 * so the curtains read as soft northern-lights ribbons rather than crisp shapes. Constant
 * motion — does not react to playback. Shared so it can be used as decoration anywhere.
 */
@Composable
fun Aurora(modifier: Modifier = Modifier, palette: AuroraPalette = AuroraPalette.Default) {
    val trans = rememberInfiniteTransition(label = "aurora")
    val flow by trans.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
        label = "flow",
    )
    val sway by trans.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(6500, easing = LinearEasing), RepeatMode.Restart),
        label = "sway",
    )
    val breathe by trans.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Restart),
        label = "breathe",
    )
    val hueShift by trans.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Restart),
        label = "hue",
    )

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // Faint ambient halo — keeps the space between curtains from going fully black.
        drawCircle(
            brush = Brush.radialGradient(
                listOf(palette.ambient, Color.Transparent),
                center = Offset(w / 2f, h / 2f),
                radius = w * 0.55f,
            ),
            radius = w * 0.55f,
            center = Offset(w / 2f, h / 2f),
        )
        val n = palette.hues.size
        for (i in 0 until n) {
            val baseX = w * (0.12f + 0.76f * (i.toFloat() / (n - 1)))
            val swayAmp = w * 0.20f
            val xOffset = sin(sway + i * 0.85f) * swayAmp
            val cx = baseX + xOffset
            val cy = h / 2f + cos(flow + i * 0.55f) * h * 0.08f

            val pulse = (sin(breathe + i * 1.3f) * 0.5f + 0.5f)
            val widthScale = 0.35f + 0.18f * pulse
            val heightScale = 1.6f + 0.45f * pulse

            val hue = (palette.hues[i] + hueShift) % 360f
            val core = hsv(hue, 0.85f, 1f)
            val edge = hsv((hue + 40f) % 360f, 0.95f, 1f)

            drawCurtain(
                center = Offset(cx, cy),
                size = Size(w * widthScale, h * heightScale),
                core = core,
                edge = edge,
                intensity = 0.55f + 0.4f * pulse,
            )
        }
    }
}

/** Single aurora curtain: three stacked vertical bands of decreasing width, increasing intensity. */
private fun DrawScope.drawCurtain(
    center: Offset,
    size: Size,
    core: Color,
    edge: Color,
    intensity: Float,
) {
    val h = size.height
    val cy = center.y - h / 2f

    fun band(width: Float, alpha: Float) {
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.18f to edge.copy(alpha = (0.22f * alpha * intensity).coerceIn(0f, 1f)),
                0.50f to core.copy(alpha = (0.90f * alpha * intensity).coerceIn(0f, 1f)),
                0.82f to core.copy(alpha = (0.32f * alpha * intensity).coerceIn(0f, 1f)),
                1f to Color.Transparent,
            ),
            topLeft = Offset(center.x - width / 2f, cy),
            size = Size(width, h),
        )
    }

    band(size.width, 0.55f)
    band(size.width * 0.55f, 0.85f)
    band(size.width * 0.22f, 1.25f)
}

internal fun hsv(h: Float, s: Float, v: Float): Color {
    val argb = android.graphics.Color.HSVToColor(
        floatArrayOf(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)),
    )
    return Color(argb)
}

/** Palette of base hues + ambient halo color used by [Aurora]. Lets themes recolor it. */
data class AuroraPalette(val hues: FloatArray, val ambient: Color) {
    companion object {
        val Default = AuroraPalette(
            hues = floatArrayOf(145f, 160f, 180f, 205f, 280f, 320f),
            ambient = Color(0x33001F11),
        )
        val Sunset = AuroraPalette(
            hues = floatArrayOf(10f, 28f, 45f, 320f, 340f, 0f),
            ambient = Color(0x331F0011),
        )
        val Midnight = AuroraPalette(
            hues = floatArrayOf(210f, 225f, 240f, 260f, 200f, 245f),
            ambient = Color(0x330A0033),
        )
        val Mono = AuroraPalette(
            hues = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f),
            ambient = Color(0x33111111),
        )
    }
}
