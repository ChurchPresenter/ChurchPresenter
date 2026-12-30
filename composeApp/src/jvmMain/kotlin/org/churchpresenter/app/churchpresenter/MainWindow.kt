package org.churchpresenter.app.churchpresenter

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.app.churchpresenter.composables.CrashGuardBanner
import org.churchpresenter.app.churchpresenter.composables.isJavaFxAvailable
import org.churchpresenter.app.churchpresenter.composables.preWarmJavaFX
import org.churchpresenter.app.churchpresenter.dialogs.LicenseDialog
import org.churchpresenter.app.churchpresenter.utils.MacMenuBarActivationFix
import org.churchpresenter.app.churchpresenter.utils.WebEngineUse
import org.churchpresenter.app.churchpresenter.utils.startClassWarmUp
import org.churchpresenter.app.churchpresenter.utils.warmIcons
import org.churchpresenter.app.churchpresenter.utils.warmStrings
import org.churchpresenter.app.churchpresenter.utils.windowPlacementFromSettings
import org.churchpresenter.app.churchpresenter.utils.windowPlacementToSettings
import org.churchpresenter.appsettings.SetupWizardDialog
import org.churchpresenter.calendar.CalendarStore
import org.churchpresenter.calendar.ServiceAutoLoader
import org.churchpresenter.converter.ui.ConverterTab
import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.diagnostics.StartupProbe
import org.churchpresenter.diagnostics.StartupTimeline
import org.churchpresenter.diagnostics.UiActivity
import org.churchpresenter.helper.ui.GuideSpotlightHost
import org.churchpresenter.icons.generated.resources.ic_app_icon
import org.churchpresenter.media.viewmodel.LocalMediaViewModel
import org.churchpresenter.schedule.LocalOpenCalendar
import org.churchpresenter.server.CalendarSyncService
import org.churchpresenter.server.TunnelStatus
import org.churchpresenter.server.clearPresentationState
import org.churchpresenter.server.preloadData
import org.churchpresenter.server.updateApiKey
import org.churchpresenter.server.updateAtemConfig
import org.churchpresenter.server.updateFileUploadEnabled
import org.churchpresenter.server.updateMaxMediaUploadMb
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.calendarFolder
import org.churchpresenter.settings.utils.AppDataDir
import org.churchpresenter.settings.withWindowGeometry
import org.churchpresenter.sharedui.composables.LocalWentLive
import org.churchpresenter.sharedui.guide.LocalGuideSession
import org.churchpresenter.sharedui.guide.LocalSpotlightHost
import org.churchpresenter.sharedui.guide.LocalWickCorner
import org.churchpresenter.sharedui.guide.LocalWickPlace
import org.churchpresenter.sharedui.language.LanguageProvider
import org.churchpresenter.sharedui.utils.AppWindowRoot
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.LocalToolWindowOwner
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.sharedui.utils.UsageEvent
import org.churchpresenter.sharedui.utils.UsageEvents
import org.churchpresenter.sharedui.utils.rememberScreenDevices
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.app_name
import org.churchpresenter.theme.LocalThemeCustomization
import org.churchpresenter.theme.ThemeCustomization
import org.churchpresenter.web.offscreen.OffscreenPage
import org.churchpresenter.web.presenter.CefManager
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.awt.GraphicsEnvironment
import java.util.Locale
import kotlin.system.exitProcess
import org.churchpresenter.icons.generated.resources.Res as IconRes

/** The longest the splash waits for the main window's first frame. */
private const val SPLASH_LIMIT_MS = 60_000L

/** The work done once the window is up: the server's first start, the update check and the story prompt. */
@Composable
internal fun AppRootState.StartupEffect() {
    LaunchedEffect(Unit) {
        StartupTimeline.mark("startup effect running (first composition done)")
        beginStartupPrompts()
        // The window comes first. Nothing below is needed to draw it: the server and its preloaded
        // data serve phones, and the JavaFX toolkit drives nothing the window shows.
        appReady = true
        // Off the path to the window, and off the main thread: it costs ~200ms and its only
        // consumer is the crash tag. An absent tag on a very early report reads as "not yet known".
        launch(Dispatchers.IO) {
            preWarmJavaFX()
            CrashReporter.setTag("javafx.available", isJavaFxAvailable().toString())
        }
        withContext(Dispatchers.IO) {
            companionServer.preloadData(
                songStorageDir = appSettings.songSettings.storageDirectory,
                bibleStorageDir = appSettings.bibleSettings.storageDirectory,
                primaryBibleFileName = appSettings.bibleSettings.primaryBible,
            )
            companionServer.updateApiKey(
                enabled = appSettings.serverSettings.apiKeyEnabled,
                key = appSettings.serverSettings.apiKey,
            )
            companionServer.updateFileUploadEnabled(appSettings.serverSettings.fileUploadEnabled)
            companionServer.scheduleViewEnabled = appSettings.serverSettings.scheduleViewEnabled
            companionServer.bibleXmlEnabled = appSettings.serverSettings.bibleXmlEnabled
            companionServer.updateMaxMediaUploadMb(appSettings.serverSettings.maxMediaUploadMb)
            companionServer.updateAtemConfig(
                appSettings.atemSettings,
                appSettings.streamingSettings.lowerThirdFolder,
            )
            if (appSettings.serverSettings.enabled) {
                companionServer.start(
                    port = appSettings.serverSettings.port,
                    hostOverride = appSettings.serverSettings.serverHost,
                )
            }
        }
        openStartupPrompts()
    }
}

/** Whether the splash is up: from launch until the main window has drawn, or the license needs an answer. */
internal val AppRootState.showSplash: Boolean
    get() = !appReady || (eulaAccepted && !mainWindowDrawn)

/**
 * The app's windows: the splash while it starts, then the main window and the outputs, and the
 * first-run dialogs over them.
 */
@Composable
internal fun AppRootState.AppWindows(
    effectiveAppSettings: AppSettings,
    calendarSync: CalendarSyncService,
    tunnelStatus: TunnelStatus,
    tunnelUrl: String?,
    onThemeCustomizationChange: (ThemeCustomization) -> Unit,
) {
    val screens = rememberScreenDevices()
    val savedPlacement = windowPlacementFromSettings(appSettings.windowPlacement)
    val primaryBounds = GraphicsEnvironment.getLocalGraphicsEnvironment()
        .defaultScreenDevice.defaultConfiguration.bounds
    val isFloating = savedPlacement == WindowPlacement.Floating
    val (startX, startY) = startupWindowPosition(
        restoreGeometry = shouldRestoreWindowGeometry(isFloating, appSettings.windowX),
        savedX = appSettings.windowX,
        savedY = appSettings.windowY,
        primaryX = primaryBounds.x,
        primaryY = primaryBounds.y,
    )
    val (startWidth, startHeight) = startupWindowSize(
        isFloating = isFloating,
        savedWidth = appSettings.windowWidth,
        savedHeight = appSettings.windowHeight,
        primaryWidth = primaryBounds.width,
        primaryHeight = primaryBounds.height,
    )
    val state = rememberWindowState(
        placement = savedPlacement,
        position = WindowPosition(startX.dp, startY.dp),
        size = DpSize(startWidth.dp, startHeight.dp),
    )

    // Up until the main window has drawn: building it takes long enough on a slow computer that
    // closing sooner leaves an empty screen.
    if (showSplash) {
        SplashWindow(over = launchSplashBounds)
    }
    LaunchedEffect(appReady, eulaAccepted) {
        // A main window that never reports a frame must not be left under a splash that stays on top.
        if (appReady && eulaAccepted) {
            delay(SPLASH_LIMIT_MS)
            mainWindowDrawn = true
        }
    }

    if (appReady && eulaAccepted) {
        MainWindow(state, effectiveAppSettings, calendarSync, tunnelStatus, tunnelUrl, onThemeCustomizationChange)

        LaunchedEffect(mediaViewModel.mediaFinished) {
            if (mediaViewModel.mediaFinished) {
                presenterManager.requestClearDisplay()
                mediaViewModel.clearFinished()
            }
        }

        PresenterWindows(
            screens = screens,
            presenterManager = presenterManager,
            mediaViewModel = mediaViewModel,
            appSettings = effectiveAppSettings,
            identifyingScreen = identifyingScreen,
            serverUrl = companionServer.serverUrl.collectAsState().value,
            qaDisplayUrl = qaDisplayUrl,
            sttManager = sttManager,
            onSimulatedWindowMoved = { index, frame ->
                val proj = appSettings.projectionSettings
                val moved = withSimulatedFrame(proj.getAssignment(index), frame)
                appSettings = appSettings.copy(projectionSettings = proj.withAssignment(index, moved))
                settingsManager.saveSettings(appSettings)
            },
        )
    }

    FirstRunDialogs()
}

@Composable
private fun AppRootState.MainWindow(
    state: WindowState,
    effectiveAppSettings: AppSettings,
    calendarSync: CalendarSyncService,
    tunnelStatus: TunnelStatus,
    tunnelUrl: String?,
    onThemeCustomizationChange: (ThemeCustomization) -> Unit,
) {
    val closeApp = {
        appSettings = appSettings.withWindowGeometry(
            placement = windowPlacementToSettings(state.placement),
            isFloating = state.placement == WindowPlacement.Floating,
            width = state.size.width.value.toInt(),
            height = state.size.height.value.toInt(),
            x = state.position.x.value.toInt(),
            y = state.position.y.value.toInt(),
        )
        settingsManager.saveSettings(appSettings)
        if (qaManager.sessionActive) qaManager.toggleSession()
        companionServer.clearPresentationState()
        companionServer.tunnelManager.shutdown()
        OffscreenPage.reportOpenSessions()
        exitApplication()
    }
    // Before closing: a schedule that plays files from outside the Media and Pictures folders
    // offers to copy them in, so it still works the next time it is opened.
    var mediaOnClose by remember { mutableStateOf<Int?>(null) }
    val requestClose = closeAskingAboutMedia(closeApp) { mediaOnClose = it }
    requestAppClose = requestClose
    QuitFromWebEngine(requestClose)
    Window(
        onCloseRequest = requestClose,
        title = stringResource(Res.string.app_name),
        icon = painterResource(IconRes.drawable.ic_app_icon),
        state = state,
    ) {
        mediaOnClose?.let { count -> MediaOnClose(count, closeApp) { mediaOnClose = null } }
        val uiScale = LocalThemeCustomization.current.uiScale
        LaunchedEffect(uiScale) {
            window.minimumSize = scaledMainWindowMinimum(uiScale, screenMaxUiScale(window))
        }
        LaunchedEffect(Unit) { afterFirstFrame(window) }
        MacMenuBarActivationFix()
        LanguageProvider(language = currentLanguage) {
            AppWindowRoot(theme = theme) {
                CompositionLocalProvider(
                    LocalMediaViewModel provides mediaViewModel,
                    LocalMainWindowState provides state,
                    LocalOpenCalendar provides { showCalendarWindow = true },
                    LocalWentLive provides { item -> liveDurationLog.wentLive(item) },
                    LocalShortcuts provides remember(appSettings.keyboardShortcutSettings) {
                        ShortcutMap.from(appSettings.keyboardShortcutSettings)
                    },
                    LocalGuideSession provides helperState.session,
                    // Settings and the other windows Wick's tours reach carry the lamp too.
                    // Each window says where it is (LocalWickPlace), which picks what its lamp offers.
                    LocalWickCorner provides remember {
                        {
                                placed: Modifier ->
                            WickLamp(placed, LocalWickPlace.current)
                        }
                    },
                    // A window in a module below the helper (the Bible catalogue) wraps itself in this.
                    LocalSpotlightHost provides remember {
                        {
                                modifier: Modifier, content: @Composable BoxScope.() -> Unit ->
                            GuideSpotlightHost(modifier) { content() }
                        }
                    },
                ) {
                    GuideSpotlightHost(modifier = Modifier.fillMaxSize(), wick = false) {
                        MainWindowContent(
                            frame = this@Window,
                            bannerModifier = Modifier.align(Alignment.TopCenter),
                            helperModifier = Modifier.align(Alignment.BottomEnd),
                            effectiveAppSettings,
                            calendarSync,
                            tunnelStatus,
                            tunnelUrl,
                            onThemeCustomizationChange,
                        )
                    } // end GuideSpotlightHost (window content)
                }
            }
        }
    }
}

@Composable
private fun AppRootState.MainWindowContent(
    frame: FrameWindowScope,
    bannerModifier: Modifier,
    helperModifier: Modifier,
    effectiveAppSettings: AppSettings,
    calendarSync: CalendarSyncService,
    tunnelStatus: TunnelStatus,
    tunnelUrl: String?,
    onThemeCustomizationChange: (ThemeCustomization) -> Unit,
) {
    val win = remember { MainWindowState(appSettings.calendarSync.enabled) }
    // And the other half of leaving it to run: the service that is about
    // to start loads itself into the Schedule. Reads calendar.json on a
    // background thread, so it works with the Calendar window closed.
    val calendarFolder =
        remember(appSettings.calendarStorageDirectory) { appSettings.calendarFolder() }
    val cueHost = remember(this) { calendarCueHost() }
    // Kept here rather than inside its loop so the Schedule tab can read what it
    // is about to load, and load it early.
    val serviceAutoLoader = remember(calendarFolder) {
        val store = CalendarStore(calendarFolder)
        ServiceAutoLoader(
            document = { withContext(Dispatchers.IO) { store.load().document } },
            host = cueHost.copy(
                loadIntoSchedule = { items, timing, replace, armed, startTime ->
                    UsageEvents.record(UsageEvent.CALENDAR_AUTO_LOADED)
                    loadFromCalendar(items, timing, replace, armed, startTime)
                },
            ),
            save = { document -> withContext(Dispatchers.IO) { store.save(document) } },
        )
    }
    val root = this
    // Remembered, keyed on everything it holds: a new scope on every recomposition would hand the
    // pieces new lambdas each time, and a click handler keyed on its lambda would restart.
    val scope = remember(
        root, win, frame, bannerModifier, calendarSync, effectiveAppSettings, tunnelStatus, tunnelUrl,
        onThemeCustomizationChange, calendarFolder, cueHost, serviceAutoLoader,
    ) {
        MainWindowScope(
            root = root,
            win = win,
            frame = frame,
            bannerModifier = bannerModifier,
            calendarSync = calendarSync,
            effectiveAppSettings = effectiveAppSettings,
            tunnelStatus = tunnelStatus,
            tunnelUrl = tunnelUrl,
            onThemeCustomizationChange = onThemeCustomizationChange,
            calendarFolder = calendarFolder,
            cueHost = cueHost,
            serviceAutoLoader = serviceAutoLoader,
        )
    }
    CompositionLocalProvider(LocalToolWindowOwner provides scope.window) {
        with(scope) {
            RemoteAddRequests()
            RemoteEnrollRequests()
            RemoteRemoveRequests()
            RemoteProjectRequests()
            RemoteDrawingRequests()
            CalendarAutomationWiring()
            ShowControlEffects()
            ControlInEffects()
            ServerCommandWiring()
            QaAndPresentationConnectRequests()
            AdminAndMusicianConnectRequests()
            WebPlannerWiring()
            ServerBroadcastWiring()

            AppMenuBar()
            frame.ThemedMenuBar()
            ThemedTitleBars()
            MainDesktopHost()
            // After MainDesktop, not before it: siblings in a Box draw in order and
            // MainDesktop's root is an opaque fillMaxSize surface, so a banner
            // emitted above this line is painted over and never seen.
            CrashGuardBanner(bannerModifier)
            SettingsDialogs()
            MacroWindows()
            InfoDialogs()
            ToolWindows()
            CalendarManagerWindow()
            MoreToolWindows()

            RemoteApprovalDialog()
            ActivityToasts()
            root.HelperHost(helperModifier)
        }
    }
}

/** The setup wizard on a first run, and the licence until it is accepted. */
@Composable
private fun AppRootState.FirstRunDialogs() {
    if (appReady && eulaAccepted && showSetupWizard) {
        LaunchedEffect(Unit) { UsageEvents.record(UsageEvent.SETUP_WIZARD_OPENED) }
        val closeSetupWizard = {
            val updated = appSettings.copy(setupWizardShown = true)
            settingsManager.saveSettings(updated)
            appSettings = updated
            showSetupWizard = false
        }
        SetupWizardDialog(
            theme = theme,
            selectedLanguage = currentLanguage,
            // Stands down for the windows its own steps open. The wizard floats so it is not lost
            // behind the main window, but that same flag puts it in front of anything it sends the
            // user to — Settings from any step, the Converter from the song books step — which
            // reads as the button having done nothing.
            alwaysOnTop = !showOptionsDialog && !showConverterWindow,
            bibleDirectory = appSettings.bibleSettings.storageDirectory,
            songsDirectory = appSettings.songSettings.storageDirectory,
            onLanguageSelected = { language ->
                currentLanguage = language
                appSettings = appSettings.copy(language = language.code)
                settingsManager.saveSettings(appSettings)
                Locale.setDefault(Locale.forLanguageTag(language.code))
            },
            onThemeSelected = { newTheme ->
                theme = newTheme
                appSettings = appSettings.copy(theme = newTheme.toString())
                settingsManager.saveSettings(appSettings)
            },
            onOpenSettings = {
                UsageEvents.record(UsageEvent.SETUP_WIZARD_OPENED_SETTINGS)
                openOptionsDialog(0)
            },
            onOpenConverter = {
                UsageEvents.record(UsageEvent.SETUP_WIZARD_OPENED_CONVERTER)
                converterInitialTab = ConverterTab.SONGS
                converterInitialSource = null
                showConverterWindow = true
                converterRaise++
            },
            onOpenBibleConverter = {
                UsageEvents.record(UsageEvent.SETUP_WIZARD_OPENED_CONVERTER)
                converterInitialTab = ConverterTab.BIBLES
                converterInitialSource = null
                showConverterWindow = true
                converterRaise++
            },
            onSettingsChange = { update ->
                appSettings = update(appSettings)
                settingsManager.saveSettings(appSettings)
            },
            onDismiss = {
                UsageEvents.record(UsageEvent.SETUP_WIZARD_SKIPPED)
                closeSetupWizard()
            },
            onFinish = {
                UsageEvents.record(UsageEvent.SETUP_WIZARD_FINISHED)
                closeSetupWizard()
            },
        )
    }

    LicenseDialog(
        isVisible = appReady && !eulaAccepted,
        onAccept = {
            val updated = appSettings.copy(eulaAcceptedVersion = CURRENT_EULA_VERSION)
            settingsManager.saveSettings(updated)
            appSettings = updated
            eulaAccepted = true
        },
        onDecline = { exitApplication() },
    )
}

/** The window's close: straight away, or -- with media to keep -- by way of [onAsk] with how much. */
private fun AppRootState.closeAskingAboutMedia(closeApp: () -> Unit, onAsk: (Int) -> Unit): () -> Unit = {
    coroutineScope.launch {
        val pending = runCatching { scheduleActions.libraryCopiesPending() }.getOrDefault(0)
        if (pending > 0) onAsk(pending) else closeApp()
    }
}

/** Asks about the schedule's [count] outside files as the app closes; copying them first, if wanted. */
@Composable
private fun AppRootState.MediaOnClose(count: Int, closeApp: () -> Unit, onCancel: () -> Unit) {
    ScheduleMediaOnCloseDialog(
        count = count,
        onCopyAndClose = {
            coroutineScope.launch {
                runCatching { scheduleActions.copyMediaIntoLibrary() }
                closeApp()
            }
        },
        onCloseWithoutCopying = closeApp,
        onCancel = onCancel,
    )
}

/** Cmd+Q reaches the web engine before the window; it quits the same way the window's close does. */
@Composable
private fun QuitFromWebEngine(requestClose: () -> Unit) {
    val latestClose = rememberUpdatedState(requestClose)
    DisposableEffect(Unit) {
        CefManager.onQuitRequested = { latestClose.value() }
        onDispose { CefManager.onQuitRequested = null }
    }
}

/** Run once the main window's content is composed: what waits for the operator's first frame. */
private suspend fun AppRootState.afterFirstFrame(window: ComposeWindow) {
    // The window exists and its content has been composed once; the frame is still to be drawn.
    StartupTimeline.mark("main window created, its content composed")
    // The first frame the operator sees; the startup benchmark's end point (StartupProbe).
    withFrameNanos { }
    StartupTimeline.fact("render api the main window drew with", window.renderApi.name)
    StartupTimeline.finish()
    StartupArchiveRunner.firstFrameDrawn()
    StartupProbe.firstFrame(exit = { exitProcess(0) })
    // UI stalls count from shortly after this: a first launch stalls while it loads.
    uiStallReporter.firstFrame()
    // render.api is what was asked for; skiko may draw with another API, or fall back to
    // drawing in software on a GPU it cannot use, so every report says which it got and a
    // stall groups on it.
    CrashReporter.setTag("render.api.actual", window.renderApi.name)
    // A stall's report names the active window, and says whether the mouse was held or
    // dragging; stalls count only from a little after this.
    window.name = UiActivity.MAIN_WINDOW
    UiActivity.install()
    uiStallReporter.renderApi(window.renderApi.name)
    // One more frame, so the first is on the screen before the splash over it goes.
    withFrameNanos { }
    mainWindowDrawn = true
    // Windows only: skiko fell to OpenGL on its own, whose old drivers crash in swapBuffers.
    val actualApi = window.renderApi.name
    renderFallbackAfterFirstFrame(
        osName = System.getProperty("os.name", ""),
        requested = System.getProperty("skiko.renderApi"),
        actual = actualApi,
    )?.let { api ->
        withContext(Dispatchers.IO) { switchRenderApiAndRelaunch(api, actualApi, AppDataDir.resolve()) }
    }
    // Each string's first stringResource reads the jar on this thread; read them all now, off it.
    withContext(Dispatchers.IO) { warmStrings() }
    // And each icon's first painterResource reads its file from the jar the same way.
    withContext(Dispatchers.IO) { warmIcons() }
    // Then the classes behind the settings pages, profiles, outputs and server, loaded off
    // it at the lowest priority so their first opening does not read the jar.
    startClassWarmUp()
    // Web has been used here before: bring its engine up now, while nothing is on air, rather
    // than when a web cue goes live and holds the window for the seconds it takes.
    val webInUse = withContext(Dispatchers.IO) { WebEngineUse.wasUsed(AppDataDir.resolve()) }
    if (webInUse && presenterManager.liveContent.value.isEmpty()) CefManager.startEarly()
}
