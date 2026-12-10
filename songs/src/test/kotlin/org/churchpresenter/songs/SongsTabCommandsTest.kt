@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.songs

import kotlinx.coroutines.flow.MutableSharedFlow
import org.churchpresenter.settings.languageDisplayOrder
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongsTabCommandsTest {

    private val commands = MutableSharedFlow<SongCommand>(extraBufferCapacity = 8)

    private val twoSections = SongFixture(
        number = "5",
        title = "Two Parts",
        lyrics = listOf("[Verse 1]", "first verse", "", "[Chorus]", "the chorus"),
        secondaryLyrics = listOf("[Verse 1]", "premier couplet", "", "[Chorus]", "le refrain"),
        secondaryTitle = "Deux Parties",
    )

    @Test
    fun `a search and a songbook are typed into the tab as its own boxes take them`() =
        songsTab(commands = commands) { vm, _ ->
            commands.tryEmit(SongCommand.Search("Amazing"))
            waitForIdle()
            assertEquals("Amazing", vm.searchQuery.value)
            assertEquals(listOf("Amazing Grace", "Amazing Love"), vm.filteredSongItems.value.map { it.title }.sorted())
            commands.tryEmit(SongCommand.Search(""))
            commands.tryEmit(SongCommand.Songbook("Chorus Book"))
            waitForIdle()
            assertEquals("Chorus Book", vm.selectedSongbook.value)
            assertEquals(listOf("How Great Thou Art"), vm.filteredSongItems.value.map { it.title })
        }

    @Test
    fun `a section step moves through the song as the tab's keys do`() =
        songsTab(songs = listOf(twoSections), songSettings = verseMode(), commands = commands) { vm, reports ->
            vm.selectSong(0)
            waitForIdle()
            commands.tryEmit(SongCommand.Section(forward = true))
            waitForIdle()
            assertEquals(1, reports.sectionIndex)
            commands.tryEmit(SongCommand.Section(forward = false))
            waitForIdle()
            assertEquals(0, reports.sectionIndex)
        }

    @Test
    fun `an advance steps through the song, then hands over to the schedule at either end`() {
        val pastEnd = mutableListOf<Boolean>()
        songsTab(
            songs = listOf(twoSections),
            songSettings = verseMode(),
            commands = commands,
            onAdvancePastEnd = { pastEnd += it },
        ) { vm, reports ->
            vm.selectSong(0)
            waitForIdle()
            commands.tryEmit(SongCommand.Advance(forward = true))
            waitForIdle()
            assertEquals(1, reports.sectionIndex)
            assertTrue(pastEnd.isEmpty(), "a section was left to step to")
            commands.tryEmit(SongCommand.Advance(forward = true))
            waitForIdle()
            assertEquals(listOf(true), pastEnd, "the last section is the end of the song")
            commands.tryEmit(SongCommand.Advance(forward = false))
            waitForIdle()
            assertEquals(0, reports.sectionIndex)
            commands.tryEmit(SongCommand.Advance(forward = false))
            waitForIdle()
            assertEquals(listOf(true, false), pastEnd, "the first section is the start of the song")
        }
    }

    @Test
    fun `an advance leaves the title slide for the first section and steps back onto it`() {
        val pastEnd = mutableListOf<Boolean>()
        songsTab(
            songs = listOf(twoSections),
            songSettings = verseMode().copy(titleSlideEnabled = true),
            commands = commands,
            onAdvancePastEnd = { pastEnd += it },
        ) { vm, reports ->
            vm.selectSong(0)
            waitForIdle()
            commands.tryEmit(SongCommand.TitleSlide)
            waitForIdle()
            assertEquals(Constants.SECTION_TYPE_TITLE_SLIDE, reports.selectedSection?.type)
            commands.tryEmit(SongCommand.Advance(forward = true))
            waitForIdle()
            assertEquals(0, reports.sectionIndex, "off the title slide onto the first section")
            commands.tryEmit(SongCommand.Advance(forward = false))
            waitForIdle()
            assertEquals(Constants.SECTION_TYPE_TITLE_SLIDE, reports.selectedSection?.type)
            assertTrue(pastEnd.isEmpty(), "the title slide is a step of the song")
            commands.tryEmit(SongCommand.Advance(forward = false))
            waitForIdle()
            assertEquals(listOf(false), pastEnd, "back from the title slide leaves the song")
        }
    }

    @Test
    fun `the title step puts the selected song's title slide up, and does nothing without one`() {
        songsTab(
            songs = listOf(twoSections),
            songSettings = verseMode().copy(titleSlideEnabled = true),
            commands = commands,
        ) { vm, reports ->
            vm.selectSong(0)
            waitForIdle()
            commands.tryEmit(SongCommand.TitleSlide)
            waitForIdle()
            assertEquals(Constants.SECTION_TYPE_TITLE_SLIDE, reports.selectedSection?.type)
        }
        songsTab(songs = listOf(twoSections), songSettings = verseMode(), commands = commands) { vm, reports ->
            vm.selectSong(0)
            waitForIdle()
            reports.selectedSection = null
            commands.tryEmit(SongCommand.TitleSlide)
            waitForIdle()
            assertNull(reports.selectedSection, "the title slide is off in Settings")
        }
    }

    @Test
    fun `a language step turns the selected song's languages a place`() =
        songsTab(songs = listOf(twoSections), commands = commands) { vm, reports ->
            vm.selectSong(0)
            waitForIdle()
            commands.tryEmit(SongCommand.CycleLanguage(forward = true))
            waitForIdle()
            assertEquals(listOf(1, 0, 2, 3), reports.settingsAfterChange?.songSettings?.languageDisplayOrder())
            commands.tryEmit(SongCommand.CycleLanguage(forward = false))
            waitForIdle()
            assertEquals(listOf(0, 1, 2, 3), reports.settingsAfterChange?.songSettings?.languageDisplayOrder())
        }

    @Test
    fun `only the languages the song has are turned, the rest keep their places`() {
        assertEquals(listOf(1, 0, 2, 3), rotatedLanguages(listOf(0, 1, 2, 3), available = 2, forward = true))
        // 3 is not one the song has and keeps its place; 0, 1 and 2 turn back a place.
        assertEquals(listOf(3, 2, 0, 1), rotatedLanguages(listOf(3, 0, 1, 2), available = 3, forward = false))
        assertEquals(listOf(0, 1, 2, 3), rotatedLanguages(listOf(0, 1, 2, 3), available = 1, forward = true))
    }

    @Test
    fun `go to section puts the section up by its name, an exact name before one it starts`() =
        songsTab(songs = listOf(twoSections), songSettings = verseMode(), commands = commands) { vm, reports ->
            vm.selectSong(0)
            waitForIdle()
            commands.tryEmit(SongCommand.GoTo("chorus"))
            waitForIdle()
            assertEquals(1, reports.sectionIndex)
            commands.tryEmit(SongCommand.GoTo("Verse"))
            waitForIdle()
            assertEquals(0, reports.sectionIndex)
            commands.tryEmit(SongCommand.GoTo("Bridge"))
            commands.tryEmit(SongCommand.GoTo(" "))
            waitForIdle()
            assertEquals(0, reports.sectionIndex, "a section the song does not have leaves it where it is")
        }

    @Test
    fun `a line step moves the song a line on and back`() = songsTab(
        songs = listOf(twoSections),
        songSettings = SongSettings(fullscreenDisplayMode = Constants.SONG_DISPLAY_MODE_LINE),
        isPresenting = true,
        commands = commands,
    ) { vm, reports ->
        vm.selectSong(0)
        waitForIdle()
        commands.tryEmit(SongCommand.Line(forward = true))
        waitForIdle()
        val stepped = vm.selectedLineIndex.value
        assertEquals(stepped, reports.lineIndex)
        commands.tryEmit(SongCommand.Line(forward = false))
        waitForIdle()
        assertEquals(vm.selectedLineIndex.value, reports.lineIndex)
        assertTrue(vm.selectedLineIndex.value <= stepped)
    }

    @Test
    fun `a section is named by its header without its brackets or colon`() {
        assertEquals("Verse 2", sectionName(" [Verse 2] "))
        assertEquals("Chorus", sectionName("Chorus:"))
        assertEquals("", sectionName(""))
    }

    @Test
    fun `while another song is browsed the stepping commands hold back and only say so`() = songsTab(
        songs = listOf(twoSections, SongFixture(number = "6", title = "Other Song")),
        songSettings = verseMode(),
        isPresenting = true,
        commands = commands,
    ) { vm, reports ->
        vm.selectSong(vm.filteredSongItems.value.indexOfFirst { it.title == "Two Parts" })
        waitForIdle()
        commands.tryEmit(SongCommand.GoTo("Chorus"))
        waitForIdle()
        vm.selectSong(vm.filteredSongItems.value.indexOfFirst { it.title == "Other Song" })
        waitForIdle()
        val pushes = reports.allSections.size
        listOf(
            SongCommand.Section(forward = true),
            SongCommand.Advance(forward = true),
            SongCommand.Advance(forward = false),
            SongCommand.TitleSlide,
            SongCommand.GoTo("Verse 1"),
            SongCommand.Line(forward = true),
        ).forEach { commands.tryEmit(it) }
        waitForIdle()
        assertEquals(pushes, reports.allSections.size, "the browsed song must not reach the screen")
        assertEquals(1, reports.sectionIndex)
    }

    @Test
    fun `the title step on a title slide already up sends it again, and a line step leaves it`() = songsTab(
        songs = listOf(twoSections),
        songSettings = SongSettings(fullscreenDisplayMode = Constants.SONG_DISPLAY_MODE_LINE, titleSlideEnabled = true),
        isPresenting = true,
        commands = commands,
    ) { vm, reports ->
        vm.selectSong(0)
        waitForIdle()
        commands.tryEmit(SongCommand.TitleSlide)
        waitForIdle()
        val pushes = reports.allSections.size
        commands.tryEmit(SongCommand.TitleSlide)
        waitForIdle()
        assertTrue(reports.allSections.size > pushes)
        assertEquals(Constants.SECTION_TYPE_TITLE_SLIDE, reports.selectedSection?.type)
        commands.tryEmit(SongCommand.Line(forward = true))
        waitForIdle()
        assertTrue(reports.selectedSection?.type != Constants.SECTION_TYPE_TITLE_SLIDE)
    }

    @Test
    fun `a language step with no song selected leaves the order as it is`() =
        songsTab(commands = commands) { _, reports ->
            commands.tryEmit(SongCommand.Search("no such song anywhere"))
            commands.tryEmit(SongCommand.CycleLanguage(forward = true))
            waitForIdle()
            assertEquals(listOf(0, 1, 2, 3), reports.settingsAfterChange?.songSettings?.languageDisplayOrder())
        }
}
