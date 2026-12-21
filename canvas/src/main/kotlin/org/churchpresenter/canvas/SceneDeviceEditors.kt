package org.churchpresenter.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.core.models.scene.SceneSource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.ndi.NdiSourceInfo
import org.churchpresenter.sharedui.composables.LabeledCheckbox
import org.churchpresenter.sharedui.composables.mode
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.background_camera_option
import org.churchpresenter.strings.generated.resources.canvas_camera_connection
import org.churchpresenter.strings.generated.resources.canvas_camera_device
import org.churchpresenter.strings.generated.resources.canvas_camera_format
import org.churchpresenter.strings.generated.resources.canvas_camera_format_auto
import org.churchpresenter.strings.generated.resources.canvas_camera_is_screen_capture
import org.churchpresenter.strings.generated.resources.canvas_camera_mode_auto
import org.churchpresenter.strings.generated.resources.canvas_camera_refresh
import org.churchpresenter.strings.generated.resources.canvas_capture_height
import org.churchpresenter.strings.generated.resources.canvas_capture_interval
import org.churchpresenter.strings.generated.resources.canvas_capture_mode
import org.churchpresenter.strings.generated.resources.canvas_capture_mode_region
import org.churchpresenter.strings.generated.resources.canvas_capture_mode_window
import org.churchpresenter.strings.generated.resources.canvas_capture_refresh_windows
import org.churchpresenter.strings.generated.resources.canvas_capture_width
import org.churchpresenter.strings.generated.resources.canvas_capture_x
import org.churchpresenter.strings.generated.resources.canvas_capture_y
import org.churchpresenter.strings.generated.resources.canvas_clock_mode
import org.churchpresenter.strings.generated.resources.canvas_decklink_device
import org.churchpresenter.strings.generated.resources.canvas_decklink_io_warning
import org.churchpresenter.strings.generated.resources.canvas_ndi_low_bandwidth
import org.churchpresenter.strings.generated.resources.canvas_ndi_low_bandwidth_help
import org.churchpresenter.strings.generated.resources.canvas_ndi_none_found
import org.churchpresenter.strings.generated.resources.canvas_ndi_refresh
import org.churchpresenter.strings.generated.resources.canvas_ndi_runtime_missing
import org.churchpresenter.strings.generated.resources.canvas_ndi_searching
import org.churchpresenter.strings.generated.resources.canvas_ndi_source
import org.churchpresenter.strings.generated.resources.canvas_source_ndi
import org.churchpresenter.strings.generated.resources.canvas_source_screen_capture
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.jetbrains.compose.resources.stringResource

private const val MIN_CAPTURE_INTERVAL_MS = 33f
private const val MAX_CAPTURE_INTERVAL_MS = 1000f

/** Past the widest desktop of several 8K screens side by side. */
private const val MAX_CAPTURE_PIXELS = 65_535

/**
 * The scene sources that come from hardware, another window, or the network: a camera, a screen
 * capture and an NDI source.
 */

/**
 * Where an NDI layer's source is chosen.
 *
 * Discovery runs only while this panel is on screen — [SharedNdiSources] is acquired here and let
 * go on dispose — because a finder that is never closed keeps answering mDNS for a panel that was
 * shut an hour ago. The first look is done off the composition: it waits on the network, and doing
 * that inline would freeze the properties panel for a second every time a layer is selected.
 *
 * The configured source is always in the list even when discovery cannot see it. A source that is
 * powered off between services must not silently un-select itself from the scene the operator
 * built.
 */
@Composable
internal fun NdiProperties(
    source: SceneSource.NdiSource,
    onUpdate: (SceneSource) -> Unit,
    /** The NDI runtime the panel reports on; a test passes its own. */
    inputs: NetworkInputs = NetworkInputs.current,
    /** Where discovery is shared from; a test passes one over a fake library. */
    directory: NdiSourceDirectory = SharedNdiSources,
) {
    Text(
        stringResource(Res.string.canvas_source_ndi),
        style = AppTheme.typography.captionSemiBold,
        color = AppTheme.colors.onSurfaceVariant,
    )

    // Collected rather than read once: an operator who installs the runtime and presses "check
    // again" in Settings should see this panel come to life, not have to reselect the layer.
    val runtimeStatus by inputs.ndiStatus.collectAsState()
    if (!runtimeStatus.isReady) {
        Text(
            text = stringResource(Res.string.canvas_ndi_runtime_missing),
            color = AppTheme.colors.error,
            fontSize = AppTheme.typography.caption.fontSize,
            modifier = Modifier.padding(vertical = spacing04),
        )
        return
    }

    var discovered by remember { mutableStateOf<List<NdiSourceInfo>>(emptyList()) }
    var looked by remember { mutableStateOf(false) }
    // The panel looks the moment it opens, so it starts out busy — otherwise Refresh is live during
    // the first second, which is exactly when an impatient operator reaches for it.
    var looking by remember { mutableStateOf(true) }
    var looks by remember { mutableStateOf(0) }

    DisposableEffect(Unit) {
        directory.acquire()
        onDispose { directory.release() }
    }
    // One effect for the opening look and every refresh, so the two cannot drift apart — and so
    // both are cancelled with the panel rather than outliving it on a scope of their own.
    LaunchedEffect(looks) {
        looking = true
        discovered = withContext(Dispatchers.IO) { directory.sources() }
        looked = true
        looking = false
    }

    // Looks are serialised on the one finder, so a second press only queues another second of
    // waiting behind the first, with nothing on screen to say anything happened.
    StandardButton(
        text = stringResource(Res.string.canvas_ndi_refresh),
        onClick = { looks++ },
        modifier = Modifier.fillMaxWidth(),
        enabled = !looking,
    )

    val names = ndiSourceChoices(discovered, source.sourceName)
    if (names.isEmpty()) {
        Text(
            text = if (looked) {
                stringResource(Res.string.canvas_ndi_none_found)
            } else {
                stringResource(Res.string.canvas_ndi_searching)
            },
            color = AppTheme.colors.onSurfaceVariant,
            fontSize = AppTheme.typography.caption.fontSize,
            modifier = Modifier.padding(vertical = spacing04),
        )
    } else {
        Dropdown(
            entries = names.map { MenuEntry.Item(key = it, label = it) },
            selectedKey = source.sourceName,
            onSelect = { chosen -> onUpdate(ndiSourceOn(source, discovered, chosen)) },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.canvas_ndi_source),
        )
    }

    LabeledCheckbox(
        checked = source.lowBandwidth,
        onCheckedChange = { onUpdate(source.copy(lowBandwidth = it)) },
        label = stringResource(Res.string.canvas_ndi_low_bandwidth),
    )
    Text(
        text = stringResource(Res.string.canvas_ndi_low_bandwidth_help),
        color = AppTheme.colors.onSurfaceVariant,
        fontSize = AppTheme.typography.captionSmall.fontSize,
    )
}

/**
 * The names the picker offers: what discovery found, plus [configured] when it is not among them.
 *
 * The second half is the point. A source that is switched off, or that discovery has not seen yet,
 * would otherwise vanish from its own dropdown and the panel would show the layer as pointing at
 * nothing.
 */
internal fun ndiSourceChoices(discovered: List<NdiSourceInfo>, configured: String): List<String> {
    val names = discovered.map { it.name }
    return if (configured.isBlank() || configured in names) names else names + configured
}

/**
 * [source] pointed at [chosen], keeping the address discovery reported for it.
 *
 * The address is stored beside the name rather than instead of it: it is what lets a receiver reach
 * a source on another subnet, and it is the half that goes stale when DHCP moves the sender.
 */
internal fun ndiSourceOn(
    source: SceneSource.NdiSource,
    discovered: List<NdiSourceInfo>,
    chosen: String,
): SceneSource.NdiSource {
    val match = discovered.find { it.name == chosen }
    return source.copy(sourceName = chosen, sourceAddress = match?.address.orEmpty())
}

@Composable
internal fun CameraProperties(
    source: SceneSource.CameraSource,
    onUpdate: (SceneSource) -> Unit,
    /**
     * The machine this panel describes, or null to ask the real one.
     *
     * A test passes one: enumeration reports whatever hardware the recording machine happens to
     * have, so the committed image of this panel said "MacBook Pro Camera" on one and "Capture
     * screen 0" on another. Same seam, same reason, as `SongBackgroundLibrary`'s. Given a host, the
     * panel asks the machine nothing — not its cameras, not its ffmpeg, not the last enumeration.
     */
    host: CameraHost? = null,
) {
    Text(
        stringResource(Res.string.background_camera_option),
        style = AppTheme.typography.captionSemiBold,
        color = AppTheme.colors.onSurfaceVariant,
    )

    val deckLinkDeviceFormat = stringResource(Res.string.canvas_decklink_device)

    // Through the catalog, never `listCameraDevicesWithDeckLink` directly: that shells out to
    // ffmpeg, and on Windows to a PowerShell `Get-CimInstance` as well, so calling it from
    // composition — or from a click handler — blocked the UI thread for as long as those took. A
    // panel that hangs the app for seconds every time a camera source is selected is the reported
    // "Canvas tab is very hanging"; the catalog does the same work on IO and caches it.
    val catalog by CameraDeviceCatalog.devices.collectAsState()
    // Null only while the first enumeration has not answered; a supplied host has always answered.
    val known = host?.devices ?: catalog
    // Displays are dropped here rather than in the catalog: the catalog is what decides where a
    // *saved* device is now, and it has to keep seeing them. See `selectableCameras`.
    val offered = known.orEmpty().selectableCameras(keeping = source.deviceName)
    val scope = rememberCoroutineScope()

    // Never enumerated when the caller supplied the host, or the real hardware would land a moment
    // later and replace what the caller pinned.
    LaunchedEffect(deckLinkDeviceFormat) {
        if (host == null) CameraDeviceCatalog.refresh(deckLinkDeviceFormat)
    }

    StandardButton(
        text = stringResource(Res.string.canvas_camera_refresh),
        onClick = { scope.launch { CameraDeviceCatalog.refresh(deckLinkDeviceFormat) } },
        modifier = Modifier.fillMaxWidth(),
    )

    if (offered.isNotEmpty()) {
        val items = offered.map { it.displayName }
        Dropdown(
            entries = items.map { MenuEntry.Item(key = it, label = it) },
            selectedKey = selectedCameraName(offered, source),
            onSelect = { selected ->
                val device = offered.find { it.displayName == selected }
                if (device != null) {
                    onUpdate(cameraSourceOn(source, device))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.canvas_camera_device),
        )

        // Only reachable for a source saved before displays were dropped from the list, or one
        // hand-edited into a scene file. It keeps drawing — blacking out a working configuration
        // mid-service would be worse — but it says what it actually is.
        if (!source.isDeckLink && isScreenCaptureDevice(source.deviceName)) {
            Text(
                text = stringResource(Res.string.canvas_camera_is_screen_capture),
                color = AppTheme.colors.error,
                fontSize = AppTheme.typography.caption.fontSize,
                modifier = Modifier.padding(vertical = spacing04),
            )
        }

        if (source.isDeckLink && source.deckLinkIndex >= 0) {
            DeckLinkInputSettings(source, onUpdate, host?.deckLink ?: DeckLinkManagerInputs)
        } else if (source.devicePath.isNotEmpty() && !source.isDeckLink) {
            CameraFormatSettings(source, onUpdate, host?.formats ?: ::listCameraFormats)
        }
    }

    val osName = System.getProperty("os.name", "").lowercase()
    // Probed off the composition thread: `isFfmpegAvailable()` runs `ffmpeg -version` against each
    // candidate install path in turn, with a five-second timeout each. It starts `true` so the
    // "install ffmpeg" sentence never flashes up on a machine that has it.
    var probedFfmpeg by remember { mutableStateOf(true) }
    LaunchedEffect(host == null) {
        if (host == null) probedFfmpeg = withContext(Dispatchers.IO) { isFfmpegAvailable() }
    }

    // `known`, not `offered`: null means the first enumeration has not answered yet, which the hint
    // list treats as "say nothing" and must not be flattened into "no cameras found".
    CameraToolHints(
        osName = osName,
        devices = known,
        ffmpegAvailable = host?.ffmpegAvailable ?: probedFfmpeg,
        enumerator = if (host == null) CameraDeviceCatalog.lastEnumeration?.enumerator else null,
    )

    CameraPrivacyHint(osName)
}

/** A DeckLink input's connector and video mode, read off the card. */
@Composable
private fun DeckLinkInputSettings(
    source: SceneSource.CameraSource,
    onUpdate: (SceneSource) -> Unit,
    deckLink: DeckLinkInputs,
) {
    if (deckLink.isOutputActive(source.deckLinkIndex)) {
        Text(
            text = stringResource(Res.string.canvas_decklink_io_warning),
            color = AppTheme.colors.error,
            fontSize = AppTheme.typography.caption.fontSize,
            modifier = Modifier.padding(vertical = spacing04),
        )
    }

    var connections by remember { mutableStateOf<List<DeckLinkManager.VideoConnection>>(emptyList()) }
    var modes by remember { mutableStateOf<List<DeckLinkManager.InputMode>>(emptyList()) }

    LaunchedEffect(source.deckLinkIndex) {
        withContext(Dispatchers.IO) {
            connections = deckLink.videoConnections(source.deckLinkIndex)
            modes = deckLink.inputModes(source.deckLinkIndex)
        }
    }

    LaunchedEffect(connections, source.videoConnection) {
        if (source.videoConnection == 0 && connections.isNotEmpty()) {
            onUpdate(source.copy(videoConnection = connections.first().value))
        }
    }

    if (connections.isNotEmpty()) {
        val connItems = connections.map { it.name }
        Dropdown(
            entries = connItems.map { MenuEntry.Item(key = it, label = it) },
            selectedKey = selectedConnectionName(connections, source.videoConnection),
            onSelect = { selected ->
                val conn = connections.find { it.name == selected }
                if (conn != null) {
                    onUpdate(source.copy(videoConnection = conn.value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.canvas_camera_connection),
        )
    }

    val autoLabel = stringResource(Res.string.canvas_camera_mode_auto)
    val modeItems = listOf(autoLabel) + modes.map { it.name }
    Dropdown(
        entries = modeItems.map { MenuEntry.Item(key = it, label = it) },
        selectedKey = selectedModeName(modes, source.videoFormat, autoLabel),
        onSelect = { selected ->
            if (selected == autoLabel) {
                onUpdate(source.copy(videoFormat = ""))
            } else {
                val mode = modes.find { it.name == selected }
                if (mode != null) {
                    onUpdate(source.copy(videoFormat = mode.encodedValue))
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(Res.string.canvas_clock_mode),
    )
}

/** A webcam's capture format, from what the device reports it offers. */
@Composable
private fun CameraFormatSettings(
    source: SceneSource.CameraSource,
    onUpdate: (SceneSource) -> Unit,
    listFormats: (devicePath: String, deviceName: String) -> List<CameraFormat>,
) {
    var formats by remember { mutableStateOf<List<CameraFormat>>(emptyList()) }
    LaunchedEffect(source.devicePath) {
        formats = withContext(Dispatchers.IO) {
            listFormats(source.devicePath, source.deviceName)
        }
    }

    val autoLabel = stringResource(Res.string.canvas_camera_format_auto)
    val formatItems = listOf(autoLabel) + formats.map { it.displayName }
    Dropdown(
        entries = formatItems.map { MenuEntry.Item(key = it, label = it) },
        selectedKey = selectedFormatName(formats, source.videoFormat, autoLabel),
        onSelect = { selected ->
            if (selected == autoLabel) {
                onUpdate(source.copy(videoFormat = ""))
            } else {
                val fmt = formats.find { it.displayName == selected }
                if (fmt != null) {
                    onUpdate(source.copy(videoFormat = fmt.encodedValue))
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(Res.string.canvas_camera_format),
    )
}

/** Whatever [cameraHintStringRes] decides is worth saying about this machine's camera tooling. */
@Composable
private fun CameraToolHints(
    osName: String,
    devices: List<CameraDevice>?,
    ffmpegAvailable: Boolean,
    enumerator: CameraEnumerator?,
) {
    cameraHintStringRes(osName, devices, ffmpegAvailable, enumerator).forEach { hint ->
        Text(
            stringResource(hint),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurfaceVariant,
        )
    }
}

@Composable
internal fun ScreenCaptureProperties(
    source: SceneSource.ScreenCaptureSource,
    onUpdate: (SceneSource) -> Unit,
    /** The desktop's open windows, as the picker lists them; a test passes its own. */
    listWindows: () -> List<WindowInfo> = ::listOpenWindows,
) {
    Text(
        stringResource(Res.string.canvas_source_screen_capture),
        style = AppTheme.typography.captionSemiBold,
        color = AppTheme.colors.onSurfaceVariant,
    )
    val regionLabel = stringResource(Res.string.canvas_capture_mode_region)
    val windowLabel = stringResource(Res.string.canvas_capture_mode_window)
    Dropdown(
        entries = listOf(regionLabel, windowLabel).map { MenuEntry.Item(key = it, label = it) },
        selectedKey = if (source.captureMode == "window") windowLabel else regionLabel,
        onSelect = {
            val mode = if (it == windowLabel) "window" else "region"
            onUpdate(source.copy(captureMode = mode))
        },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(Res.string.canvas_capture_mode),
    )
    if (source.captureMode == "window") {
        var windows by remember { mutableStateOf(listWindows()) }
        val windowTitles = windows.map { it.title }

        StandardButton(
            text = stringResource(Res.string.canvas_capture_refresh_windows),
            onClick = { windows = listWindows() },
            modifier = Modifier.fillMaxWidth(),
        )

        if (windowTitles.isNotEmpty()) {
            Dropdown(
                entries = windowTitles.map { MenuEntry.Item(key = it, label = it) },
                selectedKey = if (source.windowTitle in windowTitles) source.windowTitle else windowTitles.first(),
                onSelect = { selected ->
                    val win = windows.find { it.title == selected }
                    val idStr = if (win != null && win.id != 0L) "0x%x".format(win.id) else ""
                    onUpdate(source.copy(windowTitle = selected, windowId = idStr))
                },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(Res.string.canvas_capture_mode_window),
            )
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing04)) {
            PropertyIntField(
                stringResource(Res.string.canvas_capture_x),
                source.captureX,
                0..MAX_CAPTURE_PIXELS,
                Modifier.weight(1f),
            ) { onUpdate(source.copy(captureX = it)) }
            PropertyIntField(
                stringResource(Res.string.canvas_capture_y),
                source.captureY,
                0..MAX_CAPTURE_PIXELS,
                Modifier.weight(1f),
            ) { onUpdate(source.copy(captureY = it)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing04)) {
            PropertyIntField(
                stringResource(Res.string.canvas_capture_width),
                source.captureWidth,
                1..MAX_CAPTURE_PIXELS,
                Modifier.weight(1f),
            ) { onUpdate(source.copy(captureWidth = it)) }
            PropertyIntField(
                stringResource(Res.string.canvas_capture_height),
                source.captureHeight,
                1..MAX_CAPTURE_PIXELS,
                Modifier.weight(1f),
            ) { onUpdate(source.copy(captureHeight = it)) }
        }
    }
    PropertySliderWithInput(
        stringResource(Res.string.canvas_capture_interval),
        source.captureInterval.toFloat(),
        MIN_CAPTURE_INTERVAL_MS,
        MAX_CAPTURE_INTERVAL_MS,
        "ms",
    ) { v ->
        onUpdate(source.copy(captureInterval = v.toInt()))
    }
}
