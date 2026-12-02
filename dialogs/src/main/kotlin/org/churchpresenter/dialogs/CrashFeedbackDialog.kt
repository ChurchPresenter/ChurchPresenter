package org.churchpresenter.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import org.churchpresenter.theme.components.SunkenOutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.crash_feedback_comment_label
import org.churchpresenter.strings.generated.resources.crash_feedback_dismiss
import org.churchpresenter.strings.generated.resources.crash_feedback_email_label
import org.churchpresenter.strings.generated.resources.crash_feedback_message
import org.churchpresenter.strings.generated.resources.crash_feedback_send
import org.churchpresenter.strings.generated.resources.crash_feedback_title
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy

/**
 * Shown on the launch following an unexpected shutdown, inviting the user to describe
 * what they were doing. The text is sent to Sentry as user feedback via [onSend].
 */
@Composable
fun CrashFeedbackDialog(
    onDismiss: () -> Unit,
    onSend: (comment: String, email: String) -> Unit
) {
    var comment by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.crash_feedback_title)) },
        text = {
            Column {
                Text(stringResource(Res.string.crash_feedback_message))
                Spacer(Modifier.height(12.dp))
                SunkenOutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text(stringResource(Res.string.crash_feedback_comment_label)) }
                )
                Spacer(Modifier.height(8.dp))
                SunkenOutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(Res.string.crash_feedback_email_label)) }
                )
            }
        },
        confirmButton = {
            StandardButton(
                text = stringResource(Res.string.crash_feedback_send),
                onClick = { onSend(comment.trim(), email.trim()) },
                enabled = comment.isNotBlank(),
                hierarchy = ButtonHierarchy.Tertiary,
            )
        },
        dismissButton = {
            StandardButton(
                text = stringResource(Res.string.crash_feedback_dismiss),
                onClick = onDismiss,
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
    )
}
