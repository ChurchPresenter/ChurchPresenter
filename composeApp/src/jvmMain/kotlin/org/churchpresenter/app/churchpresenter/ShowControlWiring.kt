package org.churchpresenter.app.churchpresenter

import org.churchpresenter.schedule.PassageBook
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.liveoutput.withPreviewMode
import org.churchpresenter.showcontrol.ActionRunner
import org.churchpresenter.app.churchpresenter.remote.AppShowHost
import org.churchpresenter.app.churchpresenter.remote.ShowOutlets
import org.churchpresenter.app.churchpresenter.remote.executeProjectItem
import org.churchpresenter.liveoutput.PreviewBus
import org.churchpresenter.liveoutput.cuedModeOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import org.churchpresenter.schedule.ActionChoices
import org.churchpresenter.schedule.BibleChoice
import org.churchpresenter.app.churchpresenter.remote.RemoteSongSelection
import org.churchpresenter.core.models.songs.MAX_SONG_TRANSLATIONS
import org.churchpresenter.settings.languageLabel
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.server.broadcastFreezeChange
import org.churchpresenter.sharedui.utils.defaultSongLanguageName
import org.churchpresenter.bible.bibleDisplayNames
import org.churchpresenter.profiles.FileManager
import org.churchpresenter.settings.macroNamed
import java.io.File
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.showcontrol.ShowHost
import kotlin.math.roundToInt
import org.churchpresenter.controlin.PortState
import org.churchpresenter.controlin.TriggerKinds

/**
 * The show-control host over the root's own state (`docs/SHOW_CONTROL.md`, Actions): what an
 * action does to the schedule, the media, OBS, the ATEM and Companion. One of MainDesktop's wiring
 * pieces, under the standing exception AGENT.md records for them.
 */
internal fun AppRootState.appShowHost(): ShowHost = AppShowHost(
    presenterManager = presenterManager,
    // Preview mode is dev mode only; outside it the host sees it off, as the outputs do.
    settings = { if (devMode) appSettings else appSettings.withPreviewMode(false) },
    outlets = ShowOutlets(
        rows = { currentScheduleItems },
        currentRowId = { lastLiveRowId ?: selectedScheduleItemId },
        // A row an action puts live does not run its own actions: two rows naming each other loop.
        goLive = { item, plays -> projectFromCalendar(item, plays, runActions = false) },
        // A row next or previous reaches does, as one stepped to by hand does, a chain level deeper.
        rowActions = { item, depth -> runRowActionsNow(item, depth) },
        toPreview = { item ->
            executeProjectItem(
                item,
                currentScheduleActions,
                presenterManager.previewBus.forNewItem(cuedModeOf(item)),
                currentScheduleItems,
            )
        },
        media = mediaOutlet(
            mediaViewModel::play,
            mediaViewModel::pause,
            mediaViewModel::stop,
            mediaViewModel::togglePlayPause,
        ),
        obsScene = obsManager::setScene,
        obsOutput = obsManager::setOutput,
        controlOut = { message ->
            val status = controlHub.status.value
            val port = if (message.kind == TriggerKinds.OSC) status.oscOutput else status.midiOutput
            (port == PortState.OPEN).also { open -> if (open) controlHub.send(message) }
        },
        companion = ::pressCompanionButton,
        atem = { block -> runOnAtem(appSettings.atemSettings, block) },
        macro = { name -> appSettings.macros.macroNamed(name)?.actions },
        selectTab = { tab -> helperSelectTabFlow.tryEmit(tab) },
        devMode = { devMode },
        // As the helper does: the Settings window writes its own copy back on OK, which would undo this.
        changeSettings = { change ->
            if (showOptionsDialog) {
                false
            } else {
                appSettings = change(appSettings)
                settingsManager.saveSettings(appSettings)
                true
            }
        },
        searchBible = { query -> bibleSearchFlow.tryEmit(query) },
        showPassage = { reference -> helperShowReferenceFlow.tryEmit(reference) },
        showSong = { query ->
            val song = findHelperSong(helperSongs, query)
            song?.let {
                remoteSelectSongFlow.tryEmit(RemoteSongSelection(it.asScheduleItem(), goLive = true, source = "macro"))
            }
            song != null
        },
        // The tab is opened first: the command waits in its channel until the tab is there to take it.
        openItem = { item ->
            when (item) {
                is ScheduleItem.PictureItem -> remoteSelectPictureFlow.tryEmit(item)
                is ScheduleItem.PresentationItem -> remoteSelectPresentationFlow.tryEmit(item)
                is ScheduleItem.MediaItem -> remoteSelectMediaFlow.tryEmit(item)
                else -> Unit
            }
        },
        slideCommand = { command -> slideCommands.tryEmit(command) },
        showNote = { text -> macroNote = text },
        tabs = {
            val companionTab = appSettings.companionSatelliteConnections.any { it.showInTab && it.host.isNotBlank() }
            computeVisibleTabs(appSettings.hiddenTabs, false, companionTab)
        },
        currentTab = { helperCurrentTab },
        openWindow = ::openMacroWindow,
        live = liveSteps(),
        more = moreSteps(),
        mediaVolume = { (mediaViewModel.volume * PERCENT_FULL).roundToInt() },
        selectRow = { rowId ->
            currentScheduleItems.any { it.id == rowId }.also { found ->
                if (found) currentScheduleActions.selectItem(rowId)
            }
        },
        mediaChange = ::changeMedia,
        showMedia = ::showMedia,
        // The media a step before it just played may take a moment to start: it is given that long,
        // and then waited on until it stops. Nothing starting in that time runs on at once.
        awaitMediaEnd = {
            val playing = snapshotFlow { mediaViewModel.isPlaying }
            if (withTimeoutOrNull(MEDIA_START_GRACE_MS) { playing.first { it } } != null) {
                playing.first { !it }
            }
        },
        awaitOperator = { prompt -> awaitOperator(prompt) },
        // The tab's eye button and the clicker's blank key: black on the output, not Clear Display.
        blankPresentation = ::blankPresentation,
        songCommand = { command ->
            helperSelectTabFlow.tryEmit(Tabs.SONGS)
            songCommands.trySend(command)
        },
        log = { Log.warn(SHOW_CONTROL_TAG, it) },
    ),
)

/**
 * Runs the [actions] of the schedule row [item] as it reaches the air: now, or -- when it has just
 * gone to Preview -- on the Take that puts it there. Firing the row again starts them over.
 */
internal fun AppRootState.runRowActions(item: ScheduleItem, actions: List<Action>) {
    presenterManager.previewBus.runOnAir(item, actions) { list, key -> showRunner.run(list, key) }
}

/**
 * Runs the actions of the schedule row [item] now -- it has gone straight to air. [chainDepth] is
 * how many row-action lists led here; past [ActionRunner.MAX_CHAIN_DEPTH] the chain stops, so two
 * rows that step to each other cannot loop.
 */
internal fun AppRootState.runRowActionsNow(item: ScheduleItem, chainDepth: Int = -1) {
    val actions = currentScheduleActions.currentActions()[item.id].orEmpty()
    runRowActionsChained(item.id, actions, chainDepth) { list, key, depth -> showRunner.run(list, key, depth) }
}

/** Hands [actions] to [run], keyed by [item]'s id, once [item] reaches the air -- see [PreviewBus.onAir]. */
internal fun PreviewBus.runOnAir(item: ScheduleItem, actions: List<Action>, run: (List<Action>, String) -> Unit) {
    if (actions.isEmpty()) return
    onAir(cuedModeOf(item)) { run(actions, item.id) }
}

/**
 * Stops the action lists still running -- their waits included -- whenever an operator clears the
 * outputs. A clear that a list asks for itself, or that a media file ending asks for, leaves them be.
 */
@Composable
internal fun MainWindowScope.ShowControlEffects() = ShowControlEffects(root.presenterManager, root.showRunner)

/** Cancels what [runner] is running whenever an operator clears [presenterManager]'s outputs. */
@Composable
internal fun ShowControlEffects(presenterManager: PresenterManager, runner: ActionRunner) {
    LaunchedEffect(presenterManager, runner) {
        snapshotFlow { presenterManager.operatorClears.intValue }
            .drop(1)
            .collect { runner.cancelAll() }
    }
}

/** What the row-action editor offers: the saved things in settings, the lower thirds on disk, OBS and Companion. */
@Composable
internal fun MainWindowScope.rememberActionChoices(): ActionChoices {
    val settings = root.appSettings
    val folder = settings.streamingSettings.lowerThirdFolder
    val lowerThirds by produceState(emptyList<String>(), folder) {
        value = withContext(Dispatchers.IO) { lowerThirdPresetNames(File(folder)) }
    }
    val obsScenes = root.obsManager.scenes.value
    val bible = settings.bibleSettings
    val customNames = bible.customNames()
    // Naming a Bible reads its file's header, so it is done off the event thread.
    val bibles by produceState(emptyList<BibleChoice>(), bible.storageDirectory, customNames) {
        value = withContext(Dispatchers.IO) {
            // The files in the Bible folder, as Settings → Bible lists them.
            val files = FileManager().getBibleFilesInDirectory(bible.storageDirectory)
            bibleDisplayNames(bible.storageDirectory, files, customNames)
                .map { (fileName, name) -> BibleChoice(fileName, name) }
        }
    }
    val songs = root.helperSongs
    val songbooks = remember(songs) { songs.map { it.songbook }.filter { it.isNotBlank() }.distinct().sorted() }
    val songLanguages = List(MAX_SONG_TRANSLATIONS) { slot ->
        settings.songSettings.languageLabel(slot).ifBlank { defaultSongLanguageName(slot) }
    }
    val scenes = root.scenesForInstanceLink
    val loadedBible = root.primaryBibleForInstanceLink
    // Every chapter's verse count, for the Show passage step's dropdowns: read off the event thread.
    val passageBooks by produceState(emptyList<PassageBook>(), loadedBible) {
        value = withContext(Dispatchers.IO) { passageBooks(loadedBible) }
    }
    return remember(settings, lowerThirds, obsScenes, bibles, songbooks, songLanguages, scenes, passageBooks) {
        actionChoices(settings, lowerThirds, obsScenes, root.obsManager::requestScenes).copy(
            bibles = bibles,
            passageBooks = passageBooks,
            songbooks = songbooks,
            songLanguages = songLanguages,
            scenes = scenes.map { it.name },
            profiles = settings.projectionSettings.outputProfiles.map { it.name },
        )
    }
}

/** The lower-third presets in [folder], by the name a lower-third action runs them by. */
internal fun lowerThirdPresetNames(folder: File): List<String> =
    folder.listFiles()?.filter { it.isFile && it.extension.equals("json", ignoreCase = true) }
        ?.map { it.nameWithoutExtension }?.sorted().orEmpty()

/** Blanks the presentation output, brings it back or -- null -- toggles it; false with none live to blank. */
private fun AppRootState.blankPresentation(on: Boolean?): Boolean {
    val blank = on ?: !presentationFrozen
    val allowed = !blank || presenterManager.isLive(Presenting.PRESENTATION)
    if (allowed && blank != presentationFrozen) {
        presentationFrozen = blank
        companionServer.broadcastFreezeChange(blank)
        presenterManager.setSlideFrozen(blank)
    }
    return allowed
}

/** Presses the button [press] names on the first surface of its connection that is showing. */
private fun AppRootState.pressCompanionButton(press: Action.CompanionPress): Boolean =
    pressOnSurface(press, companionSatelliteViewModel::pressButton)

internal const val SHOW_CONTROL_TAG = "ShowControl"

/** How long Wait for media to end gives media to start playing before it runs on. */
private const val MEDIA_START_GRACE_MS = 5_000L

/** A volume of 1.0, as the Media tab's percent. */
private const val PERCENT_FULL = 100
