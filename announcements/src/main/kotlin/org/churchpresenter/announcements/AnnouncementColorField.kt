package org.churchpresenter.announcements

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.churchpresenter.hosanna.composables.field.ColorField
import org.churchpresenter.hosanna.composables.model.ColorFieldLabels
import org.churchpresenter.sharedui.composables.cpColorToHex
import org.churchpresenter.sharedui.composables.cpTryParseHex
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.canvas_opacity
import org.churchpresenter.strings.generated.resources.color_field_invalid
import org.churchpresenter.strings.generated.resources.color_field_recent
import org.churchpresenter.strings.generated.resources.dialog_choose_color
import org.churchpresenter.strings.generated.resources.none
import org.churchpresenter.strings.generated.resources.theme
import org.jetbrains.compose.resources.stringResource

/** A color setting stored as hex, edited with the kit's color field. */
@Composable
internal fun AnnouncementColorField(
    label: String,
    color: String,
    onColorChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ColorField(
        color = cpTryParseHex(color),
        onColorChange = { picked -> picked?.let { onColorChange(cpColorToHex(it).uppercase()) } },
        label = label,
        labels = ColorFieldLabels(
            pick = stringResource(Res.string.dialog_choose_color),
            none = stringResource(Res.string.none),
            opacity = stringResource(Res.string.canvas_opacity),
            theme = stringResource(Res.string.theme),
            recent = stringResource(Res.string.color_field_recent),
            invalid = stringResource(Res.string.color_field_invalid),
        ),
        modifier = modifier,
    )
}
