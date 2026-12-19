package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.sharedui.composables.SettingsScrollbar
import org.churchpresenter.sharedui.composables.SettingsScrollbarGutter
import org.churchpresenter.sharedui.composables.SettingsSection
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.song_title_credits
import org.churchpresenter.strings.generated.resources.songs_settings_editor
import org.churchpresenter.strings.generated.resources.songs_settings_holy_names
import org.churchpresenter.strings.generated.resources.songs_settings_simple_editor
import org.churchpresenter.strings.generated.resources.songs_settings_simple_editor_sub
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.stringResource

/**
 * The Songs page of the Options dialog: which editor a song opens in, whether holy names are
 * capitalised, and the credits line under a song's title. How a song is styled on the output stays
 * with the profiles; these decide what is shown and edited, not how it looks.
 *
 * @param settings the settings being edited.
 * @param onSettingsChange applies a change to them.
 */
@Composable
fun SongsSettingsTab(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    val updateSong: ((SongSettings) -> SongSettings) -> Unit = { transform ->
        onSettingsChange { s -> s.copy(songSettings = transform(s.songSettings)) }
    }
    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize().background(AppTheme.colors.surfaceVariant).padding(spacing12)) {
        Box(modifier = Modifier.widthIn(max = 420.dp).fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(end = SettingsScrollbarGutter),
                verticalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                SettingsSection(title = stringResource(Res.string.songs_settings_editor)) {
                    SettingsSwitchRow(
                        Res.string.songs_settings_simple_editor,
                        settings.simpleSongEditor,
                        { on -> onSettingsChange { it.copy(simpleSongEditor = on) } },
                        sub = stringResource(Res.string.songs_settings_simple_editor_sub),
                    )
                }
                SettingsSection(title = stringResource(Res.string.songs_settings_holy_names)) {
                    HolyNamesRows(settings.songSettings, updateSong)
                }
                SettingsSection(title = stringResource(Res.string.song_title_credits)) {
                    TitleCreditsControls(settings, onSettingsChange)
                }
            }
            SettingsScrollbar(scrollState)
        }
    }
}
