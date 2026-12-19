package org.churchpresenter.lowerthird

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.atem.AtemClient
import org.churchpresenter.atem.AtemMediaSlot
import org.churchpresenter.atem.AtemUploadStatus
import org.churchpresenter.lowerthird.render.LottieRenderCache
import org.churchpresenter.settings.AtemSettings
import java.io.File
import kotlin.coroutines.coroutineContext

/** One upload: the preset's JSON and name, where it goes, and as what. */
internal class AtemUploadRequest(
    val jsonContent: String,
    val presetName: String,
    val settings: AtemSettings,
    val variant: LottieRenderCache.Variant,
    val slot: Int,
)

/**
 * The Lower Third tab's ATEM side: whether the switcher answers, its media pool, the render cache's
 * progress and the upload. The tab's composables only read this and call it; the network, the
 * render-cache wait and the upload run here, on [io] where they block.
 *
 * [scope] is the tab's, so an upload still running when the tab leaves is cancelled with it.
 */
@Stable
internal class LowerThirdAtemState(
    private val access: LowerThirdAtemAccess,
    detectedClipMaxFrames: List<Int>,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    var reachable by mutableStateOf(false)

    /**
     * True once the current host and port have answered at least once. Gates whether the ATEM
     * controls are shown at all: they appear after a real response and stay if the device later
     * drops, and hide again only when the address changes ([pollReachability] starts over).
     */
    var everConnected by mutableStateOf(false)
    var showDialog by mutableStateOf(false)
    var isClip by mutableStateOf(false)
    var slot by mutableStateOf(0)

    /** Upload click in progress. */
    var busy by mutableStateOf(false)

    /** Cache render progress; 1f is ready. */
    var prepareProgress by mutableStateOf(1f)

    /** Upload progress; null is idle. */
    var progress by mutableStateOf<Float?>(null)
    var error by mutableStateOf<String?>(null)
    var slots by mutableStateOf<List<AtemMediaSlot>>(emptyList())
    var clipMaxFrames by mutableStateOf(detectedClipMaxFrames)
    var slotsLoading by mutableStateOf(false)
    var slotsError by mutableStateOf<String?>(null)
    var detectedFps by mutableStateOf<Double?>(null)

    /**
     * Polls [host]:[port] with one hello packet per cycle until cancelled. Starts over as not yet
     * connected, since it is restarted whenever the address changes.
     */
    suspend fun pollReachability(host: String, port: Int) {
        everConnected = false
        if (host.isBlank()) {
            reachable = false
            return
        }
        while (coroutineContext.isActive) {
            val answered = access.probeAtemReachable(host, port)
            reachable = answered
            if (answered) everConnected = true
            delay(if (answered) LOWER_THIRD_ATEM_REACHABLE_POLL_MS else LOWER_THIRD_ATEM_UNREACHABLE_POLL_MS)
        }
    }

    /** Reads the media pool's slots and the switcher's frame rate, for the dialog's mode. */
    suspend fun loadMediaPool(host: String, port: Int) {
        slotsLoading = true
        slotsError = null
        try {
            val state = withContext(io) { access.queryAtemState(host, port) }
            slots = if (isClip) state.clipSlots else state.stillSlots
            detectedFps = state.fps
            if (state.clipMaxFrames.isNotEmpty()) clipMaxFrames = state.clipMaxFrames
            reachable = true
            everConnected = true
            // Snap to a valid slot if the configured default doesn't exist on this device
            if (slots.isNotEmpty() && slots.none { it.index == slot }) {
                slot = slots.first().index
            }
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            slotsError = e.message
            slots = emptyList()
            reachable = false
        } finally {
            slotsLoading = false
        }
    }

    /** Starts (or attaches to) the cache render of [jsonContent] as [variant] and mirrors its progress. */
    suspend fun followPreparation(jsonContent: String, variant: LottieRenderCache.Variant) {
        LottieRenderCache.prepare(jsonContent, variant)
        // Its first value asks the disk whether the file is cached already.
        withContext(io) { LottieRenderCache.progressFlow(jsonContent, variant) }
            .collect { prepareProgress = it }
    }

    /**
     * Render-from-cache + upload of [request], shared by the dialog's Upload button and the
     * quick-upload buttons. Its variant decides still vs clip and the fps/frame count.
     */
    fun upload(request: AtemUploadRequest, closeDialogOnSuccess: Boolean) {
        busy = true
        error = null
        scope.launch {
            var uploadId: Long? = null
            try {
                // Awaits the background render when it isn't done yet; instant when the cache file
                // already exists. The JSON is hashed for the cache key, so that happens on [io] too.
                val cached = withContext(io) { LottieRenderCache.prepare(request.jsonContent, request.variant) }.await()
                progress = 0f
                // Publish to the shared status so the tab's upload bar shows the file + slot for
                // in-app uploads too (same source the API uploads use)
                val id = AtemUploadStatus.begin(request.presetName, request.variant.clip, request.slot + 1)
                uploadId = id
                withContext(io) { send(cached, request, id) }
                reachable = true
                progress = 1f
                AtemUploadStatus.complete(id)
                delay(LOWER_THIRD_PREVIEW_SETTLE_MS)
                AtemUploadStatus.clear(id)
                if (closeDialogOnSuccess) showDialog = false
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                error = e.message ?: "Upload failed"
                uploadId?.let { AtemUploadStatus.fail(it, e.message) }
            } finally {
                progress = null
                busy = false
            }
        }
    }

    /** Connects, sends the cached frames to the request's slot, and waits for a clip to be taken in. */
    private suspend fun send(cached: File, request: AtemUploadRequest, id: Long) {
        val settings = request.settings
        val toSlot = request.slot
        val presetName = request.presetName
        val client = AtemClient(settings.host, settings.port)
        client.connect()
        val report = { p: Float ->
            progress = p
            AtemUploadStatus.progress(id, p)
        }
        try {
            LottieRenderCache.Reader(cached).use { reader ->
                val rasterW = settings.renderWidth
                val rasterH = settings.renderHeight
                if (!request.variant.clip) {
                    val frame = reader.nextAtemFrame(rasterW, rasterH)
                    client.uploadStillEncoded(toSlot, frame, presetName, onProgress = report)
                } else {
                    client.uploadClipEncoded(
                        toSlot,
                        reader.frameCount,
                        presetName,
                        nextFrame = { reader.nextAtemFrame(rasterW, rasterH) },
                        onProgress = report,
                    )
                    // Wait for the ATEM to finish ingesting the clip (surfaced as the "processing"
                    // phase) so the bar only completes once it's truly ready.
                    AtemUploadStatus.startProcessing(id)
                    progress = 0f
                    client.awaitClipReady(toSlot, reader.frameCount, onProgress = report)
                }
            }
        } finally {
            client.disconnect()
        }
    }
}
