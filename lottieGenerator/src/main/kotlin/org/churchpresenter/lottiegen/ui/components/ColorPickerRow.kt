package org.churchpresenter.lottiegen.ui.components

import androidx.compose.foundation.layout.Arrangement
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing10
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.churchpresenter.hosanna.composables.field.ColorField
import org.churchpresenter.hosanna.composables.model.ColorFieldLabels
import org.churchpresenter.lottiegen.ui.Strings
import kotlin.math.roundToInt

/** Alpha travels through the generator as a percentage. */
private const val FULLY_OPAQUE_PERCENT = 100
private const val HEX_LENGTH = 6
private const val HEX_RADIX = 16
private const val CHANNEL_MAX = 255

/**
 * One color channel: the app's color field, whose picker also holds the opacity when [showAlpha]
 * is on. [trailing] — a button that opens fuller controls, say — sits after it.
 *
 * @param label the color's name.
 * @param color the color as `#RRGGBB`.
 * @param alpha its opacity, 0 to 100.
 * @param onColorChange called with the new `#RRGGBB`.
 * @param onAlphaChange called with the new opacity, 0 to 100.
 * @param modifier applied to the row.
 */
@Composable
fun ColorPickerRow(
    label: String,
    color: String,
    alpha: Int,
    onColorChange: (String) -> Unit,
    onAlphaChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showAlpha: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing10),
    ) {
        ColorField(
            color = hexColor(color, if (showAlpha) alpha else FULLY_OPAQUE_PERCENT),
            onColorChange = { picked ->
                picked ?: return@ColorField
                val hex = colorHex(picked)
                if (!hex.equals(color, ignoreCase = true)) onColorChange(hex)
                val pct = (picked.alpha * FULLY_OPAQUE_PERCENT).roundToInt()
                if (showAlpha && pct != alpha) onAlphaChange(pct)
            },
            label = label,
            labels = colorFieldLabels(),
            allowOpacity = showAlpha,
            modifier = Modifier.weight(1f).padding(vertical = spacing02),
        )
        trailing?.invoke()
    }
}

/** The picker's texts, from the generator's own strings. */
internal fun colorFieldLabels() = ColorFieldLabels(
    pick = Strings.chooseColor,
    none = Strings.colorFieldNone,
    opacity = Strings.editorPropOpacity,
    theme = Strings.colorFieldTheme,
    recent = Strings.colorFieldRecent,
    invalid = Strings.colorFieldInvalid,
)

/** `#RRGGBB` (hash optional) at [alphaPercent] opacity; null when it is not six hex digits. */
internal fun hexColor(hex: String, alphaPercent: Int = FULLY_OPAQUE_PERCENT): Color? {
    val digits = hex.trim().removePrefix("#")
    if (digits.length != HEX_LENGTH) return null
    val rgb = digits.toIntOrNull(HEX_RADIX) ?: return null
    return Color(
        red = (rgb shr 16) and CHANNEL_MAX,
        green = (rgb shr 8) and CHANNEL_MAX,
        blue = rgb and CHANNEL_MAX,
        alpha = alphaPercent.coerceIn(0, FULLY_OPAQUE_PERCENT) * CHANNEL_MAX / FULLY_OPAQUE_PERCENT,
    )
}

/** A color as `#RRGGBB`, upper-cased, its alpha dropped. */
internal fun colorHex(color: Color): String = "#%02X%02X%02X".format(
    (color.red * CHANNEL_MAX).roundToInt(),
    (color.green * CHANNEL_MAX).roundToInt(),
    (color.blue * CHANNEL_MAX).roundToInt(),
)
