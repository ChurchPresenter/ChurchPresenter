package org.churchpresenter.announcements

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.churchpresenter.core.models.text.TextBackdrop
import org.churchpresenter.core.models.text.TextOutline
import org.churchpresenter.hosanna.composables.button.TextBackingToggle
import org.churchpresenter.hosanna.composables.button.TextOutlineToggle
import org.churchpresenter.sharedui.composables.TextBackdropDialog
import org.churchpresenter.sharedui.composables.TextBackdropMode
import org.churchpresenter.sharedui.composables.TextOutlineDialog
import org.churchpresenter.sharedui.composables.cpTryParseHex
import org.churchpresenter.sharedui.composables.mode
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.backdrop_title
import org.churchpresenter.strings.generated.resources.text_outline
import org.churchpresenter.strings.generated.resources.tooltip_backdrop_options
import org.churchpresenter.strings.generated.resources.tooltip_outline_options
import org.jetbrains.compose.resources.stringResource

/** The outline toggle, whose caret opens the outline dialog. */
@Composable
internal fun AnnouncementOutlineToggle(outline: TextOutline, onOutlineChange: (TextOutline) -> Unit) {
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
 * The backing toggle, whose caret opens the style dialog. Turning it back on restores the last
 * style used.
 */
@Composable
internal fun AnnouncementBackingToggle(backdrop: TextBackdrop, onBackdropChange: (TextBackdrop) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    val mode = backdrop.mode
    var lastMode by remember {
        mutableStateOf(if (mode == TextBackdropMode.OFF) TextBackdropMode.FILL else mode)
    }
    LaunchedEffect(mode) { if (mode != TextBackdropMode.OFF) lastMode = mode }
    TextBackingToggle(
        checked = mode != TextBackdropMode.OFF,
        onCheckedChange = { on ->
            val next = if (on) lastMode else TextBackdropMode.OFF
            onBackdropChange(backdrop.copy(lineBackground = next.drawsFill, border = next.drawsBorder))
        },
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
