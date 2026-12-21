package org.churchpresenter.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import org.churchpresenter.hosanna.composables.model.ProgressSpinnerSize
import org.churchpresenter.hosanna.composables.progress.ProgressSpinner
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08

/** A small spinner and what the tunnel is busy doing: downloading, or starting. */
@Composable
internal fun TunnelBusyRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        ProgressSpinner(size = ProgressSpinnerSize.Small)
        Text(text, style = AppTheme.typography.caption)
    }
}
