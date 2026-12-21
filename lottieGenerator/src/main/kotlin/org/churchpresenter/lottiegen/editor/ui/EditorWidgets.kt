package org.churchpresenter.lottiegen.editor.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.interaction.toggleRowClick
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.selection.CheckboxControl
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.ui.components.LottieNumberField
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing12

/** Small shared widgets for the Style Editor's inspector panels. */

/** Hover tooltip wrapper for editor controls. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EditorTooltip(text: String, content: @Composable () -> Unit) {
    Tooltip(text = text, content = content)
}

/**
 * Numeric field with no range: it keeps what is typed -- empty, a lone minus sign, "1," -- and
 * commits a number as soon as the text is one, a comma counting as the decimal mark.
 */
@Composable
fun NumberField(
    label: String,
    value: Double,
    onCommit: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    LottieNumberField(
        label = label,
        value = value,
        onCommit = onCommit,
        min = Double.NEGATIVE_INFINITY,
        max = Double.POSITIVE_INFINITY,
        modifier = modifier,
    )
}

/** Generic dropdown over a fixed option list. */
@Composable
fun <T> OptionDropdown(
    label: String,
    options: List<T>,
    selected: T,
    display: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Dropdown(
        entries = options.mapIndexed { index, option -> MenuEntry.Item(index.toString(), display(option)) },
        selectedKey = options.indexOf(selected).takeIf { it >= 0 }?.toString(),
        onSelect = { key -> onSelect(options[key.toInt()]) },
        modifier = modifier,
        label = label,
        placeholder = display(selected),
    )
}

/**
 * Height-capped dialog list with a visible scrollbar — keeps long template/project/
 * style lists from stretching a dialog to full screen height.
 */
@Composable
fun ScrollableDialogColumn(
    maxHeight: Dp = 400.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = Modifier.heightIn(max = maxHeight)) {
        val scrollState = rememberScrollState()
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing02),
            modifier = Modifier
                .verticalScroll(scrollState)
                .padding(end = spacing12),
        ) {
            content()
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(scrollState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        )
    }
}

@Composable
fun CheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleRowClick { onCheckedChange(!checked) }
            .padding(vertical = spacing02),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckboxControl(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, style = AppTheme.typography.body)
    }
}
