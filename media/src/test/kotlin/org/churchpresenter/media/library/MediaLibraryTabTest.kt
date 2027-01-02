@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.media.library

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.media.FakeMediaOutput
import org.churchpresenter.media.tabs.LocalMediaVlcPlayers
import org.churchpresenter.media.tabs.MEDIA_SET_AS_BACKGROUND_TAG
import org.churchpresenter.media.tabs.MediaLabel
import org.churchpresenter.media.tabs.MediaReports
import org.churchpresenter.media.tabs.MediaTab
import org.churchpresenter.media.tabs.mediaTab
import org.churchpresenter.media.viewmodel.LocalMediaViewModel
import org.churchpresenter.media.viewmodel.MediaViewModel
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.testing.FakeFileChooser
import org.churchpresenter.theme.ChurchPresenterTheme
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MediaLibraryTabTest {

    private val fixture = LibraryFixture()
    private val output = FakeMediaOutput()
    private val chooser = FakeFileChooser(answer = null)
    private val presets = mutableListOf<String>()

    @AfterTest
    fun cleanUp() = fixture.close()

    private fun library(drive: ComposeUiTest.(MediaViewModel, MediaReports) -> Unit) {
        fixture.save()
        mediaTab(
            presenterManager = output,
            fileChooser = chooser,
            onSavePreset = { url, _, _ -> presets += url },
            libraryLayout = true,
        ) { vm, reports ->
            with(fixture) { awaitLibrary() }
            drive(vm, reports)
        }
    }

    private fun ComposeUiTest.openMenu(name: String) = press(onNodeWithContentDescription("More for $name"))
    private fun ComposeUiTest.field() = onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))
    private fun ComposeUiTest.confirmRename() = onNode(hasText("Rename") and hasClickAction())
    private fun ComposeUiTest.shown(name: String) =
        onAllNodesWithContentDescription(name).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `picking a clip loads it`() = library { vm, _ ->
        press(tile("Blue Waves.mp4"))
        assertEquals(fixture.waves, vm.mediaUrl)
        assertNull(output.currentMedia)
    }

    @Test
    fun `a clip goes live and comes off`() = library { vm, _ ->
        press(tile("Blue Waves.mp4"))
        press(onNodeWithContentDescription(MediaLabel.GO_LIVE))
        assertEquals(fixture.waves, output.mediaOnAir)
        onNodeWithText("LIVE").assertExists()
        press(onNodeWithContentDescription("Take off screen"))
        assertTrue(output.clearDisplayRequested.value)
        assertFalse(vm.isPlaying)
    }

    @Test
    fun `picking another clip leaves the live one alone until it goes live`() = library { vm, _ ->
        press(tile("Blue Waves.mp4"))
        press(onNodeWithContentDescription(MediaLabel.GO_LIVE))
        press(tile("Gold Particles.mp4"))
        assertEquals(fixture.waves, vm.mediaUrl)
        onNodeWithText("Blue Waves.mp4 is on screen. Go live to switch to this one.").assertExists()
        press(onNodeWithContentDescription(MediaLabel.GO_LIVE))
        assertEquals(fixture.gold, output.mediaOnAir)
        assertEquals(fixture.gold, vm.mediaUrl)
    }

    @Test
    fun `the clip that was waiting loads once the screen is clear`() = library { vm, _ ->
        press(tile("Blue Waves.mp4"))
        press(onNodeWithContentDescription(MediaLabel.GO_LIVE))
        press(tile("Gold Particles.mp4"))
        output.onAir.value = Presenting.NONE
        waitForIdle()
        assertEquals(fixture.gold, vm.mediaUrl)
    }

    @Test
    fun `the go live key takes the picked clip`() = library { _, _ ->
        press(tile("Gold Particles.mp4"))
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(fixture.gold, output.mediaOnAir)
    }

    @Test
    fun `the schedule and a preset get the picked clip`() = library { _, reports ->
        press(tile("Amazing Grace.mp3"))
        press(onNodeWithContentDescription(MediaLabel.ADD_TO_SCHEDULE))
        press(onNodeWithContentDescription("Save preset"))
        assertEquals(Triple(fixture.hymn, "Amazing Grace.mp3", "audio"), reports.scheduled.single())
        assertEquals(listOf(fixture.hymn), presets)
    }

    @Test
    fun `nothing can go live before a clip is picked`() = library { _, _ ->
        onNodeWithText(MediaLabel.NO_SOURCE).assertExists()
        onNodeWithContentDescription(MediaLabel.GO_LIVE).assertIsNotEnabled()
        onNodeWithContentDescription(MediaLabel.ADD_TO_SCHEDULE).assertIsNotEnabled()
    }

    @Test
    fun `the star keeps a favorite`() = library { _, _ ->
        onNodeWithContentDescription("Remove Blue Waves.mp4 from favorites").assertIsOn()
        press(onNodeWithContentDescription("Remove Blue Waves.mp4 from favorites"))
        onNodeWithText("Favorites  1").assertExists()
        onNodeWithContentDescription("Add Blue Waves.mp4 to favorites").assertIsOff()
        assertEquals(false, fixture.load().item(fixture.waves)?.favorite)
    }

    @Test
    fun `a clip's menu files it, by its button or a right-click`() = library { vm, _ ->
        openMenu("Blue Waves.mp4")
        press(onAllNodesWithText("Music").onLast())
        assertEquals("Music", fixture.load().item(fixture.waves)?.category)
        rightClick(tile("Blue Waves.mp4"))
        assertEquals("", vm.mediaUrl, "a right-click does not pick the clip")
        press(onAllNodesWithText("No category").onLast())
        assertNull(fixture.load().item(fixture.waves)?.category)
    }

    @Test
    fun `a clip is renamed without its ending`() = library { _, _ ->
        openMenu("Blue Waves.mp4")
        press(onNodeWithText("Rename"))
        field().performTextReplacement("")
        confirmRename().assertIsNotEnabled()
        field().performTextReplacement("Ocean")
        press(confirmRename())
        assertTrue(shown("Ocean.mp4"))
        assertEquals("Ocean.mp4", fixture.load().item(fixture.waves)?.name)
    }

    @Test
    fun `a rename can be cancelled`() = library { _, _ ->
        openMenu("Blue Waves.mp4")
        press(onNodeWithText("Rename"))
        press(onNodeWithText("Cancel"))
        onAllNodes(isDialog()).assertCountEquals(0)
        assertTrue(shown("Blue Waves.mp4"))
    }

    @Test
    fun `a clip is removed from the library, not from the disk`() = library { _, _ ->
        openMenu("Blue Waves.mp4")
        press(onNodeWithText("Remove from library"))
        assertFalse(shown("Blue Waves.mp4"))
        assertTrue(File(fixture.waves).exists())
    }

    @Test
    fun `a category and a type narrow the library`() = library { _, _ ->
        press(onNodeWithText("Favorites  2"))
        assertTrue(shown("Blue Waves.mp4"))
        assertFalse(shown("Gold Particles.mp4"))
        press(onNodeWithText("All file types"))
        press(onAllNodesWithText("Audio").onLast())
        onNodeWithText("No media matches this search or category.").assertExists()
        press(onNodeWithText("Show everything"))
        assertTrue(shown("Gold Particles.mp4"))
    }

    @Test
    fun `typing in the search never plays the clip`() = library { vm, _ ->
        press(tile("Blue Waves.mp4"))
        val search = onAllNodes(hasSetTextAction()).onFirst()
        press(search)
        search.performTextInput("gold")
        search.performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()
        assertFalse(vm.isPlaying)
        assertTrue(shown("Gold Particles.mp4"))
        assertFalse(shown("Welcome Loop.mp4"))
    }

    @Test
    fun `a new category is added with Enter and left with Escape`() = library { _, _ ->
        press(onNodeWithText("New category"))
        onAllNodes(hasSetTextAction()).onLast().performTextInput("Kids")
        onAllNodes(hasSetTextAction()).onLast().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithText("Kids  0").assertExists()
        press(onNodeWithText("New category"))
        onAllNodes(hasSetTextAction()).onLast().performTextInput("Oops")
        onAllNodes(hasSetTextAction()).onLast().performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithText("New category").assertExists()
        assertEquals(listOf("Announcements", "Backgrounds", "Music", "Kids"), fixture.load().categories)
    }

    @Test
    fun `clicking away leaves the new category`() = library { _, _ ->
        press(onNodeWithText("New category"))
        press(onAllNodes(hasSetTextAction()).onFirst())
        onNodeWithText("New category").assertExists()
    }

    @Test
    fun `a category is renamed, but not to another's name`() = library { _, _ ->
        rightClick(onNodeWithText("Backgrounds  2"))
        press(onNodeWithText("Rename"))
        field().performTextReplacement("music")
        confirmRename().assertIsNotEnabled()
        field().performTextReplacement("Loops")
        press(confirmRename())
        onNodeWithText("Loops  2").assertExists()
    }

    @Test
    fun `a category is deleted at once, and its clips stay`() = library { _, _ ->
        press(onNodeWithText("Music  1"))
        press(onNodeWithContentDescription("Delete Music"))
        onAllNodes(isDialog()).assertCountEquals(0)
        onNodeWithText("All  7").assertExists()
        rightClick(onNodeWithText("Backgrounds  2"))
        press(onNodeWithText("Delete"))
        onAllNodes(isDialog()).assertCountEquals(0)
        onNodeWithText("No category  5").assertExists()
        assertEquals(listOf("Announcements"), fixture.load().categories)
    }

    @Test
    fun `the size of the thumbnails is kept`() = library { _, _ ->
        onNodeWithContentDescription("Size").performSemanticsAction(SemanticsActions.SetProgress) { it(240f) }
        waitForIdle()
        assertEquals(240, fixture.load().tileWidth)
    }

    @Test
    fun `the preview grows and goes back`() = library { _, _ ->
        press(tile("Blue Waves.mp4"))
        press(onNodeWithContentDescription("Make preview bigger"))
        assertFalse(shown("Gold Particles.mp4"))
        press(onNodeWithText("Make smaller"))
        assertTrue(shown("Gold Particles.mp4"))
    }

    @Test
    fun `import asks for files, and opens nothing when none are picked`() = library { _, _ ->
        press(onNodeWithText("Import"))
        assertEquals(1, chooser.callCount)
        onAllNodes(isDialog()).assertCountEquals(0)
    }

    @Test
    fun `a clip from the schedule goes by its title there`() {
        fixture.save()
        val item = ScheduleItem.MediaItem(id = "1", mediaUrl = "rtsp://hall/2", mediaTitle = "Lobby", mediaType = "url")
        mediaTab(presenterManager = output, selectedMediaItem = item, libraryLayout = true) { _, _ ->
            with(fixture) { awaitLibrary() }
            onNodeWithText("Lobby").assertExists()
        }
    }

    @Test
    fun `without an output there is nothing to go live on`() {
        fixture.save()
        mediaTab(libraryLayout = true) { vm, _ ->
            with(fixture) { awaitLibrary() }
            press(tile("Amazing Grace.mp3"))
            assertEquals(fixture.hymn, vm.mediaUrl)
            assertFalse(shown(MediaLabel.GO_LIVE))
            assertFalse(shown("Save preset"))
        }
    }

    @Test
    fun `a picked video can be the background, and a sound cannot`() {
        fixture.save()
        mediaTab(libraryLayout = true, backgroundTargets = emptyList()) { _, _ ->
            with(fixture) { awaitLibrary() }
            onNodeWithTag(MEDIA_SET_AS_BACKGROUND_TAG).assertIsNotEnabled()
            press(tile("Amazing Grace.mp3"))
            onNodeWithTag(MEDIA_SET_AS_BACKGROUND_TAG).assertIsNotEnabled()
            press(tile("Blue Waves.mp4"))
            onNodeWithTag(MEDIA_SET_AS_BACKGROUND_TAG).assertIsEnabled()
        }
    }

    @Test
    fun `the seek bar moves a clip once its length is known`() = library { vm, _ ->
        press(tile("Blue Waves.mp4"))
        onNodeWithContentDescription("Seek media").assertIsNotEnabled()
        vm.position.setDuration(25_000L)
        vm.position.setCurrentPosition(5_000L)
        waitForIdle()
        onNodeWithContentDescription("Seek media").performSemanticsAction(SemanticsActions.SetProgress) { it(10f) }
        waitForIdle()
        assertEquals(10_000L, vm.currentPosition)
    }

    @Test
    fun `a clip stays live while the preview is made bigger`() = library { vm, _ ->
        press(tile("Blue Waves.mp4"))
        press(onNodeWithContentDescription(MediaLabel.GO_LIVE))
        vm.position.setDuration(25_000L)
        vm.position.setCurrentPosition(5_000L)
        press(onNodeWithContentDescription("Make preview bigger"))
        assertTrue(shown("Take off screen"))
        assertEquals(fixture.waves, output.mediaOnAir)
    }

    @Test
    fun `the star of any clip is reached by the pointer`() = library { _, _ ->
        assertFalse(shown("Add Gold Particles.mp4 to favorites"))
        tile("Gold Particles.mp4").performMouseInput { moveTo(center) }
        waitForIdle()
        press(onNodeWithContentDescription("Add Gold Particles.mp4 to favorites"))
        assertEquals(true, fixture.load().item(fixture.gold)?.favorite)
    }

    @Test
    fun `a category left behind is renamed without moving the view`() = library { _, _ ->
        press(onNodeWithText("Backgrounds  2"))
        rightClick(onNodeWithText("Backgrounds  2"))
        press(onNodeWithText("Rename"))
        press(onNodeWithText("Cancel"))
        rightClick(onNodeWithText("Music  1"))
        press(onNodeWithText("Delete"))
        assertTrue(shown("Blue Waves.mp4"))
        assertFalse(shown("Welcome Loop.mp4"))
    }

    @Test
    fun `new settings and another output are followed`() {
        fixture.save()
        val vm = MediaViewModel()
        var settings by mutableStateOf(AppSettings())
        var target by mutableStateOf(output)
        var onSave by mutableStateOf<((String, String, String) -> Unit)?>(null)
        var onAdd by mutableStateOf<((String, String, String, String) -> Unit)?>(null)
        runComposeUiTest {
            setContent {
                ChurchPresenterTheme {
                    CompositionLocalProvider(LocalMediaViewModel provides vm, LocalMediaVlcPlayers provides false) {
                        MediaTab(
                            appSettings = settings,
                            presenterManager = target,
                            onSavePreset = onSave,
                            onAddToSchedule = onAdd,
                            vlcAvailable = true,
                        )
                    }
                }
            }
            with(fixture) { awaitLibrary() }
            press(tile("Blue Waves.mp4"))
            assertFalse(shown(MediaLabel.ADD_TO_SCHEDULE))
            val other = FakeMediaOutput()
            settings = settings.copy(mediaStorageDirectory = "/elsewhere")
            target = other
            onSave = { url, _, _ -> presets += url }
            onAdd = { url, _, _, _ -> presets += url }
            waitForIdle()
            press(onNodeWithContentDescription("Save preset"))
            press(onNodeWithContentDescription(MediaLabel.ADD_TO_SCHEDULE))
            press(onNodeWithContentDescription(MediaLabel.GO_LIVE))
            assertEquals(listOf(fixture.waves, fixture.waves), presets)
            assertEquals(fixture.waves, other.mediaOnAir)
            assertNull(output.currentMedia)
        }
    }

    @Test
    fun `an empty library says how to fill it`() {
        fixture.save(emptyList())
        mediaTab(libraryLayout = true, width = 480.dp) { _, _ ->
            waitUntil { onAllNodesWithText("Nothing here yet").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Import videos and audio, or drop files here.").assertExists()
            onAllNodesWithText("Show everything").assertCountEquals(0)
        }
    }
}
