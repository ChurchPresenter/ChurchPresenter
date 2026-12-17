package org.churchpresenter.songs

import org.churchpresenter.theme.AppTheme
import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.song_folder_choose
import org.churchpresenter.strings.generated.resources.song_folder_needed
import org.churchpresenter.strings.generated.resources.song_folder_needed_title
import org.churchpresenter.theme.components.GhostButton
import org.churchpresenter.theme.components.RaisedButton
import org.jetbrains.compose.resources.stringResource

/**
 * Shown in the song editor when Save finds no songs folder set: a song is a file in that folder,
 * so one has to be chosen before anything can be saved. Choosing one saves the song into it.
 */
@Composable
fun SongsFolderPromptDialog(prompt: SongsFolderPrompt?) {
    prompt ?: return
    AlertDialog(
        onDismissRequest = prompt.onCancel,
        title = { Text(stringResource(Res.string.song_folder_needed_title)) },
        text = { Text(stringResource(Res.string.song_folder_needed)) },
        confirmButton = {
            RaisedButton(shape = AppTheme.shapes.s, onClick = prompt.onChoose) {
                Text(stringResource(Res.string.song_folder_choose))
            }
        },
        dismissButton = {
            GhostButton(shape = AppTheme.shapes.s, onClick = prompt.onCancel) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
}
