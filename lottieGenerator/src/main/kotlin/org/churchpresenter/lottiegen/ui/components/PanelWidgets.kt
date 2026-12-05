package org.churchpresenter.lottiegen.ui.components

import org.churchpresenter.hosanna.composables.feedback.Tooltip
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import org.churchpresenter.hosanna.composables.icon.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.churchpresenter.theme.RaisedFill
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.AppTheme

/** Hover tooltip wrapper for control-panel widgets. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HoverTooltip(text: String, content: @Composable () -> Unit) {
    Tooltip(text = text, content = content)
}

/** The amber used to warn that a field won't render — not a Material or [Tokens] role. */

/** Marks a field whose own "Hide X" checkbox is checked elsewhere in the panel. */
@Composable
fun HiddenFieldWarning(tooltip: String) {
    HoverTooltip(tooltip) {
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = AppTheme.colors.warning,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** The small ✕ used to remove a saved preset or color theme -- a destructive key. */
@Composable
fun DeleteIconButton(onClick: () -> Unit, contentDescription: String = "Delete") {
    SmallIconButton(Icons.Default.Close, onClick, contentDescription, elevationPalette().danger)
}

/** The small pencil that opens a row's fuller controls. */
@Composable
fun EditIconButton(onClick: () -> Unit, contentDescription: String = "Edit") {
    SmallIconButton(Icons.Default.Edit, onClick, contentDescription, elevationPalette().key)
}

/** A 24dp raised key around one icon, the shape the ✕ and the pencil share. */
@Composable
private fun SmallIconButton(icon: ImageVector, onClick: () -> Unit, contentDescription: String, fill: RaisedFill) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .raisedKey(AppTheme.shapes.chip, fill, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = fill.ink,
            modifier = Modifier.size(13.dp)
        )
    }
}
