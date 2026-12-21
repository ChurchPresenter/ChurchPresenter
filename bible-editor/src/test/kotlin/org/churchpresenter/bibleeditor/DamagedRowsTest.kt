package org.churchpresenter.bibleeditor

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.churchpresenter.bibleeditor.EditorFixture.Companion.DAMAGED_11
import org.churchpresenter.bibleeditor.EditorFixture.Companion.DAMAGED_12
import org.churchpresenter.bibleeditor.EditorFixture.Companion.MATTHEW
import org.churchpresenter.bibleedits.VerseAddress
import org.churchpresenter.bibleedits.verseEditsFor
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Rows of the file with a damaged id: listed in their chapter, used as a verse or taken out, and stepped to. */
@OptIn(ExperimentalCoroutinesApi::class)
class DamagedRowsTest {

    private val fixture = EditorFixture(EditorFixture.rstDamaged())

    @AfterTest
    fun delete() = fixture.delete()

    private fun state(): BibleEditorState {
        val dispatcher = UnconfinedTestDispatcher()
        return BibleEditorState(fixture.bibles, listOf(fixture.rst), fixture.store, TestScope(dispatcher), dispatcher)
            .also {
                it.start()
                it.goToChapter(17)
            }
    }

    private fun BibleEditorState.eleven() = damagedInChapter().first { it.verse == 11 }
    private fun BibleEditorState.twelve() = damagedInChapter().first { it.verse == 12 }

    @Test
    fun `the open Bible's damaged rows are read with their words`() {
        val state = state()
        assertEquals(listOf(11, 12), state.damagedInChapter().map { it.verse })
        assertEquals(DAMAGED_11, state.eleven().text)
        assertEquals(DAMAGED_12, state.twelve().text)
        assertEquals(2, state.openDamaged.size)
        state.goToChapter(1)
        assertEquals(emptyList(), state.damagedInChapter())
    }

    @Test
    fun `the open Bible's words for a verse are looked up, and a verse it lacks has none`() {
        val state = state()
        assertTrue(state.verseTextAt(MATTHEW, 17, 12)!!.startsWith("And while they abode in Galilee"))
        assertNull(state.verseTextAt(MATTHEW, 17, 11))
        assertNull(state.verseTextAt(MATTHEW, 99, 1))
    }

    @Test
    fun `a Bible with no damaged rows has none to show`() {
        val state = state()
        state.selectBible(state.shelf.first { it.key == "kjv.spb" })
        assertEquals(emptyList(), state.openDamaged)
        assertEquals(emptyList(), state.openIssues)
    }

    @Test
    fun `each damaged row sits under the verse it says it is, with its place kept apart from real verses`() {
        val state = state()
        val rows = state.chapterRows()
        val keys = rows.map { it.key }
        assertEquals(keys.size, keys.toSet().size, "every row has a key of its own")

        val at11 = rows.indexOfFirst { it is ChapterRow.Gap && it.verse == 11 }
        val damaged11 = rows[at11 + 1] as ChapterRow.Damaged
        assertEquals(DAMAGED_11, damaged11.row.text)
        assertNull(damaged11.existing, "nothing reads at verse 11")

        val at12 = rows.indexOfFirst { it is ChapterRow.Verse && it.verse == 12 }
        val damaged12 = rows[at12 + 1] as ChapterRow.Damaged
        assertTrue(damaged12.existing!!.startsWith("And while they abode in Galilee"))
        assertFalse(damaged12.dismissed)
        assertTrue(state.damagedAddress(damaged12.row)!!.verse < 0)
    }

    @Test
    fun `taking a row out is a change in the history, and bringing it back undoes it`() {
        val state = state()
        val row = state.eleven()
        state.removeDamaged(row)
        assertTrue(state.isDismissed(row))
        assertEquals(1, state.openDamaged.size)
        assertEquals(1, state.history.unsavedCount)
        assertEquals(DAMAGED_11, state.history.entries.single().original)
        assertTrue(
            (state.chapterRows().first { it is ChapterRow.Damaged && it.verse == 11 } as ChapterRow.Damaged)
                .dismissed,
        )

        state.bringBackDamaged(row)
        assertFalse(state.isDismissed(row))
        assertEquals(2, state.openDamaged.size)
        state.history.discardUnsaved()
        assertEquals(2, state.openDamaged.size)
    }

    @Test
    fun `a removed row changes nothing a Bible reads`() {
        val state = state()
        state.removeDamaged(state.eleven())
        assertEquals(emptyList(), verseEditsFor(state.history.entries, "rst.spb").filter { it.verse > 0 })
        assertEquals(1, verseEditsFor(state.history.entries, "rst.spb").size)
    }

    @Test
    fun `using a row for a verse the Bible lacks adds it, and the row is taken out`() {
        val state = state()
        state.useDamagedAsVerse(state.eleven(), 11)
        val change = state.history.changes[VerseAddress("rst.spb", MATTHEW, 17, 11)]!!
        assertTrue(change.added)
        assertEquals(DAMAGED_11, change.text)
        assertTrue(state.isDismissed(state.eleven()))
        assertEquals(11, state.flash)
        assertTrue(state.isRestored(MissingVerse(MATTHEW, 17, 11)))
    }

    @Test
    fun `using a row for another number renumbers it`() {
        val state = state()
        state.useDamagedAsVerse(state.eleven(), 27)
        assertNull(state.history.changes[VerseAddress("rst.spb", MATTHEW, 17, 11)])
        assertEquals(DAMAGED_11, state.history.changes[VerseAddress("rst.spb", MATTHEW, 17, 27)]?.text)
    }

    @Test
    fun `using a row for a verse the Bible has replaces its words, unless they are the same`() {
        val state = state()
        state.useDamagedAsVerse(state.twelve(), 12)
        val change = state.history.changes[VerseAddress("rst.spb", MATTHEW, 17, 12)]!!
        assertFalse(change.added)
        assertEquals(DAMAGED_12, change.text)

        val same = state()
        val present = same.bible!!.getChapterVerses(MATTHEW, 17).first { it.verseNumber == 12 }.verseText
        same.useDamagedAsVerse(same.twelve().copy(text = present), 12)
        assertNull(same.history.changes[VerseAddress("rst.spb", MATTHEW, 17, 12)], "the same words are no change")
    }

    @Test
    fun `using a row for a verse already added in this session keeps it an added verse`() {
        val state = state()
        state.useDamagedAsVerse(state.eleven(), 11)
        state.useDamagedAsVerse(state.twelve(), 11)
        val change = state.history.changes[VerseAddress("rst.spb", MATTHEW, 17, 11)]!!
        assertTrue(change.added)
        assertEquals(DAMAGED_12, change.text)
    }

    @Test
    fun `a missing verse that has a damaged row counts once, as the row`() {
        val state = state()
        val issues = state.openIssues
        assertEquals(2, issues.size)
        assertTrue(issues.all { it.damagedLine != NO_ROW })
        state.removeDamaged(state.eleven())
        assertEquals(listOf(MATTHEW to 17), state.openIssues.map { it.book to it.chapter }.distinct())
        assertTrue(state.openIssues.any { it.verse == 11 && it.damagedLine == NO_ROW }, "verse 11 is only missing now")
    }

    @Test
    fun `next and previous step through the issues in reading order and wrap`() {
        val state = state()
        state.goToChapter(1)
        assertEquals(11, state.issueAt(IssueStep.NEXT)?.verse)
        state.goToIssue(IssueStep.NEXT)
        assertEquals(17, state.chapter)
        assertEquals(11, state.flash)

        state.goToIssue(IssueStep.NEXT)
        assertEquals(12, state.issueCursor?.verse)
        state.goToIssue(IssueStep.NEXT)
        assertEquals(11, state.issueCursor?.verse, "past the last one it comes round to the first")
        state.goToIssue(IssueStep.PREVIOUS)
        assertEquals(12, state.issueCursor?.verse, "and back from the first to the last")
        state.goToIssue(IssueStep.PREVIOUS)
        assertEquals(11, state.issueCursor?.verse)
    }

    @Test
    fun `with no cursor, the next issue may be in the chapter being looked at`() {
        val state = state()
        assertEquals(11, state.issueAt(IssueStep.NEXT)?.verse)
        assertEquals(12, state.issueAt(IssueStep.PREVIOUS)?.verse, "nothing before this chapter, so the last one")
    }

    @Test
    fun `a jump from another Bible or with nothing open does nothing`() {
        val dispatcher = UnconfinedTestDispatcher()
        val unopened = BibleEditorState(fixture.bibles, emptyList(), fixture.store, TestScope(dispatcher), dispatcher)
        assertNull(unopened.issueAt(IssueStep.NEXT))
        unopened.goToIssue(IssueStep.NEXT)
        assertNull(unopened.issueCursor)

        val state = state()
        state.goToIssue(IssueStep.NEXT)
        assertNotEquals(null, state.issueCursor)
        state.selectBible(state.shelf.first { it.key == "kjv.spb" })
        assertNull(state.issueCursor, "a new Bible starts over")
        assertNull(state.issueAt(IssueStep.NEXT))
    }

    @Test
    fun `a saved removal is read back with the history`() {
        val state = state()
        state.removeDamaged(state.eleven())
        state.history.markSaved()
        fixture.saveHistory(state.history.entries)

        val again = state()
        assertTrue(again.isDismissed(again.eleven()))
    }

    @Test
    fun `with no Bible open the damaged-row actions do nothing`() {
        val dispatcher = UnconfinedTestDispatcher()
        val unopened = BibleEditorState(fixture.bibles, emptyList(), fixture.store, TestScope(dispatcher), dispatcher)
        val row = state().eleven()

        assertEquals(emptyList(), unopened.damagedInChapter())
        assertNull(unopened.verseTextAt(MATTHEW, 17, 12))
        assertNull(unopened.damagedAddress(row))
        assertFalse(unopened.isDismissed(row))
        assertEquals(emptyList(), unopened.openDamaged)
        assertEquals(emptyList(), unopened.chapterRows())
        unopened.removeDamaged(row)
        unopened.bringBackDamaged(row)
        unopened.useDamagedAsVerse(row, 11)
        assertEquals(0, unopened.history.entries.size)
        assertNull(unopened.flash)
    }

    @Test
    fun `a row beyond the chapter's last verse still has a place`() {
        val withLate = EditorFixture(
            EditorFixture.rstDamaged().trimEnd() + "\n" +
                EditorFixture.rstDamaged().lines().last { it.endsWith(EditorFixture.DAMAGED_12) }
                    .replace(" 17 12 ", " 17 40 "),
        )
        try {
            val dispatcher = UnconfinedTestDispatcher()
            val state = BibleEditorState(
                withLate.bibles,
                listOf(withLate.rst),
                withLate.store,
                TestScope(dispatcher),
                dispatcher,
            ).also {
                it.start()
                it.goToChapter(17)
            }
            val rows = state.chapterRows()
            assertEquals(40, rows.filterNot { it is ChapterRow.Damaged }.last().verse)
            assertTrue(rows.last() is ChapterRow.Damaged)
        } finally {
            withLate.delete()
        }
    }

    @Test
    fun `a jump goes on from the chapter when the last one landed elsewhere`() {
        val state = state()
        state.goToIssue(IssueStep.NEXT)
        assertEquals(11, state.issueCursor?.verse)
        state.goToChapter(1)
        assertEquals(11, state.issueAt(IssueStep.NEXT)?.verse, "the cursor is in another chapter, so it is ignored")
    }

    @Test
    fun `two rows for one verse are told apart by their lines`() {
        val twice = EditorFixture(
            EditorFixture.rstDamaged().trimEnd() + "\n" +
                EditorFixture.rstDamaged().lines().last { it.endsWith(EditorFixture.DAMAGED_12) }
                    .replace("C017V12", "C017V13").replace(EditorFixture.DAMAGED_12, "A third reading."),
        )
        try {
            val dispatcher = UnconfinedTestDispatcher()
            val state = BibleEditorState(
                twice.bibles,
                listOf(twice.rst),
                twice.store,
                TestScope(dispatcher),
                dispatcher,
            ).also {
                it.start()
                it.goToChapter(17)
            }
            val lines = state.openIssues.filter { it.verse == 12 }.map { it.damagedLine }
            assertEquals(2, lines.size)
            state.goToIssue(IssueStep.NEXT)
            state.goToIssue(IssueStep.NEXT)
            assertEquals(lines.min(), state.issueCursor?.damagedLine)
            state.goToIssue(IssueStep.NEXT)
            assertEquals(lines.max(), state.issueCursor?.damagedLine)
        } finally {
            twice.delete()
        }
    }

    @Test
    fun `jumping in a Bible with no issue does nothing`() {
        val state = state()
        state.selectBible(state.shelf.first { it.key == "kjv.spb" })
        state.goToIssue(IssueStep.PREVIOUS)
        assertNull(state.issueCursor)
        assertNull(state.flash)
    }
}
