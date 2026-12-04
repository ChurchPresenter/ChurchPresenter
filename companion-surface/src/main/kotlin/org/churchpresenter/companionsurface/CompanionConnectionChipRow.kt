package org.churchpresenter.companionsurface

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import org.churchpresenter.theme.AppShape
import androidx.compose.material3.MaterialTheme
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.CompanionSatelliteSettings

/** Picks among multiple connections targeting the same placement — one grid shown at a time. */
@Composable
fun CompanionConnectionChipRow(
    connections: List<CompanionSatelliteSettings>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        connections.forEach { connection ->
            val isSelected = connection.id == selectedId
            Row(
                modifier = Modifier
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
                        AppShape(6.dp)
                    )
                    .border(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant,
                        AppShape(6.dp)
                    )
                    .clickable { onSelect(connection.id) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    connection.name,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}
