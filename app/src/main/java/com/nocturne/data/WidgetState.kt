package com.nocturne.data

import android.content.Context
import org.json.JSONObject

/**
 * Tiny pref-backed snapshot of "currently playing" used by the home-screen widget. The app
 * writes the current track here whenever it changes (and on play/pause); the widget reads the
 * JSON without needing a live binding into the running app.
 *
 * [coverModel] can be either a `content://` URI (for tracks with embedded MediaStore art) or
 * a plain absolute file path (for cached Deezer fallback covers). The widget decodes both.
 *
 * [tintArgb] is the dominant colour sampled from the cover so the widget can re-colour its
 * background to match (mirrors what the fullscreen player does). [isLight] picks the icon /
 * text colour ramp so they read against the chosen background.
 */
object WidgetState {
    private const val PREF = "nocturne_widget"
    private const val KEY = "state"

    fun save(
        context: Context,
        title: String,
        artist: String,
        coverModel: String?,
        isPlaying: Boolean,
        tintArgb: Int,
        isLight: Boolean,
    ) {
        val o = JSONObject()
            .put("title", title)
            .put("artist", artist)
            .put("coverModel", coverModel ?: "")
            .put("isPlaying", isPlaying)
            .put("tintArgb", tintArgb)
            .put("isLight", isLight)
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, o.toString()).apply()
    }

    data class State(
        val title: String,
        val artist: String,
        val coverModel: String?,
        val isPlaying: Boolean,
        val tintArgb: Int,
        val isLight: Boolean,
    )

    fun load(context: Context): State {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return State("Nocturne", "", null, false, DEFAULT_TINT, false)
        return runCatching {
            val o = JSONObject(raw)
            State(
                title = o.optString("title", "Nocturne"),
                artist = o.optString("artist", ""),
                coverModel = o.optString("coverModel", "").ifBlank { null },
                isPlaying = o.optBoolean("isPlaying", false),
                tintArgb = o.optInt("tintArgb", DEFAULT_TINT),
                isLight = o.optBoolean("isLight", false),
            )
        }.getOrDefault(State("Nocturne", "", null, false, DEFAULT_TINT, false))
    }

    /** Dark neutral fallback when no cover is available. */
    const val DEFAULT_TINT: Int = 0xFF111118.toInt()
}
