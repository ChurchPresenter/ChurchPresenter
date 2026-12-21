package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.FlatIconButton
import org.churchpresenter.hosanna.composables.model.FlatIconButtonSize
import org.churchpresenter.hosanna.composables.model.IconTone
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08

/**
 * [FlatIconButton] with its name as a tooltip on hover, hidden when the button is partly off-screen.
 *
 * @param painter the icon.
 * @param text the button's name: its tooltip and what a screen reader says.
 * @param onClick called when the button is pressed.
 * @param modifier applied to the button.
 * @param enabled whether the button can be pressed.
 * @param size the button's side.
 * @param tone the color the icon is drawn in.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TooltipIconButton(
    painter: Painter,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: FlatIconButtonSize = FlatIconButtonSize.Toolbar,
    tone: IconTone = IconTone.Plain,
) {
    ConditionalTooltipArea(
        tooltip = {
            Panel(
                color = AppTheme.colors.inverseSurface,
                shape = AppTheme.shapes.xs,
                tonalElevation = 4.dp,
            ) {
                Text(
                    text = text,
                    color = AppTheme.colors.inverseOnSurface,
                    style = AppTheme.typography.caption,
                    modifier = Modifier.padding(horizontal = spacing08, vertical = spacing04),
                )
            }
        },
    ) {
        FlatIconButton(
            icon = painter,
            contentDescription = text,
            onClick = onClick,
            modifier = modifier,
            size = size,
            tone = tone,
            enabled = enabled,
        )
    }
}
