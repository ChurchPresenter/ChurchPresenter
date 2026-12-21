package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import org.churchpresenter.hosanna.composables.interaction.tabClick
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.sunken

/**
 * The recessed track a set of [PaneTab]s sits on.
 *
 * The track is a shade darker than the surface around it, so the filled tab on it is the brightest
 * thing in the row rather than one of two similar surfaces.
 */
@Composable
fun PaneTabRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .sunken(AppTheme.shapes.row, elevationPalette())
            .padding(spacing02),
        horizontalArrangement = Arrangement.spacedBy(spacing02),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * One tab on a [PaneTabRow].
 *
 * The selected one is filled with the accent rather than merely a shade lighter than its neighbour:
 * these tabs decide which content everything below them belongs to, so which is live has to be
 * readable at a glance, not inferred from a small difference in surface tint.
 */
@Composable
fun PaneTab(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = AppTheme.typography.caption.fontSize,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        color = if (selected) AppTheme.colors.onPrimary else AppTheme.colors.onSurfaceVariant,
        modifier = modifier
            .background(
                if (selected) AppTheme.colors.primary else Color.Transparent,
                AppTheme.shapes.tile,
            )
            .tabClick(onClick = onClick)
            .padding(horizontal = spacing12, vertical = spacing04),
    )
}
