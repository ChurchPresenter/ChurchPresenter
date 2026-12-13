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
        modifier = modifier.guideTarget(GuideTargets.BIBLE_HISTORY),
    )
}
