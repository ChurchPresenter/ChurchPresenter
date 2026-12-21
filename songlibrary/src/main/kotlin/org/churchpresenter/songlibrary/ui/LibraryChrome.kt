package org.churchpresenter.songlibrary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import org.churchpresenter.core.models.songs.SongField
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.field.SearchField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.selection.Checkbox
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_add
import org.churchpresenter.icons.generated.resources.ic_edit
import org.churchpresenter.songlibrary.DEFAULT_HIDDEN_COLUMNS
import org.churchpresenter.songlibrary.SongLibraryState
import org.churchpresenter.songlibrary.generated.resources.Res
import org.churchpresenter.songlibrary.generated.resources.all_song_books
import org.churchpresenter.songlibrary.generated.resources.batch_edit_menu
import org.churchpresenter.songlibrary.generated.resources.clear
import org.churchpresenter.songlibrary.generated.resources.clear_search
import org.churchpresenter.songlibrary.generated.resources.column_duration
import org.churchpresenter.songlibrary.generated.resources.column_order
import org.churchpresenter.songlibrary.generated.resources.columns
import org.churchpresenter.songlibrary.generated.resources.columns_always
import org.churchpresenter.songlibrary.generated.resources.columns_show_all
import org.churchpresenter.songlibrary.generated.resources.delete
import org.churchpresenter.songlibrary.generated.resources.done
import org.churchpresenter.songlibrary.generated.resources.loading
import org.churchpresenter.songlibrary.generated.resources.new_song
import org.churchpresenter.songlibrary.generated.resources.new_song_book_menu
import org.churchpresenter.songlibrary.generated.resources.no_song_book
import org.churchpresenter.songlibrary.generated.resources.no_song_folder
import org.churchpresenter.songlibrary.generated.resources.revert
import org.churchpresenter.songlibrary.generated.resources.save_changes
import org.churchpresenter.songlibrary.generated.resources.save_failed
import org.churchpresenter.songlibrary.generated.resources.search_placeholder
import org.churchpresenter.songlibrary.generated.resources.selected_count
import org.churchpresenter.songlibrary.generated.resources.song_count
import org.churchpresenter.songlibrary.generated.resources.subhead_counts
import org.churchpresenter.songlibrary.generated.resources.subhead_filtered
import org.churchpresenter.songlibrary.generated.resources.unsaved_changes
import org.churchpresenter.songlibrary.generated.resources.window_title
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

// The frame around the table: the header and its filters, the selection bar, the footer.

@Composable
internal fun LibraryHeader(state: SongLibraryState, io: CoroutineDispatcher, onNewBook: () -> Unit) {
    val scheme = AppTheme.colors
    Column {
        Row(
            Modifier.fillMaxWidth().padding(start = spacing16, end = spacing16, top = spacing12, bottom = spacing12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing10),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.window_title), style = LibraryType.title, color = scheme.onSurface)
                Text(subhead(state), style = LibraryType.small, color = scheme.onSurfaceVariant)
            }

            SearchField(
                query = state.view.query,
                onQueryChange = { state.view = state.view.copy(query = it) },
                placeholder = stringResource(Res.string.search_placeholder),
                clearContentDescription = stringResource(Res.string.clear_search),
                modifier = Modifier.width(236.dp).height(LibraryMetrics.toolbarControl),
                compact = true,
            )
            SongBookFilter(state, onNewBook)
            ColumnsMenu(state)
            val newSongTitle = stringResource(Res.string.new_song)
            val scope = rememberCoroutineScope()
            StandardButton(
                text = newSongTitle,
                onClick = { scope.launch { state.newSong(newSongTitle, io) } },
                icon = painterResource(IconRes.drawable.ic_add),
                // Disabled without a songs folder rather than left to fail: every path built from
                // an unset folder aims at the filesystem root, which the OS refuses.
                enabled = !state.isWriting && state.canWrite,
            )
        }
        Hairline()
    }
}

@Composable
private fun subhead(state: SongLibraryState): String =
    if (state.isLoading) {
        stringResource(Res.string.loading)
    } else if (!state.canWrite) {
        stringResource(Res.string.no_song_folder)
    } else if (state.view.isFiltered) {
        stringResource(Res.string.subhead_filtered, state.rows.size, state.songs.size)
    } else {
        stringResource(Res.string.subhead_counts, state.songs.size, state.songbooks.size)
    }

@Composable
internal fun BulkBar(state: SongLibraryState, onBatchEdit: () -> Unit, onDelete: () -> Unit) {
    val scheme = AppTheme.colors
    Column {
        Row(
            Modifier.fillMaxWidth()
                .background(scheme.primary.copy(alpha = ACCENT_SURFACE_ALPHA))
                .padding(horizontal = spacing16, vertical = spacing08),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing10),
        ) {
            Text(
                stringResource(Res.string.selected_count, state.selected.size),
                style = LibraryType.bodyStrong,
                color = scheme.primary,
            )
            Box(Modifier.width(1.dp).height(16.dp).background(scheme.primary.copy(alpha = ACCENT_BORDER_ALPHA)))
            StandardButton(
                text = stringResource(Res.string.batch_edit_menu),
                onClick = onBatchEdit,
                icon = painterResource(IconRes.drawable.ic_edit),
            )
            Spacer(Modifier.weight(1f))
            StandardButton(
                text = stringResource(Res.string.delete),
                onClick = onDelete,
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Critical,
            )
            StandardButton(
                text = stringResource(Res.string.clear),
                onClick = { state.clearSelection() },
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.primary.copy(alpha = ACCENT_BORDER_ALPHA)))
    }
}

@Composable
internal fun LibraryFooter(state: SongLibraryState, io: CoroutineDispatcher, onClose: (() -> Unit)?) {
    val scheme = AppTheme.colors
    Column {
        Hairline()
        Row(
            Modifier.fillMaxWidth().height(52.dp).background(scheme.surfaceContainer).padding(horizontal = spacing16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing12),
        ) {
            Text(
                stringResource(Res.string.song_count, state.songs.size),
                style = LibraryType.small,
                color = scheme.onSurfaceVariant,
            )
            if (state.isDirty) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing06),
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(AppTheme.colors.warning))
                    Text(
                        stringResource(Res.string.unsaved_changes, state.changedCount),
                        style = LibraryType.button,
                        color = AppTheme.colors.warning,
                    )
                }
            }
            state.lastOutcome?.errors?.firstOrNull()?.let {
                Text(
                    stringResource(Res.string.save_failed, it),
                    style = LibraryType.small,
                    color = scheme.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.weight(1f))
            val scope = rememberCoroutineScope()
            StandardButton(
                text = stringResource(Res.string.revert),
                onClick = { state.revert() },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
                enabled = state.isDirty && !state.isWriting,
            )
            StandardButton(
                text = stringResource(Res.string.save_changes),
                onClick = { scope.launch { state.save(io) } },
                enabled = state.isDirty && !state.isWriting,
            )
            if (onClose != null) {
                Box(Modifier.width(1.dp).height(20.dp).background(scheme.outlineVariant))
                StandardButton(
                    text = stringResource(Res.string.done),
                    onClick = onClose,
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }
    }
}

@Composable
private fun SongBookFilter(state: SongLibraryState, onNewBook: () -> Unit) {
    val all = stringResource(Res.string.all_song_books)
    val none = stringResource(Res.string.no_song_book)
    val newBook = stringResource(Res.string.new_song_book_menu)
    val entries = buildList {
        add(MenuEntry.Item(ALL_BOOKS_KEY, all, count = state.songs.size.toString()))
        add(MenuEntry.Item(NO_BOOK_KEY, none, count = (state.counts[""] ?: 0).toString()))
        add(MenuEntry.Divider)
        state.songbooks.forEach { book ->
            add(MenuEntry.Item(BOOK_KEY_PREFIX + book, book, count = (state.counts[book] ?: 0).toString()))
        }
        add(MenuEntry.Divider)
        add(MenuEntry.Item(NEW_BOOK_KEY, newBook))
    }
    val selected = when (val book = state.view.songbook) {
        null -> ALL_BOOKS_KEY
        "" -> NO_BOOK_KEY
        else -> BOOK_KEY_PREFIX + book
    }
    Dropdown(
        entries = entries,
        selectedKey = selected,
        onSelect = { key ->
            when (key) {
                NEW_BOOK_KEY -> onNewBook()
                ALL_BOOKS_KEY -> state.view = state.view.copy(songbook = null)
                NO_BOOK_KEY -> state.view = state.view.copy(songbook = "")
                else -> state.view = state.view.copy(songbook = key.removePrefix(BOOK_KEY_PREFIX))
            }
        },
        modifier = Modifier.width(210.dp),
    )
}

@Composable
private fun ColumnsMenu(state: SongLibraryState) {
    var open by remember { mutableStateOf(false) }
    val customized = state.hiddenColumns != DEFAULT_HIDDEN_COLUMNS || !state.showDuration || state.showOrder
    MenuAnchorBox { menuMaxHeight ->
        StandardButton(
            text = stringResource(Res.string.columns),
            onClick = { open = true },
            hierarchy = ButtonHierarchy.Secondary,
            intent = if (customized) ButtonIntent.Default else ButtonIntent.Neutral,
            icon = rememberVectorPainter(Icons.Default.ViewColumn),
        )
        if (open) {
            LibraryPopup(width = 224.dp, maxHeight = menuMaxHeight, onDismiss = { open = false }) {
                StandardButton(
                    text = stringResource(Res.string.columns_show_all),
                    onClick = { state.showAllColumns() },
                    modifier = Modifier.fillMaxWidth(),
                    hierarchy = ButtonHierarchy.Tertiary,
                )
                MenuDivider()
                // In the grid's own order: the number, then the title, then the rest.
                val (number, rest) = state.availableColumns.partition { it == SongField.NUMBER }
                number.forEach { ColumnToggle(state, it) }
                // The title is always shown: a row identified only by its number is unreadable.
                Checkbox(
                    checked = true,
                    onCheckedChange = {},
                    label = columnLabel(SongField.TITLE),
                    modifier = Modifier.fillMaxWidth(),
                    trailing = stringResource(Res.string.columns_always),
                    compact = true,
                    enabled = false,
                )
                rest.forEach { ColumnToggle(state, it) }
                Checkbox(
                    checked = state.showDuration,
                    onCheckedChange = { state.toggleDuration() },
                    label = stringResource(Res.string.column_duration),
                    modifier = Modifier.fillMaxWidth(),
                    compact = true,
                )
                Checkbox(
                    checked = state.showOrder,
                    onCheckedChange = { state.toggleOrder() },
                    label = stringResource(Res.string.column_order),
                    modifier = Modifier.fillMaxWidth(),
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun ColumnToggle(state: SongLibraryState, field: SongField) {
    Checkbox(
        checked = field !in state.hiddenColumns,
        onCheckedChange = { state.toggleColumn(field) },
        label = columnLabel(field),
        modifier = Modifier.fillMaxWidth(),
        compact = true,
    )
}

private const val ALL_BOOKS_KEY = "all"
