package org.churchpresenter.hosanna.composables.field

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.DpOffset
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.churchpresenter.hosanna.composables.defaults.MenuDefaults
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.MenuPositionProvider

/**
 * A menu of [MenuItem]s that opens under the composable it is placed beside, the way a context or overflow
 * menu does. Esc, or a press outside, calls [onDismiss].
 *
 * @param expanded whether the menu is open.
 * @param onDismiss called when the menu should close.
 * @param modifier applied to the menu's list of lines.
 * @param alignEnd lines the menu's right edge up with the anchor's, for an anchor at the end of a row.
 * @param width a fixed width; the menu sizes itself to its widest line when null.
 * @param maxHeight how tall the menu may grow before it scrolls.
 * @param offset moves the menu from where it would open, for one opened at a point such as a right-click.
 * @param focusable whether the menu takes the keyboard; turn it off where a text field above it keeps typing.
 * @param content the menu's lines: [MenuItem], [MenuHeader] and [MenuDivider].
 */
@Composable
fun Menu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false,
    width: Dp? = null,
    maxHeight: Dp = MenuDefaults.PopupMaxHeight,
    focusable: Boolean = true,
    offset: DpOffset = DpOffset.Zero,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    val gap = with(LocalDensity.current) { MenuDefaults.Gap.roundToPx() }
    val slide = with(LocalDensity.current) { MenuDefaults.OpenSlide.roundToPx() }
    val shift = with(LocalDensity.current) { IntOffset(offset.x.roundToPx(), offset.y.roundToPx()) }
    val margin = with(LocalDensity.current) { MenuDefaults.EdgeMargin.roundToPx() }
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    Popup(
        popupPositionProvider = remember(gap, alignEnd, shift, margin) {
            MenuPositionProvider(gap, alignEnd, shift, margin)
        },
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = focusable),
    ) {
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn(tween(MenuDefaults.OPEN_MILLIS)) +
                slideInVertically(tween(MenuDefaults.OPEN_MILLIS)) { -slide },
        ) {
            MenuSurface(width) {
                Box(Modifier.heightIn(max = maxHeight)) {
                    Column(modifier.verticalScroll(rememberScrollState()), content = content)
                }
            }
        }
    }
}

/**
 * One line of a [Menu].
 *
 * @param label the line's text.
 * @param onClick called when the line is picked; the menu stays open until the caller closes it.
 * @param modifier applied to the line.
 * @param supporting an optional second line.
 * @param leadingIcon an optional icon before the label.
 * @param selected marks the line as the current choice, with a check.
 * @param enabled whether the line can be picked.
 * @param supportingLines how many lines [supporting] may wrap onto; the line grows to fit them.
 * @param leading an optional piece before the label that an icon cannot draw, such as a lettered chip.
 * @param trailing an optional piece after the label, such as a count or a control of its own.
 */
@Composable
fun MenuItem(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    leadingIcon: Painter? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    supportingLines: Int = 1,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    MenuRow(
        item = MenuEntry.Item(key = label, label = label, supporting = supporting, enabled = enabled),
        selected = selected,
        active = false,
        onHover = {},
        onClick = onClick,
        modifier = modifier,
        leadingIcon = leadingIcon,
        supportingLines = supportingLines,
        leading = leading,
        trailing = trailing,
    )
}
