package org.churchpresenter.appsettings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.PanelLayoutStyle
import org.churchpresenter.sharedui.composables.SegmentedButton
import org.churchpresenter.sharedui.composables.SegmentedButtonItem
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.panel_layout_docking
import org.churchpresenter.strings.generated.resources.panel_layout_reset_bible
import org.churchpresenter.strings.generated.resources.panel_layout_reset_songs
import org.churchpresenter.strings.generated.resources.panel_layout_simple
import org.churchpresenter.strings.generated.resources.panel_layout_style
import org.churchpresenter.strings.generated.resources.panel_layout_style_hint
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.components.KeyButton
import org.jetbrains.compose.resources.stringResource

/**
 * How the Bible and Songs columns are moved -- by their headings, or by docking title bars that can
 * also pop a column out -- and a reset for each tab's arrangement.
 */
@Composable
internal fun PanelLayoutRow(
    style: PanelLayoutStyle,
    onStyleChange: (PanelLayoutStyle) -> Unit,
    onResetBible: () -> Unit,
    onResetSongs: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.panel_layout_style),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(Res.string.panel_layout_style_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
            SegmentedButton(
                items = listOf(
                    SegmentedButtonItem(PanelLayoutStyle.SIMPLE, stringResource(Res.string.panel_layout_simple)),
                    SegmentedButtonItem(PanelLayoutStyle.DOCKING, stringResource(Res.string.panel_layout_docking)),
                ),
                selectedValue = style,
                onValueChange = onStyleChange,
                buttonWidth = STYLE_BUTTON_WIDTH,
                buttonHeight = 34.dp,
                fontSize = MaterialTheme.typography.labelLarge.fontSize,
                modifier = Modifier.testTag("panel_layout_style"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ResetButton(stringResource(Res.string.panel_layout_reset_bible), onResetBible)
                ResetButton(stringResource(Res.string.panel_layout_reset_songs), onResetSongs)
            }
        }
    }
}

@Composable
private fun ResetButton(label: String, onClick: () -> Unit) {
    KeyButton(onClick = onClick, shape = AppShape(8.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
    }
}

private val STYLE_BUTTON_WIDTH = 96.dp
