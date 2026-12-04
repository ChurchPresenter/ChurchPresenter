package org.churchpresenter.lottiegen.ui.components

import org.churchpresenter.hosanna.composables.field.TextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.VisualTransformation

/** Disabled text and captions are dimmed rather than hidden. */
/**
 * The generator's text field: `:composables`' [TextField] under the generator's own parameter names. A
 * multi-line field with no [label] is the batch import dialog's text area, which fills its space.
 */
@Composable
fun LottieTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    placeholder: String? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label.ifEmpty { null },
        placeholder = placeholder,
        multiline = !singleLine,
        invalid = isError,
        enabled = enabled,
        readOnly = readOnly,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        trailing = trailingIcon,
        fillHeight = !singleLine && label.isEmpty(),
    )
}
