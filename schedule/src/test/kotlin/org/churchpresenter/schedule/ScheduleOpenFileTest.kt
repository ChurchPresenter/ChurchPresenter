package org.churchpresenter.schedule

import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScheduleOpenFileTest {
    private lateinit var folder: File
    private var realHome: String? = null
    private val created = mutableListOf<ScheduleViewModel>()

    @BeforeTest
    fun setUp() {
        realHome = System.getProperty("user.home")
        folder = Files.createTempDirectory("cp-schedule-open-file").toFile()
        System.setProperty("user.home", folder.absolutePath)
    }

    @AfterTest
    fun tearDown() {
        created.forEach { runCatching { it.dispose() } }
        realHome?.let { System.setProperty("user.home", it) }
        folder.deleteRecursively()
    }

    private fun vm() = ScheduleViewModel().also { created.add(it) }

    private val commands = ScheduleFileCommands({}, {}, {})

    @Test
    fun `a schedule is opened from its path, with no dialog`() = runBlocking {
        val file = File(folder, "service.cps")
        val saver = vm()
        saver.addSong(1, "Amazing Grace", "Hymnal")
        saver.addLabel("Offering", "", "")
        file.writeText(saver.encodedSchedule())

        val loader = vm()
        loader.addSong(2, "Replaced", "Hymnal")
        assertTrue(loader.tabActions(commands).openScheduleFile(file.toPath()))
        assertEquals(
            listOf("Amazing Grace", "Offering"),
            loader.scheduleItems.map { it.displayText.substringAfter(" - ") },
        )
    }

    @Test
    fun `a path that is no schedule is named to the operator and leaves the service`() = runBlocking {
        val file = File(folder, "page.cps").apply { writeText("<html></html>") }
        val vm = vm()
        vm.addSong(1, "Still Here", "Hymnal")
        assertFalse(vm.openScheduleFile(file.toPath()))
        assertEquals(ScheduleOpenFailure("page.cps", unreadable = false), vm.openFailure)
        assertFalse(vm.openScheduleFile(File(folder, "missing.cps").toPath()))
        assertEquals(ScheduleOpenFailure("missing.cps", unreadable = true), vm.openFailure)
        assertEquals(1, vm.scheduleItems.size)
    }

    @Test
    fun `files are added as Add Files adds them, naming the ones it cannot use`() = runBlocking {
        val media = File(folder, "intro.mp4").apply { writeText("") }
        val odd = File(folder, "notes.xyz").apply { writeText("") }
        val vm = vm()
        val skipped = vm.tabActions(commands).addFiles(listOf(media, odd))
        assertEquals(listOf("notes.xyz"), skipped)
        assertEquals(1, vm.scheduleItems.size)
    }
}
