package org.churchpresenter.serverui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.server.CalendarEnrollment
import org.churchpresenter.server.CalendarInvite
import org.churchpresenter.server.CalendarSyncStatus
import org.churchpresenter.sharedui.utils.AppWindowRoot
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.utils.OwnedDialogWindow
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.calendar_enroll_invite_failed
import org.churchpresenter.strings.generated.resources.calendar_enroll_qr_body
import org.churchpresenter.strings.generated.resources.calendar_enroll_qr_title
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.stringResource

/** The QR a phone scans to enroll -- or, when the relay could not be asked, what went wrong. */
@Composable
fun CalendarEnrollQrDialog(invite: CalendarInvite, onDismiss: () -> Unit) {
    val isDark = AppTheme.colors.background.luminance() < DARK_LUMINANCE
    val mainWindowState = LocalMainWindowState.current
    OwnedDialogWindow(
        onCloseRequest = onDismiss,
        state = rememberCenteredDialogState(mainWindowState, DIALOG_WIDTH, DIALOG_HEIGHT),
        title = stringResource(Res.string.calendar_enroll_qr_title),
        resizable = false,
    ) {
        AppWindowRoot(theme = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
            when (invite) {
                is CalendarInvite.Ready -> CalendarEnrollQrContent(invite.enrollment, onDismiss)
                is CalendarInvite.Failed -> CalendarInviteFailedContent(invite.status, onDismiss)
            }
        }
    }
}

@Composable
fun CalendarEnrollQrContent(enrollment: CalendarEnrollment, onDismiss: () -> Unit) {
    val bitmap = remember(enrollment) { connectionQrBitmap(enrollment.qrContent, QR_PX) }
    // The QR carries the phone's token and the calendar key, and this machine is often on a projector
    // or a stream. It goes away by itself; the phone can ask again.
    LaunchedEffect(enrollment) {
        delay(QR_LIFETIME_MS)
        onDismiss()
    }
    Panel(modifier = Modifier.fillMaxSize(), color = AppTheme.colors.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(spacing16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing12),
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.size(QR_DP).weight(1f, fill = false),
                    contentScale = ContentScale.Fit,
                )
            }
            Text(
                text = stringResource(Res.string.calendar_enroll_qr_body),
                style = AppTheme.typography.body,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Medium,
            )
            StandardButton(
                text = stringResource(Res.string.close),
                onClick = onDismiss,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
    }
}

/** No QR: the relay could not be asked for a device. Says why, in the sync card's own words. */
@Composable
internal fun CalendarInviteFailedContent(status: CalendarSyncStatus, onDismiss: () -> Unit) {
    Panel(modifier = Modifier.fillMaxSize(), color = AppTheme.colors.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(spacing16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing12),
        ) {
            Text(
                text = stringResource(Res.string.calendar_enroll_invite_failed),
                style = AppTheme.typography.body,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = calendarSyncStatusText(status),
                style = AppTheme.typography.caption,
                textAlign = TextAlign.Center,
                color = AppTheme.colors.error,
            )
            StandardButton(
                text = stringResource(Res.string.close),
                onClick = onDismiss,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
    }
}

/**
 * `Code 482 913 — allow only if…` — the phone's code as the approval prompt shows it, split for
 * reading aloud. [format] is `remote_api_calendar_enroll_code`, resolved by the caller where a
 * composable can, because the prompt is built inside a flow collector.
 */
fun enrollCodeText(code: String, format: String): String = format.format(code.chunked(CODE_GROUP).joinToString(" "))

private const val DARK_LUMINANCE = 0.5f
private const val CODE_GROUP = 3
private const val QR_PX = 512
private const val QR_LIFETIME_MS = 120_000L
private val QR_DP = 300.dp
private val DIALOG_WIDTH = 400.dp
private val DIALOG_HEIGHT = 540.dp
