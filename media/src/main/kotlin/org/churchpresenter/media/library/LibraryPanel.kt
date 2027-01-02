package org.churchpresenter.media.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.field.SearchField
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.selection.Slider
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_folder
import org.churchpresenter.icons.generated.resources.ic_layer_video
import org.churchpresenter.media.tabs.MediaTabScope
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.EmptyStateContent
import org.churchpresenter.sharedui.composables.FileDrop
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.media_library_all_types
import org.churchpresenter.strings.generated.resources.media_library_drop_hint
import org.churchpresenter.strings.generated.resources.media_library_import
import org.churchpresenter.strings.generated.resources.media_library_nothing
import org.churchpresenter.strings.generated.resources.media_library_nothing_hint
import org.churchpresenter.strings.generated.resources.media_library_nothing_match_hint
import org.churchpresenter.strings.generated.resources.media_library_search
import org.churchpresenter.strings.generated.resources.media_library_show_everything
import org.churchpresenter.strings.generated.resources.media_library_size
import org.churchpresenter.strings.generated.resources.search_clear
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MediaTabScope.LibraryPanel(
    library: MediaLibraryViewModel,
    import: MediaImport,
    selectedPath: String?,
    onScreen: String?,
    onSelect: (LibraryItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var importing by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<LibraryItem?>(null) }
    val addToImport by rememberUpdatedState { paths: List<String> ->
        import.add(paths, library.document.items.mapTo(HashSet()) { it.path }, library.document.categories)
        importing = true
    }
    DisposableEffect(state) { onDispose { state.typing = false } }
    val drop = remember { FileDrop { files -> addToImport(files.map { it.absolutePath }) } }
    Column(
        modifier.fillMaxWidth()
            .padding(start = AppTheme.spacing.xs, end = AppTheme.spacing.xs, bottom = AppTheme.spacing.xs)
            .bibleListCard()
            .dragAndDropTarget(shouldStartDragAndDrop = drop::accepts, target = drop)
            .then(
                if (drop.dragOver) {
                    Modifier.border(2.dp, AppTheme.colors.dropIndicator, AppTheme.shapes.panel)
                } else {
                    Modifier
                },
            ),
    ) {
        LibraryToolbar(library) {
            scope.launch { chooseMedia(folder = false)?.let { addToImport(it) } }
        }
        LibraryChips(library)
        LibraryGrid(library, selectedPath, onScreen, onSelect) { renaming = it }
        LibraryFooter(library)
    }
    if (importing) {
        MediaImportDialog(
            import = import,
            categories = library.document.categories,
            onChoose = { folder -> scope.launch { chooseMedia(folder)?.let { addToImport(it) } } },
            onAddAddress = { addToImport(listOf(it)) },
            onImport = {
                library.import(import.entries.map { it.item })
                import.clear()
                importing = false
            },
            onDismiss = {
                import.clear()
                importing = false
            },
        )
    }
    renaming?.let { item ->
        RenameDialog(item.nameWithoutEnding(), onDismiss = { renaming = null }, ending = item.ending()) {
            library.rename(item.path, it)
        }
    }
}

@Composable
private fun MediaTabScope.LibraryToolbar(library: MediaLibraryViewModel, onImport: () -> Unit) {
    val types = listOf(Constants.MEDIA_TYPE_LOCAL, Constants.MEDIA_TYPE_AUDIO, Constants.MEDIA_TYPE_URL)
    Row(
        Modifier.fillMaxWidth().padding(start = AppTheme.spacing.l, end = AppTheme.spacing.l, top = AppTheme.spacing.l),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchField(
            query = library.browsing.query,
            onQueryChange = { library.browsing.query = it },
            placeholder = stringResource(Res.string.media_library_search),
            clearContentDescription = stringResource(Res.string.search_clear),
            modifier = Modifier.weight(1f).onFocusChanged { state.typing = it.hasFocus },
        )
        Dropdown(
            entries = listOf(MenuEntry.Item(ANY_TYPE, stringResource(Res.string.media_library_all_types))) +
                types.map { MenuEntry.Item(it, mediaTypeLabel(it)) },
            selectedKey = library.browsing.type ?: ANY_TYPE,
            onSelect = { key -> library.browsing.type = key.takeIf { it != ANY_TYPE } },
            modifier = Modifier.width(150.dp),
        )
        StandardButton(
            text = stringResource(Res.string.media_library_import),
            icon = painterResource(IconRes.drawable.ic_folder),
            onClick = onImport,
            modifier = Modifier.guideTarget(GuideTargets.MEDIA_SELECT_FILE),
        )
    }
}

@Composable
private fun ColumnScope.LibraryGrid(
    library: MediaLibraryViewModel,
    selectedPath: String?,
    onScreen: String?,
    onSelect: (LibraryItem) -> Unit,
    onRename: (LibraryItem) -> Unit,
) {
    val items = library.browsing.visible(library.document)
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (library.ready && items.isEmpty()) {
            LibraryEmpty(library)
            return@Box
        }
        val grid = rememberLazyGridState()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(library.document.tileWidth.dp),
            state = grid,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppTheme.spacing.l,
                end = AppTheme.spacing.l,
                top = AppTheme.spacing.xxs,
                bottom = AppTheme.spacing.l,
            ),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.l),
            verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.l),
        ) {
            items(items, key = { it.path }) { item ->
                LibraryTile(
                    item = item,
                    marks = TileMarks(
                        selected = item.path == selectedPath,
                        live = item.path == onScreen,
                    ),
                    categories = library.document.categories,
                    actions = TileActions(
                        onSelect = { onSelect(item) },
                        onFavorite = { library.toggleFavorite(item.path) },
                        onCategory = { library.setCategory(setOf(item.path), it) },
                        onRename = { onRename(item) },
                        onRemove = { library.remove(item.path) },
                    ),
                )
            }
        }
        VerticalScrollbar(rememberScrollbarAdapter(grid), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
    }
}

@Composable
private fun LibraryEmpty(library: MediaLibraryViewModel) {
    val nothingAtAll = library.document.items.isEmpty()
    EmptyStateContent(
        icon = IconRes.drawable.ic_layer_video,
        neutral = !nothingAtAll,
        title = stringResource(Res.string.media_library_nothing),
        body = stringResource(
            if (nothingAtAll) {
                Res.string.media_library_nothing_hint
            } else {
                Res.string.media_library_nothing_match_hint
            },
        ),
        action = if (nothingAtAll) {
            null
        } else {
            {
                StandardButton(
                    text = stringResource(Res.string.media_library_show_everything),
                    onClick = library.browsing::showEverything,
                    hierarchy = ButtonHierarchy.Secondary,
                )
            }
        },
    )
}

@Composable
private fun LibraryFooter(library: MediaLibraryViewModel) {
    HorizontalDivider()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = AppTheme.spacing.l, vertical = AppTheme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val quiet = AppTheme.colors.onSurfaceVariant
        Text(
            text = stringResource(Res.string.media_library_drop_hint),
            style = AppTheme.typography.caption,
            color = quiet,
            modifier = Modifier.weight(1f),
        )
        Text(stringResource(Res.string.media_library_size), style = AppTheme.typography.caption, color = quiet)
        Slider(
            value = library.document.tileWidth.toDouble(),
            onValueChange = { library.setTileWidth(it.toInt()) },
            contentDescription = stringResource(Res.string.media_library_size),
            range = NumberRange(SMALLEST_TILE, LARGEST_TILE),
            modifier = Modifier.width(110.dp),
        )
    }
}

private const val ANY_TYPE = ""
private const val SMALLEST_TILE = 120.0
private const val LARGEST_TILE = 320.0
