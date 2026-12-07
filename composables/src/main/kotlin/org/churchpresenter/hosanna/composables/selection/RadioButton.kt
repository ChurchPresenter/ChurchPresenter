package org.churchpresenter.hosanna.composables.selection

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.defaults.CheckboxDefaults
import org.churchpresenter.hosanna.composables.foundation.CheckboxColors
import org.churchpresenter.hosanna.composables.foundation.buttonState
import org.churchpresenter.hosanna.composables.foundation.checkboxColors
import org.churchpresenter.hosanna.composables.foundation.focusRing
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.tabular
import org.churchpresenter.hosanna.composables.foundation.collectIsKeyboardFocusedAsState

/**
 * A radio button with its label. The whole row selects it.
 *
 * @param selected whether it is the chosen one of its group.
 * @param onClick called when pressed.
 * @param label the text after the circle.
 * @param modifier applied to the outermost layout.
 * @param interactionSource drives the hover, pressed and focus looks; pass one to watch or freeze them.
 * @param description an optional line under the label.
 * @param trailing optional text at the end, such as a count.
 * @param compact uses the shorter row without a description.
 * @param enabled whether it can be pressed.
 */
@Composable
fun RadioButton(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    description: String? = null,
    trailing: String? = null,
    compact: Boolean = false,
    enabled: Boolean = true,
) {
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsKeyboardFocusedAsState()
    val interaction = buttonState(enabled, false, hovered, pressed, focused)
    val colors = AppTheme.colors.checkboxColors(
        if (selected) ToggleableState.On else ToggleableState.Off,
        interaction,
        error = false,
    )
    val typography = AppTheme.typography
    val described = description != null && !compact
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = if (compact) CheckboxDefaults.CompactHeight else CheckboxDefaults.MinHeight)
            .selectable(selected, interactionSource, null, enabled, Role.RadioButton, onClick)
            .padding(vertical = if (described) CheckboxDefaults.Gap / 2 else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(
            if (compact) CheckboxDefaults.CompactGap else CheckboxDefaults.Gap,
        ),
        verticalAlignment = if (described) Alignment.Top else Alignment.CenterVertically,
    ) {
        Box(Modifier.height(CheckboxDefaults.FirstLine), contentAlignment = Alignment.Center) {
            RadioCircle(selected, colors)
        }
        Column(
            modifier = if (trailing != null) Modifier.weight(1f) else Modifier,
            verticalArrangement = Arrangement.spacedBy(CheckboxDefaults.DescriptionGap),
        ) {
            BasicText(label, style = typography.body.copy(color = colors.label))
            if (described) {
                BasicText(description.orEmpty(), style = typography.caption.copy(color = colors.description))
            }
        }
        trailing?.let {
            BasicText(
                it,
                modifier = Modifier.padding(start = CheckboxDefaults.TrailingGap - CheckboxDefaults.Gap),
                style = typography.caption.tabular().copy(color = colors.description),
            )
        }
    }
}

/**
 * Just the circle, for a row of the caller's own that holds the label and takes the press: pass
 * [onClick] as null and hand over that row's [interactionSource] so the circle lights with it.
 *
 * @param selected whether it is the chosen one of its group.
 * @param onClick called when the circle itself is pressed; null when the row around it owns the press.
 * @param modifier applied to the circle.
 * @param interactionSource drives the hover, pressed and focus looks; pass the row's own.
 * @param enabled whether it can be pressed.
 */
@Composable
fun RadioControl(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    enabled: Boolean = true,
) {
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsKeyboardFocusedAsState()
    val colors = AppTheme.colors.checkboxColors(
        if (selected) ToggleableState.On else ToggleableState.Off,
        buttonState(enabled, false, hovered, pressed, focused),
        error = false,
    )
    Box(
        modifier = modifier.then(
            if (onClick != null) {
                Modifier.selectable(selected, interactionSource, null, enabled, Role.RadioButton, onClick)
            } else {
                Modifier
            },
        ),
    ) {
        RadioCircle(selected, colors)
    }
}

@Composable
private fun RadioCircle(selected: Boolean, colors: CheckboxColors) {
    val fill by animateColorAsState(colors.fill, tween(CheckboxDefaults.TRANSITION_MILLIS))
    val halo = colors.halo
    Box(
        modifier = Modifier
            .size(CheckboxDefaults.Box)
            .drawBehind {
                if (halo != Color.Transparent) drawCircle(halo, radius = CheckboxDefaults.Halo.toPx() / 2)
            }
            .then(colors.ring?.let { Modifier.focusRing(it, CheckboxDefaults.Box / 2) } ?: Modifier)
            .background(fill, CircleShape)
            .border(CheckboxDefaults.Edge, colors.edge, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(CheckboxDefaults.RadioDot).background(colors.mark, CircleShape))
    }
}
