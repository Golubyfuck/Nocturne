package com.nocturne.data

import android.content.Context
import android.net.wifi.WifiManager
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Minimal LAN sync transport for "Listen with me".
 *
 * Protocol: line-delimited JSON over a single TCP socket. The host accepts connections from
 * any number of guests and broadcasts every state change. Messages:
 *
 *   {"type":"play","key":"title|artist","posMs":1234}
 *   {"type":"pause"}
 *   {"type":"resume"}
 *   {"type":"seek","posMs":1234}
 *   {"type":"hello","name":"Daniel"}
 *
 * Guests don't currently send anything back — playback control flows host → guest only. This
 * keeps the protocol trivial and avoids feedback loops where each guest tries to drive its
 * peers.
 */
object ListenSync {
    const val PORT = 7777

    /** Best-effort local Wi-Fi IPv4 address — what the user types into the other phone. */
    fun localWifiIp(context: Context): String? {
        // Prefer the WifiManager view first (matches what the device says it's on).
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wifi != null) {
            val ipInt = wifi.connectionInfo?.ipAddress ?: 0
            if (ipInt != 0) {
                return "%d.%d.%d.%d".format(
                    ipInt and 0xff,
                    ipInt shr 8 and 0xff,
                    ipInt shr 16 and 0xff,
                    ipInt shr 24 and 0xff,
                )
            }
        }
        // Fallback: pick any non-loopback IPv4 from the system's interfaces (works for the
        // LocalOnlyHotspot too, which is a separate ap0 interface).
        return runCatching {
            NetworkInterface.getNetworkInterfaces().asSequence()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.asSequence() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress }
                ?.hostAddress
        }.getOrNull()
    }
}

/** Server side: opens a port and broadcasts events to every connected guest. */
class ListenServer(private val onPeerCount: (Int) -> Unit) {
    private val running = AtomicBoolean(false)
    private var server: ServerSocket? = null
    private val clients = mutableListOf<PrintWriter>()

    fun start() {
        if (running.get()) return
        running.set(true)
        thread(start = true, name = "listen-server") {
            runCatching {
                ServerSocket(ListenSync.PORT).also { server = it }
            }.onFailure { running.set(false); return@thread }
            val s = server!!
            while (running.get()) {
                val socket = runCatching { s.accept() }.getOrNull() ?: continue
                handleClient(socket)
            }
        }
    }

    private fun handleClient(socket: Socket) {
        thread(start = true, name = "listen-client") {
            val out = PrintWriter(socket.getOutputStream(), true)
            synchronized(clients) { clients.add(out); onPeerCount(clients.size) }
            // We only need write access — discard anything the guest sends but keep socket open.
            try {
                BufferedReader(InputStreamReader(socket.getInputStream())).use { reader ->
                    while (running.get()) {
                        val line = reader.readLine() ?: break
                        // Ignore inbound for now; future bidirectional version could parse here.
                    }
                }
            } catch (e: Exception) { /* socket closed */ }
            synchronized(clients) { clients.remove(out); onPeerCount(clients.size) }
        }
    }

    fun broadcast(msg: JSONObject) {
        synchronized(clients) {
            val line = msg.toString()
            // copy to avoid CMS while iterating
            for (c in clients.toList()) {
                runCatching { c.println(line) }
            }
        }
    }

    fun stop() {
        running.set(false)
        runCatching { server?.close() }
        synchronized(clients) {
            clients.forEach { runCatching { it.close() } }
            clients.clear()
            onPeerCount(0)
        }
    }
}

/** Client side: connects to a host and pipes events to [onEvent]. */
class ListenClient(
    private val host: String,
    private val onEvent: (JSONObject) -> Unit,
    private val onStateChange: (connected: Boolean) -> Unit,
) {
    private val running = AtomicBoolean(false)
    private var socket: Socket? = null

    fun start() {
        if (running.get()) return
        running.set(true)
        thread(start = true, name = "listen-guest") {
            val s = runCatching {
                Socket().apply {
                    connect(InetSocketAddress(host, ListenSync.PORT), 5000)
                }
            }.getOrNull()
            if (s == null) {
                running.set(false); onStateChange(false); return@thread
            }
            socket = s
            onStateChange(true)
            try {
                BufferedReader(InputStreamReader(s.getInputStream())).use { reader ->
                    while (running.get()) {
                        val line = reader.readLine() ?: break
                        val obj = runCatching { JSONObject(line) }.getOrNull() ?: continue
                        onEvent(obj)
                    }
                }
            } catch (e: Exception) { /* closed */ }
            onStateChange(false)
            running.set(false)
        }
    }

    fun stop() {
        running.set(false)
        runCatching { socket?.close() }
    }
}
