package org.churchpresenter.liveoutput

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.models.Presenting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A pick or a Go Live made while a clear is still fading the output out. */
@OptIn(ExperimentalTestApi::class)
class ClearInterruptionTest {

    private val verse = SelectedVerse(
        bookName = "John",
        chapter = 3,
        verseNumber = 16,
        verseText = "For God so loved the world",
    )
    private val next = verse.copy(verseNumber = 17, verseText = "For God did not send his Son")
    private val section = LyricSection(type = "verse", lines = listOf("Amazing grace"))
    private val nextSection = LyricSection(type = "chorus", lines = listOf("My chains are gone"))

    private fun ComposeUiTest.liveVerse(): PresenterManager {
        val manager = PresenterManager()
        setContent { PresenterTransitionEffects(manager, AppSettings()) }
        manager.setSelectedVerses(listOf(verse))
        manager.setPresentingMode(Presenting.BIBLE)
        waitUntil("the verse is live") { manager.bibleTransitionAlpha.value == 1f }
        waitForIdle()
        return manager
    }

    private fun ComposeUiTest.liveSong(): PresenterManager {
        val manager = PresenterManager()
        setContent { PresenterTransitionEffects(manager, AppSettings()) }
        manager.setLyricSection(section)
        manager.setPresentingMode(Presenting.LYRICS)
        waitUntil("the song is live") { manager.songTransitionAlpha.value == 1f }
        waitForIdle()
        return manager
    }

    /** Asks for a clear and stops the clock part way through its fade. */
    private fun ComposeUiTest.clearPartWay(manager: PresenterManager, alpha: () -> Float) {
        mainClock.autoAdvance = false
        runOnUiThread { manager.requestClearDisplay() }
        repeat(FRAMES_TO_FIND_THE_FADE) {
            if (alpha() == 1f) mainClock.advanceTimeByFrame()
        }
        assertTrue(alpha() > 0f && alpha() < 1f, "the clear is part way, at ${alpha()}")
    }

    private fun ComposeUiTest.finish() {
        mainClock.autoAdvance = true
        waitForIdle()
    }

    @Test
    fun `a verse picked during a clear leaves the one fading out as it is`() = runComposeUiTest {
        val manager = liveVerse()
        clearPartWay(manager) { manager.bibleTransitionAlpha.value }

        runOnUiThread { manager.setSelectedVerses(listOf(next)) }
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()

        assertEquals(listOf(verse), manager.displayedVerses.value)
        assertTrue(manager.bibleTransitionAlpha.value < 1f)
        finish()
        assertEquals(Presenting.NONE, manager.slideContent.value)
        assertEquals(listOf(next), manager.displayedVerses.value)
        assertEquals(0f, manager.bibleTransitionAlpha.value)
    }

    @Test
    fun `going live during a clear puts the new verse up at once and at full strength`() = runComposeUiTest {
        val manager = liveVerse()
        clearPartWay(manager) { manager.bibleTransitionAlpha.value }

        runOnUiThread {
            manager.setSelectedVerses(listOf(next))
            manager.setPresentingMode(Presenting.BIBLE)
        }

        assertEquals(listOf(next), manager.displayedVerses.value)
        assertEquals(1, manager.interruptedClearCuts.intValue)
        finish()
        assertEquals(Presenting.BIBLE, manager.slideContent.value)
        assertEquals(1f, manager.bibleTransitionAlpha.value)
    }

    @Test
    fun `going live again with the same verse restores it without a cut`() = runComposeUiTest {
        val manager = liveVerse()
        clearPartWay(manager) { manager.bibleTransitionAlpha.value }

        runOnUiThread { manager.setPresentingMode(Presenting.BIBLE) }
        finish()

        assertEquals(listOf(verse), manager.displayedVerses.value)
        assertEquals(0, manager.interruptedClearCuts.intValue)
        assertEquals(1f, manager.bibleTransitionAlpha.value)
    }

    @Test
    fun `a verse picked under a hold stays off air when a clear is withdrawn`() = runComposeUiTest {
        val manager = liveVerse()
        runOnUiThread { manager.setBibleHold(true) }
        clearPartWay(manager) { manager.bibleTransitionAlpha.value }

        runOnUiThread {
            manager.setSelectedVerses(listOf(next))
            manager.setPresentingMode(Presenting.BIBLE)
        }
        finish()

        assertEquals(listOf(verse), manager.displayedVerses.value)
        assertEquals(1f, manager.bibleTransitionAlpha.value)
    }

    @Test
    fun `going live during a clear puts the new song section up at once and at full strength`() = runComposeUiTest {
        val manager = liveSong()
        clearPartWay(manager) { manager.songTransitionAlpha.value }

        runOnUiThread { manager.setLyricSection(nextSection) }
        mainClock.advanceTimeByFrame()
        assertEquals(section.lines, manager.displayedLyricSection.value.lines)
        runOnUiThread { manager.setPresentingMode(Presenting.LYRICS) }

        assertEquals(nextSection.lines, manager.displayedLyricSection.value.lines)
        assertEquals(1, manager.interruptedClearCuts.intValue)
        finish()
        assertEquals(Presenting.LYRICS, manager.slideContent.value)
        assertEquals(1f, manager.songTransitionAlpha.value)
    }

    private companion object {
        const val FRAMES_TO_FIND_THE_FADE = 30
    }
}
