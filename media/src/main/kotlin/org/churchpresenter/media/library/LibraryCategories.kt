@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package org.churchpresenter.media.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.hosanna.composables.chip.InputChip
import org.churchpresenter.hosanna.composables.field.Menu
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_add
import org.churchpresenter.icons.generated.resources.ic_check
import org.churchpresenter.icons.generated.resources.ic_delete
import org.churchpresenter.icons.generated.resources.ic_edit
import org.churchpresenter.media.tabs.MediaTabScope
import org.churchpresenter.sharedui.composables.ContextMenuItem
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.media_library_all
import org.churchpresenter.strings.generated.resources.media_library_chip
import org.churchpresenter.strings.generated.resources.media_library_delete
import org.churchpresenter.strings.generated.resources.media_library_delete_category
import org.churchpresenter.strings.generated.resources.media_library_favorites
import org.churchpresenter.strings.generated.resources.media_library_new_category
import org.churchpresenter.strings.generated.resources.media_library_new_category_name
import org.churchpresenter.strings.generated.resources.media_library_no_category
import org.churchpresenter.strings.generated.resources.media_library_rename
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

@Composable
internal fun MediaTabScope.LibraryChips(library: MediaLibraryViewModel) {
    val chips = listOf(
        LibraryFilter.All to stringResource(Res.string.media_library_all),
        LibraryFilter.Favorites to stringResource(Res.string.media_library_favorites),
    ) + library.document.categories.map { LibraryFilter.Category(it) to it } +
        (LibraryFilter.NoCategory to stringResource(Res.string.media_library_no_category))
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = AppTheme.spacing.l, vertical = AppTheme.spacing.m),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        chips.forEach { (filter, name) ->
            val label = stringResource(Res.string.media_library_chip, name, library.document.count(filter))
            if (filter is LibraryFilter.Category) {
                CategoryChip(library, name, label)
            } else {
                FilterChip(
                    label = label,
                    selected = library.browsing.filter == filter,
                    onSelectedChange = { library.browsing.filter = filter },
                )
            }
        }
        NewCategory { name -> library.change { it.withCategory(name) } }
    }
}

/** A category's chip: its menu opens with a right-click, and the one shown carries its delete button. */
@Composable
private fun MediaTabScope.CategoryChip(
    library: MediaLibraryViewModel,
    name: String,
    label: String,
) {
    var menuAt by remember { mutableStateOf<IntOffset?>(null) }
    var renaming by remember { mutableStateOf(false) }
    val filter = LibraryFilter.Category(name)
    val delete = {
        if (library.browsing.filter == filter) library.browsing.filter = LibraryFilter.All
        library.change { it.withoutCategory(name) }
    }
    Box(Modifier.onContextClick { menuAt = it }) {
        if (library.browsing.filter == filter) {
            InputChip(
                label = label,
                onRemove = delete,
                removeContentDescription = stringResource(Res.string.media_library_delete_category, name),
                modifier = Modifier.semantics { selected = true },
                icon = painterResource(IconRes.drawable.ic_check),
                selected = true,
            )
        } else {
            FilterChip(label = label, selected = false, onSelectedChange = { library.browsing.filter = filter })
        }
        Box(Modifier.offset { menuAt ?: IntOffset.Zero }) {
            Menu(expanded = menuAt != null, onDismiss = { menuAt = null }) {
                ContextMenuItem(
                    label = stringResource(Res.string.media_library_rename),
                    icon = painterResource(IconRes.drawable.ic_edit),
                    accent = AppTheme.colors.primary,
                    onClick = {
                        menuAt = null
                        renaming = true
                    },
                )
                ContextMenuItem(
                    label = stringResource(Res.string.media_library_delete),
                    icon = painterResource(IconRes.drawable.ic_delete),
                    accent = AppTheme.colors.primary,
                    onClick = {
                        menuAt = null
                        delete()
                    },
                    danger = true,
                )
            }
        }
    }
    if (renaming) {
        RenameDialog(
            current = name,
            onDismiss = { renaming = false },
            accepts = { wanted -> library.document.categories.none { it != name && it.equals(wanted, true) } },
        ) { library.renameCategory(name, it) }
    }
}

@Composable
private fun MediaTabScope.NewCategory(onAdd: (String) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    if (!adding) {
        StandardButton(
            text = stringResource(Res.string.media_library_new_category),
            icon = painterResource(IconRes.drawable.ic_add),
            onClick = { adding = true },
            hierarchy = ButtonHierarchy.Tertiary,
        )
        return
    }
    var name by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val close = {
        adding = false
        state.typing = false
    }
    // Clicking away cancels: in the main window Escape clears the output before a field sees it.
    var hadFocus by remember { mutableStateOf(false) }
    TextField(
        value = name,
        onValueChange = { name = it },
        placeholder = stringResource(Res.string.media_library_new_category_name),
        name = stringResource(Res.string.media_library_new_category_name),
        compact = true,
        modifier = Modifier.width(180.dp).onFocusChanged {
            state.typing = it.hasFocus
            if (hadFocus && !it.hasFocus) close()
            hadFocus = it.hasFocus
        }.onPreviewKeyEvent { event ->
            when {
                event.type != KeyEventType.KeyDown -> false
                event.key == Key.Enter || event.key == Key.NumPadEnter -> {
                    onAdd(name)
                    close()
                    true
                }
                event.key == Key.Escape -> {
                    close()
                    true
                }
                else -> false
            }
        },
        inputModifier = Modifier.focusRequester(focus),
    )
}

@Composable
internal fun MediaTabScope.RenameDialog(
    current: String,
    onDismiss: () -> Unit,
    ending: String = "",
    accepts: (String) -> Boolean = { true },
    onRename: (String) -> Unit,
) {
    var name by remember(current) { mutableStateOf(current) }
    val close = {
        state.typing = false
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(Res.string.media_library_rename)) },
        text = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    name = stringResource(Res.string.media_library_rename),
                    modifier = Modifier.weight(1f).onFocusChanged { state.typing = it.hasFocus },
                )
                if (ending.isNotEmpty()) Text(ending)
            }
        },
        confirmButton = {
            StandardButton(
                text = stringResource(Res.string.media_library_rename),
                enabled = name.isNotBlank() && accepts(name.trim()),
                onClick = {
                    onRename(name)
                    close()
                },
            )
        },
        dismissButton = {
            StandardButton(stringResource(Res.string.cancel), onClick = close, hierarchy = ButtonHierarchy.Secondary)
        },
    )
}
