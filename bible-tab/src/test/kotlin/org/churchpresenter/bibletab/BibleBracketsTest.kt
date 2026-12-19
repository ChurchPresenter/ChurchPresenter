@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.Dispatchers
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.core.models.bible.unbracket
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BracketMarkupFeature
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class BibleBracketsTest {

    private val dirs = mutableListOf<File>()
    private val vms = mutableListOf<BibleViewModel>()
    private val italic = SpanStyle(fontStyle = FontStyle.Italic)
    private val longVerse = (1..60).joinToString(" ") { if (it == 14) "[word14]" else "word$it" }

    @AfterTest
    fun tearDown() {
        BracketMarkupFeature.italic = false
        vms.forEach { it.dispose() }
        dirs.forEach { it.deleteRecursively() }
    }

    private fun viewModel(italicBrackets: Boolean): BibleViewModel {
        val dir = Files.createTempDirectory("cp-brackets").toFile().also { dirs += it }
        SpbFixture.spbFile(
            dir,
            name = "test.spb",
            content = SpbFixture.buildContent(
                title = "Bracket Bible",
                books = listOf(SpbFixture.Book(1, "Genesis", 1)),
                verses = listOf(
                    SpbFixture.Verse(1, 1, 1, "and [she said] her son"),
                    SpbFixture.Verse(1, 1, 2, longVerse),
                ),
            ),
        )
        val vm = BibleViewModel(
            AppSettings().withBibleEverywhere(
                BibleSettings(
                    storageDirectory = dir.absolutePath,
                    primaryBible = "test.spb",
                    splitLongVerses = true,
                    italicBrackets = italicBrackets,
                ),
            ),
            dispatcher = Dispatchers.Unconfined,
            ioDispatcher = Dispatchers.Unconfined,
        ).also { vms += it }
        val deadline = System.currentTimeMillis() + 5_000
        while (!(vm.isFullyLoaded && vm.verses.value.isNotEmpty())) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("timed out")
            Thread.yield()
        }
        return vm
    }

    private fun BibleViewModel.search(query: String): List<String> {
        updateSearchQuery(query)
        performSearch()
        val deadline = System.currentTimeMillis() + 5_000
        while (!isSearchMode.value) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("timed out")
            Thread.yield()
        }
        return searchResults.value.map { it.verseText }
    }

    @Test
    fun `with italics on a phrase is found across a bracket`() {
        BracketMarkupFeature.italic = true
        val vm = viewModel(italicBrackets = true)

        assertEquals(listOf("Genesis 1:1 and [she said] her son"), vm.search("said her"))
        assertEquals(listOf("Genesis 1:1 and [she said] her son"), vm.search("and she"))
    }

    @Test
    fun `with italics off a bracket still breaks the phrase`() {
        val vm = viewModel(italicBrackets = false)

        assertEquals(emptyList(), vm.search("said her"))
    }

    @Test
    fun `the live page is marked when the output shows it without brackets`() {
        val vm = viewModel(italicBrackets = true)
        val pages = splitIntoPages(longVerse, 2)
        val shown = unbracket(pages[0]).first

        val mark = vm.liveVerseSplitMark(
            SelectedVerse(bookName = "Genesis", chapter = 1, verseNumber = 2, verseText = shown),
        )

        assertTrue('[' in pages[0])
        assertEquals(0, assertNotNull(mark).livePage)
    }

    @Test
    fun `a verse is never broken inside brackets`() {
        val text = (1..20).joinToString(" ") { "w$it" }.replace("w9 w10 w11 w12", "[w9 w10 w11 w12]")

        val breaks = versePageBreaks(text, 2)

        val open = text.indexOf('[')
        val close = text.indexOf(']')
        assertTrue(breaks.none { it in open..close }, "broke at $breaks inside $open..$close")
        assertTrue(splitIntoPages(text, 2).all { unbracket(it).second.size == bracketCount(it) })
    }

    private fun bracketCount(text: String) = text.count { it == '[' }

    @Test
    fun `a verse row loses its brackets and keeps its other styles`() {
        val dim = SpanStyle(color = Color.Gray)
        val row = buildAnnotatedString {
            append("1 ")
            withStyle(dim) { append("God [is] love") }
        }

        val shown = row.withItalicBrackets()

        assertEquals("1 God is love", shown.text)
        val dimmed = shown.spanStyles.filter { it.item == dim }.flatMap { it.start until it.end }.toSet()
        assertEquals((2 until 13).toSet(), dimmed, "the dimming stays on every letter it was on")
        assertEquals(listOf(6 to 8), shown.spanStyles.filter { it.item == italic }.map { it.start to it.end })
    }

    @Test
    fun `a row without brackets is returned as it is`() {
        val row = AnnotatedString("1 God is love")

        assertSame(row, row.withItalicBrackets())
    }

    @Test
    fun `a search result is highlighted across a bracket and italic inside it`() = runComposeUiTest {
        var shown = AnnotatedString("")
        setContent { shown = italicHighlightedText("and [she said] her son", "said her") }
        waitForIdle()

        assertEquals("and she said her son", shown.text)
        assertTrue(shown.spanStyles.any { it.item == italic && it.start == 4 && it.end == 12 })
        assertTrue(shown.spanStyles.any { it.item != italic && it.start == 8 && it.end == 16 })
    }
}
