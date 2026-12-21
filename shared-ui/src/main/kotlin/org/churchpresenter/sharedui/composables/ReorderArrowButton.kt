package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.iconClick
import org.churchpresenter.theme.AppTheme

/** A small up/down arrow for moving an item in a list, dimmed and inert when it can't move. */
@Composable
fun ReorderArrowButton(
    icon: Painter,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 22.dp, height = 16.dp)
            .background(
                AppTheme.colors.surfaceVariant.copy(alpha = if (enabled) 1f else 0.4f),
                AppTheme.shapes.swatch,
            )
            .border(
                1.dp,
                AppTheme.colors.outlineVariant.copy(alpha = if (enabled) 1f else 0.5f),
                AppTheme.shapes.swatch,
            )
            .then(
                if (enabled) {
                    Modifier.iconClick(
                        wash = false,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(10.dp),
            tint = AppTheme.colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.35f),
        )
    }
}
