package org.churchpresenter.macros

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.macro_builder_choose_icon
import org.churchpresenter.strings.generated.resources.macro_builder_icon
import org.churchpresenter.strings.generated.resources.macro_builder_icon_count
import org.churchpresenter.strings.generated.resources.macro_builder_no_icon
import org.churchpresenter.strings.generated.resources.macro_builder_search_icons
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.components.AppDropdownMenu
import org.churchpresenter.theme.components.KeyButton
import org.churchpresenter.theme.components.SettingsTextField
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.stringResource

/**
 * The macro's icon: a button showing the one chosen, opening a searchable grid of every outlined
 * Material icon, [MacroIcons.suggested] first, with No icon before them all.
 */
@Composable
internal fun MacroIconPicker(icon: String, color: Color, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val vector = remember(icon) { MacroIcons.icon(icon) }
    val noIcon = stringResource(Res.string.macro_builder_no_icon)
    val choose = stringResource(Res.string.macro_builder_choose_icon)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MacroFieldLabel(stringResource(Res.string.macro_builder_icon))
        Box {
            KeyButton(
                shape = AppShape(7.dp),
                onClick = { open = true },
                modifier = Modifier.semantics { contentDescription = choose },
            ) {
                Icon(
                    vector ?: Icons.Outlined.Block,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    if (vector != null) iconLabel(icon) else noIcon,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            AppDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                IconGrid(icon) { picked ->
                    onPick(picked)
                    open = false
                }
            }
        }
    }
}

@Composable
private fun IconGrid(current: String, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    // Reading the icon jars is file work, so it is done off the event thread, once per opening.
    val names by produceState(MacroIcons.suggested) { value = withContext(Dispatchers.IO) { MacroIcons.allNames() } }
    val shown = remember(names, query) {
        val q = query.trim()
        listOf("") + names.filter { q.isEmpty() || it.contains(q, ignoreCase = true) }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(10.dp).width(GRID_WIDTH + SCROLLBAR_GUTTER),
    ) {
        SettingsTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(Res.string.macro_builder_search_icons), fontSize = 12.sp) },
            fillWidth = true,
        )
        val gridState = rememberLazyGridState()
        Box(Modifier.size(GRID_WIDTH + SCROLLBAR_GUTTER, GRID_HEIGHT)) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(COLUMNS),
                state = gridState,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.size(GRID_WIDTH, GRID_HEIGHT),
            ) {
                items(shown, key = { it }) { name -> IconCell(name, name == current) { onPick(name) } }
            }
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(gridState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            )
        }
        Text(
            stringResource(Res.string.macro_builder_icon_count, names.size),
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IconCell(name: String, selected: Boolean, onPick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    val vector = remember(name) { MacroIcons.icon(name) }
    val label = if (name.isBlank()) stringResource(Res.string.macro_builder_no_icon) else iconLabel(name)
    TooltipArea(tooltip = {
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.inverseSurface)
                .padding(horizontal = 7.dp, vertical = 4.dp),
        )
    }) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(CELL)
                .keyboardFocusRing(shape)
                .clip(shape)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                )
                .clickable(role = Role.Button, onClick = onPick)
                .semantics { contentDescription = label },
        ) {
            Icon(
                vector ?: Icons.Outlined.Block,
                contentDescription = null,
                // Plain in the grid, as the design has it: the macro's color is for its key, not the choice.
                tint = when {
                    selected -> MaterialTheme.colorScheme.onPrimary
                    vector != null -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private const val COLUMNS = 7
private val CELL = 36.dp
private val GRID_WIDTH = 288.dp
private val GRID_HEIGHT = 260.dp
private val SCROLLBAR_GUTTER = 12.dp
