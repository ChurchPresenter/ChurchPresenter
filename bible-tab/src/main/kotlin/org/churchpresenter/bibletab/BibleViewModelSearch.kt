package org.churchpresenter.bibletab

import org.churchpresenter.settings.BracketMarkupFeature
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.bibletab.BibleViewModel.Companion.LIVE_SEARCH_DEBOUNCE_MS

fun BibleViewModel.updateSearchQuery(query: String) {
    _searchQuery.value = query
}

/** A new scope changes what Auto makes of the query (see [referenceFor]), so it is read again. */
fun BibleViewModel.updateSelectedScopeIndex(index: Int) {
    if (index == _selectedScopeIndex.value) return
    _selectedScopeIndex.value = index
    onSmartQueryChanged(_searchQuery.value)
}

fun BibleViewModel.updateSelectedModeIndex(index: Int) {
    _selectedModeIndex.value = index
}

fun BibleViewModel.updateBookSearchQuery(query: String) {
    _bookSearchQuery.value = query
    refreshFilteredLists()
}

fun BibleViewModel.updateChapterSearchQuery(query: String) {
    _chapterSearchQuery.value = query
    refreshFilteredLists()
}

fun BibleViewModel.updateVerseSearchQuery(query: String) {
    _verseSearchQuery.value = query
    refreshFilteredLists()
}

fun BibleViewModel.performSearch() = launchSearch(debounceMs = 0L)

internal fun BibleViewModel.scheduleLiveSearch() = launchSearch(debounceMs = LIVE_SEARCH_DEBOUNCE_MS)

internal fun BibleViewModel.launchSearch(debounceMs: Long) {
    val query = _searchQuery.value.trim()
    searchJob?.cancel()
    if (query.length < 2) {
        _searchResults.value = emptyList()
        _isSearchMode.value = false
        return
    }
    val bible = _primaryBible.value ?: return
    val isExactMatch = _selectedModeIndex.value == 1
    val scopeIndex = _selectedScopeIndex.value
    val bookIndex = _selectedBookIndex.value
    val searchFile = appSettings.bibleSettings.let { if (it.searchInEnabled) it.searchTranslationFile else "" }
    // A translation that marks italic words with brackets has one at any word gap: "это сие" is
    // written "[это] сие", so the gaps in the query let a bracket sit on either side.
    val acrossBrackets = appSettings.bibleSettings.italicBrackets && BracketMarkupFeature.italic
    val escaped = if (acrossBrackets) {
        query.split(WHITESPACE_RUN).joinToString("\\]?\\s+\\[?") { Regex.escape(it) }
    } else {
        Regex.escape(query)
    }

    searchJob = viewModelScope.launch {
        if (debounceMs > 0) delay(debounceMs)
        val results = withContext(ioDispatcher) {
            try {
                val pattern = if (isExactMatch) "\\b$escaped\\b" else escaped
                val searchRegex = Regex(pattern, RegexOption.IGNORE_CASE)
                // Books share their ids across translations, so the current book is the same id there.
                val scopeBookId = if (scopeIndex == SCOPE_CURRENT_BOOK) bible.getBookId(bookIndex) else null
                val found = searchBiblesFor(searchFile, bible).map { searched ->
                    searched to if (scopeBookId != null) {
                        searched.searchBible(allWords = false, searchExp = searchRegex, book = scopeBookId)
                    } else {
                        searched.searchBible(allWords = false, searchExp = searchRegex)
                    }
                }
                mergedResults(bible, found)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                // A query that does not make a valid regex (PatternSyntaxException).
                e.printStackTrace()
                emptyList()
            }
        }
        if (isActive) {
            _searchResults.value = results
            _isSearchMode.value = true
        }
    }
}

fun BibleViewModel.cycleSearchMode() {
    _searchMode.value = when (_searchMode.value) {
        BibleSearchMode.AUTO -> BibleSearchMode.REFERENCE
        BibleSearchMode.REFERENCE -> BibleSearchMode.TEXT
        BibleSearchMode.TEXT -> BibleSearchMode.AUTO
    }
    onSmartQueryChanged(_searchQuery.value)
}

private val WHITESPACE_RUN = Regex("\\s+")
