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
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.nocturne.audio.DspAudioProcessor
import com.nocturne.audio.DspSettings
import com.nocturne.audio.EqBand
import com.nocturne.data.Library
import com.nocturne.data.LyricLine
import com.nocturne.data.LyricsRepo
import com.nocturne.data.LyricsState
import com.nocturne.data.SettingsStore
import com.nocturne.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@UnstableApi
class PlayerViewModel(app: Application) : AndroidViewModel(app) {
    private val dsp = DspAudioProcessor()
    val player: ExoPlayer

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
    private var lyricsJob: Job? = null
    private var lastLyricsUri: Uri? = null

    val current: Track? get() = queue.getOrNull(currentIndex)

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
        player = ExoPlayer.Builder(ctx, renderers)
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentIndex = player.currentMediaItemIndex
                durationMs = player.duration.coerceAtLeast(0)
                // Don't refetch lyrics when the same track loops (REPEAT_MODE_ONE).
                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) refreshLyrics()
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
        })
        dspSettings = SettingsStore.load(ctx)
        dsp.setSettings(dspSettings)

        viewModelScope.launch {
            while (true) {
                positionMs = player.currentPosition.coerceAtLeast(0)
                if (durationMs <= 0) durationMs = player.duration.coerceAtLeast(0)
                delay(250)
            }
        }
    }

    fun loadLibrary() {
        tracks = Library.query(getApplication())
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
            val res = withContext(Dispatchers.IO) { LyricsRepo.fetch(t.title, t.artist, t.album, dur) }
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
    fun seekTo(ms: Long) = player.seekTo(ms)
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

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}
