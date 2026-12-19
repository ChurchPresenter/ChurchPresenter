package org.churchpresenter.schedule

import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.utils.Constants
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Copying what a schedule plays into the Media and Pictures folders -- on real temp folders. */
class ScheduleMediaLibraryTest {

    private val root: File = Files.createTempDirectory("schedule-media-library").toFile()
    private val usb = File(root, "usb").apply { mkdirs() }
    private val media = File(root, "Media").apply { mkdirs() }
    private val pictures = File(root, "Pictures").apply { mkdirs() }

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    private fun file(dir: File, name: String, text: String = name) = File(dir, name).apply {
        parentFile.mkdirs()
        writeText(text)
    }

    private fun clip(path: File, subtitle: File? = null) = ScheduleItem.MediaItem(
        id = path.name,
        mediaUrl = path.absolutePath,
        mediaTitle = path.name,
        mediaType = Constants.MEDIA_TYPE_LOCAL,
        subtitleUrl = subtitle?.absolutePath.orEmpty(),
    )

    private fun folderRow(dir: File, image: File? = null) = ScheduleItem.PictureItem(
        id = dir.name + (image?.name ?: ""),
        folderPath = dir.absolutePath,
        folderName = dir.name,
        imageCount = 2,
        imagePath = image?.absolutePath.orEmpty(),
    )

    private fun run(vararg items: ScheduleItem): List<ScheduleItem> {
        val plan = ScheduleMediaLibrary.plan(items.toList(), media, pictures)
        ScheduleMediaLibrary.copy(plan)
        return plan.items
    }

    @Test
    fun `a clip from outside is copied into Media with its subtitles, and the row points at the copy`() {
        val video = file(usb, "sermon.mp4")
        val subs = file(usb, "sermon.srt")
        val row = run(clip(video, subs)).single() as ScheduleItem.MediaItem
        assertEquals(File(media, "sermon.mp4").absolutePath, row.mediaUrl)
        assertEquals(File(media, "sermon.srt").absolutePath, row.subtitleUrl)
        assertEquals("sermon.mp4", File(row.mediaUrl).readText())
    }

    @Test
    fun `a picture folder is copied whole, and a single picture alone into a folder of its name`() {
        val slides = File(usb, "Slides").apply { mkdirs() }
        file(slides, "a.jpg")
        val b = file(slides, "b.jpg")
        val (whole, single) = run(folderRow(slides), folderRow(slides, b)).map { it as ScheduleItem.PictureItem }
        assertEquals(File(pictures, "Slides").absolutePath, whole.folderPath)
        assertTrue(File(pictures, "Slides/a.jpg").isFile && File(pictures, "Slides/b.jpg").isFile)
        assertEquals(File(pictures, "Slides/b.jpg").absolutePath, single.imagePath)
    }

    @Test
    fun `what is already in the library, a web address and a missing file are left alone`() {
        val inside = file(media, "intro.mp4")
        val web = ScheduleItem.MediaItem("w", "https://youtu.be/x", "Web", Constants.MEDIA_TYPE_URL)
        val gone = clip(File(usb, "gone.mp4"))
        val plan = ScheduleMediaLibrary.plan(listOf(clip(inside), web, gone), media, pictures)
        assertTrue(plan.isEmpty)
        assertEquals(listOf(clip(inside), web, gone), plan.items)
    }

    @Test
    fun `a different file of the same name gets a numbered name, the same file is reused`() {
        file(media, "song.mp3", "older")
        val sameName = file(usb, "song.mp3", "newer one")
        val row = run(clip(sameName)).single() as ScheduleItem.MediaItem
        assertEquals(File(media, "song (2).mp3").absolutePath, row.mediaUrl)
        assertEquals("older", File(media, "song.mp3").readText())

        val identical = file(File(usb, "copy"), "intro.mp4", "same")
        file(media, "intro.mp4", "same")
        val reused = ScheduleMediaLibrary.plan(listOf(clip(identical)), media, pictures)
        assertTrue(reused.isEmpty, "a file of the same name and size is the one already there")
        assertEquals(File(media, "intro.mp4").absolutePath, (reused.items.single() as ScheduleItem.MediaItem).mediaUrl)
    }

    @Test
    fun `no library folder set means nothing is copied there`() {
        val video = file(usb, "x.mp4")
        val plan = ScheduleMediaLibrary.plan(listOf(clip(video)), mediaDir = null, picturesDir = null)
        assertTrue(plan.isEmpty)
    }

    @Test
    fun `copying a file that is already there with the same size writes nothing again`() {
        val video = file(usb, "again.mp4")
        run(clip(video))
        val copy = File(media, "again.mp4")
        val stamp = copy.lastModified().also { copy.setLastModified(it - 60_000) }
        val second = ScheduleMediaLibrary.plan(listOf(clip(video)), media, pictures)
        ScheduleMediaLibrary.copy(second)
        assertEquals(stamp - 60_000, copy.lastModified(), "the copy already in the library is kept as it is")
    }

    @Test
    fun `a picture folder already inside the library is left alone`() {
        val inside = File(pictures, "Slides").apply { mkdirs() }
        file(inside, "a.jpg")
        val row = run(folderRow(inside)).single() as ScheduleItem.PictureItem
        assertEquals(inside.absolutePath, row.folderPath)
    }

    @Test
    fun `a single picture whose file is gone is left alone`() {
        val slides = File(usb, "Gone").apply { mkdirs() }
        val row = run(folderRow(slides, File(slides, "missing.jpg"))).single() as ScheduleItem.PictureItem
        assertEquals(slides.absolutePath, row.folderPath)
    }

    @Test
    fun `two clips of the same name from different folders each get a place of their own`() {
        val a = file(File(usb, "one"), "song.mp4", "aaa")
        val b = file(File(usb, "two"), "song.mp4", "bbbb")
        val rows = run(clip(a).copy(id = "a"), clip(b).copy(id = "b")).map { (it as ScheduleItem.MediaItem).mediaUrl }
        assertEquals(2, rows.toSet().size)
        assertEquals(setOf("aaa", "bbbb"), rows.map { File(it).readText() }.toSet())
    }

    @Test
    fun `the schedule counts what is outside the library and copies it, pointing its rows at the copies`() {
        val video = file(usb, "count.mp4")
        val vm = ScheduleViewModel(mediaFolder = { media.absolutePath }, picturesFolder = { pictures.absolutePath })
        vm.addOrPush(clip(video))
        kotlinx.coroutines.runBlocking {
            assertEquals(1, vm.libraryCopiesPending())
            assertEquals(1, vm.copyMediaIntoLibrary())
            assertEquals(0, vm.libraryCopiesPending(), "nothing is left outside once the rows follow the copies")
            assertEquals(0, vm.copyMediaIntoLibrary(), "and a second pass has nothing to copy")
        }
        val row = vm.scheduleItems.single() as ScheduleItem.MediaItem
        assertEquals(File(media, "count.mp4").absolutePath, row.mediaUrl)
    }

    @Test
    fun `a schedule with no library folders set copies nothing`() {
        val vm = ScheduleViewModel()
        vm.addOrPush(clip(file(usb, "nofolder.mp4")))
        kotlinx.coroutines.runBlocking {
            assertEquals(0, vm.libraryCopiesPending())
            assertEquals(0, vm.copyMediaIntoLibrary())
        }
    }
}
