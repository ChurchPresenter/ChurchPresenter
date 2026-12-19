package org.churchpresenter.serverui

import org.churchpresenter.hosanna.composables.model.IconTone
import org.churchpresenter.hosanna.composables.model.FlatIconButtonSize
import org.churchpresenter.hosanna.composables.field.TextField
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhoneIphone
import androidx.compose.material.icons.outlined.Tune
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.sharedui.utils.OwnedDialogWindow
import org.churchpresenter.server.CompanionServer
import org.churchpresenter.server.DevicePermission
import org.churchpresenter.server.DevicePermissions
import org.churchpresenter.sharedui.composables.TooltipIconButton
import org.churchpresenter.sharedui.utils.AppWindowRoot
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.allowed_clients_description
import org.churchpresenter.strings.generated.resources.blocked_clients_description
import org.churchpresenter.strings.generated.resources.client_label_cancel
import org.churchpresenter.strings.generated.resources.client_label_edit_tooltip
import org.churchpresenter.strings.generated.resources.client_label_placeholder
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.connection_qr_title
import org.churchpresenter.strings.generated.resources.instance_link_follower_badge
import org.churchpresenter.strings.generated.resources.instance_link_followers_connected_count
import org.churchpresenter.strings.generated.resources.no_allowed_clients
import org.churchpresenter.strings.generated.resources.no_blocked_clients
import org.churchpresenter.strings.generated.resources.remote_client_permissions
import org.churchpresenter.strings.generated.resources.remote_clients_description
import org.churchpresenter.strings.generated.resources.remote_clients_tab_allowed
import org.churchpresenter.strings.generated.resources.remote_clients_tab_blocked
import org.churchpresenter.strings.generated.resources.remote_clients_title
import org.churchpresenter.strings.generated.resources.remote_clients_unnamed
import org.churchpresenter.strings.generated.resources.remove
import org.churchpresenter.strings.generated.resources.save
import org.churchpresenter.theme.ThemeMode
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

@Composable
internal fun RemoteClientsCard(companionServer: CompanionServer, remoteClientManager: RemoteClientManager) {
    val followers by companionServer.connectedInstanceLinkFollowers.collectAsState()
    var showBlocked by remember { mutableStateOf(false) }
    val allowed = remoteClientManager.allowedClients.toList().sorted()
    val blocked = remoteClientManager.blockedClients.toList().sorted()
    ServerSettingsCard(
        icon = Icons.Outlined.PhoneIphone,
        tint = AppTheme.colors.success,
        title = stringResource(Res.string.remote_clients_title),
        description = stringResource(Res.string.remote_clients_description),
    ) {
        if (followers.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.instance_link_followers_connected_count, followers.size),
                style = AppTheme.typography.caption,
                fontWeight = FontWeight.SemiBold,
                color = AppTheme.colors.primary,
                modifier = Modifier.padding(start = spacing16, end = spacing16, top = spacing10),
            )
        }
        Row(modifier = Modifier.padding(horizontal = spacing12).padding(top = spacing04)) {
            CardTab(
                icon = Icons.Outlined.Check,
                iconTint = AppTheme.colors.success,
                label = stringResource(Res.string.remote_clients_tab_allowed),
                count = allowed.size,
                selected = !showBlocked,
                onSelect = { showBlocked = false },
            )
            CardTab(
                icon = Icons.Outlined.Block,
                iconTint = AppTheme.colors.error,
                label = stringResource(Res.string.remote_clients_tab_blocked),
                count = blocked.size,
                selected = showBlocked,
                onSelect = { showBlocked = true },
            )
        }
        HorizontalDivider(color = AppTheme.colors.outlineVariant)
        CardBlock {
            if (showBlocked) {
                ClientList(
                    description = stringResource(Res.string.blocked_clients_description),
                    emptyText = stringResource(Res.string.no_blocked_clients),
                    clients = blocked,
                    blocked = true,
                    remoteClientManager = remoteClientManager,
                    followers = followers,
                    onRemove = remoteClientManager::removeBlocked,
                )
            } else {
                ClientList(
                    description = stringResource(Res.string.allowed_clients_description),
                    emptyText = stringResource(Res.string.no_allowed_clients),
                    clients = allowed,
                    blocked = false,
                    remoteClientManager = remoteClientManager,
                    followers = followers,
                    onRemove = remoteClientManager::removeAllowed,
                )
            }
        }
    }
}

@Composable
private fun ClientList(
    description: String,
    emptyText: String,
    clients: List<String>,
    blocked: Boolean,
    remoteClientManager: RemoteClientManager,
    followers: Set<String>,
    onRemove: (String) -> Unit,
) {
    DimText(description, small = true)
    if (clients.isEmpty()) {
        EmptyNote(emptyText)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(spacing06)) {
            clients.forEach { clientId ->
                key(clientId) {
                    ClientRow(
                        clientId = clientId,
                        label = remoteClientManager.getLabel(clientId),
                        onSetLabel = { remoteClientManager.setLabel(clientId, it) },
                        blocked = blocked,
                        onRemove = { onRemove(clientId) },
                        isInstanceLinkFollower = clientId in followers,
                        // A blocked device may do nothing, so only an allowed one has permissions.
                        permissions = if (blocked) null else remoteClientManager.permissionsFor(clientId),
                        onPermissionChange = { permission, allowed ->
                            remoteClientManager.setPermission(clientId, permission, allowed)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ClientRow(
    clientId: String,
    label: String,
    onSetLabel: (String) -> Unit,
    blocked: Boolean,
    onRemove: () -> Unit,
    isInstanceLinkFollower: Boolean = false,
    permissions: DevicePermissions? = null,
    onPermissionChange: (DevicePermission, Boolean) -> Unit = { _, _ -> },
) {
    var showPermissions by remember { mutableStateOf(false) }
    val shape = AppTheme.shapes.card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.colors.surfaceContainerLow, shape)
            .border(1.dp, AppTheme.colors.outlineVariant, shape),
    ) {
        ClientRowLine(
            clientId = clientId,
            label = label,
            onSetLabel = onSetLabel,
            blocked = blocked,
            onRemove = onRemove,
            isInstanceLinkFollower = isInstanceLinkFollower,
            permissions = permissions,
            showPermissions = showPermissions,
            onTogglePermissions = { showPermissions = !showPermissions },
        )
        if (permissions != null && showPermissions) {
            HorizontalDivider(color = AppTheme.colors.outlineVariant)
            ClientPermissionsPanel(permissions, onPermissionChange)
        }
    }
}

/** The device's own line: who it is, and its buttons -- or its name being edited. */
@Composable
private fun ClientRowLine(
    clientId: String,
    label: String,
    onSetLabel: (String) -> Unit,
    blocked: Boolean,
    onRemove: () -> Unit,
    isInstanceLinkFollower: Boolean,
    permissions: DevicePermissions?,
    showPermissions: Boolean,
    onTogglePermissions: () -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    var editText by remember(label) { mutableStateOf(label) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .padding(start = spacing12, end = spacing08, top = spacing08, bottom = spacing08),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        IconChip(
            Icons.Outlined.PhoneIphone,
            if (blocked) AppTheme.colors.error else AppTheme.colors.success,
            size = 30.dp,
            iconSize = 15.dp,
        )
        if (editing) {
            TextField(
                value = editText,
                onValueChange = { editText = it },
                modifier = Modifier.weight(1f),
                placeholder = stringResource(Res.string.client_label_placeholder),
            )
            RowIconButton(Icons.Filled.Check, stringResource(Res.string.save), IconTone.Accent) {
                onSetLabel(editText)
                editing = false
            }
            RowIconButton(Icons.Filled.Close, stringResource(Res.string.client_label_cancel)) {
                editing = false
                editText = label
            }
            // The pencil stays a toggle: pressed again, it closes the editor without saving.
            RowIconButton(Icons.Outlined.Edit, stringResource(Res.string.client_label_edit_tooltip)) {
                editing = false
                editText = label
            }
        } else {
            ClientIdentity(clientId, label, isInstanceLinkFollower, modifier = Modifier.weight(1f))
            if (permissions != null) {
                PermissionsSummary(permissions)
                val tone = if (showPermissions) IconTone.Accent else IconTone.Quiet
                RowIconButton(Icons.Outlined.Tune, stringResource(Res.string.remote_client_permissions), tone) {
                    onTogglePermissions()
                }
            }
            RowIconButton(Icons.Outlined.Edit, stringResource(Res.string.client_label_edit_tooltip)) {
                editing = true
                editText = label
            }
            RemoveButton(stringResource(Res.string.remove), onClick = onRemove)
        }
    }
}

/** A small flat icon button inside a row, named for a screen reader and shown as a tooltip. */
@Composable
private fun RowIconButton(
    icon: ImageVector,
    name: String,
    tone: IconTone = IconTone.Quiet,
    onClick: () -> Unit,
) {
    TooltipIconButton(
        painter = rememberVectorPainter(icon),
        text = name,
        onClick = onClick,
        size = FlatIconButtonSize.Panel,
        tone = tone,
    )
}

@Composable
internal fun ConnectionQrDialog(serverUrl: String, apiKey: String?, onDismiss: () -> Unit) {
    val isDark = AppTheme.colors.background.luminance() < 0.5f
    val mainWindowState = LocalMainWindowState.current
    OwnedDialogWindow(
        onCloseRequest = onDismiss,
        state = rememberCenteredDialogState(mainWindowState, 400.dp, 500.dp),
        title = stringResource(Res.string.connection_qr_title),
        resizable = false
    ) {
        AppWindowRoot(theme = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
            ConnectionQrDialogContent(serverUrl = serverUrl, apiKey = apiKey, onDismiss = onDismiss)
        }
    }
}

/**
 * What the connection dialog draws: the QR itself, the deep link it encodes, and a Close button.
 *
 * Separate from [ConnectionQrDialog] because that one is a [OwnedDialogWindow] — a real AWT window, which
 * throws `HeadlessException` under a headless JVM, so nothing inside it could be rendered by a test
 * or photographed for the screenshot set. The same split as `BibleCatalogBrowserDialogContent` and
 * `LocalLibraryDialogContent`.
 */
@Composable
fun ConnectionQrDialogContent(serverUrl: String, apiKey: String?, onDismiss: () -> Unit) {
    // Parse host and port from serverUrl (e.g. "http://192.168.1.50:8765")
    val (parsedHost, parsedPort) = remember(serverUrl) { parseServerUrlHostPort(serverUrl) }

    val qrContent = connectionQrContent(parsedHost, parsedPort, apiKey)
    val qrBitmap = remember(qrContent) { connectionQrBitmap(qrContent) }

    Panel(
        modifier = Modifier.fillMaxSize(),
        color = AppTheme.colors.background
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(spacing16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing10)
        ) {
            if (qrBitmap != null) {
                Image(
                    bitmap = qrBitmap,
                    contentDescription = null,
                    modifier = Modifier.size(300.dp),
                    contentScale = ContentScale.Fit
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppTheme.colors.surfaceVariant, AppTheme.shapes.tag)
                    .padding(horizontal = spacing10, vertical = spacing06),
                verticalArrangement = Arrangement.spacedBy(spacing04)
            ) {
                SelectionContainer {
                    Text(
                        text = qrContent,
                        style = AppTheme.typography.caption.copy(fontFamily = AppTheme.typography.code.fontFamily),
                        color = AppTheme.colors.onSurface
                    )
                }
            }
            StandardButton(text = stringResource(Res.string.close), onClick = onDismiss)
        }
    }
}

/** Who a connected client is: its label (or that it has none), its device id, and whether it is a follower. */
@Composable
private fun ClientIdentity(
    clientId: String,
    label: String,
    isInstanceLinkFollower: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            Text(
                text = label.ifBlank { stringResource(Res.string.remote_clients_unnamed) },
                style = AppTheme.typography.body,
                fontWeight = FontWeight.SemiBold,
                color = if (label.isBlank()) {
                    AppTheme.colors.onSurfaceVariant
                } else {
                    AppTheme.colors.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isInstanceLinkFollower) {
                Pill(
                    stringResource(Res.string.instance_link_follower_badge),
                    AppTheme.colors.primary,
                    round = false,
                )
            }
        }
        Text(
            text = clientId,
            style = AppTheme.typography.captionSmall,
            fontFamily = AppTheme.typography.code.fontFamily,
            color = AppTheme.colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
