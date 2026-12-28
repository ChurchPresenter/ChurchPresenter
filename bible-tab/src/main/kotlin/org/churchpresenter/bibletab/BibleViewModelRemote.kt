package org.churchpresenter.bibletab

import kotlinx.coroutines.launch

/**
 * Moves the tab to a verse a remote has already put on screen, on [page] of it when it is a long one.
 *
 * Only the tab moves. What is on screen may be the phone's own text, or the whole of a verse the tab
 * would show a page of, so the selection is marked as the remote's and the tab does not send it.
 */
fun BibleViewModel.followRemoteVerse(bookIndex: Int, chapter: Int, verseNumber: Int, verseRange: String, page: Int) {
    // A new chapter under a live verse is otherwise taken for the operator browsing, and holds the output.
    if (bookIndex != _selectedBookIndex.value || chapter != _selectedChapter.value) _sequentialChapterAdvance = true
    beginVerseSelection(bookIndex, chapter)
    viewModelScope.launch {
        applyVerseSelection(bookIndex, chapter, verseNumber, verseRange, goLiveSource = null)
        publishVersePage(page)
        remoteSelectionToken = _verseSelectionToken.value
    }
}
