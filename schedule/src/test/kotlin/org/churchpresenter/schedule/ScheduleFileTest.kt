package org.churchpresenter.schedule

import org.churchpresenter.core.models.songs.SongItem
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkObject
import kotlinx.coroutines.runBlocking
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.core.models.schedule.PictureSoundtrack
import org.churchpresenter.core.models.schedule.ScheduleItem
import java.io.File
import java.nio.file.Path
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Saving and reopening a service. `.cps` files are AES-encrypted JSON, so a serialization or
 * encryption regression doesn't produce a visibly broken file — it produces one that simply
 * refuses to open, potentially on a Sunday morning with the previous week's plan inside.
 *
 * Both entry points go through the platform file dialog; MockK replaces `FileChooser.platformInstance`
 * with one that returns a temp path, so the real save/load pipeline runs without any UI.
 */
class ScheduleFileTest {

    private lateinit var home: File
    private var realHome: String? = null
    private lateinit var chooser: FileChooser
    private val created = mutableListOf<ScheduleViewModel>()

    @BeforeTest
    fun setUp() {
        realHome = System.getProperty("user.home")
        home = Files.createTempDirectory("cp-schedule-file-test").toFile()
        System.setProperty("user.home", home.absolutePath)

        chooser = mockk()
        mockkObject(FileChooser.Companion)
        every { FileChooser.platformInstance } returns chooser
    }

    @AfterTest
    fun tearDown() {
        created.forEach { runCatching { it.dispose() } }
        created.clear()
        unmockkObject(FileChooser.Companion)
        realHome?.let { System.setProperty("user.home", it) }
        home.deleteRecursively()
    }

    private fun vm(): ScheduleViewModel = ScheduleViewModel().also { created.add(it) }

    /** Points both the save and open dialogs at [file]. */
    private fun chooseFile(file: File) {
        coEvery { chooser.save(any(), any(), any(), any()) } returns file.toPath()
        coEvery { chooser.chooseSingle(any(), any(), any(), any()) } returns file.toPath()
    }

    private fun cancelDialogs() {
        coEvery { chooser.save(any(), any(), any(), any()) } returns null
        coEvery { chooser.chooseSingle(any(), any(), any(), any()) } returns null
    }

    private fun scheduleFile(name: String = "service.cps") = File(home, name)

    private val ScheduleViewModel.titles: List<String>
        get() = scheduleItems.map {
            when (it) {
                is ScheduleItem.SongItem -> it.title
                is ScheduleItem.LabelItem -> it.text
                is ScheduleItem.BibleVerseItem -> it.bookName
                else -> it.id
            }
        }

    // ── Round-trip ──────────────────────────────────────────────────────────────

    @Test
    fun `the cipher round-trips with its key derived ahead, and never repeats a ciphertext`() {
        ScheduleCipher.warm()

        val first = ScheduleCipher.encrypt("[]")
        val second = ScheduleCipher.encrypt("[]")

        assertEquals("[]", ScheduleCipher.decrypt(first))
        assertEquals("[]", ScheduleCipher.decrypt(second))
        assertTrue(first != second, "each file gets an IV of its own")
    }

    @Test
    fun `a service survives save and reopen`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)

        val saver = vm()
        saver.addSong(1, "Amazing Grace", "Hymnal")
        saver.addBibleVerse("John", 3, 16, "For God so loved the world")
        saver.addLabel("Offering", "#FFFFFF", "#000000")
        saver.saveScheduleAs()

        assertTrue(file.exists(), "the schedule file should have been written")

        val loader = vm()
        loader.loadSchedule()

        assertEquals(3, loader.scheduleItems.size)
        assertEquals(listOf("Amazing Grace", "John", "Offering"), loader.titles)
    }

    @Test
    fun `item order is preserved exactly`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)

        val saver = vm()
        listOf("First", "Second", "Third", "Fourth").forEachIndexed { i, t -> saver.addSong(i + 1, t, "Hymnal") }
        saver.moveItemToBottom(saver.scheduleItems.first().id) // deliberately not in add order
        val expected = saver.titles
        saver.saveScheduleAs()

        val loader = vm()
        loader.loadSchedule()
        assertEquals(expected, loader.titles, "a reordered service must reopen in the same order")
    }

    @Test
    fun `per-item notes survive the round-trip`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)

        val saver = vm()
        saver.addSong(1, "Amazing Grace", "Hymnal")
        val id = saver.scheduleItems.single().id
        saver.setNote(id, "Key of G, no repeat")
        saver.saveScheduleAs()

        val loader = vm()
        loader.loadSchedule()
        assertEquals("Key of G, no repeat", loader.getNote(loader.scheduleItems.single().id))
    }

    @Test
    fun `item ids are stable across a round-trip so notes stay attached`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)

        val saver = vm()
        saver.addSong(1, "Amazing Grace", "Hymnal")
        val originalId = saver.scheduleItems.single().id
        saver.saveScheduleAs()

        val loader = vm()
        loader.loadSchedule()
        assertEquals(originalId, loader.scheduleItems.single().id, "regenerated ids would orphan every note")
    }

    @Test
    fun `every item type survives the round-trip`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)

        val saver = vm()
        saver.addSong(1, "Song", "Hymnal")
        saver.addBibleVerse("John", 3, 16, "text")
        saver.addLabel("Label", "#FFF", "#000")
        saver.addWebsite("https://example.org", "Site")
        saver.addPicture("/pics", "Pics", 3)
        saver.addPresentation("/deck.pptx", "deck.pptx", 10, "pptx")
        saver.addMedia("/clip.mp4", "Clip", "local")
        val expectedTypes = saver.scheduleItems.map { it::class.simpleName }
        saver.saveScheduleAs()

        val loader = vm()
        loader.loadSchedule()
        assertEquals(expectedTypes, loader.scheduleItems.map { it::class.simpleName })
    }

    @Test
    fun `a picture row's audio survives the round-trip`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)
        val music = PictureSoundtrack(tracks = listOf("/music/a.mp3", "/music/b.mp3"), volume = 0.5f, fitToAudio = true)

        val saver = vm()
        saver.addPicture("/pics", "Pics", 3, music)
        saver.addPicture("/plain", "Plain", 2)
        saver.saveScheduleAs()

        val loader = vm()
        loader.loadSchedule()
        val rows = loader.scheduleItems.map { it as ScheduleItem.PictureItem }
        assertEquals(music, rows[0].soundtrack)
        assertNull(rows[1].soundtrack, "a row without audio stays without")
    }

    @Test
    fun `non-ascii content survives the round-trip`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)

        val saver = vm()
        saver.addSong(1, "Удивительная благодать", "Гимны")
        saver.saveScheduleAs()

        val loader = vm()
        loader.loadSchedule()
        assertEquals("Удивительная благодать", loader.titles.single())
    }

    // ── Encryption ──────────────────────────────────────────────────────────────

    @Test
    fun `the saved file is not readable plain text`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)

        val saver = vm()
        saver.addSong(1, "Amazing Grace", "Hymnal")
        saver.saveScheduleAs()

        val raw = file.readText()
        assertFalse("Amazing Grace" in raw, "schedule contents should not be stored in the clear")
        assertFalse(raw.trimStart().startsWith("{"), "the payload should not be bare JSON")
    }

    // ── Loading edge cases ──────────────────────────────────────────────────────

    @Test
    fun `loading replaces the current service rather than appending`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)

        val saver = vm()
        saver.addSong(1, "Saved Song", "Hymnal")
        saver.saveScheduleAs()

        val loader = vm()
        loader.addSong(9, "Pre-existing", "Hymnal")
        loader.loadSchedule()

        assertEquals(listOf("Saved Song"), loader.titles, "the previous service must be replaced")
    }

    @Test
    fun `loading clears the undo history`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)

        val saver = vm()
        saver.addSong(1, "Saved", "Hymnal")
        saver.saveScheduleAs()

        val loader = vm()
        loader.addSong(9, "Something", "Hymnal")
        assertTrue(loader.canUndo)

        loader.loadSchedule()
        assertFalse(loader.canUndo, "undo must not reach back past an opened service")
        assertFalse(loader.canRedo)
    }

    @Test
    fun `cancelling the open dialog leaves the service untouched`() = runBlocking {
        val vm = vm()
        vm.addSong(1, "Keep Me", "Hymnal")
        cancelDialogs()

        vm.loadSchedule()
        assertEquals(listOf("Keep Me"), vm.titles)
    }

    @Test
    fun `cancelling the save dialog writes nothing`() = runBlocking {
        val vm = vm()
        vm.addSong(1, "Unsaved", "Hymnal")
        cancelDialogs()

        vm.saveScheduleAs()
        assertTrue(home.listFiles()?.none { it.name.endsWith(".cps") } ?: true)
    }

    @Test
    fun `a corrupt schedule file leaves the current service intact`() = runBlocking {
        val file = scheduleFile("broken.cps")
        file.writeText("this is not an encrypted schedule")
        chooseFile(file)

        val vm = vm()
        vm.addSong(1, "Still Here", "Hymnal")
        vm.loadSchedule()

        assertEquals(listOf("Still Here"), vm.titles, "a bad file must not wipe the loaded service")
    }

    @Test
    fun `a web page saved as a schedule is named to the operator, not reported`() = runBlocking {
        // CHURCH-PRESENTER-DESKTOP-9N: the file opened was an HTML page, decoded as a schedule.
        val file = scheduleFile("Sunday.cps")
        file.writeText("<!DOCTYPE html PUBLIC \"-//W3C//DTD XHTML 1.0//EN\"><html></html>")
        chooseFile(file)

        val vm = vm()
        vm.addSong(1, "Still Here", "Hymnal")
        vm.loadSchedule()

        assertEquals(ScheduleOpenFailure("Sunday.cps", unreadable = false), vm.openFailure)
        assertEquals(listOf("Still Here"), vm.titles)
    }

    @Test
    fun `a file that cannot be read is named to the operator as unreadable`() = runBlocking {
        // A folder exists but has no text to read -- the same IOException a file without permission gives.
        val folder = scheduleFile("Folder.cps").apply { mkdirs() }
        chooseFile(folder)

        val vm = vm()
        vm.loadSchedule()

        assertEquals(ScheduleOpenFailure("Folder.cps", unreadable = true), vm.openFailure)
    }

    @Test
    fun `a missing file is a no-op`() = runBlocking {
        chooseFile(File(home, "does-not-exist.cps"))
        val vm = vm()
        vm.addSong(1, "Still Here", "Hymnal")
        vm.loadSchedule()
        assertEquals(listOf("Still Here"), vm.titles)
    }

    @Test
    fun `an empty service round-trips to an empty service`() = runBlocking {
        val file = scheduleFile("empty.cps")
        chooseFile(file)

        vm().saveScheduleAs()
        val loader = vm()
        loader.addSong(1, "Will Be Replaced", "Hymnal")
        loader.loadSchedule()

        assertTrue(loader.scheduleItems.isEmpty())
    }

    // ── Save vs Save As ─────────────────────────────────────────────────────────

    @Test
    fun `save reuses the path chosen by the first save-as`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)

        val vm = vm()
        vm.addSong(1, "First", "Hymnal")
        vm.saveScheduleAs()

        // A second save must not re-prompt: point the dialog somewhere else and check it is unused.
        val decoy = scheduleFile("decoy.cps")
        chooseFile(decoy)
        vm.addSong(2, "Second", "Hymnal")
        vm.saveSchedule()

        assertFalse(decoy.exists(), "save should write to the remembered path, not re-prompt")

        chooseFile(file)
        val loader = vm()
        loader.loadSchedule()
        assertEquals(listOf("First", "Second"), loader.titles)
    }

    @Test
    fun `save with no path yet falls back to save-as`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)

        val vm = vm()
        vm.addSong(1, "First", "Hymnal")
        vm.saveSchedule() // never saved before

        assertTrue(file.exists(), "the first save must prompt and write")
    }

    // ── The name a new schedule is offered under ────────────────────────────────

    @Test
    fun `a new schedule is offered under today's date`() {
        assertEquals("2026-08-20-schedule.cps", vm().suggestedScheduleFileName(LocalDate.of(2026, 8, 20)))
    }

    @Test
    fun `the offered name is the one the dialog is given`() = runBlocking {
        val file = scheduleFile()
        val suggested = slot<String>()
        coEvery { chooser.save(any(), capture(suggested), any(), any()) } returns file.toPath()

        val vm = vm()
        vm.addSong(1, "First", "Hymnal")
        vm.saveScheduleAs()

        assertEquals(vm.suggestedScheduleFileName(), suggested.captured)
        assertTrue(
            suggested.captured.endsWith("-schedule.cps") && !suggested.captured.endsWith(".cps.cps"),
            "one extension, and the date in front of it: ${suggested.captured}",
        )
    }

    // ── Where the dialogs start ─────────────────────────────────────────────────

    @Test
    fun `Save As and Open start in the Schedules folder from settings`() = runBlocking {
        val folder = File(home, "Services").apply { mkdirs() }
        val savedFrom = slot<Path?>()
        val openedFrom = slot<Path?>()
        coEvery { chooser.save(captureNullable(savedFrom), any(), any(), any()) } returns null
        coEvery { chooser.chooseSingle(captureNullable(openedFrom), any(), any(), any()) } returns null

        val vm = ScheduleViewModel(scheduleFolder = { folder.path }).also { created.add(it) }
        vm.saveScheduleAs()
        vm.loadSchedule()

        assertEquals(folder.toPath(), savedFrom.captured)
        assertEquals(folder.toPath(), openedFrom.captured)
    }

    @Test
    fun `with no Schedules folder, or one that has gone, the dialogs start where they always did`() {
        assertEquals(null, vm().scheduleDialogStart(), "blank leaves the chooser its own start, the home folder")

        val gone = File(home, "Moved Away").path
        val vm = ScheduleViewModel(scheduleFolder = { gone }).also { created.add(it) }
        assertEquals(null, vm.scheduleDialogStart())
    }

    @Test
    fun `a follower instance refuses to open a schedule file`() = runBlocking {
        val file = scheduleFile()
        chooseFile(file)
        val saver = vm()
        saver.addSong(1, "Saved", "Hymnal")
        saver.saveScheduleAs()

        val follower = vm()
        follower.followRemoteSchedule(emptyList())
        follower.loadSchedule()

        assertTrue(follower.scheduleItems.isEmpty(), "a follower's schedule is driven by its primary")
    }
}
