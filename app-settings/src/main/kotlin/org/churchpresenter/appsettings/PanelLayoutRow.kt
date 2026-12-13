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
import androidx.compose.material3.HorizontalDivider
import org.churchpresenter.bibletab.BIBLE_DOCK_HISTORY
import org.churchpresenter.bibletab.BIBLE_DOCK_WEB_SEARCH
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.PanelLayout
import org.churchpresenter.settings.PanelLayoutStyle
import org.churchpresenter.sharedui.composables.SegmentedButton
import org.churchpresenter.sharedui.composables.SegmentedButtonItem
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.panel_layout_docking
import org.churchpresenter.strings.generated.resources.panel_layout_reset
import org.churchpresenter.strings.generated.resources.panel_layout_reset_hint
import org.churchpresenter.strings.generated.resources.panel_show_bible_history
import org.churchpresenter.strings.generated.resources.panel_show_bible_history_hint
import org.churchpresenter.strings.generated.resources.panel_show_bible_web_search
import org.churchpresenter.strings.generated.resources.panel_show_bible_web_search_hint
import org.churchpresenter.strings.generated.resources.panel_layout_reset_bible
import org.churchpresenter.strings.generated.resources.panel_layout_reset_songs
import org.churchpresenter.strings.generated.resources.panel_layout_simple
import org.churchpresenter.strings.generated.resources.panel_layout_style
import org.churchpresenter.strings.generated.resources.panel_layout_style_hint
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.components.KeyButton
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The System page's column rows: how columns are moved, which of the Bible tab's optional panels are
 * shown, and a reset for each tab's arrangement.
 */
@Composable
internal fun PanelLayoutRows(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    PanelLayoutRow(
        style = settings.panelLayoutStyle,
        onStyleChange = { style -> onSettingsChange { s -> s.copy(panelLayoutStyle = style) } },
    )
    RowDivider()
    ShowPanelRow(Res.string.panel_show_bible_web_search, Res.string.panel_show_bible_web_search_hint,
        BIBLE_DOCK_WEB_SEARCH, settings, onSettingsChange)
    RowDivider()
    ShowPanelRow(Res.string.panel_show_bible_history, Res.string.panel_show_bible_history_hint,
        BIBLE_DOCK_HISTORY, settings, onSettingsChange)
    RowDivider()
    // A reset puts the columns back, not the panels a switch above took away.
    ResetColumnsRow(
        onResetBible = { onSettingsChange { s -> s.copy(bibleLayout = PanelLayout(hidden = s.bibleLayout.hidden)) } },
        onResetSongs = { onSettingsChange { s -> s.copy(songLayout = PanelLayout(hidden = s.songLayout.hidden)) } },
    )
}

@Composable
private fun RowDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

/** A switch for one of the Bible tab's optional panels; the panel's own X turns it off too. */
@Composable
private fun ShowPanelRow(
    label: StringResource,
    hint: StringResource,
    id: String,
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
) = GeneralToggleRow(
    label = label,
    hint = stringResource(hint),
    checked = id !in settings.bibleLayout.hidden,
    onCheckedChange = { show ->
        onSettingsChange { s ->
            val hidden = s.bibleLayout.hidden - id
            s.copy(bibleLayout = s.bibleLayout.copy(hidden = if (show) hidden else hidden + id))
        }
    },
)

/** How the Bible and Songs columns are moved: by their headings, or by docking title bars. */
@Composable
internal fun PanelLayoutRow(
    style: PanelLayoutStyle,
    onStyleChange: (PanelLayoutStyle) -> Unit,
) {
    LabelledRow(Res.string.panel_layout_style, Res.string.panel_layout_style_hint) {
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
    }
}

/** A reset for each tab's columns. */
@Composable
internal fun ResetColumnsRow(onResetBible: () -> Unit, onResetSongs: () -> Unit) {
    LabelledRow(Res.string.panel_layout_reset, Res.string.panel_layout_reset_hint) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ResetButton(stringResource(Res.string.panel_layout_reset_bible), onResetBible)
            ResetButton(stringResource(Res.string.panel_layout_reset_songs), onResetSongs)
        }
    }
}

/** A settings row: its label and explanation on the left, its control on the right. */
@Composable
private fun LabelledRow(label: StringResource, hint: StringResource, control: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        control()
    }
}

@Composable
private fun ResetButton(label: String, onClick: () -> Unit) {
    KeyButton(onClick = onClick, shape = AppShape(8.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
    }
}

private val STYLE_BUTTON_WIDTH = 96.dp
