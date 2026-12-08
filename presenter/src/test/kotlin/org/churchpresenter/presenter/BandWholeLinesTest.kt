package org.churchpresenter.presenter

import org.churchpresenter.lottiegen.lottie.ShapedLines
import kotlin.test.Test
import kotlin.test.assertEquals

/** How the band measures a run of whole-line text for the second voice's cut. */
class BandWholeLinesTest {

    /** Every character ten wide at the base size, a space five. */
    private val shaped = ShapedLines(wordWidth = { it.length * 10f }, spaceWidth = 5f)

    @Test
    fun `the second voice measures a run shaped or letter by letter, at the fitted size`() {
        assertEquals(22.5f, voiceRunWidth(shaped, "aa bb", scale = 0.5f) { 99f }("aa bb"))

        val letters = voiceRunWidth(null, "ab", scale = 2f) { c -> if (c == 'a') 3f else 4f }
        assertEquals(14f, letters("ab"))
        assertEquals(0f, letters("z"), "a character the slot's text never had")
    }
}
