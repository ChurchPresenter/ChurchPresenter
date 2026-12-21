package org.churchpresenter.companionsurface

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.interaction.chipClick
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.CompanionSatelliteSettings
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10

/** Picks among multiple connections targeting the same placement — one grid shown at a time. */
@Composable
fun CompanionConnectionChipRow(
    connections: List<CompanionSatelliteSettings>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        connections.forEach { connection ->
            val isSelected = connection.id == selectedId
            Row(
                modifier = Modifier
                    .background(
                        if (isSelected) AppTheme.colors.surfaceVariant else Color.Transparent,
                        AppTheme.shapes.chip,
                    )
                    .border(
                        1.dp,
                        if (isSelected) AppTheme.colors.outline else AppTheme.colors.outlineVariant,
                        AppTheme.shapes.chip,
                    )
                    .chipClick { onSelect(connection.id) }
                    .padding(horizontal = spacing10, vertical = spacing04),
            ) {
                Text(
                    connection.name,
                    style = AppTheme.typography.captionSmall.copy(fontWeight = FontWeight.Medium),
                    color = AppTheme.colors.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}
