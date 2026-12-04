package org.churchpresenter.signage.tab

import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy

/** Asks before something that cannot be taken back: [confirm] does it, Cancel does not. */
@Composable
internal fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            StandardButton(
                text = confirm,
                onClick = {
                    onConfirm()
                    onDismiss()
                },
            )
        },
        dismissButton = { CancelButton(onDismiss) },
    )
}

/** The quiet Cancel a dialog's dismiss slot holds. */
@Composable
internal fun CancelButton(onClick: () -> Unit) {
    StandardButton(
        text = stringResource(Res.string.cancel),
        onClick = onClick,
        hierarchy = ButtonHierarchy.Tertiary,
    )
}
