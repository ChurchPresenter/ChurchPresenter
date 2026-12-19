package org.churchpresenter.hosanna.composables.surface

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalAbsoluteTonalElevation
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.theme.AppTheme

/**
 * A filled area that content sits on. It sets the color its text and icons are drawn in, and takes
 * the pointer, so nothing behind it can be pressed through it.
 *
 * @param modifier applied to the panel.
 * @param shape the panel's outline, which also clips its content.
 * @param color the fill.
 * @param contentColor the color of text and icons on the panel.
 * @param tonalElevation lightens or tints a panel filled with the theme's surface color; no effect on others.
 * @param shadowElevation the shadow under the panel.
 * @param border an optional line around the panel.
 * @param content what sits on the panel.
 */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    color: Color = AppTheme.colors.surface,
    contentColor: Color = contentColorFor(color),
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    val elevation = LocalAbsoluteTonalElevation.current + tonalElevation
    val fill = if (color == AppTheme.colors.surface) {
        MaterialTheme.colorScheme.surfaceColorAtElevation(elevation)
    } else {
        color
    }
    CompositionLocalProvider(
        LocalContentColor provides contentColor,
        LocalAbsoluteTonalElevation provides elevation,
    ) {
        Box(
            modifier = modifier
                .then(
                    if (shadowElevation > 0.dp) {
                        Modifier.graphicsLayer {
                            this.shadowElevation = shadowElevation.toPx()
                            this.shape = shape
                            clip = false
                        }
                    } else {
                        Modifier
                    },
                )
                .then(if (border != null) Modifier.border(border, shape) else Modifier)
                .background(fill, shape)
                .clip(shape)
                .semantics { isTraversalGroup = true }
                .pointerInput(Unit) {},
            propagateMinConstraints = true,
        ) {
            content()
        }
    }
}

/**
 * A [Panel] that is itself the thing pressed, such as a card that opens what it names.
 *
 * @param onClick called when the panel is pressed.
 * @param modifier applied to the panel.
 * @param interactionSource drives the hover, pressed and focus looks; pass one to watch or freeze them.
 * @param shape the panel's outline, which also clips its content.
 * @param color the fill.
 * @param contentColor the color of text and icons on the panel.
 * @param border an optional line around the panel.
 * @param content what sits on the panel.
 */
@Composable
fun Panel(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    shape: Shape = RectangleShape,
    color: Color = AppTheme.colors.surface,
    contentColor: Color = contentColorFor(color),
    border: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .then(if (border != null) Modifier.border(border, shape) else Modifier)
                .background(color, shape)
                .clip(shape)
                .clickable(interactionSource, LocalIndication.current, onClick = onClick)
                .semantics { isTraversalGroup = true },
            propagateMinConstraints = true,
        ) {
            content()
        }
    }
}
