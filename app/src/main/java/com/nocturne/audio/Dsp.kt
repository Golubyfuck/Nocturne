package com.nocturne.audio

import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Standard audiometric frequencies for the hearing compensator. */
val AUDIO_FREQS = listOf(250.0, 500.0, 1000.0, 2000.0, 3000.0, 4000.0, 6000.0, 8000.0)

data class BiquadCoeffs(val b0: Float, val b1: Float, val b2: Float, val a1: Float, val a2: Float)

private val IDENTITY = BiquadCoeffs(1f, 0f, 0f, 0f, 0f)

/** Per-channel transposed-direct-form-II biquad state. */
class BiquadState {
    private var z1 = 0f
    private var z2 = 0f
    fun process(x: Float, c: BiquadCoeffs): Float {
        val y = c.b0 * x + z1
        z1 = c.b1 * x - c.a1 * y + z2
        z2 = c.b2 * x - c.a2 * y
        return y
    }
}

private fun norm(b0: Double, b1: Double, b2: Double, a0: Double, a1: Double, a2: Double): BiquadCoeffs {
    if (a0 == 0.0) return IDENTITY
    return BiquadCoeffs((b0 / a0).toFloat(), (b1 / a0).toFloat(), (b2 / a0).toFloat(), (a1 / a0).toFloat(), (a2 / a0).toFloat())
}

private fun clampFreq(f: Double, fs: Double): Double = f.coerceIn(1.0, fs / 2 - 1)

fun peaking(fs: Double, f0: Double, gainDB: Double, qIn: Double): BiquadCoeffs {
    val q = if (qIn <= 0) 0.707 else qIn
    val a = 10.0.pow(gainDB / 40)
    val w0 = 2 * Math.PI * clampFreq(f0, fs) / fs
    val cw = cos(w0); val sw = sin(w0)
    val alpha = sw / (2 * q)
    return norm(1 + alpha * a, -2 * cw, 1 - alpha * a, 1 + alpha / a, -2 * cw, 1 - alpha / a)
}

fun lowShelf(fs: Double, f0: Double, gainDB: Double, qIn: Double): BiquadCoeffs {
    val q = if (qIn <= 0) 0.707 else qIn
    val a = 10.0.pow(gainDB / 40)
    val w0 = 2 * Math.PI * clampFreq(f0, fs) / fs
    val cw = cos(w0); val sw = sin(w0)
    val tsa = 2 * sqrt(a) * (sw / (2 * q))
    return norm(
        a * ((a + 1) - (a - 1) * cw + tsa), 2 * a * ((a - 1) - (a + 1) * cw), a * ((a + 1) - (a - 1) * cw - tsa),
        (a + 1) + (a - 1) * cw + tsa, -2 * ((a - 1) + (a + 1) * cw), (a + 1) + (a - 1) * cw - tsa,
    )
}

fun highShelf(fs: Double, f0: Double, gainDB: Double, qIn: Double): BiquadCoeffs {
    val q = if (qIn <= 0) 0.707 else qIn
    val a = 10.0.pow(gainDB / 40)
    val w0 = 2 * Math.PI * clampFreq(f0, fs) / fs
    val cw = cos(w0); val sw = sin(w0)
    val tsa = 2 * sqrt(a) * (sw / (2 * q))
    return norm(
        a * ((a + 1) + (a - 1) * cw + tsa), -2 * a * ((a - 1) + (a + 1) * cw), a * ((a + 1) + (a - 1) * cw - tsa),
        (a + 1) - (a - 1) * cw + tsa, 2 * ((a - 1) - (a + 1) * cw), (a + 1) - (a - 1) * cw - tsa,
    )
}

fun dbToLin(db: Double): Float = 10.0.pow(db / 20).toFloat()

// ---- High-level settings ----

data class EqBand(val type: String = "peak", val freq: Double = 1000.0, val gainDB: Double = 0.0, val q: Double = 1.0)

data class HearingConfig(
    val enabled: Boolean = false,
    val left: List<Double> = List(AUDIO_FREQS.size) { 0.0 },
    val right: List<Double> = List(AUDIO_FREQS.size) { 0.0 },
    val strength: Double = 0.5,
    val maxBoostDB: Double = 18.0,
)

data class DspSettings(
    val eqEnabled: Boolean = false,
    val preampDB: Double = 0.0,
    val bands: List<EqBand> = emptyList(),
    val hearing: HearingConfig = HearingConfig(),
    /** When true, the audio processor folds stereo channels into a mono mix and sends it to both ears. */
    val monoMix: Boolean = false,
)

/** Immutable compiled snapshot handed to the audio thread. */
class CoeffSet(
    val left: List<BiquadCoeffs>,
    val right: List<BiquadCoeffs>,
    val preGainL: Float,
    val preGainR: Float,
    val limiterCeil: Float,
    val active: Boolean,
)

private fun compileBand(b: EqBand, fs: Double): BiquadCoeffs = when (b.type) {
    "lowshelf" -> lowShelf(fs, b.freq, b.gainDB, b.q)
    "highshelf" -> highShelf(fs, b.freq, b.gainDB, b.q)
    else -> peaking(fs, b.freq, b.gainDB, b.q)
}

/** Mirrors the desktop dsp.Compile + hearing half-gain rule. */
fun compile(s: DspSettings, sampleRate: Int): CoeffSet {
    val left = ArrayList<BiquadCoeffs>()
    val right = ArrayList<BiquadCoeffs>()
    var preL = 1f
    var preR = 1f
    if (sampleRate > 0) {
        val fs = sampleRate.toDouble()
        if (s.eqEnabled) {
            for (b in s.bands) {
                if (b.gainDB == 0.0 && b.type == "peak") continue
                val c = compileBand(b, fs)
                left.add(c); right.add(c)
            }
            preL = dbToLin(s.preampDB); preR = dbToLin(s.preampDB)
        }
        if (s.hearing.enabled) {
            val k = (if (s.hearing.strength <= 0) 0.5 else s.hearing.strength).coerceAtMost(1.0)
            val maxB = if (s.hearing.maxBoostDB <= 0) 18.0 else s.hearing.maxBoostDB
            for (i in AUDIO_FREQS.indices) {
                val f = AUDIO_FREQS[i]
                if (i < s.hearing.left.size) {
                    val g = (s.hearing.left[i] * k).coerceIn(0.0, maxB)
                    if (g > 0.1) left.add(peaking(fs, f, g, 1.2))
                }
                if (i < s.hearing.right.size) {
                    val g = (s.hearing.right[i] * k).coerceIn(0.0, maxB)
                    if (g > 0.1) right.add(peaking(fs, f, g, 1.2))
                }
            }
        }
    }
    val active = left.isNotEmpty() || right.isNotEmpty() || preL != 1f || preR != 1f
    return CoeffSet(left, right, preL, preR, dbToLin(-0.1), active)
}
