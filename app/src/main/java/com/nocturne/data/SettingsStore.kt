package com.nocturne.data

import android.content.Context
import com.nocturne.audio.AUDIO_FREQS
import com.nocturne.audio.DspSettings
import com.nocturne.audio.EqBand
import com.nocturne.audio.HearingConfig
import org.json.JSONArray
import org.json.JSONObject

object SettingsStore {
    private const val PREF = "nocturne"
    private const val KEY = "dsp"
    private const val KEY_ENRICH_DECIDED = "enrich_decided"
    private const val KEY_ENRICH_ALLOWED = "enrich_allowed"
    private const val KEY_LANG = "lang"
    private const val KEY_THEME = "theme"
    private const val KEY_ACCENT = "accent"
    private const val KEY_FONT = "font"
    private const val KEY_SLEEP_DEFAULT_MIN = "sleep_default_min"
    private const val KEY_SAFETY_LIMITER = "safety_limiter"
    private const val KEY_CUSTOM_PRESETS = "eq_custom_presets"
    private const val KEY_LAST_TRACK_URI = "last_track_uri"
    private const val KEY_LAST_TRACK_POS = "last_track_pos"
    private const val KEY_CUSTOM_GREETING = "custom_greeting"
    private const val KEY_LYRIC_OF_HOUR = "lyric_of_hour"
    private const val KEY_LYRIC_OF_HOUR_STAMP = "lyric_of_hour_stamp"
    private const val KEY_CROSSFADE_SEC = "crossfade_sec"
    private const val KEY_DOWNLOAD_IN_PROGRESS = "download_in_progress"

    fun load(context: Context): DspSettings {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null) ?: return DspSettings()
        return try {
            decode(JSONObject(raw))
        } catch (e: Exception) {
            DspSettings()
        }
    }

    fun save(context: Context, s: DspSettings) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, encode(s).toString()).apply()
    }

    fun enrichmentDecided(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENRICH_DECIDED, false)

    fun enrichmentAllowed(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENRICH_ALLOWED, false)

    fun setEnrichmentAllowed(context: Context, allowed: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENRICH_DECIDED, true).putBoolean(KEY_ENRICH_ALLOWED, allowed).apply()
    }

    fun language(context: Context): String =
        prefs(context).getString(KEY_LANG, null)
            ?: java.util.Locale.getDefault().language.takeIf { it == "ru" } ?: "en"

    fun setLanguage(context: Context, code: String) {
        prefs(context).edit().putString(KEY_LANG, code).apply()
    }

    // --- Theme / accent / font ---

    fun theme(context: Context): String = prefs(context).getString(KEY_THEME, "mono") ?: "mono"
    fun setTheme(context: Context, t: String) { prefs(context).edit().putString(KEY_THEME, t).apply() }

    fun accentArgb(context: Context): Int = prefs(context).getInt(KEY_ACCENT, 0xFFFFFFFF.toInt())
    fun setAccentArgb(context: Context, argb: Int) { prefs(context).edit().putInt(KEY_ACCENT, argb).apply() }

    fun font(context: Context): String = prefs(context).getString(KEY_FONT, "sans") ?: "sans"
    fun setFont(context: Context, f: String) { prefs(context).edit().putString(KEY_FONT, f).apply() }

    // --- Sleep timer default / safety limiter ---

    /** Default sleep timer in minutes; 0 = off. */
    fun sleepDefaultMin(context: Context): Int = prefs(context).getInt(KEY_SLEEP_DEFAULT_MIN, 0)
    fun setSleepDefaultMin(context: Context, m: Int) { prefs(context).edit().putInt(KEY_SLEEP_DEFAULT_MIN, m).apply() }

    /** Headphone safety limiter as a media-volume fraction (0..1); 1 = no limit. */
    fun safetyLimiter(context: Context): Float = prefs(context).getFloat(KEY_SAFETY_LIMITER, 1f)
    fun setSafetyLimiter(context: Context, f: Float) { prefs(context).edit().putFloat(KEY_SAFETY_LIMITER, f).apply() }

    // --- Custom EQ presets ---

    /** Returns name → list of band gainDB in the order of GRAPHIC_FREQS (7 entries). */
    fun customPresets(context: Context): Map<String, List<Double>> {
        val raw = prefs(context).getString(KEY_CUSTOM_PRESETS, null) ?: return emptyMap()
        return runCatching {
            val o = JSONObject(raw)
            val out = LinkedHashMap<String, List<Double>>()
            val keys: Iterator<String> = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val arr = o.optJSONArray(k) ?: continue
                out[k] = (0 until arr.length()).map { arr.optDouble(it, 0.0) }
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun saveCustomPresets(context: Context, presets: Map<String, List<Double>>) {
        val o = JSONObject()
        for ((k, v) in presets) o.put(k, JSONArray(v))
        prefs(context).edit().putString(KEY_CUSTOM_PRESETS, o.toString()).apply()
    }

    // --- Crash-recovery: last played track URI + position ---

    fun lastTrackUri(context: Context): String? = prefs(context).getString(KEY_LAST_TRACK_URI, null)
    fun lastTrackPos(context: Context): Long = prefs(context).getLong(KEY_LAST_TRACK_POS, 0L)
    fun saveLastTrack(context: Context, uri: String?, posMs: Long) {
        prefs(context).edit().putString(KEY_LAST_TRACK_URI, uri).putLong(KEY_LAST_TRACK_POS, posMs).apply()
    }

    // --- Custom greeting override ---

    fun customGreeting(context: Context): String = prefs(context).getString(KEY_CUSTOM_GREETING, "") ?: ""
    fun setCustomGreeting(context: Context, s: String) {
        prefs(context).edit().putString(KEY_CUSTOM_GREETING, s.take(80)).apply()
    }

    // --- Lyric-of-the-hour cache ---

    fun lyricOfHour(context: Context): Pair<String, String>? {
        val raw = prefs(context).getString(KEY_LYRIC_OF_HOUR, null) ?: return null
        val parts = raw.split("||", limit = 2)
        if (parts.size != 2) return null
        return parts[0] to parts[1]
    }
    fun lyricOfHourStamp(context: Context): Long = prefs(context).getLong(KEY_LYRIC_OF_HOUR_STAMP, 0L)
    fun saveLyricOfHour(context: Context, line: String, song: String) {
        prefs(context).edit()
            .putString(KEY_LYRIC_OF_HOUR, "$line||$song")
            .putLong(KEY_LYRIC_OF_HOUR_STAMP, System.currentTimeMillis())
            .apply()
    }

    // --- Crossfade ---

    /** Crossfade duration in seconds; 0 disables. Capped at 8 s. */
    fun crossfadeSec(context: Context): Int = prefs(context).getInt(KEY_CROSSFADE_SEC, 0).coerceIn(0, 8)
    fun setCrossfadeSec(context: Context, s: Int) {
        prefs(context).edit().putInt(KEY_CROSSFADE_SEC, s.coerceIn(0, 8)).apply()
    }

    // --- Download resume marker ---
    // Set while the Account → Data download loop is running; cleared on success / Clear-all.
    // If true on next app launch we know the previous session was interrupted, and the
    // resume banner offers to pick up where we left off.

    fun downloadInProgress(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DOWNLOAD_IN_PROGRESS, false)

    fun setDownloadInProgress(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_DOWNLOAD_IN_PROGRESS, on).apply()
    }


    private fun prefs(context: Context) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun encode(s: DspSettings): JSONObject {
        val o = JSONObject()
        o.put("eqEnabled", s.eqEnabled)
        o.put("preampDB", s.preampDB)
        o.put("monoMix", s.monoMix)
        val bands = JSONArray()
        for (b in s.bands) {
            bands.put(JSONObject().put("type", b.type).put("freq", b.freq).put("gainDB", b.gainDB).put("q", b.q))
        }
        o.put("bands", bands)
        val h = JSONObject()
        h.put("enabled", s.hearing.enabled)
        h.put("strength", s.hearing.strength)
        h.put("maxBoostDB", s.hearing.maxBoostDB)
        h.put("left", JSONArray(s.hearing.left))
        h.put("right", JSONArray(s.hearing.right))
        o.put("hearing", h)
        return o
    }

    private fun decode(o: JSONObject): DspSettings {
        val bands = ArrayList<EqBand>()
        o.optJSONArray("bands")?.let { arr ->
            for (i in 0 until arr.length()) {
                val b = arr.getJSONObject(i)
                bands.add(EqBand(b.optString("type", "peak"), b.optDouble("freq", 1000.0), b.optDouble("gainDB", 0.0), b.optDouble("q", 1.0)))
            }
        }
        val h = o.optJSONObject("hearing") ?: JSONObject()
        return DspSettings(
            eqEnabled = o.optBoolean("eqEnabled", false),
            preampDB = o.optDouble("preampDB", 0.0),
            bands = bands,
            monoMix = o.optBoolean("monoMix", false),
            hearing = HearingConfig(
                enabled = h.optBoolean("enabled", false),
                left = doubleList(h.optJSONArray("left")),
                right = doubleList(h.optJSONArray("right")),
                strength = h.optDouble("strength", 0.5),
                maxBoostDB = h.optDouble("maxBoostDB", 18.0),
            ),
        )
    }

    private fun doubleList(a: JSONArray?): List<Double> {
        if (a == null) return List(AUDIO_FREQS.size) { 0.0 }
        return (0 until a.length()).map { a.optDouble(it, 0.0) }
    }
}
