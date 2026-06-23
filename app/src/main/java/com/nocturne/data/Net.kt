package com.nocturne.data

import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Tiny shared HTTP helper for the keyless metadata sources (Wikipedia, Deezer). Blocking — off-main-thread. */
internal object Net {
    private const val UA = "Nocturne/1.0 (Android audiophile player)"

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    fun encPath(s: String): String = Uri.encode(s)

    private fun open(url: String, timeoutMs: Int): HttpURLConnection? = try {
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("User-Agent", UA)
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
        }
    } catch (e: Exception) {
        null
    }

    fun get(url: String, timeoutMs: Int = 8000): String? {
        val c = open(url, timeoutMs) ?: return null
        return try {
            if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null
        } catch (e: Exception) {
            null
        } finally {
            c.disconnect()
        }
    }

    fun bytes(url: String, timeoutMs: Int = 12000): ByteArray? {
        val c = open(url, timeoutMs) ?: return null
        return try {
            if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null
        } catch (e: Exception) {
            null
        } finally {
            c.disconnect()
        }
    }

    fun json(url: String, timeoutMs: Int = 8000): JSONObject? =
        get(url, timeoutMs)?.let { runCatching { JSONObject(it) }.getOrNull() }
}
