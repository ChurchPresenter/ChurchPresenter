package org.churchpresenter.canvas

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.media.composables.isVlcAvailable
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.media.TrackType
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat
import java.awt.image.BufferedImage
import java.awt.image.DataBufferInt
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** How often the shared conversion loop looks for a new decoded frame — about 60fps. */
private const val VIDEO_POLL_MS = 16L

/** Let the video surface attach before asking the player to play. */
private const val PLAYER_SETTLE_MS = 100L

private const val VOLUME_PERCENT_SCALE = 100
private const val BYTES_PER_PIXEL = 4

// libvlc media options, written out per branch rather than spread from a list: play() is a Java
// vararg, so a spread copies the array on every call.
private const val VLC_OPT_TIGHT_CLOCK = ":clock-jitter=0"
private const val VLC_OPT_LOOP = ":input-repeat=65535"

// Software decoding, as VideoPlayer forces it and for the same reason: on macOS libvlc's hardware
// path hands the callback surface CVPX buffers it cannot read, and the layer stays grey while the
// sound plays on -- an iPhone HEVC .MOV is the file that shows it every time.
private const val VLC_OPT_SOFTWARE_CODEC = ":codec=avcodec"
private const val VLC_OPT_FAST_DECODE = ":avcodec-fast"

/**
 * Which decode two layers must agree on to share one.
 *
 * Volume is deliberately **not** part of it. Two layers of one file at different volumes are still
 * one decode — the picture is identical and only the audio differs — and keying on it would both
 * decode the file twice and restart playback on every drag of a volume slider.
 */
data class SceneVideoSpec(val filePath: String, val loop: Boolean)

/**
 * One decoded video, however many layers are drawing it.
 *
 * [frameVersion] is bumped by the decoder each time it writes a new picture into [frame]; the cache
 * polls it rather than being pushed, so conversion happens on the cache's own coroutine and never
 * on the decoder's render thread — blocking that stalls the audio pipeline.
 */
internal interface SceneVideoHandle {
    val frameVersion: Long
    val frame: BufferedImage?
    fun setVolume(percent: Int)
    fun close()
}

/**
 * One decode per video file, however many layers draw it.
 *
 * The third of the canvas's shared caches, and the one that costs the most. A video layer is
 * composed once in the canvas editor, once in each sidebar live preview and once on each presenter
 * output, and every one of those instances used to build **its own** `MediaPlayerFactory`, its own
 * player and its own conversion loop — decoding the same file at full source resolution that many
 * times over, and converting every frame to an `ImageBitmap` per instance at 60fps.
 *
 * It also played the audio that many times. Nothing mixed those streams; they simply overlapped.
 *
 * Reference counted like [SharedCameraFrameCache] and [NdiFrameCache]: the first layer to want a
 * file starts the decode, the last one to let go stops it.
 *
 * [openPlayer] is the seam — a test supplies one that hands back frames without libvlc, which is
 * not present in the test JVM. A constructor parameter, not the ad-hoc mutable `internal var` on a
 * singleton that AGENT.md rules out.
 */
open class SceneVideoCache internal constructor(
    private val openPlayer: (SceneVideoSpec) -> SceneVideoHandle?,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val entries = mutableMapOf<SceneVideoSpec, CacheEntry>()

    private class CacheEntry {
        val frame = MutableStateFlow<ImageBitmap?>(null)
        var refCount = 0
        var job: Job? = null
        var handle: SceneVideoHandle? = null

        /**
         * The volume the layers want, held whether or not a player exists yet.
         *
         * Opening is asynchronous, so the first `acquire` almost always names its volume before
         * there is anything to set it on. Without somewhere to keep it that setting was simply
         * dropped and the file played at the decoder's default — the source's own volume never
         * reached it.
         */
        var volumePercent = VOLUME_PERCENT_SCALE
    }

    /**
     * Frames for [spec], starting the decode on the first caller and sharing it afterwards.
     *
     * Every acquire must be matched by a [release], from the same `DisposableEffect` that made it.
     */
    @Synchronized
    fun acquire(spec: SceneVideoSpec, volume: Float): StateFlow<ImageBitmap?> {
        val entry = entries.getOrPut(spec) { CacheEntry() }
        ResourceCensus.record(SharedResource.VIDEO_DECODE, entries.size)
        entry.refCount++
        if (entry.refCount == 1) {
            entry.job = scope.launch { play(spec, entry) }
        }
        setVolume(spec, volume)
        return entry.frame
    }

    /**
     * Sets the volume of an already-playing file.
     *
     * Separate from [acquire] because volume is not part of the key: a slider drag changes this
     * without disturbing the decode. Last writer wins, which is what two layers of one file at
     * different volumes get — they share the one audio stream, as they share the one picture.
     */
    @Synchronized
    fun setVolume(spec: SceneVideoSpec, volume: Float) {
        val entry = entries[spec] ?: return
        entry.volumePercent = (volume * VOLUME_PERCENT_SCALE).toInt()
        entry.handle?.setVolume(entry.volumePercent)
    }

    /** Lets go of [spec]. The decode stops when the last layer does. */
    @Synchronized
    fun release(spec: SceneVideoSpec) {
        val entry = entries[spec] ?: return
        entry.refCount--
        if (entry.refCount > 0) return
        entry.job?.cancel()
        entry.job = null
        entry.frame.value = null
        entries.remove(spec)
    }

    /** How many decodes are running — how a test sees the sharing, and the release. */
    @get:Synchronized
    internal val liveDecodeCount: Int get() = entries.size

    private suspend fun play(spec: SceneVideoSpec, entry: CacheEntry) {
        // NonCancellable around the *open*, not just the close. The last layer can let go while the
        // player is still being built — a scene switched quickly, a composition mounted and
        // unmounted — and a cancellable open throws out of here with the player already alive and
        // nothing holding it, leaking the native decoder for the life of the app. Opening
        // uninterruptibly means cancellation lands on the line below instead, where the `finally`
        // can close what was built.
        val handle = withContext(NonCancellable + Dispatchers.IO) { openPlayer(spec) } ?: return
        synchronized(this) {
            entry.handle = handle
            // Whatever the layers asked for while this was opening.
            handle.setVolume(entry.volumePercent)
        }
        try {
            convertFrames(handle, entry)
        } catch (_: CancellationException) {
            // Ordinary teardown — the last layer let go.
        } finally {
            synchronized(this) { entry.handle = null }
            // NonCancellable: the ordinary way out of here is cancellation, and a plain
            // `withContext` in a cancelled coroutine throws instead of running — which would leak
            // the player and its native decoder for the life of the app.
            withContext(NonCancellable + Dispatchers.IO) { handle.close() }
        }
    }

    /** Publishes each newly decoded picture, converting on this coroutine and not the decoder's. */
    private suspend fun convertFrames(handle: SceneVideoHandle, entry: CacheEntry) {
        var lastVersion = -1L
        while (currentCoroutineContext().isActive) {
            val version = handle.frameVersion
            if (version != lastVersion) {
                lastVersion = version
                handle.frame?.let { entry.frame.value = it.toComposeImageBitmap() }
            }
            delay(VIDEO_POLL_MS)
        }
    }
}

/**
 * A factory and a player from it, or null when either could not be built.
 *
 * Its own function so [openVlcSceneVideo] has one failure path rather than three: a factory that
 * cannot be created is reported, and a player that cannot be created releases the factory it came
 * from rather than leaking it.
 */
@Suppress("TooGenericExceptionCaught")
private fun newVlcPlayer(): Pair<MediaPlayerFactory, EmbeddedMediaPlayer>? {
    val factory = try {
        MediaPlayerFactory("--no-video-title-show")
    } catch (t: Throwable) {
        CrashReporter.reportException(t, "SceneVideoCache: VLC MediaPlayerFactory init failed")
        null
    } ?: return null

    val player = try {
        factory.mediaPlayers().newEmbeddedMediaPlayer()
    } catch (_: Throwable) {
        try { factory.release() } catch (_: Throwable) {
            // The player already failed to start; this only frees what it can.
        }
        null
    } ?: return null

    return factory to player
}

/**
 * A libvlc player behind [SceneVideoHandle], or null when one could not be built.
 *
 * The render callback writes straight into the `BufferedImage`'s own int array and bumps the
 * version — no allocation, no conversion, nothing that can block the decoder.
 */
@Suppress("TooGenericExceptionCaught")
internal fun openVlcSceneVideo(spec: SceneVideoSpec): SceneVideoHandle? {
    val file = File(spec.filePath)
    if (!file.exists() || !isVlcAvailable) return null
    val (factory, player) = newVlcPlayer() ?: return null

    val sink = VlcFrameSink()
    val bufferFormatCallback = object : BufferFormatCallback {
        override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat =
            sink.format(sourceWidth, sourceHeight)
        override fun allocatedBuffers(buffers: Array<out ByteBuffer>) = Unit
    }
    val renderCallback = RenderCallback { _, nativeBuffers, _ -> sink.render(nativeBuffers) }
    player.videoSurface().set(factory.videoSurfaces().newVideoSurface(bufferFormatCallback, renderCallback, true))

    // The volume the layers last asked for. A volume set before libvlc has built its audio output
    // is dropped on the floor -- which is how a "silent" background was heard -- so it is applied
    // again the moment playback actually starts, and zero is a real mute rather than a level.
    // `playing` alone is not enough: the audio output is built when the audio track is selected,
    // which can be after that event, so it is applied again then and on the first clock tick.
    val volume = VlcVolume { percent ->
        try {
            player.audio().isMute = percent == 0
            player.audio().setVolume(percent)
        } catch (_: Throwable) { /* Applied again on the next playback event. */ }
    }
    player.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
        override fun playing(mediaPlayer: MediaPlayer) = volume.applyNow()
        override fun elementaryStreamSelected(mediaPlayer: MediaPlayer, type: TrackType, id: Int) =
            volume.onStreamSelected(type)
        override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) = volume.onTimeChanged()
    })

    Thread.sleep(PLAYER_SETTLE_MS)
    try {
        if (spec.loop) {
            player.media().play(
                file.absolutePath,
                VLC_OPT_SOFTWARE_CODEC,
                VLC_OPT_FAST_DECODE,
                VLC_OPT_TIGHT_CLOCK,
                VLC_OPT_LOOP,
            )
        } else {
            player.media().play(file.absolutePath, VLC_OPT_SOFTWARE_CODEC, VLC_OPT_FAST_DECODE, VLC_OPT_TIGHT_CLOCK)
        }
    } catch (_: Throwable) {
        Log.warn("video", "Could not start a scene video")
    }

    return object : SceneVideoHandle {
        override val frameVersion: Long get() = sink.frameVersion
        override val frame: BufferedImage? get() = sink.frame
        override fun setVolume(percent: Int) = volume.want(percent)
        override fun close() {
            try {
                player.controls().stop()
                player.release()
                factory.release()
            } catch (_: Throwable) { /* Teardown: there is nothing left to do with it. */ }
        }
    }
}

/**
 * Where libvlc's render callback writes: straight into the `BufferedImage`'s own int array, then a
 * version bump -- no allocation, no conversion, nothing that can block the decoder.
 */
internal class VlcFrameSink {
    private val holder = AtomicReference<BufferedImage?>(null)
    private val version = AtomicLong(0)

    val frameVersion: Long get() = version.get()
    val frame: BufferedImage? get() = holder.get()

    /** A new picture size from the decoder: a fresh image to write into, and the format to decode to. */
    fun format(sourceWidth: Int, sourceHeight: Int): BufferFormat {
        holder.set(BufferedImage(sourceWidth, sourceHeight, BufferedImage.TYPE_INT_ARGB))
        return RV32BufferFormat(sourceWidth, sourceHeight)
    }

    /** One decoded picture, copied into the image if there is one to copy into. */
    fun render(nativeBuffers: Array<out ByteBuffer?>?) {
        val img = holder.get() ?: return
        if (nativeBuffers.isNullOrEmpty()) return
        val pixels = (img.raster.dataBuffer as? DataBufferInt)?.data ?: return
        try {
            val buf = nativeBuffers[0] ?: return
            buf.rewind()
            buf.asIntBuffer().get(pixels, 0, pixels.size.coerceAtMost(buf.remaining() / BYTES_PER_PIXEL))
            version.incrementAndGet()
        } catch (_: Throwable) { /* A frame that cannot be copied is dropped; the next one follows. */ }
    }
}

/**
 * The volume the layers last asked for, applied through [apply].
 *
 * A volume set before libvlc has built its audio output is dropped on the floor -- which is how a
 * "silent" background was heard -- so it is applied again the moment playback actually starts, and
 * zero is a real mute rather than a level. `playing` alone is not enough: the audio output is built
 * when the audio track is selected, which can be after that event, so it is applied again then and
 * on the first clock tick.
 */
internal class VlcVolume(private val apply: (percent: Int) -> Unit) {
    private val wantedPercent = AtomicInteger(VOLUME_PERCENT_SCALE)
    private val firstTick = AtomicBoolean(true)

    fun want(percent: Int) {
        wantedPercent.set(percent)
        applyNow()
    }

    fun applyNow() = apply(wantedPercent.get())

    fun onStreamSelected(type: TrackType) {
        if (type == TrackType.AUDIO) applyNow()
    }

    fun onTimeChanged() {
        if (firstTick.compareAndSet(true, false)) applyNow()
    }
}

/**
 * The one cache the app decodes canvas video layers and looping backgrounds from.
 *
 * Holds no logic of its own — everything it does is [SceneVideoCache]'s, which is an ordinary class
 * a test builds over a stand-in player.
 */
object SharedSceneVideoCache : SceneVideoCache(openPlayer = ::openVlcSceneVideo)
