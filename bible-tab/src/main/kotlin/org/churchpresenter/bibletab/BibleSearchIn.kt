package org.churchpresenter.bibletab

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.bible.bibleDisplayNames
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.SEARCH_ALL_TRANSLATIONS
import org.churchpresenter.sharedui.utils.bibleFilesIn
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_search_all_bibles
import org.churchpresenter.strings.generated.resources.bible_search_in
import org.churchpresenter.strings.generated.resources.bible_search_in_primary
import org.churchpresenter.strings.generated.resources.bible_search_scope_in_translation
import org.jetbrains.compose.resources.stringResource

/**
 * What Search in offers, read off the event thread: All Bibles, the primary, then every other
 * installed translation. Empty until the folder has been read, while Search in is off in Settings,
 * and when one translation or none is installed: there is nothing to choose.
 */
@Composable
internal fun rememberSearchInOptions(settings: BibleSettings): List<SearchInOption> {
    val directory = settings.storageDirectory
    val primaryFile = settings.translationList().firstOrNull()?.fileName.orEmpty()
    val customNames = settings.translationList()
        .associate { it.fileName to it.customName.trim() }
        .filterValues { it.isNotBlank() }
    val options by produceState(emptyList(), directory, primaryFile, customNames) {
        value = withContext(Dispatchers.IO) {
            val files = bibleFilesIn(directory)
            if (files.size < 2) return@withContext emptyList()
            val names = bibleDisplayNames(directory, files, customNames)
            listOf(
                SearchInOption(SEARCH_ALL_TRANSLATIONS, ""),
                SearchInOption("", names.getOrDefault(primaryFile, primaryFile)),
            ) + files.filter { it != primaryFile }.map { SearchInOption(it, names.getOrDefault(it, it)) }
        }
    }
    return if (settings.searchInEnabled) options else emptyList()
}

/**
 * The Search in picker beside Scope. [selectedFile] is the saved choice; one no longer installed
 * shows as the primary, which is what the search then uses.
 */
@Composable
internal fun SearchInDropdown(
    options: List<SearchInOption>,
    selectedFile: String,
    /** The file name picked, "" for the primary. */
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = options.firstOrNull { it.fileName == selectedFile }?.fileName ?: ""
    val primaryName = options.firstOrNull { it.fileName.isEmpty() }?.name.orEmpty()
    val primaryLabel = stringResource(Res.string.bible_search_in_primary, primaryName)
    val allLabel = stringResource(Res.string.bible_search_all_bibles)
    Dropdown(
        entries = options.map { option ->
            val label = when (option.fileName) {
                "" -> primaryLabel
                SEARCH_ALL_TRANSLATIONS -> allLabel
                else -> option.name
            }
            MenuEntry.Item(key = option.fileName, label = label)
        },
        selectedKey = selected,
        onSelect = onSelect,
        modifier = modifier,
        label = stringResource(Res.string.bible_search_in),
    )
}

/** The Search in slot for [BibleSearchRow]; null when there is nothing to choose. */
internal fun BibleTabScope.searchInSlot(options: List<SearchInOption>): (@Composable (Modifier) -> Unit)? =
    options.takeIf { it.isNotEmpty() }?.let {
        {
                modifier ->
            SearchInDropdown(
                options = options,
                selectedFile = appSettings.bibleSettings.searchTranslationFile,
                onSelect = { file ->
                    onSettingsChange { s -> s.copy(bibleSettings = s.bibleSettings.copy(searchTranslationFile = file)) }
                    focusRequester.requestFocus()
                },
                modifier = modifier,
            )
        }
    }

/**
 * Where a search looked, for the result count and the no-match message: the book it was held to,
 * the translation it searched when that is not the primary, both, or null for the whole primary.
 */
@Composable
internal fun searchScopeLabel(scopeBook: String?, options: List<SearchInOption>, searchFile: String): String? {
    val allLabel = stringResource(Res.string.bible_search_all_bibles)
    val searchedIn = options.firstOrNull { it.fileName.isNotEmpty() && it.fileName == searchFile }
        ?.let { if (it.fileName == SEARCH_ALL_TRANSLATIONS) allLabel else it.name }
    return when {
        searchedIn == null -> scopeBook
        scopeBook == null -> searchedIn
        else -> stringResource(Res.string.bible_search_scope_in_translation, scopeBook, searchedIn)
    }
}
