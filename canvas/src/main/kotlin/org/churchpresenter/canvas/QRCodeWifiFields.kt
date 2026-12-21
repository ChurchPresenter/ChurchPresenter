package org.churchpresenter.canvas

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.churchpresenter.core.models.scene.SceneSource
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.sharedui.composables.LabeledCheckbox
import org.churchpresenter.sharedui.composables.PropertyTextField
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.canvas_qr_wifi_encryption
import org.churchpresenter.strings.generated.resources.canvas_qr_wifi_hidden
import org.churchpresenter.strings.generated.resources.canvas_qr_wifi_password
import org.churchpresenter.strings.generated.resources.canvas_qr_wifi_ssid
import org.jetbrains.compose.resources.stringResource

/** The network's name, password and security, which a Wi-Fi code carries instead of content. */
@Composable
internal fun QRCodeWifiFields(source: SceneSource.QRCodeSource, onUpdate: (SceneSource) -> Unit) {
    PropertyTextField(stringResource(Res.string.canvas_qr_wifi_ssid), source.wifiSsid) { v ->
        onUpdate(source.copy(wifiSsid = v))
    }
    PropertyTextField(stringResource(Res.string.canvas_qr_wifi_password), source.wifiPassword) { v ->
        onUpdate(source.copy(wifiPassword = v))
    }
    Dropdown(
        entries = listOf("WPA", "WPA2", "WPA3", "WEP", "None").map { MenuEntry.Item(key = it, label = it) },
        selectedKey = source.wifiEncryption,
        onSelect = { onUpdate(source.copy(wifiEncryption = it)) },
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(Res.string.canvas_qr_wifi_encryption),
    )
    LabeledCheckbox(
        checked = source.wifiHidden,
        onCheckedChange = { onUpdate(source.copy(wifiHidden = it)) },
        label = stringResource(Res.string.canvas_qr_wifi_hidden),
    )
}
