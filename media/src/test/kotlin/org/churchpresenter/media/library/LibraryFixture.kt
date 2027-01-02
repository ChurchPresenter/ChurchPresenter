@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.media.library

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import org.churchpresenter.core.models.io.LatestWriteQueue
import org.churchpresenter.media.utils.VideoFirstFrame
import org.churchpresenter.settings.utils.Constants
import java.awt.Color
import java.awt.GradientPaint
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/** A saved library of made-up clips, whose stills are already cached so neither ffmpeg nor VLC runs. */
internal class LibraryFixture : AutoCloseable {
    private val dir = Files.createTempDirectory("cp-library").toFile()
    private val saved = File(System.getProperty("user.home"), ".churchpresenter/media_library.json")
    private val stills = mutableListOf<File>()

    val welcome = clip("Welcome Loop.mp4", Color(0xB0, 0x3A, 0x5B), Color(0xE8, 0xA0, 0x5C))
    val gold = clip("Gold Particles.mp4", Color(0x8A, 0x5A, 0x12), Color(0x1A, 0x10, 0x05))
    val waves = clip("Blue Waves.mp4", Color(0x12, 0x3C, 0x80), Color(0x50, 0xB4, 0xE0))
    val camp = clip("Youth Camp Announcement.mp4", Color(0x10, 0x60, 0x40), Color(0x90, 0xE8, 0xA0))
    val hymn: String = File(dir, "Amazing Grace.mp3").apply { createNewFile() }.absolutePath
    val deleted: String = File(dir, "Deleted Clip.mp4").absolutePath

    private fun clip(name: String, from: Color, to: Color): String {
        val file = File(dir, name).apply { writeText(name) }
        val still = VideoFirstFrame.cacheFileFor(file).apply { parentFile.mkdirs() }
        val image = BufferedImage(STILL_WIDTH, STILL_HEIGHT, BufferedImage.TYPE_INT_RGB)
        image.createGraphics().apply {
            paint = GradientPaint(0f, 0f, from, STILL_WIDTH.toFloat(), STILL_HEIGHT.toFloat(), to)
            fillRect(0, 0, STILL_WIDTH, STILL_HEIGHT)
            dispose()
        }
        ImageIO.write(image, "jpg", still)
        stills += still
        return file.absolutePath
    }

    fun item(path: String, category: String? = null, seconds: Int? = null, favorite: Boolean = false) =
        libraryItemOf(path).copy(category = category, seconds = seconds, favorite = favorite)

    val items = listOf(
        item(welcome, "Announcements", 30, favorite = true),
        item(gold, "Backgrounds", 12),
        item(waves, "Backgrounds", 25, favorite = true),
        item(camp, "Announcements", 42),
        item(hymn, "Music", 205),
        item(CAMERA),
        item(deleted),
    )

    private var shown = items

    fun save(items: List<LibraryItem> = this.items) {
        shown = items
        MediaLibraryStore().save(LibraryDocument(listOf("Announcements", "Backgrounds", "Music"), items))
        LatestWriteQueue.shared.flush(saved)
    }

    fun load(): LibraryDocument = checkNotNull(MediaLibraryStore().load())

    /** Waits for the library, its stills and the check for missing files. */
    fun ComposeUiTest.awaitLibrary() {
        waitUntil(timeoutMillis = WAIT_MS) {
            shown.none { it.path == deleted } ||
                onAllNodesWithText("File not found").fetchSemanticsNodes().isNotEmpty()
        }
        val videos = shown.filter { it.type == Constants.MEDIA_TYPE_LOCAL && it.path != deleted }
        waitUntil(timeoutMillis = WAIT_MS) { videos.all { LibraryThumbnails.known(it.path) != null } }
        waitForIdle()
    }

    override fun close() {
        LatestWriteQueue.shared.flush(saved)
        saved.delete()
        stills.forEach { it.delete() }
        dir.deleteRecursively()
    }

    companion object {
        const val CAMERA = "rtsp://camera.local/stream1"
        private const val STILL_WIDTH = 320
        private const val STILL_HEIGHT = 180
        private const val WAIT_MS = 10_000L
    }
}

internal fun ComposeUiTest.tile(name: String) = onAllNodesWithContentDescription(name).onFirst()

internal fun ComposeUiTest.press(node: SemanticsNodeInteraction) {
    node.performClick()
    waitForIdle()
}

internal fun ComposeUiTest.rightClick(node: SemanticsNodeInteraction) {
    node.performMouseInput {
        moveTo(center)
        press(MouseButton.Secondary)
        release(MouseButton.Secondary)
    }
    waitForIdle()
}
