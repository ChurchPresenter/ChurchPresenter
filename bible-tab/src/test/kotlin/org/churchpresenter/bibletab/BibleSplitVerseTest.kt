package org.churchpresenter.bibletab

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Issue #1210: two translations that split a verse differently, picked from either side.
 *
 * The modules are the reporter's two test files in shape: both carry the codes of Acts 19:40 and
 * 19:41, the Ukrainian prints both as 40 and the English as 40 and 41. Revelation 12:18 and 13:1 share
 * one code in the Ukrainian, so a passage there runs across two chapters.
 */
class BibleSplitVerseTest {

    private lateinit var dir: File

    @BeforeTest
    fun createDir() {
        dir = Files.createTempDirectory("cp-bible-split-verse").toFile()
        write(
            "ua.spb",
            "Test UA",
            """
            B044C019V039 | 44 | 19 | 39 | UA-39
            B044C019V040 | 44 | 19 | 40 | UA-A
            B044C019V041 | 44 | 19 | 40 | UA-B
            B066C012V017 | 66 | 12 | 17 | UA-12:17
            B066C013V001 | 66 | 12 | 18 | UA-12:18
            B066C013V001 | 66 | 13 | 1 | UA-13:1
            """,
        )
        write(
            "en.spb",
            "Test EN",
            """
            B044C019V039 | 44 | 19 | 39 | EN-39
            B044C019V040 | 44 | 19 | 40 | EN-A
            B044C019V041 | 44 | 19 | 41 | EN-B
            B066C012V017 | 66 | 12 | 17 | EN-12:17
            B066C013V001 | 66 | 13 | 1 | EN-13:1
            """,
        )
    }

    @AfterTest
    fun deleteDir() {
        dir.deleteRecursively()
    }

    private fun write(name: String, title: String, rows: String) {
        File(dir, name).writeText(
            "##Title: $title\n44 Acts 19\n66 Revelation 13\n-----\n" + rows.trimIndent().replace(" | ", "\t") + "\n",
            Charsets.UTF_8,
        )
    }

    private fun awaitUntil(what: String, condition: () -> Boolean) {
        try {
            runBlocking { withTimeout(5_000) { while (!condition()) yield() } }
        } catch (_: TimeoutCancellationException) {
            throw AssertionError("timed out waiting for $what")
        }
    }

    /** A model with [first] then [second], open at Acts 19. */
    private fun viewModel(first: String, second: String): BibleViewModel {
        val model = BibleViewModel(
            AppSettings(
                bibleSettings = BibleSettings(
                    storageDirectory = dir.absolutePath,
                    primaryBible = first,
                    secondaryBible = second,
                ),
            ),
        )
        awaitUntil("load") { model.books.value.isNotEmpty() && model.isFullyLoaded }
        val token = model.verseSelectionToken.value
        model.loadChapter(0, 19)
        awaitUntil("chapter") { model.verseSelectionToken.value > token }
        return model
    }

    /** Selects the verse printed as [number] in the open chapter. */
    private fun BibleViewModel.pick(number: Int) {
        selectVerse(verses.value.indexOfFirst { verseNumberOf(it) == number })
    }

    private val SelectedVerse.reference get() = "$chapter:" + verseRange.ifEmpty { verseNumber.toString() }

    @Test
    fun `the Ukrainian 19-40 brings both English verses under their own reference`() {
        val vm = viewModel("ua.spb", "en.spb")
        vm.pick(40)

        val (ukrainian, english) = vm.getSelectedVerses()
        assertEquals("UA-A UA-B", ukrainian.verseText)
        assertEquals("EN-A EN-B", english.verseText)
        assertEquals("19:40-41", english.reference)
    }

    @Test
    fun `each English verse brings its own part of the Ukrainian 19-40`() {
        val vm = viewModel("en.spb", "ua.spb")

        vm.pick(40)
        assertEquals(listOf("EN-A", "UA-A"), vm.getSelectedVerses().map { it.verseText })
        assertEquals("19:40", vm.getSelectedVerses()[1].reference)

        vm.pick(41)
        assertEquals(listOf("EN-B", "UA-B"), vm.getSelectedVerses().map { it.verseText })
        assertEquals("19:40", vm.getSelectedVerses()[1].reference)
    }

    @Test
    fun `a verse numbered alike in both is matched one to one`() {
        val vm = viewModel("ua.spb", "en.spb")
        vm.pick(39)

        assertEquals(listOf("UA-39", "EN-39"), vm.getSelectedVerses().map { it.verseText })
        assertEquals("19:39", vm.getSelectedVerses()[1].reference)
    }

    @Test
    fun `the verse looked ahead to is matched whole too`() {
        val vm = viewModel("ua.spb", "en.spb")
        vm.pick(39)

        assertEquals(listOf("UA-A UA-B", "EN-A EN-B"), vm.getNextVerses().map { it.verseText })
    }

    @Test
    fun `both English verses selected bring the Ukrainian verse once`() {
        val vm = viewModel("en.spb", "ua.spb")
        vm.pick(40)
        vm.shiftClickVerse(vm.verses.value.indexOfFirst { verseNumberOf(it) == 41 })

        val (english, ukrainian) = vm.getSelectedVerses()
        assertEquals("19:40-41", english.reference)
        assertEquals("UA-A UA-B", ukrainian.verseText)
        assertEquals("19:40", ukrainian.reference)
    }

    @Test
    fun `swapping what is on air reads it again from the other side`() {
        val vm = viewModel("ua.spb", "en.spb")
        val onAir = listOf(
            SelectedVerse(
                translationFileName = "en.spb",
                bookName = "Acts",
                chapter = 19,
                verseNumber = 41,
                verseText = "EN-B",
                bookId = 44,
            ),
        )

        val read = runBlocking { vm.versesOnAirInStackOrder(onAir) }

        assertEquals(listOf("UA-B", "EN-B"), read.map { it.verseText })
        assertEquals(listOf("19:40", "19:41"), read.map { it.reference })
    }

    @Test
    fun `a translation without the verse on air drops out of it`() {
        val vm = viewModel("ua.spb", "en.spb")
        val onAir = listOf(
            SelectedVerse(
                translationFileName = "ua.spb",
                bookName = "Revelation",
                chapter = 12,
                verseNumber = 17,
                verseText = "UA-12:17",
                bookId = 66,
            ),
        )
        File(dir, "en.spb").writeText("##Title: Test EN\n66 Revelation 13\n-----\nB066C013V001\t66\t13\t1\tEN-13:1\n")
        val only = viewModel("ua.spb", "en.spb")

        fun read(model: BibleViewModel) = runBlocking { model.versesOnAirInStackOrder(onAir) }.map { it.verseText }

        assertEquals(listOf("UA-12:17", "EN-12:17"), read(vm))
        assertEquals(listOf("UA-12:17"), read(only))
    }

    @Test
    fun `a passage on air that runs into the next chapter is read again whole`() {
        val vm = viewModel("en.spb", "ua.spb")
        val onAir = listOf(
            SelectedVerse(
                translationFileName = "ua.spb",
                bookName = "Revelation",
                chapter = 12,
                verseNumber = 18,
                verseText = "UA-12:18 UA-13:1",
                verseRange = "18-13:1",
                bookId = 66,
            ),
        )

        val read = runBlocking { vm.versesOnAirInStackOrder(onAir) }

        assertEquals(listOf("EN-13:1", "UA-12:18 UA-13:1"), read.map { it.verseText })
        assertEquals(listOf("13:1", "12:18-13:1"), read.map { it.reference })
    }
}
