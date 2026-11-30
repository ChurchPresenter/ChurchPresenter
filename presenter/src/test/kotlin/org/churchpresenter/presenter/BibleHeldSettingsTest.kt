package org.churchpresenter.presenter

import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleTranslationSettings
import kotlin.test.Test
import kotlin.test.assertSame

/** [HeldSettings]: verses on air are not restyled by a translation stack they have not followed yet. */
class BibleHeldSettingsTest {

    private fun stack(vararg files: String) = AppSettings(
        bibleSettings = BibleSettings().withTranslations(files.map { BibleTranslationSettings(fileName = it) }),
    )

    private val before = stack("kjv.spb", "rst.spb")
    private val swapped = stack("rst.spb", "kjv.spb")

    private val verses = listOf(SelectedVerse(translationFileName = "kjv.spb", verseText = "For God so loved"))
    private val followed = listOf(SelectedVerse(translationFileName = "rst.spb", verseText = "Ибо так возлюбил"))

    @Test
    fun `a swap waits for the verses to follow it`() {
        val held = HeldSettings(verses, before)

        assertSame(before, held.settingsFor(verses, swapped))
        assertSame(before, held.settingsFor(verses, swapped))
        assertSame(swapped, held.settingsFor(followed, swapped))
        assertSame(swapped, held.settingsFor(followed, swapped))
    }

    @Test
    fun `verses that arrive with the swap take its settings at once`() {
        val held = HeldSettings(verses, before)

        assertSame(swapped, held.settingsFor(followed, swapped))
    }

    @Test
    fun `a change that leaves the stack alone applies at once`() {
        val held = HeldSettings(verses, before)
        val restyled = before.copy(bibleSettings = before.bibleSettings.copy(transitionDuration = 900f))

        assertSame(restyled, held.settingsFor(verses, restyled))
    }
}
