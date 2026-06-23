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

    private fun encode(s: DspSettings): JSONObject {
        val o = JSONObject()
        o.put("eqEnabled", s.eqEnabled)
        o.put("preampDB", s.preampDB)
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
