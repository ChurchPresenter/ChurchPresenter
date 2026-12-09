package org.churchpresenter.bibletab

import androidx.compose.runtime.State
import org.churchpresenter.core.models.bible.SelectedVerse

/** What the tab needs of the live output: the verses on screen, and hold mode. The app's `BibleOutput`. */
interface BibleOutput {
    /** What the outputs draw -- driven by a single animation so all windows stay in sync. */
    val displayedVerses: State<List<SelectedVerse>>

    /** Hold mode: while on, a verse chosen is staged and not sent to the outputs. */
    val bibleHold: State<Boolean>

    fun setBibleHold(hold: Boolean)

    /**
     * Redraws the verses on screen as [verses] without sending anything: for the same passage in
     * another order of Bibles, which a hold has to follow although it keeps what is chosen off the
     * outputs.
     */
    fun setDisplayedVerses(verses: List<SelectedVerse>)
}
