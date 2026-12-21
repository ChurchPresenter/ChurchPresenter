package org.churchpresenter.serverui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.server.InstanceLinkStatus
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.instance_link_status_connected
import org.churchpresenter.strings.generated.resources.instance_link_status_connecting
import org.churchpresenter.strings.generated.resources.instance_link_status_disconnected
import org.churchpresenter.strings.generated.resources.instance_link_status_error
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.jetbrains.compose.resources.stringResource

/**
 * Colored dot + label showing an [InstanceLinkStatus]. Used both inside [org.churchpresenter.app.churchpresenter.dialogs.InstanceLinkDialog]
 * and as a persistent badge in the main window while a follower connection is active.
 *
 * @param connectedLabel overrides the generic "Connected" text when [status] is CONNECTED — e.g.
 *   "Following 192.168.2.254" — so the same status-dot pattern can carry richer context where there's
 *   room for it. Other statuses always use their generic label regardless of this parameter.
 * @param errorLabel same idea for ERROR — e.g. "Link lost — reconnecting in 8 s".
 */
@Composable
fun ConnectionStatusRow(
    status: InstanceLinkStatus,
    connectedLabel: String? = null,
    errorLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val (color, defaultLabelRes) = when (status) {
        InstanceLinkStatus.CONNECTED -> AppTheme.colors.success to Res.string.instance_link_status_connected
        InstanceLinkStatus.CONNECTING -> AppTheme.colors.warning to Res.string.instance_link_status_connecting
        InstanceLinkStatus.ERROR -> AppTheme.colors.error to Res.string.instance_link_status_error
        InstanceLinkStatus.DISCONNECTED ->
            AppTheme.colors.onSurfaceVariant to Res.string.instance_link_status_disconnected
    }
    val label = when {
        status == InstanceLinkStatus.CONNECTED && connectedLabel != null -> connectedLabel
        status == InstanceLinkStatus.ERROR && errorLabel != null -> errorLabel
        else -> stringResource(defaultLabelRes)
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        Spacer(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = AppTheme.typography.body,
            color = AppTheme.colors.onSurface,
        )
    }
}
