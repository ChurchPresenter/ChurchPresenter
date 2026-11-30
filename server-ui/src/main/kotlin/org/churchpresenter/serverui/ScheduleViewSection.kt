package org.churchpresenter.serverui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.composables.TooltipIconButton
import org.churchpresenter.sharedui.utils.AppWindowRoot
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.schedule_view_copy
import org.churchpresenter.strings.generated.resources.schedule_view_description
import org.churchpresenter.strings.generated.resources.schedule_view_qr_title
import org.churchpresenter.strings.generated.resources.schedule_view_show_qr
import org.churchpresenter.strings.generated.resources.schedule_view_title
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.theme.components.RaisedButton
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.sunken
import org.jetbrains.compose.resources.stringResource

private const val DARK_LUMINANCE = 0.5f

/** Where the schedule view page lives under the Server URL. */
internal fun scheduleViewUrl(serverUrl: String): String = "$serverUrl/schedule/view"

/**
 * The switch for the read-only schedule page, and while it is on and the server running
 * ([serverUrl] not blank) its address, to copy or to show as a QR code.
 */
@Composable
internal fun ColumnScope.ScheduleViewSection(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    serverUrl: String,
    copyText: (String) -> Unit,
    /** The QR code's window; a test passes its own, since a headless one cannot open it. */
    qrDialog: @Composable (url: String, onDismiss: () -> Unit) -> Unit = { url, onDismiss ->
        ScheduleViewQrDialog(url = url, onDismiss = onDismiss)
    },
) {
    var showQr by remember { mutableStateOf(false) }
    SwitchBlock(
        title = stringResource(Res.string.schedule_view_title),
        description = stringResource(Res.string.schedule_view_description),
        checked = settings.serverSettings.scheduleViewEnabled,
        onCheckedChange = { enabled ->
            onSettingsChange { s -> s.copy(serverSettings = s.serverSettings.copy(scheduleViewEnabled = enabled)) }
        },
    ) {
        if (serverUrl.isNotBlank()) {
            val url = scheduleViewUrl(serverUrl)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SelectionContainer(modifier = Modifier.weight(1f)) {
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .sunken(AppShape(8.dp), elevationPalette())
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
                TooltipIconButton(
                    painter = rememberVectorPainter(Icons.Outlined.ContentCopy),
                    text = stringResource(Res.string.schedule_view_copy),
                    onClick = { copyText(url) },
                    iconSize = 18.dp,
                )
                TooltipIconButton(
                    painter = rememberVectorPainter(Icons.Outlined.QrCode2),
                    text = stringResource(Res.string.schedule_view_show_qr),
                    onClick = { showQr = true },
                    iconSize = 18.dp,
                )
            }
            if (showQr) qrDialog(url) { showQr = false }
        }
    }
}

@Composable
private fun ScheduleViewQrDialog(url: String, onDismiss: () -> Unit) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < DARK_LUMINANCE
    val mainWindowState = LocalMainWindowState.current
    DialogWindow(
        onCloseRequest = onDismiss,
        state = rememberCenteredDialogState(mainWindowState, 400.dp, 460.dp),
        title = stringResource(Res.string.schedule_view_qr_title),
        resizable = false
    ) {
        AppWindowRoot(theme = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
            ScheduleViewQrContent(url = url, onDismiss = onDismiss)
        }
    }
}

/** What the QR dialog draws; apart from its window so it can be rendered headless. */
@Composable
internal fun ScheduleViewQrContent(url: String, onDismiss: () -> Unit) {
    val qrBitmap = remember(url) { connectionQrBitmap(url) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (qrBitmap != null) {
                Image(
                    bitmap = qrBitmap,
                    contentDescription = null,
                    modifier = Modifier.size(300.dp),
                    contentScale = ContentScale.Fit
                )
            }
            SelectionContainer {
                Text(url, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
            }
            RaisedButton(shape = AppShape(6.dp), onClick = onDismiss) {
                Text(stringResource(Res.string.close), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
