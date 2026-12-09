@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.swapBibleTranslations
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A change to the stack of Bibles with a verse on air, whichever tab is open: the view model and
 * the output follow it from the app's own wiring (`BibleOnAirFollowsStack`), the tab -- which is not
 * composed while another tab is open -- comes back in the right order, and nothing but what is on air
 * is ever sent. Genesis 1:3 is on air, 1:11 is what the tab has selected.
 */
class BibleOnAirFollowsStackTest {

    private fun content(title: String, prefix: String) = SpbFixture.buildContent(
        title = title,
        books = listOf(SpbFixture.Book(1, "Genesis", 2)),
        verses = (1..12).map { SpbFixture.Verse(1, 1, it, "$prefix verse $it") },
    )

    private val test = content("Test", "test")
    private val second = content("Second", "second")

    private fun verse(file: String, number: Int, text: String = "") = SelectedVerse(
        translationFileName = file,
        bibleName = file,
        bookName = "Genesis",
        chapter = 1,
        verseNumber = number,
        verseText = text.ifEmpty { "${file.substringBefore('.')} verse $number" },
        bookId = 1,
    )

    private fun onAir(number: Int = 3) = listOf(verse("test.spb", number), verse(SECOND_MODULE, number))

    private fun swap(): (AppSettings) -> AppSettings = { it.swapBibleTranslations() }

    /** The tab with a verse on air, the follower composed, and 1:11 the verse the tab has selected. */
    private fun scenario(
        output: FakeBibleOutput = FakeBibleOutput(),
        shown: MutableState<Boolean> = mutableStateOf(true),
        edit: MutableState<((AppSettings) -> AppSettings)?> = mutableStateOf(null),
        split: Boolean = false,
        presenting: Boolean = true,
        block: ComposeUiTest.(vm: BibleViewModel, reports: BibleReports, sentSince: () -> List<SelectedVerse>) -> Unit,
    ) = bibleTab(
        content = test,
        secondContent = second,
        settings = { it.copy(bibleSettings = it.bibleSettings.copy(splitBrowseMode = split)) },
        presenter = output,
        isPresenting = presenting,
        followStack = true,
        tabShown = shown,
        settingsEdit = edit,
    ) { vm, reports ->
        output.setDisplayedVerses(onAir())
        // What the tab has selected, which is not what is on air; set without selecting it
        vm._selectedVerseIndex.value = 10
        waitForIdle()
        val before = reports.selectedVerses.size
        block(vm, reports) { reports.selectedVerses.drop(before).flatten() }
    }

    private fun List<SelectedVerse>.verseNumbers() = map { it.verseNumber }.toSet()

    @Test
    fun `a swap made from another tab puts the verse on air in the new order, and the tab comes back right`() {
        val shown = mutableStateOf(true)
        val edit = mutableStateOf<((AppSettings) -> AppSettings)?>(null)
        val output = FakeBibleOutput()
        scenario(output, shown, edit) { vm, reports, sentSince ->
            shown.value = false
            waitForIdle()

            edit.value = swap()
            waitForIdle()

            assertEquals(listOf(SECOND_MODULE, "test.spb"), vm.loadedTranslations.value.map { it.fileName })
            assertEquals("Second", vm.primaryBible.value?.getBibleTitle(), "the view model follows with no tab")
            assertEquals(
                listOf(SECOND_MODULE, "test.spb"),
                output.displayedVerses.value.map { it.translationFileName },
                "the output is in the new order",
            )
            assertEquals(setOf(3), sentSince().verseNumbers(), "only what was on air was sent")

            shown.value = true
            waitForIdle()

            assertEquals(listOf(SECOND_MODULE, "test.spb"), vm.loadedTranslations.value.map { it.fileName })
            assertEquals(setOf(3), sentSince().verseNumbers(), "coming back sends nothing else")
            assertEquals(
                listOf(SECOND_MODULE, "test.spb"),
                output.displayedVerses.value.map { it.translationFileName },
            )
            assertTrue(reports.settingsChanges == 0, "the tab changed no settings of its own")
        }
    }

    @Test
    fun `a swap with the tab open sends what is on air and never what the tab has selected`() {
        scenario { _, _, sentSince ->
            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            val sent = sentSince()
            assertTrue(sent.isNotEmpty(), "the verse on air was put up again")
            assertEquals(setOf(3), sent.verseNumbers(), "1:11 is only selected, it never goes on air")
            assertEquals(SECOND_MODULE, sent.first().translationFileName)
        }
    }

    @Test
    fun `swapping the other way as well puts the verse on air in the first order again`() {
        val output = FakeBibleOutput()
        scenario(output) { _, _, sentSince ->
            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()
            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            assertEquals(listOf("test.spb", SECOND_MODULE), output.displayedVerses.value.map { it.translationFileName })
            assertEquals(setOf(3), sentSince().verseNumbers())
        }
    }

    @Test
    fun `in Split Browse a swap puts the verse on air in the new order`() {
        val output = FakeBibleOutput()
        scenario(output, split = true) { _, _, sentSince ->
            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            assertEquals(listOf(SECOND_MODULE, "test.spb"), output.displayedVerses.value.map { it.translationFileName })
            assertEquals(setOf(3), sentSince().verseNumbers())
        }
    }

    @Test
    fun `a multi-verse selection that is live is read out whole in the new order`() {
        val output = FakeBibleOutput()
        scenario(output) { vm, _, sentSince ->
            output.setDisplayedVerses(
                listOf(
                    verse("test.spb", 1, "test verse 1 test verse 2").copy(verseRange = "1-2"),
                    verse(SECOND_MODULE, 1, "second verse 1 second verse 2").copy(verseRange = "1-2"),
                ),
            )
            vm._multiVerseEnabled.value = true
            vm._selectedVerseIndices.addAll(listOf(0, 1))

            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            val sent = sentSince()
            assertEquals(listOf(SECOND_MODULE, "test.spb"), sent.map { it.translationFileName })
            assertEquals("second verse 1 second verse 2", sent.first().verseText)
            assertEquals(listOf("1-2", "1-2"), sent.map { it.verseRange })
        }
    }

    @Test
    fun `under a hold the hold stays on and the held verse is redrawn in the new order`() {
        val output = FakeBibleOutput()
        scenario(output) { _, _, _ ->
            output.setBibleHold(true)

            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            assertTrue(output.bibleHold.value, "the hold is still on")
            assertEquals(
                listOf(SECOND_MODULE, "test.spb"),
                output.displayedVerses.value.map { it.translationFileName },
                "the held verse is drawn in the new order",
            )
            assertEquals(setOf(3), output.displayedVerses.value.map { it.verseNumber }.toSet())
        }
    }

    @Test
    fun `turning the hold on or off sends no verse at all`() {
        val output = FakeBibleOutput()
        scenario(output) { _, _, sentSince ->
            onNodeWithText("⌘/Ctrl Shift").performClick()
            waitForIdle()
            assertTrue(output.bibleHold.value)
            assertTrue(sentSince().isEmpty(), "turning the hold on sent ${sentSince().verseNumbers()}")

            onNodeWithText("⌘/Ctrl Shift").performClick()
            waitForIdle()
            assertTrue(!output.bibleHold.value)
            assertTrue(sentSince().isEmpty(), "turning it off sent ${sentSince().verseNumbers()}")
        }
    }

    @Test
    fun `visiting the tab again after a swap sends nothing`() {
        val shown = mutableStateOf(true)
        scenario(shown = shown) { _, _, sentSince ->
            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()
            val afterSwap = sentSince().size

            shown.value = false
            waitForIdle()
            shown.value = true
            waitForIdle()

            assertEquals(afterSwap, sentSince().size, "going away and coming back is not a selection")
        }
    }

    @Test
    fun `coming back to the tab with another verse selected sends nothing while the Bible is presenting`() {
        val shown = mutableStateOf(true)
        scenario(shown = shown) { _, _, sentSince ->
            shown.value = false
            waitForIdle()
            shown.value = true
            waitForIdle()

            assertTrue(sentSince().isEmpty(), "a visit put ${sentSince().verseNumbers()} on air")
        }
    }

    @Test
    fun `when the Bible is not what is presenting the verse on air is not put up again`() {
        scenario(presenting = false) { _, _, sentSince ->
            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            assertTrue(sentSince().none { it.verseNumber == 3 }, "nothing was on air to send")
        }
    }

    @Test
    fun `with nothing on air a swap puts nothing on air`() {
        val output = FakeBibleOutput()
        scenario(output) { _, _, sentSince ->
            output.setDisplayedVerses(emptyList())

            actionButton(BibleLabel.SWAP).performClick()
            waitForIdle()

            assertTrue(output.displayedVerses.value.isEmpty())
            assertTrue(sentSince().isEmpty())
        }
    }
}
