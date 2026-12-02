package org.churchpresenter.songs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.resolvedFor
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogModalityType
import androidx.compose.ui.window.DialogWindow
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.sharedui.utils.AppWindowRoot
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.author
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.ccli_number
import org.churchpresenter.strings.generated.resources.duplicate_song_error
import org.churchpresenter.strings.generated.resources.edit_song
import org.churchpresenter.strings.generated.resources.new_song
import org.churchpresenter.strings.generated.resources.song_editor_ok
import org.churchpresenter.strings.generated.resources.simple_editor_full_editor
import org.churchpresenter.strings.generated.resources.simple_editor_slide_count
import org.churchpresenter.strings.generated.resources.song_number
import org.churchpresenter.strings.generated.resources.song_title
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.theme.components.GhostButton
import org.churchpresenter.theme.components.RaisedButton
import org.jetbrains.compose.resources.stringResource

/**
 * The simplified song editor's window: title, number, song book, author and CCLI number, one plain
 * lyrics box, and the slides it makes. The window stays a single call so the content below can be
 * driven by a test, as [EditSongDialog]'s is.
 *
 * [onUseFullEditor] hands the song as typed so far to the full editor, so switching keeps the edit.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SimpleSongEditorDialog(
    isVisible: Boolean,
    song: SongItem?,
    songbooks: List<String>,
    existingSongs: List<SongItem>,
    isNewSong: Boolean,
    theme: ThemeMode,
    onDismiss: () -> Unit,
    onSave: (SongItem) -> Unit,
    onUseFullEditor: (SongItem) -> Unit,
    /** Why the last Save did not go through, shown beside the buttons; null when it did. */
    saveError: String? = null,
    /** Set while Save waits for a songs folder: the warning asking for one. */
    folderPrompt: SongsFolderPrompt? = null,
    /** What the outputs draw by, for the stage and the formatting bar's starting values. */
    appSettings: AppSettings? = null,
    windowContent: @Composable (content: @Composable () -> Unit) -> Unit = { it() },
) {
    if (!isVisible || song == null) return
    DialogWindow(
        onCloseRequest = onDismiss,
        state = rememberCenteredDialogState(LocalMainWindowState.current, 1280.dp, 820.dp),
        title = if (isNewSong) stringResource(Res.string.new_song) else stringResource(Res.string.edit_song),
        resizable = true,
        // Above the main window but not blocking it, as the full editor is.
        modalityType = DialogModalityType.Modeless,
    ) {
        TakesKeyboard(window)
        windowContent {
            SimpleSongEditorContent(
                song, songbooks, existingSongs, isNewSong, theme, isVisible, onDismiss, onSave, onUseFullEditor,
                saveError = saveError,
                appSettings = appSettings,
            )
        }
        SongsFolderPromptDialog(folderPrompt)
    }
}

@Suppress("LongParameterList")
@Composable
fun SimpleSongEditorContent(
    song: SongItem,
    songbooks: List<String>,
    existingSongs: List<SongItem>,
    isNewSong: Boolean,
    theme: ThemeMode,
    isVisible: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (SongItem) -> Unit,
    onUseFullEditor: (SongItem) -> Unit,
    saveError: String? = null,
    appSettings: AppSettings? = null,
) {
    val state = remember(isVisible, song) { SimpleSongState(song) }
    val duplicates = remember(existingSongs) { SongDuplicateIndex(existingSongs) }
    val isDuplicate = remember(duplicates, state.number, state.title, state.songbook) {
        state.isDuplicateIn(duplicates)
    }
    val slides = remember(state.lyrics, state.title, state.number) {
        lyricSlidesOf(lyricsFromSimpleText(state.lyrics), state.title, state.number)
    }
    AppWindowRoot(theme = theme) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                SimpleSongFields(state, songbooks, isVisible, isDuplicate)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SongFormatBar(state.look, rememberStageTheme(appSettings), onLookChange = { state.look = it })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SongEditorBody(state, slides, isNewSong, appSettings, Modifier.weight(1f).fillMaxWidth())
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SimpleSongFooter(
                    slideCount = slides.size,
                    saveError = saveError,
                    saveEnabled = !isDuplicate && (!isNewSong || state.title.isNotBlank()),
                    onUseFullEditor = { onUseFullEditor(state.toSongItem()) },
                    onDismiss = onDismiss,
                    onSave = { onSave(state.toSongItem()) },
                )
            }
        }
    }
}

@Composable
private fun SimpleSongFields(
    state: SimpleSongState,
    songbooks: List<String>,
    isVisible: Boolean,
    isDuplicate: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FieldCard(
                stringResource(Res.string.song_title),
                state.title,
                state::editTitle,
                weight = TITLE_WEIGHT,
                emphasis = true,
            )
            FieldCard(
                stringResource(Res.string.song_number), state.number,
                { v -> if (v.all { it.isDigit() }) state.number = v }, weight = 0.7f,
            )
            SongbookCard(
                songbook = state.songbook,
                songbooks = songbooks,
                isVisible = isVisible,
                originalSongbook = state.originalSongbook,
                onSongbookChange = { state.songbook = it },
                weight = 1f,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FieldCard(stringResource(Res.string.author), state.author, { state.author = it }, weight = 2f)
            FieldCard(stringResource(Res.string.ccli_number), state.ccli, { state.ccli = it }, weight = 1f)
        }
        if (isDuplicate) {
            Text(
                text = stringResource(Res.string.duplicate_song_error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun SimpleSongFooter(
    slideCount: Int,
    saveError: String?,
    saveEnabled: Boolean,
    onUseFullEditor: () -> Unit,
    onDismiss: () -> Unit,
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
        GhostButton(shape = AppShape(9.dp), onClick = onUseFullEditor) {
            Text(stringResource(Res.string.simple_editor_full_editor))
        }
        FooterMessage(stringResource(Res.string.simple_editor_slide_count, slideCount), saveError)
        GhostButton(shape = AppShape(9.dp), onClick = onDismiss) {
            Text(stringResource(Res.string.cancel))
        }
        RaisedButton(
            shape = AppShape(9.dp),
            enabled = saveEnabled,
            onClick = onSave,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        ) {
            Text(stringResource(Res.string.song_editor_ok))
        }
    }
}

private const val TITLE_WEIGHT = 2.4f

/** The lyrics' look as the stage's profile has it, before this song changes anything. */
@Composable
private fun rememberStageTheme(appSettings: AppSettings?): SongSettings = remember(appSettings) {
    val profile = appSettings?.let { previewProfilesOf(it).first }
    when {
        appSettings == null -> SongSettings()
        profile == null -> appSettings.songSettings
        else -> appSettings.resolvedFor(profile).songSettings
    }
}
