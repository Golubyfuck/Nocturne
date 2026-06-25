package com.nocturne

import com.nocturne.ui.PlayerViewModel
import java.lang.ref.WeakReference

/**
 * Process-wide hand-off from MainActivity to the home-screen widget BroadcastReceiver.
 *
 * The widget can't see the ViewModel directly (it runs in the same process but a different
 * component). We stash a weak reference here when the activity comes up; the receiver checks
 * for it before falling back to launching the app. Weak so we don't pin the activity in
 * memory after it's destroyed.
 */
object PlaybackHolder {
    @Volatile private var ref: WeakReference<PlayerViewModel>? = null

    fun set(vm: PlayerViewModel) { ref = WeakReference(vm) }
    fun clear() { ref = null }
    fun get(): PlayerViewModel? = ref?.get()
}
