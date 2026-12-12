package org.churchpresenter.sharedui.utils

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropTransferAction
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.churchpresenter.core.models.schedule.ScheduleItem
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** What a tab hands the schedule when it is dragged: a row, or files. */
@OptIn(InternalComposeUiApi::class)
class ScheduleDragTest {

    // Compose 1.13 builds an ImageBitmap only once its implementation is registered; no window does it here.
    init {
        registerSkikoComposeImplementation()
    }

    private val song = ScheduleItem.SongItem(id = "s1", songNumber = 42, title = "Amazing Grace", songbook = "Hymnal")

    @Test
    fun `a dragged row comes back as the same row`() {
        val drag = ScheduleItemTransferable(song)
        assertTrue(drag.carriesScheduleItem())
        assertSame(song, drag.scheduleItemOrNull())
        assertEquals(listOf(ScheduleItemFlavor), drag.transferDataFlavors.toList())
    }

    @Test
    fun `a row is not offered as anything else`() {
        val drag = ScheduleItemTransferable(song)
        assertFalse(drag.isDataFlavorSupported(DataFlavor.javaFileListFlavor))
        assertFailsWith<UnsupportedFlavorException> { drag.getTransferData(DataFlavor.stringFlavor) }
    }

    @Test
    fun `the row flavor stays inside the app`() {
        assertEquals(DataFlavor.javaJVMLocalObjectMimeType, ScheduleItemFlavor.mimeType.substringBefore(';'))
        assertEquals(ScheduleItem::class.java, ScheduleItemFlavor.representationClass)
    }

    @Test
    fun `dragged files are a file list, as from Finder or Explorer`() {
        val files = listOf(File("sunrise.jpg"))
        val drag = FileListTransferable(files)
        assertTrue(drag.isDataFlavorSupported(DataFlavor.javaFileListFlavor))
        assertEquals(files, drag.getTransferData(DataFlavor.javaFileListFlavor))
        assertFalse(drag.carriesScheduleItem())
        assertNull(drag.scheduleItemOrNull())
        assertFailsWith<UnsupportedFlavorException> { drag.getTransferData(ScheduleItemFlavor) }
    }

    @Test
    fun `a drag of something else carries no row`() {
        val text = object : Transferable {
            override fun getTransferDataFlavors() = arrayOf(DataFlavor.stringFlavor)
            override fun isDataFlavorSupported(flavor: DataFlavor) = flavor == DataFlavor.stringFlavor
            override fun getTransferData(flavor: DataFlavor): Any = "hello"
        }
        assertNull(text.scheduleItemOrNull())
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun `either drag is a copy, never a move`() {
        // What each carries is the transferable above; Compose wraps it in a type it keeps internal.
        assertEquals(listOf(DragAndDropTransferAction.Copy), scheduleItemDragData(song).supportedActions.toList())
        assertEquals(listOf(DragAndDropTransferAction.Copy), fileDragData(emptyList()).supportedActions.toList())
    }

    @Test
    fun `the drag image is an outline over a faint fill, with rounded corners`() {
        val bitmap = ImageBitmap(60, 30)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(60f, 30f)) {
            drawDragOutline(Color.Red)
        }
        val pixels = bitmap.toPixelMap()

        val edge = pixels[30, 0]
        val middle = pixels[30, 15]
        assertTrue(edge.red > 0.9f && edge.alpha > 0.5f, "the edge is drawn in the color: $edge")
        assertTrue(middle.alpha in 0.1f..0.3f, "the middle is only a faint fill: $middle")
        assertEquals(0f, pixels[0, 0].alpha, "the corner is rounded off")
    }
}
