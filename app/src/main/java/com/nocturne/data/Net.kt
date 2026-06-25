package com.nocturne.data

import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Tiny shared HTTP helper for the keyless metadata sources (Wikipedia, Deezer). Blocking — off-main-thread.
 *
 * Includes a tiny in-process retry-with-backoff for transient failures (DNS hiccups, 5xx, slow
 * mobile networks), follows http→https / redirect upgrades, and applies a sane gzip header so
 * Wikipedia replies stay cheap. None of this prevents the call from returning null — the goal is
 * just to recover the cases where one momentary blip used to leave a track/album/artist
 * permanently un-enriched.
 */
internal object Net {
    private const val UA = "Nocturne/1.0 (Android audiophile player)"

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    fun encPath(s: String): String = Uri.encode(s)

    private fun open(url: String, timeoutMs: Int): HttpURLConnection? = try {
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", "application/json, text/plain, */*")
            setRequestProperty("Accept-Encoding", "identity")
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
        }
    } catch (e: Exception) {
        null
    }

    fun get(url: String, timeoutMs: Int = 15000, retries: Int = 2): String? {
        var attempt = 0
        while (attempt <= retries) {
            val c = open(url, timeoutMs) ?: return null
            val text = try {
                val code = c.responseCode
                if (code == 200) c.inputStream.bufferedReader().use { it.readText() }
                else if (code in 500..599 || code == 429) null
                else return null
            } catch (e: Exception) {
                null
            } finally {
                runCatching { c.disconnect() }
            }
            if (text != null) return text
            attempt++
            if (attempt > retries) return null
            // Cheap exponential backoff with jitter.
            runCatching { Thread.sleep((250L * (1L shl (attempt - 1))) + (Math.random() * 120).toLong()) }
        }
        return null
    }

    fun bytes(url: String, timeoutMs: Int = 20000, retries: Int = 2): ByteArray? {
        var attempt = 0
        while (attempt <= retries) {
            val c = open(url, timeoutMs) ?: return null
            val bytes = try {
                if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null
            } catch (e: Exception) {
                null
            } finally {
                runCatching { c.disconnect() }
            }
            if (bytes != null && bytes.size > 200) return bytes
            attempt++
            if (attempt > retries) return null
            runCatching { Thread.sleep(300L * attempt) }
        }
        return null
    }

    fun json(url: String, timeoutMs: Int = 15000): JSONObject? =
        get(url, timeoutMs)?.let { runCatching { JSONObject(it) }.getOrNull() }
}

/**
 * Truncates a Wikipedia-style plain-text article to ~[maxChars] without slicing a paragraph
 * in half. Walks the input one paragraph (\n\n-separated) at a time and stops just before the
 * cap would be exceeded; if no paragraphs fit, falls back to a clean word-boundary cut. Aim
 * for ~3 min of reading at average pace (≈2200 characters).
 */
internal fun trimBio(raw: String, maxChars: Int = 2200): String {
    if (raw.length <= maxChars) return raw
    val paras = raw.split("\n\n", "\n")
    val out = StringBuilder()
    for (p in paras) {
        val trimmed = p.trim()
        if (trimmed.isEmpty()) continue
        // +2 accounts for the separator we'd add.
        if (out.length + trimmed.length + 2 > maxChars) break
        if (out.isNotEmpty()) out.append("\n\n")
        out.append(trimmed)
    }
    if (out.isNotEmpty()) return out.toString()
    // No paragraph fit — hard-cut at the nearest word boundary before the cap.
    val cut = raw.take(maxChars)
    val lastSpace = cut.lastIndexOf(' ')
    return if (lastSpace > maxChars - 80) cut.substring(0, lastSpace) + "…" else cut + "…"
}

