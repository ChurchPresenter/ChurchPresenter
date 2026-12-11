package org.churchpresenter.media.soundtrack

import org.churchpresenter.media.composables.SharedVlcFactory
import org.churchpresenter.media.composables.isVlcAvailable
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import java.io.File

/**
 * One audio file at a time, played with no picture: what [SoundtrackPlayer] drives.
 *
 * The only part of the soundtrack that needs a real device. [SoundtrackPlayer] calls it from one
 * thread of its own, never the event thread; a test hands the player a fake.
 */
interface AudioDeck {
    /** Opens [path], stopped at its start; false when it cannot be opened. */
    fun open(path: String): Boolean

    fun play()

    fun pause()

    fun stop()

    fun seek(positionMs: Long)

    /** Sets the volume, 0 to 100. */
    fun setVolume(percent: Int)

    /** Sends the sound to [deviceId]; blank is the system default. */
    fun setOutputDevice(deviceId: String)

    /** Where the open file is, in milliseconds. */
    val positionMs: Long

    /** How long the open file runs, in milliseconds, or 0 until the player knows. */
    val lengthMs: Long

    /** Called, on the player's own thread, when the open file plays to its end or fails. */
    var onFinished: () -> Unit

    fun release()
}

/** A new player on the run's one libVLC, or null where VLC will not load. */
private fun sharedVlcPlayer(): MediaPlayer? =
    if (isVlcAvailable) SharedVlcFactory.get().mediaPlayers().newMediaPlayer() else null

/**
 * [AudioDeck] on the run's one libVLC, its player made on the first [open].
 *
 * @param newPlayer makes the player; a parameter so a test can hand it one without VLC.
 */
internal class VlcAudioDeck(private val newPlayer: () -> MediaPlayer? = ::sharedVlcPlayer) : AudioDeck {
    private var player: MediaPlayer? = null
    private var deviceId: String = ""

    override var onFinished: () -> Unit = {}

    private fun player(): MediaPlayer? {
        player?.let { return it }
        return newPlayer()?.also { mp ->
            mp.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
                override fun finished(mediaPlayer: MediaPlayer) = onFinished()
                override fun error(mediaPlayer: MediaPlayer) = onFinished()
            })
            if (deviceId.isNotBlank()) mp.audio().setOutputDevice(null, deviceId)
            player = mp
        }
    }

    override fun open(path: String): Boolean {
        if (!File(path).isFile) return false
        val mp = player() ?: return false
        return mp.media().prepare(path)
    }

    override fun play() {
        (player ?: return).controls().play()
    }

    override fun pause() {
        (player ?: return).controls().setPause(true)
    }

    override fun stop() {
        (player ?: return).controls().stop()
    }

    override fun seek(positionMs: Long) {
        (player ?: return).controls().setTime(positionMs)
    }

    override fun setVolume(percent: Int) {
        (player ?: return).audio().setVolume(percent)
    }

    override fun setOutputDevice(deviceId: String) {
        this.deviceId = deviceId
        if (deviceId.isNotBlank()) (player ?: return).audio().setOutputDevice(null, deviceId)
    }

    override val positionMs: Long
        get() {
            val mp = player ?: return 0
            return mp.status().time().coerceAtLeast(0)
        }

    override val lengthMs: Long
        get() {
            val mp = player ?: return 0
            return mp.status().length().coerceAtLeast(0)
        }

    override fun release() {
        (player ?: return).release()
        player = null
    }
}
