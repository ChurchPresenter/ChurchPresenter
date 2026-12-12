package org.churchpresenter.slides.viewmodel

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.core.models.schedule.PictureSoundtrack
import org.churchpresenter.slides.SoundtrackOutput
import org.churchpresenter.slides.SoundtrackStatus
import org.churchpresenter.slides.data.SoundtrackStore
import java.io.File

/** The audio a picture slideshow plays (#1175), as the Pictures tab sees and changes it. */
interface PictureAudio : PictureAudioTracks, PictureAudioControls {
    /** Whether this app can play a soundtrack at all; false leaves the audio controls out. */
    val audioAvailable: Boolean

    /** The folder's soundtrack, or null for none. */
    val soundtrack: PictureSoundtrack?

    /** What the player is doing. */
    val soundtrackStatus: SoundtrackStatus

    /** Each track's length in whole seconds, once read. */
    val trackSeconds: Map<String, Int>

    /** The soundtrack's tracks whose file is not there. */
    val missingTracks: List<String>

    /** The whole soundtrack's length in seconds, or null while a track's is unknown. */
    val audioSeconds: Int?

    /** The seconds each picture shows: the interval, or the audio shared over the pictures with Fit to audio. */
    val effectiveInterval: Float
}

/** The soundtrack's tracks: adding, replacing, reordering, finding and removing them. */
interface PictureAudioTracks {
    /** Adds [paths] at the end, making the soundtrack when there is none. */
    fun addTracks(paths: List<String>)

    /** Replaces every track with [paths], keeping the settings. */
    fun replaceTracks(paths: List<String>)

    /** Takes [path] out; the last one taken out removes the audio. */
    fun removeTrack(path: String)

    fun moveTrack(from: Int, to: Int)

    /** Points the track at [oldPath] at [newPath] instead: Locate file. */
    fun relocateTrack(oldPath: String, newPath: String)

    /** Stops the audio and takes it off the folder. */
    fun removeAudio()
}

/** How the soundtrack plays: on its own, its volume, its fade, its timing and its loop. */
interface PictureAudioControls {
    /** Plays or pauses the audio on its own, leaving the pictures as they are. */
    fun toggleAudioOnly()

    fun nextTrack()

    fun seekAudio(positionMs: Long)

    fun setAudioVolume(volume: Float)

    fun toggleAudioMute()

    fun setAudioFade(fadeMs: Int)

    /** Fit to audio on, or the fixed interval. */
    fun setFitToAudio(fit: Boolean)

    fun toggleLoopAudio()

    /** Fades the audio out and stops it: something else went live, or the screen was cleared. */
    fun fadeOutAudio()
}

/**
 * The slideshow's soundtrack: kept per folder in [store], played through [output], following the
 * slideshow through [SlideshowListener].
 *
 * With [output] null (no player in this app) the soundtrack is still loaded and kept, so a row
 * passing through keeps its audio, but nothing plays.
 */
internal class PictureSoundtrackPart(
    private val state: PicturesState,
    private val output: SoundtrackOutput?,
    private val store: SoundtrackStore,
    private val scope: CoroutineScope,
    private val mainDispatcher: CoroutineDispatcher,
) : PictureAudio, SlideshowListener {

    override val audioAvailable: Boolean get() = output != null

    override val soundtrack: PictureSoundtrack? get() = state.soundtrack.value

    override val soundtrackStatus: SoundtrackStatus get() = output?.status?.value ?: SoundtrackStatus()

    override val trackSeconds: Map<String, Int> get() = state.trackSeconds

    override val missingTracks: List<String> get() = state.missingTracks.value

    override val audioSeconds: Int?
        get() {
            val st = soundtrack ?: return null
            val missing = missingTracks.toSet()
            val present = st.tracks.filter { it !in missing }
            if (present.isEmpty()) return null
            return present.sumOf { state.trackSeconds[it] ?: return null }
        }

    override val effectiveInterval: Float
        get() {
            val fixed = state.autoScrollInterval.value
            if (soundtrack?.fitToAudio != true || output == null) return fixed
            val total = audioSeconds ?: return fixed
            val visible = state.images.size - state.hiddenIndexes().size
            return if (visible > 0 && total > 0) total.toFloat() / visible else fixed
        }

    /** Takes [given], or what [folder] last had, as the soundtrack; a different one stops the old. */
    fun loadFor(folder: File, given: PictureSoundtrack?) {
        use(given ?: store.soundtrack(folder.absolutePath), save = false)
    }

    /** Drops the soundtrack without forgetting it for the folder: a mirrored folder plays none. */
    fun clear() {
        use(null, save = false)
    }

    /** The slideshow's Loop changed: with Fit to audio the audio loops with the pictures. */
    fun loopChanged() {
        soundtrack?.let { output?.setLoop(loopFor(it)) }
    }

    override fun addTracks(paths: List<String>) {
        val st = soundtrack ?: PictureSoundtrack()
        update(st.copy(tracks = (st.tracks + paths).distinct()))
    }

    override fun replaceTracks(paths: List<String>) {
        val st = soundtrack ?: PictureSoundtrack()
        update(st.copy(tracks = paths.distinct()))
    }

    override fun removeTrack(path: String) {
        val st = soundtrack ?: return
        // The playing track stays: taking it out from under the room is not a click away.
        if (soundtrackStatus.playing && soundtrackStatus.currentTrack == path) return
        update(st.copy(tracks = st.tracks - path))
    }

    override fun moveTrack(from: Int, to: Int) {
        val st = soundtrack ?: return
        if (from !in st.tracks.indices || to !in st.tracks.indices || from == to) return
        val tracks = st.tracks.toMutableList().apply { add(to, removeAt(from)) }
        update(st.copy(tracks = tracks))
    }

    override fun relocateTrack(oldPath: String, newPath: String) {
        val st = soundtrack ?: return
        update(st.copy(tracks = st.tracks.map { if (it == oldPath) newPath else it }.distinct()))
    }

    override fun removeAudio() {
        // Faded out, not cut: the player keeps the list until the fade ends, and nothing here
        // asks it to play again with no soundtrack.
        output?.stop(soundtrack?.fadeMs ?: 0)
        use(null, save = true, reload = false)
    }

    override fun toggleAudioOnly() {
        val st = soundtrack ?: return
        if (soundtrackStatus.playing && !soundtrackStatus.fading) output?.pause(st.fadeMs) else output?.play(st.fadeMs)
    }

    override fun nextTrack() {
        output?.nextTrack()
    }

    override fun seekAudio(positionMs: Long) {
        output?.seek(positionMs)
    }

    override fun setAudioVolume(volume: Float) {
        soundtrack?.let { update(it.copy(volume = volume.coerceIn(0f, 1f))) }
    }

    override fun toggleAudioMute() {
        soundtrack?.let { update(it.copy(muted = !it.muted)) }
    }

    override fun setAudioFade(fadeMs: Int) {
        soundtrack?.let { update(it.copy(fadeMs = fadeMs.coerceAtLeast(0))) }
    }

    override fun setFitToAudio(fit: Boolean) {
        soundtrack?.let { update(it.copy(fitToAudio = fit)) }
    }

    override fun toggleLoopAudio() {
        soundtrack?.let { update(it.copy(loopAudio = !it.loopAudio)) }
    }

    override fun fadeOutAudio() {
        val st = soundtrack ?: return
        if (soundtrackStatus.playing) output?.stop(st.fadeMs)
    }

    // ── The slideshow, which the audio follows ────────────────────────────

    override fun started() {
        val st = soundtrack ?: return
        output?.play(st.fadeMs)
    }

    override fun paused() {
        val st = soundtrack ?: return
        output?.pause(st.fadeMs)
    }

    override fun ended() {
        val st = soundtrack ?: return
        output?.stop(st.fadeMs)
    }

    override fun wrapped() {
        // With Fit to audio the pictures were spread across the audio, so a new pass of the
        // pictures starts the audio again with them, keeping the two together.
        if (soundtrack?.fitToAudio == true && state.isPlaying.value) output?.restart()
    }

    /**
     * The operator changed the soundtrack. Music that was playing goes on: with the playing track
     * still in the list it never stopped, and a new list starts from its first track.
     */
    private fun update(next: PictureSoundtrack) {
        val wasPlaying = soundtrackStatus.playing && !soundtrackStatus.fading
        val st = next.takeIf { it.tracks.isNotEmpty() }
        use(st, save = true)
        if (wasPlaying && st != null) output?.play(st.fadeMs)
    }

    private fun use(next: PictureSoundtrack?, save: Boolean, reload: Boolean = true) {
        val st = next?.takeIf { it.tracks.isNotEmpty() }
        state.soundtrack.value = st
        if (reload) output?.load(st?.tracks.orEmpty())
        if (st != null) {
            output?.setVolume(st.volume)
            output?.setMuted(st.muted)
            output?.setLoop(loopFor(st))
        }
        val folder = state.selectedFolder.value?.absolutePath
        scope.launch {
            if (save && folder != null) store.set(folder, st)
            readFiles(st)
        }
    }

    /** Which tracks are missing, and how long the others run; read off the event thread. */
    private suspend fun readFiles(st: PictureSoundtrack?) {
        val tracks = st?.tracks.orEmpty()
        val missing = tracks.filterNot { File(it).isFile }
        val known = withContext(mainDispatcher) { state.trackSeconds.keys.toSet() }
        val seconds = tracks.filter { it !in missing && it !in known }
            .mapNotNull { path -> output?.trackSeconds(path)?.let { path to it } }
        withContext(mainDispatcher) {
            // Still the soundtrack it was read for: a quicker change since then wins.
            if (state.soundtrack.value?.tracks.orEmpty() != tracks) return@withContext
            state.missingTracks.value = missing
            state.trackSeconds.putAll(seconds)
        }
    }

    private fun loopFor(st: PictureSoundtrack): Boolean = if (st.fitToAudio) state.isLooping.value else st.loopAudio
}
