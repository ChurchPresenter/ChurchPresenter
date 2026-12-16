package org.churchpresenter.bibletab

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.PanelLayout
import org.churchpresenter.settings.showBibleTranslationAt

/**
 * A double-click in the live panel, which puts the verse on screen -- offered only while the display
 * is taken off, since on screen a single click already goes out and a double handler would delay it.
 */
internal fun BibleTabScope.liveDoubleClick(viewModel: BibleViewModel): ((Int) -> Unit)? =
    if (displayOff) { verseNum -> liveVerseClicked(viewModel, verseNum, goLive = true) } else null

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

/** The "Left off" note for the verse header, or null while the setting keeps it hidden. */
internal fun BibleTabScope.leftOffNote(): BibleLeftOffNote? {
    val bible = appSettings.bibleSettings
    if (!bible.showLeftOffNote) return null
    return BibleLeftOffNote(
        text = bible.leftOffNote,
        onSave = { text -> onSettingsChange { it.copy(bibleSettings = it.bibleSettings.copy(leftOffNote = text)) } },
        onFocusChanged = { ui.leftOffFocused = it },
        onDone = { focusRequester.requestFocus() },
    )
}

/** Saves where the tab's columns sit and which are popped out. */
internal fun BibleTabScope.saveBibleDockLayout(layout: PanelLayout) = onSettingsChange { s ->
    s.copy(bibleLayout = layout)
}

/**
 * What dragging a verse of the filtered list carries to the schedule; null when the tab cannot add
 * to it, which leaves the rows undraggable.
 */
internal fun BibleTabScope.verseDragRow(viewModel: BibleViewModel): ((Int) -> ScheduleItem?)? =
    if (onAddToSchedule == null) {
        null
    } else {
        { index -> filteredVerses.getOrNull(index)?.let { viewModel.scheduleRowFor(verses.indexOf(it)) } }
    }

/** Runs [action] with the index in the whole chapter of the filtered list's verse at [index], if there is one. */
internal fun BibleTabScope.withVerseIndex(index: Int, action: (Int) -> Unit) {
    filteredVerses.getOrNull(index)?.let { verse ->
        val realIndex = verses.indexOf(verse)
        if (realIndex >= 0) action(realIndex)
    }
}
