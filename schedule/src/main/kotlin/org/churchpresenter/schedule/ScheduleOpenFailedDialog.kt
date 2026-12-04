package org.churchpresenter.schedule

import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.ok
import org.churchpresenter.strings.generated.resources.schedule_open_failed_title
import org.churchpresenter.strings.generated.resources.schedule_open_not_a_schedule
import org.churchpresenter.strings.generated.resources.schedule_open_unreadable
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton

/**
 * Tells the operator the file they opened was not used, and why: it could not be read, or it is
 * not a schedule at all -- a web page saved under a schedule's name being the case seen in the
 * field. Nothing in the Schedule changed, which is the other thing worth saying.
 */
@Composable
internal fun ScheduleOpenFailedDialog(failure: ScheduleOpenFailure, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.schedule_open_failed_title)) },
        text = {
            val reason = if (failure.unreadable) {
                Res.string.schedule_open_unreadable
            } else {
                Res.string.schedule_open_not_a_schedule
            }
            Text(stringResource(reason, failure.fileName))
        },
        confirmButton = {
            StandardButton(text = stringResource(Res.string.ok), onClick = onDismiss)
        },
    )
}
