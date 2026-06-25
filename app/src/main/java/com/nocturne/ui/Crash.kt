package com.nocturne.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.PrintWriter
import java.io.StringWriter

/** Persists the last uncaught exception so it can be shown on the next launch (no adb needed). */
object CrashReporter {
    private const val PREFS = "nocturne"
    private const val KEY = "lastCrash"

    fun install(context: Context) {
        val appCtx = context.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            try {
                val sw = StringWriter()
                e.printStackTrace(PrintWriter(sw))
                appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY, sw.toString()).commit()
            } catch (_: Throwable) {
            }
            prev?.uncaughtException(thread, e)
        }
    }

    fun read(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }
}

/**
 * Opens an ACTION_SENDTO mail intent pre-filled with the crash report. Uses `mailto:` rather
 * than ACTION_SEND so it shows in the user's email client chooser and not random share
 * targets. Falls back to copying to clipboard if no mail app handles the intent.
 */
private fun sendCrashEmail(context: Context, body: String) {
    val device = "Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT})"
    val subject = "Nocturne crash report"
    val full = "$device\n\n$body"
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:")
        putExtra(Intent.EXTRA_EMAIL, arrayOf(CRASH_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, full)
    }
    val ok = runCatching {
        context.startActivity(Intent.createChooser(intent, "Send crash report"))
        true
    }.getOrDefault(false)
    if (!ok) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("Nocturne crash", full))
    }
}

/** Address that receives crash reports from the in-app "Send" button. */
private const val CRASH_EMAIL = "customerserviceatarc@gmail.com"

/** Banner shown at the top on launch if the previous run crashed, with copy + dismiss. */
@Composable
fun CrashBanner() {
    val context = LocalContext.current
    val s = LocalStrings.current
    var report by remember { mutableStateOf(CrashReporter.read(context)) }
    var copied by remember { mutableStateOf(false) }
    report?.let { msg ->
        Column(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(12.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xF0301015))
                .padding(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(s.crashPrevious, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row {
                    Text(
                        if (copied) s.copied else s.copy,
                        color = Color(0xFF9FD0FF),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("Nocturne crash", msg))
                            copied = true
                        }.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        s.crashSend,
                        color = Color(0xFF9FD0FF),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                            sendCrashEmail(context, msg)
                        }.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        s.crashDismiss,
                        color = Color(0xFFFFB0B0),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                            CrashReporter.clear(context); report = null
                        }.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.size(8.dp))
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Text(msg, color = Color(0xFFFFD9D9), fontSize = 11.sp)
            }
        }
    }
}
