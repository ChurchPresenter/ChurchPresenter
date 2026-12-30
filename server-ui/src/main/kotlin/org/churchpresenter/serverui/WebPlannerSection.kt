package org.churchpresenter.serverui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.web_planner_description
import org.churchpresenter.strings.generated.resources.web_planner_qr_title
import org.churchpresenter.strings.generated.resources.web_planner_title
import org.jetbrains.compose.resources.stringResource

/** What the server can serve to the local network: the schedule view, the planner and the verse XML. */
@Composable
internal fun ColumnScope.WebPageSections(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    serverUrl: String,
    copyText: (String) -> Unit,
) {
    ScheduleViewSection(settings, onSettingsChange, serverUrl, copyText)
    WebPlannerSection(settings, onSettingsChange, serverUrl, copyText)
    BibleXmlSection(settings, onSettingsChange, serverUrl, copyText)
}

/** Where the web planner lives under the Server URL. */
internal fun webPlannerUrl(serverUrl: String): String = "$serverUrl/planner"

/**
 * The switch for the web planner, and while it is on and the server running ([serverUrl] not
 * blank) its address, to copy or to show as a QR code. The computers it lets in are on the
 * Allowed devices list with the phones.
 */
@Composable
internal fun ColumnScope.WebPlannerSection(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    serverUrl: String,
    copyText: (String) -> Unit,
    /** The QR code's window; a test passes its own, since a headless one cannot open it. */
    qrDialog: @Composable (url: String, onDismiss: () -> Unit) -> Unit = { url, onDismiss ->
        WebPageQrDialog(url = url, title = stringResource(Res.string.web_planner_qr_title), onDismiss = onDismiss)
    },
) {
    var showQr by remember { mutableStateOf(false) }
    SwitchBlock(
        title = stringResource(Res.string.web_planner_title),
        description = stringResource(Res.string.web_planner_description),
        checked = settings.serverSettings.webPlannerEnabled,
        onCheckedChange = { enabled ->
            onSettingsChange { s -> s.copy(serverSettings = s.serverSettings.copy(webPlannerEnabled = enabled)) }
        },
    ) {
        if (serverUrl.isNotBlank()) {
            val url = webPlannerUrl(serverUrl)
            AddressRow(url = url, copyText = copyText, onShowQr = { showQr = true })
            if (showQr) qrDialog(url) { showQr = false }
        }
    }
}
