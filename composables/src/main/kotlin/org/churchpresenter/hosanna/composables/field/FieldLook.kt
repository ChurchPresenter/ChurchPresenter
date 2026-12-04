package org.churchpresenter.hosanna.composables.field

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.defaults.FieldDefaults

/** What a [TextField] shows around its text, the same for both overloads. */
@Immutable
internal class FieldLook(
    val label: String? = null,
    val placeholder: String? = null,
    val multiline: Boolean = false,
    val leadingIcon: Painter? = null,
    val suffix: String? = null,
    val clearContentDescription: String? = null,
    val helper: String? = null,
    val error: String? = null,
    val invalid: Boolean = false,
    val maxLength: Int? = null,
    val enabled: Boolean = true,
    val readOnly: Boolean = false,
    val trailing: (@Composable () -> Unit)? = null,
    val textStyle: TextStyle? = null,
    val fillHeight: Boolean = false,
    val name: String? = null,
    val compact: Boolean = false,
    val inputModifier: Modifier = Modifier,
)

/** The field's height and the space inside its edge. */
internal fun fieldSizing(look: FieldLook): Modifier {
    val multiline = look.multiline
    val height = when {
        look.fillHeight -> Modifier.fillMaxHeight()
        look.compact && !multiline -> Modifier.height(FieldDefaults.InlineHeight)
        look.compact -> Modifier.heightIn(min = FieldDefaults.InlineHeight, max = FieldDefaults.MultilineMaxHeight)
        else -> fieldHeight(multiline, look.label != null)
    }
    return height.padding(
        horizontal = if (look.compact) FieldDefaults.InlinePadding else FieldDefaults.HorizontalPadding,
        vertical = when {
            !multiline -> 0.dp
            look.compact -> FieldDefaults.InlineVerticalPadding
            else -> FieldDefaults.MultilineVerticalPadding
        },
    )
}

private fun fieldHeight(multiline: Boolean, labeled: Boolean): Modifier = when {
    multiline -> Modifier.heightIn(min = FieldDefaults.MultilineMinHeight, max = FieldDefaults.MultilineMaxHeight)
    labeled -> Modifier.height(FieldDefaults.LabeledHeight)
    else -> Modifier.height(FieldDefaults.CompactHeight)
}
