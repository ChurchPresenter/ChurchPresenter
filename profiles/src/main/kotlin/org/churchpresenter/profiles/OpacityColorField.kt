package org.churchpresenter.profiles

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlin.math.roundToInt
import org.churchpresenter.sharedui.composables.HexColorField
import org.churchpresenter.sharedui.composables.cpColorToHex
import org.churchpresenter.sharedui.composables.cpTryParseHex

/**
 * A color whose opacity is stored apart from it, edited in one kit color field with its opacity
 * control; [onChange] gets the opaque `#RRGGBB` and the opacity as 0–1.
 */
@Composable
internal fun OpacityColorField(
    label: String,
    color: String,
    opacity: Float,
    onChange: (String, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    HexColorField(
        label = label,
        color = withOpacity(color, opacity),
        onColorChange = { hex ->
            val picked = cpTryParseHex(hex) ?: return@HexColorField
            onChange(cpColorToHex(picked), picked.alpha)
        },
        modifier = modifier,
        allowOpacity = true,
    )
}

/** [hex] as `#AARRGGBB` at [opacity]; a value that is not a color is passed through. */
internal fun withOpacity(hex: String, opacity: Float): String {
    val parsed = cpTryParseHex(hex) ?: return hex
    val alpha = (opacity.coerceIn(0f, 1f) * MAX_CHANNEL).roundToInt()
    return "#%02X".format(alpha) + cpColorToHex(parsed).removePrefix("#")
}

private const val MAX_CHANNEL = 255
