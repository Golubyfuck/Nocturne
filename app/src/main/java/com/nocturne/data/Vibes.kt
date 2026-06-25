package com.nocturne.data

/**
 * Coarse "mood" buckets derived from a track's genre tag. Internal-only —
 * intended as the input to a future smart-shuffle that mixes complementary
 * vibes, not as a user-visible category.
 */
enum class Vibe { HighEnergy, Upbeat, Smooth, Calm, Focus, Dark, Unknown }

private val VIBE_KEYWORDS: List<Pair<List<String>, Vibe>> = listOf(
    listOf("black metal", "doom", "industrial", "goth", "darkwave") to Vibe.Dark,
    listOf("metal", "punk", "hardcore", "thrash", "screamo", "speed") to Vibe.HighEnergy,
    listOf("rock", "grunge", "garage", "alternative", "indie rock") to Vibe.HighEnergy,
    listOf("dance", "edm", "house", "techno", "trance", "drum and bass", "dnb", "dubstep", "electronic") to Vibe.Upbeat,
    listOf("pop", "k-pop", "j-pop", "synthwave") to Vibe.Upbeat,
    listOf("hip hop", "hip-hop", "rap", "trap", "drill") to Vibe.Upbeat,
    listOf("r&b", "rnb", "neo soul", "soul", "funk", "disco") to Vibe.Smooth,
    listOf("jazz", "blues", "bossa") to Vibe.Smooth,
    listOf("ambient", "chill", "lo-fi", "lofi", "downtempo") to Vibe.Calm,
    listOf("acoustic", "folk", "singer-songwriter", "country") to Vibe.Calm,
    listOf("classical", "instrumental", "soundtrack", "score", "piano", "orchestral") to Vibe.Focus,
)

fun vibeOf(genre: String): Vibe {
    val g = genre.lowercase().trim()
    if (g.isBlank()) return Vibe.Unknown
    for ((keys, vibe) in VIBE_KEYWORDS) {
        if (keys.any { g.contains(it) }) return vibe
    }
    return Vibe.Unknown
}
