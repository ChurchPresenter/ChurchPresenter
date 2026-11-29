package org.churchpresenter.macros

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.RaisedFill
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.keyboardFocusRing
import org.churchpresenter.theme.raised

/**
 * A compact raised key at the design's own height -- the theme's buttons keep a 40dp minimum, which
 * the builder's 24–32dp controls do not. [fill] is the theme's neutral key unless given.
 */
@Composable
internal fun SmallKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 32.dp,
    fill: RaisedFill? = null,
    description: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = elevationPalette()
    val key = fill ?: palette.key
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .height(height)
            .raised(AppShape(SMALL_KEY_RADIUS), key, palette, pressed = pressed, hovered = hovered, lift = 1.dp)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .padding(horizontal = 10.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides key.ink) { content() }
    }
}

/** A dashed outline, as the design draws its add buttons. */
internal fun Modifier.dashedBorder(color: Color, radius: Dp): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH, DASH))),
    )
}

/** The custom-color swatch: a color wheel that opens the color picker. */
@Composable
internal fun CustomColorSwatch(selected: Boolean, label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier.size(SWATCH)
            .keyboardFocusRing(shape)
            .clip(shape)
            .background(Brush.sweepGradient(WHEEL))
            .border(2.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
    )
}

/** How big a color swatch is. */
internal val SWATCH = 22.dp

private const val DASH = 6f
private const val SMALL_KEY_RADIUS = 7
private val WHEEL = listOf(
    Color(0xFFEF5350), Color(0xFFE2A53B), Color(0xFFC9B445), Color(0xFF3FA679),
    Color(0xFF47B3C9), Color(0xFF5B8DEF), Color(0xFFA77BF3), Color(0xFFD96A8A), Color(0xFFEF5350),
)

/**
 * A column that scrolls, with the app's scrollbar along its right edge and a gutter kept clear for
 * it, so nothing sits under the bar.
 */
@Composable
internal fun ScrollingColumn(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = rememberScrollState()
    Box(modifier) {
        Column(
            verticalArrangement = verticalArrangement,
            modifier = Modifier.fillMaxWidth().verticalScroll(state).padding(end = SCROLLBAR_GUTTER),
            content = content,
        )
        // Sized to the content, not the space offered: a bar that filled the height would stretch the
        // column to all it may have -- the deck to the whole sidebar.
        Box(Modifier.matchParentSize()) {
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(state),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            )
        }
    }
}

private val SCROLLBAR_GUTTER = 12.dp
