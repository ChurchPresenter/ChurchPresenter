package org.churchpresenter.bibletab

import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.operatorBibleSettings
import kotlin.math.roundToInt

/**
 * Showing a long verse as several pages instead of one shrunken block.
 *
 * `BiblePresenter` never cuts scripture off -- it shrinks until the whole of it fits (issue #97) --
 * so the longest verses in the Bible arrive on screen unreadably small, which is worst over a busy
 * background image. With `BibleSettings.splitLongVerses` on, a verse past
 * `BibleSettings.longVerseWordCount` words is shown as as many pages as it takes to keep each one
 * to about that many words, and the existing next/previous-verse keys step through them before
 * moving on to the next verse.
 *
 * Each break is taken at the word boundary nearest an equal share **by character count**, not by
 * word count: pages of equal word count are not pages of equal length, and the point of the setting
 * is that no page is the one that still has to shrink.
 *
 * Which page is showing is tied to one publication of the selection -- see [currentVersePage] --
 * so anything that selects something else starts from a first page on its own.
 */

/**
 * The tunable range of `BibleSettings.longVerseWordCount`, in words per page.
 *
 * The floor of 10 is for screens that want a few lines at a time: most verses then run to two or
 * three pages. The ceiling is where there is nothing left to tune: at 60 the KJV is down to 0.48%
 * split and its longest verse is 90 words.
 */
const val LONG_VERSE_WORDS_MIN = 10
const val LONG_VERSE_WORDS_MAX = 60

/** The slider's increment. Five words is finer than the measured difference between two settings. */
const val LONG_VERSE_WORDS_STEP = 5

/**
 * The stop below [LONG_VERSE_WORDS_MIN] at which splitting is off altogether.
 *
 * The setting is one slider rather than a checkbox and a slider, so "never split" has to be a
 * position on the track. It writes `BibleSettings.splitLongVerses = false` and leaves the word count
 * alone, which is what lets the operator turn splitting off and back on without losing the number
 * they had tuned.
 */
internal const val LONG_VERSE_WORDS_OFF = LONG_VERSE_WORDS_MIN - LONG_VERSE_WORDS_STEP

/**
 * Where the threshold slider's handle sits for a stored setting.
 *
 * Splitting turned off is a *position* on this slider rather than a checkbox beside it, so "off" has
 * to be expressible as a number; it is [LONG_VERSE_WORDS_OFF], one step below the usable range.
 */
internal fun longVerseSliderPosition(splitting: Boolean, wordCount: Int): Int =
    if (splitting) wordCount.coerceIn(LONG_VERSE_WORDS_MIN, LONG_VERSE_WORDS_MAX) else LONG_VERSE_WORDS_OFF

/**
 * What dropping the handle at [raw] should store: whether splitting is on, and the word count.
 *
 * At the Off stop the count returned is [currentWordCount] unchanged, so turning splitting off and
 * back on returns the operator to the threshold they had tuned rather than to the default.
 */
internal fun longVerseSliderStop(raw: Float, currentWordCount: Int): Pair<Boolean, Int> {
    val snapped = (raw / LONG_VERSE_WORDS_STEP).roundToInt() * LONG_VERSE_WORDS_STEP
    val splitting = snapped >= LONG_VERSE_WORDS_MIN
    return splitting to if (splitting) snapped.coerceAtMost(LONG_VERSE_WORDS_MAX) else currentWordCount
}

/** The first of the pages a split verse is shown as. */
internal const val VERSE_PAGE_FIRST = 0

/**
 * The page showing right now, or the first page whenever the selection has moved on since it was set.
 *
 * **The page is valid for exactly one publication of the selection.** Every path that changes what is
 * selected -- a click, a search hit, a schedule item, a chapter load, auto-follow -- ends by bumping
 * [BibleViewModel._verseSelectionToken], so any of them invalidates the page without having to know
 * this exists. Keying it to the verse instead was wrong in a way worth recording: leaving a verse on
 * a later page and *coming back* to it matched the stored key again and put the operator on that
 * page, which is what "sometimes jumps to the second part" was.
 */
internal fun BibleViewModel.currentVersePage(): Int =
    if (_versePageToken == _verseSelectionToken.value) _versePage.value else VERSE_PAGE_FIRST

/** Publishes the selection on [page]; the page holds until anything else republishes it. */
internal fun BibleViewModel.publishVersePage(page: Int) {
    _versePage.value = page
    _verseSelectionToken.value++
    _versePageToken = _verseSelectionToken.value
}

/** Whether verses are split at all -- the setting, read where it is needed rather than cached. */
internal val BibleViewModel.splitLongVersesEnabled: Boolean
    get() = appSettings.operatorBibleSettings().splitLongVerses

/** The word count a page holds at most -- likewise read where it is needed. */
internal val BibleViewModel.longVerseWordCount: Int
    get() = appSettings.operatorBibleSettings().longVerseWordCount

/** [verses] as their [page], when the settings split them; as they are otherwise. */
fun BibleViewModel.versePageOf(verses: List<SelectedVerse>, page: Int): List<SelectedVerse> =
    verses.versePage(page, splitLongVersesEnabled, longVerseWordCount)

/** The most words a page holds with these settings, or 0 when long verses are not split. */
fun BibleSettings.wordsPerVersePage(): Int =
    if (splitLongVerses) longVerseWordCount.coerceIn(LONG_VERSE_WORDS_MIN, LONG_VERSE_WORDS_MAX) else 0

/** How many pages [text] is shown as with the current settings: 1 when it is not split. */
internal fun BibleViewModel.pagesOf(text: String): Int =
    if (splitLongVersesEnabled) versePageCount(text, longVerseWordCount) else 1

/**
 * Steps the verse [text] to its next or previous page, if there is one to step to.
 *
 * False for a short verse, and at its first or last page -- which is what lets both callers treat
 * it as "no page to step to, move to another verse instead".
 */
internal fun BibleViewModel.stepVersePage(text: String, forward: Boolean): Boolean {
    val pages = pagesOf(text)
    if (pages <= 1) return false
    val target = currentVersePage() + if (forward) 1 else -1
    if (target !in 0 until pages) return false
    publishVersePage(target)
    return true
}

/**
 * Publishes the page a verse being *arrived at* should open on: its last page when the operator is
 * moving backwards into a split verse, the first otherwise. Always publishes, so it doubles as the
 * invalidation of whatever page the verse being left was on.
 */
internal fun BibleViewModel.publishLandingPage(text: String, fromBehind: Boolean) {
    publishVersePage(if (fromBehind) pagesOf(text) - 1 else VERSE_PAGE_FIRST)
}

/**
 * [this] as its [page], when the verse is long enough to split. A no-op otherwise, and a no-op for
 * every verse when the setting is off -- callers pass [enabled] rather than checking themselves.
 */
internal fun List<SelectedVerse>.versePage(
    page: Int,
    enabled: Boolean,
    wordThreshold: Int,
): List<SelectedVerse> {
    if (!enabled) return this
    val primary = firstOrNull() ?: return this
    val pages = versePageCount(primary.verseText, wordThreshold)
    if (pages <= 1) return this
    val shown = page.coerceIn(0, pages - 1)
    return map { verse -> verse.copy(verseText = splitIntoPages(verse.verseText, pages)[shown]) }
}
