package org.churchpresenter.lowerthird

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import io.github.alexzhirkevich.compottie.LottieComposition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.atem.AtemState
import org.churchpresenter.atem.AtemUploadStatus
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.lowerthird.render.LottieRenderCache
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.sharedui.utils.FallbackOutputSize
import org.churchpresenter.sharedui.utils.PreviewOutput
import org.churchpresenter.strings.generated.resources.cancel
import java.io.File
import org.churchpresenter.hosanna.composables.feedback.Tooltip as KitTooltip

/** The state the Lower Third tab remembers for as long as it is composed. */
@Stable
internal class LowerThirdUiState {
    var refreshKey by mutableStateOf(0)
    var animJob by mutableStateOf<Job?>(null)
    var selectedFile by mutableStateOf<File?>(null)
    val animatedProgress = Animatable(0f)
    var isPlaying by mutableStateOf(false)
    var resolvedSelection by mutableStateOf<Pair<String, Int>?>(null)
}

/**
 * Everything the Lower Third tab's pieces read, for one composition: its parameters, the state it
 * remembers, and the playback and ATEM upload actions.
 */
@Suppress("LongParameterList")
/** The schedule item the tab was asked to show, and the count bumped on every click of one. */
internal class LowerThirdSelection(val item: ScheduleItem.LowerThirdItem?, val version: Int)

/** What the tab's own buttons hand back to the app. */
internal class LowerThirdActions(
    val onAddToSchedule: (presetId: String, presetLabel: String, pauseAtFrame: Boolean, pauseDurationMs: Long) -> Unit,
    val onGoLive: (
        jsonContent: String,
        pauseAtFrame: Boolean,
        pauseFrame: Float,
        pauseDurationMs: Long,
        presetName: String,
    ) -> Unit,
    val onOpenLottieGen: (outputDir: String, onFileSaved: (() -> Unit)?) -> Unit,
    val confirmRemove: (message: String, title: String, onConfirmed: () -> Unit) -> Unit,
)

/** How the tab reaches the ATEM: its media-pool state, and whether it answers at all. */
internal class LowerThirdAtemAccess(
    val queryAtemState: suspend (host: String, port: Int) -> AtemState,
    val probeAtemReachable: suspend (host: String, port: Int) -> Boolean,
)

/** 1920x1080 and shown everywhere: what the preview stands for when the app has said nothing. */
internal val FallbackLowerThirdPreview = PreviewOutput(
    key = "",
    label = "",
    size = FallbackOutputSize,
    showsMode = true,
    assignment = ScreenAssignment(),
)

/** The output the preview stands for, and the app's picker for it. */
internal class LowerThirdPreview(val output: PreviewOutput, val picker: @Composable (Modifier) -> Unit)

/** What the app hands the tab. */
internal class LowerThirdTabInputs(
    val appSettings: AppSettings,
    val selection: LowerThirdSelection,
    val actions: LowerThirdActions,
    val preview: LowerThirdPreview,
)

/** The animation open in the tab: its JSON, its parsed composition, and whether that is still loading. */
internal class LowerThirdAnimation(
    val jsonContent: String,
    val compositionState: State<LottieComposition?>,
    val isCompositionLoadingState: MutableState<Boolean>,
)

/** What the tab's composition holds: its UI state, the folder and its files, the ATEM side, the animation. */
internal class LowerThirdTabState(
    val ui: LowerThirdUiState,
    val lottieFolder: String,
    val lottieFilesOrNullState: State<List<File>?>,
    val atem: LowerThirdAtemState,
    val remoteUploadState: State<AtemUploadStatus.Status?>,
    val animation: LowerThirdAnimation,
)

/** The window the tab is drawn in: where its work runs, its density, the layout it saves to, the list width. */
internal class LowerThirdWindow(
    val scope: CoroutineScope,
    val density: Density,
    val onSettingsChangeState: State<((AppSettings) -> AppSettings) -> Unit>,
    val isMaximized: Boolean,
    val listWidthPxState: MutableState<Float>,
)

/**
 * Everything the tab's pieces read and act on. Stable: what it exposes is snapshot state or an input
 * it is rebuilt for (the tab remembers it keyed on all of them), so a piece handed the same scope can
 * skip.
 */
@Stable
internal class LowerThirdTabScope(inputs: LowerThirdTabInputs, state: LowerThirdTabState, window: LowerThirdWindow) {
    val appSettings = inputs.appSettings
    val selectedLowerThirdItem = inputs.selection.item
    val selectedLowerThirdItemVersion = inputs.selection.version
    val onAddToSchedule = inputs.actions.onAddToSchedule
    val onGoLive = inputs.actions.onGoLive
    val onOpenLottieGen = inputs.actions.onOpenLottieGen
    val confirmRemove = inputs.actions.confirmRemove
    val previewOutput = inputs.preview.output
    val outputPicker = inputs.preview.picker
    private val ui = state.ui
    val lottieFolder = state.lottieFolder
    private val lottieFilesOrNullState = state.lottieFilesOrNullState
    private val atem = state.atem
    private val remoteUploadState = state.remoteUploadState
    val jsonContent = state.animation.jsonContent
    private val compositionState = state.animation.compositionState
    private val isCompositionLoadingState = state.animation.isCompositionLoadingState
    val scope = window.scope
    val density = window.density
    val onSettingsChangeState = window.onSettingsChangeState
    val isMaximized = window.isMaximized
    private val listWidthPxState = window.listWidthPxState

    val lottieFilesOrNull get() = lottieFilesOrNullState.value
    val lottieFiles get() = lottieFilesOrNull.orEmpty()
    val atemEverConnected get() = atem.everConnected
    val remoteUpload get() = remoteUploadState.value
    val composition get() = compositionState.value

    /** True while the composition is loading, so the warning triangle does not flash during the async load. */
    var isCompositionLoading
        get() = isCompositionLoadingState.value
        set(value) {
            isCompositionLoadingState.value = value
        }
    var listWidthPx
        get() = listWidthPxState.value
        set(value) {
            listWidthPxState.value = value
        }
    val listWidthDp get() = with(density) { listWidthPx.toDp() }
    val atemConfigured get() = appSettings.atemSettings.host.isNotBlank()
    val canPlay get() = composition != null && jsonContent.isNotBlank()

    val animatedProgress get() = ui.animatedProgress
    var refreshKey
        get() = ui.refreshKey
        set(value) {
            ui.refreshKey = value
        }
    var animJob
        get() = ui.animJob
        set(value) {
            ui.animJob = value
        }
    var selectedFile
        get() = ui.selectedFile
        set(value) {
            ui.selectedFile = value
        }
    var isPlaying
        get() = ui.isPlaying
        set(value) {
            ui.isPlaying = value
        }
    val atemReachable get() = atem.reachable
    var showAtemDialog
        get() = atem.showDialog
        set(value) {
            atem.showDialog = value
        }
    var atemIsClip
        get() = atem.isClip
        set(value) {
            atem.isClip = value
        }
    var atemSlot
        get() = atem.slot
        set(value) {
            atem.slot = value
        }
    val atemBusy get() = atem.busy
    val atemPrepareProgress get() = atem.prepareProgress
    var atemProgress
        get() = atem.progress
        set(value) {
            atem.progress = value
        }
    var atemError
        get() = atem.error
        set(value) {
            atem.error = value
        }
    val atemSlots get() = atem.slots
    val atemClipMaxFrames get() = atem.clipMaxFrames
    val atemSlotsLoading get() = atem.slotsLoading
    val atemSlotsError get() = atem.slotsError
    val atemDetectedFps get() = atem.detectedFps
    var resolvedSelection
        get() = ui.resolvedSelection
        set(value) {
            ui.resolvedSelection = value
        }

    fun totalDurationMs(): Long =
        (
            (composition?.durationFrames ?: 0f) /
                (composition?.frameRate ?: LOWER_THIRD_DEFAULT_FRAME_RATE) *
                LOWER_THIRD_MILLIS_PER_SECOND_F
            )
            .toLong().coerceAtLeast(1L)

    // Cache variant for an ATEM upload. Frame count comes from the lottie JSON itself
    // (same source as background pre-generation) so both hit the same key.
    // Quick upload passes useDetectedFps=false so it always hits the pre-generated cache.
    fun atemVariant(isClip: Boolean, useDetectedFps: Boolean = true): LottieRenderCache.Variant {
        val s = appSettings.atemSettings
        val fps = (if (useDetectedFps) atemDetectedFps else null) ?: s.clipFps
        val fallbackFrames = ((totalDurationMs() / 1000.0) * fps).toInt().coerceAtLeast(1)
        return LottieRenderCache.atemVariant(jsonContent, s, isClip, fps, fallbackFrames)
    }

    /** Uploads the open preset as [variant] to [slot]; see [LowerThirdAtemState.upload]. */
    fun startAtemUpload(variant: LottieRenderCache.Variant, slot: Int, closeDialogOnSuccess: Boolean) {
        val presetName = selectedFile?.nameWithoutExtension ?: ""
        atem.upload(
            AtemUploadRequest(jsonContent, presetName, appSettings.atemSettings, variant, slot),
            closeDialogOnSuccess,
        )
    }

    /** Polls the switcher until cancelled. */
    suspend fun pollAtem(host: String, port: Int) = atem.pollReachability(host, port)

    /** Reads the switcher's media pool for the dialog. */
    suspend fun loadAtemMediaPool() =
        atem.loadMediaPool(appSettings.atemSettings.host, appSettings.atemSettings.port)

    /** Starts the cache render for the dialog's mode and mirrors its progress. */
    suspend fun followAtemPreparation() = atem.followPreparation(jsonContent, atemVariant(atemIsClip))

    /** Deletes a preset's file off the UI thread, lets go of it if it was the one open, and rescans the folder. */
    fun removePreset(file: File) {
        if (selectedFile?.absolutePath == file.absolutePath) selectedFile = null
        scope.launch {
            withContext(Dispatchers.IO) { file.delete() }
            refreshKey++
        }
    }

    fun startPlaying() {
        val oldJob = animJob
        animJob = null
        isPlaying = true
        animJob = scope.launch {
            oldJob?.cancel()
            oldJob?.join()
            val durMs = totalDurationMs()
            val start = animatedProgress.value
            val segDur = (durMs * (1f - start)).toInt().coerceAtLeast(1)
            animatedProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = segDur, easing = LinearEasing),
            )
            isPlaying = false
        }
    }

    @Composable
    fun Tooltip(text: String, content: @Composable () -> Unit) {
        KitTooltip(text = text, content = content)
    }
}

/** The ATEM reachability poll, the remote-upload error dismissal and the media-pool fetch. */
@Composable
internal fun LowerThirdTabScope.LowerThirdAtemEffects() {
    // Reachability poll — one hello packet per cycle, only while this tab is composed.
    // Keyed on host/port so changing the IP in settings re-checks immediately,
    // no Test Connection required.
    LaunchedEffect(appSettings.atemSettings.host, appSettings.atemSettings.port) {
        pollAtem(appSettings.atemSettings.host, appSettings.atemSettings.port)
    }
    // Auto-dismiss a remote upload error after a while (success self-clears server-side)
    LaunchedEffect(remoteUpload?.error) {
        val errored = remoteUpload
        if (errored?.error != null) {
            delay(LOWER_THIRD_UPLOAD_ERROR_DISPLAY_MS)
            AtemUploadStatus.clear(errored.id)
        }
    }

    // Fetch media pool slot info + FPS when dialog opens or mode toggles
    LaunchedEffect(showAtemDialog, atemIsClip) {
        if (showAtemDialog) loadAtemMediaPool()
    }
}

/** Resolves a scheduled lower third to its file, tracks the composition load, and prepares the ATEM cache. */
@Composable
internal fun LowerThirdTabScope.LowerThirdSelectionEffects() {
    // When a schedule item is clicked, find the matching file by name.
    //
    // Keyed on the file list as well as the item, because the list arrives *after* the first
    // composition -- it is read off the UI thread. Without that key this ran once against an empty
    // list and never again, so an operator clicking a queued lower third got whatever was already
    // selected and went live with the wrong graphic.
    //
    // Resolved at most once per item, which is what the key alone would not give: the folder is
    // watched and rescanned whenever a file is added or removed, and re-running then would drag the
    // selection back onto the scheduled item after the operator had clicked something else. Clicking
    // the same schedule row again bumps `selectedLowerThirdItemVersion`, which is a new key and
    // deliberately does resolve again.
    LaunchedEffect(selectedLowerThirdItem, selectedLowerThirdItemVersion, lottieFiles) {
        val item = selectedLowerThirdItem ?: return@LaunchedEffect
        val resolveKey = item.id to selectedLowerThirdItemVersion
        if (resolvedSelection == resolveKey) return@LaunchedEffect
        val file = lottieFiles.find { it.nameWithoutExtension == item.presetLabel || it.name == item.presetLabel }
            ?: lottieFiles.find { it.nameWithoutExtension == item.presetId }
            // Not resolvable yet, or not at all -- either way leave the selection alone and let the
            // next list arrival try again.
            ?: return@LaunchedEffect
        resolvedSelection = resolveKey
        selectedFile = file
        animJob?.cancel()
        animJob = null
        animatedProgress.snapTo(0f)
        isPlaying = false
    }

    LaunchedEffect(composition) { if (composition != null) isCompositionLoading = false }
    LaunchedEffect(jsonContent) {
        if (jsonContent.isNotBlank()) {
            delay(LOWER_THIRD_COMPOSITION_LOAD_SETTLE_MS)
            isCompositionLoading = false
        }
    }

    // Reset when file changes
    LaunchedEffect(selectedFile) {
        animJob?.cancel()
        animJob = null
        animatedProgress.snapTo(0f)
        isPlaying = false
    }

    // Kick off (or attach to) cache preparation when the dialog opens or its mode changes,
    // and mirror the render progress into the dialog
    LaunchedEffect(showAtemDialog, atemIsClip, jsonContent, atemDetectedFps) {
        if (!showAtemDialog || jsonContent.isBlank()) return@LaunchedEffect
        followAtemPreparation()
    }
}
