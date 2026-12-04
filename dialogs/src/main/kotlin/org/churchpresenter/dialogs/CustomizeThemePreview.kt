package org.churchpresenter.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import org.churchpresenter.theme.AppShape
import androidx.compose.material3.MaterialTheme
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.customize_theme_preview_body
import org.churchpresenter.strings.generated.resources.customize_theme_preview_button
import org.churchpresenter.strings.generated.resources.customize_theme_preview_chip
import org.churchpresenter.strings.generated.resources.customize_theme_preview_error
import org.churchpresenter.strings.generated.resources.customize_theme_preview_field
import org.churchpresenter.strings.generated.resources.customize_theme_preview_heading
import org.churchpresenter.strings.generated.resources.customize_theme_preview_secondary
import org.churchpresenter.strings.generated.resources.customize_theme_preview_song
import org.churchpresenter.strings.generated.resources.customize_theme_preview_song_selected
import org.churchpresenter.strings.generated.resources.customize_theme_preview_success
import org.churchpresenter.strings.generated.resources.customize_theme_preview_warning
import org.churchpresenter.theme.semantic
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.hosanna.composables.field.SearchField
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.strings.generated.resources.clear
import org.churchpresenter.sharedui.composables.rowPad
import org.churchpresenter.sharedui.composables.rowSpan
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment

private val PREVIEW_GAP = 6.dp

/**
 * A small slice of the app drawn in the draft theme: a page, a card with a selected and a plain row,
 * a field, the buttons, a chip, and the three status colors.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ThemePreviewCard() {
    val scheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize().background(scheme.background).padding(8.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.surfaceContainer, AppShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(PREVIEW_GAP),
        ) {
            Text(
                stringResource(Res.string.customize_theme_preview_heading),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
            Text(
                stringResource(Res.string.customize_theme_preview_body),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            // Drawn by hand, not as a ListRow: these rows follow the margin being chosen, as the app's lists do.
            PreviewRow(stringResource(Res.string.customize_theme_preview_song_selected), selected = true)
            PreviewRow(stringResource(Res.string.customize_theme_preview_song), selected = false)
            SearchField(
                query = "",
                onQueryChange = {},
                placeholder = stringResource(Res.string.customize_theme_preview_field),
                clearContentDescription = stringResource(Res.string.clear),
                modifier = Modifier.fillMaxWidth(),
                compact = true,
            )
            // Rows that wrap rather than clip: at Extra large the narrow column cannot hold them on one line.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(PREVIEW_GAP),
            ) {
                StandardButton(text = stringResource(Res.string.customize_theme_preview_button), onClick = {})
                StandardButton(
                    text = stringResource(Res.string.customize_theme_preview_secondary),
                    onClick = {},
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                )
            }
            FilterChip(
                label = stringResource(Res.string.customize_theme_preview_chip),
                selected = true,
                onSelectedChange = {},
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(PREVIEW_GAP),
            ) {
                val status = MaterialTheme.semantic
                StatusPill(stringResource(Res.string.customize_theme_preview_success), status.success, status.onSuccess)
                StatusPill(stringResource(Res.string.customize_theme_preview_warning), status.warning, status.onWarning)
                StatusPill(stringResource(Res.string.customize_theme_preview_error), scheme.error, scheme.onError)
            }
        }
    }
}

/** A list row as the schedule and song lists draw one: the selected row filled, with its stripe. */
@Composable
private fun PreviewRow(text: String, selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
                AppShape(6.dp),
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(rowSpan(28.dp))
                .background(if (selected) MaterialTheme.semantic.marker else Color.Transparent),
        )
        Text(
            text,
            modifier = Modifier.padding(horizontal = rowPad(8.dp)),
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun StatusPill(text: String, fill: Color, content: Color) {
    Text(
        text,
        modifier = Modifier.background(fill, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = content,
        maxLines = 1,
    )
}
