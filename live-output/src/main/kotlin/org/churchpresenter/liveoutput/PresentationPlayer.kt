package org.churchpresenter.liveoutput

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.media.presenter.EmbeddedVideoDecoder
import org.churchpresenter.presentationengine.DeckRasterizer
import org.churchpresenter.presentationengine.model.Deck
import org.churchpresenter.presentationengine.model.LayerSpec
import org.churchpresenter.presentationengine.model.LayerState
import org.churchpresenter.presentationengine.model.SlideTransitionSpec
import org.churchpresenter.presentationengine.model.TransitionType
import org.churchpresenter.presentationengine.timeline.TimelineEvaluator
import org.churchpresenter.slides.presenter.PlacedLayer
import org.churchpresenter.slides.presenter.PresentationFrame
import org.churchpresenter.slides.presenter.TransitionOverlay
import org.churchpresenter.slides.utils.reportDegradedSlide
import java.awt.Rectangle
import java.awt.image.BufferedImage
import java.util.concurrent.ConcurrentHashMap

/**
 * Playback runtime for animated decks. Owns the layer bitmaps of the current slide (rasterized
 * once on IO, prefetching the next slide), the [TimelineEvaluator], and the click-step state
 * machine. [frame] is sampled by PresenterManager's `withFrameNanos` clock and published to
 * every output window — one evaluation for all of them (LottieFrameStream pattern).
 *
 * Not a ViewModel: pure rendering bridge owned by PresenterManager, like LottieFrameStream.
 */
class PresentationPlayer(
    val deck: Deck,
    private val renderWidthPx: Int = DeckRasterizer.DEFAULT_TARGET_WIDTH_PX,
) {

    private class SlideLayers(
        val layers: List<RawLayer>,
        val evaluator: TimelineEvaluator?,
    ) {
        /** The step a slide stepped back onto lands on: its build complete. */
        val lastStep: Int get() = ((evaluator?.stepCount ?: 0) - 1).coerceAtLeast(-1)
    }

    private class RawLayer(
        val spec: LayerSpec,
        val bitmap: ImageBitmap,
        val offsetXPx: Int,
        val offsetYPx: Int,
    )

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val rasterizer = DeckRasterizer(deck, renderWidthPx, onDegraded = ::reportDegradedSlide)
    private val rasterLock = Any()

    /** Guards the slide, its step and the pending last-step entry against the loader's completion. */
    private val navLock = Any()

    private val slideCache = ConcurrentHashMap<Int, SlideLayers>()

    // internal: lets tests wait for an async rasterization attempt to actually finish (success or
    // failure) instead of polling frame(), which never turns non-null on the failure path.
    internal val loading = ConcurrentHashMap<Int, Job>()

    // Embedded video playback (Keynote or PowerPoint): posterCanvases holds the raw poster
    // bitmap per slide (pre-toComposeImageBitmap, needed as the AWT compositing base — see
    // EmbeddedVideoDecoder). movieLayerId is the current slide's video layer id (known
    // synchronously from the Deck model in showSlide); movieDecoder is lazily constructed in
    // frame() once that slide's poster has actually finished rasterizing. One decoder alive
    // at a time.
    private val posterCanvases = ConcurrentHashMap<Int, BufferedImage>()

    @Volatile private var movieLayerId: String? = null

    // internal: lets tests stand in a decoder, which needs a real VLC to be built.
    internal var movieDecoder: EmbeddedVideoDecoder? = null

    // The click step whose build targets movieLayerId — the poster is visible from slide entry
    // (not entrance-gated, matches both real Keynote and PowerPoint), but playback only starts
    // once this step is reached. -1 (no build targets it) means "always eligible."
    private var movieStepIndex: Int = -1

    private val scalePxPerPt: Float = (renderWidthPx / deck.slideWidthPt).toFloat()
    private val frameWidthPx: Int = renderWidthPx
    private val frameHeightPx: Int = (deck.slideHeightPt * scalePxPerPt).toInt().coerceAtLeast(1)

    @Volatile private var slideIndex: Int = -1

    /** -1 = pre-click state (entrance targets hidden); 0..stepCount-1 = that step playing. */
    @Volatile private var stepIndex: Int = -1

    /** Set by [showSlide] when [SlideLayers] isn't cached yet and entry should land on the last
     *  step once it loads (backward navigation) — applied in [ensureLoaded]'s completion, guarded
     *  by slide index so a stale request can't misapply after further navigation. */
    @Volatile private var pendingEnterAtLastStepFor: Int? = null

    /** The slide playback currently points at — identity check for step navigation. */
    val currentSlideIndex: Int get() = slideIndex

    @Volatile private var stepStartNanos: Long = 0L

    @Volatile private var closed = false

    // Deck-defined transition into the current slide. Starts on the first evaluated frame after
    // the incoming slide's layers are ready (so the outgoing image holds during rasterization).
    private val slideTransition = SlideTransition()

    /** The last frame's placed layers — snapshot source for the next transition's "from" side. */
    @Volatile private var lastPlacedLayers: List<PlacedLayer> = emptyList()

    /**
     * Points playback at [index]. [enterAtLastStep] is true only for genuine backward navigation
     * (see [org.churchpresenter.liveoutput.PresenterManager.presentationShowSlide]) —
     * real PowerPoint/Keynote show a slide you step back onto fully built, as the audience last
     * saw it, while stepping forward onto a new slide always starts unbuilt.
     */
    fun showSlide(index: Int, enterAtLastStep: Boolean = false) {
        if (index !in deck.slides.indices) return
        val outgoing = lastPlacedLayers
        val spec = deck.slides[index].transition
        val specUsable = spec != null && spec.type != TransitionType.NONE && spec.durationMs > 0
        slideTransition.arm(if (index != slideIndex && outgoing.isNotEmpty() && specUsable) spec else null, outgoing)
        synchronized(navLock) {
            slideIndex = index
            // Taken from the cache when it is there, else left to the load to apply as it publishes.
            val cached = slideCache[index]
            stepIndex = if (enterAtLastStep && cached != null) cached.lastStep else -1
            stepStartNanos = 0L
            pendingEnterAtLastStepFor = if (enterAtLastStep && cached == null) index else null
        }
        ensureLoaded(index)
        ensureLoaded(index + 1)
        evictBeyondWindow(index)
        syncMovieTarget(index)
    }

    /**
     * Tears down the movie decoder the instant the target layer changes (leaving a video slide,
     * or landing on a different one) — never waits on the new slide's async rasterization, so a
     * decoder can never keep decoding/playing audio for a slide that's no longer showing.
     * [frame] lazily (re)constructs the decoder once the new target's poster is actually ready.
     */
    private fun syncMovieTarget(index: Int) {
        val slide = deck.slides.getOrNull(index)
        val newTarget = slide?.layers?.firstOrNull { it is LayerSpec.Media }?.id
        if (newTarget == movieLayerId) return
        val leaving = movieDecoder
        movieDecoder = null
        // Closing waits on VLC, and this runs on the thread that draws the outputs.
        if (leaving != null) offEventThread("presentation-video-close") { leaving.close() }
        movieLayerId = newTarget
        movieStepIndex = if (newTarget == null) {
            -1
        } else {
            slide.timeline?.steps?.indexOfFirst { step -> step.intervals.any { it.layerId == newTarget } } ?: -1
        }
    }

    /**
     * Advances one build step. Returns false when the current slide has no step left —
     * the caller then moves to the next slide.
     */
    fun advance(nowNanos: Long): Boolean {
        val evaluator = slideCache[slideIndex]?.evaluator ?: return false
        if (stepIndex + 1 >= evaluator.stepCount) return false
        stepIndex++
        stepStartNanos = nowNanos
        return true
    }

    /**
     * Steps one build back (instantly settled). Returns false when already at the pre-click
     * state — the caller then moves to the previous slide.
     */
    fun rewind(): Boolean {
        if (stepIndex < 0) return false
        stepIndex--
        stepStartNanos = 0L
        return true
    }

    /** True while the current step or a slide transition is still animating (clock keeps ticking). */
    fun isAnimating(nowNanos: Long): Boolean {
        if (slideTransition.isRunning) return true
        val slide = slideCache[slideIndex] ?: return false
        val evaluator = slide.evaluator ?: return false
        if (stepIndex < 0) return false
        val elapsed = (nowNanos - stepStartNanos) / 1_000_000
        val status = evaluator.evaluate(stepIndex, elapsed).status
        return !status.settled || status.indefiniteActive
    }

    /**
     * Samples the animated frame at [nowNanos]. Null while the slide's layers are still
     * rasterizing or the slide has no timeline/transition — callers fall back to the static
     * bitmap path.
     */
    fun frame(nowNanos: Long): PresentationFrame? {
        val index = slideIndex
        val slide = slideCache[index] ?: return null
        val evaluator = slide.evaluator
        val states: Map<String, LayerState> = when {
            evaluator == null -> emptyMap()
            stepIndex < 0 -> evaluator.initialFrame().layerStates
            else -> {
                val elapsed = ((nowNanos - stepStartNanos) / 1_000_000).coerceAtLeast(0)
                evaluator.evaluate(stepIndex.coerceAtMost(evaluator.stepCount - 1), elapsed).layerStates
            }
        }
        ensureMovieDecoder(index, slide)
        val targetId = movieLayerId
        val placed = slide.layers.mapNotNull { raw ->
            val state = states[raw.spec.id]
                ?: if (raw.spec.initiallyVisible) LayerState.VISIBLE else LayerState.HIDDEN
            if (raw.spec.id == targetId) {
                // Poster/video is visible from slide entry (see role fix in KeynoteBuildMapper);
                // only playback itself is gated by reaching the movie's own build step.
                if (stepIndex >= movieStepIndex) movieDecoder?.resume() else movieDecoder?.pause()
            }
            if (!state.visible) return@mapNotNull null
            val bitmap = if (raw.spec.id == targetId) movieDecoder?.latestFrame ?: raw.bitmap else raw.bitmap
            PlacedLayer(raw.spec, bitmap, raw.offsetXPx, raw.offsetYPx, state)
        }
        lastPlacedLayers = placed
        return PresentationFrame(
            slideIndex = index,
            frameWidthPx = frameWidthPx,
            frameHeightPx = frameHeightPx,
            scalePxPerPt = scalePxPerPt,
            layers = placed,
            completedSteps = (stepIndex + 1).coerceAtMost(evaluator?.stepCount ?: 0),
            stepCount = evaluator?.stepCount ?: 0,
            transition = slideTransition.overlay(nowNanos),
        )
    }

    fun close() {
        closed = true
        scope.cancel()
        val decoder = movieDecoder
        movieDecoder = null
        slideCache.clear()
        posterCanvases.clear()
        // A slide being drawn holds rasterLock for as long as it takes to draw, and the decoder's
        // close waits on its own thread: neither is worth freezing the output windows for.
        offEventThread("presentation-close") {
            decoder?.close()
            synchronized(rasterLock) {
                try {
                    rasterizer.close()
                } catch (_: Exception) { /* Teardown: there is nothing left to do with it. */ }
            }
        }
    }

    /** Lazily (re)builds the decoder for [movieLayerId] once this slide's poster is rasterized. */
    private fun ensureMovieDecoder(index: Int, slide: SlideLayers) {
        val targetId = movieLayerId ?: return
        if (movieDecoder != null) return
        val mediaSpec = slide.layers.firstOrNull { it.spec.id == targetId }?.spec as? LayerSpec.Media ?: return
        val videoFile = mediaSpec.mediaFile ?: return
        val poster = posterCanvases[index] ?: return
        val contentRectPx = Rectangle(
            ((mediaSpec.contentRectPt.x - mediaSpec.boundsPt.x) * scalePxPerPt).toInt(),
            ((mediaSpec.contentRectPt.y - mediaSpec.boundsPt.y) * scalePxPerPt).toInt(),
            (mediaSpec.contentRectPt.w * scalePxPerPt).toInt().coerceAtLeast(1),
            (mediaSpec.contentRectPt.h * scalePxPerPt).toInt().coerceAtLeast(1),
        )
        val decoder = EmbeddedVideoDecoder(videoFile, poster, contentRectPx)
        movieDecoder = decoder
        // Opening VLC takes long enough to stall the outputs; the poster stands in until it has a frame.
        offEventThread("presentation-video-open") { decoder.start() }
    }

    // ── Rasterization ─────────────────────────────────────────────────────────

    private fun ensureLoaded(index: Int) {
        if (closed || index !in deck.slides.indices) return
        if (slideCache.containsKey(index)) return
        loading.computeIfAbsent(index) {
            scope.launch {
                try {
                    val slide = deck.slides[index]
                    val rasterLayers = synchronized(rasterLock) {
                        if (closed) return@launch
                        rasterizer.rasterizeSlideLayers(index)
                    }
                    rasterLayers.firstOrNull { it.spec is LayerSpec.Media }
                        ?.let { posterCanvases[index] = it.image }
                    val raws = rasterLayers.map { layer ->
                        RawLayer(
                            spec = layer.spec,
                            bitmap = layer.image.toComposeImageBitmap(),
                            offsetXPx = layer.offsetXPx,
                            offsetYPx = layer.offsetYPx,
                        )
                    }
                    val evaluator = slide.timeline?.let { timeline ->
                        TimelineEvaluator(
                            timeline = timeline,
                            slideWidthPt = deck.slideWidthPt,
                            slideHeightPt = deck.slideHeightPt,
                            layerBounds = slide.layers.associate { it.id to it.boundsPt },
                            initiallyHiddenLayerIds =
                            slide.layers.filter { !it.initiallyVisible }.map { it.id }.toSet(),
                        )
                    }
                    val loaded = SlideLayers(raws, evaluator)
                    // The step lands before the slide is published: frame() reads the cache
                    // lock-free, and must never find the slide without its step.
                    synchronized(navLock) {
                        if (pendingEnterAtLastStepFor == index && slideIndex == index) {
                            pendingEnterAtLastStepFor = null
                            stepIndex = loaded.lastStep
                        }
                        slideCache[index] = loaded
                    }
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    // A slide is drawn by POI, PDFBox and AWT, which throw whatever their internals do (NPEs and
                    // class-cast errors from a malformed deck included) -- not a set this code can enumerate.
                    CrashReporter.reportException(e, "Rasterizing presentation slide $index for playback")
                } finally {
                    loading.remove(index)
                }
            }
        }
    }

    /** Keep current−1 .. current+1; drop the rest (a few full-res layers each — RAM stays flat). */
    private fun evictBeyondWindow(current: Int) {
        slideCache.keys.filter { it < current - 1 || it > current + 1 }.forEach { slideCache.remove(it) }
        posterCanvases.keys.filter { it < current - 1 || it > current + 1 }.forEach { posterCanvases.remove(it) }
    }
}

/** The deck-defined transition into the current slide, while one is running. */
private class SlideTransition {
    @Volatile private var spec: SlideTransitionSpec? = null

    @Volatile private var fromLayers: List<PlacedLayer> = emptyList()

    @Volatile private var startNanos: Long = 0L

    val isRunning: Boolean get() = spec != null

    /** Arms [spec], or none, over the outgoing slide's [outgoing] layers; it starts on the next frame. */
    fun arm(spec: SlideTransitionSpec?, outgoing: List<PlacedLayer>) {
        this.spec = spec
        fromLayers = if (spec != null) outgoing else emptyList()
        startNanos = 0L
    }

    /** Where the transition is at [nowNanos], or null once it has finished (or none is running). */
    fun overlay(nowNanos: Long): TransitionOverlay? {
        val spec = spec ?: return null
        if (startNanos == 0L) startNanos = nowNanos
        val progress = ((nowNanos - startNanos) / 1_000_000f) / spec.durationMs
        if (progress >= 1f) {
            this.spec = null
            fromLayers = emptyList()
            return null
        }
        return TransitionOverlay(
            type = spec.type,
            direction = spec.direction,
            progress = progress.coerceIn(0f, 1f),
            fromLayers = fromLayers,
        )
    }
}
