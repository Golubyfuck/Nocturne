package com.nocturne.data

import android.content.Context
import org.json.JSONObject
import java.io.File

data class ArtistInfo(val name: String, val bio: String, val imagePath: String?)

/**
 * Artist portrait (Deezer — a clean square artist photo) + bio (full Wikipedia article).
 * Cached to the app's files dir so the page works offline after the first load.
 * Network is blocking — call off the main thread.
 */
object ArtistRepo {
    private fun dir(context: Context): File = File(context.filesDir, "artists").apply { if (!exists()) mkdirs() }

    private fun key(artist: String): String {
        val safe = artist.lowercase().filter { it.isLetterOrDigit() }.take(24)
        return safe + "_" + Integer.toHexString(artist.lowercase().hashCode())
    }

    private fun isUnknown(artist: String) =
        artist.isBlank() || artist == "Unknown Artist" || artist == "Unknown artist"

    fun cached(context: Context, artist: String): ArtistInfo? {
        if (isUnknown(artist)) return null
        val json = File(dir(context), key(artist) + ".json")
        if (!json.exists()) return null
        return runCatching {
            val o = JSONObject(json.readText())
            val img = o.optString("image", "").ifBlank { null }?.takeIf { File(it).exists() }
            ArtistInfo(o.optString("name", artist), o.optString("bio", ""), img)
        }.getOrNull()
    }

    fun fetch(context: Context, artist: String): ArtistInfo? {
        if (isUnknown(artist)) return null
        val title = wikiSearch(artist)
        val bio = (title?.let { wikiArticle(it) } ?: "").take(6000)
        val imgUrl = deezerArtistImage(artist) ?: title?.let { wikiImage(it) }

        var imagePath: String? = null
        if (imgUrl != null) {
            Net.bytes(imgUrl)?.let { bytes ->
                val f = File(dir(context), key(artist) + ".jpg")
                runCatching { f.writeBytes(bytes); imagePath = f.absolutePath }
            }
        }
        if (bio.isBlank() && imagePath == null) return cached(context, artist)

        val out = ArtistInfo(artist, bio, imagePath)
        runCatching {
            val o = JSONObject().put("name", out.name).put("bio", out.bio).put("image", out.imagePath ?: "")
            File(dir(context), key(artist) + ".json").writeText(o.toString())
        }
        return out
    }

    private fun deezerArtistImage(artist: String): String? {
        val o = Net.json("https://api.deezer.com/search/artist?limit=1&q=" + Net.enc(artist)) ?: return null
        val arr = o.optJSONArray("data") ?: return null
        if (arr.length() == 0) return null
        val a = arr.getJSONObject(0)
        return listOf("picture_xl", "picture_big", "picture_medium").firstNotNullOfOrNull { a.optString(it).ifBlank { null } }
    }

    private fun wikiSearch(artist: String): String? {
        val o = Net.json("https://en.wikipedia.org/w/api.php?action=query&format=json&list=search&srlimit=1&srsearch=" + Net.enc(artist))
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

    private fun wikiImage(title: String): String? {
        val o = Net.json("https://en.wikipedia.org/api/rest_v1/page/summary/" + Net.encPath(title)) ?: return null
        if (o.optString("type") == "disambiguation") return null
        return o.optJSONObject("thumbnail")?.optString("source")?.ifBlank { null }
            ?: o.optJSONObject("originalimage")?.optString("source")?.ifBlank { null }
    }
}
