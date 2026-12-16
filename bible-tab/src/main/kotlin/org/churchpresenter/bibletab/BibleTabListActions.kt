package org.churchpresenter.bibletab

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.showBibleTranslationAt

/** The Bibles list for the browser's leading column, or null when it is off. */
internal fun BibleTabScope.bibleListColumn(
    viewModel: BibleViewModel,
    show: Boolean,
): (@Composable () -> Unit)? = if (!show) null else {
    {
        BibleVersionsColumn(
            storageDirectory = appSettings.bibleSettings.storageDirectory,
            stack = appSettings.bibleSettings.translationList(),
            onShowBible = { place, fileName, goLive -> showBibleFromList(viewModel, place, fileName, goLive) },
        )
    }
}

/**
 * Puts [fileName] in [place] of the stack from the Bibles list. The reload that follows previews it,
 * or with [goLive] puts the selected verse on screen in it -- at once when it is already there,
 * since then nothing reloads.
 */
internal fun BibleTabScope.showBibleFromList(viewModel: BibleViewModel, place: Int, fileName: String, goLive: Boolean) {
    val already = appSettings.bibleSettings.translationList().getOrNull(place)?.fileName == fileName
    if (already) {
        if (goLive) goLiveWithHistory(viewModel, source = "bible_list")
    } else {
        bibleListFollow = if (goLive) BibleListFollow.GO_LIVE else BibleListFollow.HOLD
        onSettingsChange { s -> s.showBibleTranslationAt(place, fileName) }
    }
    focusRequester.requestFocus()
}
