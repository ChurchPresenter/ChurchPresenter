package org.churchpresenter.liveoutput

import org.churchpresenter.presenter.BibleBandClock
import org.churchpresenter.presenter.BibleBandPhase
import org.churchpresenter.sharedui.models.Presenting

/*
 * A clear fades what is on air out before taking it down, and something can go live again before it
 * is done. These keep that from showing: the words being cleared stay as they are while they fade,
 * and what goes live during the fade replaces them at once.
 */

/** Whether a clear is fading [mode] out right now. */
internal fun PresenterManager.isClearing(mode: Presenting): Boolean =
    clearDisplayRequested.value && slideContent.value == mode

/**
 * Puts the verses or section chosen meanwhile straight on the outputs, in place of the ones a clear
 * was fading out, and counts the cut so the presenters draw it without a crossfade from them.
 * Verses chosen under a hold are not on air, so the held ones stay.
 */
internal fun PresenterManager.cutOverInterruptedClear(mode: Presenting) {
    when {
        mode == Presenting.BIBLE && !bibleHold.value && selectedVerses.value != displayedVerses.value ->
            setDisplayedVerses(selectedVerses.value)
        mode == Presenting.LYRICS && lyricSection.value != displayedLyricSection.value ->
            setDisplayedLyricSection(lyricSection.value, liveSongPosition())
        else -> return
    }
    interruptedClearCutCount.intValue++
}

/** Brings back what a withdrawn clear had part faded or part played out. */
internal fun PresenterManager.restoreAfterWithdrawnClear() {
    setBibleTransitionAlpha(1f)
    setSongTransitionAlpha(1f)
    val held = BibleBandClock(BibleBandPhase.HOLD, 1f)
    if (lottieBandClock.value.phase == BibleBandPhase.EXIT) setLottieBandClock(held)
    if (titleSlideClock.value.phase == BibleBandPhase.EXIT) setTitleSlideClock(held)
}
