/*
 * The pieces of the Contact Us dialog that are not the form itself: what the send attempt says,
 * and the row of buttons under it. Their own file because the dialog is at its function cap.
 */
package org.churchpresenter.dialogs

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_copy
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.contact_open_browser
import org.churchpresenter.strings.generated.resources.contact_send
import org.churchpresenter.strings.generated.resources.contact_sending
import org.churchpresenter.strings.generated.resources.tooltip_copy_link
import org.churchpresenter.telemetry.ContactReporter
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

/**
 * What the send attempt has to say, if anything.
 *
 * Outside the scrolling field area above so it is always visible: an error sentence can wrap to
 * two lines and must never clip.
 */
@Composable
internal fun ContactUsStatus(status: SendStatus, sentText: String) {
    when (status) {
        is SendStatus.Sending -> StatusLine(
            stringResource(Res.string.contact_sending),
            AppTheme.colors.onSurfaceVariant,
        )
        is SendStatus.Sent -> StatusLine(sentText, AppTheme.colors.primary)
        is SendStatus.Error -> StatusLine(status.message, AppTheme.colors.error)
        SendStatus.Idle -> {}
    }
}

/** The row along the bottom: the browser fall-back on the left, Cancel and Send on the right. */
@Composable
internal fun ContactUsActions(
    canSend: Boolean,
    onOpenInBrowser: () -> Unit,
    onCopyLink: (String) -> Unit,
    onDismiss: () -> Unit,
    onSend: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Always available: fall back to the full web contact form in a browser.
        StandardButton(
            text = stringResource(Res.string.contact_open_browser),
            onClick = onOpenInBrowser,
            hierarchy = ButtonHierarchy.Tertiary,
            intent = ButtonIntent.Neutral,
        )
        // And a way out when that browser opens where the operator cannot reach it: the operating
        // system picks the display, which on a two-screen setup is regularly the live output.
        val copy = stringResource(Res.string.tooltip_copy_link)
        Tooltip(copy) {
            IconButton(
                icon = painterResource(IconRes.drawable.ic_copy),
                contentDescription = copy,
                onClick = { onCopyLink(ContactReporter.WEB_CONTACT_URL) },
                intent = ButtonIntent.Neutral,
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        StandardButton(
            text = stringResource(Res.string.cancel),
            onClick = onDismiss,
            hierarchy = ButtonHierarchy.Tertiary,
            intent = ButtonIntent.Neutral,
        )

        Spacer(modifier = Modifier.width(8.dp))

        StandardButton(
            text = stringResource(Res.string.contact_send),
            onClick = onSend,
            enabled = canSend,
        )
    }
}

@Composable
private fun StatusLine(text: String, color: Color) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(top = spacing12),
        style = AppTheme.typography.caption,
        color = color,
    )
}
