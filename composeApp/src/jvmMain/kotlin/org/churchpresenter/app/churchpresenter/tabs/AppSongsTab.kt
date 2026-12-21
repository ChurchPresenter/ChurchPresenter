package org.churchpresenter.app.churchpresenter.tabs

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.dialogs.songEditorBackgroundButton
import org.churchpresenter.helper.ui.GuideSpotlightHost
import org.churchpresenter.liveoutput.lottieBandPath
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.profileFor
import org.churchpresenter.settings.stageMonitorScreenIndices
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.utils.UsageEvent
import org.churchpresenter.sharedui.utils.UsageEvents
import org.churchpresenter.songs.EditSongDialog
import org.churchpresenter.songs.EditorWindowHost
import org.churchpresenter.songs.SimpleSongEditorDialog
import org.churchpresenter.songs.SongEditorRequest
import org.churchpresenter.songs.modelessEditorWindow
import org.churchpresenter.songs.ownedEditorWindow
import org.churchpresenter.statistics.StatisticsManager
import org.churchpresenter.telemetry.isChordChartPresentation
import org.churchpresenter.telemetry.isLiveOutput
import org.churchpresenter.telemetry.isSplitScreenSong
import org.churchpresenter.telemetry.songLanguageEvent
import org.churchpresenter.theme.ThemeMode

/**
 * The `:songs` tab's editor for [request]: the simplified one or [EditSongDialog], as
 * [AppSettings.simpleSongEditor] says. Each offers a switch to the other, which is remembered and
 * carries the song as typed so far across, so nothing is lost by changing editor mid-edit. The
 * metronome tempo is only ever read by the stage monitor, so the full editor's field that sets it is
 * offered only when one is configured.
 */
@Composable
fun AppSongEditor(
    request: SongEditorRequest,
    theme: ThemeMode,
    appSettings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    /** Opens the simplified editor's window; a test passes one that draws the editor in place. */
    simpleWindow: EditorWindowHost = ::modelessEditorWindow,
    /** Opens the full editor's window; likewise. */
    fullWindow: EditorWindowHost = ::ownedEditorWindow,
) {
    // The song as typed in the editor just left, until this request closes.
    var carried by remember(request.isVisible, request.song) { mutableStateOf<SongItem?>(null) }
    val song = carried ?: request.song
    fun switchEditor(simple: Boolean, typed: SongItem) {
        carried = typed
        onSettingsChange { it.copy(simpleSongEditor = simple) }
    }
    if (appSettings.simpleSongEditor) {
        SimpleSongEditorDialog(
            isVisible = request.isVisible,
            song = song,
            songbooks = request.songbooks,
            existingSongs = request.existingSongs,
            isNewSong = request.isNewSong,
            theme = theme,
            onDismiss = request.onDismiss,
            onSave = { saved -> request.onSave(saved, request.tuning) },
            onUseFullEditor = { typed -> switchEditor(simple = false, typed) },
            saveError = request.saveError,
            folderPrompt = request.folderPrompt,
            appSettings = appSettings,
            windowContent = { content -> GuideSpotlightHost(Modifier.fillMaxSize()) { content() } },
            host = simpleWindow,
        )
        return
    }
    EditSongDialog(
        backgroundButton = songEditorBackgroundButton,
        isVisible = request.isVisible,
        song = song,
        songbooks = request.songbooks,
        existingSongs = request.existingSongs,
        isNewSong = request.isNewSong,
        theme = theme,
        tuning = request.tuning,
        showTuningFields = stageMonitorScreenIndices(appSettings.projectionSettings).isNotEmpty(),
        chordsVisible = request.chordsVisible,
        typicalSeconds = request.typicalSeconds,
        onChordsVisibleChange = request.onChordsVisibleChange,
        onApplyBackgroundToSongbook = request.onApplyBackgroundToSongbook,
        languageNames = request.languageNames,
        appSettings = appSettings,
        onDismiss = request.onDismiss,
        onSave = request.onSave,
        // The editor's own spotlight: Wick's song translation and chords tours ring its controls.
        windowContent = { content -> GuideSpotlightHost(Modifier.fillMaxSize()) { content() } },
        onUseSimpleEditor = { typed -> switchEditor(simple = true, typed) },
        saveError = request.saveError,
        folderPrompt = request.folderPrompt,
        host = fullWindow,
    )
}

/**
 * A different song has just gone live from the Songs tab: it is counted for the usage report, and
 * the bilingual, split-screen, lottie-band and chord-chart presentations it went out in are
 * recorded — bilingual worship actually happening, rather than merely being configured.
 */
fun recordSongWentLive(song: SongItem, appSettings: AppSettings, statisticsManager: StatisticsManager?) {
    statisticsManager?.recordSongDisplay(
        songId = song.songId,
        songNumber = song.number.toIntOrNull() ?: 0,
        title = song.title,
        songbook = song.songbook,
        author = song.author,
    )
    val proj = appSettings.projectionSettings
    val outputs = proj.screenAssignments
        .filter { it.isLiveOutput(proj.unusedScreens) }
        .mapNotNull { proj.profileFor(it) }
    UsageEvents.record(UsageEvent.SONG_LIVE)
    songLanguageEvent(song, outputs)?.let { UsageEvents.record(it) }
    if (isSplitScreenSong(outputs)) UsageEvents.record(UsageEvent.SONG_SPLIT_SCREEN)
    if (lottieBandPath(appSettings, Presenting.LYRICS) != null) {
        UsageEvents.record(UsageEvent.SONG_LOTTIE_BAND)
    }
    if (isChordChartPresentation(song, outputs)) {
        UsageEvents.record(UsageEvent.SONG_CHORD_CHART)
    }
}
