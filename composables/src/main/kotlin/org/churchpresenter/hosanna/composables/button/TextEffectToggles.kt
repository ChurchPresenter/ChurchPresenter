package org.churchpresenter.hosanna.composables.button

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.icons.generated.resources.Res
import org.churchpresenter.icons.generated.resources.ic_format_backdrop
import org.churchpresenter.icons.generated.resources.ic_format_outline
import org.jetbrains.compose.resources.painterResource

/**
 * The text outline toggle: a hollow O that turns the outline on and off, with a caret that opens its
 * options. While it is on, a bar under the O shows the outline color.
 *
 * @param checked whether the outline is on.
 * @param onCheckedChange called with the new state when the toggle is pressed.
 * @param onOpenOptions called when the caret is pressed.
 * @param contentDescription the toggle's name, also its tooltip.
 * @param optionsContentDescription the caret's screen-reader name.
 * @param modifier applied to the button.
 * @param interactionSource drives the toggle part's looks.
 * @param color the outline color shown under the icon while it is on.
 * @param enabled whether either part can be pressed.
 */
@Composable
fun TextOutlineToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onOpenOptions: () -> Unit,
    contentDescription: String,
    optionsContentDescription: String,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    color: Color? = null,
    enabled: Boolean = true,
) {
    Tooltip(text = contentDescription) {
        SplitToggleButton(
            icon = painterResource(Res.drawable.ic_format_outline),
            contentDescription = contentDescription,
            checked = checked,
            onCheckedChange = onCheckedChange,
            onOpenOptions = onOpenOptions,
            optionsContentDescription = optionsContentDescription,
            modifier = modifier,
            interactionSource = interactionSource,
            indicatorColor = color.takeIf { checked },
            enabled = enabled,
        )
    }
}

/**
 * The text backing toggle: a boxed A that turns the backing behind the text on and off, with a caret
 * that opens its options. While it is on, a bar under the A shows the backing color.
 *
 * @param checked whether the backing is on.
 * @param onCheckedChange called with the new state when the toggle is pressed.
 * @param onOpenOptions called when the caret is pressed.
 * @param contentDescription the toggle's name, also its tooltip.
 * @param optionsContentDescription the caret's screen-reader name.
 * @param modifier applied to the button.
 * @param interactionSource drives the toggle part's looks.
 * @param color the backing color shown under the icon while it is on.
 * @param enabled whether either part can be pressed.
 */
@Composable
fun TextBackingToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onOpenOptions: () -> Unit,
    contentDescription: String,
    optionsContentDescription: String,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    color: Color? = null,
    enabled: Boolean = true,
) {
    Tooltip(text = contentDescription) {
        SplitToggleButton(
            icon = painterResource(Res.drawable.ic_format_backdrop),
            contentDescription = contentDescription,
            checked = checked,
            onCheckedChange = onCheckedChange,
            onOpenOptions = onOpenOptions,
            optionsContentDescription = optionsContentDescription,
            modifier = modifier,
            interactionSource = interactionSource,
            indicatorColor = color.takeIf { checked },
            enabled = enabled,
        )
    }
}
