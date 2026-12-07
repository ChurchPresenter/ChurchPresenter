package org.churchpresenter.hosanna.composables.field

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import org.churchpresenter.hosanna.composables.defaults.FieldDefaults
import org.churchpresenter.hosanna.composables.foundation.FieldState
import org.churchpresenter.theme.asOverline
import org.churchpresenter.hosanna.composables.foundation.fieldColors
import org.churchpresenter.hosanna.composables.foundation.fieldState
import org.churchpresenter.hosanna.composables.foundation.focusRing
import org.churchpresenter.icons.generated.resources.Res
import org.churchpresenter.icons.generated.resources.ic_arrow_down
import org.churchpresenter.theme.AppRadius
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.painterResource
import org.churchpresenter.hosanna.composables.foundation.collectIsKeyboardFocusedAsState

/**
 * The closed field of a dropdown whose panel the caller draws itself, such as a font picker or a list that
 * can be reordered. A plain list of choices is a [Dropdown], which is this field and its menu together.
 *
 * @param expanded whether the caller's panel is open, which turns the chevron.
 * @param onClick called when the field is pressed.
 * @param modifier applied to the field.
 * @param interactionSource drives the hover, pressed and focus looks; pass one to watch or freeze them.
 * @param label an optional label above the value.
 * @param name the field's screen-reader name, for one whose label is not shown by [label].
 * @param fillWidth stretches the value so the chevron sits at the right edge.
 * @param content what the field is set to.
 */
@Composable
fun DropdownTrigger(
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    label: String? = null,
    name: String? = null,
    fillWidth: Boolean = true,
    content: @Composable () -> Unit,
) {
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsKeyboardFocusedAsState()
    val state = if (expanded) FieldState.Focused else fieldState(true, false, hovered, focused)
    val colors = AppTheme.colors.fieldColors(state, false)
    val turn by animateFloatAsState(if (expanded) 180f else 0f, tween(CHEVRON_MILLIS))
    val shape = AppTheme.shapes.m
    Row(
        modifier = modifier
            .then(colors.ring?.let { Modifier.focusRing(it, AppRadius.M) } ?: Modifier)
            .background(colors.container, shape)
            .border(FieldDefaults.Border, colors.border, shape)
            .heightIn(min = if (label != null) FieldDefaults.LabeledHeight else FieldDefaults.CompactHeight)
            .then(if (name != null) Modifier.semantics { contentDescription = name } else Modifier)
            .clickable(interactionSource, null, role = Role.DropdownList, onClick = onClick)
            .padding(horizontal = FieldDefaults.HorizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(FieldDefaults.IconGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(if (fillWidth) Modifier.weight(1f) else Modifier, verticalArrangement = Arrangement.Center) {
            if (label != null) {
                BasicText(
                    label.asOverline(),
                    style = AppTheme.typography.overline.copy(color = colors.label),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(FieldDefaults.LabelGap))
            }
            content()
        }
        FieldGlyph(painterResource(Res.drawable.ic_arrow_down), colors.icon, FieldDefaults.Icon, Modifier.rotate(turn))
    }
}
