package org.churchpresenter.macros

import org.churchpresenter.settings.colorHex
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.composables.ColorPickerDialog
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.macro_builder_color
import org.churchpresenter.strings.generated.resources.macro_builder_color_named
import org.churchpresenter.strings.generated.resources.macro_builder_custom_color
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.stringResource

/** The macro's color: its hex beside the label, the swatches and the custom color wheel. */
@Composable
internal fun ColorChooser(macro: Macro, index: Int, onPick: (String) -> Unit) {
    var custom by remember { mutableStateOf(false) }
    val current = macroColor(macro, index)
    val currentHex = macro.colorHex(index)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        MacroFieldLabel(stringResource(Res.string.macro_builder_color))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(36.dp),
        ) {
            MACRO_SWATCHES.forEach { hex ->
                val color = parseMacroColor(hex) ?: Color.Gray
                Swatch(
                    color,
                    selected = color == current,
                    label = stringResource(Res.string.macro_builder_color_named, hex),
                ) {
                    onPick(hex)
                }
            }
            CustomColorSwatch(
                selected = MACRO_SWATCHES.none { it.equals(currentHex, ignoreCase = true) },
                label = stringResource(Res.string.macro_builder_custom_color),
            ) { custom = true }
        }
    }
    if (custom) {
        ColorPickerDialog(
            initialHex = currentHex,
            onDismiss = { custom = false },
            onColorSelected = { picked ->
                onPick(picked.uppercase())
                custom = false
            },
        )
    }
}

@Composable
private fun Swatch(color: Color, selected: Boolean, label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier.size(SWATCH)
            .keyboardFocusRing(shape)
            .clip(shape)
            .background(color)
            .border(2.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
    )
}
