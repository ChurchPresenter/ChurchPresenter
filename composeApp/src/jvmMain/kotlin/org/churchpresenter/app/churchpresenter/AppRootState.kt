package org.churchpresenter.app.churchpresenter

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.application
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import org.churchpresenter.app.churchpresenter.remote.RemoteSongSelection
import org.churchpresenter.app.churchpresenter.remote.SlideCommand
import org.churchpresenter.bible.Bible
import org.churchpresenter.bibletab.BibleStep
import org.churchpresenter.bibletab.VerseSequenceLog
import org.churchpresenter.canvas.DeckLinkManager
import org.churchpresenter.companionsurface.CompanionSatelliteViewModel
import org.churchpresenter.controlin.ControlHub
import org.churchpresenter.converter.ui.ConverterTab
import org.churchpresenter.core.models.scene.Scene
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.helper.HelperState
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.macros.MacroRunStatus
import org.churchpresenter.media.viewmodel.MediaViewModel
import org.churchpresenter.obs.OBSWebSocketManager
import org.churchpresenter.qa.QAManager
import org.churchpresenter.server.CompanionServer
import org.churchpresenter.server.InstanceLinkCommandFailure
import org.churchpresenter.server.InstanceLinkViewModel
import org.churchpresenter.settings.BackgroundSettings
import org.churchpresenter.settings.CompanionSatelliteSettings
import org.churchpresenter.settings.Macro
import org.churchpresenter.settings.QuickBackground
import org.churchpresenter.settings.ResolvedDisplay
import org.churchpresenter.settings.SettingsManager
import org.churchpresenter.settings.reconcileScreenAssignments
import org.churchpresenter.settings.utils.AppDataDir
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.sharedui.utils.DevFlags
import org.churchpresenter.sharedui.utils.UsageEvent
import org.churchpresenter.sharedui.utils.UsageEvents
import org.churchpresenter.showcontrol.ActionRunner
import org.churchpresenter.signage.tab.SignageController
import org.churchpresenter.songs.SongCommand
import org.churchpresenter.statistics.LiveDurationLog
import org.churchpresenter.statistics.StatisticsManager
import org.churchpresenter.stt.STTManager
import org.churchpresenter.telemetry.LibraryTally
import org.churchpresenter.telemetry.LiveMapReporter
import org.churchpresenter.theme.themeFromSettings
import org.churchpresenter.updater.UpdateCheckResult
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.io.File
import java.util.Locale

/**
 * The desktop app's own state and services: the settings it edits, the managers and ViewModels
 * that live for the whole run, and every window and dialog flag.
 *
 * Created once, on the first composition of [ChurchPresenterApp], in the order the separate
 * `remember` calls used to run. The pieces of the app are extensions of it and read these under
 * the names they always had.
 */
@Stable
internal class AppRootState(
    private val application: ApplicationScope,
    val coroutineScope: CoroutineScope,
    // The displays besides the main one; a test passes its own, having none.
    private val secondaryDisplays: () -> List<ResolvedDisplay> = ::nonPrimaryDisplays,
    // main hands over one that has already read the file, so the first composition does not.
    val settingsManager: SettingsManager = SettingsManager(),
    // What the launch ping counts the songs and Bibles from, as their tabs load them.
    val libraryTally: LibraryTally = LibraryTally(),
) {
    var appReady by mutableStateOf(false)

    // Set once the main window has drawn, which is when the splash has nothing left to cover.
    var mainWindowDrawn by mutableStateOf(false)

    // Read now, while the launcher's splash is still up: the first window closes it.
    val launchSplashBounds: Rectangle? = launchSplashBounds()

    val statisticsManager = StatisticsManager()
    val verseSequenceLog = VerseSequenceLog()
    var appSettings by mutableStateOf(
        settingsManager.loadSettings().let {
            it.copy(presentationRemoteSettings = it.presentationRemoteSettings.copy(remoteControlEnabled = false))
        },
    )

    init {
        applyLogRetention(appSettings.logRetentionDays)
        reconcileScreenAssignmentsAtStartup()
    }

    // Decided at construction so hidden outputs never open and then close again.
    val presenterManager =
        PresenterManager(showPresenterWindowInitially = !appSettings.projectionSettings.startOutputsHidden)

    // How long each thing actually stays on screen, kept beside the calendar it informs.
    val liveDurationLog = LiveDurationLog(File(AppDataDir.resolve(), "durations.json")).also { log ->
        // A reading is written when it closes -- the next row going live, or the outputs
        // clearing -- so the last song of a session had been dying with the process. The
        // app exits by System.exit from two menus and a window close, and a hook covers all
        // three (and a kill) without each of them having to remember. It flushes on its own
        // thread: the background writer's hook may already have run.
        Runtime.getRuntime().addShutdownHook(
            Thread {
                log.wentBlank()
                log.flush()
            },
        )
    }

    var eulaAccepted by mutableStateOf(isEulaAccepted(appSettings.eulaAcceptedVersion, CURRENT_EULA_VERSION))
    var showSetupWizard by mutableStateOf(shouldShowSetupWizard(appSettings))
    var currentLanguage by mutableStateOf(
        resolveStartupLanguage(appSettings.language).also { Locale.setDefault(Locale.forLanguageTag(it.code)) },
    )

    var scheduleActions by mutableStateOf(ScheduleActions())

    /** Closes the app as the window's close does -- asking first about the schedule's media. Set by the window. */
    var requestAppClose: () -> Unit = {}

    /** The Schedule's actions as they stand now, for a lambda built earlier. */
    val currentScheduleActions get() = scheduleActions

    val mediaViewModel = MediaViewModel()
    var identifyingScreen by mutableStateOf(false)
    var theme by mutableStateOf(themeFromSettings(appSettings.theme))
    val companionServer = CompanionServer(appVersion = BuildConfig.APP_VERSION)
    val qaManager = QAManager().also { companionServer.qaManager = it }
    val sttManager = STTManager()
    val obsManager = OBSWebSocketManager()
    val companionSatelliteViewModel = CompanionSatelliteViewModel()

    /** Runs show-control action lists -- calendar cues today, cue actions and macros later. */
    // Under a supervisor of its own, so a run that fails cannot take the root scope down with it.
    val showRunner: ActionRunner by lazy {
        val supervised = coroutineScope.coroutineContext + SupervisorJob(coroutineScope.coroutineContext[Job])
        ActionRunner(appShowHost(), CoroutineScope(supervised))
    }

    /** The MIDI and OSC ports: what arrives runs actions, and what the show does is sent back out. */
    val controlHub: ControlHub by lazy { ControlHub(onMapping = ::runControlMapping) }
    val autoConnectedIds = mutableSetOf<String>()
    val lastReconciled = mutableMapOf<String, CompanionSatelliteSettings>()

    val instanceLinkViewModel = InstanceLinkViewModel()
    var primaryBibleForInstanceLink by mutableStateOf<Bible?>(null)
    var scenesForInstanceLink by mutableStateOf<List<Scene>>(emptyList())
    val instanceLinkCommandFailures = mutableStateListOf<InstanceLinkCommandFailure>()
    var mirroredBackgroundSettings by mutableStateOf<BackgroundSettings?>(null)

    // A quick-tray pick lives only as long as the app is open: it is a live control, not a setting,
    // so it is held here rather than written back through onSettingsChange.
    var activeQuickBackground by mutableStateOf<QuickBackground?>(null)
    val screenCountForUsage = LiveMapReporter.detectScreenCount()
    val deckLinkCountForUsage =
        DeckLinkManager.devices().size

    val prevTunnelWasConnected = mutableStateOf(false)
    var qaDisplayUrl by mutableStateOf("")
    var presentationDisplayUrl by mutableStateOf("")
    var presentationFrozen by mutableStateOf(false)

    val remoteSelectSongFlow = MutableSharedFlow<RemoteSongSelection>(extraBufferCapacity = REMOTE_FLOW_BUFFER)
    val remoteSelectPictureFlow = MutableSharedFlow<ScheduleItem.PictureItem>(extraBufferCapacity = REMOTE_FLOW_BUFFER)
    val remoteSelectPresentationFlow =
        MutableSharedFlow<ScheduleItem.PresentationItem>(extraBufferCapacity = REMOTE_FLOW_BUFFER)
    val remoteSelectMediaFlow = MutableSharedFlow<ScheduleItem.MediaItem>(extraBufferCapacity = REMOTE_FLOW_BUFFER)

    // The helper lamp: its conversation, the tab the main screen is on (so "make it bigger" knows
    // what "it" is), and the one thing it asks of the main screen that no remote flow already does.
    val helperState = HelperState(onUsed = { UsageEvents.recordOncePerRun(UsageEvent.WICK_USED) })
    var helperCurrentTab by mutableStateOf<Tabs?>(null)

    // How many songs the library loaded, or null before it has — "empty" only once it has looked.
    var helperSongCount by mutableStateOf<Int?>(null)

    // The library itself, for the helper to find a song by number or title.
    var helperSongs by mutableStateOf<List<SongItem>>(emptyList())
    val helperSelectTabFlow = MutableSharedFlow<Tabs>(extraBufferCapacity = REMOTE_FLOW_BUFFER)

    /** References the helper asks the Bible tab to put live, as typed: "John 3:16". */
    val helperShowReferenceFlow = MutableSharedFlow<String>(extraBufferCapacity = REMOTE_FLOW_BUFFER)

    /** What a Search Bible action asks the Bible tab to search for, as typed in its search box. */
    val bibleSearchFlow = MutableSharedFlow<String>(extraBufferCapacity = REMOTE_FLOW_BUFFER)

    /**
     * What show-control steps ask of the Songs tab. A channel, not a shared flow: the step opens the
     * tab first, and what it sends waits there until the tab has come on screen to collect it.
     */
    val songCommands = Channel<SongCommand>(Channel.BUFFERED)
    val songCommandFlow = songCommands.receiveAsFlow()
    val bibleSteps = Channel<BibleStep>(Channel.BUFFERED)
    val bibleStepFlow = bibleSteps.receiveAsFlow()

    /** What show-control steps ask of the Pictures and Presentation tabs; the main screen carries them out. */
    val slideCommands = MutableSharedFlow<SlideCommand>(extraBufferCapacity = REMOTE_FLOW_BUFFER)

    // What the automation engine last put on screen, or null once it blanked. The engine yields
    // to a hand on the controls: if the outputs show something other than this -- a Schedule row
    // clicked, a song sent from the Songs tab -- a due cue is skipped rather than fired over the
    // operator. See CueRunner.operatorLive and LiveDurationLog.showing.
    var engineLiveItem by mutableStateOf<ScheduleItem?>(null)

    /** The schedule row last put on air, by any path -- where next and previous count from. */
    var lastLiveRowId by mutableStateOf<String?>(null)

    var dialogDismissSignal by mutableStateOf(0)
    var showOptionsDialog by mutableStateOf(false)
    var optionsDialogInitialTab by mutableStateOf(0)
    val openOptionsDialog: (Int) -> Unit = { tab ->
        optionsDialogInitialTab = tab
        showOptionsDialog = true
    }

    /** Puts each output's number on its screen for a few seconds — from Settings and from the helper. */
    fun identifyScreens() {
        identifyingScreen = true
        coroutineScope.launch {
            delay(UPDATE_CHECK_DELAY_MS)
            identifyingScreen = false
        }
    }
    var showStatisticsDialog by mutableStateOf(false)
    var showInstanceLinkDialog by mutableStateOf(false)
    var showKeyboardShortcutsDialog by mutableStateOf(false)

    // The Macro Builder: open, and whether it opened on a new macro.
    var showMacroBuilder by mutableStateOf(false)
    var macroBuilderStartsNew by mutableStateOf(false)

    // The macro running now, step by step; the last one that finished; one waiting to be confirmed.
    var macroRun by mutableStateOf<MacroRunStatus?>(null)
    var lastMacroRun by mutableStateOf<String?>(null)
    var askingMacro by mutableStateOf<Macro?>(null)

    /** A note a macro's step is showing the operator, until the macro ends; null for none. */
    var macroNote by mutableStateOf<String?>(null)

    /** What a Wait for operator step is showing while it waits for Continue, or null when none waits. */
    var macroWaitingFor by mutableStateOf<String?>(null)

    /** Completed by Continue, to let the waiting step run on. */
    var macroContinue: CompletableDeferred<Unit>? = null
    var showCustomizeThemeDialog by mutableStateOf(false)
    var showAboutDialog by mutableStateOf(false)
    var showContactDialog by mutableStateOf(false)
    var contactDialogInitialType by mutableStateOf<String?>(null)
    var showStoryPrompt by mutableStateOf(false)

    /** The crash feedback dialog, which opens with the main window when it won this start's one dialog. */
    var showCrashFeedback by mutableStateOf(false)

    /** Whether this start has already given its one unasked dialog to something; never saved. */
    var startupPromptClaimed = false

    // Set once the startup update check has run, so nothing waiting on it opens before its result.
    var startupChecksDone by mutableStateOf(false)

    // Set when this start already showed a dialog, or the one before did, so Wick's intro waits for a quiet one.
    var wickIntroDeferred by mutableStateOf(false)
    var showConverterWindow by mutableStateOf(false)

    // Which tab it opens on. The Help menu wants the converter as a whole; the setup wizard's
    // song step wants Songs, because that is the format problem it just described.
    var converterInitialTab by mutableStateOf(ConverterTab.BIBLES)

    // The song source its Songs tab opens on, when the helper named one; null opens the default.
    var converterInitialSource by mutableStateOf<String?>(null)

    var showSongLibraryWindow by mutableStateOf(false)
    var showCalendarWindow by mutableStateOf(false)

    // Raised to have the Calendar Manager open a new service on the Schedule tab's rows.
    var calendarNewServiceFromSchedule by mutableStateOf(0)

    // What the Schedule tab holds right now, mirrored here from the same callback that feeds the
    // Companion server. The Calendar Manager reads it to decide whether "load" would discard
    // anything, and to copy a live-built service back onto a date.
    var currentScheduleItems by mutableStateOf<List<ScheduleItem>>(emptyList())

    // Whether the Schedule's cue rows may fire. Set from the service's own switch as it is loaded
    // from the Calendar Manager, and from the Schedule tab's switch after that; the engine reads it
    // every tick, so what the tab shows armed is exactly what will fire.
    var automationArmed by mutableStateOf(true)
    var showLottieGenWindow by mutableStateOf(false)
    var showStyleEditorWindow by mutableStateOf(false)
    var showBibleEditorWindow by mutableStateOf(false)

    /** The Bible the editor opens on when it was opened from a damaged-verses banner; null opens it as usual. */
    var bibleEditorFirst by mutableStateOf<File?>(null)
    var showLogRetentionDialog by mutableStateOf(false)

    /** Goes up each time the Bible editor saves, for the Bible tab to load the corrections. */
    var bibleEditsRevision by mutableIntStateOf(0)
    var showMemoryMonitorWindow by mutableStateOf(false)

    // Each goes up when its window is asked for, open or not, so one already open comes to the front.
    var converterRaise by mutableIntStateOf(0)
    var songLibraryRaise by mutableIntStateOf(0)
    var styleEditorRaise by mutableIntStateOf(0)
    var memoryMonitorRaise by mutableIntStateOf(0)

    /** Opens the Song Library Manager, or brings it to the front if it is open. */
    fun openSongLibrary() {
        showSongLibraryWindow = true
        songLibraryRaise++
    }

    /** Opens the style editor, or brings it to the front if it is open. */
    fun openStyleEditor() {
        showStyleEditorWindow = true
        styleEditorRaise++
    }

    /** Opens the memory monitor, or brings it to the front if it is open. */
    fun openMemoryMonitor() {
        showMemoryMonitorWindow = true
        memoryMonitorRaise++
    }
    var developerMenuUnlocked by mutableStateOf(false)

    /** Signage's controller, made the first time the Signage tab is shown -- see `SignageEffect`. */
    var signageController by mutableStateOf<SignageController?>(null)

    /** The signage folder setting [signageController] was made for; a change makes a new one. */
    var signageFolderInUse: String? = null

    /** The analytics setting as the signage screens are sent it: whether they may report crashes. */
    val signageDiagnostics = MutableStateFlow(appSettings.analyticsReportingEnabled)

    /** The SmugMug API key the signage slideshows read with, kept in step with the settings. */
    val signageSmugMugKey = MutableStateFlow(appSettings.smugMugApiKey)

    /**
     * Dev mode: a dev build, the developer menu unlocked, or the forced dev window. The features not
     * ready for production -- the sidebar's Dev mode only box and what is behind it -- exist only
     * while it is on.
     */
    val devMode: Boolean
        get() = shouldShowDeveloperMenu(BuildConfig.IS_RELEASE, DevFlags.forceDevWindow, developerMenuUnlocked)
    var lottieGenOutputDir by mutableStateOf<File?>(null)
    var lottieGenOnFileSaved by mutableStateOf<(() -> Unit)?>(null)
    var pendingUpdateResult by mutableStateOf<UpdateCheckResult?>(null)
    var pendingUpdateCheckWasManual by mutableStateOf(false)
    var selectedScheduleItemId by mutableStateOf<String?>(null)

    fun exitApplication() = application.exitApplication()

    fun setInstanceLinkEnabled(enabled: Boolean) {
        if (!instanceLinkEnabledChanged(appSettings.instanceLink, enabled)) return
        appSettings = appSettings.copy(instanceLink = appSettings.instanceLink.copy(enabled = enabled))
        settingsManager.saveSettings(appSettings)
    }

    /** Fits the saved screen assignments to the displays and DeckLink devices this machine has now. */
    private fun reconcileScreenAssignmentsAtStartup() {
        val nonPrimaryDisplays = secondaryDisplays()
        val deckLinkCount = DeckLinkManager.devices().size

        val proj = appSettings.projectionSettings
        val assignments = reconcileScreenAssignments(
            proj.screenAssignments,
            nonPrimaryDisplays,
            deckLinkCount,
            proj.fallbackProfileId,
            proj.unusedScreens,
        )
        if (assignments != null) {
            appSettings = appSettings.copy(
                projectionSettings = proj.copy(screenAssignments = assignments),
            )
            settingsManager.saveSettings(appSettings)
        }
    }
}

private const val REMOTE_FLOW_BUFFER = 8

/** Every display but the main one, as the screen assignments name them. */
private fun nonPrimaryDisplays(): List<ResolvedDisplay> {
    val screenDevicesAll = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
    val primaryDevice = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice
    return screenDevicesAll.filter { it != primaryDevice }.map { device ->
        val bounds = device.defaultConfiguration.bounds
        ResolvedDisplay(
            deviceIndex = screenDevicesAll.indexOf(device),
            x = bounds.x,
            y = bounds.y,
            width = bounds.width,
            height = bounds.height,
        )
    }
}
