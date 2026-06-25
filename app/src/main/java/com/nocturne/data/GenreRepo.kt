package com.nocturne.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Looks up a track's genre via Deezer when MediaStore leaves the GENRE column blank
 * (which is almost always — most music files don't carry an ID3 GENRE frame, and
 * even when they do MediaStore often discards it).
 *
 * Strategy:
 *   - Lookup is keyed on lowercased `artist|album` so we hit Deezer once per album, not once
 *     per track. The Genre returned is then applied to every track on that album.
 *   - First we search for the album (`/search/album?q=artist+album&limit=1`). The returned
 *     object has a `genre_id` field on most responses.
 *   - We then resolve the genre name via `/genre/{id}` (no auth required).
 *   - Result is cached to `files/genres/{key}.json` so subsequent launches skip the network.
 *
 * Returns null when the album can't be found or the genre is unknown ("genre_id" == -1).
 */
object GenreRepo {
    private fun dir(context: Context): File = File(context.filesDir, "genres").apply { if (!exists()) mkdirs() }

    private fun key(artist: String, album: String): String {
        val s = "$album|$artist".lowercase()
        return s.filter { it.isLetterOrDigit() }.take(24) + "_" + Integer.toHexString(s.hashCode())
    }

    fun cached(context: Context, artist: String, album: String): String? {
        val f = File(dir(context), key(artist, album) + ".json")
        if (!f.exists()) return null
        return runCatching {
            JSONObject(f.readText()).optString("genre", "").ifBlank { null }
        }.getOrNull()
    }

    fun fetch(context: Context, artist: String, album: String): String? {
        if (artist.isBlank() || album.isBlank()) return null
        if (album == "Unknown Album" || artist == "Unknown artist") return null

        val q = "$artist $album"
        val search = Net.json("https://api.deezer.com/search/album?limit=1&q=" + Net.enc(q)) ?: return null
        val arr = search.optJSONArray("data") ?: return null
        if (arr.length() == 0) return null

        val item = arr.getJSONObject(0)
        val genreId = item.optInt("genre_id", -1)
        val genreName = when {
            genreId > 0 -> resolveGenreName(genreId)
            else -> resolveGenreViaAlbumPage(item.optLong("id", 0L))
        } ?: return null

        runCatching {
            File(dir(context), key(artist, album) + ".json").writeText(
                JSONObject().put("artist", artist).put("album", album).put("genre", genreName).toString(),
            )
        }
        return genreName
    }

    private fun resolveGenreName(genreId: Int): String? {
        if (genreId <= 0) return null
        val o = Net.json("https://api.deezer.com/genre/$genreId") ?: return null
        return o.optString("name", "").ifBlank { null }
    }

    /** Deezer's `/album/{id}` returns a `genres.data[0].name` array. Used when search didn't include genre_id. */
    private fun resolveGenreViaAlbumPage(albumId: Long): String? {
        if (albumId <= 0) return null
        val o = Net.json("https://api.deezer.com/album/$albumId") ?: return null
        val genres = o.optJSONObject("genres")?.optJSONArray("data") ?: return null
        if (genres.length() == 0) return null
        return genres.getJSONObject(0).optString("name", "").ifBlank { null }
    }
}
