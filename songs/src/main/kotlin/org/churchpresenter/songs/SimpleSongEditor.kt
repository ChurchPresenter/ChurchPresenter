package org.churchpresenter.songs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.resolvedFor
import org.churchpresenter.sharedui.utils.AppWindowRoot
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.author
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.ccli_number
import org.churchpresenter.strings.generated.resources.duplicate_song_error
import org.churchpresenter.strings.generated.resources.edit_song
import org.churchpresenter.strings.generated.resources.new_song
import org.churchpresenter.strings.generated.resources.simple_editor_full_editor
import org.churchpresenter.strings.generated.resources.simple_editor_slide_count
import org.churchpresenter.strings.generated.resources.song_editor_ok
import org.churchpresenter.strings.generated.resources.song_number
import org.churchpresenter.strings.generated.resources.song_title
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.stringResource

/**
 * The simplified song editor's window: title, number, song book, author and CCLI number, one plain
 * lyrics box, and the slides it makes. The window stays a single call so the content below can be
 * driven by a test, as [EditSongDialog]'s is.
 *
 * [onUseFullEditor] hands the song as typed so far to the full editor, so switching keeps the edit.
 */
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
    /** Opens the window; the real one unless a test draws the content in place. */
    host: EditorWindowHost = ::modelessEditorWindow,
) {
    if (!isVisible || song == null) return
    host(
        if (isNewSong) stringResource(Res.string.new_song) else stringResource(Res.string.edit_song),
        onDismiss,
    ) {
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
        Panel(modifier = Modifier.fillMaxSize(), color = AppTheme.colors.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                SimpleSongFields(state, songbooks, isVisible, isDuplicate)
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
                SongFormatBar(state.look, rememberStageTheme(appSettings), onLookChange = { state.look = it })
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
                SongEditorBody(state, slides, isNewSong, appSettings, Modifier.weight(1f).fillMaxWidth())
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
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
            .background(AppTheme.colors.surfaceContainerLow)
            .padding(horizontal = spacing16, vertical = spacing12),
        verticalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            FieldCard(
                stringResource(Res.string.song_title),
                state.title,
                state::editTitle,
                weight = TITLE_WEIGHT,
                emphasis = true,
            )
            FieldCard(
                stringResource(Res.string.song_number),
                state.number,
                { v -> if (v.all { it.isDigit() }) state.number = v },
                weight = 0.7f,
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
        Row(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            FieldCard(stringResource(Res.string.author), state.author, { state.author = it }, weight = 2f)
            FieldCard(stringResource(Res.string.ccli_number), state.ccli, { state.ccli = it }, weight = 1f)
        }
        if (isDuplicate) {
            Text(
                text = stringResource(Res.string.duplicate_song_error),
                color = AppTheme.colors.error,
                style = AppTheme.typography.caption,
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
            .background(AppTheme.colors.surfaceContainerLow)
            .height(58.dp)
            .padding(horizontal = spacing16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        StandardButton(
            text = stringResource(Res.string.simple_editor_full_editor),
            onClick = onUseFullEditor,
            hierarchy = ButtonHierarchy.Tertiary,
        )
        FooterMessage(stringResource(Res.string.simple_editor_slide_count, slideCount), saveError)
        StandardButton(
            text = stringResource(Res.string.cancel),
            onClick = onDismiss,
            hierarchy = ButtonHierarchy.Tertiary,
        )
        StandardButton(
            text = stringResource(Res.string.song_editor_ok),
            onClick = onSave,
            enabled = saveEnabled,
        )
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
