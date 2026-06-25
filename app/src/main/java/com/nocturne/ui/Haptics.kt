package com.nocturne.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Thin wrapper around the system haptic motor that gives us actually-noticeable feedback,
 * not the stock Compose ViewConfiguration ticks (which on many devices are nearly silent).
 * All three intensities use one-shot effects so they remain crisp on stock Android & most OEM
 * skins. Falls back to legacy `vibrate(ms)` on API < 26.
 */
class Haptics(private val motor: Vibrator?) {
    fun light() = pulse(durationMs = 12, amplitude = 90)
    fun medium() = pulse(durationMs = 22, amplitude = 170)
    fun strong() = pulse(durationMs = 38, amplitude = 255)

    /** "Soft thump" — used for the giant Play button on Home, song change, etc. */
    fun thump() {
        val m = motor ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val pattern = longArrayOf(0, 18, 35, 26)
            val amps = intArrayOf(0, 220, 0, 255)
            runCatching {
                m.vibrate(VibrationEffect.createWaveform(pattern, amps, -1))
            }
        } else {
            @Suppress("DEPRECATION")
            m.vibrate(longArrayOf(0, 18, 35, 26), -1)
        }
    }

    private fun pulse(durationMs: Long, amplitude: Int) {
        val m = motor ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                m.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            }
        } else {
            @Suppress("DEPRECATION") m.vibrate(durationMs)
        }
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val ctx = LocalContext.current
    return remember(ctx) {
        val motor: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        Haptics(motor)
    }
}
