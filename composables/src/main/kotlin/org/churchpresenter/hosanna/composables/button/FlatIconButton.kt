package org.churchpresenter.hosanna.composables.button

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.churchpresenter.hosanna.composables.defaults.FlatIconButtonDefaults
import org.churchpresenter.hosanna.composables.foundation.ButtonFrame
import org.churchpresenter.hosanna.composables.foundation.ButtonIcon
import org.churchpresenter.hosanna.composables.foundation.ButtonLook
import org.churchpresenter.hosanna.composables.foundation.ink
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.FlatIconButtonSize
import org.churchpresenter.hosanna.composables.model.IconTone
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.keyboardFocusRing

/**
 * An icon with no surface of its own until the pointer is on it, for toolbars, rows and headers. Its
 * focus ring is the app's [keyboardFocusRing]: shown for the keyboard, never after a click.
 *
 * @param icon the icon.
 * @param contentDescription the button's name for screen readers.
 * @param onClick called when the button is pressed.
 * @param modifier applied to the outermost layout.
 * @param interactionSource drives the hover, pressed and focus looks; pass one to watch or freeze them.
 * @param size the button's side.
 * @param tone the color the icon is drawn in.
 * @param enabled whether the button can be pressed.
 */
@Composable
fun FlatIconButton(
    icon: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    size: FlatIconButtonSize = FlatIconButtonSize.Toolbar,
    tone: IconTone = IconTone.Plain,
    enabled: Boolean = true,
) {
    val metrics = FlatIconButtonDefaults.metrics(size)
    ButtonFrame(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .size(metrics.side)
            .keyboardFocusRing(AppTheme.shapes.control)
            .semantics { this.contentDescription = contentDescription },
        look = ButtonLook(
            ButtonHierarchy.Tertiary,
            ButtonIntent.Default,
            metrics.side,
            metrics.cornerRadius,
            ink = AppTheme.colors.ink(tone),
        ),
        enabled = enabled,
        loading = false,
    ) { content ->
        ButtonIcon(icon, content, metrics.icon)
    }
}
