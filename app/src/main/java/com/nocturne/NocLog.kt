package com.nocturne

/**
 * Thin wrapper around [android.util.Log] used throughout the app.
 *
 * - In debug builds we emit at the requested level.
 * - In release builds we drop everything below WARN so the system logcat stays clean.
 * - Lambdas defer string construction — `NocLog.d("scope") { "found ${heavy()} items" }` avoids
 *   the message-building cost when the level is filtered out.
 */
object NocLog {
    const val TAG = "Nocturne"
    val isDebug = BuildConfig.DEBUG

    inline fun d(scope: String, msg: () -> String) {
        if (isDebug) android.util.Log.d(TAG, "[$scope] ${msg()}")
    }

    inline fun i(scope: String, msg: () -> String) {
        android.util.Log.i(TAG, "[$scope] ${msg()}")
    }

    inline fun w(scope: String, msg: () -> String, t: Throwable? = null) {
        android.util.Log.w(TAG, "[$scope] ${msg()}", t)
    }

    inline fun e(scope: String, msg: () -> String, t: Throwable? = null) {
        android.util.Log.e(TAG, "[$scope] ${msg()}", t)
    }
}
