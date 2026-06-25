package com.nocturne.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Inserts Nocturne's per-ear EQ + hearing compensator into ExoPlayer's audio
 * pipeline. Operates on stereo PCM (16-bit or float); other formats pass through.
 * Settings are published with [setSettings] (any thread); coefficients are compiled
 * on the audio thread for the actual output sample rate. Android equivalent of the
 * desktop dsp.Chain.
 */
@UnstableApi
class DspAudioProcessor : BaseAudioProcessor() {
    @Volatile
    private var settings: DspSettings = DspSettings()
    private var appliedSettings: DspSettings? = null

    private var cs: CoeffSet? = null
    private var lBank: Array<BiquadState> = emptyArray()
    private var rBank: Array<BiquadState> = emptyArray()
    private var ceil = 0f
    private var channels = 2
    private var isFloat = false
    private var sampleRate = 0
    private var pcmKnown = false

    fun setSettings(s: DspSettings) {
        settings = s
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // Never throw: a thrown UnhandledAudioFormatException surfaces as a
        // PlaybackException and silences the track. We only mutate stereo
        // PCM16/Float; every other encoding is passed through untouched.
        channels = inputAudioFormat.channelCount
        isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        pcmKnown = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        sampleRate = inputAudioFormat.sampleRate
        appliedSettings = null // force recompile for this format
        return inputAudioFormat
    }

    private fun recompile() {
        val compiled = compile(settings, sampleRate)
        cs = compiled
        if (compiled.active) {
            lBank = Array(compiled.left.size) { BiquadState() }
            rBank = Array(compiled.right.size) { BiquadState() }
            ceil = compiled.limiterCeil
        } else {
            lBank = emptyArray()
            rBank = emptyArray()
            ceil = 0f
        }
    }

    private fun clip(x: Float): Float {
        if (ceil <= 0f) return x
        return when {
            x > ceil -> ceil
            x < -ceil -> -ceil
            else -> x
        }
    }

    private fun toShort(x: Float): Short = (x * 32767f).toInt().coerceIn(-32768, 32767).toShort()

    override fun queueInput(inputBuffer: ByteBuffer) {
        // Empty input: bail out. Otherwise replaceOutputBuffer(0) returns the shared
        // static EMPTY_BUFFER, which is also what the pipeline passes in, so the
        // passthrough out.put(inputBuffer) becomes put(self) -> IllegalArgumentException
        // ("The source buffer is this buffer") -> ERROR_CODE_FAILED_RUNTIME_CHECK.
        if (!inputBuffer.hasRemaining()) return
        val s = settings
        if (s !== appliedSettings) {
            recompile()
            appliedSettings = s
        }
        val size = inputBuffer.remaining()
        val out = replaceOutputBuffer(size)
        val coeffs = cs
        val mono = s.monoMix
        // Bypass entirely only when EQ/HC are inactive AND mono mix is off.
        if ((coeffs == null || !coeffs.active) && !mono || channels != 2 || !pcmKnown) {
            out.put(inputBuffer)
            out.flip()
            return
        }
        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        out.order(ByteOrder.LITTLE_ENDIAN)
        val left = coeffs?.left ?: emptyList()
        val right = coeffs?.right ?: emptyList()
        val pgl = coeffs?.preGainL ?: 1f
        val pgr = coeffs?.preGainR ?: 1f
        if (isFloat) {
            while (inputBuffer.remaining() >= 8) {
                var l = inputBuffer.float * pgl
                var r = inputBuffer.float * pgr
                if (mono) { val m = (l + r) * 0.5f; l = m; r = m }
                for (i in lBank.indices) l = lBank[i].process(l, left[i])
                for (i in rBank.indices) r = rBank[i].process(r, right[i])
                out.putFloat(clip(l))
                out.putFloat(clip(r))
            }
        } else {
            while (inputBuffer.remaining() >= 4) {
                var l = inputBuffer.short.toFloat() / 32768f * pgl
                var r = inputBuffer.short.toFloat() / 32768f * pgr
                if (mono) { val m = (l + r) * 0.5f; l = m; r = m }
                for (i in lBank.indices) l = lBank[i].process(l, left[i])
                for (i in rBank.indices) r = rBank[i].process(r, right[i])
                out.putShort(toShort(clip(l)))
                out.putShort(toShort(clip(r)))
            }
        }
        while (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
        out.flip()
    }
}
