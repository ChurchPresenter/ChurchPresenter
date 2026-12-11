package org.churchpresenter.calendar.model

import org.churchpresenter.core.models.schedule.CueAction
import org.churchpresenter.core.models.schedule.PictureSoundtrack
import org.churchpresenter.core.models.schedule.ScheduleItem
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A picture row's audio (#1175) in the calendar: a moved track is reported and found again, and the
 * synced store writes its paths relative to the folder like the row's own.
 */
class SoundtrackPreflightTest {
    private val store: File = Files.createTempDirectory("calendar-soundtrack").toFile()

    @AfterTest
    fun cleanUp() {
        store.deleteRecursively()
    }

    private fun pictures(vararg tracks: String, fit: Boolean = false) = ScheduleItem.PictureItem(
        "p",
        "/pics",
        "pics",
        4,
        soundtrack = PictureSoundtrack(tracks = tracks.toList(), fitToAudio = fit),
    )

    private fun check(vararg items: ScheduleItem, present: Set<String>) = preflight(
        items.toList(),
        emptyList(),
        emptyList(),
        fileExists = { it in present },
        folderExists = { it in present },
        resolveBook = { null },
    )

    @Test
    fun `a moved track is reported once the folder is there`() {
        val row = pictures("/music/a.mp3", "/music/b.mp3")
        assertEquals(mapOf("p" to PreflightProblem.MISSING_AUDIO), check(row, present = setOf("/pics", "/music/a.mp3")))
        assertEquals(emptyMap(), check(row, present = setOf("/pics", "/music/a.mp3", "/music/b.mp3")))
        assertEquals(
            mapOf("p" to PreflightProblem.MISSING_FOLDER),
            check(row, present = emptySet()),
            "a missing folder is the bigger problem, and is reported first",
        )
        assertEquals(ProblemFix.LOCATE_FILE, PreflightProblem.MISSING_AUDIO.fix)
    }

    @Test
    fun `a row without audio has no missing track`() {
        val bare = ScheduleItem.PictureItem("p", "/pics", "pics", 4)
        assertNull(bare.missingTrack { false })
        assertNull(ScheduleItem.CueItem("b", CueAction.BLANK).missingTrack { false })
        assertNull(ScheduleItem.PresentationItem("d", "/d.pptx", "d", 1, "pptx").missingTrack { false })
    }

    @Test
    fun `the first missing track is the one to find, a cue's through its payload`() {
        val row = pictures("/music/a.mp3", "/music/b.mp3")
        assertEquals("/music/a.mp3", row.missingTrack { false })
        assertEquals("/music/b.mp3", row.missingTrack { it == "/music/a.mp3" })
        val cue = ScheduleItem.CueItem("c", CueAction.PROJECT, payload = row)
        assertEquals("/music/a.mp3", cue.missingTrack { false })
        assertEquals(mapOf("c" to PreflightProblem.MISSING_AUDIO), check(cue, present = setOf("/pics")))
    }

    @Test
    fun `the default check looks at the disk`() {
        val here = File(store, "here.mp3").apply { writeText("x") }.absolutePath
        val gone = File(store, "gone.mp3").absolutePath
        assertEquals(gone, pictures(here, gone).missingTrack())
    }

    @Test
    fun `locating a track points only that track elsewhere`() {
        val target = File(store, "found.mp3")
        val row = pictures("/music/a.mp3", "/music/b.mp3")
        val moved = row.trackRelocated("/music/b.mp3", target) as ScheduleItem.PictureItem
        assertEquals(listOf("/music/a.mp3", target.absolutePath), moved.soundtrack?.tracks)
        assertEquals("/pics", moved.folderPath)

        val cue = ScheduleItem.CueItem("c", CueAction.PROJECT, payload = row)
        val movedCue = cue.trackRelocated("/music/a.mp3", target) as ScheduleItem.CueItem
        assertEquals(target.absolutePath, (movedCue.payload as ScheduleItem.PictureItem).soundtrack?.tracks?.first())

        assertNull(ScheduleItem.PictureItem("p", "/pics", "pics", 4).trackRelocated("/x", target))
        assertNull(ScheduleItem.CueItem("b", CueAction.BLANK).trackRelocated("/x", target))
        assertNull(ScheduleItem.PresentationItem("d", "/d.pptx", "d", 1, "pptx").trackRelocated("/x", target))
    }

    @Test
    fun `the store writes a track inside it relative, and reads it back`() {
        val inside = File(store, "music${File.separator}a.mp3").absolutePath
        val elsewhere = Files.createTempDirectory("calendar-elsewhere").toFile()
        try {
            val outside = File(elsewhere, "b.mp3").absolutePath
            val row = pictures(inside, outside, fit = true)
            val stored = row.withPathsRelativeTo(store) as ScheduleItem.PictureItem
            assertEquals(listOf("./music/a.mp3", outside), stored.soundtrack?.tracks)
            assertEquals(true, stored.soundtrack?.fitToAudio)
            val loaded = stored.withPathsResolvedFrom(store) as ScheduleItem.PictureItem
            assertEquals(listOf(inside, outside), loaded.soundtrack?.tracks)
        } finally {
            elsewhere.deleteRecursively()
        }
    }
}
