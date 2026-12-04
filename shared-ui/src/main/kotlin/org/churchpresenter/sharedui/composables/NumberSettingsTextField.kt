package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.decrement
import org.churchpresenter.strings.generated.resources.increment
import org.jetbrains.compose.resources.stringResource

/**
 * A whole-number setting with step arrows, kept inside [range]. It holds its own text, starting at
 * [initialText], and reports each value that lands inside the range through [onValueChange].
 */
@Composable
fun NumberSettingsTextField(
    modifier: Modifier = Modifier.widthIn(min = 60.dp).width(IntrinsicSize.Max),
    label: String = "",
    initialText: Int = 8,
    range: IntRange,
    onValueChange: (Int) -> Unit,
) {
    var value by rememberSaveable(initialText) { mutableStateOf(initialText) }
    NumberField(
        value = value.toDouble(),
        onValueChange = {
            value = it.toInt()
            onValueChange(value)
        },
        label = label,
        range = NumberRange(range.first.toDouble(), range.last.toDouble()),
        actions = NumberFieldActions(
            increase = stringResource(Res.string.increment),
            decrease = stringResource(Res.string.decrement),
        ),
        modifier = modifier,
    )
}
