package org.churchpresenter.songs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogModalityType
import androidx.compose.ui.window.DialogWindow
import org.churchpresenter.calendar.model.formatDuration
import org.churchpresenter.core.models.songs.SongBackground
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.core.models.songs.SongTuning
import org.churchpresenter.sharedui.utils.AppWindowRoot
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.edit_song
import org.churchpresenter.strings.generated.resources.new_song
import org.churchpresenter.strings.generated.resources.save
import org.churchpresenter.strings.generated.resources.simple_editor_open
import org.churchpresenter.strings.generated.resources.song_stats
import org.churchpresenter.strings.generated.resources.song_typical_live
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.theme.components.GhostButton
import org.churchpresenter.theme.components.RaisedButton
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.composables.PaneTab
import org.churchpresenter.sharedui.composables.PaneTabRow
import org.churchpresenter.strings.generated.resources.song_pane_output
import org.churchpresenter.strings.generated.resources.song_chords
import org.churchpresenter.strings.generated.resources.song_pane_in_order
import org.churchpresenter.settings.operatorSongSettings
import org.churchpresenter.core.models.songs.MAX_SONG_TRANSLATIONS

/** The Background button's slot: the app draws `:profiles`' `SongBackgroundButton` in it. */
typealias SongBackgroundButtonSlot = @Composable (SongBackgroundButtonState) -> Unit

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun EditSongDialog(
    isVisible: Boolean,
    song: SongItem?,
    backgroundButton: SongBackgroundButtonSlot,
    songbooks: List<String> = emptyList(),
    existingSongs: List<SongItem> = emptyList(),
    isNewSong: Boolean = false,
    theme: ThemeMode,
    tuning: SongTuning = SongTuning(),
    showTuningFields: Boolean = false,
    chordsVisible: Boolean = true,
    /**
     * How long this song usually stays on screen here, in seconds, or null until it is known.
     *
     * Measured rather than typed -- see `LiveDurationLog`. Shown beside the section and word
     * counts because that is where somebody editing a song asks "how long does this one run".
     */
    typicalSeconds: Int? = null,
    onChordsVisibleChange: (Boolean) -> Unit = {},
    onApplyBackgroundToSongbook: ((songbook: String, background: SongBackground,
                                  lowerThirdBackground: SongBackground) -> Unit)? = null,
    /**
     * What the operator calls each of the song's languages, `0` being the primary -- blank where
     * unnamed. Install-wide rather than this song's: it is the name the profiles' song languages
     * and the output language switch show too.
     */
    languageNames: List<String> = emptyList(),
    /**
     * The settings the outputs draw by, for the Output tab's previews of the slide being edited.
     * Null leaves the tab out, and the right-hand pane is the chord preview alone.
     */
    appSettings: AppSettings? = null,
    onDismiss: () -> Unit,
    onSave: (SongItem, SongTuning) -> Unit,
    /**
     * Wraps the window's content — the app passes its helper's spotlight, so a tour can ring the
     * editor's controls. Draws the content as it is by default.
     */
    windowContent: @Composable (content: @Composable () -> Unit) -> Unit = { it() },
    /**
     * Opens the simplified editor over the song as typed so far; null leaves the footer's
     * Simple editor button out.
     */
    onUseSimpleEditor: ((SongItem) -> Unit)? = null,
    /** Why the last Save did not go through, shown beside the buttons; null when it did. */
    saveError: String? = null,
    /** Set while Save waits for a songs folder: the warning asking for one. */
    folderPrompt: SongsFolderPrompt? = null,
) {
    if (!isVisible || song == null) return

    val mainWindowState = LocalMainWindowState.current
    DialogWindow(
        onCloseRequest = onDismiss,
        state = rememberCenteredDialogState(mainWindowState, 1280.dp, 820.dp),
        title = if (isNewSong) stringResource(Res.string.new_song) else stringResource(Res.string.edit_song),
        resizable = true,
        // Above the main window but not blocking it: a song can be looked up or put on screen
        // while this one is being typed.
        modalityType = DialogModalityType.Modeless,
    ) {
        TakesKeyboard(window)
        windowContent {
            EditSongContent(
                song = song,
                backgroundButton = backgroundButton,
                songbooks = songbooks,
                existingSongs = existingSongs,
                isNewSong = isNewSong,
                theme = theme,
                tuning = tuning,
                showTuningFields = showTuningFields,
                chordsVisible = chordsVisible,
                typicalSeconds = typicalSeconds,
                onChordsVisibleChange = onChordsVisibleChange,
                isVisible = isVisible,
                onApplyBackgroundToSongbook = onApplyBackgroundToSongbook,
                languageNames = languageNames,
                appSettings = appSettings,
                onDismiss = onDismiss,
                onSave = onSave,
                onUseSimpleEditor = onUseSimpleEditor,
                saveError = saveError,
            )
        }
        SongsFolderPromptDialog(folderPrompt)
    }
}

/**
 * The song editor itself: the identifying fields, the lyric pane, the chord preview, and the Save
 * that rebuilds the song from them.
 *
 * Held apart from [EditSongDialog] because that function's only other statement is the
 * `DialogWindow` it opens, which cannot be composed on a headless machine. Keeping the window down
 * to that one call leaves the editing rules — the digits-only song number, the duplicate check, the
 * conditions under which Save is offered at all — reachable from a test.
 *
 * [isVisible] is taken only because the edit buffers are keyed on it, so that reopening the dialog
 * over the same song discards an abandoned edit rather than resuming it.
 *
 * [tuning] rides alongside rather than inside [SongItem] because tempo and capo are per-machine
 * settings (`AppSettings.songBpm`/`songCapo`, keyed by `songId`), not something written to the song
 * file. They are handed back through [onSave] so the caller commits everything in one place, and
 * only if the save took. [showTuningFields] hides them where they would mean nothing — there is no
 * stage monitor to read them.
 *
 * [chordsVisible] is the stored editor preference, reported back through [onChordsVisibleChange] so
 * the switch is remembered for the next song rather than reset with each one.
 */
@Composable
fun EditSongContent(
    song: SongItem,
    backgroundButton: SongBackgroundButtonSlot,
    songbooks: List<String>,
    existingSongs: List<SongItem>,
    isNewSong: Boolean,
    theme: ThemeMode,
    tuning: SongTuning = SongTuning(),
    showTuningFields: Boolean = false,
    chordsVisible: Boolean = true,
    /** How long this song usually runs here -- measured, see [EditSongDialog]. */
    typicalSeconds: Int? = null,
    onChordsVisibleChange: (Boolean) -> Unit = {},
    isVisible: Boolean = true,
    onApplyBackgroundToSongbook: ((songbook: String, background: SongBackground,
                                  lowerThirdBackground: SongBackground) -> Unit)? = null,
    /** What each language is called install-wide -- see [EditSongDialog]. */
    languageNames: List<String> = emptyList(),
    /** What the outputs draw by -- see [EditSongDialog]. */
    appSettings: AppSettings? = null,
    onDismiss: () -> Unit,
    onSave: (SongItem, SongTuning) -> Unit,
    /** See [EditSongDialog]. */
    onUseSimpleEditor: ((SongItem) -> Unit)? = null,
    /** See [EditSongDialog]. */
    saveError: String? = null,
) {
    val state = remember(isVisible, song) { EditSongState(song) }
    state.isNewSong = isNewSong
    val tuningDraft = remember(isVisible, song, tuning) { EditSongTuning(tuning) }
    // Read only: the names are renamed from the Songs tab's Languages menu, not per song.
    val names = remember(languageNames) { List(MAX_SONG_TRANSLATIONS) { languageNames.getOrElse(it) { "" } } }
    // Keyed on the setting rather than on the song: the switch is remembered across songs, so it
    // resyncs when the stored preference changes and survives opening the next song.
    var showChords by remember(chordsVisible) { mutableStateOf(chordsVisible) }
    val repeatChorus = appSettings?.operatorSongSettings()?.autoRepeatChorus ?: false
    val sections = rememberBuiltOffEventThread(state.lyrics.text, repeatChorus, null) {
        editSongSectionsOf(state.lyrics.text, repeatChorus)
    }
    val duplicates = remember(existingSongs) { SongDuplicateIndex(existingSongs) }
    val isDuplicate = remember(duplicates, state.number, state.title, state.songbook) {
        state.isDuplicateIn(duplicates)
    }

    AppWindowRoot(theme = theme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                EditSongMetadata(
                    state = state,
                    names = names,
                    tuning = tuningDraft.takeIf { showTuningFields },
                    songbooks = songbooks,
                    isVisible = isVisible,
                    isDuplicate = isDuplicate,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // ── Body: editor on the left, the song as the band reads it on the right ────
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    EditSongEditorColumn(
                        state = state,
                        toolbar = {
                            EditSongToolbar(
                                state = state,
                                names = names,
                                backgroundButton = backgroundButton,
                                onApplyBackgroundToSongbook = onApplyBackgroundToSongbook,
                                showChords = showChords,
                                onToggleChords = {
                                    showChords = !showChords
                                    onChordsVisibleChange(showChords)
                                },
                            )
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    EditSongOrderColumn(state, sections)
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    EditSongRightPane(state, sections, showChords, appSettings)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                EditSongComments(notes = state.notes, onNotesChange = { state.notes = it })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                EditSongFooter(
                    stats = rememberSongStats(state.paneValue.text),
                    typicalSeconds = typicalSeconds,
                    saveError = saveError,
                    // A new song needs a title; with no song book it is kept at the top of the folder.
                    saveEnabled = !isDuplicate && (!isNewSong || state.title.isNotBlank()),
                    onDismiss = onDismiss,
                    onUseSimpleEditor = onUseSimpleEditor?.let { open -> { open(state.toSongItem()) } },
                    onSave = {
                        val updatedSong = state.toSongItem()
                        onSave(updatedSong, tuningDraft.toSongTuning())
                    },
                )
            }
        }
    }
}

/** The footer's counts for [text], worked out off the event thread as the song is typed. */
@Composable
private fun rememberSongStats(text: String): SongStats =
    rememberBuiltOffEventThread(text, null, null) { songStatsOf(buildPreviewSections(text, showChords = false)) }

/** The views on the right: as the outputs show it, as the band reads it, and in the order it plays. */
private enum class RightPane { OUTPUT, CHORDS, IN_ORDER }

/**
 * The right-hand pane: the Output and Chords tabs, or the chord preview alone where the editor was
 * opened without the settings the outputs draw by.
 */
@Composable
private fun EditSongRightPane(
    state: EditSongState,
    sections: EditSongSections,
    showChords: Boolean,
    appSettings: AppSettings?,
) {
    val paneModifier = Modifier.width(RIGHT_PANE_WIDTH).fillMaxHeight()
    if (appSettings == null) {
        EditSongChordPreview(state, showChords, paneModifier)
        return
    }
    var pane by remember { mutableStateOf(RightPane.OUTPUT) }
    Column(paneModifier) {
        PaneTabRow(Modifier.padding(start = 14.dp, top = 9.dp)) {
            PaneTab(
                stringResource(Res.string.song_pane_output),
                pane == RightPane.OUTPUT,
                Modifier.testTag(RIGHT_PANE_OUTPUT_TAG),
            ) { pane = RightPane.OUTPUT }
            PaneTab(
                stringResource(Res.string.song_chords),
                pane == RightPane.CHORDS,
                Modifier.testTag(RIGHT_PANE_CHORDS_TAG),
            ) { pane = RightPane.CHORDS }
            PaneTab(
                stringResource(Res.string.song_pane_in_order),
                pane == RightPane.IN_ORDER,
                Modifier.testTag(RIGHT_PANE_IN_ORDER_TAG),
            ) { pane = RightPane.IN_ORDER }
        }
        when (pane) {
            RightPane.OUTPUT -> EditSongOutputPane(state, appSettings, Modifier.weight(1f).fillMaxWidth())
            RightPane.CHORDS -> EditSongChordPreview(state, showChords, Modifier.weight(1f).fillMaxWidth())
            RightPane.IN_ORDER -> EditSongOrderPreview(state, sections, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

private val RIGHT_PANE_WIDTH = 452.dp

/** Test handles for the right pane's two tabs. */
internal const val RIGHT_PANE_OUTPUT_TAG = "song_editor_pane_output"
internal const val RIGHT_PANE_CHORDS_TAG = "song_editor_pane_chords"
internal const val RIGHT_PANE_IN_ORDER_TAG = "song_editor_pane_in_order"

/** The open pane as the band reads it, with the key, transposition and chord palette. */
@Composable
private fun EditSongChordPreview(state: EditSongState, showChords: Boolean, modifier: Modifier) {
    SongChordPreview(
        text = state.paneValue.text,
        showChords = showChords,
        songKey = state.songKey,
        transposed = state.transposed,
        onKeyUp = { state.stepKey(1) },
        onKeyDown = { state.stepKey(-1) },
        onTransposeUp = { state.transposeBy(1) },
        onTransposeDown = { state.transposeBy(-1) },
        onTransposeReset = { state.transposeBy(-state.transposed) },
        onInsertChord = { chord ->
            state.setPaneValue(insertSnippet(state.paneValue, "[$chord]", ownLine = false))
        },
        modifier = modifier,
    )
}

/**
 * The dialog's footer: what the song adds up to, and the two buttons.
 *
 * [typicalSeconds] is how long this song usually stays on screen, measured from the times it has
 * been presented — absent until there are enough readings to mean anything, and then shown beside
 * the counts so a planner can time a service by what actually happens rather than by a guess.
 */
@Composable
private fun EditSongFooter(
    stats: SongStats,
    typicalSeconds: Int?,
    saveError: String?,
    saveEnabled: Boolean,
    onDismiss: () -> Unit,
    onUseSimpleEditor: (() -> Unit)?,
    onSave: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .height(58.dp)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (onUseSimpleEditor != null) {
            GhostButton(shape = AppShape(9.dp), onClick = onUseSimpleEditor) {
                Text(stringResource(Res.string.simple_editor_open))
            }
        }
        val counts = stringResource(Res.string.song_stats, stats.sections, stats.lines, stats.words)
        val typical = typicalSeconds?.let { stringResource(Res.string.song_typical_live, formatDuration(it)) }
        FooterMessage(listOfNotNull(counts, typical).joinToString(" · "), saveError)
        GhostButton(shape = AppShape(9.dp), onClick = onDismiss) {
            Text(stringResource(Res.string.cancel))
        }
        RaisedButton(
            shape = AppShape(9.dp),
            enabled = saveEnabled,
            onClick = onSave,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        ) {
            Text(stringResource(Res.string.save))
        }
    }
}

/**
 * The footer's line of text: what the song adds up to, or -- after a Save that did not go through --
 * why not, in the error colour, so a song is never silently left unsaved.
 */
@Composable
internal fun RowScope.FooterMessage(info: String, error: String?) {
    Text(
        text = error ?: info,
        style = MaterialTheme.typography.bodySmall,
        color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
    )
}
