@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.media.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.churchpresenter.media.FakeMediaOutput
import org.churchpresenter.media.library.LibraryFixture
import org.churchpresenter.media.library.LibraryItem
import org.churchpresenter.media.library.LibraryThumbnails
import org.churchpresenter.media.library.MediaImport
import org.churchpresenter.media.library.MediaImportContent
import org.churchpresenter.media.library.SuggestedCategories
import org.churchpresenter.media.library.press
import org.churchpresenter.media.library.rightClick
import org.churchpresenter.media.library.tile
import org.churchpresenter.media.tabs.MediaLabel
import org.churchpresenter.media.tabs.mediaTab
import org.churchpresenter.media.utils.MediaProbe
import org.churchpresenter.sharedui.screenshot.bothThemes
import org.churchpresenter.sharedui.screenshot.captureComponent
import org.churchpresenter.sharedui.screenshot.captureTo
import kotlin.test.AfterTest
import kotlin.test.Test

class MediaLibraryScreenshotTest {

    private val fixture = LibraryFixture()

    @AfterTest
    fun cleanUp() = fixture.close()

    private fun shoot(
        name: String,
        width: Dp? = null,
        rootIndex: Int = 0,
        items: List<LibraryItem> = fixture.items,
        drive: ComposeUiTest.() -> Unit = {},
    ) =
        bothThemes(SECTION, name) { mode, file ->
            fixture.save(items)
            mediaTab(
                presenterManager = FakeMediaOutput(),
                onSavePreset = { _, _, _ -> },
                width = width,
                themeMode = mode,
                libraryLayout = true,
            ) { _, _ ->
                with(fixture) { awaitLibrary() }
                drive()
                captureTo(file, rootIndex)
            }
        }

    @Test
    fun `the library, with nothing picked`() = shoot("library")

    @Test
    fun `a clip picked`() = shoot("selected") { press(tile("Blue Waves.mp4")) }

    @Test
    fun `one clip live and another picked`() = shoot("live") {
        press(tile("Blue Waves.mp4"))
        press(onNodeWithContentDescription(MediaLabel.GO_LIVE))
        press(tile("Gold Particles.mp4"))
    }

    @Test
    fun `one category on show`() = shoot("category") { press(onNodeWithText("Backgrounds  2")) }

    @Test
    fun `nothing matches`() = shoot("no_match") {
        press(onNodeWithText("Favorites  2"))
        press(onNodeWithText("All file types"))
        press(onNodeWithText("Audio"))
    }

    @Test
    fun `a clip's menu`() = shoot("clip_menu", rootIndex = 1) { rightClick(tile("Blue Waves.mp4")) }

    @Test
    fun `a category's menu`() = shoot("category_menu", rootIndex = 1) { rightClick(onNodeWithText("Music  1")) }

    @Test
    fun `renaming a clip`() = shoot("rename", rootIndex = 1) {
        press(onNodeWithContentDescription("More for Blue Waves.mp4"))
        press(onNodeWithText("Rename"))
    }

    @Test
    fun `the preview made bigger`() = shoot("preview_large") {
        press(tile("Blue Waves.mp4"))
        press(onNodeWithContentDescription("Make preview bigger"))
    }

    @Test
    fun `a narrow panel`() = shoot("narrow", width = 480.dp, items = fixture.items.take(FEW)) {
        press(tile("Welcome Loop.mp4"))
    }

    @Test
    fun `an empty library`() = bothThemes(SECTION, "empty") { mode, file ->
        fixture.save(emptyList())
        mediaTab(presenterManager = FakeMediaOutput(), themeMode = mode, libraryLayout = true) { _, _ ->
            waitUntil { onAllNodesWithText("Nothing here yet").fetchSemanticsNodes().isNotEmpty() }
            captureTo(file)
        }
    }

    @Test
    fun `the import window`() = importWindow(
        "import",
        listOf(fixture.waves, fixture.gold, fixture.hymn, fixture.welcome, fixture.camp, LibraryFixture.CAMERA),
    )

    @Test
    fun `the import window with nothing new`() = importWindow("import_empty", emptyList())

    private fun importWindow(name: String, paths: List<String>) {
        val categories = listOf("Announcements", "Backgrounds", "Music")
        val import = MediaImport(
            CoroutineScope(Dispatchers.Unconfined),
            SuggestedCategories("Music", "Backgrounds"),
            Dispatchers.Unconfined,
        ) { MediaProbe(SECONDS, hasSound = it != fixture.waves && it != fixture.gold) }
        import.add(paths, emptySet(), categories)
        val videos = paths.filter { it.endsWith(".mp4") }
        captureComponent(
            SECTION,
            name,
            drive = {
                waitUntil(timeoutMillis = WAIT_MS) { videos.all { LibraryThumbnails.known(it) != null } }
                waitForIdle()
            },
        ) {
            Box(Modifier.requiredSize(720.dp, 560.dp)) { MediaImportContent(import, categories, {}, {}, {}, {}) }
        }
    }

    private companion object {
        const val SECTION = "mediaLibrary"
        const val SECONDS = 25
        const val FEW = 4
        const val WAIT_MS = 10_000L
    }
}
