package org.churchpresenter.media.composables

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import org.churchpresenter.media.viewmodel.MediaViewModel
import uk.co.caprica.vlcj.player.base.MediaPlayer
import java.io.File
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/** What VLC is asked to open: a file that exists by its absolute path, anything else as given. */
internal fun mediaResourceLocator(url: String): String = try {
    val f = File(url)
    if (f.exists()) f.absolutePath else url
} catch (_: Exception) { url }

/** The view model's volume, as the percentage VLC takes. */
internal fun MediaPlayer.applyVolume(volume: Float) {
    audio().setVolume((volume * VOLUME_PERCENT_SCALE).toInt())
}

/**
 * Puts the mute and the volume back once VLC's sound output has started.
 *
 * VLC makes that output a few milliseconds into every clip and it begins unmuted at full volume,
 * whatever was set before, so a clip that only loads was heard for a moment. [reported] is the
 * volume VLC said it has; below zero is "no output yet".
 */
internal fun MediaPlayer.restoreSound(reported: Float, viewModel: MediaViewModel) {
    if (reported < 0f) return
    val wanted = (viewModel.effectiveVolume * VOLUME_PERCENT_SCALE).toInt()
    if ((reported * VOLUME_PERCENT_SCALE).roundToInt() != wanted) audio().setVolume(wanted)
    // Last: setting the volume can lift the mute.
    audio().setMute(!viewModel.isPlaying)
}

/**
 * One play or pause command.
 *
 * Playing lifts the mute the load set for the first-frame grace window — the audio device itself
 * has been live since load, so this is not the first time it's asked to exist.
 */
internal fun MediaPlayer.applyPlaying(playing: Boolean, audioEnabled: Boolean) {
    if (playing) {
        if (audioEnabled) audio().setMute(false)
        controls().play()
    } else {
        if (audioEnabled) audio().setMute(true)
        controls().pause()
    }
}

/** Ends the load's grace window: paused at the start, unless playback was asked for meanwhile. */
internal fun MediaPlayer.pauseAtStart(viewModel: MediaViewModel) {
    if (viewModel.isPlaying) return
    controls().pause()
    controls().setTime(0)
}

/** One poll of the position and, as a fallback, the length (in case lengthChanged fired too early). */
internal fun pollPlayback(mp: MediaPlayer, viewModel: MediaViewModel) {
    if (!mp.status().isPlaying) return
    viewModel.position.setCurrentPosition(mp.status().time())
    if (viewModel.duration == 0L) {
        val len = mp.status().length()
        if (len > 0) viewModel.position.setDuration(len)
    }
}

/**
 * Stops the player and lets it go: the gate first, so anything already queued sees the player as
 * gone, then the grace timer, then [release] for whatever owns the native handle.
 *
 * VLC's stop waits for its decoder threads, a few hundred milliseconds on the event thread. A
 * player that draws through callbacks rather than into a native window can be stopped on
 * [stopOn] instead -- [PlayerReleaseThread] -- so leaving it does not freeze the UI. One drawing
 * into a window must not: the window can be gone before VLC stops drawing into it.
 */
internal fun stopAndRelease(
    gate: PlayerReleaseGate,
    pauseTimer: MutableState<javax.swing.Timer?>,
    mp: MediaPlayer,
    release: () -> Unit,
    stopOn: (Runnable) -> Unit = Runnable::run,
) {
    gate.release()
    pauseTimer.value?.stop()
    stopOn(
        Runnable {
            try {
                mp.controls().stop()
                release()
            } catch (_: Throwable) { /* Teardown: there is nothing left to do with it. */ }
        },
    )
}

/**
 * Runs [block] on [on] -- [PlayerReleaseThread] -- behind whatever is queued there, and waits for it
 * without holding the caller's thread. A callback player's stop goes through here so it can never
 * run after, or beside, that player's release on the same thread.
 */
internal suspend fun awaitOnPlayerThread(on: (Runnable) -> Unit = PlayerReleaseThread, block: () -> Unit) =
    suspendCancellableCoroutine { done ->
        on(
            Runnable {
                try {
                    block()
                } catch (_: Throwable) { /* The caller only needs to know the player thread has finished. */ }
                done.resume(Unit)
            },
        )
    }

/**
 * The one thread VLC calls that can block run on, in the order they were asked for: opening, playing
 * and pausing any player, and stopping and releasing a callback player.
 */
internal object PlayerReleaseThread : (Runnable) -> Unit {
    private val executor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "vlc-release").apply { isDaemon = true }
    }

    override fun invoke(task: Runnable) {
        executor.execute(task)
    }
}

/** Sends the sound to [audioDeviceId]; blank leaves VLC on the system default. */
@Composable
internal fun AudioOutputDevice(mp: MediaPlayer, audioDeviceId: String) {
    LaunchedEffect(audioDeviceId) {
        if (audioDeviceId.isNotBlank()) {
            mp.audio().setOutputDevice(null, audioDeviceId)
        }
    }
}

/**
 * Keeps the player in step with the view model: play/pause, volume, seeks, and the position the
 * transport shows.
 */
@Composable
internal fun PlaybackSync(
    viewModel: MediaViewModel,
    mp: MediaPlayer,
    gate: PlayerReleaseGate,
    audioEnabled: Boolean,
    commandOn: (Runnable) -> Unit = PlayerReleaseThread,
) {
    // We always send the command unconditionally: mp.status().isPlaying() can return a stale
    // value on the EDT (VLC may be buffering/transitioning) and guard-skipping the call is what
    // causes the button to get stuck. libvlc play/pause on an already-playing/paused player
    // is a documented no-op, so this is safe.
    // Behind the gate: the queued call can run after this composable was disposed and the player
    // released, and pausing a released player is a native invalid memory access.
    // On [commandOn], not the event thread: VLC can take seconds to answer either one.
    LaunchedEffect(viewModel.isPlaying) {
        commandOn(Runnable { gate.ifLive { mp.applyPlaying(viewModel.isPlaying, audioEnabled) } })
    }

    LaunchedEffect(viewModel.effectiveVolume) {
        if (audioEnabled) mp.applyVolume(viewModel.effectiveVolume)
    }

    LaunchedEffect(viewModel.seekVersion) {
        if (viewModel.currentPosition >= 0) {
            mp.controls().setTime(viewModel.currentPosition)
        }
    }

    if (audioEnabled) {
        LaunchedEffect(viewModel.mediaUrl) {
            while (isActive) {
                delay(STATE_SETTLE_MS)
                pollPlayback(mp, viewModel)
            }
        }
    }
}
