package com.nocturne.data

/**
 * Built-in graphic-EQ presets. Each entry is 7 gain dB values in the same band order as the
 * sliders shown on the Sound screen: 60 / 150 / 400 / 1k / 2.4k / 6k / 15k.
 */
object EqPresets {
    /** Order of the 7 bands these presets map onto. */
    val Bands = listOf(60.0, 150.0, 400.0, 1000.0, 2400.0, 6000.0, 15000.0)

    val Builtin: List<Preset> = listOf(
        Preset("Flat", listOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)),
        Preset("Rock", listOf(+4.5, +3.0, +1.0, -1.0, -0.5, +2.5, +4.0)),
        Preset("Jazz", listOf(+2.0, +1.0, -0.5, +1.5, +2.0, +1.5, +2.0)),
        Preset("Vocal", listOf(-3.0, -2.0, +1.0, +3.0, +4.0, +3.0, +1.5)),
        Preset("Bass+", listOf(+6.5, +5.0, +2.0, 0.0, 0.0, 0.0, 0.0)),
        Preset("Treble+", listOf(0.0, 0.0, 0.0, 0.0, +2.5, +4.5, +6.5)),
        Preset("Classical", listOf(+3.0, +2.0, -1.0, -2.0, -1.0, +2.0, +3.0)),
    )

    data class Preset(val name: String, val gains: List<Double>)
}
