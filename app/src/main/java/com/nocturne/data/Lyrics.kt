package com.nocturne.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** A lyric line. timeMs is -1 for unsynced/plain lyrics. */
data class LyricLine(val timeMs: Long, val text: String)

enum class LyricsState { FOUND, NOT_FOUND, OFFLINE }

/** Result of a lyrics lookup. [synced] true for time-stamped (LRC) lyrics. */
data class LyricsResult(val lines: List<LyricLine>, val synced: Boolean, val state: LyricsState)

/**
 * Lyrics from LRCLIB (https://lrclib.net). Prefers time-synced lyrics, falls back to plain.
 * lrclib can be slow (~7s), so we use a generous timeout. Distinguishes "offline / unreachable"
 * from "reached but no lyrics" so the UI can say which. Blocking — call off the main thread.
 *
 * Results are cached at files/lyrics/{key}.json. A NOT_FOUND result is also cached so we don't
 * re-query every play; OFFLINE is never cached (so the next play retries when the network is back).
 */
object LyricsRepo {
    private const val TIMEOUT = 15000

    private fun dir(context: Context): File = File(context.filesDir, "lyrics").apply { if (!exists()) mkdirs() }

    private fun key(title: String, artist: String, durationMs: Long): String {
        val s = "$title|$artist|${durationMs / 1000}".lowercase()
        return s.filter { it.isLetterOrDigit() }.take(24) + "_" + Integer.toHexString(s.hashCode())
    }

    fun cached(context: Context, title: String, artist: String, durationMs: Long): LyricsResult? {
        val f = File(dir(context), key(title, artist, durationMs) + ".json")
        if (!f.exists()) return null
        return runCatching { decode(JSONObject(f.readText())) }.getOrNull()
    }

    /** Cache + LRCLIB lookup. Pass [context] non-null to read/write the on-disk cache. */
    fun fetch(context: Context?, title: String, artist: String, album: String, durationMs: Long): LyricsResult {
        if (context != null) cached(context, title, artist, durationMs)?.let { return it }

        val res = fetchNetwork(title, artist, album, durationMs)
        // Cache FOUND + NOT_FOUND. Skip OFFLINE so we retry next time.
        if (context != null && res.state != LyricsState.OFFLINE) {
            runCatching {
                File(dir(context), key(title, artist, durationMs) + ".json").writeText(encode(res).toString())
            }
        }
        return res
    }

    /** Network-only fetch; used by [fetch] and by anything that wants to bypass the cache. */
    fun fetchNetwork(title: String, artist: String, album: String, durationMs: Long): LyricsResult {
        val t = if (title.isBlank() || title == "Unknown") "" else title
        val a = if (artist.isBlank() || artist == "Unknown artist") "" else artist
        if (t.isBlank()) return LyricsResult(emptyList(), false, LyricsState.NOT_FOUND)

        // 1) Exact match — small, single result.
        getExact(t, a, album, durationMs)?.let { obj -> readResult(obj)?.let { return it } }

        // 2) Fuzzy search. This is also our reachability probe: a reachable search returns 200
        //    (even when empty), so a null body means we couldn't reach the service.
        val body = Net.get(searchUrl(t, a), TIMEOUT)
            ?: return LyricsResult(emptyList(), false, LyricsState.OFFLINE)
        parseSearch(body)?.let { return it }
        return LyricsResult(emptyList(), false, LyricsState.NOT_FOUND)
    }

    private fun encode(r: LyricsResult): JSONObject {
        val o = JSONObject()
        o.put("synced", r.synced)
        o.put("state", r.state.name)
        val arr = JSONArray()
        for (line in r.lines) {
            arr.put(JSONObject().put("t", line.timeMs).put("s", line.text))
        }
        o.put("lines", arr)
        return o
    }

    private fun decode(o: JSONObject): LyricsResult {
        val state = runCatching { LyricsState.valueOf(o.optString("state", "FOUND")) }.getOrDefault(LyricsState.FOUND)
        val synced = o.optBoolean("synced", false)
        val arr = o.optJSONArray("lines") ?: JSONArray()
        val lines = ArrayList<LyricLine>(arr.length())
        for (i in 0 until arr.length()) {
            val line = arr.getJSONObject(i)
            lines.add(LyricLine(line.optLong("t", -1L), line.optString("s", "")))
        }
        return LyricsResult(lines, synced, state)
    }

    private fun readResult(o: JSONObject): LyricsResult? {
        syncedOf(o)?.let { val lines = parseLrc(it); if (lines.isNotEmpty()) return LyricsResult(lines, true, LyricsState.FOUND) }
        plainOf(o)?.let { return LyricsResult(plainToLines(it), false, LyricsState.FOUND) }
        return null
    }

    private fun getExact(title: String, artist: String, album: String, durationMs: Long): JSONObject? {
        val q = buildString {
            append("track_name=").append(Net.enc(title))
            if (artist.isNotBlank()) append("&artist_name=").append(Net.enc(artist))
            if (album.isNotBlank()) append("&album_name=").append(Net.enc(album))
            if (durationMs > 0) append("&duration=").append(durationMs / 1000)
        }
        return Net.json("https://lrclib.net/api/get?$q", TIMEOUT)
    }

    private fun searchUrl(title: String, artist: String): String = buildString {
        append("https://lrclib.net/api/search?track_name=").append(Net.enc(title))
        if (artist.isNotBlank()) append("&artist_name=").append(Net.enc(artist))
    }

    private fun parseSearch(body: String): LyricsResult? = runCatching {
        val arr = JSONArray(body)
        var plain: LyricsResult? = null
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            syncedOf(o)?.let { val lines = parseLrc(it); if (lines.isNotEmpty()) return@runCatching LyricsResult(lines, true, LyricsState.FOUND) }
            if (plain == null) plainOf(o)?.let { plain = LyricsResult(plainToLines(it), false, LyricsState.FOUND) }
        }
        plain
    }.getOrNull()

    /** org.json's optString returns the literal "null" for JSON-null, so guard with isNull. */
    private fun syncedOf(o: JSONObject): String? {
        if (o.isNull("syncedLyrics")) return null
        return o.optString("syncedLyrics", "").ifBlank { null }
    }

    private fun plainOf(o: JSONObject): String? {
        if (o.isNull("plainLyrics")) return null
        return o.optString("plainLyrics", "").ifBlank { null }
    }

    private fun plainToLines(s: String): List<LyricLine> =
        s.split('\n').map { LyricLine(-1L, it.trim()) }
            .dropWhile { it.text.isBlank() }
            .dropLastWhile { it.text.isBlank() }

    private val TAG = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    /** Parses an LRC body into sorted timed lines (handles multi-timestamp lines). */
    fun parseLrc(lrc: String): List<LyricLine> {
        val out = ArrayList<LyricLine>()
        for (raw in lrc.split('\n')) {
            val tags = TAG.findAll(raw).toList()
            if (tags.isEmpty()) continue
            val text = raw.substring(tags.last().range.last + 1).trim()
            for (m in tags) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val fr = m.groupValues[3]
                val frMs = when (fr.length) {
                    0 -> 0L
                    1 -> fr.toLong() * 100
                    2 -> fr.toLong() * 10
                    else -> fr.take(3).toLong()
                }
                out.add(LyricLine(min * 60_000 + sec * 1000 + frMs, text))
            }
        }
        return out.sortedBy { it.timeMs }
    }
}
