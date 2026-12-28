@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab.screenshot

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.bibletab.BibleLabel
import org.churchpresenter.bibletab.BibleViewModel
import org.churchpresenter.bibletab.CrossReferenceRepository
import org.churchpresenter.bibletab.ENGLISH_MODULE
import org.churchpresenter.bibletab.EngineScripture
import org.churchpresenter.bibletab.FakeBibleOutput
import org.churchpresenter.bibletab.SCOPE_CURRENT_BOOK
import org.churchpresenter.bibletab.actionButton
import org.churchpresenter.bibletab.bibleFixture
import org.churchpresenter.bibletab.bibleSearch
import org.churchpresenter.bibletab.bibleTab
import org.churchpresenter.bibletab.ctrlClickVerse
import org.churchpresenter.bibletab.cycleSearchMode
import org.churchpresenter.bibletab.followRemoteVerse
import org.churchpresenter.bibletab.onEngineScripture
import org.churchpresenter.bibletab.searchInEnglish
import org.churchpresenter.bibletab.searchInPrimary
import org.churchpresenter.bibletab.selectBook
import org.churchpresenter.bibletab.selectChapter
import org.churchpresenter.bibletab.selectVerse
import org.churchpresenter.bibletab.shiftClickVerse
import org.churchpresenter.bibletab.splitIntoPages
import org.churchpresenter.bibletab.updateSelectedModeIndex
import org.churchpresenter.bibletab.updateSelectedScopeIndex
import org.churchpresenter.bibletab.withBibleEverywhere
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.diagnostics.CrashReportSweep
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.settings.BracketMarkupFeature
import org.churchpresenter.sharedui.screenshot.bothThemes
import org.churchpresenter.sharedui.screenshot.captureTo
import org.churchpresenter.stt.STTManager
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class BibleTabScreenshotTest {

    private val managers = mutableListOf<STTManager>()

    /** The load-error state reports itself; shooting it must not leave the report behind. */
    private val sweep = CrashReportSweep()

    @BeforeTest
    fun mark() = sweep.mark()

    @AfterTest
    fun cleanUp() {
        BracketMarkupFeature.italic = false
        managers.forEach { runCatching { it.dispose() } }
        managers.clear()
        sweep.sweep()
    }

    private fun connectedStt() = STTManager().also {
        managers.add(it)
        it.applyConnected()
    }

    private fun stack(app: AppSettings, vararg fileNames: String) = app.copy(
        bibleSettings = app.bibleSettings.copy(
            translations = fileNames.map { BibleTranslationSettings(fileName = it) },
        ),
    )

    private fun ComposeUiTest.runSearch(query: String) {
        bibleSearch(query)
        actionButton(BibleLabel.SEARCH).performClick()
        waitForIdle()
    }

    private fun shoot(
        name: String,
        settings: (AppSettings) -> AppSettings = { it },
        width: Dp? = null,
        stt: STTManager? = null,
        rootIndex: Int = 0,
        crossReferences: CrossReferenceRepository? = null,
        /** Modules to write alongside the primary — see `bibleTab`'s parameter of the same name. */
        extraModules: List<String> = emptyList(),
        /** Modules with their own text -- see `bibleTab`'s parameter of the same name. */
        modules: Map<String, String> = emptyMap(),
        content: String = bibleFixture,
        /** Gives the damaged-verses banner its Fix now button, as the app does. */
        offerFix: Boolean = false,
        /** Non-null gives the tab something live to read, which is what the split mark needs. */
        presenter: (() -> FakeBibleOutput)? = null,
        isPresenting: Boolean = false,
        drive: ComposeUiTest.(BibleViewModel) -> Unit = {},
    ) = bothThemes(SECTION, name) { mode, file ->
        bibleTab(
            settings = settings, width = width, stt = stt, themeMode = mode,
            crossReferences = crossReferences, extraModules = extraModules, modules = modules,
            content = content, presenter = presenter?.invoke(), offerFix = offerFix,
            isPresenting = isPresenting,
        ) { vm, _ ->
            drive(vm)
            captureTo(file, rootIndex)
        }
    }

    /**
     * Cross-references for Genesis 1:1, as a fixture.
     *
     * The shipped dataset would work, but then the image would change whenever that file did, and
     * a reviewer could not tell a layout change from a data change.
     */
    private fun crossReferenceFixture() = CrossReferenceRepository {
        """{"v":1,"r":{"001001001":"043003016 019023001 045005008 019023001-003"}}""".toByteArray()
    }

    @Test
    fun browsing() = shoot("browsing")

    @Test
    fun `another book and chapter`() = shoot("book_john_3") { vm ->
        vm.selectBook(2)
        vm.selectChapter(3)
        waitForIdle()
    }

    @Test
    fun `a verse selected`() = shoot("verse_selected") { vm ->
        vm.selectVerse(2)
        waitForIdle()
    }

    @Test
    fun `several verses selected`() = shoot("multi_verse_selected") { vm ->
        vm.ctrlClickVerse(1)
        vm.ctrlClickVerse(2)
        waitForIdle()
    }

    @Test
    fun `a range of verses shift-selected`() = shoot("multi_verse_range") { vm ->
        vm.selectVerse(0)
        vm.shiftClickVerse(1)
        waitForIdle()
    }

    @Test
    fun `search mode reference`() = shoot("search_mode_reference") { vm ->
        vm.cycleSearchMode()
        waitForIdle()
        bibleSearch("John 3:16")
    }

    @Test
    fun `search mode text`() = shoot("search_mode_text") { vm ->
        vm.cycleSearchMode()
        vm.cycleSearchMode()
        waitForIdle()
        runSearch("shepherd")
    }

    @Test
    fun `search results`() = shoot("search_results") { runSearch("shepherd") }

    @Test
    fun `search with no matches`() = shoot("search_no_matches") { runSearch("zzzznotinthisbible") }

    @Test
    fun `a whole-word search with no matches`() = shoot("search_no_matches_whole_words") { vm ->
        runOnIdle { vm.updateSelectedModeIndex(1) }
        runSearch("shepher")
    }

    @Test
    fun `a search with no matches in the current book`() = shoot("search_no_matches_book") { vm ->
        runOnIdle { vm.updateSelectedScopeIndex(SCOPE_CURRENT_BOOK) }
        waitForIdle()
        runSearch("shepherd")
    }

    @Test
    fun `a reference in auto mode`() = shoot("search_mode_auto") { bibleSearch("John 3:16") }

    /** Search in on, looking in an English translation the stack does not hold (#1139). */
    private fun searchInEnglish(matchOnly: Boolean): (AppSettings) -> AppSettings = {
        it.copy(
            bibleSettings = it.bibleSettings.copy(
                searchInEnabled = true,
                searchTranslationFile = ENGLISH_MODULE,
                searchResultsShowMatchOnly = matchOnly,
            ),
        )
    }

    private fun ComposeUiTest.awaitSearchIn() = waitUntil(timeoutMillis = 5_000) {
        onAllNodesWithText("King James", substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `a search in another translation`() = shoot(
        "search_in_results",
        settings = searchInEnglish(matchOnly = false),
        content = searchInPrimary,
        modules = mapOf(ENGLISH_MODULE to searchInEnglish),
    ) {
        awaitSearchIn()
        runSearch("God")
    }

    @Test
    fun `a search in another translation listing only what it matched`() = shoot(
        "search_in_results_match_only",
        settings = searchInEnglish(matchOnly = true),
        content = searchInPrimary,
        modules = mapOf(ENGLISH_MODULE to searchInEnglish),
    ) {
        awaitSearchIn()
        runSearch("God")
    }

    @Test
    fun `narrow window`() = shoot("narrow_window", width = 420.dp)

    @Test
    fun `a second translation adds the swap control`() = shoot(
        "translation_swap_available",
        settings = { stack(it, "test.spb", "second.spb") },
        extraModules = listOf("second.spb"),
    )

    @Test
    fun `the translation order panel`() = shoot(
        "translation_order_panel",
        settings = { stack(it, "test.spb", "second.spb", "third.spb") },
        extraModules = listOf("second.spb", "third.spb"),
        rootIndex = 1,
    ) {
        onNodeWithText("TRANSLATION ORDER").performClick()
        waitForIdle()
    }

    @Test
    fun `split browse mode`() = shoot(
        "split_browse",
        settings = { it.copy(bibleSettings = it.bibleSettings.copy(splitBrowseMode = true)) },
    ) { vm ->
        vm.selectVerse(1)
        waitForIdle()
    }

    /**
     * Waits for the column to have resolved its rows.
     *
     * The references are read through a repository that loads off the main thread, so `waitForIdle`
     * — which waits for composition, not for that — can return with the column still showing "No
     * cross references". Shooting then photographs the empty state, and whether it does is a matter
     * of which side of a race the capture lands on.
     */
    private fun ComposeUiTest.awaitCrossReferences() =
        waitUntilAtLeastOneExists(hasText("Rom 5:8", substring = true))

    @Test
    fun `cross references`() = shoot(
        "cross_references",
        settings = { it.copy(bibleSettings = it.bibleSettings.copy(crossReferencesPanel = true)) },
        crossReferences = crossReferenceFixture(),
    ) { vm ->
        vm.selectVerse(0)
        awaitCrossReferences()
    }

    @Test
    fun `cross references pooled over a passage`() = shoot(
        "cross_references_passage",
        settings = { it.copy(bibleSettings = it.bibleSettings.copy(crossReferencesPanel = true)) },
        crossReferences = CrossReferenceRepository {
            """{"v":1,"r":{
                 "001001001":"019023001 043003016",
                 "001001002":"019023001 045005008",
                 "001001003":"019023001"
               }}""".toByteArray()
        },
    ) { _ ->
        // Read three verses in sequence, which is what turns the column into a passage view.
        for (line in listOf(
            "1. In the beginning God created the heaven and the earth.",
            "2. And the earth was without form, and void.",
            "3. And God said, Let there be light.",
        )) {
            onNodeWithText(line).performClick()
            waitForIdle()
            actionButton(BibleLabel.GO_LIVE).performClick()
            waitForIdle()
        }
    }

    @Test
    fun `cross references beside the split panel`() = shoot(
        "cross_references_split",
        settings = {
            it.copy(bibleSettings = it.bibleSettings.copy(crossReferencesPanel = true, splitBrowseMode = true))
        },
        crossReferences = crossReferenceFixture(),
    ) { vm ->
        vm.selectVerse(0)
        awaitCrossReferences()
    }

    @Test
    fun `cross reference chips`() = shoot(
        "cross_reference_chips",
        crossReferences = crossReferenceFixture(),
    ) { _ ->
        waitUntilAtLeastOneExists(hasContentDescription("Cross references: 4"))
    }

    @Test
    fun `the cross reference popover`() = shoot(
        "cross_reference_popover",
        crossReferences = crossReferenceFixture(),
        rootIndex = 1,
    ) { _ ->
        waitUntilAtLeastOneExists(hasContentDescription("Cross references: 4"))
        onNodeWithContentDescription("Cross references: 4").performClick()
        waitForIdle()
        waitUntilAtLeastOneExists(hasText("Rom 5:8", substring = true))
    }

    @Test
    fun `the right-click menu on a verse`() = shoot(
        "verse_context_menu",
        crossReferences = crossReferenceFixture(),
        rootIndex = 1,
    ) { _ ->
        waitUntilAtLeastOneExists(hasContentDescription("Cross references: 4"))
        onNodeWithText("1. In the beginning God created the heaven and the earth.").performMouseInput { rightClick() }
        waitForIdle()
    }

    @Test
    fun `a cross reference this module does not carry`() = shoot(
        "cross_references_unavailable",
        settings = { it.copy(bibleSettings = it.bibleSettings.copy(crossReferencesPanel = true)) },
        crossReferences = CrossReferenceRepository {
            """{"v":1,"r":{"001001001":"035003002 043003016"}}""".toByteArray()
        },
    ) { vm ->
        vm.selectVerse(0)
        waitUntilAtLeastOneExists(hasText("Hab 3:2"))
    }

    @Test
    fun `the cross reference panel with nothing to show`() = shoot(
        "cross_references_empty",
        settings = { it.copy(bibleSettings = it.bibleSettings.copy(crossReferencesPanel = true)) },
        crossReferences = crossReferenceFixture(),
    ) { vm ->
        vm.selectVerse(2)
        waitUntilAtLeastOneExists(hasText(BibleLabel.CROSS_REFS_EMPTY))
    }

    @Test
    fun `the detected version popover`() = shoot(
        "detected_version_popover",
        stt = connectedStt(),
        rootIndex = 1,
    ) { vm ->
        vm.onEngineScripture(
            EngineScripture(
                bookId = 43,
                chapter = 3,
                verseStart = 16,
                verseEnd = null,
                verseText = "For God so loved the world.",
                matchType = "explicit",
                detectedVersion = "NASB 48% / ESV 17% / KJV 11%",
            ),
        )
        waitForIdle()
        onNodeWithText("NASB +2").performClick()
        waitForIdle()
    }

    private fun leftOff(text: String): (AppSettings) -> AppSettings =
        { it.copy(bibleSettings = it.bibleSettings.copy(showLeftOffNote = true, leftOffNote = text)) }

    @Test
    fun `the Left off note, empty`() = shoot("left_off_empty", settings = leftOff(""))

    @Test
    fun `the Left off note filled in`() =
        shoot("left_off_note", settings = leftOff("Romans 8:17, start at heirs of God"))

    @Test
    fun `the Left off note in a narrow window`() =
        shoot("left_off_narrow", settings = leftOff("Romans 8:17"), width = 520.dp)

    @Test
    fun `auto-follow panel`() = shoot("auto_follow_panel", stt = connectedStt()) { _ ->
        // The mic button is the point of this shot and appears a recomposition after the manager
        // reports connected, so waiting for it is the difference between photographing the panel
        // and photographing the moment before it.
        waitUntilAtLeastOneExists(hasContentDescription(BibleLabel.STT_DISCONNECT))
    }

    @Test
    fun `no bible configured`() = shoot(
        "no_bible_configured",
        settings = { it.copy(bibleSettings = BibleSettings(storageDirectory = it.bibleSettings.storageDirectory)) },
    )

    /**
     * The state directly above: an empty tab, but with the reason for it named.
     *
     * Worth its own image precisely because `no_bible_configured` looks so similar — the two are
     * the same layout and a reviewer should be able to see that the difference is stated on screen.
     * `deleted.spb` is configured and never written, which is the one failure a screenshot can set
     * up without a byte-level fixture.
     */
    @Test
    fun `a translation that could not be read`() = shoot(
        "load_error",
        settings = { stack(it, "test.spb", "deleted.spb") },
    )

    // -- A translation with verse rows whose id cannot be read -------------------

    /** The Bible fixture plus Genesis 1:4 written with an id a digit short (`V04`). */
    private val damagedContent = bibleFixture.trimEnd() + "\nB001C001V04\t1\t1\t4\tAnd God saw the light.\n"

    /** The warning above the tab: it names the file and how many verses are missing. */
    @Test
    fun `damaged verses warning`() = shoot("damaged_verses_warning", content = damagedContent, offerFix = true)

    /** The same warning on a narrow tab, where its buttons have the least room. */
    @Test
    fun `damaged verses warning on a narrow tab`() =
        shoot("damaged_verses_warning_narrow", content = damagedContent, offerFix = true, width = 420.dp)

    /** Show verses opened: the affected verses are listed under the file's line. */
    @Test
    fun `damaged verses listed`() = shoot("damaged_verses_listed", content = damagedContent, offerFix = true) {
        onNodeWithText("Show verses").performClick()
        waitForIdle()
    }

    // -- A long verse shown as pages ---------------------------------------------

    /** 60 words, past the count that makes a verse worth splitting. */
    private val longVerse =
        "And the king's scribes were called at that time in the third month, that is, the month " +
            "Sivan, on the three and twentieth day thereof; and it was written according to all that " +
            "Mordecai commanded unto the Jews, and to the lieutenants, and the deputies and rulers " +
            "of the provinces which are from India unto Ethiopia, an hundred twenty and seven."

    private fun longVerseFixture() = SpbFixture.buildContent(
        title = "Test Bible",
        books = listOf(SpbFixture.Book(17, "Esther", 1)),
        verses = listOf(
            SpbFixture.Verse(17, 1, 1, "Now it came to pass in the days of Ahasuerus."),
            SpbFixture.Verse(17, 1, 2, longVerse),
            SpbFixture.Verse(17, 1, 3, "On the seventh day the heart of the king was merry."),
        ),
    )

    private fun splitting(app: AppSettings) =
        app.withBibleEverywhere(app.bibleSettings.copy(splitLongVerses = true))

    /** A presenter already showing [half], as going live with that half would leave it. */
    private fun showing(half: String) = FakeBibleOutput().apply {
        setDisplayedVerses(
            listOf(
                SelectedVerse(
                    bookName = "Esther",
                    chapter = 1,
                    verseNumber = 2,
                    verseText = half,
                    bookId = 17,
                ),
            ),
        )
    }

    @Test
    fun `the first half of a split verse is live`() = shoot(
        "split_verse_first_half",
        settings = ::splitting,
        content = longVerseFixture(),
        presenter = { showing(splitIntoPages(longVerse, 2)[0]) },
    ) { vm ->
        vm.selectVerse(1)
        waitForIdle()
    }

    @Test
    fun `the second half of a split verse is live`() = shoot(
        "split_verse_second_half",
        settings = ::splitting,
        content = longVerseFixture(),
        presenter = { showing(splitIntoPages(longVerse, 2)[1]) },
    ) { vm ->
        vm.selectVerse(1)
        waitForIdle()
    }

    @Test
    fun `the middle page of a verse split in three is live`() = shoot(
        "split_verse_middle_page",
        settings = { app ->
            app.withBibleEverywhere(app.bibleSettings.copy(splitLongVerses = true, longVerseWordCount = 25))
        },
        content = longVerseFixture(),
        presenter = { showing(splitIntoPages(longVerse, 3)[1]) },
    ) { vm ->
        vm.selectVerse(1)
        waitForIdle()
    }

    @Test
    fun `the tab follows a phone to the last page of a long verse`() = shoot(
        "split_verse_from_phone",
        settings = { app ->
            app.withBibleEverywhere(app.bibleSettings.copy(splitLongVerses = true, longVerseWordCount = 25))
        },
        content = longVerseFixture(),
        presenter = { showing(splitIntoPages(longVerse, 3)[2]) },
        isPresenting = true,
    ) { vm ->
        runOnIdle { vm.followRemoteVerse(0, chapter = 1, verseNumber = 2, verseRange = "", page = 2) }
        waitForIdle()
    }

    @Test
    fun `a long verse is unmarked while splitting is off`() = shoot(
        "split_verse_setting_off",
        content = longVerseFixture(),
        presenter = { showing(longVerse) },
    ) { vm ->
        vm.selectVerse(1)
        waitForIdle()
    }

    /** Genesis 1 as a module that marks its added words with brackets, the way the KJV prints them in italics. */
    private fun bracketedFixture() = SpbFixture.buildContent(
        title = "Test Bible",
        books = listOf(SpbFixture.Book(1, "Genesis", 1)),
        verses = listOf(
            SpbFixture.Verse(1, 1, 1, "In the beginning God created the heaven and the earth."),
            SpbFixture.Verse(
                1,
                1,
                2,
                "And the earth was without form, and void; and darkness [was] upon the face of the deep. " +
                    "And the Spirit of God moved upon the face of the waters.",
            ),
            SpbFixture.Verse(1, 1, 3, "And God said, Let there be light: and there was light."),
            SpbFixture.Verse(
                1,
                1,
                4,
                "And God saw the light, that [it was] good: and God divided the light from the darkness.",
            ),
            SpbFixture.Verse(
                1,
                1,
                5,
                "And God called the light Day, and the darkness he called Night. " +
                    "And the evening and the morning were the first day.",
            ),
        ),
    )

    private fun italicBrackets(app: AppSettings): AppSettings {
        BracketMarkupFeature.italic = true
        return app.withBibleEverywhere(app.bibleSettings.copy(italicBrackets = true))
    }

    @Test
    fun `bracketed words in italics`() = shoot(
        "italic_brackets_verses",
        settings = ::italicBrackets,
        content = bracketedFixture(),
    )

    @Test
    fun `search results with bracketed words in italics`() = shoot(
        "italic_brackets_search",
        settings = ::italicBrackets,
        content = bracketedFixture(),
    ) { runSearch("light") }

    @Test
    fun `brackets as written while italics are off`() = shoot(
        "italic_brackets_off",
        content = bracketedFixture(),
    )

    private companion object {
        const val SECTION = "bibleTab"
    }
}
