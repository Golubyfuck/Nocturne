package com.nocturne.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Colors sampled from an album cover for tinting the mini-player and drawing the fullscreen
 * edge-extended backdrop. Each side color is the average of an 1/8-band strip along that edge;
 * [dominant] is the center quarter average — a stable surface tint that avoids edge artifacts.
 */
data class CoverColors(
    val top: Color,
    val bottom: Color,
    val left: Color,
    val right: Color,
    val dominant: Color,
    /** True when the cover is predominantly bright — the UI flips to dark text in that case. */
    val isLight: Boolean,
) {
    companion object {
        val Empty = CoverColors(
            top = Color(0xFF15151B),
            bottom = Color(0xFF0A0A0E),
            left = Color(0xFF15151B),
            right = Color(0xFF0A0A0E),
            dominant = Color(0xFF16161C),
            isLight = false,
        )
    }
}

/** Decode + downsample + edge-sample. Returns null if the model can't be decoded. */
suspend fun loadCoverColors(context: Context, model: Any?): CoverColors? = withContext(Dispatchers.IO) {
    if (model == null) return@withContext null
    val raw = decodeBitmap(context, model) ?: return@withContext null
    // Downscale aggressively — we only need rough averages, not full resolution.
    val w = raw.width; val h = raw.height
    val target = 96
    val scaled = if (w > target || h > target) {
        val ratio = target.toFloat() / maxOf(w, h)
        Bitmap.createScaledBitmap(raw, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
    } else raw
    sampleColors(scaled)
}

private fun decodeBitmap(context: Context, model: Any?): Bitmap? = runCatching {
    when (model) {
        is Uri -> context.contentResolver.openInputStream(model)?.use { BitmapFactory.decodeStream(it) }
        is File -> BitmapFactory.decodeFile(model.absolutePath)
        is String -> BitmapFactory.decodeFile(model)
        else -> null
    }
}.getOrNull()

private fun sampleColors(bm: Bitmap): CoverColors {
    val w = bm.width
    val h = bm.height
    if (w == 0 || h == 0) return CoverColors.Empty
    val band = (minOf(w, h) / 6).coerceAtLeast(2)
    val top = avgRect(bm, 0 until w, 0 until band)
    val bottom = avgRect(bm, 0 until w, (h - band) until h)
    val left = avgRect(bm, 0 until band, 0 until h)
    val right = avgRect(bm, (w - band) until w, 0 until h)
    val centerX = w / 4 until 3 * w / 4
    val centerY = h / 4 until 3 * h / 4
    val dominant = avgRect(bm, centerX, centerY)
    // Perceived brightness via Rec. 601 luma. Threshold tuned so a white/cream cover counts
    // as light but a mid-tone (e.g. a sky-blue cover) still uses the dark-mode UI.
    val luma = 0.299f * dominant.red + 0.587f * dominant.green + 0.114f * dominant.blue
    return CoverColors(top, bottom, left, right, dominant, isLight = luma > 0.62f)
}

private fun avgRect(bm: Bitmap, xs: IntRange, ys: IntRange): Color {
    var r = 0L; var g = 0L; var b = 0L; var n = 0L
    val xStep = maxOf(1, (xs.last - xs.first + 1) / 32)
    val yStep = maxOf(1, (ys.last - ys.first + 1) / 32)
    var y = ys.first
    while (y <= ys.last) {
        var x = xs.first
        while (x <= xs.last) {
            val c = bm.getPixel(x, y)
            r += (c shr 16) and 0xFF
            g += (c shr 8) and 0xFF
            b += c and 0xFF
            n++
            x += xStep
        }
        y += yStep
    }
    if (n == 0L) return Color(0xFF101015)
    return boost((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
}

/**
 * Boost saturation moderately while preserving lightness, so colourful covers feel vivid and
 * white covers stay white. Earlier versions clamped lightness into a dark band which
 * prevented bright covers from producing bright backdrops.
 */
private fun boost(r: Int, g: Int, b: Int): Color {
    val hsv = FloatArray(3)
    AndroidColor.RGBToHSV(r, g, b, hsv)
    val sBoosted = min(1f, hsv[1] * 1.5f + 0.05f)
    val packed = AndroidColor.HSVToColor(floatArrayOf(hsv[0], sBoosted, hsv[2]))
    return Color(
        red = ((packed shr 16) and 0xFF) / 255f,
        green = ((packed shr 8) and 0xFF) / 255f,
        blue = (packed and 0xFF) / 255f,
        alpha = 1f,
    )
}
