package org.churchpresenter.bibletab

import kotlinx.coroutines.Dispatchers
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The schedule row a drag of a verse carries onto the schedule. */
class BibleViewModelDragRowTest {

    private lateinit var dir: File
    private lateinit var vm: BibleViewModel

    @BeforeTest
    fun loadBible() {
        dir = Files.createTempDirectory("cp-bible-drag-test").toFile()
        SpbFixture.spbFile(
            dir,
            name = "test.spb",
            content = SpbFixture.buildContent(
                title = "Drag Bible",
                books = listOf(SpbFixture.Book(43, "John", 1)),
                verses = (1..5).map { SpbFixture.Verse(43, 1, it, "Verse $it.") },
            ),
        )
        vm = BibleViewModel(
            AppSettings(bibleSettings = BibleSettings(storageDirectory = dir.absolutePath, primaryBible = "test.spb")),
            dispatcher = Dispatchers.Unconfined,
            ioDispatcher = Dispatchers.Unconfined,
        )
    }

    @AfterTest
    fun cleanUp() {
        runCatching { vm.dispose() }
        dir.deleteRecursively()
    }

    @Test
    fun `a dragged verse is the row Add to Schedule makes`() {
        vm.selectVerse(1)

        val row = assertNotNull(vm.scheduleRowFor(1))

        assertEquals("John", row.bookName)
        assertEquals(1, row.chapter)
        assertEquals(2, row.verseNumber)
        assertEquals("Verse 2.", row.verseText)
        assertEquals("", row.verseRange)
        assertEquals(43, row.bookId)
    }

    @Test
    fun `dragging a verse of a run carries the whole run`() {
        vm.selectVerse(1)
        vm.shiftClickVerse(3)

        val row = assertNotNull(vm.scheduleRowFor(2))

        assertEquals(2, row.verseNumber)
        assertEquals("2-4", row.verseRange)
        assertEquals("Verse 2. Verse 3. Verse 4.", row.verseText)
    }

    @Test
    fun `dragging a verse of a selection with gaps carries only what is selected`() {
        vm.selectVerse(0)
        vm.ctrlClickVerse(2)
        vm.ctrlClickVerse(4)

        val row = assertNotNull(vm.scheduleRowFor(4))

        assertEquals("Verse 1. Verse 3. Verse 5.", row.verseText)
        assertEquals(vm.formatVerseRange(listOf(1, 3, 5)), row.verseRange)
    }

    @Test
    fun `dragging a verse outside the selection carries that verse alone and keeps the selection`() {
        vm.selectVerse(0)
        vm.shiftClickVerse(1)
        val published = vm.verseSelectionToken.value

        val row = assertNotNull(vm.scheduleRowFor(4))

        assertEquals(5, row.verseNumber)
        assertEquals("", row.verseRange)
        assertEquals("Verse 5.", row.verseText)
        assertEquals(listOf(0, 1), vm.selectedVerseIndices.sorted())
        assertEquals(published, vm.verseSelectionToken.value, "nothing is republished to the output")
    }

    @Test
    fun `each drag is a new row`() {
        assertNotEquals(vm.scheduleRowFor(0)?.id, vm.scheduleRowFor(0)?.id)
    }

    @Test
    fun `an index the chapter does not have carries nothing`() {
        assertNull(vm.scheduleRowFor(-1))
        assertNull(vm.scheduleRowFor(5))
    }
}
