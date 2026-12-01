package org.churchpresenter.serverui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.server_url_copy
import org.churchpresenter.strings.generated.resources.show_qr_code
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.components.KeyButton
import org.churchpresenter.theme.components.RaisedButton
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.sunken
import org.jetbrains.compose.resources.stringResource

/** An address of this server in a monospace well, with Copy and QR beside it. */
@Composable
internal fun AddressRow(
    url: String,
    copyText: (String) -> Unit,
    onShowQr: () -> Unit,
    qrModifier: Modifier = Modifier,
    /** Buttons of the row's own, before Copy. */
    extraActions: @Composable () -> Unit = {},
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        extraActions()
        KeyButton(
            shape = AppShape(8.dp),
            onClick = { copyText(url) },
            modifier = Modifier.height(36.dp),
            contentPadding = PaddingValues(horizontal = 13.dp),
        ) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Res.string.server_url_copy), style = MaterialTheme.typography.labelMedium)
        }
        RaisedButton(
            shape = AppShape(8.dp),
            onClick = onShowQr,
            modifier = qrModifier.height(36.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
        ) {
            Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Res.string.show_qr_code), style = MaterialTheme.typography.labelMedium)
        }
    }
}
