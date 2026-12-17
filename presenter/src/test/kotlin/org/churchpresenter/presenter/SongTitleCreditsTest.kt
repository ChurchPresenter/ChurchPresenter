package org.churchpresenter.presenter

import org.churchpresenter.settings.SongLayoutExtras
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.SongTitleCredits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The small line under a song's title that names who wrote it. */
class SongTitleCreditsTest {

    private fun showing(author: Boolean, composer: Boolean) =
        SongSettings(layoutExtras = SongLayoutExtras(titleCredits = SongTitleCredits(author, composer)))

    @Test
    fun `nothing is drawn while both credits are off`() {
        assertNull(titleCreditsText("Isaac Watts", "Lowell Mason", SongSettings()))
    }

    @Test
    fun `the author and the composer are joined by a dot`() {
        assertEquals(
            "Isaac Watts · Lowell Mason",
            titleCreditsText("Isaac Watts", " Lowell Mason ", showing(true, true)),
        )
        assertEquals("Lowell Mason", titleCreditsText("Isaac Watts", "Lowell Mason", showing(false, true)))
    }

    @Test
    fun `a blank name is skipped and one person is named once`() {
        assertEquals("Fanny Crosby", titleCreditsText("Fanny Crosby", "  ", showing(true, true)))
        assertEquals("Fanny Crosby", titleCreditsText("Fanny Crosby", "Fanny Crosby", showing(true, true)))
        assertNull(titleCreditsText("", "", showing(true, true)))
    }
}
