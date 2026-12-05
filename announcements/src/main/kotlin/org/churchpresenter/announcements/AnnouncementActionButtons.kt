package org.churchpresenter.announcements

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.IconToggleButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.save_preset
import org.jetbrains.compose.resources.stringResource

/** Sends the announcement or timer to the stage monitor, or takes it off; on while it is there. */
@Composable
internal fun StageMonitorToggle(
    sent: Boolean,
    label: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Tooltip(text = label) {
        IconToggleButton(
            icon = rememberVectorPainter(if (sent) Icons.Default.CastConnected else Icons.Default.Cast),
            contentDescription = label,
            checked = sent,
            onCheckedChange = { onToggle() },
            modifier = modifier,
            enabled = enabled,
        )
    }
}

/** Saves what is set up now as a preset. */
@Composable
internal fun SavePresetIconButton(onClick: () -> Unit, enabled: Boolean) {
    val label = stringResource(Res.string.save_preset)
    Tooltip(text = label) {
        IconButton(
            icon = Icons.Filled.BookmarkAdd,
            contentDescription = label,
            onClick = onClick,
            enabled = enabled,
            hierarchy = ButtonHierarchy.Primary,
            intent = ButtonIntent.Warning,
        )
    }
}
