package org.churchpresenter.schedule

import kotlinx.coroutines.runBlocking
import org.churchpresenter.core.models.schedule.ScheduleItem
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScheduleEdgeCasesTest {
    private lateinit var folder: File
    private var realHome: String? = null
    private val created = mutableListOf<ScheduleViewModel>()

    @BeforeTest
    fun setUp() {
        realHome = System.getProperty("user.home")
        folder = Files.createTempDirectory("cp-schedule-edges").toFile()
        System.setProperty("user.home", folder.absolutePath)
    }

    @AfterTest
    fun tearDown() {
        created.forEach { runCatching { it.dispose() } }
        realHome?.let { System.setProperty("user.home", it) }
        folder.deleteRecursively()
    }

    private fun vm() = ScheduleViewModel().also { created.add(it) }

    private fun song(n: Int) = ScheduleItem.SongItem("s$n", n, "Song $n", "Hymns")

    @Test
    fun `zooming stops at the densest and the loosest rungs`() {
        assertEquals(ScheduleDensity.EXTRA_DETAILED.percent, scheduleZoomIn(ScheduleDensity.EXTRA_DETAILED.percent))
        assertEquals(ScheduleDensity.EXTRA_COMPACT.percent, scheduleZoomOut(ScheduleDensity.EXTRA_COMPACT.percent))
    }

    @Test
    fun `dropped pictures count their folder, a folder of them is one row, and the rest is by type or skipped`() {
        val pics = File(folder, "pics").apply { mkdirs() }
        val a = File(pics, "a.jpg").apply { writeText("x") }
        File(pics, "b.PNG").writeText("x")
        File(pics, "notes.txt").writeText("x")
        File(pics, "more.jpg").mkdirs()
        val clip = File(folder, "clip.mp4").apply { writeText("x") }
        val odd = File(folder, "thing.xyz").apply { writeText("x") }
        val orphan = File(folder, "gone/x.jpg")
        val items = readDroppedFiles(listOf(pics, a, File("loose.jpg"), orphan, clip, odd))
        assertEquals(
            listOf(
                DroppedItem.PictureFolder(pics, 2),
                DroppedItem.Picture(a, 2),
                DroppedItem.Picture(File("loose.jpg"), 1),
                DroppedItem.Picture(orphan, 1),
                DroppedItem.ByType(clip, DroppedFileAction.MEDIA),
                DroppedItem.Skipped(odd),
            ),
            items,
        )
    }

    @Test
    fun `a label, a cue and a ministry row are never on screen`() {
        assertFalse(ScheduleItem.LabelItem("l", "Welcome", "#FFFFFF", "#000000").canBeOnScreen())
        assertFalse(ScheduleItem.CueItem("c", "start").canBeOnScreen())
        assertFalse(ScheduleItem.MinistryItem("m", "Prayer").canBeOnScreen())
        assertTrue(song(1).canBeOnScreen())
    }

    @Test
    fun `a move to no place, or to where it is, changes nothing`() {
        val vm = vm()
        vm.addSong(1, "Song 1", "Hymns")
        vm.addSong(2, "Song 2", "Hymns")
        val before = vm.scheduleItems.map { it.id }
        vm.moveItem(0, 5)
        vm.moveItem(-1, 0)
        vm.moveItem(1, 1)
        assertEquals(before, vm.scheduleItems.map { it.id })
    }

    @Test
    fun `a schedule followed from a primary is neither reordered nor replaced by a file`() = runBlocking {
        val vm = vm()
        vm.followRemoteSchedule(listOf(song(1), song(2)))
        vm.moveItem(0, 1)
        assertEquals(listOf("s1", "s2"), vm.scheduleItems.map { it.id })
        assertFalse(vm.openScheduleFile(File(folder, "any.cps").toPath()))
    }
}
