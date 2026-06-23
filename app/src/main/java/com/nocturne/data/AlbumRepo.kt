package com.nocturne.data

import android.content.Context
import org.json.JSONObject
import java.io.File

data class AlbumInfo(val name: String, val artist: String, val description: String, val coverPath: String?)

/**
 * Album description (Wikipedia) + cover fallback (Deezer) for albums whose files have no
 * embedded art. Cached to the app's files dir. Network is blocking — call off the main thread.
 */
object AlbumRepo {
    private fun dir(context: Context): File = File(context.filesDir, "albums").apply { if (!exists()) mkdirs() }

    private fun key(album: String, artist: String): String {
        val s = "$album|$artist".lowercase()
        return s.filter { it.isLetterOrDigit() }.take(24) + "_" + Integer.toHexString(s.hashCode())
    }

    private fun isUnknown(album: String) = album.isBlank() || album == "Unknown Album"

    fun cached(context: Context, album: String, artist: String): AlbumInfo? {
        if (isUnknown(album)) return null
        val json = File(dir(context), key(album, artist) + ".json")
        if (!json.exists()) return null
        return runCatching {
            val o = JSONObject(json.readText())
            val img = o.optString("cover", "").ifBlank { null }?.takeIf { File(it).exists() }
            AlbumInfo(o.optString("name", album), o.optString("artist", artist), o.optString("desc", ""), img)
        }.getOrNull()
    }

    /** [needCover] true only when the album's files have no embedded art (so we fetch one). */
    fun fetch(context: Context, album: String, artist: String, needCover: Boolean): AlbumInfo? {
        if (isUnknown(album)) return null
        val query = listOf(album, artist, "album").filter { it.isNotBlank() }.joinToString(" ")
        val title = wikiSearch(query)
        val desc = (title?.let { wikiArticle(it) } ?: "").take(6000)

        var coverPath: String? = null
        if (needCover) {
            deezerAlbumCover(album, artist)?.let { url ->
                Net.bytes(url)?.let { b ->
                    val f = File(dir(context), key(album, artist) + ".jpg")
                    runCatching { f.writeBytes(b); coverPath = f.absolutePath }
                }
            }
        }
        if (desc.isBlank() && coverPath == null) return cached(context, album, artist)

        val out = AlbumInfo(album, artist, desc, coverPath)
        runCatching {
            File(dir(context), key(album, artist) + ".json").writeText(
                JSONObject().put("name", album).put("artist", artist).put("desc", desc).put("cover", coverPath ?: "").toString(),
            )
        }
        return out
    }

    private fun deezerAlbumCover(album: String, artist: String): String? {
        val q = listOf(artist, album).filter { it.isNotBlank() }.joinToString(" ")
        val o = Net.json("https://api.deezer.com/search/album?limit=1&q=" + Net.enc(q)) ?: return null
        val arr = o.optJSONArray("data") ?: return null
        if (arr.length() == 0) return null
        val a = arr.getJSONObject(0)
        return listOf("cover_xl", "cover_big", "cover_medium").firstNotNullOfOrNull { a.optString(it).ifBlank { null } }
    }

    private fun wikiSearch(query: String): String? {
        val o = Net.json("https://en.wikipedia.org/w/api.php?action=query&format=json&list=search&srlimit=1&srsearch=" + Net.enc(query))
            ?: return null
        return runCatching {
            val arr = o.getJSONObject("query").getJSONArray("search")
            if (arr.length() > 0) arr.getJSONObject(0).optString("title").ifBlank { null } else null
        }.getOrNull()
    }

    private fun wikiArticle(title: String): String? {
        val o = Net.json("https://en.wikipedia.org/w/api.php?action=query&format=json&prop=extracts&explaintext=1&redirects=1&titles=" + Net.enc(title))
            ?: return null
        return runCatching {
            val pages = o.getJSONObject("query").getJSONObject("pages")
            val it = pages.keys()
            if (it.hasNext()) pages.getJSONObject(it.next()).optString("extract").ifBlank { null } else null
        }.getOrNull()
    }
}
