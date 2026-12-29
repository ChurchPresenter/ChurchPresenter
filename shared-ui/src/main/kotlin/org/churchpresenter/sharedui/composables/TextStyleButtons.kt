package org.churchpresenter.sharedui.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.text.TextBackdrop
import org.churchpresenter.core.models.text.TextOutline
import org.churchpresenter.hosanna.composables.button.TextBackingToggle
import org.churchpresenter.hosanna.composables.button.TextOutlineToggle
import org.churchpresenter.hosanna.composables.button.TextStyleToggles
import org.churchpresenter.hosanna.composables.model.TextStyleToggle
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.backdrop_title
import org.churchpresenter.strings.generated.resources.text_outline
import org.churchpresenter.strings.generated.resources.tooltip_backdrop_options
import org.churchpresenter.strings.generated.resources.tooltip_bold
import org.churchpresenter.strings.generated.resources.tooltip_italic
import org.churchpresenter.strings.generated.resources.tooltip_outline_options
import org.churchpresenter.strings.generated.resources.tooltip_shadow
import org.churchpresenter.strings.generated.resources.tooltip_strikethrough
import org.churchpresenter.strings.generated.resources.tooltip_underline
import org.jetbrains.compose.resources.stringResource

/**
 * The text style toggles: bold and italic, underline unless [showUnderline] is off, strikethrough
 * when [onStrikethroughChange] is given and shadow unless [showShadow] is off. [outline] and
 * [backdrop], each with its callback, add [OutlineToggle] and [BackingToggle] after them.
 */
@Composable
fun TextStyleButtons(
    bold: Boolean,
    italic: Boolean,
    underline: Boolean,
    shadow: Boolean,
    onBoldChange: (Boolean) -> Unit,
    onItalicChange: (Boolean) -> Unit,
    onUnderlineChange: (Boolean) -> Unit,
    onShadowChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    strikethrough: Boolean = false,
    onStrikethroughChange: ((Boolean) -> Unit)? = null,
    showShadow: Boolean = true,
    /** Off for text that has no underline to set -- a button that did nothing read as broken. */
    showUnderline: Boolean = true,
    backdrop: TextBackdrop? = null,
    onBackdropChange: ((TextBackdrop) -> Unit)? = null,
    outline: TextOutline? = null,
    onOutlineChange: ((TextOutline) -> Unit)? = null,
) {
    val names = mapOf(
        TextStyleToggle.Bold to stringResource(Res.string.tooltip_bold),
        TextStyleToggle.Italic to stringResource(Res.string.tooltip_italic),
        TextStyleToggle.Underline to stringResource(Res.string.tooltip_underline),
        TextStyleToggle.Strikethrough to stringResource(Res.string.tooltip_strikethrough),
        TextStyleToggle.Shadow to stringResource(Res.string.tooltip_shadow),
    )
    val values = mapOf(
        TextStyleToggle.Bold to bold,
        TextStyleToggle.Italic to italic,
        TextStyleToggle.Underline to underline,
        TextStyleToggle.Strikethrough to strikethrough,
        TextStyleToggle.Shadow to shadow,
    )
    val shown = buildSet {
        add(TextStyleToggle.Bold)
        add(TextStyleToggle.Italic)
        if (showUnderline) add(TextStyleToggle.Underline)
        if (onStrikethroughChange != null) add(TextStyleToggle.Strikethrough)
        if (showShadow) add(TextStyleToggle.Shadow)
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextStyleToggles(
            states = values.mapValues { ToggleableState(it.value) },
            onToggle = { toggle ->
                val next = values[toggle] != true
                when (toggle) {
                    TextStyleToggle.Bold -> onBoldChange(next)
                    TextStyleToggle.Italic -> onItalicChange(next)
                    TextStyleToggle.Underline -> onUnderlineChange(next)
                    TextStyleToggle.Strikethrough -> onStrikethroughChange?.invoke(next)
                    TextStyleToggle.Shadow -> onShadowChange(next)
                    TextStyleToggle.Outline -> Unit
                }
            },
            contentDescription = { names[it].orEmpty() },
            shown = shown,
        )
        if (outline != null && onOutlineChange != null) OutlineToggle(outline, onOutlineChange)
        if (backdrop != null && onBackdropChange != null) BackingToggle(backdrop, onBackdropChange)
    }
}

/** The outline toggle: it turns the stroke on and off, and its caret opens [TextOutlineDialog]. */
@Composable
fun OutlineToggle(outline: TextOutline, onOutlineChange: (TextOutline) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    TextOutlineToggle(
        checked = outline.enabled,
        onCheckedChange = { onOutlineChange(outline.copy(enabled = it)) },
        onOpenOptions = { showDialog = true },
        contentDescription = stringResource(Res.string.text_outline),
        optionsContentDescription = stringResource(Res.string.tooltip_outline_options),
        color = cpTryParseHex(outline.color),
    )
    if (showDialog) {
        TextOutlineDialog(outline = outline, onChange = onOutlineChange, onDismiss = { showDialog = false })
    }
}

/**
 * The backing toggle: it turns the fill and box behind the text on and off, and its caret opens
 * [TextBackdropDialog]. Turning it back on restores the last style used.
 */
@Composable
fun BackingToggle(backdrop: TextBackdrop, onBackdropChange: (TextBackdrop) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    val mode = backdrop.mode
    var lastMode by remember {
        mutableStateOf(if (mode == TextBackdropMode.OFF) TextBackdropMode.FILL else mode)
    }
    LaunchedEffect(mode) { if (mode != TextBackdropMode.OFF) lastMode = mode }
    TextBackingToggle(
        checked = mode != TextBackdropMode.OFF,
        onCheckedChange = { on -> onBackdropChange(backdrop.withMode(if (on) lastMode else TextBackdropMode.OFF)) },
        onOpenOptions = { showDialog = true },
        contentDescription = stringResource(Res.string.backdrop_title),
        optionsContentDescription = stringResource(Res.string.tooltip_backdrop_options),
        color = when {
            mode.drawsFill -> cpTryParseHex(backdrop.lineBackgroundColor)
            mode.drawsBorder -> cpTryParseHex(backdrop.borderColor)
            else -> null
        },
    )
    if (showDialog) {
        TextBackdropDialog(backdrop = backdrop, onChange = onBackdropChange, onDismiss = { showDialog = false })
    }
}
