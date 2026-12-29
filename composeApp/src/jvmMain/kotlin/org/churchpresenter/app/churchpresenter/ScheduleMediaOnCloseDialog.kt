package org.churchpresenter.app.churchpresenter

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.schedule_media_close_copy
import org.churchpresenter.strings.generated.resources.schedule_media_close_message
import org.churchpresenter.strings.generated.resources.schedule_media_close_skip
import org.churchpresenter.strings.generated.resources.schedule_media_close_title
import org.churchpresenter.strings.generated.resources.schedule_media_copying
import org.jetbrains.compose.resources.stringResource

/**
 * Asked as the app closes, when the schedule plays [count] files or folders from outside the Media
 * and Pictures folders: copy them in, so the schedule still works once a USB stick or a download is
 * gone, or close as it is. Cancel stays open.
 */
@Composable
internal fun ScheduleMediaOnCloseDialog(
    count: Int,
    onCopyAndClose: () -> Unit,
    onCloseWithoutCopying: () -> Unit,
    onCancel: () -> Unit,
) {
    var copying by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!copying) onCancel() },
        title = { Text(stringResource(Res.string.schedule_media_close_title)) },
        text = { Text(stringResource(Res.string.schedule_media_close_message, count)) },
        confirmButton = {
            StandardButton(
                text = stringResource(
                    if (copying) Res.string.schedule_media_copying else Res.string.schedule_media_close_copy,
                ),
                onClick = {
                    copying = true
                    onCopyAndClose()
                },
                enabled = !copying,
                loading = copying,
            )
        },
        dismissButton = {
            Row {
                StandardButton(
                    text = stringResource(Res.string.cancel),
                    onClick = onCancel,
                    hierarchy = ButtonHierarchy.Tertiary,
                    intent = ButtonIntent.Neutral,
                    enabled = !copying,
                )
                Spacer(Modifier.width(8.dp))
                StandardButton(
                    text = stringResource(Res.string.schedule_media_close_skip),
                    onClick = onCloseWithoutCopying,
                    hierarchy = ButtonHierarchy.Tertiary,
                    intent = ButtonIntent.Neutral,
                    enabled = !copying,
                )
            }
        },
    )
}
