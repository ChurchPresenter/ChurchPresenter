package org.churchpresenter.sharedui.composables

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import org.churchpresenter.hosanna.composables.field.ColorField
import org.churchpresenter.hosanna.composables.model.ColorFieldLabels
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.canvas_opacity
import org.churchpresenter.strings.generated.resources.color_field_invalid
import org.churchpresenter.strings.generated.resources.color_field_recent
import org.churchpresenter.strings.generated.resources.dialog_choose_color
import org.churchpresenter.strings.generated.resources.none
import org.churchpresenter.strings.generated.resources.theme
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * A color setting stored as hex, edited with the kit's color field. With [allowOpacity] a color
 * that is not fully opaque is stored as `#AARRGGBB`, and the old `transparent` value reads as
 * black at no opacity.
 *
 * @param label the field's label.
 * @param color the stored hex, `#RRGGBB`, `#AARRGGBB` or `transparent`.
 * @param onColorChange called with the new hex.
 * @param modifier applied to the field.
 * @param allowOpacity offers the opacity control.
 */
@Composable
fun HexColorField(
    label: String,
    color: String,
    onColorChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowOpacity: Boolean = false,
) {
    // Dragging in the picker reports every color on the way; only the one it rests on is kept as recent.
    var picked by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(picked) {
        picked?.let {
            delay(RECENT_SETTLE_MILLIS)
            RecentColors.add(it)
        }
    }
    ColorField(
        color = hexFieldColor(color),
        onColorChange = { chosen ->
            chosen?.let {
                val hex = hexFieldHex(it, allowOpacity)
                picked = hex
                onColorChange(hex)
            }
        },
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
        recentColors = RecentColors.colors.mapNotNull(::cpTryParseHex),
    )
}

/** The color [hex] stands for; `transparent` is black at no opacity. */
internal fun hexFieldColor(hex: String): Color? =
    if (hex.equals(Constants.COLOR_VALUE_TRANSPARENT, ignoreCase = true)) {
        cpTryParseHex(NO_OPACITY_BLACK)
    } else {
        cpTryParseHex(hex)
    }

/** [color] as `#RRGGBB`, or as `#AARRGGBB` when [keepAlpha] and it is not fully opaque. */
internal fun hexFieldHex(color: Color, keepAlpha: Boolean): String {
    val rgb = cpColorToHex(color).uppercase()
    val alpha = (color.alpha * MAX_CHANNEL).roundToInt()
    return if (!keepAlpha || alpha == MAX_CHANNEL) rgb else "#%02X".format(alpha) + rgb.removePrefix("#")
}

private const val RECENT_SETTLE_MILLIS = 800L
private const val MAX_CHANNEL = 255
private const val NO_OPACITY_BLACK = "#00000000"
