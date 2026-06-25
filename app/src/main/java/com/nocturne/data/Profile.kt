package com.nocturne.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persisted local profile: a name + cumulative listening stats + per-day minutes + per-artist
 * and per-album play counts (used by the Account tab to render streak / top artists / year so
 * far). Also caches the user's chosen avatar image path. Everything lives in
 * SharedPreferences as JSON so a single read/write covers the whole profile.
 */
data class ProfileState(
    val name: String = "",
    /** Absolute path to the user's chosen avatar image, copied into app files. */
    val avatarPath: String? = null,
    val totalMs: Long = 0L,
    val songsCompleted: Long = 0L,
    val songsStarted: Long = 0L,
    val sessionsStarted: Long = 0L,
    /** Map of "yyyy-MM-dd" → minutes listened that day. */
    val dailyMinutes: Map<String, Long> = emptyMap(),
    /** Map of artist name → number of plays (any kind, started or finished). */
    val artistPlays: Map<String, Long> = emptyMap(),
    /** Map of album name → number of plays. */
    val albumPlays: Map<String, Long> = emptyMap(),
)

object ProfileStore {
    private const val PREF = "nocturne_profile"
    private const val KEY = "profile"

    fun load(context: Context): ProfileState {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null) ?: return ProfileState()
        return runCatching {
            val o = JSONObject(raw)
            ProfileState(
                name = o.optString("name", ""),
                avatarPath = o.optString("avatarPath", "").ifBlank { null },
                totalMs = o.optLong("totalMs", 0L),
                songsCompleted = o.optLong("songsCompleted", 0L),
                songsStarted = o.optLong("songsStarted", 0L),
                sessionsStarted = o.optLong("sessionsStarted", 0L),
                dailyMinutes = stringLongMap(o.optJSONObject("dailyMinutes")),
                artistPlays = stringLongMap(o.optJSONObject("artistPlays")),
                albumPlays = stringLongMap(o.optJSONObject("albumPlays")),
            )
        }.getOrDefault(ProfileState())
    }

    fun save(context: Context, p: ProfileState) {
        val o = JSONObject()
            .put("name", p.name)
            .put("avatarPath", p.avatarPath ?: "")
            .put("totalMs", p.totalMs)
            .put("songsCompleted", p.songsCompleted)
            .put("songsStarted", p.songsStarted)
            .put("sessionsStarted", p.sessionsStarted)
            .put("dailyMinutes", JSONObject(p.dailyMinutes as Map<*, *>))
            .put("artistPlays", JSONObject(p.artistPlays as Map<*, *>))
            .put("albumPlays", JSONObject(p.albumPlays as Map<*, *>))
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, o.toString()).apply()
    }

    private fun stringLongMap(o: JSONObject?): Map<String, Long> {
        if (o == null) return emptyMap()
        val out = HashMap<String, Long>(o.length())
        val keys: Iterator<String> = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = o.optLong(k, 0L)
        }
        return out
    }

    /** Returns the streak of consecutive days (ending today) with > 0 minutes. */
    fun streakDays(p: ProfileState, todayKey: String): Int {
        if (p.dailyMinutes.isEmpty()) return 0
        var n = 0
        var day = todayKey
        // Naive but bounded — caller passes today's key, we walk back day by day until a 0.
        while (true) {
            val m = p.dailyMinutes[day] ?: 0L
            if (m <= 0) break
            n++
            day = dayBefore(day) ?: break
            if (n > 366) break
        }
        return n
    }

    /** "yyyy-MM-dd" math — returns null if [s] isn't parseable. */
    fun dayBefore(s: String): String? {
        return runCatching {
            val parts = s.split("-")
            val cal = java.util.Calendar.getInstance()
            cal.set(java.util.Calendar.YEAR, parts[0].toInt())
            cal.set(java.util.Calendar.MONTH, parts[1].toInt() - 1)
            cal.set(java.util.Calendar.DAY_OF_MONTH, parts[2].toInt())
            cal.add(java.util.Calendar.DAY_OF_MONTH, -1)
            "%04d-%02d-%02d".format(
                cal.get(java.util.Calendar.YEAR),
                cal.get(java.util.Calendar.MONTH) + 1,
                cal.get(java.util.Calendar.DAY_OF_MONTH),
            )
        }.getOrNull()
    }

    fun todayKey(): String {
        val cal = java.util.Calendar.getInstance()
        return "%04d-%02d-%02d".format(
            cal.get(java.util.Calendar.YEAR),
            cal.get(java.util.Calendar.MONTH) + 1,
            cal.get(java.util.Calendar.DAY_OF_MONTH),
        )
    }
}
