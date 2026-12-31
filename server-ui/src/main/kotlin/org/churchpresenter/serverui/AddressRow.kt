package org.churchpresenter.serverui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.server_url_copy
import org.churchpresenter.strings.generated.resources.show_qr_code
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.sunken
import org.jetbrains.compose.resources.stringResource

/** An address of this server in a monospace well, with Copy and, given [onShowQr], QR beside it. */
@Composable
internal fun AddressRow(
    url: String,
    copyText: (String) -> Unit,
    onShowQr: (() -> Unit)?,
    qrModifier: Modifier = Modifier,
    /** Buttons of the row's own, before Copy. */
    extraActions: @Composable () -> Unit = {},
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectionContainer(modifier = Modifier.weight(1f)) {
            Text(
                text = url,
                style = AppTheme.typography.body.copy(fontFamily = AppTheme.typography.code.fontFamily),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .sunken(AppTheme.shapes.control, elevationPalette())
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            )
        }
        extraActions()
        StandardButton(
            text = stringResource(Res.string.server_url_copy),
            onClick = { copyText(url) },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
            icon = rememberVectorPainter(Icons.Outlined.ContentCopy),
        )
        if (onShowQr != null) {
            StandardButton(
                text = stringResource(Res.string.show_qr_code),
                onClick = onShowQr,
                modifier = qrModifier,
                icon = rememberVectorPainter(Icons.Outlined.QrCode2),
            )
        }
    }
}
