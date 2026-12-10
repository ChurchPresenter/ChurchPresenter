package org.churchpresenter.app.churchpresenter.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.SpaceDashboard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.PanelLayout
import org.churchpresenter.settings.PanelLayoutStyle
import org.churchpresenter.sharedui.composables.ContextMenu
import org.churchpresenter.sharedui.composables.ContextMenuItem
import org.churchpresenter.sharedui.composables.DockPanel
import org.churchpresenter.sharedui.composables.DockPanels
import org.churchpresenter.sharedui.composables.withAdded
import org.churchpresenter.sharedui.composables.without
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.custom_layout_add
import org.churchpresenter.strings.generated.resources.custom_layout_empty
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.components.KeyButton
import org.jetbrains.compose.resources.stringResource

/**
 * The Custom Layout tab: the panels of [placed] tabs side by side, each drawn by [panelContent],
 * arranged with docking title bars -- dragged into columns and stacks, popped out, or closed.
 * [offered] are the tabs the Add panel menu lists.
 */
@Composable
internal fun CustomLayoutTab(
    placed: List<Tabs>,
    offered: List<Tabs>,
    layout: PanelLayout,
    onLayoutChange: (PanelLayout) -> Unit,
    panelContent: @Composable (Tabs) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().padding(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            AddPanelButton(offered) { tab -> onLayoutChange(layout.withAdded(tab.name)) }
        }
        if (placed.isEmpty()) {
            EmptyLayoutHint(Modifier.weight(1f).fillMaxWidth())
        } else {
            DockPanels(
                panels = placed.map { tab ->
                    DockPanel(
                        id = tab.name,
                        title = getStringName(tab),
                        fill = true,
                        onClose = { onLayoutChange(layout.without(tab.name)) },
                    ) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) { panelContent(tab) }
                    }
                },
                layout = layout,
                style = PanelLayoutStyle.DOCKING,
                onLayoutChange = onLayoutChange,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

/** The Add panel button and its menu of the tabs not yet in the layout. */
@Composable
private fun AddPanelButton(offered: List<Tabs>, onAdd: (Tabs) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    Box {
        KeyButton(
            onClick = { open = true },
            enabled = offered.isNotEmpty(),
            shape = AppShape(8.dp),
            modifier = Modifier.testTag("custom_layout_add"),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(
                text = stringResource(Res.string.custom_layout_add),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        ContextMenu(expanded = open, onDismissRequest = { open = false }) {
            offered.forEach { tab ->
                ContextMenuItem(
                    label = getStringName(tab),
                    icon = rememberVectorPainter(tabIcon(tab)),
                    accent = accent,
                    onClick = {
                        open = false
                        onAdd(tab)
                    },
                )
            }
        }
    }
}

@Composable
private fun EmptyLayoutHint(modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.widthIn(max = 380.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.SpaceDashboard,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
            )
            Text(
                text = stringResource(Res.string.custom_layout_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
