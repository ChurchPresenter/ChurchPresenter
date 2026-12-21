package org.churchpresenter.macros

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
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
import org.churchpresenter.settings.colorHex
import org.churchpresenter.sharedui.composables.ColorPickerDialog
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.macro_builder_background_default
import org.churchpresenter.strings.generated.resources.macro_builder_background_named
import org.churchpresenter.strings.generated.resources.macro_builder_color_named
import org.churchpresenter.strings.generated.resources.macro_builder_custom_background
import org.churchpresenter.strings.generated.resources.macro_builder_custom_color
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.stringResource

/** Which of the macro's two colors the custom color picker is open for. */
private enum class ColorTarget { ICON, BACKGROUND }

/**
 * The macro's two colors, a row of swatches each: its icon's color on top, its key's background
 * under it -- that row led by the theme's own key, under an empty slot so the colors line up in
 * columns -- each ending in the custom color wheel.
 */
@Composable
internal fun ColorChooser(
    macro: Macro,
    index: Int,
    onPickColor: (String) -> Unit,
    onPickBackground: (String) -> Unit,
) {
    var custom by remember { mutableStateOf<ColorTarget?>(null) }
    val colorHex = macro.colorHex(index)
    Column(verticalArrangement = Arrangement.spacedBy(spacing06)) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing06), verticalAlignment = Alignment.CenterVertically) {
            // The slot over the background's Default, so each color sits over the same background.
            Spacer(Modifier.size(SWATCH))
            MACRO_SWATCHES.forEach { hex ->
                Swatch(
                    parseMacroColor(hex) ?: AppTheme.colors.outline,
                    selected = hex.equals(colorHex, ignoreCase = true),
                    label = stringResource(Res.string.macro_builder_color_named, hex),
                ) { onPickColor(hex) }
            }
            CustomColorSwatch(
                selected = MACRO_SWATCHES.none { it.equals(colorHex, ignoreCase = true) },
                label = stringResource(Res.string.macro_builder_custom_color),
            ) { custom = ColorTarget.ICON }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing06), verticalAlignment = Alignment.CenterVertically) {
            Swatch(
                elevationPalette().key.bottom,
                selected = macro.background.isBlank(),
                label = stringResource(Res.string.macro_builder_background_default),
            ) { onPickBackground("") }
            MACRO_SWATCHES.forEach { hex ->
                Swatch(
                    parseMacroColor(hex) ?: AppTheme.colors.outline,
                    selected = hex.equals(macro.background, ignoreCase = true),
                    label = stringResource(Res.string.macro_builder_background_named, hex),
                ) { onPickBackground(hex) }
            }
            CustomColorSwatch(
                selected = macro.background.isNotBlank() &&
                    MACRO_SWATCHES.none { it.equals(macro.background, ignoreCase = true) },
                label = stringResource(Res.string.macro_builder_custom_background),
            ) { custom = ColorTarget.BACKGROUND }
        }
    }
    custom?.let { target ->
        ColorPickerDialog(
            initialHex = if (target == ColorTarget.ICON) colorHex else macro.background.ifBlank { colorHex },
            onDismiss = { custom = null },
            onColorSelected = { picked ->
                val hex = picked.uppercase()
                if (target == ColorTarget.ICON) onPickColor(hex) else onPickBackground(hex)
                custom = null
            },
        )
    }
}

@Composable
private fun Swatch(color: Color, selected: Boolean, label: String, onClick: () -> Unit) {
    val shape = AppTheme.shapes.s
    Box(
        Modifier.size(SWATCH)
            .keyboardFocusRing(shape)
            .clip(shape)
            .background(color)
            .border(2.dp, if (selected) AppTheme.colors.onSurface else Color.Transparent, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
    )
}
