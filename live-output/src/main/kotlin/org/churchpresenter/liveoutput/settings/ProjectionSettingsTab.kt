package org.churchpresenter.liveoutput.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.canvas.DeckLinkManager
import org.churchpresenter.core.models.scene.Scene
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Menu
import org.churchpresenter.hosanna.composables.field.MenuItem
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.liveoutput.NdiManager
import org.churchpresenter.liveoutput.OmtManager
import org.churchpresenter.media.composables.VlcAudioDevice
import org.churchpresenter.media.composables.detectVlcInstallPath
import org.churchpresenter.media.composables.isVlcAvailable
import org.churchpresenter.media.composables.isVlcLoadFailed
import org.churchpresenter.media.composables.listVlcAudioDevices
import org.churchpresenter.media.composables.recheckVlcAvailability
import org.churchpresenter.media.composables.vlcCustomPath
import org.churchpresenter.ndi.NdiRuntimeStatus
import org.churchpresenter.omt.OmtRuntimeStatus
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.isScreenUnused
import org.churchpresenter.settings.screenKey
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.NumberSettingsTextField
import org.churchpresenter.sharedui.composables.ScanningRow
import org.churchpresenter.sharedui.composables.SettingsScrollbar
import org.churchpresenter.sharedui.composables.SettingsScrollbarGutter
import org.churchpresenter.sharedui.composables.SettingsSection
import org.churchpresenter.sharedui.composables.TvScreenBox
import org.churchpresenter.sharedui.composables.tvScreenBoxWidthFor
import org.churchpresenter.sharedui.utils.DevFlags
import org.churchpresenter.sharedui.utils.LocalSimulateMissingOutputs
import org.churchpresenter.sharedui.utils.previewOutputSize
import org.churchpresenter.sharedui.utils.simulatedOutputCount
import org.churchpresenter.sharedui.utils.simulatesOutputs
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.audio_output
import org.churchpresenter.strings.generated.resources.audio_output_default
import org.churchpresenter.strings.generated.resources.audio_output_device
import org.churchpresenter.strings.generated.resources.bottom
import org.churchpresenter.strings.generated.resources.display_not_used
import org.churchpresenter.strings.generated.resources.key_output_none
import org.churchpresenter.strings.generated.resources.left
import org.churchpresenter.strings.generated.resources.loading
import org.churchpresenter.strings.generated.resources.media_vlc_install
import org.churchpresenter.strings.generated.resources.media_vlc_load_failed
import org.churchpresenter.strings.generated.resources.media_vlc_required
import org.churchpresenter.strings.generated.resources.projection_position_help
import org.churchpresenter.strings.generated.resources.right
import org.churchpresenter.strings.generated.resources.screen
import org.churchpresenter.strings.generated.resources.top
import org.churchpresenter.strings.generated.resources.vlc_browse
import org.churchpresenter.strings.generated.resources.vlc_custom_path
import org.churchpresenter.strings.generated.resources.vlc_directory_chooser_title
import org.churchpresenter.strings.generated.resources.vlc_path_invalid
import org.churchpresenter.strings.generated.resources.window_position
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import java.awt.GraphicsEnvironment
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString

private const val HALF_WIDTH = 0.5f

/** Test handle for the Audio Output card's device dropdown. */
internal const val AUDIO_DEVICE_BUTTON_TAG = "projection_audio_device"

/** Cap on the Window Position mockup, so a portrait output cannot balloon the row of inset fields. */
private val WINDOW_POSITION_MOCK_MAX_HEIGHT = 220.dp

/**
 * One physical display, reduced to what this tab needs of it: its index in the device list (which is
 * what gets stored as a `targetDisplay`), whether it is the primary monitor, and its bounds.
 */
data class DetectedScreen(
    val index: Int,
    val isPrimary: Boolean,
    val boundsX: Int = Int.MIN_VALUE,
    val boundsY: Int = Int.MIN_VALUE,
    val boundsW: Int = 0,
    val boundsH: Int = 0,
) {
    /** What a name typed for this monitor is stored against — see [ProjectionSettings.screenNames]. */
    val key: String get() = screenKey(boundsX, boundsY, boundsW, boundsH)
}

/**
 * The real display list, read from AWT.
 *
 * Enumerating screens needs a windowing system, so this one call is what [ProjectionSettingsTab]
 * takes as a parameter rather than doing inline: it is the only part of the tab that cannot run
 * without a display, and hoisting it lets everything built on top of it — slot allocation, the
 * target and key-output menus, the whole assignment grid — be exercised against a stand-in list.
 */
fun detectScreensFromAwt(): List<DetectedScreen> {
    val environment = GraphicsEnvironment.getLocalGraphicsEnvironment()
    val primary = environment.defaultScreenDevice
    return environment.screenDevices.mapIndexed { index, device ->
        val bounds = device.defaultConfiguration.bounds
        DetectedScreen(
            index = index,
            isPrimary = device == primary,
            boundsX = bounds.x,
            boundsY = bounds.y,
            boundsW = bounds.width,
            boundsH = bounds.height,
        )
    }
}

/**
 * How a display is named in a menu: the operator's own name for it, else its number, and always its
 * geometry — which is what tells two displays apart when they are named alike or not at all.
 */
internal fun displayLabel(name: String, number: Int, screen: DetectedScreen): String {
    val head = name.ifEmpty { "Display $number" }
    return "$head (${screen.boundsW}x${screen.boundsH} @ ${screen.boundsX},${screen.boundsY})"
}

/**
 * The same, shortened to fit the button face.
 *
 * A name stands on its own there — the operator chose it to be recognisable — while a numbered
 * display keeps its resolution, which is all that distinguishes "D1" from "D2" at a glance.
 */
internal fun displayShortLabel(name: String, number: Int, screen: DetectedScreen): String =
    name.ifEmpty { "D$number (${screen.boundsW}x${screen.boundsH})" }

/** One selectable output target: None, a physical display, or a DeckLink device. */
data class DisplayOption(
    val label: String,
    val shortLabel: String = label,
    val targetDisplay: Int, // -2 = none, 0+ = display/device index
    val targetType: String, // "screen" or "decklink"
    val boundsX: Int = Int.MIN_VALUE,
    val boundsY: Int = Int.MIN_VALUE,
    val boundsW: Int = 0,
    val boundsH: Int = 0,
    /** A monitor marked "Don't use": still listed, and picking it clears the mark. */
    val unused: Boolean = false,
)

@Composable
fun ProjectionSettingsTab(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    /** The companion server's address, which a Browser Source's overlay URL starts with; blank while it is off. */
    serverUrl: String,
    onIdentifyScreen: () -> Unit = {},
    onIdentifyBrowserSource: (Int) -> Unit = {},
    onIdentifyNdi: (Int) -> Unit = {},
    onIdentifyOmt: (Int) -> Unit = {},
    scenes: List<Scene> = emptyList(),
    detectScreens: () -> List<DetectedScreen> = ::detectScreensFromAwt,
    /**
     * What the app found when it looked for an NDI runtime, and how many receivers each output has.
     *
     * Parameters for the same reason [detectScreens] is one: both read the machine the app is
     * running on, and a screenshot that reads them draws whatever that machine happens to have.
     */
    ndiStatus: @Composable () -> NdiRuntimeStatus = { NdiManager.status.collectAsState().value },
    ndiReceiverCount: (Int) -> Int = NdiManager::connectionCount,
    /** The OMT card's counterparts of [ndiStatus] and [ndiReceiverCount], for the same reason. */
    omtStatus: @Composable () -> OmtRuntimeStatus = { OmtManager.status.collectAsState().value },
    omtReceiverCount: (Int) -> Int = OmtManager::receiverCount,
    omtAddressOf: (Int) -> String = OmtManager::addressOf,
    /**
     * Which ffmpeg the Camera Capture card reports, for the same reason [ndiStatus] is a parameter:
     * it runs `ffmpeg -version` against the machine, and whether that machine has one decides how
     * many buttons the card draws.
     */
    ffmpegProbe: () -> FfmpegStatus = ::probeFfmpeg,
    /**
     * Whether VLC is installed, and what it says its audio outputs are — the last two reads of the
     * machine this tab makes, and parameters for the same reason [ffmpegProbe] is one.
     *
     * Both are needed, not just the first. A test that pinned only [vlcProbe] would force the card
     * open and then let [audioDeviceProbe] enumerate the real outputs of whichever machine is
     * running the suite, so the menu's contents would still be the host's. Between them the Audio
     * Output card draws the same on every machine.
     */
    vlcProbe: () -> Boolean = { isVlcAvailable },
    audioDeviceProbe: () -> List<VlcAudioDevice> = ::listVlcAudioDevices,
    /**
     * VLC asked again once a folder is chosen for it: a parameter for the reason [vlcProbe] is one,
     * and the heavier read of the two, since it loads libvlc from wherever the search now leads.
     */
    vlcRecheck: () -> Boolean = ::recheckVlcAvailability,
    /** Whether this is a release build: a developer build with no real screen lists the dev fallback window. */
    isRelease: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    val proj = settings.projectionSettings

    // The Window Position mockup stands for the projection output, so it takes that output's shape
    // rather than whatever the layout's width happened to make it.
    val windowMockAspect = previewOutputSize(settings).aspectRatio

    // Detect physical screens; exclude the primary monitor from presenter targets.
    val screenDevicesAll = remember { detectScreens() }
    val detectedScreens = screenDevicesAll.size
    // Listed again off the event thread each time the page opens, so a card plugged in since shows up.
    val deckLinkDevices = DeckLinkManager.knownDevices.collectAsState().value.orEmpty()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { DeckLinkManager.listDevices() } }
    val deckLinkDeviceCount = deckLinkDevices.size
    val realWindowCount = screenDevicesAll.count { !it.isPrimary } + deckLinkDeviceCount
    // Dev convenience: mirrors Main.kt's devWindowedFallback — on a single-monitor dev machine
    // with no DeckLink device, Main.kt opens an extra windowed "dev" output at assignment slot 0.
    // Without this, that window would have no row here to configure it.
    val developmentFallback = !isRelease || DevFlags.forceDevWindow
    val simulateMissing = LocalSimulateMissingOutputs.current
    val simulatedCount =
        simulatedOutputCount(realWindowCount, proj.devWindowCount, developmentFallback, simulateMissing)
    val devWindowedFallback = simulatedCount > 0
    // Whether the Simulate Outputs count is offered: with real outputs it can be at or under their
    // number, simulating none, and still has to be there to raise.
    val simulationOn = simulatesOutputs(realWindowCount, developmentFallback, simulateMissing)
    val devWindowCount = proj.devWindowCount.coerceAtLeast(1)
    val presenterWindowCount = realWindowCount + simulatedCount

    // Extend the assignments list and resolve any unassigned (-1 auto) to actual non-primary displays.
    val nonPrimaryDevices = remember(screenDevicesAll) {
        screenDevicesAll.filter { !it.isPrimary }
    }
    LaunchedEffect(presenterWindowCount, nonPrimaryDevices) {
        reconcileAssignments(
            proj.screenAssignments,
            presenterWindowCount,
            nonPrimaryDevices,
            screenDevicesAll,
            proj.fallbackProfileId,
            proj.unusedScreens,
        )
            ?.let { reconciled ->
                onSettingsChange { s ->
                    s.copy(projectionSettings = s.projectionSettings.copy(screenAssignments = reconciled))
                }
            }
    }

    val numScreens = presenterWindowCount
    val screenAssignments = (0 until numScreens).map { proj.getAssignment(it) }

    // Display target options are built below; the type is top-level so the extracted
    // ScreenAssignmentCard can take them as a parameter.

    val noneLabel = stringResource(Res.string.key_output_none)
    val notUsedLabel = stringResource(Res.string.display_not_used)
    val displayOptions = rememberDisplayOptions(screenDevicesAll, deckLinkDevices, noneLabel, notUsedLabel, proj)

    // Shared column widths — used by both the Screen Assignment table (Card 1) and the
    // Browser Source Outputs table (Card 1.5) so their columns line up the same way.
    // Reserves 2 lines of bodySmall (16.sp line height) so single-line labels (Bible, display
    // mode, etc.) sit flush with the bottom of the tallest label (e.g. "Pictures/Presentation",
    // which wraps to 2 lines) — keeping every checkbox/radio button in the row aligned.

    val scrollState = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.surfaceVariant)
            .padding(spacing12),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(end = SettingsScrollbarGutter),
            verticalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            ScreenAssignmentCard(
                settings = settings,
                onSettingsChange = onSettingsChange,
                onIdentifyScreen = onIdentifyScreen,
                scenes = scenes,
                screenDevicesAll = screenDevicesAll,
                detectedScreens = detectedScreens,
                devWindowCount = devWindowCount,
                devWindowedFallback = devWindowedFallback,
                simulationOn = simulationOn,
                realWindowCount = realWindowCount,
                presenterWindowCount = presenterWindowCount,
                numScreens = numScreens,
                screenAssignments = screenAssignments,
                displayOptions = displayOptions,
            )

            BrowserSourceOutputsCard(
                settings = settings,
                onSettingsChange = onSettingsChange,
                serverUrl = serverUrl,
                onIdentifyBrowserSource = onIdentifyBrowserSource,
            )

            NdiOutputsCard(
                onIdentifyNdi = onIdentifyNdi,
                status = ndiStatus(),
                receiverCount = ndiReceiverCount,
                settings = settings,
                onSettingsChange = onSettingsChange,
            )

            OmtOutputsCard(
                settings = settings,
                onSettingsChange = onSettingsChange,
                onIdentifyOmt = onIdentifyOmt,
                status = omtStatus(),
                receiverCount = omtReceiverCount,
                addressOf = omtAddressOf,
            )

            // ── Card 2: Audio Output ─────────────────────────────────────────────────
            AudioOutputCard(proj, vlcProbe, audioDeviceProbe, vlcRecheck, onSettingsChange)

            // ── Card 3: Camera Capture ───────────────────────────────────────────────
            FfmpegCard(settings = settings, onSettingsChange = onSettingsChange, onProbe = ffmpegProbe)

            // ── Card 4: Window Position ──────────────────────────────────────────────
            WindowPositionCard(proj, windowMockAspect, onSettingsChange)
        }
        SettingsScrollbar(scrollState)
    }
}

/**
 * Where the presenter window sits: four inset fields laid out around a picture of the screen.
 *
 * Its own composable because the tab that held it is the one detekt measures, and because the four
 * fields are one control repeated -- keeping them together is what makes it obvious that each
 * writes its own edge.
 */
@Composable
private fun WindowPositionCard(
    proj: ProjectionSettings,
    windowMockAspect: Float,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    SettingsSection(title = stringResource(Res.string.window_position)) {
        // Visual representation box with position fields
        Column(
            modifier = Modifier.fillMaxWidth(HALF_WIDTH),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top position
            NumberSettingsTextField(
                label = stringResource(Res.string.top),
                initialText = proj.windowTop,
                onValueChange = { value ->
                    onSettingsChange { s ->
                        s.copy(projectionSettings = s.projectionSettings.copy(windowTop = value))
                    }
                },
                range = 0..10000,
            )

            // Middle row - Left, TV, Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left position
                NumberSettingsTextField(
                    label = stringResource(Res.string.left),
                    initialText = proj.windowLeft,
                    onValueChange = { value ->
                        onSettingsChange { s ->
                            s.copy(projectionSettings = s.projectionSettings.copy(windowLeft = value))
                        }
                    },
                    range = 0..10000,
                )

                TvScreenBox(
                    // `weight` stays first so it lands on TvScreenBox's own outermost node; the cap
                    // after it only stops a portrait output ballooning the row of inset fields.
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = spacing08)
                        .widthIn(max = tvScreenBoxWidthFor(WINDOW_POSITION_MOCK_MAX_HEIGHT, windowMockAspect)),
                    screenAspectRatio = windowMockAspect,
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(Res.string.screen),
                            style = AppTheme.typography.captionSmall,
                            color = AppTheme.colors.onSurfaceVariant,
                        )
                    }
                }

                // Right position
                NumberSettingsTextField(
                    label = stringResource(Res.string.right),
                    initialText = proj.windowRight,
                    onValueChange = { value ->
                        onSettingsChange { s ->
                            s.copy(projectionSettings = s.projectionSettings.copy(windowRight = value))
                        }
                    },
                    range = 0..10000,
                )
            }

            // Bottom position
            NumberSettingsTextField(
                label = stringResource(Res.string.bottom),
                initialText = proj.windowBottom,
                onValueChange = { value ->
                    onSettingsChange { s ->
                        s.copy(projectionSettings = s.projectionSettings.copy(windowBottom = value))
                    }
                },
                range = 0..10000,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Help text
        Text(
            text = stringResource(Res.string.projection_position_help),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The Audio Output card: which device the player opens, and where VLC lives.
 *
 * Its own composable so the tab that holds it stays readable, and because the three pieces of state
 * below are shared by both halves -- the dropdown reads `vlcDetected`, and the path picker is what
 * can change it.
 */
@Composable
private fun AudioOutputCard(
    proj: ProjectionSettings,
    vlcProbe: () -> Boolean,
    audioDeviceProbe: () -> List<VlcAudioDevice>,
    vlcRecheck: () -> Boolean,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    SettingsSection(title = stringResource(Res.string.audio_output)) {
        var vlcDetected by remember { mutableStateOf(vlcProbe()) }
        var vlcPathText by remember { mutableStateOf(proj.vlcPath) }
        var vlcPathError by remember { mutableStateOf(false) }

        // Asks VLC itself -- the slowest thing this dialog does, and it used to happen inline in
        // composition, so opening the Projection tab stalled on it.
        LaunchedEffect(Unit) {
            if (vlcPathText.isBlank()) {
                val detected = withContext(Dispatchers.IO) { detectVlcInstallPath() }
                if (vlcPathText.isBlank()) vlcPathText = detected
            }
        }

        AudioDeviceRow(vlcDetected, proj, audioDeviceProbe, onSettingsChange)
        VlcPathRow(vlcPathText, vlcPathError, vlcRecheck, onSettingsChange) { chosen, detected ->
            vlcPathText = chosen
            vlcDetected = detected
            vlcPathError = !detected && chosen.isNotBlank()
        }
    }
}

/** The device dropdown, or the message that says why there is none. */
@Composable
private fun AudioDeviceRow(
    vlcDetected: Boolean,
    proj: ProjectionSettings,
    audioDeviceProbe: () -> List<VlcAudioDevice>,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    if (vlcDetected) {
        // Null while VLC is being asked. The configured device's own name only exists in this
        // list, so an empty list would label it "Default" — a wrong answer, not a pending one.
        val audioDevices by produceState<List<VlcAudioDevice>?>(null, vlcDetected) {
            value = withContext(Dispatchers.IO) { audioDeviceProbe() }
        }
        val defaultLabel = stringResource(Res.string.audio_output_default)

        if (audioDevices == null) {
            ScanningRow(stringResource(Res.string.loading))
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                Text(
                    text = stringResource(Res.string.audio_output_device),
                    style = AppTheme.typography.body,
                    color = AppTheme.colors.onSurface,
                )

                Box {
                    var expanded by remember { mutableStateOf(false) }
                    val currentDevice = audioDevices.orEmpty().find { it.id == proj.audioOutputDeviceId }
                    val currentLabel = currentDevice?.description ?: defaultLabel

                    // Tagged because the button's own text is the selected device's name, which is
                    // also what the matching menu item reads -- and with no device selected both
                    // read "System Default". There is no text that picks out the button alone.
                    StandardButton(
                        text = currentLabel,
                        onClick = { expanded = true },
                        modifier = Modifier.testTag(AUDIO_DEVICE_BUTTON_TAG),
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                    )
                    Menu(
                        expanded = expanded,
                        onDismiss = { expanded = false },
                    ) {
                        // System default option
                        MenuItem(
                            label = defaultLabel,
                            onClick = {
                                expanded = false
                                onSettingsChange { s ->
                                    s.copy(projectionSettings = s.projectionSettings.copy(audioOutputDeviceId = ""))
                                }
                            },
                        )
                        // VLC-detected devices
                        audioDevices.orEmpty().forEach { device ->
                            MenuItem(
                                label = device.description,
                                onClick = {
                                    expanded = false
                                    onSettingsChange { s ->
                                        s.copy(
                                            projectionSettings = s.projectionSettings.copy(
                                                audioOutputDeviceId = device.id,
                                            ),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    AppTheme.colors.errorContainer.copy(alpha = 0.3f),
                    AppTheme.shapes.tag,
                )
                .padding(spacing12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing08),
        ) {
            Column {
                Text(
                    text = stringResource(Res.string.media_vlc_required),
                    style = AppTheme.typography.body,
                    color = AppTheme.colors.onSurface,
                )
                Text(
                    text = if (isVlcLoadFailed) {
                        stringResource(Res.string.media_vlc_load_failed)
                    } else {
                        stringResource(Res.string.media_vlc_install)
                    },
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Where VLC is, for a machine that keeps it somewhere this app does not look.
 *
 * [onChosen] carries both the path and what re-probing made of it, because the card above owns the
 * `vlcDetected` the dropdown reads -- browsing to a real VLC has to switch that card over.
 */
@Composable
private fun VlcPathRow(
    vlcPathText: String,
    vlcPathError: Boolean,
    recheck: () -> Boolean,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onChosen: (path: String, detected: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pathChooser = LocalPathChooser.current
    // Custom VLC path picker
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = stringResource(Res.string.vlc_custom_path),
        style = AppTheme.typography.caption,
        color = AppTheme.colors.onSurfaceVariant,
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        modifier = Modifier.fillMaxWidth(),
    ) {
        TextField(
            value = vlcPathText,
            onValueChange = {},
            readOnly = true,
            placeholder = stringResource(Res.string.vlc_directory_chooser_title),
            error = if (vlcPathError) stringResource(Res.string.vlc_path_invalid) else null,
            modifier = Modifier.weight(1f),
        )
        StandardButton(
            text = stringResource(Res.string.vlc_browse),
            onClick = {
                scope.launch {
                    val file = pathChooser.choose(
                        start = Path(vlcPathText),
                        title = getString(Res.string.vlc_directory_chooser_title),
                        directory = true,
                    )
                    if (file != null) {
                        val selectedPath = file.absolutePathString()
                        vlcCustomPath = selectedPath
                        onSettingsChange { s ->
                            s.copy(projectionSettings = s.projectionSettings.copy(vlcPath = selectedPath))
                        }
                        // Re-probed here rather than by the caller: the answer depends on the path just
                        // chosen, and the card above needs both to decide what to draw.
                        onChosen(selectedPath, recheck())
                    }
                }
            },
        )
    }
}

/**
 * Every target a row's display dropdown can offer: None, each non-primary monitor, each DeckLink.
 *
 * Keyed on the things that change what it says -- the device list, the word for None, the names
 * the operator has given monitors and which of them are marked unused -- so renaming one rebuilds
 * the menu and nothing else does. A monitor marked unused is still offered, its label followed by
 * [notUsedLabel], so picking it is how the mark is cleared.
 */
@Composable
private fun rememberDisplayOptions(
    screenDevicesAll: List<DetectedScreen>,
    deckLinkDevices: List<DeckLinkManager.DeckLinkDevice>,
    noneLabel: String,
    notUsedLabel: String,
    proj: ProjectionSettings,
): List<DisplayOption> {
    val screenNames = proj.screenNames
    val unusedScreens = proj.unusedScreens
    return remember(screenDevicesAll, deckLinkDevices, noneLabel, notUsedLabel, screenNames, unusedScreens) {
        val options = mutableListOf<DisplayOption>()
        options.add(
            DisplayOption(
                label = noneLabel,
                targetDisplay = Constants.KEY_TARGET_NONE,
                targetType = Constants.TARGET_TYPE_SCREEN,
            ),
        )
        // Add physical displays, skipping the primary monitor
        var displayNum = 1
        for (screen in screenDevicesAll) {
            if (screen.isPrimary) continue
            // A renamed monitor is named in the menu too: the whole point of calling it "Foyer TV"
            // is not having to remember which of three geometries that is.
            val named = proj.screenName(screen.key)
            val unused = proj.isScreenUnused(screen.key)
            // "Display 2 (3840x2160 @ 3200,0) — not used"
            val marked: (String) -> String = { if (unused) "$it — $notUsedLabel" else it }
            options.add(
                DisplayOption(
                    label = marked(displayLabel(named, displayNum, screen)),
                    shortLabel = marked(displayShortLabel(named, displayNum, screen)),
                    targetDisplay = screen.index,
                    targetType = Constants.TARGET_TYPE_SCREEN,
                    boundsX = screen.boundsX,
                    boundsY = screen.boundsY,
                    boundsW = screen.boundsW,
                    boundsH = screen.boundsH,
                    unused = unused,
                ),
            )
            displayNum++
        }
        // The DeckLink devices as last listed -- the page lists them again off the event thread when it opens.
        deckLinkDevices.forEachIndexed { i, device ->
            options.add(
                DisplayOption(
                    label = "DeckLink ${i + 1}: ${device.name}",
                    shortLabel = "DK${i + 1}: ${device.name}",
                    targetDisplay = device.index,
                    targetType = Constants.TARGET_TYPE_DECKLINK,
                ),
            )
        }
        options.toList()
    }
}

/**
 * The stored assignment list grown to [presenterWindowCount] and reconciled against the displays
 * actually attached, or null when it already matches and nothing needs writing.
 *
 * A plain function rather than the body of the `LaunchedEffect` that calls it: none of this needs a
 * composition, and every decision in it -- which slot gets which monitor, what an `auto` slot
 * resolves to when there is no monitor left for it, what happens to a slot whose monitor has been
 * unplugged -- is one a test can drive directly.
 *
 * Bounds are cleared alongside the target in both reset paths, and that is load-bearing: a slot that
 * later stands in as a dev fallback window would otherwise go on reporting the resolution of the
 * monitor it used to drive, because `outputSizeOf` prefers real bounds whenever they are non-zero.
 *
 * A slot added here follows [fallbackProfileId]; left null it would follow no profile at all.
 *
 * A monitor in [unusedScreens] is never handed to a slot by position -- the picks skip it.
 */
internal fun reconcileAssignments(
    stored: List<ScreenAssignment>,
    presenterWindowCount: Int,
    nonPrimaryDevices: List<DetectedScreen>,
    allDevices: List<DetectedScreen>,
    fallbackProfileId: String,
    unusedScreens: Collection<String> = emptyList(),
): List<ScreenAssignment>? {
    var changed = false
    val assignments = stored.toMutableList()
    val usableDevices = nonPrimaryDevices.filterNot { it.key in unusedScreens }
    while (assignments.size < presenterWindowCount) {
        val npIdx = assignments.size
        val device = usableDevices.getOrNull(npIdx)
        assignments.add(
            ScreenAssignment(
                targetDisplay = device?.index ?: Constants.KEY_TARGET_NONE,
                targetBoundsX = device?.boundsX ?: Int.MIN_VALUE,
                targetBoundsY = device?.boundsY ?: Int.MIN_VALUE,
                targetBoundsW = device?.boundsW ?: 0,
                targetBoundsH = device?.boundsH ?: 0,
                activeProfileId = fallbackProfileId,
            ),
        )
        changed = true
    }
    for (idx in assignments.indices) {
        val current = assignments[idx]
        // Only resolve auto (-1) to actual display; preserve none (-2)
        if (current.targetDisplay == -1) {
            val device = usableDevices.getOrNull(idx)
            assignments[idx] = if (device != null) {
                current.copy(
                    targetDisplay = device.index,
                    targetBoundsX = device.boundsX,
                    targetBoundsY = device.boundsY,
                    targetBoundsW = device.boundsW,
                    targetBoundsH = device.boundsH,
                )
            } else {
                // No physical display available for this slot (e.g. DeckLink-only) — set to
                // None and clear its bounds, or a slot that later stands in as a dev fallback
                // window keeps reporting the display it used to drive instead of its own
                // configured devWindowWidth/Height (outputSizeOf prefers real bounds whenever
                // they are non-zero).
                current.copy(
                    targetDisplay = Constants.KEY_TARGET_NONE,
                    targetBoundsX = Int.MIN_VALUE,
                    targetBoundsY = Int.MIN_VALUE,
                    targetBoundsW = 0,
                    targetBoundsH = 0,
                )
            }
            changed = true
        } else if (
            current.targetType == Constants.TARGET_TYPE_SCREEN &&
            current.targetDisplay >= 0 &&
            allDevices.none { it.index == current.targetDisplay }
        ) {
            // An explicit (non-auto) display index that no longer corresponds to an attached
            // monitor — unplugged, or this machine has fewer screens than when it was saved.
            // Same reset as the auto case above, and for the same reason: leaving the stale
            // targetBoundsW/H in place makes a slot that now stands in as a dev fallback
            // window permanently report the disconnected monitor's old resolution.
            assignments[idx] = current.copy(
                targetDisplay = Constants.KEY_TARGET_NONE,
                targetBoundsX = Int.MIN_VALUE,
                targetBoundsY = Int.MIN_VALUE,
                targetBoundsW = 0,
                targetBoundsH = 0,
            )
            changed = true
        }
    }
    return assignments.takeIf { changed }
}
