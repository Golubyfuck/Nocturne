package com.nocturne.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import com.nocturne.audio.DspAudioProcessor
import com.nocturne.audio.DspSettings
import com.nocturne.audio.EqBand
import com.nocturne.data.AlbumRepo
import com.nocturne.data.ArtistRepo
import com.nocturne.data.GenreRepo
import com.nocturne.data.Library
import com.nocturne.data.LyricLine
import com.nocturne.data.LyricsRepo
import com.nocturne.data.LyricsState
import com.nocturne.data.Playlist
import com.nocturne.data.PlaylistsStore
import com.nocturne.data.ProfileState
import com.nocturne.data.ProfileStore
import com.nocturne.data.SettingsStore
import com.nocturne.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import java.io.File

/** Cross-screen navigation target (e.g. from the now-playing title menu). */
sealed interface NavTarget {
    data class Artist(val name: String) : NavTarget
    data class Album(val name: String, val artist: String) : NavTarget
}

@UnstableApi
class PlayerViewModel(app: Application) : AndroidViewModel(app) {
    private val dsp = DspAudioProcessor()
    val player: ExoPlayer
    /** Routes lock-screen + headphone media buttons to [player]. Released in [onCleared]. */
    private val mediaSession: MediaSession

    var tracks by mutableStateOf<List<Track>>(emptyList()); private set
    var queue by mutableStateOf<List<Track>>(emptyList()); private set
    var currentIndex by mutableStateOf(-1); private set
    var isPlaying by mutableStateOf(false); private set
    var positionMs by mutableStateOf(0L); private set
    var durationMs by mutableStateOf(0L); private set
    var shuffle by mutableStateOf(false); private set
    var repeatMode by mutableStateOf(Player.REPEAT_MODE_OFF); private set
    var dspSettings by mutableStateOf(DspSettings()); private set
    var playerError by mutableStateOf<String?>(null); private set
    var lyrics by mutableStateOf<List<LyricLine>>(emptyList()); private set
    var lyricsSynced by mutableStateOf(false); private set
    var lyricsLoading by mutableStateOf(false); private set
    var lyricsMessage by mutableStateOf<String?>(null); private set
    var showLyrics by mutableStateOf(false); private set
    /** Cover-art file paths (absolute) for albums whose files have no embedded art. */
    var extraCovers by mutableStateOf<Map<String, String>>(emptyMap()); private set
    /** Artist photo file paths (absolute) keyed by lowercased artist name. */
    var extraArtistImages by mutableStateOf<Map<String, String>>(emptyMap()); private set
    /** Has the user picked allow/deny for online enrichment yet? */
    var enrichmentDecided by mutableStateOf(false); private set
    /** Their answer. Only meaningful once [enrichmentDecided] is true. */
    var enrichmentAllowed by mutableStateOf(false); private set
    /** UI language. */
    var lang by mutableStateOf(Lang.EN); private set
    /** Currently selected audio Format (sampleRate / bitrate / mime), for the Audio Check tab. */
    var currentFormat by mutableStateOf<Format?>(null); private set
    /** User-managed playlists (always contains a "Liked" playlist at index 0). */
    var playlists by mutableStateOf<List<Playlist>>(emptyList()); private set
    /** Set by anything that wants the UI to jump to an artist or album. NocturneApp consumes it. */
    var navTarget by mutableStateOf<NavTarget?>(null); private set
    /** Persistent local profile (display name + listening stats). */
    var profile by mutableStateOf(ProfileState()); private set
    /** Current theme mode (Mono / Aurora / Sunset / Midnight). */
    var themeMode by mutableStateOf(ThemeMode.Mono); private set
    /** Custom accent color (defaults to white). */
    var accentColor by mutableStateOf(androidx.compose.ui.graphics.Color.White); private set
    /** Typeface preference (Sans/Serif/Mono). */
    var fontChoice by mutableStateOf(FontChoice.Sans); private set
    /** Sleep timer state: 0 means off; remaining ms when active. */
    var sleepRemainingMs by mutableStateOf(0L); private set
    /** Default minutes to load into the sleep timer button. */
    var sleepDefaultMin by mutableStateOf(0); private set
    /** Headphone safety limiter as a media-volume fraction (0..1). */
    var safetyLimiter by mutableStateOf(1f); private set
    /** Crossfade duration in seconds (0..8). 0 disables. */
    var crossfadeSec by mutableStateOf(0); private set
    /** Current dynamic gain (0..1) modulated by the crossfade fade-out near track end. */
    private var crossfadeGain = 1f
    /** A/B compare snapshot — last "before" preset gain set. null when no A/B in progress. */
    var abPrevious by mutableStateOf<List<Double>?>(null); private set
    /** Focus mode: hides bottom bar + chrome, dims everything around the music. */
    var focusMode by mutableStateOf(false); private set
    /** User-defined greeting text that overrides the random welcome pool when non-empty. */
    var customGreeting by mutableStateOf(""); private set
    private var sleepJob: Job? = null
    private var lyricsJob: Job? = null
    private var coverJob: Job? = null
    private var artistImageJob: Job? = null
    private var genreJob: Job? = null
    private var lastLyricsUri: Uri? = null
    private var libraryObserver: android.database.ContentObserver? = null

    val current: Track? get() = queue.getOrNull(currentIndex)

    /** Local MediaStore art if present, otherwise the cached file fetched from Deezer. */
    fun artFor(t: Track?): Any? {
        if (t == null) return null
        if (t.albumArtUri != null) return t.albumArtUri
        val p = extraCovers[albumKey(t.album, t.artist)] ?: return null
        return File(p)
    }

    /** Cached Deezer artist photo (as a File) keyed by lowercased artist name, or null. */
    fun artistImageFor(name: String): Any? {
        val path = extraArtistImages[name.lowercase().trim()] ?: return null
        return File(path)
    }

    fun requestNavigate(target: NavTarget) { navTarget = target }
    fun clearNavTarget() { navTarget = null }

    fun setLanguage(l: Lang) {
        lang = l
        SettingsStore.setLanguage(getApplication(), l.code)
    }

    // --- Playlists / Likes ---

    val likedIds: Set<Long>
        get() = playlists.firstOrNull { it.id == PlaylistsStore.LIKED_ID }?.trackIds?.toSet() ?: emptySet()

    fun isLiked(trackId: Long): Boolean = trackId in likedIds

    fun toggleLike(trackId: Long) {
        val updated = playlists.map { p ->
            if (p.id != PlaylistsStore.LIKED_ID) p
            else if (trackId in p.trackIds) p.copy(trackIds = p.trackIds - trackId)
            else p.copy(trackIds = p.trackIds + trackId)
        }
        playlists = updated
        PlaylistsStore.save(getApplication(), updated)
    }

    fun createPlaylist(name: String): String {
        val cleaned = name.trim().ifBlank { "Playlist" }
        val id = PlaylistsStore.newId()
        val updated = playlists + Playlist(id, cleaned, emptyList())
        playlists = updated
        PlaylistsStore.save(getApplication(), updated)
        return id
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        if (playlistId == PlaylistsStore.LIKED_ID) return
        val updated = playlists.map { if (it.id == playlistId) it.copy(name = newName.trim().ifBlank { it.name }) else it }
        playlists = updated
        PlaylistsStore.save(getApplication(), updated)
    }

    fun addToPlaylist(playlistId: String, trackId: Long) {
        val updated = playlists.map { p ->
            if (p.id == playlistId && trackId !in p.trackIds) p.copy(trackIds = p.trackIds + trackId)
            else p
        }
        playlists = updated
        PlaylistsStore.save(getApplication(), updated)
    }

    fun addAllToPlaylist(playlistId: String, trackIds: List<Long>) {
        val updated = playlists.map { p ->
            if (p.id != playlistId) p
            else {
                val toAdd = trackIds.filter { it !in p.trackIds }
                if (toAdd.isEmpty()) p else p.copy(trackIds = p.trackIds + toAdd)
            }
        }
        playlists = updated
        PlaylistsStore.save(getApplication(), updated)
    }

    fun removeFromPlaylist(playlistId: String, trackId: Long) {
        val updated = playlists.map { p ->
            if (p.id == playlistId) p.copy(trackIds = p.trackIds - trackId) else p
        }
        playlists = updated
        PlaylistsStore.save(getApplication(), updated)
    }

    fun deletePlaylist(playlistId: String) {
        if (playlistId == PlaylistsStore.LIKED_ID) return
        val updated = playlists.filter { it.id != playlistId }
        playlists = updated
        PlaylistsStore.save(getApplication(), updated)
    }

    /** Persist the user's enrichment choice; if allowed, kick off any pending background fetches. */
    fun setEnrichmentDecision(allowed: Boolean) {
        SettingsStore.setEnrichmentAllowed(getApplication(), allowed)
        enrichmentDecided = true
        enrichmentAllowed = allowed
        if (allowed && tracks.isNotEmpty()) fetchArtistImages(tracks)
    }

    private fun albumKey(album: String, artist: String): String =
        "${album.lowercase().trim()}|${artist.lowercase().trim()}"

    init {
        val ctx: Context = app.applicationContext
        val renderers = object : DefaultRenderersFactory(ctx) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf<AudioProcessor>(dsp))
                    .build()
            }
        }
        // setAudioAttributes(handleAudioFocus = true) tells ExoPlayer to manage audio focus
        // for us — pause on phone calls, duck volume on notification chimes, resume after.
        // Combined with handleAudioBecomingNoisy that covers the standard interruptions.
        player = ExoPlayer.Builder(ctx, renderers)
            .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        mediaSession = MediaSession.Builder(ctx, player).build()
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                broadcast(if (playing) "resume" else "pause")
                pushWidgetState()
                // Start the foreground service the moment playback begins so the process is
                // safe from background-kill while music is audible. The service self-stops
                // ~30s after pause.
                if (playing) {
                    com.nocturne.PlaybackService.start(getApplication())
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentIndex = player.currentMediaItemIndex
                durationMs = player.duration.coerceAtLeast(0)
                // Don't refetch lyrics when the same track loops (REPEAT_MODE_ONE).
                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) refreshLyrics()
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) bumpSongCompleted()
                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) bumpSongStarted()
                broadcastCurrent()
                pushWidgetState()
                // When crossfade is OFF, restore full volume so we don't carry over a stale
                // gain from a previous fade. When crossfade is ON, leave the gain alone —
                // the tick loop will drive the fade-in for the new track.
                if (crossfadeSec == 0) {
                    crossfadeGain = 1f
                    applyComposedVolume()
                } else {
                    crossfadeGain = 0f
                    applyComposedVolume()
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                durationMs = player.duration.coerceAtLeast(0)
            }

            override fun onShuffleModeEnabledChanged(enabled: Boolean) {
                shuffle = enabled
            }

            override fun onRepeatModeChanged(mode: Int) {
                repeatMode = mode
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                val sb = StringBuilder()
                sb.append(error.errorCodeName)
                error.message?.let { sb.append(": ").append(it) }
                var c: Throwable? = error.cause
                var depth = 0
                while (c != null && depth < 6) {
                    val t = c!!
                    sb.append("\n↳ ").append(t::class.java.simpleName)
                    t.message?.let { sb.append(": ").append(it) }
                    t.stackTrace.firstOrNull()?.let { fr ->
                        sb.append("\n    @ ").append(fr.className.substringAfterLast('.'))
                            .append('.').append(fr.methodName)
                            .append('(').append(fr.fileName).append(':').append(fr.lineNumber).append(')')
                    }
                    c = t.cause
                    depth++
                }
                playerError = sb.toString()
            }

            override fun onPlayerErrorChanged(error: androidx.media3.common.PlaybackException?) {
                if (error == null) playerError = null
            }

            override fun onTracksChanged(tracks: Tracks) {
                val group = tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
                if (group == null) { currentFormat = null; return }
                for (i in 0 until group.length) {
                    if (group.isTrackSelected(i)) {
                        currentFormat = group.getTrackFormat(i)
                        return
                    }
                }
                currentFormat = null
            }
        })
        dspSettings = SettingsStore.load(ctx)
        dsp.setSettings(dspSettings)
        enrichmentDecided = SettingsStore.enrichmentDecided(ctx)
        enrichmentAllowed = SettingsStore.enrichmentAllowed(ctx)
        lang = if (SettingsStore.language(ctx) == "ru") Lang.RU else Lang.EN
        playlists = PlaylistsStore.load(ctx)
        // Seed extra-art maps from already-cached files so the UI shows them on cold start.
        extraCovers = scanCachedCovers(ctx)
        extraArtistImages = scanCachedArtistImages(ctx)
        profile = ProfileStore.load(ctx).let { it.copy(sessionsStarted = it.sessionsStarted + 1) }
        ProfileStore.save(ctx, profile)
        themeMode = ThemeMode.fromKey(SettingsStore.theme(ctx))
        accentColor = androidx.compose.ui.graphics.Color(SettingsStore.accentArgb(ctx))
        fontChoice = FontChoice.fromKey(SettingsStore.font(ctx))
        sleepDefaultMin = SettingsStore.sleepDefaultMin(ctx)
        safetyLimiter = SettingsStore.safetyLimiter(ctx)
        customGreeting = SettingsStore.customGreeting(ctx)
        crossfadeSec = SettingsStore.crossfadeSec(ctx)

        viewModelScope.launch {
            var lastSavedMs = 0L
            var lastTrackSaveMs = 0L
            while (true) {
                positionMs = player.currentPosition.coerceAtLeast(0)
                if (durationMs <= 0) durationMs = player.duration.coerceAtLeast(0)
                if (isPlaying) {
                    profile = profile.copy(totalMs = profile.totalMs + 250L)
                    // Roll into today's bucket every tick — minutes resolution.
                    val today = ProfileStore.todayKey()
                    val daily = profile.dailyMinutes.toMutableMap()
                    val curMs = (daily[today] ?: 0L) + 250L
                    daily[today] = curMs
                    profile = profile.copy(dailyMinutes = daily)
                    // Persist every ~10s.
                    if (profile.totalMs - lastSavedMs > 10_000) {
                        ProfileStore.save(getApplication(), profile)
                        lastSavedMs = profile.totalMs
                    }
                    // Crash-recovery: save the current track URI + position every ~5s.
                    if (positionMs - lastTrackSaveMs > 5_000 || lastTrackSaveMs == 0L) {
                        SettingsStore.saveLastTrack(getApplication(), current?.uri?.toString(), positionMs)
                        lastTrackSaveMs = positionMs
                    }
                }
                // Crossfade: a smooth volume ramp at BOTH ends of every track. ExoPlayer
                // doesn't actually mix two streams (would need two players); this just makes
                // the boundary feel less jarring. Volume is min(fadeIn, fadeOut) of the track
                // so a track shorter than 2× the fade still works.
                val xfMs = crossfadeSec * 1000L
                if (xfMs > 0 && durationMs > 0 && isPlaying) {
                    val remaining = (durationMs - positionMs).coerceAtLeast(0L)
                    val fadeIn = if (positionMs < xfMs) (positionMs.toFloat() / xfMs.toFloat()).coerceIn(0f, 1f) else 1f
                    val fadeOut = if (remaining < xfMs) (remaining.toFloat() / xfMs.toFloat()).coerceIn(0f, 1f) else 1f
                    val targetGain = kotlin.math.min(fadeIn, fadeOut)
                    if (kotlin.math.abs(targetGain - crossfadeGain) > 0.005f) {
                        crossfadeGain = targetGain
                        applyComposedVolume()
                    }
                } else if (crossfadeGain != 1f) {
                    crossfadeGain = 1f
                    applyComposedVolume()
                }
                delay(250)
            }
        }
    }

    // --- Theme / font / accent ---

    fun setTheme(m: ThemeMode) {
        themeMode = m
        SettingsStore.setTheme(getApplication(), m.storageKey)
    }
    fun setAccent(c: androidx.compose.ui.graphics.Color) {
        accentColor = c
        SettingsStore.setAccentArgb(getApplication(), (c.value shr 32).toInt())
    }
    fun setFont(f: FontChoice) {
        fontChoice = f
        SettingsStore.setFont(getApplication(), f.storageKey)
    }

    // --- Sleep timer ---

    fun setSleepDefault(min: Int) {
        sleepDefaultMin = min.coerceIn(0, 120)
        SettingsStore.setSleepDefaultMin(getApplication(), sleepDefaultMin)
    }
    fun startSleepTimer(minutes: Int) {
        cancelSleepTimer()
        if (minutes <= 0) return
        sleepRemainingMs = minutes * 60_000L
        sleepJob = viewModelScope.launch {
            while (sleepRemainingMs > 0) {
                delay(1000)
                sleepRemainingMs -= 1000
            }
            if (player.isPlaying) player.pause()
            sleepRemainingMs = 0
        }
    }
    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        sleepRemainingMs = 0
    }

    // --- Safety limiter ---

    fun applySafetyLimiter(fraction: Float) {
        safetyLimiter = fraction.coerceIn(0f, 1f)
        SettingsStore.setSafetyLimiter(getApplication(), safetyLimiter)
        applyComposedVolume()
    }

    fun applyCrossfadeSec(s: Int) {
        crossfadeSec = s.coerceIn(0, 8)
        SettingsStore.setCrossfadeSec(getApplication(), crossfadeSec)
    }

    /** Multiplies all volume modifiers together and pushes the result to ExoPlayer. */
    private fun applyComposedVolume() {
        player.volume = (safetyLimiter * crossfadeGain).coerceIn(0f, 1f)
    }

    // --- EQ presets ---

    fun applyEqPresetGains(gains: List<Double>) {
        if (gains.size != com.nocturne.data.EqPresets.Bands.size) return
        val bands = com.nocturne.data.EqPresets.Bands.mapIndexed { i, f ->
            EqBand("peak", f, gains[i], 1.41)
        }
        setBands(bands)
    }

    fun currentEqGains(): List<Double> = com.nocturne.data.EqPresets.Bands.map { f ->
        dspSettings.bands.firstOrNull { it.freq == f }?.gainDB ?: 0.0
    }

    fun customPresets(): Map<String, List<Double>> = SettingsStore.customPresets(getApplication())
    fun saveCustomPreset(name: String) {
        if (name.isBlank()) return
        val ctx = getApplication<Application>()
        val map = LinkedHashMap(SettingsStore.customPresets(ctx))
        map[name.trim().take(24)] = currentEqGains()
        SettingsStore.saveCustomPresets(ctx, map)
    }
    fun deleteCustomPreset(name: String) {
        val ctx = getApplication<Application>()
        val map = LinkedHashMap(SettingsStore.customPresets(ctx))
        map.remove(name)
        SettingsStore.saveCustomPresets(ctx, map)
    }

    // --- A/B compare ---

    /** Snapshot current EQ and zero it. Toggle restores. Call [endAbCompare] to drop the snapshot. */
    fun toggleAbCompare() {
        val prev = abPrevious
        if (prev == null) {
            abPrevious = currentEqGains()
            applyEqPresetGains(List(7) { 0.0 })
        } else {
            applyEqPresetGains(prev)
            abPrevious = null
        }
    }
    fun endAbCompare() {
        val prev = abPrevious ?: return
        applyEqPresetGains(prev)
        abPrevious = null
    }

    // --- Mono mix ---

    fun setMonoMix(enabled: Boolean) {
        dspSettings = dspSettings.copy(monoMix = enabled)
        dsp.setSettings(dspSettings)
        SettingsStore.save(getApplication(), dspSettings)
    }

    // --- Avatar ---

    fun setAvatarFromCopy(path: String?) {
        profile = profile.copy(avatarPath = path)
        ProfileStore.save(getApplication(), profile)
    }

    // --- Custom greeting / focus mode ---

    fun applyCustomGreeting(s: String) {
        customGreeting = s.take(80)
        SettingsStore.setCustomGreeting(getApplication(), customGreeting)
    }

    fun toggleFocusMode() { focusMode = !focusMode }

    // --- Player UX: exit playback ---

    /** Hard stop: pause, clear the queue, and forget the last-track checkpoint. */
    fun exitPlayback() {
        player.pause()
        player.clearMediaItems()
        queue = emptyList()
        currentIndex = -1
        positionMs = 0L
        durationMs = 0L
        SettingsStore.saveLastTrack(getApplication(), null, 0L)
        com.nocturne.PlaybackService.stop(getApplication())
    }

    // --- Listen-with-me: play a "track key" that the local library matches by title+artist ---

    /**
     * Find a track in the local library whose normalised title+artist match [titleArtistKey]
     * (format: "title|artist", lowercased). Used when a remote peer broadcasts what they're
     * playing — we play our own local copy of the same song.
     */
    fun matchTrackByKey(titleArtistKey: String): Int {
        val key = titleArtistKey.trim().lowercase()
        if (key.isEmpty()) return -1
        return tracks.indexOfFirst {
            "${it.title}|${it.artist}".lowercase() == key
        }
    }

    fun playFromLibraryAt(index: Int, posMs: Long) {
        if (index < 0 || index >= tracks.size) return
        playQueue(tracks, index)
        if (posMs > 0) player.seekTo(posMs)
    }

    // --- Listen with me ---

    var listenHosting by mutableStateOf(false); private set
    var listenJoined by mutableStateOf(false); private set
    var listenPeerCount by mutableStateOf(0); private set
    private var listenServer: com.nocturne.data.ListenServer? = null
    private var listenClient: com.nocturne.data.ListenClient? = null

    fun startHosting() {
        if (listenHosting) return
        listenServer = com.nocturne.data.ListenServer { peers -> listenPeerCount = peers }
        listenServer?.start()
        listenHosting = true
        // Push current state so a guest joining mid-song catches up.
        broadcastCurrent()
    }
    fun stopHosting() {
        listenServer?.stop()
        listenServer = null
        listenHosting = false
        listenPeerCount = 0
    }
    fun joinHost(ip: String) {
        if (listenJoined) return
        listenClient = com.nocturne.data.ListenClient(
            host = ip,
            onEvent = { obj -> applyRemoteEvent(obj) },
            onStateChange = { connected -> listenJoined = connected },
        )
        listenClient?.start()
    }
    fun leaveHost() {
        listenClient?.stop()
        listenClient = null
        listenJoined = false
    }

    private fun broadcastCurrent() {
        val t = current ?: return
        val obj = org.json.JSONObject()
            .put("type", "play")
            .put("key", "${t.title}|${t.artist}".lowercase())
            .put("posMs", positionMs)
        listenServer?.broadcast(obj)
    }

    private fun applyRemoteEvent(obj: org.json.JSONObject) {
        when (obj.optString("type")) {
            "play" -> {
                val key = obj.optString("key")
                val pos = obj.optLong("posMs", 0L)
                val idx = matchTrackByKey(key)
                if (idx >= 0) playFromLibraryAt(idx, pos)
            }
            "pause" -> player.pause()
            "resume" -> player.play()
            "seek" -> player.seekTo(obj.optLong("posMs", 0L))
        }
    }

    /** Called by listener hooks to broadcast a state change to all guests. No-op when not hosting. */
    private fun broadcast(type: String, extra: Map<String, Any?> = emptyMap()) {
        if (!listenHosting) return
        val obj = org.json.JSONObject().put("type", type)
        for ((k, v) in extra) obj.put(k, v)
        listenServer?.broadcast(obj)
    }

    /** Push a fresh widget snapshot for the home-screen widget to render. */
    private fun pushWidgetState() {
        val ctx = getApplication<Application>().applicationContext
        val t = current
        // Resolve to either a content URI string (embedded MediaStore art) or an absolute
        // file path (cached Deezer fallback). The widget knows how to decode either.
        val coverModel = when (val art = artFor(t)) {
            is Uri -> art.toString()
            is java.io.File -> art.absolutePath
            else -> null
        }
        // Sample the dominant cover colour off the main thread so the widget can tint itself
        // the same way the fullscreen player does.
        viewModelScope.launch(Dispatchers.IO) {
            val colors = loadCoverColors(ctx, artFor(t)) ?: CoverColors.Empty
            val argb = composeColorToArgb(colors.dominant)
            com.nocturne.data.WidgetState.save(
                ctx,
                title = t?.title ?: "Nocturne",
                artist = t?.artist ?: "",
                coverModel = coverModel,
                isPlaying = isPlaying,
                tintArgb = argb,
                isLight = colors.isLight,
            )
            com.nocturne.widget.PlayerWidgetProvider.pushRefresh(ctx)
        }
    }

    private fun composeColorToArgb(c: androidx.compose.ui.graphics.Color): Int {
        val a = (c.alpha * 255f).toInt().coerceIn(0, 255)
        val r = (c.red * 255f).toInt().coerceIn(0, 255)
        val g = (c.green * 255f).toInt().coerceIn(0, 255)
        val b = (c.blue * 255f).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun setProfileName(name: String) {
        profile = profile.copy(name = name.trim().take(40))
        ProfileStore.save(getApplication(), profile)
    }

    private fun bumpSongStarted() {
        val t = current
        val artist = t?.artist?.takeIf { it.isNotBlank() && it != "Unknown artist" }
        val album = t?.album?.takeIf { it.isNotBlank() && it != "Unknown Album" }
        val newArtists = if (artist != null) {
            val m = profile.artistPlays.toMutableMap(); m[artist] = (m[artist] ?: 0L) + 1; m
        } else profile.artistPlays
        val newAlbums = if (album != null) {
            val m = profile.albumPlays.toMutableMap(); m[album] = (m[album] ?: 0L) + 1; m
        } else profile.albumPlays
        profile = profile.copy(
            songsStarted = profile.songsStarted + 1,
            artistPlays = newArtists,
            albumPlays = newAlbums,
        )
        ProfileStore.save(getApplication(), profile)
    }

    private fun bumpSongCompleted() {
        profile = profile.copy(songsCompleted = profile.songsCompleted + 1)
        ProfileStore.save(getApplication(), profile)
    }

    fun loadLibrary() {
        // Register a content observer the first time we have READ_MEDIA permission. Android
        // notifies us when new files appear (downloads, file manager moves, USB transfers)
        // so we can re-query without forcing the user to relaunch.
        if (libraryObserver == null) {
            val ctx = getApplication<Application>().applicationContext
            val handler = android.os.Handler(android.os.Looper.getMainLooper())
            val obs = object : android.database.ContentObserver(handler) {
                private var lastFiredAt = 0L
                override fun onChange(selfChange: Boolean) {
                    // Debounce: MediaStore can emit many events in a row when a folder of files
                    // is scanned; coalesce into one re-query per 1.5 s window.
                    val now = System.currentTimeMillis()
                    if (now - lastFiredAt < 1500) return
                    lastFiredAt = now
                    viewModelScope.launch { tracks = patchGenresFromCache(Library.query(ctx)) }
                }
            }
            runCatching {
                ctx.contentResolver.registerContentObserver(
                    android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    /* notifyForDescendants = */ true,
                    obs,
                )
                libraryObserver = obs
            }
        }
        tracks = Library.query(getApplication())
        // First pass: patch genres from any cache we've already built up so the moods row
        // works offline immediately.
        tracks = patchGenresFromCache(tracks)
        // Album covers are core to the player UX — always fetch the missing ones,
        // regardless of whether the user opted into broader online enrichment.
        fetchMissingCovers(tracks)
        // Artist photos stay gated since they involve more requests per artist.
        if (enrichmentAllowed) fetchArtistImages(tracks)
        // Resolve missing genres in the background using Deezer. Skipped if the user opted
        // out of online enrichment (same network policy as the artist photos).
        if (enrichmentAllowed) fetchMissingGenres(tracks)
        // Crash recovery: re-seat the player at the last track + position. We DO NOT auto-play;
        // the user sees the mini-player with the right cover and can hit play themselves.
        if (queue.isEmpty()) restoreLastTrackIfAny()
    }

    private fun patchGenresFromCache(ts: List<Track>): List<Track> {
        val ctx = getApplication<Application>().applicationContext
        return ts.map { t ->
            if (t.genre.isNotBlank()) t
            else {
                val cached = GenreRepo.cached(ctx, t.artist, t.album)
                if (cached != null) t.copy(genre = cached) else t
            }
        }
    }

    /**
     * For every track lacking a MediaStore-supplied GENRE, look up the album genre via Deezer
     * (bounded parallelism). Resolved genres are written to the cache by [GenreRepo] and we
     * patch [tracks] in place so the Home tab's mood chips light up the rows.
     */
    private fun fetchMissingGenres(ts: List<Track>) {
        genreJob?.cancel()
        val ctx = getApplication<Application>().applicationContext
        // Group by lowercased (artist, album) so we only hit the network once per album.
        val needs = ts.asSequence()
            .filter { it.genre.isBlank() && it.artist.isNotBlank() && it.album.isNotBlank() }
            .map { it.artist to it.album }
            .distinctBy { "${it.first.lowercase()}|${it.second.lowercase()}" }
            .toList()
        if (needs.isEmpty()) return
        val gate = Semaphore(3)
        genreJob = viewModelScope.launch(Dispatchers.IO) {
            coroutineScope {
                needs.map { (artist, album) ->
                    async {
                        gate.acquire()
                        try {
                            val resolved = GenreRepo.cached(ctx, artist, album)
                                ?: GenreRepo.fetch(ctx, artist, album)
                            if (!resolved.isNullOrBlank()) {
                                withContext(Dispatchers.Main) {
                                    // Splice the resolved genre into matching tracks.
                                    val aLow = artist.lowercase().trim()
                                    val albLow = album.lowercase().trim()
                                    tracks = tracks.map { t ->
                                        if (t.genre.isBlank() &&
                                            t.artist.lowercase().trim() == aLow &&
                                            t.album.lowercase().trim() == albLow
                                        ) t.copy(genre = resolved) else t
                                    }
                                }
                            }
                        } finally { gate.release() }
                    }
                }.awaitAll()
            }
        }
    }

    private fun restoreLastTrackIfAny() {
        val ctx = getApplication<Application>()
        val uri = SettingsStore.lastTrackUri(ctx) ?: return
        val pos = SettingsStore.lastTrackPos(ctx)
        val idx = tracks.indexOfFirst { it.uri.toString() == uri }
        if (idx < 0) return
        queue = tracks
        val items = tracks.map { t ->
            MediaItem.Builder()
                .setUri(t.uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist).build())
                .build()
        }
        player.setMediaItems(items, idx, pos)
        player.prepare()
        // Stays paused — user has to tap play to resume. Ensures we don't auto-blast music in
        // their ear right after launch.
        currentIndex = idx
        positionMs = pos
        durationMs = 0L
    }

    /** Manually re-kick enrichment for everything currently missing (covers + artists + genres). */
    fun retryEnrichment() {
        if (tracks.isEmpty()) return
        fetchMissingCovers(tracks)
        if (enrichmentAllowed) {
            fetchArtistImages(tracks)
            fetchMissingGenres(tracks)
        }
    }

    /**
     * For each album lacking embedded art, fetch a cover from Deezer in the background
     * and publish the file path via [extraCovers] so the UI can fall back to it.
     */
    private fun fetchMissingCovers(ts: List<Track>) {
        coverJob?.cancel()
        val ctx = getApplication<Application>().applicationContext
        val seeded = HashMap<String, String>(extraCovers)
        val albums = ts.asSequence()
            .filter { it.albumArtUri == null && it.album.isNotBlank() }
            .map { it.album to it.artist }
            .distinctBy { albumKey(it.first, it.second) }
            .toList()
        // Bounded parallelism — 4 concurrent fetches finishes a 200-album library noticeably
        // faster than the sequential loop did, without overwhelming Deezer's rate limit.
        val gate = Semaphore(4)
        coverJob = viewModelScope.launch(Dispatchers.IO) {
            coroutineScope {
                albums.map { (album, artist) ->
                    async {
                        val key = albumKey(album, artist)
                        if (seeded.containsKey(key)) return@async
                        gate.acquire()
                        try {
                            val cached = AlbumRepo.cached(ctx, album, artist)
                            val info = cached ?: AlbumRepo.fetch(ctx, album, artist, needCover = true)
                            val path = info?.coverPath ?: return@async
                            synchronized(seeded) { seeded[key] = path }
                            withContext(Dispatchers.Main) { extraCovers = synchronized(seeded) { seeded.toMap() } }
                        } finally { gate.release() }
                    }
                }.awaitAll()
            }
        }
    }

    /**
     * Fetch Deezer artist photos for every unique artist in the library so the artist
     * list can show a real portrait instead of the album-art fallback.
     */
    private fun fetchArtistImages(ts: List<Track>) {
        artistImageJob?.cancel()
        val ctx = getApplication<Application>().applicationContext
        val seeded = HashMap<String, String>(extraArtistImages)
        val artists = ts.asSequence()
            .map { it.artist }
            .filter { it.isNotBlank() && it != "Unknown artist" && it != "Unknown Artist" }
            .map { it.trim() }
            .distinctBy { it.lowercase() }
            .toList()
        val gate = Semaphore(4)
        artistImageJob = viewModelScope.launch(Dispatchers.IO) {
            coroutineScope {
                artists.map { name ->
                    async {
                        val key = name.lowercase()
                        if (seeded.containsKey(key)) return@async
                        gate.acquire()
                        try {
                            val cached = ArtistRepo.cached(ctx, name)
                            val info = cached ?: ArtistRepo.fetch(ctx, name)
                            val path = info?.imagePath ?: return@async
                            synchronized(seeded) { seeded[key] = path }
                            withContext(Dispatchers.Main) { extraArtistImages = synchronized(seeded) { seeded.toMap() } }
                        } finally { gate.release() }
                    }
                }.awaitAll()
            }
        }
    }

    /** Walk the artists/ and albums/ cache dirs to recover previously-fetched files on startup. */
    private fun scanCachedCovers(ctx: Context): Map<String, String> {
        val dir = File(ctx.filesDir, "albums")
        if (!dir.exists()) return emptyMap()
        val out = HashMap<String, String>()
        for (json in dir.listFiles { f -> f.extension == "json" } ?: emptyArray()) {
            runCatching {
                val o = org.json.JSONObject(json.readText())
                val cover = o.optString("cover", "")
                if (cover.isNotBlank() && File(cover).exists()) {
                    val k = albumKey(o.optString("name", ""), o.optString("artist", ""))
                    out[k] = cover
                }
            }
        }
        return out
    }

    private fun scanCachedArtistImages(ctx: Context): Map<String, String> {
        val dir = File(ctx.filesDir, "artists")
        if (!dir.exists()) return emptyMap()
        val out = HashMap<String, String>()
        for (json in dir.listFiles { f -> f.extension == "json" } ?: emptyArray()) {
            runCatching {
                val o = org.json.JSONObject(json.readText())
                val image = o.optString("image", "")
                if (image.isNotBlank() && File(image).exists()) {
                    val name = o.optString("name", "").trim().lowercase()
                    if (name.isNotBlank()) out[name] = image
                }
            }
        }
        return out
    }

    fun clearError() { playerError = null }

    fun toggleLyrics() { showLyrics = !showLyrics }

    /** Fetches synced lyrics for the current track off the main thread. */
    private fun refreshLyrics() {
        val t = current
        if (t != null && t.uri == lastLyricsUri) return // same track already handled
        lyricsJob?.cancel()
        lyrics = emptyList()
        lyricsSynced = false
        lyricsMessage = null
        lastLyricsUri = t?.uri
        if (t == null) { lyricsLoading = false; return }
        lyricsLoading = true
        lyricsJob = viewModelScope.launch {
            val dur = if (durationMs > 0) durationMs else t.durationMs
            val ctx = getApplication<Application>().applicationContext
            val res = withContext(Dispatchers.IO) { LyricsRepo.fetch(ctx, t.title, t.artist, t.album, dur) }
            lyrics = res.lines
            lyricsSynced = res.synced
            lyricsMessage = when (res.state) {
                LyricsState.FOUND -> null
                LyricsState.OFFLINE -> "Couldn't reach the lyrics service (lrclib.net)"
                LyricsState.NOT_FOUND -> "No lyrics found for this track"
            }
            lyricsLoading = false
        }
    }

    /** Play a track from the full library (queue = whole library). */
    fun play(index: Int) = playQueue(tracks, index)

    /** Play [index] within [list], making [list] the active queue (e.g. an album or artist). */
    fun playQueue(list: List<Track>, index: Int) {
        if (index < 0 || index >= list.size) return
        queue = list
        val items = list.map { t ->
            MediaItem.Builder()
                .setUri(t.uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist).build())
                .build()
        }
        player.setMediaItems(items, index, 0L)
        player.prepare()
        player.play()
        currentIndex = index
        durationMs = 0L
    }

    fun togglePlay() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun next() = player.seekToNext()
    fun prev() = player.seekToPrevious()

    /**
     * Always skip backwards to the previous track in playback order, regardless of how far
     * into the current track we are. Used by the album-cover swipe gesture — the regular
     * [prev] still rewinds to 0 first (Android's standard "press back to restart" behaviour)
     * since that's expected on the dedicated button.
     */
    fun skipPreviousTrack() = player.seekToPreviousMediaItem()
    fun seekTo(ms: Long) = player.seekTo(ms)
    /** Skip to a specific index in the current queue (used by the up-next sheet). */
    fun skipTo(index: Int) {
        if (index < 0 || index >= queue.size) return
        player.seekTo(index, 0L)
        player.play()
    }

    /** The single track that will play next given current shuffle/repeat — for previews. */
    fun peekNext(): Track? {
        val tl = player.currentTimeline
        if (tl.isEmpty) return null
        val i = tl.getNextWindowIndex(player.currentMediaItemIndex, player.repeatMode, player.shuffleModeEnabled)
        if (i == C.INDEX_UNSET) return null
        return queue.getOrNull(i)
    }

    /** The previous track in the player's playback order (shuffle/repeat aware). */
    fun peekPrev(): Track? {
        val tl = player.currentTimeline
        if (tl.isEmpty) return null
        val i = tl.getPreviousWindowIndex(player.currentMediaItemIndex, player.repeatMode, player.shuffleModeEnabled)
        if (i == C.INDEX_UNSET) return null
        return queue.getOrNull(i)
    }

    /**
     * Tracks that will play next, honoring shuffle + repeat. Walks the ExoPlayer Timeline so the
     * Up Next list reflects what the player would actually play, not just queue order.
     * Returns pairs of (queueIndex, Track) so callers can pass the right index to [skipTo].
     */
    fun upcomingTracks(max: Int = 200): List<Pair<Int, Track>> {
        val tl = player.currentTimeline
        if (tl.isEmpty) return emptyList()
        val out = ArrayList<Pair<Int, Track>>()
        val seen = HashSet<Int>()
        var i = tl.getNextWindowIndex(player.currentMediaItemIndex, player.repeatMode, player.shuffleModeEnabled)
        while (i != androidx.media3.common.C.INDEX_UNSET && i !in seen && out.size < max) {
            seen.add(i)
            queue.getOrNull(i)?.let { out.add(i to it) }
            i = tl.getNextWindowIndex(i, player.repeatMode, player.shuffleModeEnabled)
        }
        return out
    }
    fun toggleShuffle() { player.shuffleModeEnabled = !player.shuffleModeEnabled }
    fun cycleRepeat() {
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    private fun updateDsp(s: DspSettings) {
        dspSettings = s
        dsp.setSettings(s)
        SettingsStore.save(getApplication(), s)
    }

    fun setEqEnabled(b: Boolean) = updateDsp(dspSettings.copy(eqEnabled = b))
    fun setPreamp(db: Double) = updateDsp(dspSettings.copy(preampDB = db))
    fun setBands(bands: List<EqBand>) = updateDsp(dspSettings.copy(bands = bands))
    fun setHearingEnabled(b: Boolean) = updateDsp(dspSettings.copy(hearing = dspSettings.hearing.copy(enabled = b)))
    fun setHearingStrength(v: Double) = updateDsp(dspSettings.copy(hearing = dspSettings.hearing.copy(strength = v)))
    fun setHearingLoss(ear: String, i: Int, db: Double) {
        val h = dspSettings.hearing
        val newH = if (ear == "left") {
            h.copy(left = h.left.toMutableList().also { if (i in it.indices) it[i] = db })
        } else {
            h.copy(right = h.right.toMutableList().also { if (i in it.indices) it[i] = db })
        }
        updateDsp(dspSettings.copy(hearing = newH))
    }

    // --- Download all (artist + album + lyrics info) ---
    //
    // Lives on the ViewModel — not in a composable — so the download keeps running while
    // the user navigates around the app. Cancelled only when the activity is destroyed or
    // the user pauses / clears.

    data class DownloadState(
        val busy: Boolean = false,
        val paused: Boolean = false,
        val done: Int = 0,
        val total: Int = 0,
        val currentItem: String? = null,
        val finishedMessage: String? = null,
    )

    var downloadState by mutableStateOf(DownloadState()); private set
    private var downloadJob: Job? = null
    /** Items remaining when paused, so Resume picks up without re-scanning the cache. */
    private var pendingItems: List<DownloadItem> = emptyList()

    sealed class DownloadItem {
        data class Artist(val name: String) : DownloadItem()
        data class Album(val name: String, val artist: String, val needCover: Boolean) : DownloadItem()
        data class Lyric(val title: String, val artist: String, val album: String, val durationMs: Long) : DownloadItem()
    }

    fun startDownloadAll() {
        if (downloadState.busy) return
        val ctx = getApplication<Application>().applicationContext
        SettingsStore.setDownloadInProgress(ctx, true)
        downloadJob = viewModelScope.launch(Dispatchers.IO) {
            // Build the work list once, pre-filtered against the cache. Items where every
            // *Repo.cached(...) returns non-null are already done — we never re-fetch them.
            val all = buildDownloadList(ctx)
            val pending = all.filter { needsFetch(ctx, it) }
            pendingItems = pending
            withContext(Dispatchers.Main) {
                downloadState = DownloadState(busy = true, done = 0, total = pending.size, finishedMessage = null)
            }
            runDownload(pending)
        }
    }

    fun pauseDownload() {
        downloadJob?.cancel()
        downloadJob = null
        downloadState = downloadState.copy(busy = false, paused = true)
        com.nocturne.ui.DownloadNotifier.finish(getApplication())
    }

    fun resumeDownload() {
        if (downloadState.busy) return
        val ctx = getApplication<Application>().applicationContext
        SettingsStore.setDownloadInProgress(ctx, true)
        val toRun = pendingItems.ifEmpty {
            // Cold resume on next-launch path: rebuild from scratch + pre-filter.
            val all = buildDownloadList(ctx)
            all.filter { needsFetch(ctx, it) }
        }
        pendingItems = toRun
        downloadJob = viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                downloadState = downloadState.copy(busy = true, paused = false, total = toRun.size, done = 0, finishedMessage = null)
            }
            runDownload(toRun)
        }
    }

    fun clearDownloadCaches() {
        downloadJob?.cancel()
        downloadJob = null
        val ctx = getApplication<Application>().applicationContext
        java.io.File(ctx.filesDir, "artists").deleteRecursively()
        java.io.File(ctx.filesDir, "albums").deleteRecursively()
        java.io.File(ctx.filesDir, "lyrics").deleteRecursively()
        java.io.File(ctx.filesDir, "genres").deleteRecursively()
        pendingItems = emptyList()
        downloadState = DownloadState(finishedMessage = "cleared")
        SettingsStore.setDownloadInProgress(ctx, false)
        com.nocturne.ui.DownloadNotifier.finish(ctx)
    }

    private fun buildDownloadList(ctx: Context): List<DownloadItem> {
        val ts = tracks
        val artists = ts.map { it.artist }.filter { it.isNotBlank() && it != "Unknown artist" }.distinct()
        val albums = ts.groupBy { it.album.ifBlank { "Unknown Album" } }
            .filter { it.key != "Unknown Album" }
            .map { (album, ll) -> Triple(album, ll.first().artist, ll.any { it.albumArtUri != null }) }
        val lyrics = ts.filter { it.title.isNotBlank() && it.title != "Unknown" }
            .distinctBy { "${it.title}|${it.artist}".lowercase() }
        return artists.map { DownloadItem.Artist(it) } +
            albums.map { DownloadItem.Album(it.first, it.second, !it.third) } +
            lyrics.map { DownloadItem.Lyric(it.title, it.artist, it.album, it.durationMs) }
    }

    private fun needsFetch(ctx: Context, item: DownloadItem): Boolean = when (item) {
        is DownloadItem.Artist -> ArtistRepo.cached(ctx, item.name) == null
        is DownloadItem.Album -> AlbumRepo.cached(ctx, item.name, item.artist) == null
        is DownloadItem.Lyric -> LyricsRepo.cached(ctx, item.title, item.artist, item.durationMs) == null
    }

    private suspend fun runDownload(items: List<DownloadItem>) {
        val ctx = getApplication<Application>().applicationContext
        val gate = Semaphore(6)
        val counter = java.util.concurrent.atomic.AtomicInteger(0)
        val remaining = java.util.Collections.synchronizedList(items.toMutableList())
        try {
            coroutineScope {
                items.map { item ->
                    async(Dispatchers.IO) {
                        gate.acquire()
                        try {
                            val label = when (item) {
                                is DownloadItem.Artist -> { ArtistRepo.fetch(ctx, item.name); item.name }
                                is DownloadItem.Album -> {
                                    AlbumRepo.fetch(ctx, item.name, item.artist, needCover = item.needCover)
                                    "${item.name} — ${item.artist}"
                                }
                                is DownloadItem.Lyric -> {
                                    LyricsRepo.fetch(ctx, item.title, item.artist, item.album, item.durationMs)
                                    "${item.title} — ${item.artist}"
                                }
                            }
                            remaining.remove(item)
                            val newDone = counter.incrementAndGet()
                            withContext(Dispatchers.Main) {
                                downloadState = downloadState.copy(done = newDone, currentItem = label)
                                com.nocturne.ui.DownloadNotifier.update(ctx, newDone, items.size, label)
                            }
                        } finally { gate.release() }
                    }
                }.awaitAll()
            }
            withContext(Dispatchers.Main) {
                downloadState = downloadState.copy(busy = false, currentItem = null, finishedMessage = "done")
                com.nocturne.ui.DownloadNotifier.finish(ctx)
                SettingsStore.setDownloadInProgress(ctx, false)
            }
            pendingItems = emptyList()
            retryEnrichment()
        } catch (_: kotlinx.coroutines.CancellationException) {
            // Pause: keep `remaining` so Resume continues without re-scanning the cache.
            pendingItems = remaining.toList()
            withContext(Dispatchers.Main) {
                downloadState = downloadState.copy(busy = false)
            }
        }
    }

    override fun onCleared() {
        ProfileStore.save(getApplication(), profile)
        libraryObserver?.let {
            runCatching { getApplication<Application>().contentResolver.unregisterContentObserver(it) }
        }
        libraryObserver = null
        mediaSession.release()
        player.release()
        super.onCleared()
    }
}
