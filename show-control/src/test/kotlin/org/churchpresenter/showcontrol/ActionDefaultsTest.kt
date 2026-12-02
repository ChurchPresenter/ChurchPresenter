package org.churchpresenter.showcontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a step starts as when the editor adds it, and that each one keeps what it is given. */
class ActionDefaultsTest {

    @Test
    fun `a new step starts from its defaults`() {
        assertEquals(emptyList(), Action.BibleOrder().translations)
        assertEquals("", Action.SearchBible().query)
        assertEquals("", Action.ShowPassage().reference)
        assertEquals("", Action.ShowSong().query)
        assertEquals("", Action.SearchSongs().query)
        assertEquals(true, Action.SongSection().forward)
        assertEquals(emptyList(), Action.SongLanguageOrder().languages)
        assertEquals(true, Action.CycleSongLanguage().forward)
        assertEquals("", Action.FilterSongbook().songbook)
        assertEquals(true, Action.CycleBible().forward)
        assertEquals("", Action.OpenPictures().folder)
        assertEquals("", Action.ShowPictures().folder)
        assertEquals(0, Action.ShowPicture().index)
        assertEquals(true, Action.StepPicture().forward)
        assertEquals("", Action.OpenPresentation().file)
        assertEquals("", Action.ShowPresentation().file)
        assertEquals(0, Action.GoToSlide().index)
        assertEquals(true, Action.StepSlide().forward)
        assertNull(Action.PresentationLoop().on)
        assertNull(Action.PresentationBlank().on)
        assertEquals("", Action.OpenMedia().file)
        assertEquals("", Action.ShowMedia().file)
        assertEquals(100, Action.MediaVolume().percent)
        assertNull(Action.MediaMute().on)
        assertNull(Action.MediaSubtitles().on)
        assertNull(Action.MediaLoop().on)
        assertEquals("FIT", Action.MediaScale().mode)
        assertEquals(0.0, Action.MediaSeek().seconds)
        assertEquals(false, Action.MediaSeek().relative)
        assertEquals("", Action.WaitUntil().time)
        assertEquals("", Action.WaitForOperator().prompt)
        assertEquals(2, Action.Repeat().times)
        assertEquals("", Action.ShowAnnouncement().text)
    }

    @Test
    fun `a play step leaves what it is not told to the tab`() {
        listOf(
            Action.PlaySlideshow().let { listOf(it.loop, it.interval, it.transitionMs, it.animation) },
            Action.PlayPresentation().let { listOf(it.loop, it.interval, it.transitionMs, it.animation) },
        ).forEach { assertEquals(listOf(null, null, null, null), it) }
    }

    @Test
    fun `an announcement step keeps the look it is given, and starts from the tab's own`() {
        assertEquals("#FFFFFF", Action.AnnouncementTextColor().color)
        assertEquals("#00000000", Action.AnnouncementBackground().color)
        assertEquals("Center", Action.AnnouncementPosition().position)
        assertEquals("Center", Action.AnnouncementAlignment().alignment)
        assertEquals("SLIDE_FROM_BOTTOM", Action.AnnouncementAnimation().animation)
        assertEquals(0, Action.AnnouncementLoops().loops)
        assertEquals(0, Action.AnnouncementShowFor().seconds)
        assertEquals(12.0, Action.AnnouncementSpeed().seconds)
        val font = Action.AnnouncementFont(
            font = "Inter",
            size = 60,
            bold = true,
            italic = false,
            underline = true,
            shadow = false,
        )
        assertEquals(listOf("Inter", 60, true, false, true, false), font.fields())
        assertEquals(List(6) { null }, Action.AnnouncementFont().fields())
    }

    private fun Action.AnnouncementFont.fields(): List<Any?> = listOf(font, size, bold, italic, underline, shadow)
}
