package org.churchpresenter.songs

import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.button.IconButton
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.SongTextOverrides
import org.churchpresenter.icons.generated.resources.ic_close
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.songSettingsFor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.churchpresenter.hosanna.composables.field.ColorField
import org.churchpresenter.hosanna.composables.model.ColorFieldLabels
import org.churchpresenter.strings.generated.resources.color_field_invalid
import org.churchpresenter.strings.generated.resources.color_field_recent
import org.churchpresenter.strings.generated.resources.dialog_choose_color
import org.churchpresenter.strings.generated.resources.none
import org.churchpresenter.strings.generated.resources.canvas_opacity
import org.churchpresenter.strings.generated.resources.theme
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import kotlin.math.roundToInt
import org.churchpresenter.sharedui.composables.FontSettingsDropdown
import org.churchpresenter.sharedui.utils.rememberSystemFonts
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.song_look_color
import org.churchpresenter.strings.generated.resources.song_look_font
import org.churchpresenter.strings.generated.resources.song_look_size
import org.churchpresenter.strings.generated.resources.song_look_size_down
import org.churchpresenter.strings.generated.resources.song_look_size_up
import org.churchpresenter.strings.generated.resources.song_look_sub
import org.churchpresenter.strings.generated.resources.song_look_title
import org.churchpresenter.strings.generated.resources.song_look_use_profile
import org.churchpresenter.strings.generated.resources.song_look_voice2
import org.churchpresenter.strings.generated.resources.song_look_voice3
import org.churchpresenter.theme.DefaultAppShapes
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12

/** Test handles for the song look card's controls. */
internal const val SONG_LOOK_SIZE_TAG = "song_look_size"
internal const val SONG_LOOK_RESET_TAG = "song_look_reset_"

private const val SIZE_STEP = 10
private val CardShape = DefaultAppShapes.row
private val LABEL_WIDTH = 96.dp
private val FIELD_WIDTH = 190.dp
private val FIELD_HEIGHT = 30.dp

/**
 * This song's own font, size and colours over the profile's — written into the song file, so the
 * song looks this way on every output and on every machine it is copied to. A row that shows the
 * profile's value is following it; changing it makes it the song's, and its × hands it back.
 */
@Composable
internal fun SongLookCard(state: EditSongState, appSettings: AppSettings, profile: OutputProfile?) {
    val song = profile?.let { appSettings.songSettingsFor(it) } ?: appSettings.songSettings
    val lowerThird = profile?.isLowerThird == true
    val own = state.textOverrides
    fun edit(change: (SongTextOverrides) -> SongTextOverrides) {
        state.textOverrides = change(state.textOverrides)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AppTheme.colors.outlineVariant, CardShape)
            .padding(spacing12),
        verticalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        Text(
            text = stringResource(Res.string.song_look_title),
            fontWeight = FontWeight.SemiBold,
            style = AppTheme.typography.body,
        )
        Text(
            text = stringResource(Res.string.song_look_sub),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurfaceVariant,
        )
        LookRow(
            Res.string.song_look_font,
            custom = own.font.isNotBlank(),
            onReset = { edit { it.copy(font = "") } },
            key = "font",
        ) {
            FontSettingsDropdown(
                value = own.font.ifBlank { if (lowerThird) song.lyricsLowerThirdFontType else song.lyricsFontType },
                fonts = rememberSystemFonts(),
                onValueChange = { v -> edit { it.copy(font = v) } },
                modifier = Modifier.width(FIELD_WIDTH).height(FIELD_HEIGHT),
                fillWidth = true,
            )
        }
        LookRow(
            Res.string.song_look_size,
            custom = own.sizePercent != SongTextOverrides.FULL_SIZE_PERCENT,
            onReset = { edit { it.copy(sizePercent = SongTextOverrides.FULL_SIZE_PERCENT) } },
            key = "size",
        ) {
            SizeStepper(own.sizePercent) { v -> edit { it.copy(sizePercent = v) } }
        }
        LookRow(
            Res.string.song_look_color,
            custom = own.color.isNotBlank(),
            onReset = { edit { it.copy(color = "") } },
            key = "color",
        ) {
            SongColorField(
                color = own.color.ifBlank { if (lowerThird) song.lyricsLowerThirdColor else song.lyricsColor },
                onColorChange = { v -> edit { it.copy(color = v) } },
                modifier = Modifier.width(FIELD_WIDTH),
            )
        }
        LookRow(
            Res.string.song_look_voice2,
            custom = own.secondVoiceColor.isNotBlank(),
            onReset = { edit { it.copy(secondVoiceColor = "") } },
            key = "voice2",
        ) {
            SongColorField(
                color = own.secondVoiceColor.ifBlank { song.layoutExtras.secondVoiceColor },
                onColorChange = { v -> edit { it.copy(secondVoiceColor = v) } },
                modifier = Modifier.width(FIELD_WIDTH),
            )
        }
        LookRow(
            Res.string.song_look_voice3,
            custom = own.thirdVoiceColor.isNotBlank(),
            onReset = { edit { it.copy(thirdVoiceColor = "") } },
            key = "voice3",
        ) {
            SongColorField(
                color = own.thirdVoiceColor.ifBlank { song.layoutExtras.thirdVoiceColor },
                onColorChange = { v -> edit { it.copy(thirdVoiceColor = v) } },
                modifier = Modifier.width(FIELD_WIDTH),
            )
        }
    }
}

/** One override: its name, its control, and — while the song has its own value — the × that drops it. */
@Composable
private fun LookRow(
    label: StringResource,
    custom: Boolean,
    onReset: () -> Unit,
    key: String,
    control: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing04)) {
        Text(
            text = stringResource(label),
            style = AppTheme.typography.caption,
            fontWeight = if (custom) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.width(LABEL_WIDTH),
        )
        control()
        Box(Modifier.size(28.dp)) {
            if (custom) {
                IconButton(
                    icon = painterResource(IconRes.drawable.ic_close),
                    contentDescription = stringResource(Res.string.song_look_use_profile),
                    onClick = onReset,
                    modifier = Modifier.testTag(SONG_LOOK_RESET_TAG + key),
                    size = IconButtonSize.Small,
                    hierarchy = ButtonHierarchy.Tertiary,
                    intent = ButtonIntent.Neutral,
                )
            }
        }
    }
}

/** A look color stored as `#RRGGBB`, edited with the kit's color field; its name sits in the row beside it. */
@Composable
private fun SongColorField(color: String, onColorChange: (String) -> Unit, modifier: Modifier) {
    ColorField(
        color = parseSongColor(color),
        onColorChange = { picked -> picked?.let { onColorChange(songColorHex(it)) } },
        label = "",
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

/** `#RRGGBB` or `#AARRGGBB` as a color, or null when it is neither. */
internal fun parseSongColor(hex: String): Color? {
    val digits = hex.trim().removePrefix("#")
    val argb = when (digits.length) {
        RGB_DIGITS -> digits.toLongOrNull(HEX_RADIX)?.or(OPAQUE)
        ARGB_DIGITS -> digits.toLongOrNull(HEX_RADIX)
        else -> null
    }
    return argb?.let { Color(it.toInt()) }
}

/** [color] as `#RRGGBB`. */
internal fun songColorHex(color: Color): String = "#%06X".format(color.toArgb() and RGB_MASK)

private const val RGB_DIGITS = 6
private const val ARGB_DIGITS = 8
private const val HEX_RADIX = 16
private const val OPAQUE = 0xFF000000L
private const val RGB_MASK = 0xFFFFFF

/** The size as a percentage of the profile's, typed or stepped within the range a song may take. */
@Composable
private fun SizeStepper(percent: Int, onChange: (Int) -> Unit) {
    NumberField(
        value = percent.toDouble(),
        onValueChange = { onChange(it.roundToInt()) },
        label = "",
        range = SIZE_RANGE,
        actions = NumberFieldActions(
            increase = stringResource(Res.string.song_look_size_up),
            decrease = stringResource(Res.string.song_look_size_down),
        ),
        modifier = Modifier.width(FIELD_WIDTH).testTag(SONG_LOOK_SIZE_TAG),
    )
}

private val SIZE_RANGE = NumberRange(
    SongTextOverrides.MIN_SIZE_PERCENT.toDouble(),
    SongTextOverrides.MAX_SIZE_PERCENT.toDouble(),
    step = SIZE_STEP.toDouble(),
)
