package org.churchpresenter.bibletab

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The Web search panel under the history, wired to the tab. */
@Composable
internal fun BibleTabScope.BibleTabWebSearch(viewModel: BibleViewModel) {
    val expanded = ui.webSearchExpanded
    BibleWebSearchPane(
        state = webSearch,
        bibleName = viewModel.primaryBible.value?.getBibleTitle().orEmpty(),
        label = viewModel::webVerseLabel,
        // Selected, not sent: the operator reads it and goes live with the usual key.
        onOpen = { verse ->
            viewModel.selectVerseByCanonicalRef(verse.book, verse.chapter, verse.verse).also { found ->
                if (found) focusRequester.requestFocus()
            }
        },
        expanded = expanded,
        onToggleExpanded = { ui.webSearchExpanded = !expanded },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            .let { if (expanded) it.height(WEB_SEARCH_HEIGHT) else it },
    )
}

private val WEB_SEARCH_HEIGHT = 300.dp
