package com.nocturne.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Picks (or returns the cached) "lyric of the hour" — a random line drawn from any cached
 * synced lyric file in `files/lyrics/`. The pick is sticky for one hour so the Home tab
 * doesn't change the line every time the user toggles tabs.
 *
 * Returns null if no cached lyrics exist or none have a usable text line. Callers should
 * gracefully omit the card in that case.
 */
object LyricOfHour {
    /** Picks for the current hour, reusing the cache when possible. */
    fun pickOrCached(context: Context): Pair<String, String>? {
        val now = System.currentTimeMillis()
        val stamp = SettingsStore.lyricOfHourStamp(context)
        if (stamp > 0 && now - stamp < 60L * 60_000L) {
            SettingsStore.lyricOfHour(context)?.let { return it }
        }
        val picked = pickFresh(context) ?: return SettingsStore.lyricOfHour(context)
        SettingsStore.saveLyricOfHour(context, picked.first, picked.second)
        return picked
    }

    private fun pickFresh(context: Context): Pair<String, String>? {
        val dir = File(context.filesDir, "lyrics")
        if (!dir.exists()) return null
        val files = dir.listFiles { f -> f.extension == "json" } ?: return null
        if (files.isEmpty()) return null
        // Pick up to ~30 random files and look for a non-trivial line.
        // The cache schema only stores `state` + `lines` (each line has `t` + `s`); track
        // title/artist live in the filename hash and aren't recoverable here, so we just
        // attribute "From your library".
        files.shuffle()
        for (f in files.take(30)) {
            val candidate = runCatching {
                val o = JSONObject(f.readText())
                val state = o.optString("state", "")
                if (state != "FOUND") return@runCatching null
                val linesArr = o.optJSONArray("lines") ?: return@runCatching null
                val n = linesArr.length()
                if (n < 4) return@runCatching null
                val rng = java.util.Random()
                repeat(8) {
                    val i = rng.nextInt(n)
                    val obj = linesArr.optJSONObject(i)
                    val text = obj?.optString("s", "")?.trim() ?: ""
                    if (text.length in 12..120 && !looksLikeFiller(text)) {
                        return@runCatching text to "From your library"
                    }
                }
                null
            }.getOrNull()
            if (candidate != null) return candidate
        }
        return null
    }

    private fun looksLikeFiller(s: String): Boolean {
        val low = s.lowercase()
        return low.matches(Regex("^[\\W_]+$")) ||
            low.startsWith("(verse") || low.startsWith("[verse") ||
            low.startsWith("(chorus") || low.startsWith("[chorus") ||
            low.startsWith("(bridge") || low.startsWith("[bridge")
    }
}
