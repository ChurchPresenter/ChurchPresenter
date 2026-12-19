@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.Dispatchers
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.settings.KeyboardShortcutSettings
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.screenshot.PinnedFonts
import org.churchpresenter.stt.STTManager
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeMode
import java.nio.file.Files

/**
 * Harness and fixtures shared by the `BibleTab` test classes.
 *
 * **Why this tab is testable at all.** `BibleTab` needs a real [BibleViewModel], which loads its
 * modules off disk. Its scope and its file reads used to be hardcoded to `Dispatchers.Main` and
 * `Dispatchers.IO`, so a test could only poll a wall clock for the load — the same shape that made
 * the Songs tests flaky under contention (issue #56). Both are now injectable, exactly as on
 * `SongsViewModel`, so passing immediate dispatchers loads the Bible *synchronously* and the tab
 * becomes ordinary Compose: build the model, compose the tab, assert on what is on screen.
 *
 * Nothing is stubbed. The `.spb` module is written with the real [SpbFixture] and read back through
 * the real load path, so a fixture cannot drift from the format the app actually parses. `BibleTab`
 * needs no host window and no `BibleOutput` — those parameters are optional and the tab renders
 * its browse/search UI without them. STT is optional too, but passing a connected [STTManager] is
 * what draws the auto-follow panel (see the `stt` parameter), and a connected manager needs no socket
 * since [STTManager.applyConnected] is the same transition its own socket callback runs.
 */

// ── Fixtures ────────────────────────────────────────────────────────────────────────────────────

/**
 * Genesis, Psalms and John, with verse text distinct enough that a search can only match one.
 *
 * Deliberately not [SpbFixture.sampleContent]: the browse columns are asserted against, so the
 * shape here is chosen to be unambiguous — Genesis 1 has three verses and Genesis 2 has one, no two
 * verses share wording, and every book has a verse in its first chapter so that selecting a book
 * always lands on something. The chapter counts are the real ones for Psalms 23 and John 3, because
 * those are the references the smart search is exercised with.
 */
val bibleFixture = SpbFixture.buildContent(
    title = "Test Bible",
    books = listOf(
        SpbFixture.Book(1, "Genesis", 2),
        SpbFixture.Book(19, "Psalms", 23),
        SpbFixture.Book(43, "John", 3),
    ),
    verses = listOf(
        SpbFixture.Verse(1, 1, 1, "In the beginning God created the heaven and the earth."),
        SpbFixture.Verse(1, 1, 2, "And the earth was without form, and void."),
        SpbFixture.Verse(1, 1, 3, "And God said, Let there be light."),
        SpbFixture.Verse(1, 2, 1, "Thus the heavens were finished."),
        SpbFixture.Verse(19, 1, 1, "Blessed is the man that walketh not in the counsel."),
        SpbFixture.Verse(19, 23, 1, "The LORD is my shepherd; I shall not want."),
        SpbFixture.Verse(43, 1, 1, "In the beginning was the Word."),
        SpbFixture.Verse(43, 3, 16, "For God so loved the world."),
    ),
)

/** File name of the optional second module — see `bibleTab`'s `secondContent`. */
const val SECOND_MODULE = "second.spb"

/**
 * A repository that knows nothing, which is what a test not about cross references should see.
 *
 * The tab now reads the dataset for every chapter it opens, to number the link chip at the end of
 * each verse — so leaving `crossReferences` unset would put the real 3 MB file behind every Bible
 * test, cost the parse once per JVM, and paint chips whose counts are whatever TSK says about
 * Genesis 1 today. `bibleTab` substitutes this instead.
 */
fun noCrossReferences() = CrossReferenceRepository { """{"v":1,"r":{}}""".toByteArray() }

// ── Harness ─────────────────────────────────────────────────────────────────────────────────────

/** What the tab reported back, so a test asserts on the choice rather than on a stub. */
class BibleReports {
    val selectedVerses = mutableListOf<List<SelectedVerse>>()
    val scheduled = mutableListOf<String>()
    val presenting = mutableListOf<Presenting>()
    var settingsChanges = 0

    /** The paths the damaged-verses banner's Fix now asked the app to open the Bible editor on. */
    val fixedPaths = mutableListOf<String>()

    /**
     * The settings the tab's most recent change would produce.
     *
     * The tab never holds settings — it hands the host a transform — so the harness applies that
     * transform and keeps the result, letting a test assert the intended settings rather than that
     * a callback fired.
     */
    var settingsAfterChange: AppSettings? = null

    /** The most recent go-live selection, or null if the tab has sent none. */
    val live: List<SelectedVerse>? get() = selectedVerses.lastOrNull()
}

/** A view model that has read its Bibles by the time it is built. */
private fun unconfinedViewModel(settings: AppSettings): BibleViewModel =
    BibleViewModel(settings, dispatcher = Dispatchers.Unconfined, ioDispatcher = Dispatchers.Unconfined)

/** The two-translation stack a [bibleTab] with a second module is configured with. */
private fun stackOf(secondContent: String?): List<BibleTranslationSettings> {
    if (secondContent == null) return emptyList()
    return listOf(
        BibleTranslationSettings(fileName = "test.spb"),
        BibleTranslationSettings(fileName = SECOND_MODULE),
    )
}

/**
 * Writes [content] as the primary Bible into a temp folder, builds a real [BibleViewModel] over it,
 * composes `BibleTab`, and runs [block].
 *
 * `storageDirectory` is set explicitly so nothing resolves under the real `user.home`. The view
 * model uses immediate dispatchers, so the module is loaded before [block] runs.
 */
@OptIn(ExperimentalTestApi::class)
fun bibleTab(
    content: String = bibleFixture,
    /**
     * A second module, written alongside the first and configured as the secondary translation.
     *
     * Needed by anything exercising a translation change — the swap button does nothing with one
     * module configured. Give it wording that differs from [content] so a test can tell which
     * module the tab is reading from.
     */
    secondContent: String? = null,
    /**
     * Extra modules written into the folder, by file name.
     *
     * A test that names translations through [settings] has to write them, or the tab reports them
     * as translations that could not be read — which is correct, and is exactly what
     * `BibleTabLoadErrorTest` drives on purpose, so a test about something else must not trip it by
     * accident. The content does not matter to those tests, so it defaults to the shared fixture.
     */
    extraModules: List<String> = emptyList(),
    /**
     * Further modules written into the folder with their own text, by file name. Unlike
     * [extraModules] each says something different, so a search can tell them apart -- what
     * Search in is tested with.
     */
    modules: Map<String, String> = emptyMap(),
    settings: (AppSettings) -> AppSettings = { it },
    /**
     * Passed to the tab as its [STTManager] when non-null.
     *
     * The auto-follow panel is drawn only when the Bible engine is enabled in settings AND an STT
     * connection is up, so a test that wants it passes a manager with `applyConnected()` already
     * called. Left null everywhere else, which is how the tab looks at first launch.
     */
    stt: STTManager? = null,
    /**
     * Passed as the tab's [BibleOutput] when non-null.
     *
     * Going live releases Bible Hold on it, which is the only reason a test needs one.
     */
    presenter: BibleOutput? = null,
    /**
     * Passed as the tab's [BibleVerseStatistics] when non-null.
     *
     * It resolves `~/.churchpresenter` at construction, so a test that passes one must isolate
     * `user.home` first — see [bibleTabWithStatistics].
     */
    statistics: BibleVerseStatistics? = null,
    /** The app's went-live hook, for its telemetry. */
    onVerseWentLive: () -> Unit = {},
    /** Whether the tab is given the app's way to open the Bible editor, which puts Fix now on the banner. */
    offerFix: Boolean = false,
    /**
     * Passed as the tab's [VerseSequenceLog] when non-null.
     *
     * Its default store is under `~/.churchpresenter`, so build one over a temp file rather than
     * calling `VerseSequenceLog()`.
     */
    sequenceLog: VerseSequenceLog? = null,
    /**
     * Passed as the tab's [CrossReferenceRepository].
     *
     * Null substitutes [noCrossReferences] rather than letting the tab fall back to the shared
     * instance over the real 3 MB dataset — that would make every Bible test depend on what TSK
     * happens to say about Genesis 1. Cross-reference tests pass their own fixture.
     */
    crossReferences: CrossReferenceRepository? = null,
    /** Instance Link Controller mode: non-null makes the tab mirror every go-live to the primary. */
    onInstanceLinkSendVerse: ((SelectedVerse) -> Unit)? = null,
    onInstanceLinkSendBibleHold: ((Boolean) -> Unit)? = null,
    /**
     * Constrains the tab's width.
     *
     * The search row lays itself out from `BoxWithConstraints`, stacking into a column below 440dp
     * and sitting in one row above it, so which of the two branches a test sees is decided here.
     * Left null everywhere else, which gives the tab the whole test window — the wide branch.
     */
    width: Dp? = null,
    selectedVerseItem: ScheduleItem.BibleVerseItem? = null,
    /** When set, the schedule verse as state, so a test can hand a different verse over. */
    scheduleVerse: MutableState<ScheduleItem.BibleVerseItem?>? = null,
    /** The schedule hand-over's count; bump it to hand [selectedVerseItem] over again. */
    selectedVerseItemVersion: MutableState<Int> = mutableStateOf(0),
    /** Whether [selectedVerseItem] is handed over to go live (a double-click) rather than to open. */
    selectedVerseItemGoLive: Boolean = false,
    /** Bumped to rebuild the tab, as switching away from it and back does in the app. */
    tabVisit: MutableState<Int> = mutableStateOf(0),
    /**
     * Composes the app's own follower of the stack beside the tab (`BibleOnAirFollowsStack`), which
     * needs a [presenter]. What it sends is recorded as the tab's sends are, and shown on that output
     * as the live output's driver shows it: not while a hold is on.
     */
    followStack: Boolean = false,
    /** Whether the tab is on screen. False leaves it out of the composition, as another open tab does. */
    tabShown: MutableState<Boolean> = mutableStateOf(true),
    /** A change to the settings made from outside the tab -- a macro's; set one and it is applied once. */
    settingsEdit: MutableState<((AppSettings) -> AppSettings)?> = mutableStateOf(null),
    /** Bumped as the app does when one of its dialogs closes over the tab. */
    dialogDismissSignal: MutableState<Int> = mutableStateOf(0),
    engineStatus: BibleEngineStatus? = null,
    /** Whether the Bible is what the output is showing, as the host reports it. */
    isPresenting: Boolean = false,
    /** Null keeps the plain MaterialTheme every other test composes under; set to shoot a theme. */
    themeMode: ThemeMode? = null,
    /**
     * Whether opening the tab puts the caret in the search box, as the app does by default. Off
     * here, so a suite about the tab's own keys and clicks starts with the keyboard on the tab.
     */
    focusSearchOnOpen: Boolean = false,
    /** The app's way to the Bible settings page, from the tab with no primary Bible. */
    onOpenBibleSettings: () -> Unit = {},
    /** Whether the Bibles list is drawn beside the books, as the Bible setting says. */
    showBibleList: Boolean = false,
    block: ComposeUiTest.(vm: BibleViewModel, reports: BibleReports) -> Unit,
) {
    val dir = Files.createTempDirectory("cp-bible-tab").toFile()
    try {
        SpbFixture.spbFile(dir, content = content)
        secondContent?.let { SpbFixture.spbFile(dir, name = SECOND_MODULE, content = it) }
        extraModules.forEach { SpbFixture.spbFile(dir, name = it, content = content) }
        modules.forEach { (name, text) -> SpbFixture.spbFile(dir, name = name, content = text) }
        val initialSettings = settings(
            AppSettings(
                keyboardShortcutSettings = KeyboardShortcutSettings(focusSearchOnTabOpen = focusSearchOnOpen),
                bibleSettings = BibleSettings(
                    storageDirectory = dir.absolutePath,
                    primaryBible = "test.spb",
                    secondaryBible = if (secondContent != null) SECOND_MODULE else "",
                    translations = stackOf(secondContent),
                ),
            ),
        )
        val vm = unconfinedViewModel(initialSettings)
        val reports = BibleReports()
        runComposeUiTest {
            setContent {
                PinnedFonts {
                    // The tab holds no settings of its own — the host applies its transform and hands
                    // the result back. Doing that here rather than only recording it is what lets a
                    // test drive a settings change through to its effect on the tab: a swap, for
                    // instance, has to reach BibleViewModel.updateSettings to reload anything.
                    var appSettings by remember { mutableStateOf(initialSettings) }
                    AppSideOfTheStack(
                        vm,
                        appSettings,
                        { appSettings = it },
                        settingsEdit,
                        followStack,
                        presenter,
                        isPresenting,
                        reports,
                    )
                    ThemedForTest(themeMode) {
                        Box(modifier = width?.let { Modifier.width(it) } ?: Modifier) {
                            key(tabVisit.value) {
                                if (tabShown.value) {
                                    BibleTab(
                                        viewModel = vm,
                                        appSettings = appSettings,
                                        onOpenBibleSettings = onOpenBibleSettings,
                                        onFixDamagedVerses =
                                        if (offerFix) ({ path -> reports.fixedPaths += path }) else null,
                                        onSettingsChange = { transform ->
                                            reports.settingsChanges++
                                            val updated = transform(appSettings)
                                            reports.settingsAfterChange = updated
                                            appSettings = updated
                                        },
                                        onAddToSchedule = { book, chapter, verse, _, _, _ ->
                                            reports.scheduled += "$book $chapter:$verse"
                                        },
                                        onVerseSelected = { reports.selectedVerses += it },
                                        onPresenting = { reports.presenting += it },
                                        sttManager = stt,
                                        bibleOutput = presenter,
                                        verseStatistics = statistics,
                                        onVerseWentLive = onVerseWentLive,
                                        verseSequenceLog = sequenceLog,
                                        crossReferences = crossReferences ?: noCrossReferences(),
                                        onInstanceLinkSendVerse = onInstanceLinkSendVerse?.let { send ->
                                            {
                                                    book, chapter, verseNumber, verseText, verseRange ->
                                                send(
                                                    SelectedVerse(
                                                        bookName = book,
                                                        chapter = chapter,
                                                        verseNumber = verseNumber,
                                                        verseText = verseText,
                                                        verseRange = verseRange,
                                                    ),
                                                )
                                            }
                                        },
                                        onInstanceLinkSendBibleHold = onInstanceLinkSendBibleHold,
                                        selectedVerseItem = scheduleVerse?.value ?: selectedVerseItem,
                                        selectedVerseItemVersion = selectedVerseItemVersion.value,
                                        selectedVerseItemGoLive = selectedVerseItemGoLive,
                                        dialogDismissSignal = dialogDismissSignal.value,
                                        engineStatus = engineStatus,
                                        isPresenting = isPresenting,
                                        showBibleList = showBibleList,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            block(vm, reports)
        }
    } finally {
        dir.deleteRecursively()
    }
}

// ── Labels, as the tab renders them ─────────────────────────────────────────────────────────────

object BibleLabel {
    const val BOOK = "Book"
    const val CHAPTER = "Chapter"
    const val VERSE = "Verse"
    const val GO_LIVE = "Go Live"
    const val ADD_TO_SCHEDULE = "Add to Schedule"
    const val HISTORY = "History"
    const val CROSS_REFS = "Refs"
    const val CROSS_REFS_EMPTY = "No cross references"

    /**
     * The docked panel's close button.
     *
     * What tells a test the panel is docked: [CROSS_REFS] is now also the header toggle's own
     * label, so it is on screen whether the panel is open or not.
     */
    const val CROSS_REFS_CLOSE = "Close panel"
    const val CROSS_REFS_KEEP_OPEN = "Keep open"

    /** The header dock toggle, addressed by the name its icon carries rather than its "Refs" label. */
    const val CROSS_REFS_TOGGLE = "Cross References"
    const val OFTEN_NEXT = "Often next"
    const val CLEAR_HISTORY = "Clear"
    const val ENTIRE_BIBLE = "Entire Bible"
    const val CURRENT_BOOK = "Current Book"
    const val CONTAINS_PHRASE = "Contains Phrase"
    const val EXACT_MATCH = "Exact Match"
    const val NO_PRIMARY = "No Bible selected"
    const val SWAP = "Swap"

    /** The mic button's tooltip, which is what it offers to do next. */
    const val STT_CONNECT = "Connect"
    const val STT_DISCONNECT = "Disconnect"
    const val SEARCH = "Search"
    const val SEARCH_PLACEHOLDER = "Reference or text — e.g. John 3:16, mat 1, or a word"
}

// ── Reading and driving what was rendered ───────────────────────────────────────────────────────

// renderedText/showsExactly/showsContainingText live in TabRenderedText.kt — they are shared with
// the other tab suites in this package.

/**
 * The smart-search box.
 *
 * Addressed as the node taking typed text rather than by its caption: the placeholder is a separate
 * `Text` inside the `BasicTextField` decoration box and vanishes as soon as anything is typed.
 */
fun ComposeUiTest.bibleSearchBox() = onAllNodes(hasSetTextAction())[0]

fun ComposeUiTest.bibleSearch(query: String) {
    bibleSearchBox().performTextReplacement(query)
    waitForIdle()
}

/**
 * The action-row buttons, addressed by the content description [ActionIconButton] gives them —
 * which is the tooltip text, so the label a user would see is also the test's selector.
 */
fun ComposeUiTest.actionButton(label: String) = onNodeWithContentDescription(label)

fun ComposeUiTest.hasActionButton(label: String): Boolean =
    onAllNodesWithContentDescription(label)
        .fetchSemanticsNodes(atLeastOneRootRequired = false)
        .isNotEmpty()

@Composable
private fun ThemedForTest(themeMode: ThemeMode?, content: @Composable () -> Unit) {
    if (themeMode == null) {
        MaterialTheme(content = content)
    } else {
        ChurchPresenterTheme(themeMode = themeMode, content = content)
    }
}

/** What the app composes beside the tab: a settings change from outside it, and the follower of the stack. */
@Composable
private fun AppSideOfTheStack(
    vm: BibleViewModel,
    appSettings: AppSettings,
    setSettings: (AppSettings) -> Unit,
    settingsEdit: MutableState<((AppSettings) -> AppSettings)?>,
    followStack: Boolean,
    presenter: BibleOutput?,
    isPresenting: Boolean,
    reports: BibleReports,
) {
    val edit = settingsEdit.value
    LaunchedEffect(edit) {
        if (edit != null) {
            setSettings(edit(appSettings))
            settingsEdit.value = null
        }
    }
    if (followStack && presenter != null) {
        BibleOnAirFollowsStack(
            viewModel = vm,
            appSettings = appSettings,
            output = presenter,
            isPresenting = isPresenting,
            onVerseSelected = { verses ->
                reports.selectedVerses += verses
                if (!presenter.bibleHold.value) presenter.setDisplayedVerses(verses)
            },
        )
    }
}
