package org.churchpresenter.liveoutput

import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.core.models.bible.TextSpan
import org.churchpresenter.settings.BracketMarkupFeature
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LiveBibleBracketsTest {

    private val bracketed = SelectedVerse(verseNumber = 1, verseText = "God [is] love")
    private val italic = SelectedVerse(verseNumber = 1, verseText = "God is love", italicSpans = listOf(TextSpan(4, 6)))

    @AfterTest
    fun reset() {
        BracketMarkupFeature.italic = false
    }

    @Test fun `with the switch off every verse keeps its brackets`() {
        val pm = PresenterManager()

        pm.setSelectedVerses(listOf(bracketed))
        pm.setNextVerses(listOf(bracketed))

        assertEquals(listOf(bracketed), pm.selectedVerses.value)
        assertEquals(bracketed, pm.selectedVerse.value)
        assertEquals(listOf(bracketed), pm.nextVerses.value)
    }

    @Test fun `with the switch on every way in resolves the brackets`() {
        BracketMarkupFeature.italic = true
        val pm = PresenterManager()

        pm.setSelectedVerses(listOf(bracketed))
        assertEquals(listOf(italic), pm.selectedVerses.value)
        assertEquals(italic, pm.selectedVerse.value)

        pm.setNextVerses(listOf(bracketed))
        assertEquals(listOf(italic), pm.nextVerses.value)

        pm.setDisplayedVerses(listOf(bracketed))
        assertEquals(listOf(italic), pm.displayedVerses.value)

        pm.setSelectedVerse(bracketed.copy(verseNumber = 2))
        assertEquals(italic.copy(verseNumber = 2), pm.selectedVerse.value)
    }
}
