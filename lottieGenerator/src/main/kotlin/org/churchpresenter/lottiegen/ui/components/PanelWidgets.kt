package org.churchpresenter.lottiegen.ui.components

import org.churchpresenter.hosanna.composables.feedback.Tooltip
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import org.churchpresenter.hosanna.composables.icon.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
