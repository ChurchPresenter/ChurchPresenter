package org.churchpresenter.media.soundtrack

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.churchpresenter.media.utils.mediaDurationSeconds
import org.churchpresenter.slides.SoundtrackOutput
import org.churchpresenter.slides.SoundtrackStatus
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/** How often a fade changes the volume, in milliseconds. */
internal const val FADE_STEP_MS = 40L

/** How often the position is read while playing, in milliseconds. */
internal const val POSITION_POLL_MS = 250L

private const val FULL_VOLUME_PERCENT = 100

/**
 * The picture slideshow's soundtrack (#1175): a track list played through one [AudioDeck], with
 * fades, a loop and its own volume.
 *
 * Every call on the deck runs on [deckDispatcher], one thread of the player's own, so the event
 * thread never waits on VLC and no two calls cross; [status] is written on [mainDispatcher], where
 * Compose reads it. Made once by the app and closed with it, not by a composition, so the music
 * plays on whichever tab is showing.
 *
 * @param deck the device, a fake in tests.
 * @param probeSeconds how long a file runs, for [trackSeconds]; ffmpeg in the app.
 */
class SoundtrackPlayer internal constructor(
    private val deck: AudioDeck,
    private val deckDispatcher: CoroutineDispatcher,
    private val mainDispatcher: CoroutineDispatcher,
    private val probeSeconds: (String) -> Int? = { mediaDurationSeconds(it) },
    private val onClose: () -> Unit = {},
) : SoundtrackOutput {

    private val scope = CoroutineScope(deckDispatcher + SupervisorJob())
    private val _status: MutableState<SoundtrackStatus> = mutableStateOf(SoundtrackStatus())
    override val status: State<SoundtrackStatus> get() = _status

    // Read and written on deckDispatcher only.
    private var tracks: List<String> = emptyList()
    private var index = 0
    private var opened: String? = null
    private var playing = false
    private var loop = true
    private var volume = 1f
    private var muted = false
    private var fadeFactor = 1f
    private var fadingOut = false
    private var failed: Set<String> = emptySet()
    private var fadeJob: Job? = null
    private var pollJob: Job? = null

    init {
        deck.onFinished = { scope.launch { trackEnded() } }
    }

    override fun load(tracks: List<String>) {
        scope.launch {
            val current = opened
            this@SoundtrackPlayer.tracks = tracks
            failed = failed intersect tracks.toSet()
            if (current != null && current in tracks) {
                index = tracks.indexOf(current)
            } else {
                halt()
            }
            publish()
        }
    }

    override fun play(fadeMs: Int) {
        scope.launch {
            if (tracks.isEmpty()) return@launch
            fadeJob?.cancel()
            fadingOut = false
            if (opened == null && !openFrom(index)) {
                // Nothing in the list would open: say which, rather than sit silent.
                publish()
                return@launch
            }
            if (!playing) fadeFactor = if (fadeMs > 0) 0f else 1f
            applyVolume()
            deck.play()
            playing = true
            startPolling()
            fadeJob = launch { ramp(target = 1f, fadeMs) }
            publish()
        }
    }

    override fun pause(fadeMs: Int) {
        scope.launch {
            if (!playing) return@launch
            fadeOutThen(fadeMs) {
                deck.pause()
                playing = false
                pollJob?.cancel()
            }
        }
    }

    override fun stop(fadeMs: Int) {
        scope.launch {
            if (!playing) {
                halt()
                publish()
                return@launch
            }
            fadeOutThen(fadeMs) { halt() }
        }
    }

    override fun restart() {
        scope.launch {
            if (tracks.isEmpty()) return@launch
            if (openFrom(0) && playing) deck.play()
            publish()
        }
    }

    override fun nextTrack() {
        scope.launch {
            if (tracks.isEmpty()) return@launch
            if (openFrom((index + 1) % tracks.size) && playing) deck.play()
            publish()
        }
    }

    override fun seek(positionMs: Long) {
        scope.launch {
            if (opened == null) return@launch
            deck.seek(positionMs)
            publish(positionMs = positionMs)
        }
    }

    override fun setVolume(volume: Float) {
        scope.launch {
            this@SoundtrackPlayer.volume = volume.coerceIn(0f, 1f)
            applyVolume()
        }
    }

    override fun setMuted(muted: Boolean) {
        scope.launch {
            this@SoundtrackPlayer.muted = muted
            applyVolume()
        }
    }

    override fun setLoop(loop: Boolean) {
        scope.launch { this@SoundtrackPlayer.loop = loop }
    }

    override fun trackSeconds(path: String): Int? = probeSeconds(path)

    /** Sends the sound to [deviceId], the media settings' audio output; blank is the system default. */
    fun setOutputDevice(deviceId: String) {
        scope.launch { deck.setOutputDevice(deviceId) }
    }

    /** Stops and lets go of the device, for good. */
    fun close() {
        scope.cancel()
        CoroutineScope(deckDispatcher).launch {
            deck.release()
            onClose()
        }
    }

    /** The open track played to its end: the next one, round to the first with [loop], else stop. */
    private fun trackEnded() {
        if (!playing || tracks.isEmpty()) return
        val next = index + 1
        if (next >= tracks.size && !loop) {
            halt()
        } else if (openFrom(next % tracks.size)) {
            deck.play()
        } else {
            halt()
        }
        publish()
    }

    /**
     * Opens the first track that will open, from [start] on round the list; false when none will.
     * One that will not is remembered in [SoundtrackStatus.failedTracks] and passed over.
     */
    private fun openFrom(start: Int): Boolean {
        repeat(tracks.size) { step ->
            val i = (start + step) % tracks.size
            val path = tracks[i]
            if (deck.open(path)) {
                index = i
                opened = path
                applyVolume()
                return true
            }
            failed = failed + path
        }
        opened = null
        return false
    }

    /** Stops on the first track's start, with no fade. */
    private fun halt() {
        fadeJob?.cancel()
        pollJob?.cancel()
        deck.stop()
        playing = false
        opened = null
        index = 0
        fadeFactor = 1f
        fadingOut = false
    }

    /** Fades to silence over [fadeMs], then does [then]; a [play] in the meantime cancels both. */
    private fun fadeOutThen(fadeMs: Int, then: () -> Unit) {
        fadeJob?.cancel()
        fadingOut = true
        publish()
        fadeJob = scope.launch {
            ramp(target = 0f, fadeMs)
            fadingOut = false
            then()
            fadeFactor = 1f
            publish()
        }
    }

    private suspend fun ramp(target: Float, fadeMs: Int) {
        val steps = (fadeMs / FADE_STEP_MS).toInt().coerceAtLeast(1)
        val from = fadeFactor
        for (step in 1..steps) {
            if (fadeMs > 0) delay(FADE_STEP_MS)
            fadeFactor = from + (target - from) * step / steps
            applyVolume()
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive && playing) {
                // VLC can reset the volume when its audio output starts, so it is sent again here.
                applyVolume()
                publish()
                delay(POSITION_POLL_MS)
            }
        }
    }

    private fun applyVolume() {
        val level = if (muted) 0f else volume
        deck.setVolume((level * fadeFactor * FULL_VOLUME_PERCENT).roundToInt())
    }

    private fun publish(positionMs: Long? = null) {
        val next = SoundtrackStatus(
            tracks = tracks,
            trackIndex = index,
            playing = playing,
            positionMs = positionMs ?: if (opened == null) 0 else deck.positionMs,
            durationMs = if (opened == null) 0 else deck.lengthMs,
            fading = fadingOut,
            failedTracks = failed,
        )
        CoroutineScope(mainDispatcher).launch { _status.value = next }
    }

    companion object {
        /** The app's player: VLC on a thread of its own, its status on the Swing event thread. */
        fun create(): SoundtrackPlayer {
            val executor = Executors.newSingleThreadExecutor { task ->
                Thread(task, "soundtrack").apply { isDaemon = true }
            }
            return SoundtrackPlayer(
                deck = VlcAudioDeck(),
                deckDispatcher = executor.asCoroutineDispatcher(),
                mainDispatcher = Dispatchers.Main,
                onClose = executor::shutdown,
            )
        }
    }
}
