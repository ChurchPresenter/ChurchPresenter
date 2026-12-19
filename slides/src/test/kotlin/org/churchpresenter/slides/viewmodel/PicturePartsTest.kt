package org.churchpresenter.slides.viewmodel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.slides.FakeSlidesOutput
import org.churchpresenter.slides.SlidesOutput
import org.churchpresenter.slides.solidImage
import org.churchpresenter.slides.tempDir
import java.awt.Color
import java.io.File
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PicturePartsTest {

    private val dir = tempDir("cp-picture-parts")
    private val state = PicturesState(null)
    private val navigator = PictureNavigator(state, PicturePlayback(state))
    private val live = PicturesLive(state)

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun fill(vararg names: String): List<File> {
        val files = names.map { File(dir, it).apply { writeText("x") } }
        state.images.addAll(files)
        return files
    }

    private class CuedOutput(val fake: FakeSlidesOutput = FakeSlidesOutput()) : SlidesOutput by fake {
        override val picturesCued: Boolean get() = true
    }

    @Test
    fun `a move with either end out of range changes nothing`() {
        val files = fill("a.jpg", "b.jpg")
        navigator.moveImage(0, 5)
        navigator.moveImage(5, 0)
        navigator.moveImage(0, -1)
        navigator.moveImage(-1, 0)
        assertEquals(files, state.images.toList())
        assertEquals(0, state.imageOrderVersion.value)
    }

    @Test
    fun `a move with nothing selected reorders and keeps the selection index`() {
        val (a, b, c) = fill("a.jpg", "b.jpg", "c.jpg")
        state.selectedImageIndex.value = 9
        navigator.moveImage(0, 2)
        assertEquals(listOf(b, c, a), state.images.toList())
        assertEquals(9, state.selectedImageIndex.value)
        assertEquals(1, state.imageOrderVersion.value)
    }

    @Test
    fun `going live on the last picture of no folder cues nothing next and adds no schedule row`() {
        val (_, b) = fill("a.jpg", "b.jpg")
        state.selectedImageIndex.value = 1
        val out = FakeSlidesOutput()
        val rows = mutableListOf<ScheduleItem>()
        live.goLive(out, onInstanceLinkSendProject = { rows += it }, onWentLive = { rows += it })
        assertEquals(b.absolutePath, out.selectedImagePath.value)
        assertNull(out.nextImagePath.value)
        assertEquals(Presenting.PICTURES, out.onAir.value)
        assertTrue(rows.isEmpty())
    }

    @Test
    fun `going live with a folder reports the row to both listeners`() {
        fill("a.jpg", "b.jpg")
        state.selectedFolder.value = dir
        val rows = mutableListOf<ScheduleItem>()
        live.goLive(FakeSlidesOutput(), onInstanceLinkSendProject = { rows += it }, onWentLive = { rows += it })
        assertEquals(2, rows.size)
        assertEquals(2, (rows.first() as ScheduleItem.PictureItem).imageCount)
    }

    @Test
    fun `a cued output is kept in step with the selection`() {
        val (_, b) = fill("a.jpg", "b.jpg")
        state.selectedImageIndex.value = 1
        val out = CuedOutput()
        live.syncWithPresenter(out)
        assertEquals(b.absolutePath, out.fake.selectedImagePath.value)
        assertNull(out.fake.nextImagePath.value)
    }

    @Test
    fun `a locked screen with no picture selected is left alone`() {
        fill("a.jpg")
        state.selectedImageIndex.value = 4
        val out = FakeSlidesOutput().apply { setScreenLock(0, Presenting.PICTURES) }
        live.syncWithPresenter(out)
        assertNull(out.selectedImagePath.value)
    }

    @Test
    fun `a picture added at a position goes there, and a second copy of a path does not`() {
        val (a, b) = fill("a.jpg", "b.jpg")
        val c = File(dir, "c.jpg")
        synchronized(state.imagesLock) {
            assertTrue(state.addUniqueLocked(c, 0))
            assertFalse(state.addUniqueLocked(File(dir, "a.jpg")))
        }
        assertEquals(listOf(c, a, b), state.images.toList())
    }

    @Test
    fun `a screen locked to something else is not kept in step`() {
        fill("a.jpg")
        val out = FakeSlidesOutput().apply { setScreenLock(0, Presenting.LYRICS) }
        live.syncWithPresenter(out)
        assertNull(out.selectedImagePath.value)
    }

    @Test
    fun `a decoder that fails on its own state is retried and its reason recorded`() = runTest {
        var calls = 0
        val thumbs = PictureThumbnails(state, Dispatchers.Unconfined) {
            calls++
            error("decoder closed")
        }
        val file = File(dir, "x.png").apply { writeText("x") }
        assertNotNull(thumbs.decodeThumbnail(file, attempts = 2))
        assertEquals(2, calls)
        assertEquals("decoder closed", state.thumbnailFailures[file])
    }

    @Test
    fun `a failure with no message is recorded by its type`() = runTest {
        val thumbs = PictureThumbnails(state, Dispatchers.Unconfined) { throw IOException() }
        val file = File(dir, "y.png").apply { writeText("x") }
        thumbs.decodeThumbnail(file)
        assertEquals("java.io.IOException", state.thumbnailFailures[file])
    }

    @Test
    fun `an unreadable file is retried before it is recorded as failed`() = runTest {
        val thumbs = PictureThumbnails(state, Dispatchers.Unconfined)
        val bad = File(dir, "broken.jpg").apply { writeText("not an image") }
        val report = thumbs.decodeThumbnail(bad, attempts = 2)
        assertNotNull(report)
        assertTrue("broken.jpg" !in report)
        assertTrue(bad in state.thumbnailFailures)
    }

    @Test
    fun `a picture too thin to scale still gets a thumbnail`() = runTest {
        val thumbs = PictureThumbnails(state, Dispatchers.Unconfined)
        val thin = solidImage(dir, "thin.png", Color.RED, width = 4000, height = 1)
        assertNull(thumbs.decodeThumbnail(thin, attempts = 2))
        assertTrue(thin !in state.thumbnailFailures)
    }

    @Test
    fun `a file the decoder cannot make an image of is retried and recorded as failed`() = runTest {
        var calls = 0
        val thumbs = PictureThumbnails(state, Dispatchers.Unconfined) {
            calls++
            throw IllegalArgumentException("not a picture")
        }
        val file = File(dir, "z.png").apply { writeText("x") }
        assertNotNull(thumbs.decodeThumbnail(file, attempts = 2))
        assertEquals(2, calls)
        assertEquals("not a picture", state.thumbnailFailures[file])
    }
}
