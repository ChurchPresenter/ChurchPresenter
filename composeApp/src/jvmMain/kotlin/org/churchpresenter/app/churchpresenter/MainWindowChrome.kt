package org.churchpresenter.app.churchpresenter

import org.churchpresenter.sharedui.guide.SettingsPage
import org.churchpresenter.app.churchpresenter.dialogs.optionsTabIndexOf
import org.churchpresenter.schedule.LocalShowControlEnabled
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.schedule.LocalShowControlDevMode
import androidx.compose.runtime.CompositionLocalProvider
import org.churchpresenter.schedule.LocalActionChoices
import org.churchpresenter.liveoutput.cuedModeOf
import org.churchpresenter.liveoutput.shouldShowPresenterWindowFor
import org.churchpresenter.server.broadcastFreezeChange
import org.churchpresenter.server.broadcastSlideChange
import org.churchpresenter.server.clearPresentationState
import org.churchpresenter.server.getImageFile
import org.churchpresenter.server.publishBible
import org.churchpresenter.server.publishSongs
import org.churchpresenter.server.updateBibleFilePaths
import org.churchpresenter.server.updatePictures
import org.churchpresenter.server.updatePresentation
import org.churchpresenter.server.updateSchedule
import org.churchpresenter.server.updateScheduleView
import org.churchpresenter.server.updateSecondaryBibleFilePath
import org.churchpresenter.core.models.songs.SongItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import org.churchpresenter.converter.ui.ConverterTab
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.updater.UpdateChecker
import java.io.File
import java.util.Locale
import org.churchpresenter.app.churchpresenter.remote.shouldUseRemoteContent
import org.churchpresenter.sharedui.utils.UrlOpener
import org.churchpresenter.calendar.model.UpcomingLoad
import org.churchpresenter.settings.InstanceLinkSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.calendar.ScheduleServiceLink

/** The menu bar. */
@Composable
internal fun MainWindowScope.AppMenuBar() {
    with(root) {
        frame.NavigationTopBar(
            currentTheme = theme,
            hasCustomTheme = appSettings.customThemeAccent.isNotBlank(),
            onCustomizeTheme = { showCustomizeThemeDialog = true },
            onZoomIn = { stepUiScale(zoomIn = true) },
            onZoomOut = { stepUiScale(zoomIn = false) },
            onActualSize = { applyUiScale(1f) },
            layout = mainLayoutMenu(),
            onAbout = { showAboutDialog = true },
            onContactUs = { showContactDialog = true },
            onGettingStarted = { showSetupWizard = true },
            onShowHelper = ::showHelper,
            onStatistics = { showStatisticsDialog = true },
            onConnectToInstance = { showInstanceLinkDialog = true },
            onDisconnectInstance = { instanceLinkViewModel.disconnect() },
            isInstanceLinkConnected = isInstanceLinkActive(
                instanceLinkViewModel.connectionStatus.collectAsState().value
            ),
            onConverter = {
                converterInitialTab = ConverterTab.BIBLES
                converterInitialSource = null
                showConverterWindow = true
                converterRaise++
            },
            onSongLibrary = ::openSongLibrary,
            onCalendar = { showCalendarWindow = true },
            onHelp = { UrlOpener.launch("https://churchpresenter.org/wiki") },
            onHowToBlog = { UrlOpener.launch("https://churchpresenter.org/blog") },
            onTutorialVideos = { UrlOpener.launch("https://www.churchpresenter.org/tutorials/") },
            onCheckForUpdates = {
                coroutineScope.launch {
                    pendingUpdateResult = UpdateChecker.checkForUpdate(
                        includePrereleases = appSettings.participateInPrereleases
                    )
                    pendingUpdateCheckWasManual = true
                    appSettings = appSettings.copy(
                        lastUpdateCheckTimestamp = System.currentTimeMillis()
                    )
                    settingsManager.saveSettings(appSettings)
                }
            },
            onKeyboardShortcuts = { showKeyboardShortcutsDialog = true },
            theme = {
                appSettings = appSettings.copy(theme = it.toString())
                theme = it
                settingsManager.saveSettings(appSettings)
            },
            onLanguageChange = { language ->
                currentLanguage = language
                appSettings = appSettings.copy(language = language.code)
                settingsManager.saveSettings(appSettings)
                Locale.setDefault(Locale.forLanguageTag(language.code))
            },
            onSettings = { openOptionsDialog(0) },
            onExit = { exitApplication() },
            onAddToSchedule = { },
            onNewSchedule = { currentScheduleActions.newSchedule() },
            onOpenSchedule = { currentScheduleActions.openSchedule() },
            onSaveSchedule = { currentScheduleActions.saveSchedule() },
            onSaveScheduleAs = { currentScheduleActions.saveScheduleAs() },
            onCloseSchedule = { currentScheduleActions.newSchedule() },
            onRemoveFromSchedule = {
                selectedScheduleItemId?.let {
                    currentScheduleActions.removeSelected()
                    selectedScheduleItemId = null
                }
            },
            onClearSchedule = {
                currentScheduleActions.clearSchedule()
                selectedScheduleItemId = null
            },
            showDeveloperMenu = devMode,
            isPresenterWindowVisible = presenterManager.showPresenterWindow.value,
            onSetPresenterWindowVisible = { presenterManager.setShowPresenterWindow(it) },
            isDevWindowAlwaysOnTop = presenterManager.devWindowAlwaysOnTop.value,
            onSetDevWindowAlwaysOnTop = { presenterManager.setDevWindowAlwaysOnTop(it) },
            isSimulatingMissingOutputs = appSettings.projectionSettings.simulateMissingOutputs,
            onSetSimulatingMissingOutputs = { on ->
                appSettings = appSettings.copy(
                    projectionSettings = appSettings.projectionSettings.copy(simulateMissingOutputs = on)
                )
                settingsManager.saveSettings(appSettings)
            },
            onOpenStyleEditor = ::openStyleEditor,
            onOpenMemoryMonitor = ::openMemoryMonitor,
            onOpenStoryPrompt = { showStoryPrompt = true },
            // Shows it whether or not it has been seen, like Replay intro.
            onOpenWickIntro = { helperState.replayIntro = true },
            onOpenBibleEditor = {
                bibleEditorFirst = null
                showBibleEditorWindow = true
            },
            onOpenLogRetention = { showLogRetentionDialog = true },
        )
    }
}

/** The main screen, wired to the app: the live output, the calendar, the server and Instance Link. */
@Composable
internal fun MainWindowScope.MainDesktopHost() {
    with(root) {
        val upcomingServiceLoad by serviceAutoLoader.upcoming.collectAsState()
        val scheduleService by serviceAutoLoader.scheduleService.collectAsState()
        val instanceLinkStatus = instanceLinkViewModel.connectionStatus.collectAsState().value
        val instanceLinkIsControllerConnected =
            isControllerConnected(instanceLinkStatus, appSettings.instanceLink.role)
        val instanceLinkUsesRemoteContent =
            shouldUseRemoteContent(instanceLinkStatus, appSettings.instanceLink.role)
        CompositionLocalProvider(
            LocalActionChoices provides rememberActionChoices(),
            LocalShowControlEnabled provides true,
            LocalShowControlDevMode provides devMode,
        ) {
            MainDesktop(
                showCrashFeedbackAtStart = showCrashFeedback,
                hostWindow = window,
                appSettings = appSettings,
                livePreviewAppSettings = effectiveAppSettings,
                activeQuickBackground = activeQuickBackground,
                onQuickBackgroundPicked = { activeQuickBackground = it },
                presenterManager = presenterManager,
                statisticsManager = statisticsManager,
                verseSequenceLog = verseSequenceLog,
                onShowSettings = { openOptionsDialog(0) },
                onShowBackgroundSettings = { openOptionsDialog(OPTIONS_TAB_BACKGROUND) },
                onShowBibleSettings = { openOptionsDialog(optionsTabIndexOf(SettingsPage.BIBLE)) },
                onFixDamagedVerses = { file ->
                    bibleEditorFirst = file
                    showBibleEditorWindow = true
                },
                onSettingsChange = { updateFn ->
                    appSettings = updateFn(appSettings)
                    settingsManager.saveSettings(appSettings)
                },
                theme = theme,
                qaManager = qaManager,
                onOpenLottieGen = { outputDir, onSaved ->
                    if (isUsableOutputDir(outputDir)) {
                        lottieGenOutputDir = File(outputDir)
                        lottieGenOnFileSaved = onSaved
                        showLottieGenWindow = true
                    } else {
                        javax.swing.JOptionPane.showMessageDialog(
                            null,
                            "Please set a Lower Third folder in Settings first.",
                            "No Folder Configured",
                            javax.swing.JOptionPane.WARNING_MESSAGE
                        )
                    }
                },
                sttManager = sttManager,
                dialogDismissSignal = dialogDismissSignal,
                companionSatelliteViewModel = companionSatelliteViewModel,
                onRequestDeveloperMenuUnlock = { developerMenuUnlocked = true },
                live = liveOutputCallbacks(),
                service = servicePlanLink(upcomingServiceLoad, scheduleService),
                publish = mainDesktopPublishers(),
                flows = remoteControlFlows(),
                link = instanceLinkBridge(instanceLinkIsControllerConnected, instanceLinkUsesRemoteContent),
                web = webAccessState(),
                signage = root.signageTabInput(),
            )
        }
    }
}

private fun MainWindowScope.liveOutputCallbacks(): LiveOutputCallbacks = with(root) {
    LiveOutputCallbacks(
        onRowWentLive = { item ->
            liveDurationLog.wentLive(item)
            lastLiveRowId = item.id
        },
        onRowActions = { item, actions -> runRowActions(item, actions) },
        onRunMacro = ::runMacro,
        onAdvance = { forward -> showRunner.run(listOf(if (forward) Action.Advance else Action.Retreat)) },
        onAdvancePastEnd = { forward -> showRunner.run(listOf(if (forward) Action.NextItem else Action.PreviousItem)) },
        controlHub = controlHub,
        macroHooks = macroHooks(),
        devMode = devMode,
        bibleEditsRevision = bibleEditsRevision,
        onVerseSelected = { verses -> presenterManager.previewBus.forVerses(verses).setSelectedVerses(verses) },
        // Line mode used to push the section straight to the outputs from
        // here. That put the words on screen behind the transition driver's
        // back, so the Lottie band animated a swap for text that had
        // already changed. Every mode now goes through the driver.
        // Through the Preview bus: the song on air is stepped, another one cued -- see forSong.
        onSongItemSelected = { section -> presenterManager.previewBus.forSong(section).setLyricSection(section) },
        onAllSectionsChanged = { presenterManager.previewBus.forSong(it.firstOrNull()).setAllLyricSections(it) },
        onSectionIndexChanged = { presenterManager.previewBus.songStepTarget.setSongDisplaySectionIndex(it) },
        onLineIndexChanged = { presenterManager.previewBus.songStepTarget.setSongDisplayLineIndex(it) },
        presenting = { mode ->
            presenterManager.previewBus.present(mode)
            if (shouldShowPresenterWindowFor(mode)) {
                presenterManager.setShowPresenterWindow(true)
            }
        },
    )
}

private fun MainWindowScope.servicePlanLink(
    upcomingServiceLoad: UpcomingLoad?,
    scheduleService: ScheduleServiceLink?,
): ServicePlanLink = with(root) {
    ServicePlanLink(
        onPresentCue = fireScheduleCue,
        upcomingServiceLoad = upcomingServiceLoad,
        onLoadServiceNow = { replace ->
            upcomingServiceLoad?.let { upcoming ->
                coroutineScope.launch {
                    serviceAutoLoader.loadNow(upcoming.serviceId, replace)
                }
            }
        },
        scheduleService = scheduleService,
        onSaveScheduleToCalendar = {
            coroutineScope.launch { serviceAutoLoader.saveScheduleToService() }
        },
        onAddScheduleToCalendar = {
            calendarNewServiceFromSchedule++
            showCalendarWindow = true
        },
        typicalSongSeconds = { song ->
            liveDurationLog.median(
                ScheduleItem.SongItem(
                    id = song.songId,
                    songNumber = song.number.toIntOrNull() ?: 0,
                    title = song.title,
                    songbook = song.songbook,
                    songId = song.songId,
                )
            )
        },
    )
}

private fun MainWindowScope.mainDesktopPublishers(): MainDesktopPublishers = with(root) {
    MainDesktopPublishers(
        onScheduleActionsReady = { scheduleActions = it },
        onScheduleItemSelected = { itemId -> selectedScheduleItemId = itemId },
        onSongsLoaded = { songs ->
            helperSongCount = songs.size
            libraryTally.songsLoaded(songs.map { it.songbook })
            helperSongs = songs
            companionServer.publishSongs(songs)
        },
        onCurrentTabChange = { tab -> helperCurrentTab = tab },
        onScenesChanged = { scenes -> scenesForInstanceLink = scenes },
        onBibleTranslationsLoaded = { count -> libraryTally.biblesLoaded(count) },
        onBibleLoaded = { bible, translation ->
            primaryBibleForInstanceLink = bible
            companionServer.publishBible(
                bible,
                translation,
                filePath = bibleFilePath(
                    appSettings.bibleSettings.storageDirectory,
                    translation
                )
            )
        },
        onScheduleChanged = { items ->
            currentScheduleItems = items
            companionServer.updateSchedule(items)
        },
        onScheduleViewChanged = companionServer::updateScheduleView,
        onPresentationSlidesLoaded = { id, filePath, fileName, fileType, slides, notes ->
            companionServer.updatePresentation(
                id, filePath, fileName, fileType, slides, notes,
            )
        },
        onPicturesLoaded = { folderId, folderName, folderPath, imageFiles ->
            companionServer.updatePictures(folderId, folderName, folderPath, imageFiles)
        },
        onSlideChanged = { id, index, total, isPlaying ->
            companionServer.broadcastSlideChange(id, index, total, isPlaying)
        },
    )
}

private fun MainWindowScope.remoteControlFlows(): RemoteControlFlows = with(root) {
    RemoteControlFlows(
        selectPictureImageFlow = kotlinx.coroutines.flow.flow {
            companionServer.onSelectPicture.collect { req ->
                emit(req.folderId to req.index)
            }
        },
        resolveImageFile = { folderId, index ->
            companionServer.getImageFile(folderId, index)
        },
        selectSlideFlow = kotlinx.coroutines.flow.flow {
            companionServer.onSelectSlide.collect { req ->
                emit(req.id to req.index)
            }
        },
        selectBibleVerseFlow = kotlinx.coroutines.flow.flow {
            companionServer.onSelectBibleVerse.collect { req ->
                emit(req)
            }
        },
        remoteSelectSongFlow = remoteSelectSongFlow,
        remoteSelectPictureFlow = remoteSelectPictureFlow,
        remoteSelectPresentationFlow = remoteSelectPresentationFlow,
        remoteSelectMediaFlow = remoteSelectMediaFlow,
        nextPictureFlow = kotlinx.coroutines.flow.flow {
            companionServer.onNextPicture.collect { emit(Unit) }
        },
        previousPictureFlow = kotlinx.coroutines.flow.flow {
            companionServer.onPreviousPicture.collect { emit(Unit) }
        },
        nextSlideFlow = kotlinx.coroutines.flow.flow {
            companionServer.onNextSlide.collect { emit(Unit) }
        },
        previousSlideFlow = kotlinx.coroutines.flow.flow {
            companionServer.onPreviousSlide.collect { emit(Unit) }
        },
        uploadPresentationFlow = kotlinx.coroutines.flow.flow {
            companionServer.onPresentationUploaded.collect { file ->
                emit(file)
            }
        },
        remotePresentationPlayPauseFlow = companionServer.onPresentationPlayPause,
        remotePresentationLoopToggleFlow = companionServer.onPresentationLoopToggle,
        remotePresentationGotoFlow = companionServer.onPresentationGoto,
        selectTabFlow = helperSelectTabFlow,
        showReferenceFlow = helperShowReferenceFlow,
        bibleSearchFlow = bibleSearchFlow,
        songCommandFlow = songCommandFlow,
        bibleStepFlow = bibleStepFlow,
        slideCommandFlow = slideCommands,
    )
}

@Composable
private fun MainWindowScope.instanceLinkBridge(
    instanceLinkIsControllerConnected: Boolean,
    instanceLinkUsesRemoteContent: Boolean,
): InstanceLinkBridge = with(root) {
    InstanceLinkBridge(
        connectionStatus = instanceLinkViewModel.connectionStatus.collectAsState().value,
        nextRetryAtMs = instanceLinkViewModel.nextRetryAtMs.collectAsState().value,
        bibleUpdatedSignal =
            instanceLinkViewModel.bibleUpdatedSignal.collectAsState().value,
        secondaryBibleUpdatedSignal =
            instanceLinkViewModel.secondaryBibleUpdatedSignal.collectAsState().value,
        followingHost = appSettings.instanceLink.primaryHost,
        followerCount =
            companionServer.connectedInstanceLinkFollowers.collectAsState().value.size,
        onConnect = {
            val link = appSettings.instanceLink
            setInstanceLinkEnabled(true)
            instanceLinkViewModel.connect(
                link.primaryHost, link.primaryPort, link.apiKey, link.deviceId,
                link.reconnectDelayMs.toLong()
            )
        },
        onDisconnect = {
            setInstanceLinkEnabled(false)
            instanceLinkViewModel.disconnect()
        },
        remoteSchedule = instanceLinkViewModel.remoteSchedule.collectAsState().value,
        remoteSongCatalog = instanceLinkViewModel.remoteSongCatalog.collectAsState().value,
        fetchSongDetail = { number, songbook ->
            instanceLinkViewModel.fetchSongDetail(number, songbook)
        },
        fetchBibleFile = { instanceLinkViewModel.fetchBibleFile() },
        bibleSyncMode = appSettings.instanceLink.bibleSyncMode,
        fetchSecondaryBibleFile = {
            instanceLinkViewModel.fetchSecondaryBibleFile()
        },
        fetchBibleTranslations = { instanceLinkViewModel.fetchBibleTranslations() },
        onSecondaryBibleFilePathChanged = { path ->
            companionServer.updateSecondaryBibleFilePath(path)
        },
        onBibleFilePathsChanged = { paths ->
            companionServer.updateBibleFilePaths(paths)
        },
        sendAddToSchedule = if (canPushToSchedule(appSettings.instanceLink)) {
            { item, index -> instanceLinkViewModel.sendAddToSchedule(item, index) }
        } else null,
        sendRemoveFromSchedule = if (canPushToSchedule(appSettings.instanceLink)) {
            { id -> instanceLinkViewModel.sendRemoveFromSchedule(id) }
        } else null,
        role = appSettings.instanceLink.role,
        sendProject = if (instanceLinkIsControllerConnected) {
            // A row cued on Preview is projected on the primary when it is taken, not before.
            { item ->
                presenterManager.previewBus.onAir(cuedModeOf(item)) { instanceLinkViewModel.sendProject(item) }
            }
        } else null,
        sendVerse = if (instanceLinkIsControllerConnected) {
            { bookName, chapter, verseNumber, verseText, verseRange ->
                instanceLinkViewModel.sendSelectBibleVerse(bookName, chapter, verseNumber, verseText, verseRange)
            }
        } else null,
        sendSongSection = if (instanceLinkIsControllerConnected) {
            { number, section, lineIndex ->
                instanceLinkViewModel.sendSelectSongSection(number, section, lineIndex)
            }
        } else null,
        sendClear = if (instanceLinkIsControllerConnected) {
            { instanceLinkViewModel.sendClear() }
        } else null,
        sendBibleHold = if (instanceLinkIsControllerConnected) {
            { hold -> instanceLinkViewModel.sendBibleHold(hold) }
        } else null,
        sendNextPicture = if (instanceLinkIsControllerConnected) {
            { instanceLinkViewModel.sendNextPicture() }
        } else null,
        sendPreviousPicture = if (instanceLinkIsControllerConnected) {
            { instanceLinkViewModel.sendPreviousPicture() }
        } else null,
        sendNextSlide = if (instanceLinkIsControllerConnected) {
            { instanceLinkViewModel.sendNextSlide() }
        } else null,
        sendPreviousSlide = if (instanceLinkIsControllerConnected) {
            { instanceLinkViewModel.sendPreviousSlide() }
        } else null,
        fetchPictureImageBytes = if (instanceLinkUsesRemoteContent) {
            { folderId, index ->
                instanceLinkViewModel.fetchPictureImageBytes(folderId, index)
            }
        } else null,
        fetchPresentationSlideBytes = if (instanceLinkUsesRemoteContent) {
            { id, index -> instanceLinkViewModel.fetchPresentationSlideBytes(id, index) }
        } else null,
        mediaStreamUrl = remoteMediaStreamUrl(appSettings.instanceLink, instanceLinkUsesRemoteContent),
    )
}

/** Where a mirrored video streams from on the primary, or null while this instance plays its own. */
private fun remoteMediaStreamUrl(link: InstanceLinkSettings, usesRemoteContent: Boolean): ((String) -> String)? =
    if (usesRemoteContent) {
        { itemId: String ->
            instanceLinkMediaStreamUrl(
                link.primaryHost, link.primaryPort, link.apiKey, itemId,
            )
        }
    } else null

@Composable
private fun MainWindowScope.webAccessState(): WebAccessState = with(root) {
    WebAccessState(
        serverUrl = companionServer.serverUrl.collectAsState().value,
        tunnelStatus = tunnelStatus,
        tunnelUrl = tunnelUrl ?: "",
        onStartTunnel = {
            companionServer.tunnelManager.start(appSettings.serverSettings.port)
        },
        onStopTunnel = { companionServer.tunnelManager.stop() },
        qaDisplayUrl = qaDisplayUrl,
        onQaDisplayUrlChanged = { qaDisplayUrl = it },
        presentationDisplayUrl = presentationDisplayUrl,
        onPresentationDisplayUrlChanged = { presentationDisplayUrl = it },
        presentationFrozen = presentationFrozen,
        onFreezeToggle = {
            presentationFrozen = !presentationFrozen
            companionServer.broadcastFreezeChange(presentationFrozen)
            presenterManager.setSlideFrozen(presentationFrozen)
        },
        onClearPresentation = {
            companionServer.clearPresentationState()
            presenterManager.requestClearDisplay()
        },
    )
}

/** View → Layout, read from and written to the settings; shown/hidden is the current window mode's. */
@Composable
private fun MainWindowScope.mainLayoutMenu(): MainLayoutMenu = with(root) {
    val maximized = isMaximizedPlacement(LocalMainWindowState.current?.placement)
    val current = if (maximized) appSettings.maximizedLayout else appSettings.windowedLayout
    MainLayoutMenu(
        state = MainLayoutState(
            stacked = appSettings.mainLayoutMode == Constants.MAIN_LAYOUT_STACKED,
            swapped = appSettings.mainLayoutSwapped,
            scheduleShown = !current.schedulePanelCollapsed,
            previewShown = !current.previewPanelCollapsed,
            scheduleDetached = appSettings.scheduleDetached,
            previewDetached = appSettings.previewDetached,
        ),
        onChange = { picked ->
            val mode = if (picked.stacked) Constants.MAIN_LAYOUT_STACKED else Constants.MAIN_LAYOUT_COLUMNS
            appSettings = withPreviewPanelCollapsed(
                withSchedulePanelCollapsed(appSettings, maximized, !picked.scheduleShown),
                maximized,
                !picked.previewShown,
            ).copy(
                mainLayoutMode = mode,
                mainLayoutSwapped = picked.swapped,
                scheduleDetached = picked.scheduleDetached,
                previewDetached = picked.previewDetached,
            )
        },
    )
}
