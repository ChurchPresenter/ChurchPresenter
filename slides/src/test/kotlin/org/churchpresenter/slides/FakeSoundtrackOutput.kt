package org.churchpresenter.slides

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf

/**
 * A soundtrack player that records what it was told and answers at once, as the real one would
 * once its fades ended: play plays, pause and stop stop, load keeps the playing track when it can.
 *
 * @param seconds each track's length, for [trackSeconds]; a track not listed is unreadable.
 */
class FakeSoundtrackOutput(private val seconds: Map<String, Int> = emptyMap()) : SoundtrackOutput {
    /** Every call, as `name` or `name arg`, in order. */
    val calls = mutableListOf<String>()
    var lastVolume = -1f
    var lastMuted: Boolean? = null
    var lastLoop: Boolean? = null

    val state: MutableState<SoundtrackStatus> = mutableStateOf(SoundtrackStatus())
    override val status: State<SoundtrackStatus> get() = state

    private fun record(call: String) = synchronized(calls) { calls += call }

    /** The calls made so far that start with [prefix]. */
    fun callsStarting(prefix: String): List<String> = synchronized(calls) { calls.filter { it.startsWith(prefix) } }

    override fun load(tracks: List<String>) {
        record("load ${tracks.joinToString(",")}")
        val current = state.value.currentTrack
        state.value = if (current != null && current in tracks) {
            state.value.copy(tracks = tracks, trackIndex = tracks.indexOf(current))
        } else {
            SoundtrackStatus(tracks = tracks)
        }
    }

    override fun play(fadeMs: Int) {
        record("play $fadeMs")
        if (state.value.tracks.isNotEmpty()) state.value = state.value.copy(playing = true, fading = false)
    }

    override fun pause(fadeMs: Int) {
        record("pause $fadeMs")
        state.value = state.value.copy(playing = false)
    }

    override fun stop(fadeMs: Int) {
        record("stop $fadeMs")
        state.value = state.value.copy(playing = false, trackIndex = 0, positionMs = 0)
    }

    override fun restart() {
        record("restart")
        state.value = state.value.copy(trackIndex = 0, positionMs = 0)
    }

    override fun nextTrack() {
        record("next")
        val size = state.value.tracks.size
        if (size > 0) state.value = state.value.copy(trackIndex = (state.value.trackIndex + 1) % size)
    }

    override fun seek(positionMs: Long) {
        record("seek $positionMs")
        state.value = state.value.copy(positionMs = positionMs)
    }

    override fun setVolume(volume: Float) {
        lastVolume = volume
    }

    override fun setMuted(muted: Boolean) {
        lastMuted = muted
    }

    override fun setLoop(loop: Boolean) {
        lastLoop = loop
    }

    override fun trackSeconds(path: String): Int? = seconds[path]
}
