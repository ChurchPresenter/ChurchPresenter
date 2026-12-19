package org.churchpresenter.dialogs

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.server.RemoteActivityNotification
import org.churchpresenter.server.RemoteEventType
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RemoveCircle
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.remote_activity_calendar_enroll
import org.churchpresenter.strings.generated.resources.block_for_session
import org.churchpresenter.strings.generated.resources.remote_activity_added_to_schedule
import org.churchpresenter.strings.generated.resources.remote_activity_removed_from_schedule
import org.churchpresenter.strings.generated.resources.remote_activity_by
import org.churchpresenter.strings.generated.resources.remote_activity_dismiss
import org.churchpresenter.strings.generated.resources.remote_activity_dismiss_all
import org.churchpresenter.strings.generated.resources.remote_activity_projected
import org.churchpresenter.strings.generated.resources.remote_activity_presented
import org.churchpresenter.strings.generated.resources.remote_activity_uploaded
import org.churchpresenter.strings.generated.resources.remote_activity_cleared
import org.churchpresenter.strings.generated.resources.remote_activity_qa_add
import org.churchpresenter.strings.generated.resources.remote_activity_qa_edit
import org.churchpresenter.strings.generated.resources.remote_activity_qa_delete
import org.churchpresenter.strings.generated.resources.remote_activity_qa_approve
import org.churchpresenter.strings.generated.resources.remote_activity_qa_deny
import org.churchpresenter.strings.generated.resources.remote_activity_qa_done
import org.churchpresenter.strings.generated.resources.remote_activity_qa_display
import org.churchpresenter.strings.generated.resources.remote_activity_qa_clear_display
import org.churchpresenter.strings.generated.resources.remote_activity_qa_clear_all
import org.churchpresenter.strings.generated.resources.remote_activity_presentation_connect
import org.churchpresenter.strings.generated.resources.remote_activity_qa_admin_connect_detail
import org.churchpresenter.strings.generated.resources.remote_activity_qa_admin_connect
import org.churchpresenter.strings.generated.resources.remote_activity_musician_connect
import org.churchpresenter.strings.generated.resources.remote_activity_planner_connect
import org.churchpresenter.strings.generated.resources.instance_link_follower_badge
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.CancelPresentation
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Upload
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.size
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing48

internal const val TOAST_AUTO_DISMISS_MS = 10_000L

/**
 * Overlay shown at the bottom of the screen whenever a remote client does something without being
 * asked about it: an instant action from any device that is not blocked, or a request from an
 * allowed one that was approved on its own. A device the operator silenced (its Show activity
 * notifications permission switched off) never reaches it.
 *
 * Shows for [TOAST_AUTO_DISMISS_MS] ms (10 s) then fades out automatically.
 * The operator can dismiss it immediately or block the client for the session.
 *
 * Multiple notifications stack — the topmost (most-recent) entry is shown first.
 */
@Composable
fun RemoteActivityToastHost(
    notifications: List<RemoteActivityNotification>,
    onDismiss: (RemoteActivityNotification) -> Unit,
    onDismissAll: () -> Unit,
    onBlockForSession: (RemoteActivityNotification) -> Unit,
    /** Device ids currently connected as an Instance Link follower/controller — same set
     *  ServerSettingsTab's Remote Clients list uses for its badge (companionServer.connectedInstanceLinkFollowers). */
    connectedInstanceLinkFollowers: Set<String> = emptySet(),
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val current = notifications.lastOrNull()
        AnimatedVisibility(
            visible = current != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            if (current != null) {
                RemoteActivityToast(
                    notification = current,
                    remaining = notifications.size - 1,
                    isInstanceLinkFollower = current.clientId.isNotBlank() &&
                        current.clientId in connectedInstanceLinkFollowers,
                    onDismiss = { onDismiss(current) },
                    onDismissAll = onDismissAll,
                    onBlockForSession = { onBlockForSession(current) }
                )

                // Auto-dismiss after timeout
                LaunchedEffect(current) {
                    delay(TOAST_AUTO_DISMISS_MS)
                    onDismiss(current)
                }
            }
        }
    }
}

@Composable
private fun RemoteActivityToast(
    notification: RemoteActivityNotification,
    remaining: Int,
    isInstanceLinkFollower: Boolean = false,
    onDismiss: () -> Unit,
    onDismissAll: () -> Unit,
    onBlockForSession: () -> Unit,
) {
    val actionLabel = remoteActionLabel(notification.type)
    val icon = remoteEventIcon(notification.type)

    val clientDisplay = when {
        notification.clientLabel.isNotBlank() -> notification.clientLabel
        notification.clientId.isNotBlank()    -> notification.clientId.take(12)
        else                                   -> ""
    }

    val bodyTitle = notification.title.ifBlank { connectDetail(notification.type) }

    Panel(
        modifier = Modifier
            .padding(bottom = spacing48, start = spacing16, end = spacing16)
            .widthIn(max = 680.dp)
            .fillMaxWidth(),
        shape = AppTheme.shapes.panel,
        shadowElevation = 8.dp,
        color = AppTheme.colors.surfaceContainerHigh
    ) {
        // Single compact row: icon | labels | spacer | buttons
        Row(
            modifier = Modifier.padding(horizontal = spacing12, vertical = spacing08),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AppTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))

            // Action + title + client
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = actionLabel,
                        style = AppTheme.typography.captionSmall,
                        fontWeight = FontWeight.Bold,
                        color = AppTheme.colors.onSurface.copy(alpha = 0.65f)
                    )
                    if (clientDisplay.isNotBlank()) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(Res.string.remote_activity_by, clientDisplay),
                            style = AppTheme.typography.captionSmall,
                            color = AppTheme.colors.onSurface.copy(alpha = 0.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isInstanceLinkFollower) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(Res.string.instance_link_follower_badge),
                            style = AppTheme.typography.captionSmall,
                            fontWeight = FontWeight.Bold,
                            color = AppTheme.colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (remaining > 0) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "+$remaining more",
                            style = AppTheme.typography.captionSmall,
                            fontWeight = FontWeight.Bold,
                            color = AppTheme.colors.primary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = bodyTitle,
                        style = AppTheme.typography.caption,
                        fontWeight = FontWeight.SemiBold,
                        color = AppTheme.colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (notification.detail.isNotBlank()) {
                        Text(
                            text = " · ${notification.detail}",
                            style = AppTheme.typography.caption,
                            color = AppTheme.colors.onSurface.copy(alpha = 0.55f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            ToastButtons(remaining, onDismiss, onDismissAll, onBlockForSession)
        }
    }
}

/** The icon at the start of a remote-activity toast, one per kind of thing a remote did. */
internal fun remoteEventIcon(type: RemoteEventType): ImageVector = when (type) {
    RemoteEventType.ADD_TO_SCHEDULE -> Icons.AutoMirrored.Filled.PlaylistAdd
    RemoteEventType.REMOVE_FROM_SCHEDULE -> Icons.Filled.Delete
    RemoteEventType.PROJECT -> Icons.Filled.Cast
    RemoteEventType.PRESENTATION_CONNECT,
    RemoteEventType.CALENDAR_ENROLL,
    RemoteEventType.QA_ADMIN_CONNECT,
    RemoteEventType.MUSICIAN_CONNECT -> Icons.Filled.PhoneAndroid
    RemoteEventType.PLANNER_CONNECT -> Icons.Filled.Computer
    RemoteEventType.PRESENT -> Icons.Filled.PlayArrow
    RemoteEventType.UPLOAD -> Icons.Filled.Upload
    RemoteEventType.CLEAR -> Icons.Filled.CancelPresentation
    RemoteEventType.QA_ADD,
    RemoteEventType.QA_EDIT,
    RemoteEventType.QA_DELETE,
    RemoteEventType.QA_APPROVE,
    RemoteEventType.QA_DENY,
    RemoteEventType.QA_DONE,
    RemoteEventType.QA_DISPLAY,
    RemoteEventType.QA_CLEAR_DISPLAY,
    RemoteEventType.QA_CLEAR_ALL -> Icons.Filled.QuestionAnswer
}

/** What the remote did, as the toast's first line names it. */
@Composable
private fun remoteActionLabel(type: RemoteEventType): String = when (type) {
    RemoteEventType.ADD_TO_SCHEDULE -> stringResource(Res.string.remote_activity_added_to_schedule)
    RemoteEventType.REMOVE_FROM_SCHEDULE -> stringResource(Res.string.remote_activity_removed_from_schedule)
    RemoteEventType.PROJECT         -> stringResource(Res.string.remote_activity_projected)
    RemoteEventType.PRESENT         -> stringResource(Res.string.remote_activity_presented)
    RemoteEventType.UPLOAD          -> stringResource(Res.string.remote_activity_uploaded)
    RemoteEventType.CLEAR           -> stringResource(Res.string.remote_activity_cleared)
    RemoteEventType.QA_ADD          -> stringResource(Res.string.remote_activity_qa_add)
    RemoteEventType.QA_EDIT         -> stringResource(Res.string.remote_activity_qa_edit)
    RemoteEventType.QA_DELETE       -> stringResource(Res.string.remote_activity_qa_delete)
    RemoteEventType.QA_APPROVE      -> stringResource(Res.string.remote_activity_qa_approve)
    RemoteEventType.QA_DENY         -> stringResource(Res.string.remote_activity_qa_deny)
    RemoteEventType.QA_DONE         -> stringResource(Res.string.remote_activity_qa_done)
    RemoteEventType.QA_DISPLAY      -> stringResource(Res.string.remote_activity_qa_display)
    RemoteEventType.QA_CLEAR_DISPLAY -> stringResource(Res.string.remote_activity_qa_clear_display)
    RemoteEventType.QA_CLEAR_ALL    -> stringResource(Res.string.remote_activity_qa_clear_all)
    RemoteEventType.PRESENTATION_CONNECT -> stringResource(Res.string.remote_activity_presentation_connect)
    RemoteEventType.CALENDAR_ENROLL -> stringResource(Res.string.remote_activity_calendar_enroll)
    RemoteEventType.QA_ADMIN_CONNECT -> stringResource(Res.string.remote_activity_qa_admin_connect)
    RemoteEventType.MUSICIAN_CONNECT -> stringResource(Res.string.remote_activity_musician_connect)
    RemoteEventType.PLANNER_CONNECT -> stringResource(Res.string.remote_activity_planner_connect)
}

/** Block the client for the session, dismiss this toast, and dismiss all of them when more wait. */
@Composable
private fun ToastButtons(
    remaining: Int,
    onDismiss: () -> Unit,
    onDismissAll: () -> Unit,
    onBlockForSession: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing04),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StandardButton(
            icon = rememberVectorPainter(Icons.Filled.RemoveCircle),
            contentDescription = stringResource(Res.string.block_for_session),
            onClick = onBlockForSession,
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Critical,
        )
        StandardButton(
            text = stringResource(Res.string.remote_activity_dismiss),
            onClick = onDismiss,
            hierarchy = ButtonHierarchy.Tertiary,
        )
        if (remaining > 0) {
            StandardButton(
                text = stringResource(Res.string.remote_activity_dismiss_all),
                onClick = onDismissAll,
                hierarchy = ButtonHierarchy.Tertiary,
            )
        }
    }
}

/** What a connect toast says when the event carried no title of its own; nothing for other kinds. */
@Composable
private fun connectDetail(type: RemoteEventType): String = when (type) {
    RemoteEventType.PRESENTATION_CONNECT,
    RemoteEventType.QA_ADMIN_CONNECT,
    RemoteEventType.MUSICIAN_CONNECT -> stringResource(Res.string.remote_activity_qa_admin_connect_detail)
    else -> ""
}
