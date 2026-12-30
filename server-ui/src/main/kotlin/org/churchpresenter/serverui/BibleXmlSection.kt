package org.churchpresenter.serverui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_xml_description
import org.churchpresenter.strings.generated.resources.bible_xml_title
import org.jetbrains.compose.resources.stringResource

/** On localhost, not the network address: that one can change, and a title's data source would lose it. */
internal fun bibleXmlUrl(serverUrl: String): String {
    val (_, port) = parseServerUrlHostPort(serverUrl)
    return "http://localhost:$port/api/live/bible.xml"
}

@Composable
internal fun ColumnScope.BibleXmlSection(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    serverUrl: String,
    copyText: (String) -> Unit,
) {
    SwitchBlock(
        title = stringResource(Res.string.bible_xml_title),
        description = stringResource(Res.string.bible_xml_description),
        checked = settings.serverSettings.bibleXmlEnabled,
        onCheckedChange = { enabled ->
            onSettingsChange { s -> s.copy(serverSettings = s.serverSettings.copy(bibleXmlEnabled = enabled)) }
        },
    ) {
        if (serverUrl.isNotBlank()) {
            AddressRow(url = bibleXmlUrl(serverUrl), copyText = copyText, onShowQr = null)
        }
    }
}
