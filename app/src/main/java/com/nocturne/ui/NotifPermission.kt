package com.nocturne.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

/**
 * One-shot helper to ask for `POST_NOTIFICATIONS` on Android 13+.
 *
 * - On API < 33 the permission isn't required, so we return `true` without asking.
 * - We rely on Android's own permission state to avoid badgering the user: if they already
 *   denied (even permanently), `launcher.launch(...)` returns "denied" instantly without
 *   another dialog. So we can always call it without an in-app "already asked" gate.
 */
@Composable
fun rememberNotifPermissionRequester(): (onResolved: () -> Unit) -> Unit {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        pending?.invoke()
        pending = null
    }
    return { onResolved ->
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onResolved()
        } else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            onResolved()
        } else {
            pending = onResolved
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/**
 * Eager helper for the activity onCreate path — fires once when the app launches if needed.
 * Delays briefly so the request dialog doesn't slam on top of the splash animation.
 */
@Composable
fun NotifPermissionPrelaunch() {
    val request = rememberNotifPermissionRequester()
    LaunchedEffect(Unit) {
        delay(1500)
        request { /* nothing more to do */ }
    }
}
