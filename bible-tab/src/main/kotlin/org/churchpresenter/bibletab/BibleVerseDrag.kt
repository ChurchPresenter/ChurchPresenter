@file:OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)

package org.churchpresenter.bibletab

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isSecondary
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.sharedui.utils.drawDragOutline
import org.churchpresenter.sharedui.utils.scheduleItemDragData
import java.util.UUID

private const val DOUBLE_CLICK_MS = 300L

/** How far the pointer travels, button down, before a press on a verse is a drag and not a click. */
internal val VerseDragDistance = 6.dp

/**
 * Compose starts a mouse drag at this fraction of the touch slop (0.125dp of 18dp), which a shaky
 * click passes. The slop is scaled up by its inverse so a drag starts at [VerseDragDistance].
 */
private const val TOUCH_TO_MOUSE_SLOP = 144f

/** Gives the drag source inside it the drag distance a verse row uses. */
@Composable
internal fun VerseDragSlop(modifier: Modifier, content: @Composable () -> Unit) {
    val base = LocalViewConfiguration.current
    val dragPx = with(LocalDensity.current) { VerseDragDistance.toPx() }
    val slowToDrag = remember(base, dragPx) {
        object : ViewConfiguration by base {
            override val touchSlop: Float get() = dragPx * TOUCH_TO_MOUSE_SLOP
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides slowToDrag) {
        Box(modifier) { content() }
    }
}

/**
 * A verse row's presses. A plain click is only known on release, because the same press may be the
 * start of a drag onto the schedule, which must leave the selection and the output alone. Modified
 * and right clicks act on the press. With a [dragRow], the row drags out as that schedule row,
 * shown as an outline in [dragColor].
 */
internal fun Modifier.verseRowGestures(
    dragRow: (() -> ScheduleItem?)?,
    dragColor: Color,
    onAction: (VerseRowAction) -> Unit,
): Modifier = then(
    if (dragRow != null) {
        Modifier.dragAndDropSource(drawDragDecoration = { drawDragOutline(dragColor) }) { _ ->
            dragRow()?.let(::scheduleItemDragData)
        }
    } else {
        Modifier
    },
).pointerInput(Unit) {
    val dragPx = VerseDragDistance.toPx()
    var lastClickTime = 0L
    // Where a plain press landed, until it is released or travels far enough to be a drag.
    var pressedAt: Offset? = null
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val position = event.changes.first().position
            when (event.type) {
                PointerEventType.Press -> {
                    val immediate = event.actionOnPress()
                    pressedAt = if (immediate == null) position else null
                    immediate?.let(onAction)
                }
                PointerEventType.Move ->
                    if (pressedAt?.let { (position - it).getDistance() >= dragPx } == true) pressedAt = null
                PointerEventType.Release -> if (pressedAt != null) {
                    pressedAt = null
                    val now = System.currentTimeMillis()
                    val isDouble = now - lastClickTime < DOUBLE_CLICK_MS
                    lastClickTime = now
                    onAction(if (isDouble) VerseRowAction.DOUBLE else VerseRowAction.CLICK)
                }
            }
        }
    }
}

/** The action a press stands for by itself, or null for a plain one, which waits for the release. */
private fun PointerEvent.actionOnPress(): VerseRowAction? = when {
    button?.isSecondary == true -> VerseRowAction.RIGHT
    keyboardModifiers.isCtrlPressed || keyboardModifiers.isMetaPressed -> VerseRowAction.CTRL
    keyboardModifiers.isShiftPressed -> VerseRowAction.SHIFT
    else -> null
}

/**
 * The schedule row a drag of the verse at [verseIndex] carries: the whole Ctrl/Shift selection when
 * the verse is part of it, that verse alone otherwise. Leaves the selection, and so the output, as
 * it is. A long verse that is split on screen is carried whole.
 */
internal fun BibleViewModel.scheduleRowFor(verseIndex: Int): ScheduleItem.BibleVerseItem? {
    val group = _multiVerseEnabled.value && verseIndex in _selectedVerseIndices
    val indices = if (group) _selectedVerseIndices.sorted() else listOf(verseIndex)
    val passage = primaryPassage(indices, currentBookId()) ?: return null
    return ScheduleItem.BibleVerseItem(
        id = UUID.randomUUID().toString(),
        bookName = passage.bookName,
        chapter = passage.chapter,
        verseNumber = passage.verseNumber,
        verseText = passage.verseText,
        verseRange = if (group) passage.verseRange else "",
        bookId = passage.bookId,
    )
}

internal fun BibleViewModel.currentBookId(): Int =
    _primaryBible.value?.getBookId(_selectedBookIndex.value) ?: (_selectedBookIndex.value + 1)
