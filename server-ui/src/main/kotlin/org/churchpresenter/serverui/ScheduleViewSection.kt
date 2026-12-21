package org.churchpresenter.serverui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.utils.AppWindowRoot
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.utils.OwnedDialogWindow
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.schedule_view_description
import org.churchpresenter.strings.generated.resources.schedule_view_qr_title
import org.churchpresenter.strings.generated.resources.schedule_view_title
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing16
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
        WebPageQrDialog(url = url, title = stringResource(Res.string.schedule_view_qr_title), onDismiss = onDismiss)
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
            AddressRow(url = url, copyText = copyText, onShowQr = { showQr = true })
            if (showQr) qrDialog(url) { showQr = false }
        }
    }
}

/** A web page's address as a QR code, in a window called [title]. */
@Composable
internal fun WebPageQrDialog(url: String, title: String, onDismiss: () -> Unit) {
    val isDark = AppTheme.colors.background.luminance() < DARK_LUMINANCE
    val mainWindowState = LocalMainWindowState.current
    OwnedDialogWindow(
        onCloseRequest = onDismiss,
        state = rememberCenteredDialogState(mainWindowState, 400.dp, 460.dp),
        title = title,
        resizable = false,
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
    Panel(modifier = Modifier.fillMaxSize(), color = AppTheme.colors.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(spacing16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing10),
        ) {
            if (qrBitmap != null) {
                Image(
                    bitmap = qrBitmap,
                    contentDescription = null,
                    modifier = Modifier.size(300.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            SelectionContainer {
                Text(url, style = AppTheme.typography.caption.copy(fontFamily = AppTheme.typography.code.fontFamily))
            }
            StandardButton(text = stringResource(Res.string.close), onClick = onDismiss)
        }
    }
}
