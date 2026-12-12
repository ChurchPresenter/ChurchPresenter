package org.churchpresenter.slides

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State

/**
 * What the soundtrack player is doing, for the Pictures tab's audio strip to draw.
 *
 * @param tracks the list the player holds, in playing order.
 * @param trackIndex the track it is on, or would start from.
 * @param playing whether it is playing (a fade out still counts until it ends).
 * @param positionMs where it is in the current track.
 * @param durationMs the current track's length, 0 until the player knows it.
 * @param fading whether a fade out is running.
 * @param failedTracks the tracks the player could not open, passed over when it reached them.
 */
@Immutable
data class SoundtrackStatus(
    val tracks: List<String> = emptyList(),
    val trackIndex: Int = 0,
    val playing: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val fading: Boolean = false,
    val failedTracks: Set<String> = emptySet(),
) {
    /** The path of the track the player is on, or null with none loaded. */
    val currentTrack: String? get() = tracks.getOrNull(trackIndex)
}

/**
 * The audio player a picture slideshow plays its soundtrack through (#1175).
 *
 * A player of its own, not the Media tab's: the slideshow's music and a clip opened there are
 * separate things, and the app fades this one out when anything else goes live. `:media-engine`'s
 * `SoundtrackPlayer` is the one implementation; the Pictures tab takes this rather than the player
 * so the module stays off VLC, and a test hands it `FakeSoundtrackOutput`.
 */
interface SoundtrackOutput : SoundtrackTransport {
    /** What the player is doing; changes on the main thread. */
    val status: State<SoundtrackStatus>

    /** Sets the volume, 0 to 1. */
    fun setVolume(volume: Float)

    /** Mutes or unmutes; muted keeps playing, silently. */
    fun setMuted(muted: Boolean)

    /** Whether the list starts again after its last track; otherwise it stops there. */
    fun setLoop(loop: Boolean)

    /** How long the audio file at [path] runs, in whole seconds, or null when it cannot be read. Blocks. */
    fun trackSeconds(path: String): Int?
}

/** Moving through the soundtrack: what it holds, and playing, pausing and stopping it. */
interface SoundtrackTransport {
    /**
     * Gives the player [tracks]. When the track it is playing is still in the list it carries on
     * with it (a reorder, an added or removed track); otherwise it stops and waits on the first.
     * An empty list unloads it.
     */
    fun load(tracks: List<String>)

    /** Plays, or resumes where it paused, fading in over [fadeMs]. */
    fun play(fadeMs: Int)

    /** Pauses where it is, after fading out over [fadeMs]. */
    fun pause(fadeMs: Int)

    /** Fades out over [fadeMs], then stops and goes back to the start of the first track. */
    fun stop(fadeMs: Int)

    /** Jumps to the start of the first track, playing on if it was playing. */
    fun restart()

    /** Moves to the next track, wrapping round after the last. */
    fun nextTrack()

    /** Moves to [positionMs] in the current track. */
    fun seek(positionMs: Long)
}
