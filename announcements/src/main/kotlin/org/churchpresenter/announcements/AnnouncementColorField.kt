package org.churchpresenter.announcements

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.churchpresenter.settings.utils.Constants
import kotlin.math.roundToInt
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

/**
 * A color setting stored as hex, edited with the kit's color field. With [allowOpacity] a color
 * that is not fully opaque is stored as `#AARRGGBB`, and the old `transparent` value reads as
 * black at no opacity.
 */
@Composable
internal fun AnnouncementColorField(
    label: String,
    color: String,
    onColorChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowOpacity: Boolean = false,
) {
    ColorField(
        color = announcementColor(color),
        onColorChange = { picked -> picked?.let { onColorChange(announcementHex(it, allowOpacity)) } },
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
        allowOpacity = allowOpacity,
    )
}

/** The color [hex] stands for; `transparent` is black at no opacity. */
internal fun announcementColor(hex: String): Color? =
    if (hex.equals(Constants.COLOR_VALUE_TRANSPARENT, ignoreCase = true)) cpTryParseHex(NO_OPACITY_BLACK)
    else cpTryParseHex(hex)

/** [color] as `#RRGGBB`, or as `#AARRGGBB` when [keepAlpha] and it is not fully opaque. */
internal fun announcementHex(color: Color, keepAlpha: Boolean): String {
    val rgb = cpColorToHex(color).uppercase()
    val alpha = (color.alpha * MAX_CHANNEL).roundToInt()
    return if (!keepAlpha || alpha == MAX_CHANNEL) rgb else "#%02X".format(alpha) + rgb.removePrefix("#")
}

private const val MAX_CHANNEL = 255
private const val NO_OPACITY_BLACK = "#00000000"
