package org.churchpresenter.dictionary

import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.model.ProgressSpinnerSize
import org.churchpresenter.hosanna.composables.progress.ProgressSpinner
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.field.Dropdown
import androidx.compose.ui.focus.focusProperties
import org.churchpresenter.sharedui.utils.UsageEvent
import org.churchpresenter.sharedui.utils.UsageEvents
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.dictionary_entry_count
import org.churchpresenter.strings.generated.resources.dictionary_filter_all
import org.churchpresenter.strings.generated.resources.dictionary_filter_greek
import org.churchpresenter.strings.generated.resources.dictionary_filter_hebrew
import org.churchpresenter.strings.generated.resources.dictionary_bible_primary
import org.churchpresenter.strings.generated.resources.dictionary_bible_select
import org.churchpresenter.strings.generated.resources.dictionary_loading
import org.churchpresenter.strings.generated.resources.dictionary_no_results
import org.churchpresenter.strings.generated.resources.dictionary_search_hint
import org.churchpresenter.core.models.dictionary.StrongsEntry
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.composables.BibleListRowShape
import org.churchpresenter.sharedui.composables.bibleRowColors
import org.churchpresenter.sharedui.composables.rememberRowHover
import org.churchpresenter.sharedui.composables.rowPad
import org.churchpresenter.sharedui.composables.SearchFieldFocus
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DictionaryListPane(
    modifier: Modifier,
    viewModel: DictionaryViewModel,
    getBookName: ((bookId: Int) -> String?)?,
    searchFocus: SearchFieldFocus = remember { SearchFieldFocus() },
) {
    val results = viewModel.searchResults
    val listState = rememberLazyListState()

    LaunchedEffect(viewModel.scrollRequestToken) {
        val entry = viewModel.selectedEntry ?: return@LaunchedEffect
        val idx = results.indexOfFirst { it.number == entry.number }
        if (idx < 0) return@LaunchedEffect
        // Only scroll when the entry is off-screen — never yank a visible row to the top.
        val isVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == idx }
        if (!isVisible) listState.animateScrollToItem(idx)
    }

    Column(modifier = modifier) {
        LanguageChips(viewModel)

        // Search field — capped so it doesn't stretch edge-to-edge on a wide panel.
        DictionarySearchField(
            value = viewModel.searchQuery,
            placeholder = stringResource(Res.string.dictionary_search_hint),
            onValueChange = { viewModel.searchQuery = it },
            onClear = { viewModel.searchQuery = "" },
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(horizontal = spacing12)
                .padding(bottom = spacing08),
            focus = searchFocus,
        )

        // The Bible the verse rows quote, and the book / chapter filter for the entry list. The
        // filter is there from the start, its book picker disabled until the interlinear data has
        // loaded: a row that appeared only then would push the list down under the pointer.
        BibleSelector(viewModel)
        PassageFilterRow(viewModel, getBookName)

        ListStatus(viewModel, results.size)
        EntryList(viewModel, results, listState)
    }
}

/**
 * Language filter chips — FlowRow so a chip wraps onto a new line instead of overflowing/getting
 * clipped off the edge when the panel is narrow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageChips(viewModel: DictionaryViewModel) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing16, vertical = spacing08),
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        verticalArrangement = Arrangement.spacedBy(spacing04),
    ) {
        DictionaryLanguageFilter.entries.forEach { filter ->
            FilterChip(
                label = when (filter) {
                            DictionaryLanguageFilter.ALL -> stringResource(Res.string.dictionary_filter_all)
                            DictionaryLanguageFilter.HEBREW -> stringResource(Res.string.dictionary_filter_hebrew)
                            DictionaryLanguageFilter.GREEK -> stringResource(Res.string.dictionary_filter_greek)
                        },
                selected = viewModel.filterLanguage == filter,
                onSelectedChange = { viewModel.setLanguageFilter(filter) },
            )
        }
    }
}

/** Which installed translation the verse rows quote; offered only when there is more than the primary. */
@Composable
private fun BibleSelector(viewModel: DictionaryViewModel) {
    if (viewModel.availableDictBibles.isEmpty()) return
    val primaryBibleStr = stringResource(Res.string.dictionary_bible_primary)
    val bibleOptions = listOf("" to primaryBibleStr) + viewModel.availableDictBibles
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing12)
            .padding(bottom = spacing08),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08)
    ) {
        Dropdown(
            entries = bibleOptions.map { MenuEntry.Item(key = it.first, label = it.second) },
            selectedKey = viewModel.dictBibleFile,
            onSelect = { viewModel.setDictBible(it) },
            modifier = Modifier.weight(1f),
            label = stringResource(Res.string.dictionary_bible_select),
        )
        if (viewModel.isDictBibleLoading) {
            ProgressSpinner(size = ProgressSpinnerSize.Small)
        }
    }
}

/** Book, then chapter, then verse: each offered once the one before it narrows to more than one choice. */
@Composable
private fun PassageFilterRow(viewModel: DictionaryViewModel, getBookName: ((bookId: Int) -> String?)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing12)
            .padding(bottom = spacing08),
        horizontalArrangement = Arrangement.spacedBy(spacing08),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InScriptureBookDropdown(
            allBooksLabel = stringResource(Res.string.dictionary_filter_all),
            selectedBookId = viewModel.entryBookFilter,
            availableBooks = viewModel.entryAvailableBooks,
            getBookName = getBookName,
            onSelect = viewModel::filterEntryListByBook,
            modifier = Modifier.weight(BOOK_FILTER_WEIGHT),
            enabled = viewModel.isInterlinearDataLoaded,
        )
        if (viewModel.entryBookFilter != null && viewModel.entryAvailableChapters.size > 1) {
            InScriptureChapterDropdown(
                allChaptersLabel = stringResource(Res.string.dictionary_filter_all),
                selectedChapter = viewModel.entryChapterFilter,
                availableChapters = viewModel.entryAvailableChapters,
                onSelect = viewModel::filterEntryListByChapter,
                modifier = Modifier.weight(1f),
            )
        }
        if (viewModel.entryChapterFilter != null && viewModel.entryAvailableVerses.size > 1) {
            InScriptureVerseDropdown(
                allVersesLabel = stringResource(Res.string.dictionary_filter_all),
                selectedVerse = viewModel.entryVerseFilter,
                availableVerses = viewModel.entryAvailableVerses,
                onSelect = viewModel::filterEntryListByVerse,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** "Loading…" while the entries load, then how many the list shows. */
@Composable
private fun ListStatus(viewModel: DictionaryViewModel, count: Int) {
    if (viewModel.isLoading) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = spacing08),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                ProgressSpinner(size = ProgressSpinnerSize.Small)
                Text(
                    text = stringResource(Res.string.dictionary_loading),
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant,
                )
            }
        }
    } else if (viewModel.entries.isNotEmpty()) {
        Text(
            text = stringResource(Res.string.dictionary_entry_count, count),
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = spacing16).padding(bottom = spacing04),
        )
    }
}

/** The entries themselves, or a notice when nothing matches. */
@Composable
private fun EntryList(viewModel: DictionaryViewModel, results: List<StrongsEntry>, listState: LazyListState) {
    val listCard = Modifier.fillMaxSize()
    if (!viewModel.isLoading && results.isEmpty()) {
        Box(
            modifier = listCard,
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(Res.string.dictionary_no_results),
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    Box(modifier = listCard) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = spacing06, top = spacing06, end = spacing10, bottom = spacing08),
            verticalArrangement = Arrangement.spacedBy(rowPad(spacing02)),
        ) {
            items(results, key = { it.number }) { entry ->
                DictionaryEntryRow(
                    entry = entry,
                    isSelected = viewModel.selectedEntry?.number == entry.number,
                    onClick = {
                        UsageEvents.record(UsageEvent.STRONGS_LOOKUP)
                        viewModel.onEntrySelected(entry)
                    },
                )
            }
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(listState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        )
    }
}

@Composable
private fun DictionaryEntryRow(
    entry: StrongsEntry,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val numberColor = if (entry.isHebrew) AppTheme.colors.hebrew else AppTheme.colors.greek
    val (hover, hovered) = rememberRowHover()
    val colors = bibleRowColors(isSelected, hovered)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BibleListRowShape)
            .background(colors.background)
            .hoverable(hover)
            // A click selects the entry and leaves the keyboard with the tab, where Enter goes live;
            // a focused row would take that Enter as another click instead.
            .focusProperties { canFocus = false }
            .rowClick(interactionSource = hover, wash = false, onClick = onClick)
            .padding(horizontal = rowPad(spacing10), vertical = rowPad(spacing08)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        // Number badge
        Panel(
            shape = AppTheme.shapes.tag,
            color = numberColor.copy(alpha = 0.12f),
            modifier = Modifier.widthIn(min = 44.dp),
        ) {
            Text(
                text = entry.number,
                style = AppTheme.typography.captionSmall,
                fontWeight = FontWeight.Bold,
                color = numberColor,
                modifier = Modifier.padding(horizontal = spacing06, vertical = spacing02),
                maxLines = 1,
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.word,
                style = AppTheme.typography.reading,
                fontWeight = FontWeight.Medium,
                color = if (isSelected) colors.ink else AppTheme.colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.transliteration,
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant,
                fontStyle = FontStyle.Italic,
                maxLines = 1,
            )
        }
    }
}

/** The book filter's share of the passage row against the chapter's and verse's 1 each: book names run long. */
private const val BOOK_FILTER_WEIGHT = 1.5f
