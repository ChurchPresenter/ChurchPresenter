package org.churchpresenter.telemetry

import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.core.models.songs.SongTranslation
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.utils.UsageEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Every predicate here answers "is this feature actually reaching the congregation right now",
 * which is always content AND output configuration together. Each test names which half it removes.
 */
class UsageDetectionTest {

    private fun song(
        secondary: List<String> = listOf("Vtoraya stroka"),
        lyrics: List<String> = listOf("Amazing grace how sweet the sound"),
    ) = SongItem(number = "1", title = "Amazing Grace", lyrics = lyrics, secondaryLyrics = secondary)

    private fun out(
        songMode: String = Constants.SONG_LANG_BOTH,
        bibleMode: String = Constants.SONG_LANG_BOTH,
        bibleTranslations: List<Int> = emptyList(),
        displayMode: String = Constants.DISPLAY_MODE_FULLSCREEN,
        showChords: Boolean = true,
    ) = OutputProfile(
        songMode = songMode,
        bibleMode = bibleMode,
        bibleTranslations = bibleTranslations,
        displayMode = displayMode,
        showChords = showChords,
    )

    // ── Bilingual songs ─────────────────────────────────────────────────────────

    @Test
    fun `a two-language song on an output showing both languages is dual language`() {
        assertTrue(isDualLanguagePresentation(song(), listOf(out(songMode = Constants.SONG_LANG_BOTH))))
        assertTrue(isDualLanguagePresentation(song(), listOf(out(songMode = Constants.SONG_LANG_SECONDARY))))
    }

    @Test
    fun `a song with no second language is never dual language, whatever the outputs say`() {
        assertFalse(isDualLanguagePresentation(song(secondary = emptyList()), listOf(out())))
    }

    @Test
    fun `a two-language song shown primary-only is not dual language`() {
        assertFalse(
            isDualLanguagePresentation(
                song(),
                listOf(out(songMode = Constants.SONG_LANG_PRIMARY), out(songMode = Constants.SONG_LANG_OFF)),
            ),
        )
    }

    @Test
    fun `one output showing both is enough, and a switched-off one is not`() {
        assertTrue(
            isDualLanguagePresentation(
                song(),
                listOf(out(songMode = Constants.SONG_LANG_PRIMARY), out(songMode = Constants.SONG_LANG_BOTH)),
            ),
        )
        // A switched-off output is filtered out by the caller before it ever reaches here -- an
        // empty list is what that looks like once the identity filtering has happened.
        assertFalse(isDualLanguagePresentation(song(), emptyList()))
    }

    // ── Parallel Bible translations ─────────────────────────────────────────────

    @Test
    fun `an output showing the whole stack of two is multi translation`() {
        assertTrue(isMultiTranslationPresentation(2, listOf(out())))
    }

    @Test
    fun `a single-translation stack is never multi translation`() {
        assertFalse(isMultiTranslationPresentation(1, listOf(out())))
    }

    @Test
    fun `an output pinned to one translation of the stack is not multi translation`() {
        assertFalse(isMultiTranslationPresentation(3, listOf(out(bibleTranslations = listOf(0)))))
        assertTrue(isMultiTranslationPresentation(3, listOf(out(bibleTranslations = listOf(0, 2)))))
    }

    @Test
    fun `translations chosen past the end of the stack are ignored, not counted`() {
        // A settings file can name translations that have since been removed.
        assertFalse(isMultiTranslationPresentation(2, listOf(out(bibleTranslations = listOf(0, 5)))))
    }

    @Test
    fun `an output not showing the bible at all is not multi translation`() {
        assertFalse(isMultiTranslationPresentation(2, listOf(out(bibleMode = Constants.SONG_LANG_OFF))))
        assertFalse(isMultiTranslationPresentation(2, emptyList()))
    }

    // ── Split screen ────────────────────────────────────────────────────────────

    @Test
    fun `one translation on one screen and another on the next is split screen`() {
        assertTrue(
            isSplitScreenBible(
                2,
                listOf(out(bibleTranslations = listOf(0)), out(bibleTranslations = listOf(1))),
            ),
        )
    }

    @Test
    fun `outputs that all show the same thing are not split screen`() {
        assertFalse(isSplitScreenBible(2, listOf(out(), out())))
        assertFalse(
            isSplitScreenBible(
                2,
                listOf(out(bibleTranslations = listOf(1)), out(bibleTranslations = listOf(1))),
            ),
        )
    }

    @Test
    fun `an output showing everything and one pinned to a single translation is a split`() {
        assertTrue(isSplitScreenBible(2, listOf(out(), out(bibleTranslations = listOf(0)))))
    }

    @Test
    fun `an output with the bible switched off is an absence, not a disagreement`() {
        assertFalse(isSplitScreenBible(2, listOf(out(), out(bibleMode = Constants.SONG_LANG_OFF))))
        assertFalse(isSplitScreenBible(2, listOf(out())))
    }

    @Test
    fun `a single screen is never a split, however it is configured`() {
        assertFalse(isSplitScreenBible(3, listOf(out(bibleTranslations = listOf(0)))))
        assertFalse(isSplitScreenSong(listOf(out(songMode = Constants.SONG_LANG_PRIMARY))))
    }

    @Test
    fun `songs split when one screen shows the primary and another the secondary`() {
        assertTrue(
            isSplitScreenSong(
                listOf(out(songMode = Constants.SONG_LANG_PRIMARY), out(songMode = Constants.SONG_LANG_SECONDARY)),
            ),
        )
        assertFalse(
            isSplitScreenSong(
                listOf(out(songMode = Constants.SONG_LANG_BOTH), out(songMode = Constants.SONG_LANG_BOTH)),
            ),
        )
    }

    @Test
    fun `a screen with songs switched off does not make a split`() {
        assertFalse(
            isSplitScreenSong(
                listOf(out(songMode = Constants.SONG_LANG_BOTH), out(songMode = Constants.SONG_LANG_OFF)),
            ),
        )
    }

    // ── Chord charts ────────────────────────────────────────────────────────────

    // Chords are inline bracketed markers, not a separate chord line — see ChordTransposer.
    private val withChords = listOf("[G]Amazing [C]grace how [D]sweet the sound")

    @Test
    fun `a chord-carrying song on a stage monitor with chords on is a chord chart`() {
        assertTrue(
            isChordChartPresentation(
                song(lyrics = withChords),
                outputs = listOf(out(displayMode = Constants.DISPLAY_MODE_STAGE_MONITOR)),
            ),
        )
    }

    @Test
    fun `chords switched off on every output means no chord chart, however the song is written`() {
        assertFalse(
            isChordChartPresentation(
                song(lyrics = withChords),
                outputs = listOf(
                    out(displayMode = Constants.DISPLAY_MODE_STAGE_MONITOR, showChords = false),
                ),
            ),
        )
    }

    @Test
    fun `one output with chords off and another with them on is still a chord chart`() {
        assertTrue(
            isChordChartPresentation(
                song(lyrics = withChords),
                outputs = listOf(
                    out(displayMode = Constants.DISPLAY_MODE_STAGE_MONITOR, showChords = false),
                    out(displayMode = Constants.DISPLAY_MODE_STAGE_MONITOR, showChords = true),
                ),
            ),
        )
    }

    @Test
    fun `chords on a full-screen output are a chord chart too`() {
        assertTrue(
            isChordChartPresentation(
                song(lyrics = withChords),
                outputs = listOf(
                    out(displayMode = Constants.DISPLAY_MODE_FULLSCREEN, showChords = true),
                ),
            ),
        )
    }

    @Test
    fun `a lower third with chords on is a chord chart`() {
        assertTrue(
            isChordChartPresentation(
                song(lyrics = withChords),
                outputs = listOf(out(displayMode = Constants.DISPLAY_MODE_LOWER_THIRD_HORIZONTAL, showChords = true)),
            ),
        )
        assertTrue(
            isChordChartPresentation(
                song(lyrics = withChords),
                outputs = listOf(out(displayMode = Constants.DISPLAY_MODE_LOWER_THIRD_VERTICAL, showChords = true)),
            ),
        )
    }

    @Test
    fun `a song with no chords is not a chord chart`() {
        assertFalse(
            isChordChartPresentation(
                song(),
                outputs = listOf(out(displayMode = Constants.DISPLAY_MODE_STAGE_MONITOR)),
            ),
        )
    }

    @Test
    fun `an output that is not live has nowhere to draw a chord chart`() {
        // A switched-off output is filtered before it ever reaches this function -- an empty list
        // is what that looks like once the identity filtering has happened.
        assertFalse(isChordChartPresentation(song(lyrics = withChords), outputs = emptyList()))
    }

    // ── Audience output ─────────────────────────────────────────────────────────

    /** Identity-only fixture for [hasAudienceOutput], which reads [ScreenAssignment] directly. */
    private fun screen(targetDisplay: Int = 0, targetType: String = Constants.TARGET_TYPE_SCREEN) =
        ScreenAssignment(targetDisplay = targetDisplay, targetType = targetType)

    @Test
    fun `a second display is what makes an output an audience output`() {
        assertTrue(hasAudienceOutput(listOf(screen()), screenCount = 2, deckLinkDeviceCount = 0))
        assertFalse(
            hasAudienceOutput(listOf(screen()), screenCount = 1, deckLinkDeviceCount = 0),
            "one screen is the operator's own — nothing the congregation can see",
        )
    }

    @Test
    fun `a decklink output counts when a device is fitted, and not when none is`() {
        val decklink = screen(targetType = Constants.TARGET_TYPE_DECKLINK)
        assertTrue(hasAudienceOutput(listOf(decklink), screenCount = 1, deckLinkDeviceCount = 1))
        assertFalse(hasAudienceOutput(listOf(decklink), screenCount = 1, deckLinkDeviceCount = 0))
    }

    @Test
    fun `an output switched off is not an audience output, however much hardware is attached`() {
        assertFalse(
            hasAudienceOutput(
                listOf(screen(targetDisplay = Constants.KEY_TARGET_NONE)),
                screenCount = 3,
                deckLinkDeviceCount = 2,
            ),
        )
        assertFalse(hasAudienceOutput(emptyList(), screenCount = 3, deckLinkDeviceCount = 2))
    }

    /** A screen output on the 1920x1080 monitor at 1920,0. */
    private fun onMonitor() = screen(targetDisplay = 1)
        .copy(targetBoundsX = 1920, targetBoundsY = 0, targetBoundsW = 1920, targetBoundsH = 1080)

    private val monitorKey = "1920x1080@1920,0"

    @Test
    fun `an output on a monitor marked unused is not live, exactly as a None row`() {
        assertFalse(onMonitor().isLiveOutput(listOf(monitorKey)))
        assertTrue(onMonitor().isLiveOutput(listOf("3840x2160@3840,0")), "another monitor's mark is not this one's")
        assertTrue(onMonitor().isLiveOutput(), "no monitor is unused by default")
        assertFalse(screen(targetDisplay = Constants.KEY_TARGET_NONE).isLiveOutput(listOf(monitorKey)))
    }

    @Test
    fun `an output with no monitor geometry is never taken for one on an unused monitor`() {
        // auto, or a DeckLink port: no key, so a mark cannot switch it off.
        assertTrue(screen().isLiveOutput(listOf(monitorKey, "")))
        assertTrue(screen(targetType = Constants.TARGET_TYPE_DECKLINK).isLiveOutput(listOf(monitorKey)))
    }

    @Test
    fun `an output on a monitor marked unused is not an audience output`() {
        assertFalse(
            hasAudienceOutput(
                listOf(onMonitor()),
                screenCount = 3,
                deckLinkDeviceCount = 0,
                unusedScreens = listOf(monitorKey),
            ),
        )
        assertTrue(hasAudienceOutput(listOf(onMonitor()), screenCount = 3, deckLinkDeviceCount = 0))
    }

    // ── How many languages a song reaches the screen in ────────────────────────

    private fun songIn(languages: Int) = SongItem(
        number = "1",
        title = "Amazing Grace",
        lyrics = listOf("Amazing grace"),
        translations = List(languages - 1) { SongTranslation(title = "T$it", lyrics = listOf("line $it")) },
    )

    @Test
    fun `a song shown in four languages is reported as four`() {
        assertEquals(UsageEvent.SONG_FOUR_LANGUAGES, songLanguageEvent(songIn(4), listOf(out())))
    }

    @Test
    fun `a song shown in three languages is reported as three`() {
        assertEquals(UsageEvent.SONG_THREE_LANGUAGES, songLanguageEvent(songIn(3), listOf(out())))
    }

    @Test
    fun `a song shown in two languages is reported as dual language`() {
        assertEquals(UsageEvent.SONG_DUAL_LANGUAGE, songLanguageEvent(song(), listOf(out())))
    }

    @Test
    fun `a song shown in one language reports nothing`() {
        assertNull(songLanguageEvent(songIn(1), listOf(out())))
    }
}
