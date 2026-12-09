package org.churchpresenter.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class DripFeedSpeedTest {

    @Test
    fun `milliseconds are used as set, and never below one`() {
        assertEquals(25L, STTSettings(dripFeedSpeed = 25).dripFeedMsPerChar())
        assertEquals(1L, STTSettings(dripFeedSpeed = 0).dripFeedMsPerChar())
    }

    @Test
    fun `words a minute become milliseconds a letter at six characters a word`() {
        val wpm = STTSettings(dripFeedUnit = DRIP_UNIT_WPM)
        assertEquals(25L, wpm.copy(dripFeedWpm = 400).dripFeedMsPerChar())
        assertEquals(66L, wpm.copy(dripFeedWpm = 150).dripFeedMsPerChar())
    }

    @Test
    fun `the other unit's value is ignored`() {
        assertEquals(25L, STTSettings(dripFeedSpeed = 25, dripFeedWpm = 30).dripFeedMsPerChar())
        assertEquals(
            25L,
            STTSettings(dripFeedUnit = DRIP_UNIT_WPM, dripFeedSpeed = 90, dripFeedWpm = 400).dripFeedMsPerChar(),
        )
    }

    @Test
    fun `a wild words-a-minute value is held to a sane range`() {
        val wpm = STTSettings(dripFeedUnit = DRIP_UNIT_WPM)
        assertEquals(333L, wpm.copy(dripFeedWpm = 0).dripFeedMsPerChar())
        assertEquals(5L, wpm.copy(dripFeedWpm = 100_000).dripFeedMsPerChar())
    }

    @Test
    fun `the new settings default to the old behaviour`() {
        assertEquals(DRIP_UNIT_MS, STTSettings().dripFeedUnit)
        assertEquals(READING_UNIT_CPS, CaptionReading().readingSpeedUnit)
        assertEquals(false, CaptionReading().readingWholeWords)
        assertEquals(false, ServerSettings().openTabOnDeckUpload)
    }
}
