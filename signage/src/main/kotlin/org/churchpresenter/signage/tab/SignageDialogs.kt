package org.churchpresenter.signage.tab

import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.button.StandardButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.jetbrains.compose.resources.stringResource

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
                intent = ButtonIntent.Critical,
            )
        },
        dismissButton = { CancelButton(onDismiss) },
    )
}

/** A dialog's Cancel: the quiet action that closes it without doing anything. */
@Composable
internal fun CancelButton(onDismiss: () -> Unit) {
    StandardButton(stringResource(Res.string.cancel), onDismiss, hierarchy = ButtonHierarchy.Tertiary)
}
