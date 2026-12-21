package org.churchpresenter.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.ColourAdjust
import org.churchpresenter.settings.OutputMerge
import org.churchpresenter.settings.TileCorrection
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.wall_black_level
import org.churchpresenter.strings.generated.resources.wall_brightness
import org.churchpresenter.strings.generated.resources.wall_colour_caption
import org.churchpresenter.strings.generated.resources.wall_colour_copy
import org.churchpresenter.strings.generated.resources.wall_contrast
import org.churchpresenter.strings.generated.resources.wall_gain_blue
import org.churchpresenter.strings.generated.resources.wall_gain_green
import org.churchpresenter.strings.generated.resources.wall_gain_red
import org.churchpresenter.strings.generated.resources.wall_gamma
import org.churchpresenter.strings.generated.resources.wall_lut
import org.churchpresenter.strings.generated.resources.wall_lut_choose
import org.churchpresenter.strings.generated.resources.wall_lut_clear
import org.churchpresenter.strings.generated.resources.wall_lut_filter
import org.churchpresenter.strings.generated.resources.wall_lut_sub
import org.churchpresenter.strings.generated.resources.wall_percent
import org.churchpresenter.strings.generated.resources.wall_saturation
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.io.File
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.math.roundToInt

private const val PERCENT = 100f
private const val GAIN_MAX = 200
private const val TONE_MAX = 300
private const val BLACK_MAX = 50
private const val STEP = 5
private const val BRIGHTNESS_MAX = 100

/** Brightness, contrast, colour, gamma, per-channel gain and black level for one tile, and a colour table. */
@Composable
internal fun WallColourEditor(
    c: TileCorrection,
    merge: OutputMerge,
    edit: ((TileCorrection) -> TileCorrection) -> Unit,
    onChange: (OutputMerge) -> Unit,
) {
    val k = c.colour
    val set: (ColourAdjust) -> Unit = { next -> edit { it.copy(colour = next) } }
    SettingsGroup(caption = stringResource(Res.string.wall_colour_caption), key = "wall-colour") {
        ColourRow(Res.string.wall_brightness, k.brightness, -BRIGHTNESS_MAX..BRIGHTNESS_MAX) {
            set(k.copy(brightness = it))
        }
        ColourRow(Res.string.wall_contrast, k.contrast, 0..TONE_MAX) { set(k.copy(contrast = it)) }
        ColourRow(Res.string.wall_saturation, k.saturation, 0..TONE_MAX) { set(k.copy(saturation = it)) }
        ColourRow(Res.string.wall_gamma, k.gamma, 10..TONE_MAX) { set(k.copy(gamma = it)) }
        ColourRow(Res.string.wall_gain_red, k.gainRed, 0..GAIN_MAX) { set(k.copy(gainRed = it)) }
        ColourRow(Res.string.wall_gain_green, k.gainGreen, 0..GAIN_MAX) { set(k.copy(gainGreen = it)) }
        ColourRow(Res.string.wall_gain_blue, k.gainBlue, 0..GAIN_MAX) { set(k.copy(gainBlue = it)) }
        ColourRow(Res.string.wall_black_level, k.blackLevel, 0..BLACK_MAX) { set(k.copy(blackLevel = it)) }
        LutRow(k.lut) { path -> onChange(merge.withEveryCorrection { it.copy(colour = it.colour.copy(lut = path)) }) }
        SettingsWideRow {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing08)) {
                StandardButton(
                    text = stringResource(Res.string.wall_colour_copy),
                    onClick = { onChange(merge.withEveryCorrection { it.copy(colour = k) }) },
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }
    }
}

/** A colour setting held as a fraction, edited as a whole percentage. */
@Composable
private fun ColourRow(label: StringResource, value: Float, range: IntRange, onChange: (Float) -> Unit) {
    SettingsRow(label = stringResource(label)) {
        RowStepper(
            (value * PERCENT).roundToInt(),
            { onChange(it / PERCENT) },
            range,
            step = STEP,
            unit = stringResource(Res.string.wall_percent),
        )
    }
}

/** The `.cube` file every tile of the wall uses, chosen off the event thread by the file chooser. */
@Composable
private fun LutRow(path: String, onChange: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val filter = stringResource(Res.string.wall_lut_filter)
    SettingsRow(label = stringResource(Res.string.wall_lut), sub = stringResource(Res.string.wall_lut_sub)) {
        if (path.isNotEmpty()) Text(File(path).name, fontSize = AppTheme.typography.captionSmall.fontSize)
        StandardButton(
            text = stringResource(Res.string.wall_lut_choose),
            onClick = {
                scope.launch {
                    val start = File(path.ifEmpty { System.getProperty("user.home") }).toPath()
                    FileChooser.platformInstance.chooseSingle(
                        path = start,
                        filters = listOf(FileNameExtensionFilter(filter, "cube")),
                        title = "",
                        selectDirectory = false,
                    )?.let { onChange(it.toString()) }
                }
            },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
        if (path.isNotEmpty()) {
            StandardButton(
                text = stringResource(Res.string.wall_lut_clear),
                onClick = { onChange("") },
                hierarchy = ButtonHierarchy.Tertiary,
                intent = ButtonIntent.Neutral,
            )
        }
    }
}
