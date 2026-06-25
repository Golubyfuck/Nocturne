package com.nocturne.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import com.nocturne.MainActivity
import com.nocturne.PlaybackHolder
import com.nocturne.R
import com.nocturne.data.WidgetState
import java.io.File

/**
 * Home-screen widget showing the current track + minimal transport controls.
 *
 * The widget reads its state from [WidgetState] (a tiny SharedPreferences snapshot the app
 * updates on every track change). Background colour is tinted to match the cover's dominant
 * colour, mirroring the fullscreen player; text + icon colours flip to dark when the tint
 * is bright.
 *
 * Click intents go to [PlaybackHolder] when the activity is alive (no foreground bounce);
 * fallback launches MainActivity when the app is dead.
 */
class PlayerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) updateOne(context, mgr, id)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action in setOf(ACTION_PLAY_PAUSE, ACTION_NEXT, ACTION_PREV)) {
            val vm = PlaybackHolder.get()
            if (vm != null) {
                when (intent.action) {
                    ACTION_PLAY_PAUSE -> vm.togglePlay()
                    ACTION_NEXT -> vm.next()
                    ACTION_PREV -> vm.prev()
                }
            } else {
                val launch = Intent(context, MainActivity::class.java).apply {
                    action = intent.action
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                context.startActivity(launch)
            }
            forceRefresh(context)
        }
        if (intent.action == ACTION_REFRESH) forceRefresh(context)
    }

    private fun updateOne(context: Context, mgr: AppWidgetManager, id: Int) {
        val state = WidgetState.load(context)
        val fg = if (state.isLight) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
        val fgDim = if (state.isLight) 0x99111111.toInt() else 0x99FFFFFF.toInt()
        val views = RemoteViews(context.packageName, R.layout.widget_player).apply {
            setTextViewText(R.id.widget_title, state.title.ifBlank { "Nocturne" })
            setTextViewText(R.id.widget_artist, state.artist)
            setTextColor(R.id.widget_title, fg)
            setTextColor(R.id.widget_artist, fgDim)
            setImageViewResource(
                R.id.widget_play,
                if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )

            // Background tint via ColorStateList — API 31+; pre-31 leaves the default white.
            if (Build.VERSION.SDK_INT >= 31) {
                setColorStateList(
                    R.id.widget_root, "setBackgroundTintList",
                    ColorStateList.valueOf(state.tintArgb),
                )
                // Icon tints flip with the background luma.
                setColorStateList(R.id.widget_prev, "setImageTintList", ColorStateList.valueOf(fg))
                setColorStateList(R.id.widget_play, "setImageTintList", ColorStateList.valueOf(fg))
                setColorStateList(R.id.widget_next, "setImageTintList", ColorStateList.valueOf(fg))
            }

            // Cover bitmap (rounded). Decode once at widget thumbnail size.
            val bmp = decodeCover(context, state.coverModel)
            val rounded = bmp?.let { roundCorners(it, 18f) }
            if (rounded != null) setImageViewBitmap(R.id.widget_cover, rounded)
            else setImageViewResource(R.id.widget_cover, R.drawable.widget_cover_bg)

            // Tap-the-widget opens the app.
            val openIntent = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP) },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            setOnClickPendingIntent(R.id.widget_cover, openIntent)
            setOnClickPendingIntent(R.id.widget_title, openIntent)
            setOnClickPendingIntent(R.id.widget_artist, openIntent)
            setOnClickPendingIntent(R.id.widget_prev, action(context, ACTION_PREV, 1))
            setOnClickPendingIntent(R.id.widget_play, action(context, ACTION_PLAY_PAUSE, 2))
            setOnClickPendingIntent(R.id.widget_next, action(context, ACTION_NEXT, 3))
        }
        mgr.updateAppWidget(id, views)
    }

    private fun action(context: Context, action: String, code: Int): PendingIntent {
        val intent = Intent(context, PlayerWidgetProvider::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context, code, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun forceRefresh(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, PlayerWidgetProvider::class.java))
        onUpdate(context, mgr, ids)
    }

    /**
     * Decodes [source] into a small (~160 px) bitmap suitable for the widget's 52 dp ImageView.
     * Tries content:// URIs via the resolver first, falls back to a plain file path.
     */
    private fun decodeCover(context: Context, source: String?): Bitmap? {
        if (source.isNullOrBlank()) return null
        return runCatching {
            val isUri = source.startsWith("content://") || source.startsWith("file://")
            val openStream: () -> java.io.InputStream? = if (isUri) {
                val uri = Uri.parse(source)
                ({ context.contentResolver.openInputStream(uri) })
            } else {
                val f = File(source)
                if (!f.exists()) return null
                ({ f.inputStream() })
            }
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream()?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            val target = 168
            var sample = 1
            while (boundsOpts.outWidth / (sample * 2) >= target && boundsOpts.outHeight / (sample * 2) >= target) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            openStream()?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }

    /**
     * Returns a copy of [bmp] with corners rounded by [radius] dp-equivalent. We use a
     * SRC_IN compositing trick so the resulting bitmap has true transparent corners (not
     * black or background-coloured), which lets the widget background show through.
     */
    private fun roundCorners(bmp: Bitmap, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        val rect = RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat())
        val pxRadius = radius * (bmp.width.coerceAtMost(bmp.height) / 160f)
        canvas.drawRoundRect(rect, pxRadius, pxRadius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(bmp, 0f, 0f, paint)
        return out
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.nocturne.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "com.nocturne.widget.NEXT"
        const val ACTION_PREV = "com.nocturne.widget.PREV"
        const val ACTION_REFRESH = "com.nocturne.widget.REFRESH"

        fun pushRefresh(context: Context) {
            val intent = Intent(context, PlayerWidgetProvider::class.java).apply { action = ACTION_REFRESH }
            context.sendBroadcast(intent)
        }
    }
}
