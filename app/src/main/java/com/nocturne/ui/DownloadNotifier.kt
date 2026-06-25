package com.nocturne.ui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.nocturne.MainActivity

/**
 * Posts a progress notification while the "Download all" job in Account → Data is running.
 *
 * - Channel is LOW importance so it doesn't ding/buzz on each tick.
 * - We update in place rather than re-posting, which Android consolidates as a silent update
 *   regardless of channel importance.
 * - [done] / [total] drive the progress bar; [item] is shown as the body line.
 * - [finish] removes the notification.
 */
object DownloadNotifier {
    private const val CHANNEL_ID = "nocturne_downloads"
    private const val NOTIF_ID = 0x4357 // arbitrary, unique within the app

    fun update(context: Context, done: Int, total: Int, item: String?) {
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading library info")
            .setContentText(item ?: "$done / $total")
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setOngoing(true)
            .setProgress(total.coerceAtLeast(1), done.coerceIn(0, total.coerceAtLeast(1)), total <= 0)
            .setContentIntent(open)
            .build()
        runCatching {
            NotificationManagerCompatLite(context).notify(NOTIF_ID, n)
        }
    }

    fun finish(context: Context) {
        runCatching { NotificationManagerCompatLite(context).cancel(NOTIF_ID) }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        if (mgr.getNotificationChannel(CHANNEL_ID) != null) return
        val ch = NotificationChannel(CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Progress for artist/album/lyrics downloads."
            setShowBadge(false)
        }
        mgr.createNotificationChannel(ch)
    }
}

/** Tiny wrapper so we don't take a hard NotificationManagerCompat dep just for two calls. */
private class NotificationManagerCompatLite(context: Context) {
    private val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    fun notify(id: Int, n: android.app.Notification) = mgr.notify(id, n)
    fun cancel(id: Int) = mgr.cancel(id)
}
