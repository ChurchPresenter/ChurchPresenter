package org.churchpresenter.liveoutput

import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.sun.jna.Pointer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.churchpresenter.diagnostics.CrashReporter
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorInfo
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Data
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Pixmap

private const val NANOS_PER_MILLI = 1_000_000L
private const val MIN_FPS = 1
private const val MAX_FPS = 60
private const val MILLIS_PER_SECOND = 1000L
private const val BYTES_PER_PIXEL = 4

/** How long a picture reporting no change goes before it is rendered again regardless. */
private const val UNCHANGED_RENDER_MS = 1000L

/**
 * What [ComposeScenePump] does with a rendered frame: its pixels in row-major ARGB, its dimensions,
 * and the virtual clock's elapsed milliseconds.
 *
 * Suspending, so a callback may emit onto a flow or block on I/O without a second dispatch — it
 * already runs on the pump's own [Dispatchers.Default] coroutine, and the loop is meant to wait
 * for it rather than race ahead of it.
 */
typealias OnFrame = suspend (argb: IntArray, width: Int, height: Int, elapsedMs: Long) -> Unit

/**
 * Renders a composable off-screen at a fixed cadence and hands each frame's pixels to a callback.
 *
 * This is the half of an off-screen output that has nothing to do with what the output *is*: build
 * an [ImageComposeScene], advance a virtual animation clock in step with real sampling time, flush
 * pending snapshot writes, render, read the pixels into a buffer that is reused rather than
 * reallocated, park when there is no reason to render, and close the scene on the way out. What is
 * done with those pixels — encoded as a dirty-rect delta, converted to BGRA and sent on the wire —
 * is [onFrame]'s business and differs per output.
 *
 * It was extracted from [BrowserSourceVideoRenderer], which had it inline, because [NdiVideoRenderer]
 * needs exactly the same loop with a different [onFrame]. Copy-pasting it would have made a fourth
 * independent implementation of "render Compose off-screen and push the pixels somewhere" in this
 * package.
 *
 * [DeckLinkComposeOutput] deliberately stays outside this: it renders through an off-screen `JFrame`
 * plus a `SkiaLayer` rather than an [ImageComposeScene], which is how it dodges a
 * `GraphicsLayer.toImageBitmap()` race, and that shape should not be propagated.
 *
 * The scene is built once per [start] and closed when the job ends, so the composition — and every
 * `remember` in it — survives across frames. Restarting the pump is what discards it, which is why
 * callers `remember` an instance keyed on the dimensions and fps that would invalidate it.
 *
 * **Everything that touches the scene runs on the event queue** — building it, rendering it,
 * closing it — and only the pixels come back to the worker. That is not a style choice: `render`
 * advances the global snapshot, `advanceGlobalSnapshot` runs *every* registered apply observer,
 * this scene's and the on-screen AWT scene's alike, and two threads doing that at once take those
 * two observers' locks in opposite orders. It was a real deadlock, proved with lock ownership on
 * 2026-08-29 (CI run 33269248282): `AWT-EventQueue-0` inside a desktop scrollbar's derived state
 * against a worker inside `sendApplyNotifications`, each holding the lock the other wanted.
 * `HungTestReporter` records the owners; `LowerThirdOffscreenRenderer` explains the cycle at its
 * own `withSession` and was confined first. Confining the Compose half to one thread removes the
 * second lock order, and there is no way to opt a scene out of the global observer list.
 *
 * This one was left exposed longer than that one because it drives a *live* feed, so the cost lands
 * during a service rather than on a bounded pre-render. That cost is now measured rather than
 * guessed at — see the numbers on issue #498 — and `readInto`/`onFrame`, the expensive half, still
 * run off the event queue.
 */
@OptIn(ExperimentalComposeUiApi::class)
class ComposeScenePump(
    private val width: Int,
    private val height: Int,
    fps: Int,
    private val shouldRender: () -> Boolean = { true },
    private val onPark: () -> Unit = {},
    /**
     * Whether the whole tick -- render included -- counts against the frame interval, rather than
     * only the time [OnFrame] took. On for NDI, which sends unclocked and wants each frame out as
     * soon as it is drawn; off for the Browser Source, which must not render flat out when a render
     * overruns its budget.
     */
    private val paceWholeTick: Boolean = false,
    /**
     * Where the scene is built, rendered and closed — one thread, for the reason in the class doc.
     *
     * A parameter only so a test can see which thread the scene operations actually land on;
     * nothing in the app passes anything but the default. Same seam, and the same reason for it, as
     * [LowerThirdOffscreenRenderer]'s.
     */
    private val sceneDispatcher: CoroutineDispatcher = Dispatchers.Main,
    /**
     * Called instead of rendering on a tick whose picture has not changed, for an output that can
     * repeat its last frame more cheaply than it can take a new one. Null renders every tick.
     */
    private val onUnchanged: (suspend () -> Unit)? = null,
    /** How long [onUnchanged] stands in before a render is taken anyway; a test passes its own. */
    private val unchangedRenderMs: Long = UNCHANGED_RENDER_MS,
    private val content: @Composable () -> Unit,
) {
    /**
     * Sampling cadence from the caller's fps. A ceiling rather than a constant cost: whether a
     * rendered frame is worth doing anything with is [onFrame]'s decision, and an output whose
     * content has not changed can decline every one of them.
     */
    internal val tickDelayMs = MILLIS_PER_SECOND / fps.coerceIn(MIN_FPS, MAX_FPS)

    /** Keeps the virtual animation clock in step with real sampling time. */
    private val frameNanos = tickDelayMs * NANOS_PER_MILLI

    internal companion object {
        /**
         * How often to re-check for work while parked. Only a [shouldRender] read, so this costs
         * nothing measurable; it just bounds how long a connecting client waits for its first
         * frame. Deliberately slower than any tick rate.
         */
        internal const val IDLE_POLL_MS = 250L

        /**
         * Serialises [ImageComposeScene] construction across every pump in the process.
         *
         * Building one touches Compose state that is global to the JVM rather than local to the
         * scene, and there is a pump per Browser Source output and per NDI output — all started
         * from their own `LaunchedEffect`, all on the multi-threaded [Dispatchers.Default]. Two
         * starting at once raced a shared `MutableObjectIntMap` inside the constructor and threw
         * `ArrayIndexOutOfBoundsException` out of its own `resizeStorage`, which reached an
         * operator with two outputs configured.
         *
         * Only the constructor is held: [runLoop] runs outside the lock, so N outputs still
         * render in parallel and a slow one cannot stall another's startup for more than one
         * scene creation.
         */
        private val sceneCreation = Mutex()
    }

    private var job: Job? = null

    /** Whether a render loop is currently running. */
    val isRunning: Boolean get() = job != null

    /**
     * Starts the loop on [scope], calling [onFrame] with this tick's pixels in row-major ARGB, the
     * frame's dimensions, and the virtual clock's elapsed milliseconds.
     *
     * The array passed to [onFrame] is the pump's own buffer and is overwritten by the next tick —
     * a callback that needs to keep the pixels must copy them.
     *
     * A second call while already running is ignored, matching the renderers' start/stop contract.
     */
    fun start(scope: CoroutineScope, onFrame: OnFrame) {
        if (job != null) return
        job = scope.launch(Dispatchers.Default) {
            val scene = try {
                sceneCreation.withLock {
                    withContext(sceneDispatcher) {
                        ImageComposeScene(width, height, Density(1f)) { content() }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
                // Throwable, not Exception: the reported failure was an ArrayIndexOutOfBounds from
                // inside a Compose collection, and a scene that fails to build can equally raise an
                // Error out of native graphics. Narrowing this would let exactly the crash it
                // exists for straight back through.
                //
                // An output that cannot build its scene is one dark output, not a dead app: this
                // runs on a launched coroutine, so anything escaping here is an uncaught throw.
                // Clearing the job is what lets the caller start again — a pump that failed once
                // used to be permanently wedged, because `job` stayed non-null.
                job = null
                CrashReporter.reportWarning(
                    "Off-screen output scene could not be created",
                    throwable = t,
                    tags = mapOf("subsystem" to "offscreen_output"),
                    extras = mapOf("width" to width.toString(), "height" to height.toString()),
                )
                return@launch
            }
            try {
                runLoop(scene, onFrame)
            } finally {
                // NonCancellable because this `finally` runs on an already-cancelled coroutine —
                // stopping the pump is the normal way out — and a plain `withContext` would throw
                // before reaching `close`, leaking the scene for the life of the process.
                withContext(NonCancellable + sceneDispatcher) { scene.close() }
            }
        }
    }

    private suspend fun runLoop(scene: ImageComposeScene, onFrame: OnFrame) {
        val frame = FrameBuffer(width, height)
        try {
            renderFrames(scene, frame, onFrame)
        } finally {
            frame.close()
        }
    }

    private suspend fun renderFrames(scene: ImageComposeScene, frame: FrameBuffer, onFrame: OnFrame) {
        var timeNanos = 0L
        var lastFrameAt = 0L
        val intBuf = IntArray(width * height)
        var parked = false
        var lastRenderNanos: Long? = null
        while (true) {
            if (!shouldRender()) {
                if (!parked) {
                    parked = true
                    // Whoever connects next has no picture yet.
                    lastRenderNanos = null
                    onPark()
                }
                // Keep the virtual clock on real time, so a client that connects after a long park
                // does not resume mid-animation at a stale timestamp.
                timeNanos += IDLE_POLL_MS * NANOS_PER_MILLI
                lastFrameAt = 0L
                delay(IDLE_POLL_MS)
                continue
            }

            parked = false
            // The scene's clock follows real time, not one tick per frame: when a render runs past
            // its budget a per-frame step would slow every fade and slide-in down, so the output
            // finished a transition well after the projector beside it had.
            val tickStart = System.nanoTime()
            timeNanos += if (lastFrameAt == 0L) frameNanos else (tickStart - lastFrameAt).coerceAtLeast(1L)
            lastFrameAt = tickStart
            // These two together, in one hop, and not separately: `render` enters the same global
            // snapshot fan-out three more times per frame on its own (`javap -c` on
            // `BaseComposeScene`, ui-desktop 1.10.3 — recorded in `HungTestReporter`), so confining
            // only the explicit `sendApplyNotifications` closes the door the crash dump happened to
            // record and leaves three open.
            //
            // Reading the pixels back and handing them to `onFrame` stay off this thread: they are
            // the expensive half and they touch no Compose state, so putting them on the event
            // queue would buy nothing and cost the whole frame.
            val img = withContext(sceneDispatcher) {
                Snapshot.sendApplyNotifications()
                if (isDue(scene, lastRenderNanos)) scene.render(timeNanos) else null
            }
            if (img == null) {
                pace(tickStart) { onUnchanged?.invoke() }
            } else {
                lastRenderNanos = System.nanoTime()
                deliver(readBack(img, frame, intBuf), intBuf, timeNanos / NANOS_PER_MILLI, tickStart, onFrame)
            }
        }
    }

    /** Whether this tick's picture needs rendering -- see [onUnchanged]. */
    private fun isDue(scene: ImageComposeScene, lastRenderNanos: Long?): Boolean {
        if (onUnchanged == null || lastRenderNanos == null || scene.hasInvalidations()) return true
        return System.nanoTime() - lastRenderNanos >= unchangedRenderMs * NANOS_PER_MILLI
    }

    /** Reads [img] back into [intBuf]; false when it could not be read. */
    private suspend fun readBack(img: Image, frame: FrameBuffer, intBuf: IntArray): Boolean =
        try {
            frame.readInto(img, intBuf)
        } finally {
            img.close()
        }

    /** Hands [intBuf] to [onFrame], waiting out the rest of the tick that began at [tickStart]. */
    private suspend fun deliver(read: Boolean, intBuf: IntArray, elapsedMs: Long, tickStart: Long, onFrame: OnFrame) {
        // A frame that could not be read back is skipped rather than sent: the buffer still
        // holds the previous one, and re-sending it would read as live content that has frozen.
        pace(tickStart) {
            if (read) {
                onFrame(intBuf, width, height, elapsedMs)
            } else {
                reportUnreadableFrame()
            }
        }
    }

    /**
     * Runs [send] and waits out what is left of the tick that began at [tickStart]: only what [send]
     * took off it, or with [paceWholeTick] the render too.
     */
    private suspend fun pace(tickStart: Long, send: suspend () -> Unit) {
        val callbackStart = System.nanoTime()
        send()
        // Whatever the callback already waited comes off this tick. For NDI it waits a whole
        // frame interval inside the runtime -- `clock_video` paces the sender to the rate its
        // frames declare -- so delaying a full tick on top of that made a 30fps output deliver
        // about 15, and a fill+key one about 10, since that mode clocks two senders per tick.
        //
        // Deliberately the callback's time and not the whole tick's, unless [paceWholeTick]:
        // subtracting the render too would remove all pacing from any output whose render alone
        // overruns its budget, and Browser Source has no downstream pacer to fall back on -- it
        // would then render as fast as it possibly can, which is the opposite of what anyone wants
        // from it. NDI sends unclocked and asks for the whole tick.
        //
        // `yield` rather than `delay(0)` when nothing is left: `delay(0)` returns without
        // suspending, so the loop would never reschedule -- it pins a dispatcher thread, and
        // with no suspension point a `shouldRender` flag written by another thread may never
        // be observed at all. The park test catches exactly that.
        val spentMs = (System.nanoTime() - if (paceWholeTick) tickStart else callbackStart) / NANOS_PER_MILLI
        val remainingMs = tickDelayMs - spentMs
        if (remainingMs > 0) delay(remainingMs) else yield()
    }

    private var reportedUnreadableFrame = false

    /**
     * Says once that the frame could not be read back, and then stops saying it.
     *
     * The conversion [FrameBuffer] asks for is one every raster image supports, so a refusal is a
     * standing condition rather than a bad frame — it would repeat at the tick rate and bury
     * everything else in the report. What the operator sees either way is an output that has gone
     * dark, and one report is what makes that traceable.
     */
    private fun reportUnreadableFrame() {
        if (reportedUnreadableFrame) return
        reportedUnreadableFrame = true
        CrashReporter.reportWarning(
            "Off-screen output frame could not be read back",
            tags = mapOf("subsystem" to "offscreen_output"),
            extras = mapOf("width" to width.toString(), "height" to height.toString()),
        )
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}

/**
 * The one destination a [ComposeScenePump] reads its frames back into: native pixel memory
 * allocated when the pump starts, and a [Pixmap] describing it.
 *
 * Exists because the obvious spelling of this — `img.toComposeImageBitmap().readPixels(intBuf)` —
 * moves the whole frame four times over. `toComposeImageBitmap` allocates a raster bitmap and
 * software-blits the image into it; Compose's `readPixels` then allocates a byte array the size of
 * the frame, converts into it, and copies it twice more (out of JNI, then into the caller's
 * `IntArray`). At 1080p30 that is ~25 MB of humongous-region garbage and ~33 MB of `memcpy` every
 * frame, which showed up on an operator's machine as 44% of a core and 15.9 million page faults for
 * a single NDI output.
 *
 * `SkImage::readPixels` into a pre-allocated pixmap does the same conversion once, into memory that
 * outlives the frame. What is left per frame is that conversion and one copy into [IntArray].
 *
 * **Not thread-safe**, and does not need to be: there is one per pump and only the pump's own
 * coroutine touches it.
 *
 * `internal` rather than private so the render benchmark reads frames back exactly as an output does.
 */
class FrameBuffer(width: Int, height: Int) : AutoCloseable {

    /**
     * BGRA, unpremultiplied, sRGB — the same destination format Compose's own `readPixels` asks
     * for, so what a renderer receives is unchanged by this class existing.
     */
    private val info = ImageInfo(
        ColorInfo(ColorType.BGRA_8888, ColorAlphaType.UNPREMUL, ColorSpace.sRGB),
        width,
        height,
    )

    private val data = Data.makeUninitialized(width * height * BYTES_PER_PIXEL)
    private val pixmap = Pixmap.make(info, data, width * BYTES_PER_PIXEL)

    /** The pixels' address, resolved once: reading it is a native call of its own. */
    private val addr = Pointer(pixmap.addr)

    /**
     * Converts [image] into this buffer and copies it into [dst] as packed ARGB, or returns false
     * without touching [dst] if the conversion was refused.
     *
     * BGRA bytes read back as native-endian ints are `0xAARRGGBB`, which is the packed ARGB
     * [OnFrame] is defined in. That identity holds on every platform this app targets and is the
     * same one Compose's `readPixels` relies on; it would not hold on a big-endian JVM, and there
     * is no such target here.
     */
    fun readInto(image: Image, dst: IntArray): Boolean {
        if (!image.readPixels(pixmap, 0, 0, false)) return false
        addr.read(0L, dst, 0, dst.size)
        return true
    }

    /** Pixmap first: it describes memory that [data] owns. */
    override fun close() {
        pixmap.close()
        data.close()
    }
}
