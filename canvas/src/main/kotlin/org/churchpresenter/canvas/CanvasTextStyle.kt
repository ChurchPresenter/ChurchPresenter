package org.churchpresenter.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.state.ToggleableState
import org.churchpresenter.core.models.text.TextOutline
import org.churchpresenter.hosanna.composables.button.TextOutlineToggle
import org.churchpresenter.hosanna.composables.button.TextStyleToggles
import org.churchpresenter.hosanna.composables.model.TextStyleToggle
import org.churchpresenter.sharedui.composables.TextOutlineDialog
import org.churchpresenter.sharedui.composables.cpTryParseHex
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.text_outline
import org.churchpresenter.strings.generated.resources.tooltip_bold
import org.churchpresenter.strings.generated.resources.tooltip_italic
import org.churchpresenter.strings.generated.resources.tooltip_outline_options
import org.churchpresenter.strings.generated.resources.tooltip_strikethrough
import org.churchpresenter.strings.generated.resources.tooltip_underline
import org.churchpresenter.theme.spacing06
import org.jetbrains.compose.resources.stringResource

/** The faces a canvas text can take: the four styles and its outline. */
internal data class CanvasTextStyle(
    val bold: Boolean,
    val italic: Boolean,
    val underline: Boolean,
    val strikethrough: Boolean,
    val outline: TextOutline,
)

/**
 * Bold, italic, underline and strikethrough, then the outline, whose caret opens its color and width.
 * A canvas source has no shadow, so there is no shadow toggle. [onChange] gets the whole style back.
 */
@Composable
internal fun CanvasTextStyleButtons(style: CanvasTextStyle, onChange: (CanvasTextStyle) -> Unit) {
    val names = mapOf(
        TextStyleToggle.Bold to stringResource(Res.string.tooltip_bold),
        TextStyleToggle.Italic to stringResource(Res.string.tooltip_italic),
        TextStyleToggle.Underline to stringResource(Res.string.tooltip_underline),
        TextStyleToggle.Strikethrough to stringResource(Res.string.tooltip_strikethrough),
    )
    var showOutline by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(spacing06), verticalAlignment = Alignment.CenterVertically) {
        TextStyleToggles(
            states = mapOf(
                TextStyleToggle.Bold to ToggleableState(style.bold),
                TextStyleToggle.Italic to ToggleableState(style.italic),
                TextStyleToggle.Underline to ToggleableState(style.underline),
                TextStyleToggle.Strikethrough to ToggleableState(style.strikethrough),
            ),
            onToggle = { toggled -> onChange(style.toggled(toggled)) },
            contentDescription = { names.getValue(it) },
            shown = names.keys,
        )
        TextOutlineToggle(
            checked = style.outline.enabled,
            onCheckedChange = { onChange(style.copy(outline = style.outline.copy(enabled = it))) },
            onOpenOptions = { showOutline = true },
            contentDescription = stringResource(Res.string.text_outline),
            optionsContentDescription = stringResource(Res.string.tooltip_outline_options),
            color = cpTryParseHex(style.outline.color),
        )
    }
    if (showOutline) {
        TextOutlineDialog(
            outline = style.outline,
            onChange = { onChange(style.copy(outline = it)) },
            onDismiss = { showOutline = false },
        )
    }
}

private fun CanvasTextStyle.toggled(toggle: TextStyleToggle): CanvasTextStyle = when (toggle) {
    TextStyleToggle.Bold -> copy(bold = !bold)
    TextStyleToggle.Italic -> copy(italic = !italic)
    TextStyleToggle.Underline -> copy(underline = !underline)
    TextStyleToggle.Strikethrough -> copy(strikethrough = !strikethrough)
    TextStyleToggle.Shadow, TextStyleToggle.Outline -> this
}
