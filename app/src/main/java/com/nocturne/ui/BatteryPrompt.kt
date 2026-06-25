package com.nocturne.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight

/**
 * One-time prompt asking the user to whitelist Nocturne from battery optimisation. Without
 * this, Android will kill the playback service in the background a few minutes after the
 * screen turns off — bug reports for "music randomly stops" almost always trace back here.
 *
 * Trigger: first time the user starts playback in this install. We persist a "asked" flag
 * so we never bother them twice. Tapping "Allow" opens the per-app battery setting; tapping
 * "Not now" just dismisses (they can find the setting later in Account).
 */
private const val PREF = "nocturne"
private const val KEY_ASKED = "battery_opt_asked"

@Composable
fun BatteryOptimisationPrompt(shouldShow: Boolean, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val s = LocalStrings.current
    val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val alreadyExempt = pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true
    val asked = remember {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY_ASKED, false)
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(shouldShow, alreadyExempt, asked) {
        visible = shouldShow && !alreadyExempt && !asked
    }
    if (!visible) return
    AlertDialog(
        onDismissRequest = {
            markAsked(ctx); visible = false; onDismiss()
        },
        containerColor = Color(0xFF14141A),
        title = { Text(s.batteryTitle, color = Color.White, fontWeight = FontWeight.Bold) },
        text = { Text(s.batteryBody, color = TextDim) },
        confirmButton = {
            TextButton(onClick = {
                markAsked(ctx); visible = false
                openBatterySettings(ctx); onDismiss()
            }) { Text(s.allow, color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = {
                markAsked(ctx); visible = false; onDismiss()
            }) { Text(s.notNow, color = TextDim) }
        },
    )
}

private fun markAsked(context: Context) {
    context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY_ASKED, true).apply()
}

/**
 * Opens the per-app battery optimisation setting. We try [Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS]
 * first (one tap, no menu hunt) and fall back to the generic list screen if the OEM ROM
 * blocks the direct intent.
 */
private fun openBatterySettings(context: Context) {
    val tryDirect = runCatching {
        @Suppress("BatteryLife")
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
    if (!tryDirect) {
        runCatching {
            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
