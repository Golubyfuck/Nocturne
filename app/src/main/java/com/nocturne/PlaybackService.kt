package com.nocturne

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps the playback process alive when the activity is destroyed
 * (recent-apps swipe, screen-off → OOM kill window, etc).
 *
 * Lifecycle:
 *   - Started via [start] the first time the user begins playback. The ViewModel holds the
 *     actual ExoPlayer; this service only owns the foreground notification + system reference.
 *   - Posts a minimal "Nocturne is playing" notification that channels MediaSession metadata
 *     to the lock screen.
 *   - When playback pauses and stays paused for [IDLE_TIMEOUT_MS], the service stops itself
 *     and releases the foreground promise so the OS can reclaim the process if memory is tight.
 *
 * Why a `LifecycleService` and not `MediaSessionService`? Going to MediaSessionService would
 * mean rewriting every `player.X` call in the VM to go through `MediaController`. Too risky
 * for one pass. The notification-channel approach keeps existing call sites working.
 */
class PlaybackService : LifecycleService() {
    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        // Poll the playback holder so the service self-stops when playback ends.
        lifecycleScope.launch {
            var pausedSince = 0L
            while (true) {
                val playing = PlaybackHolder.get()?.isPlaying == true
                val now = System.currentTimeMillis()
                if (playing) {
                    pausedSince = 0L
                } else {
                    if (pausedSince == 0L) pausedSince = now
                    if (now - pausedSince > IDLE_TIMEOUT_MS) {
                        endForeground()
                        stopSelf()
                        return@launch
                    }
                }
                delay(1000)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        goForeground(NOTIF_ID, buildNotification())
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val title = PlaybackHolder.get()?.current?.title ?: "Nocturne"
        val artist = PlaybackHolder.get()?.current?.artist ?: ""
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(artist)
            .setOngoing(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setContentIntent(openApp)
            .build()
    }

    private fun goForeground(id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(id, notification)
        }
    }

    private fun endForeground() {
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            stopForeground(true)
        }
    }

    companion object {
        private const val CHANNEL_ID = "nocturne_playback"
        private const val NOTIF_ID = 0x42
        private const val IDLE_TIMEOUT_MS = 30_000L
        val running = MutableStateFlow(false)

        /** Idempotent — starts the foreground service if it isn't already running. */
        fun start(context: Context) {
            if (running.value) return
            running.value = true
            val intent = Intent(context, PlaybackService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            if (!running.value) return
            running.value = false
            context.stopService(Intent(context, PlaybackService::class.java))
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val mgr = context.getSystemService(NotificationManager::class.java) ?: return
            if (mgr.getNotificationChannel(CHANNEL_ID) != null) return
            val ch = NotificationChannel(CHANNEL_ID, "Playback", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
                description = "Keeps the music playing when you leave the app."
            }
            mgr.createNotificationChannel(ch)
        }
    }
}
