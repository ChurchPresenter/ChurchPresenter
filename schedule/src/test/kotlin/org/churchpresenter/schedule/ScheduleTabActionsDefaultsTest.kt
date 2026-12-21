package org.churchpresenter.schedule

import org.churchpresenter.core.models.schedule.CueAction
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.text.TextBackdrop
import org.churchpresenter.core.models.text.TextOutline
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `MainDesktop` holds a `ScheduleTabActions()` built from every default before the tab's own
 * `LaunchedEffect` publishes the real one — a placeholder state, live only for a moment, but real
 * production code all the same. Its every field is a no-op, so this asserts only that constructing
 * it and invoking each one does not throw.
 */
class ScheduleTabActionsDefaultsTest {

    @Test
    fun `every default action is a safe no-op`() {
        val actions = ScheduleTabActions()

        actions.newSchedule()
        actions.openSchedule()
        actions.saveSchedule()
        actions.saveScheduleAs()
        actions.removeSelected()
        actions.removeById("id")
        actions.clearSchedule()
        actions.moveSelectedToTop()
        actions.moveSelectedUp()
        actions.moveSelectedDown()
        actions.moveSelectedToBottom()
        actions.addLabel("text", "#FFFFFF", "#000000")
        actions.updateLabel("id", "text", "#FFFFFF", "#000000")
        actions.addBibleVerse("John", 3, 16, "text", "16-17", 43)
        actions.addSong(1, "title", "songbook", "songId")
        actions.addPicture("path", "name", 1, null)
        actions.addSinglePicture(File("picture.jpg"), 1)
        var ran = false
        actions.insertingAt(0) { ran = true }
        assertTrue(ran, "the default still runs the adds it is given")
        actions.addPresentation("path", "name", 1, "pptx")
        actions.addMedia("url", "title", "local", "")
        actions.addLowerThird("presetId", "label", true, 1_000L)
        actions.addAnnouncement(
            "text", "#FFFFFF", "#000000", 48, "Arial",
            false, false, false, false, "#000000", 100, 78,
            "center", "center", "SLIDE_FROM_BOTTOM", 500, 0,
            false, 0, 0, 0, "#FFFFFF", "", "duration",
            0, 0, 0, "HH:mm:ss", TextBackdrop(), TextOutline(), 0,
        )
        actions.addWebsite("url", "title")
        actions.updateWebsiteTitle("url", "title")
        actions.addScene("sceneId", "sceneName")
        actions.addDictionary("number", "word", "transliteration", "definition")
        actions.addCue(ScheduleItem.CueItem("cue", CueAction.BLANK))
        actions.addRow(ScheduleItem.LabelItem("row", "Welcome", "#FFFFFF", "#000000"), null)
        actions.selectItem("id")
        actions.setServiceStart("10:00")
        assertTrue(actions.currentTiming().isEmpty())
    }

    @Test
    fun `the default library actions find nothing to copy and copy nothing`() = kotlinx.coroutines.runBlocking {
        val actions = ScheduleTabActions()
        assertEquals(0, actions.libraryCopiesPending())
        actions.copyMediaIntoLibrary()
    }

    @Test
    fun `a view model's actions count and copy what its rows play from outside the library`() {
        val root = java.nio.file.Files.createTempDirectory("tab-actions-library").toFile()
        try {
            val media = File(root, "Media").apply { mkdirs() }
            val clip = File(root, "usb/clip.mp4").apply {
                parentFile.mkdirs()
                writeText("x")
            }
            val vm = ScheduleViewModel(mediaFolder = { media.absolutePath }, picturesFolder = { "" })
            vm.addOrPush(
                ScheduleItem.MediaItem(
                    id = "clip",
                    mediaUrl = clip.absolutePath,
                    mediaTitle = "clip",
                    mediaType = org.churchpresenter.settings.utils.Constants.MEDIA_TYPE_LOCAL,
                ),
            )
            val actions = vm.tabActions(ScheduleFileCommands({}, {}, {}))
            kotlinx.coroutines.runBlocking {
                assertEquals(1, actions.libraryCopiesPending())
                actions.copyMediaIntoLibrary()
                assertEquals(0, actions.libraryCopiesPending())
            }
            assertTrue(File(media, "clip.mp4").isFile)
        } finally {
            root.deleteRecursively()
        }
    }
}
