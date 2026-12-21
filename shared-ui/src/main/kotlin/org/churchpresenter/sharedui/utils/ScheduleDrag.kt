package org.churchpresenter.sharedui.utils

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropTransferAction
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.DragAndDropTransferable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.diagnostics.UiActivity
import org.churchpresenter.theme.AppRadius
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.File

/**
 * What a tab drags onto the schedule from inside the app: a ready-made row. JVM-local, so it never
 * leaves the app — another program offered it sees nothing it can read.
 */
val ScheduleItemFlavor: DataFlavor = DataFlavor(
    "${DataFlavor.javaJVMLocalObjectMimeType};class=${ScheduleItem::class.java.name}",
    null,
    ScheduleItem::class.java.classLoader,
)

/** A drag carrying one schedule row, [item]. */
class ScheduleItemTransferable(private val item: ScheduleItem) : Transferable {
    override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(ScheduleItemFlavor)
    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == ScheduleItemFlavor
    override fun getTransferData(flavor: DataFlavor): Any {
        if (!isDataFlavorSupported(flavor)) throw UnsupportedFlavorException(flavor)
        return item
    }
}

/** A drag carrying [files], the same flavor a drag from Finder or Explorer carries. */
class FileListTransferable(private val files: List<File>) : Transferable {
    override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.javaFileListFlavor)
    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.javaFileListFlavor
    override fun getTransferData(flavor: DataFlavor): Any {
        if (!isDataFlavorSupported(flavor)) throw UnsupportedFlavorException(flavor)
        return files
    }
}

/**
 * True when this drag carries a schedule row. A flavor check only: asked mid-drag, when macOS
 * refuses `getTransferData`.
 */
fun Transferable.carriesScheduleItem(): Boolean = isDataFlavorSupported(ScheduleItemFlavor)

/** The schedule row this drag carries, or null when it carries none. Asked at the drop. */
fun Transferable.scheduleItemOrNull(): ScheduleItem? =
    takeIf { it.carriesScheduleItem() }?.getTransferData(ScheduleItemFlavor) as? ScheduleItem

/**
 * The image a drag carries: the dragged element's outline in [color], over a faint fill of it. The
 * default image is a picture of the whole element, which some graphics drivers took seconds to draw
 * as the drag began, with the window frozen meanwhile.
 */
fun DrawScope.drawDragOutline(color: Color) {
    val corner = CornerRadius(DRAG_OUTLINE_CORNER.toPx())
    drawRoundRect(color.copy(alpha = DRAG_OUTLINE_FILL_ALPHA), cornerRadius = corner)
    drawRoundRect(color, cornerRadius = corner, style = Stroke(DRAG_OUTLINE_WIDTH.toPx()))
}

private val DRAG_OUTLINE_CORNER = AppRadius.S
private val DRAG_OUTLINE_WIDTH = 1.5.dp
private const val DRAG_OUTLINE_FILL_ALPHA = 0.18f

/** What `dragAndDropSource` hands over for a schedule row, [item]. */
@OptIn(ExperimentalComposeUiApi::class)
fun scheduleItemDragData(item: ScheduleItem): DragAndDropTransferData {
    UiActivity.shared.note("drag", item::class.simpleName ?: "item")
    return DragAndDropTransferData(
        transferable = DragAndDropTransferable(ScheduleItemTransferable(item)),
        supportedActions = listOf(DragAndDropTransferAction.Copy),
    )
}

/** What `dragAndDropSource` hands over for [files]: the schedule takes them as a file drop. */
@OptIn(ExperimentalComposeUiApi::class)
fun fileDragData(files: List<File>): DragAndDropTransferData {
    UiActivity.shared.note("drag", "files")
    return DragAndDropTransferData(
        transferable = DragAndDropTransferable(FileListTransferable(files)),
        supportedActions = listOf(DragAndDropTransferAction.Copy),
    )
}
