package org.churchpresenter.slides.tabs

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.theme.AppTheme

private val COUNTER_GAP = 2.dp

// The slide counter's two lines, kept on both tabs so their buttons sit at the same height.
private const val COUNTER_LINES = 2

// The room under the transport that the counter hangs into; the bar keeps it at its bottom.
@Composable
internal fun counterBand(): Dp =
    with(LocalDensity.current) { (AppTheme.typography.caption.lineHeight * COUNTER_LINES).toDp() } + COUNTER_GAP

// Only the buttons count toward the height, so the row centres on them; the counter hangs below.
@Composable
internal fun TransportWithCounter(
    transport: @Composable () -> Unit,
    counter: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        content = {
            transport()
            counter()
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val loose = Constraints(maxWidth = constraints.maxWidth)
        val buttons = measurables[0].measure(loose)
        val text = measurables.getOrNull(1)?.measure(loose)
        val width = maxOf(buttons.width, text?.width ?: 0)
        layout(width, buttons.height) {
            buttons.place((width - buttons.width) / 2, 0)
            text?.place((width - text.width) / 2, buttons.height + COUNTER_GAP.roundToPx())
        }
    }
}
