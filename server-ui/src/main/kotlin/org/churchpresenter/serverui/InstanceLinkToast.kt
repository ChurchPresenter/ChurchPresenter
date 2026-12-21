package org.churchpresenter.serverui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.server.InstanceLinkCommandFailure
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.instance_link_command_failed
import org.churchpresenter.strings.generated.resources.instance_link_command_no_ack
import org.churchpresenter.strings.generated.resources.remote_activity_dismiss
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing96
import org.jetbrains.compose.resources.stringResource

private const val INSTANCE_LINK_TOAST_AUTO_DISMISS_MS = 6_000L

/**
 * Bottom-of-screen toast for InstanceLink command failures — the visible counterpart to what
 * used to be a silent drop. Modeled on [RemoteActivityToastHost]; shows the most recent
 * failure and auto-dismisses.
 */
@Composable
fun InstanceLinkToastHost(
    failures: List<InstanceLinkCommandFailure>,
    onDismiss: (InstanceLinkCommandFailure) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val current = failures.lastOrNull()
        AnimatedVisibility(
            visible = current != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            if (current != null) {
                Panel(
                    modifier = Modifier
                        .padding(bottom = spacing96, start = spacing16, end = spacing16)
                        .widthIn(max = 560.dp),
                    shape = AppTheme.shapes.panel,
                    shadowElevation = 8.dp,
                    color = AppTheme.colors.surfaceContainerHigh,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = spacing12, vertical = spacing08),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (current.soft) {
                                AppTheme.colors.tertiary
                            } else {
                                AppTheme.colors.error
                            },
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (current.soft) {
                                stringResource(Res.string.instance_link_command_no_ack)
                            } else {
                                stringResource(
                                    Res.string.instance_link_command_failed,
                                    current.commandType,
                                    current.reason ?: "unknown",
                                )
                            },
                            style = AppTheme.typography.caption,
                            color = AppTheme.colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(8.dp))
                        StandardButton(
                            text = stringResource(Res.string.remote_activity_dismiss),
                            onClick = { onDismiss(current) },
                            hierarchy = ButtonHierarchy.Tertiary,
                        )
                    }
                }
                LaunchedEffect(current) {
                    delay(INSTANCE_LINK_TOAST_AUTO_DISMISS_MS)
                    onDismiss(current)
                }
            }
        }
    }
}
