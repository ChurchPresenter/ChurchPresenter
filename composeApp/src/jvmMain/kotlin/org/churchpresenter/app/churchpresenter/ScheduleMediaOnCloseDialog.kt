package org.churchpresenter.app.churchpresenter

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.schedule_media_close_copy
import org.churchpresenter.strings.generated.resources.schedule_media_close_message
import org.churchpresenter.strings.generated.resources.schedule_media_close_skip
import org.churchpresenter.strings.generated.resources.schedule_media_close_title
import org.churchpresenter.strings.generated.resources.schedule_media_copying
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.components.GhostButton
import org.churchpresenter.theme.components.RaisedButton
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
            RaisedButton(
                shape = AppShape(6.dp),
                enabled = !copying,
                onClick = { copying = true; onCopyAndClose() },
            ) {
                if (copying) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(Res.string.schedule_media_copying))
                    }
                } else {
                    Text(stringResource(Res.string.schedule_media_close_copy))
                }
            }
        },
        dismissButton = {
            Row {
                GhostButton(shape = AppShape(6.dp), enabled = !copying, onClick = onCancel) {
                    Text(stringResource(Res.string.cancel))
                }
                Spacer(Modifier.width(8.dp))
                GhostButton(shape = AppShape(6.dp), enabled = !copying, onClick = onCloseWithoutCopying) {
                    Text(stringResource(Res.string.schedule_media_close_skip))
                }
            }
        },
    )
}
