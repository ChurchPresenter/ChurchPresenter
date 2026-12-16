package org.churchpresenter.bibletab

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget

/*
 * The Bible tab's Web search and History panels, each a dock panel of its own, wired to the tab.
 */

@Composable
internal fun BibleTabScope.BibleTabWebSearch(viewModel: BibleViewModel, modifier: Modifier) {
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
        onClose = { hideBiblePanel(BIBLE_DOCK_WEB_SEARCH) },
        modifier = modifier,
    )
}

@Composable
internal fun BibleTabScope.BibleTabHistory(viewModel: BibleViewModel, modifier: Modifier) {
    BibleHistoryPanel(
        entries = viewModel.history,
        selectedIndex = selectedHistoryIdx,
        onClear = { viewModel.clearHistory() },
        onEntryClick = { idx ->
            selectedHistoryIdx = idx
            viewModel.history.getOrNull(idx)?.let {
                viewModel.selectVerseByDetails(it.bookName, it.chapter, it.verseNumber, it.verseRange)
            }
            focusRequester.requestFocus()
        },
        onEntryDoubleClick = { idx ->
            selectedHistoryIdx = idx
            viewModel.history.getOrNull(idx)?.let {
                viewModel.selectVerseByDetails(
                    it.bookName, it.chapter, it.verseNumber, it.verseRange,
                    goLiveSource = "history",
                )
            }
            focusRequester.requestFocus()
        },
        onClose = { hideBiblePanel(BIBLE_DOCK_HISTORY) },
        modifier = modifier.guideTarget(GuideTargets.BIBLE_HISTORY),
    )
}

/** Takes the panel [id] off the tab; Settings > System > Column layout brings it back. */
internal fun BibleTabScope.hideBiblePanel(id: String) {
    onSettingsChange { s -> s.copy(bibleLayout = s.bibleLayout.copy(hidden = s.bibleLayout.hidden + id)) }
    focusRequester.requestFocus()
}
