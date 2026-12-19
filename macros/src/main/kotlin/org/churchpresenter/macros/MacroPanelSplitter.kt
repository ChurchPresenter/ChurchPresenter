package org.churchpresenter.macros

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.surface.VerticalDivider
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing16
import java.awt.Cursor

internal fun resizedColumnWidth(current: Dp, dragAmount: Dp, invert: Boolean, min: Dp, max: Dp): Dp {
    val moved = if (invert) current - dragAmount else current + dragAmount
    return moved.coerceIn(minOf(min, max), max)
}

@Composable
internal fun MacroPanelSplitter(onResize: (dragAmount: Dp) -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    val resize by rememberUpdatedState(onResize)
    Box(
        modifier = modifier
            .width(SPLITTER_WIDTH)
            .fillMaxHeight()
            .background(
                if (hovered || dragging) AppTheme.colors.onSurface.copy(alpha = HOVER_ALPHA) else Color.Transparent,
            )
            .hoverable(interaction)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { _, amount -> resize(amount.toDp()) }
            }
            .pointerHoverIcon(PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR))),
        contentAlignment = Alignment.Center,
    ) {
        VerticalDivider(color = AppTheme.colors.outlineVariant)
        val gripColor = if (dragging) AppTheme.colors.primary else AppTheme.colors.onSurface.copy(alpha = GRIP_ALPHA)
        Grip(gripColor, Modifier.align(Alignment.TopCenter).padding(top = GRIP_INSET))
        Grip(gripColor, Modifier.align(Alignment.BottomCenter).padding(bottom = GRIP_INSET))
    }
}

@Composable
private fun Grip(color: Color, modifier: Modifier) {
    Box(modifier.size(width = GRIP_WIDTH, height = GRIP_LENGTH).background(color, AppTheme.shapes.badge))
}

private const val GRIP_ALPHA = 0.16f
private const val HOVER_ALPHA = 0.05f
private val SPLITTER_WIDTH = 9.dp
private val GRIP_WIDTH = 3.dp
private val GRIP_LENGTH = 40.dp
private val GRIP_INSET = spacing16
