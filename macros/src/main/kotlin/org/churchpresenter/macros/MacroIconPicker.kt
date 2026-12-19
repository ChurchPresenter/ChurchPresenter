package org.churchpresenter.macros

import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Menu
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.hosanna.composables.button.IconToggleButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.SearchField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ExpandMore
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.macro_builder_choose_icon
import org.churchpresenter.strings.generated.resources.macro_builder_icon_count
import org.churchpresenter.strings.generated.resources.macro_builder_no_icon
import org.churchpresenter.strings.generated.resources.macro_builder_search_icons
import org.churchpresenter.strings.generated.resources.search_clear
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10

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
    Box {
        StandardButton(
            text = if (vector != null) iconLabel(icon) else noIcon,
            onClick = { open = true },
            modifier = Modifier.semantics { contentDescription = choose },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
            trailingIcon = rememberVectorPainter(Icons.Outlined.ExpandMore),
            leading = {
                Icon(
                    vector ?: Icons.Outlined.Block,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(20.dp),
                )
            },
        )
        Menu(
            expanded = open,
            onDismiss = { open = false },
        ) {
            IconGrid(icon) { picked ->
                onPick(picked)
                open = false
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
        verticalArrangement = Arrangement.spacedBy(spacing08),
        modifier = Modifier.padding(spacing10).width(GRID_WIDTH + SCROLLBAR_GUTTER),
    ) {
        SearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = stringResource(Res.string.macro_builder_search_icons),
            clearContentDescription = stringResource(Res.string.search_clear),
            modifier = Modifier.fillMaxWidth(),
            compact = true,
        )
        val gridState = rememberLazyGridState()
        Box(Modifier.size(GRID_WIDTH + SCROLLBAR_GUTTER, GRID_HEIGHT)) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(COLUMNS),
                state = gridState,
                horizontalArrangement = Arrangement.spacedBy(spacing04),
                verticalArrangement = Arrangement.spacedBy(spacing04),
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
            fontSize = AppTheme.typography.overline.fontSize,
            color = AppTheme.colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun IconCell(name: String, selected: Boolean, onPick: () -> Unit) {
    val vector = remember(name) { MacroIcons.icon(name) }
    val label = if (name.isBlank()) stringResource(Res.string.macro_builder_no_icon) else iconLabel(name)
    Tooltip(text = label) {
        IconToggleButton(
            icon = rememberVectorPainter(vector ?: Icons.Outlined.Block),
            contentDescription = label,
            checked = selected,
            onCheckedChange = { onPick() },
            size = IconButtonSize.Small,
            hierarchy = ButtonHierarchy.Tertiary,
        )
    }
}

private const val COLUMNS = 7
private val GRID_WIDTH = 288.dp
private val GRID_HEIGHT = 260.dp
private val SCROLLBAR_GUTTER = 12.dp
