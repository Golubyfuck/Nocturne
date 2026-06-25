package com.nocturne.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** A playlist is just an ordered list of track ids; the tracks themselves come from MediaStore. */
data class Playlist(val id: String, val name: String, val trackIds: List<Long>)

/**
 * File-backed playlist storage. The "Liked" playlist is always present and can't be deleted
 * (it's the home for the per-track ❤ button). User playlists are appended afterwards.
 */
object PlaylistsStore {
    const val LIKED_ID = "__liked__"
    const val LIKED_NAME = "Liked"

    private fun file(context: Context): File = File(context.filesDir, "playlists.json")

    fun load(context: Context): List<Playlist> {
        val f = file(context)
        if (!f.exists()) return listOf(Playlist(LIKED_ID, LIKED_NAME, emptyList()))
        val parsed = runCatching {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val ids = o.optJSONArray("tracks") ?: JSONArray()
                Playlist(
                    id = o.getString("id"),
                    name = o.optString("name", "Playlist"),
                    trackIds = (0 until ids.length()).map { ids.getLong(it) },
                )
            }
        }.getOrNull() ?: emptyList()
        // Ensure Liked exists and stays first.
        return if (parsed.any { it.id == LIKED_ID }) {
            val liked = parsed.first { it.id == LIKED_ID }
            listOf(liked) + parsed.filter { it.id != LIKED_ID }
        } else {
            listOf(Playlist(LIKED_ID, LIKED_NAME, emptyList())) + parsed
        }
    }

    fun save(context: Context, playlists: List<Playlist>) {
        val arr = JSONArray()
        for (p in playlists) {
            val o = JSONObject().put("id", p.id).put("name", p.name)
            val tarr = JSONArray()
            for (id in p.trackIds) tarr.put(id)
            o.put("tracks", tarr)
            arr.put(o)
        }
        file(context).writeText(arr.toString())
    }

    fun newId(): String = UUID.randomUUID().toString()
}
