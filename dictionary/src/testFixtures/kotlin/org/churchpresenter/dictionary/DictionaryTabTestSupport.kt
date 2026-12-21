@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.dictionary

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockkConstructor
import io.mockk.unmockkConstructor
import kotlinx.coroutines.CompletableDeferred
import org.churchpresenter.core.models.dictionary.StrongsEntry
import org.churchpresenter.dictionary.data.InterlinearRepository
import org.churchpresenter.dictionary.data.InterlinearVerse
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.screenshot.PinnedFonts
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeMode

/**
 * Harness and fixtures shared by the `DictionaryTab` test classes.
 *
 * The real dictionary is ~14k entries across four bundled JSON files, so these reuse
 * [DictionaryFixture] — the same miniature corpus the `DictionaryViewModel*` suites are built on.
 * That keeps every assertion about data a reader of the test can actually see, and keeps the load
 * off the critical path.
 *
 * `InterlinearRepository` is stubbed the same way [DictionaryViewModelInterlinearTest] stubs it: the
 * real one reads 4–8 MB of bundled JSON, and letting the tab pull it once per test exhausted the
 * test JVM's heap — which surfaced as `OutOfMemoryError` in whatever unrelated class happened to run
 * next, not here.
 *
 * `DictionaryViewModel.load()` is asynchronous, so the harness waits for the entries to arrive
 * before running the test body — on the entries themselves, not on a timer.
 */

// ── Harness ─────────────────────────────────────────────────────────────────────────────────────

/** What the tab reported back, so a test asserts on the choice rather than on a stub. */
class DictionaryReports {
    /** number, word, transliteration, definition — exactly what the schedule would be given. */
    val scheduled = mutableListOf<List<String>>()
    val live = mutableListOf<StrongsEntry>()
    val wordClicks = mutableListOf<String>()
    val verseClicks = mutableListOf<Triple<Int, Int, Int>>()

    /** Settings as each change the tab asked for left them. */
    val settings = mutableListOf<AppSettings>()
}

/**
 * Builds a real [DictionaryViewModel] over the fixture dictionary, composes `DictionaryTab` over it
 * once its entries have loaded, and runs [block].
 *
 * The constructor mock on `InterlinearRepository` is JVM-wide, so it is always removed again —
 * leaving it installed would leak into whatever test class runs next.
 */
@OptIn(ExperimentalTestApi::class)
fun dictionaryTab(
    /**
     * Interlinear verses per Strong's number, for the "In Scripture" section.
     *
     * Empty by default — that is the state every other suite here runs in, and it keeps the stubbed
     * repository returning nothing for every entry. Passing verses is what makes the section draw.
     */
    verses: Map<String, List<InterlinearVerse>> = emptyMap(),
    /** Resolves the verse text a row shows; null models a Bible that is not loaded. */
    getVerseText: ((bookId: Int, chapter: Int, verse: Int) -> String?)? = null,
    /** Resolves a book's name; null makes rows fall back to "Book <id>". */
    getBookName: ((bookId: Int) -> String?)? = null,
    /**
     * Which books/chapters have tagged data at all — drives the entry-*list*'s own book/chapter/
     * verse filter row (a separate control from the detail pane's "In Scripture" card filter, which
     * is driven by [verses] instead since it only ever looks at the selected entry's own verses).
     */
    booksWithGreekData: List<Int> = emptyList(),
    booksWithHebrewData: List<Int> = emptyList(),
    chaptersForBook: Map<Int, List<Int>> = emptyMap(),
    versesInChapter: Map<Pair<Int, Int>, List<Int>> = emptyMap(),
    /** Which Strong's numbers the entry-list filter should keep once a book is chosen — keyed by
     *  book id only; this harness does not model chapter/verse-level granularity. */
    strongsForBookChapter: Map<Int, Set<String>> = emptyMap(),
    withOnAddToSchedule: Boolean = true,
    withOnGoLive: Boolean = true,
    /** The number of the entry the host reports on air; none by default. */
    liveEntryNumber: String? = null,
    /** Extra Greek entries, for a test needing a shape the standing corpus does not have. */
    extraEntries: List<StrongsEntry> = emptyList(),
    width: Dp? = null,
    themeMode: ThemeMode? = null,
    /** The settings the tab is handed; null, as in previews, by default. */
    appSettings: AppSettings? = null,
    /** What the dictionary reads; the fixture corpus plus [extraEntries] by default. */
    files: FixtureFiles = DictionaryFixture.files(extraEntries),
    /**
     * Holds the interlinear pre-load back until it is completed; null lets it finish at once, the
     * state every other suite here runs in. A test completes it to watch the data arrive.
     */
    interlinearLoad: CompletableDeferred<Unit>? = null,
    block: ComposeUiTest.(vm: DictionaryViewModel, reports: DictionaryReports) -> Unit,
) {
    mockkConstructor(InterlinearRepository::class)
    coEvery { anyConstructed<InterlinearRepository>().ensureGreekLoaded() } coAnswers {
        interlinearLoad?.await() ?: Unit
    }
    coEvery { anyConstructed<InterlinearRepository>().ensureHebrewLoaded() } coAnswers {
        interlinearLoad?.await() ?: Unit
    }
    every { anyConstructed<InterlinearRepository>().getVersesForEntry(any()) } returns emptyList()
    verses.forEach { (number, forEntry) ->
        every { anyConstructed<InterlinearRepository>().getVersesForEntry(number) } returns forEntry
    }
    every { anyConstructed<InterlinearRepository>().getBooksWithGreekData() } returns booksWithGreekData
    every { anyConstructed<InterlinearRepository>().getBooksWithHebrewData() } returns booksWithHebrewData
    every { anyConstructed<InterlinearRepository>().getChaptersForBook(any()) } answers {
        chaptersForBook[firstArg()] ?: emptyList()
    }
    every { anyConstructed<InterlinearRepository>().getVersesInChapter(any(), any()) } answers {
        versesInChapter[firstArg<Int>() to secondArg<Int>()] ?: emptyList()
    }
    every { anyConstructed<InterlinearRepository>().getStrongsForBookChapter(any(), any(), any()) } answers {
        strongsForBookChapter[firstArg()] ?: emptySet()
    }
    val vm = DictionaryViewModel(files)
    val reports = DictionaryReports()
    try {
        runComposeUiTest {
            setContent {
                PinnedFonts {
                    ThemedForTest(themeMode) {
                        // The tab paints no ground of its own — in the app it sits on the window's
                        // `colorScheme.background`.
                        Surface(color = MaterialTheme.colorScheme.background) {
                            Box(modifier = width?.let { Modifier.width(it) } ?: Modifier) {
                                DictionaryTab(
                                    viewModel = vm,
                                    appSettings = appSettings,
                                    onSettingsChange = { change ->
                                        val before = reports.settings.lastOrNull() ?: appSettings ?: AppSettings()
                                        reports.settings += change(before)
                                    },
                                    onAddToSchedule = if (withOnAddToSchedule) {
                                        { number, word, transliteration, definition ->
                                            reports.scheduled += listOf(number, word, transliteration, definition)
                                        }
                                    } else {
                                        null
                                    },
                                    onGoLive = if (withOnGoLive) { { reports.live += it } } else null,
                                    liveEntryNumber = liveEntryNumber,
                                    getVerseText = getVerseText,
                                    getBookName = getBookName,
                                    onWordClick = { reports.wordClicks += it },
                                    onVerseClick = { book, chapter, verse ->
                                        reports.verseClicks += Triple(book, chapter, verse)
                                    },
                                )
                            }
                        }
                    }
                }
            }
            // The tab kicks off the load itself; wait for the entries rather than for a duration.
            waitUntil("the dictionary to load") { vm.entries.isNotEmpty() }
            block(vm, reports)
        }
    } finally {
        runCatching { vm.dispose() }
        unmockkConstructor(InterlinearRepository::class)
    }
}

@Composable
private fun ThemedForTest(themeMode: ThemeMode?, content: @Composable () -> Unit) {
    if (themeMode == null) {
        MaterialTheme(content = content)
    } else {
        ChurchPresenterTheme(themeMode = themeMode, content = content)
    }
}

// ── Labels, as the tab renders them ─────────────────────────────────────────────────────────────

object DictionaryLabel {
    const val SEARCH_HINT = "Search by number, word, or definition…"
    const val ALL = "All"
    const val HEBREW = "Hebrew"
    const val GREEK = "Greek"
    const val NO_RESULTS = "No results found"
    const val SELECT_ENTRY = "No word selected"
    const val TRANSLITERATION = "Transliteration:"
    const val PRONUNCIATION = "Pronunciation:"
    const val DEFINITION = "Definition"
    const val KJV_USAGE = "KJV Usage"
    const val BACK = "Back"
    const val FORWARD = "Forward"
    const val GO_LIVE = "Go Live"
    const val ADD_TO_SCHEDULE = "Add to Schedule"
    const val IN_SCRIPTURE = "In Scripture"
    const val NO_TAGGED_VERSES = "No tagged verses found for this entry"
    const val GO_TO_VERSE = "Go to verse"
}
