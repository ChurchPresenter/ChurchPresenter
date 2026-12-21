package org.churchpresenter.songs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatClear
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.SongTextOverrides
import org.churchpresenter.hosanna.composables.button.TextAlignmentButtons
import org.churchpresenter.hosanna.composables.button.TextStyleToggles
import org.churchpresenter.hosanna.composables.model.TextAlignment
import org.churchpresenter.hosanna.composables.model.TextStyleToggle
import org.churchpresenter.hosanna.composables.selection.Checkbox
import org.churchpresenter.hosanna.composables.surface.VerticalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.sharedui.composables.FontSettingsDropdown
import org.churchpresenter.sharedui.composables.TooltipIconButton
import org.churchpresenter.sharedui.utils.rememberSystemFonts
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.align_center
import org.churchpresenter.strings.generated.resources.align_left
import org.churchpresenter.strings.generated.resources.align_right
import org.churchpresenter.strings.generated.resources.song_format_auto_size
import org.churchpresenter.strings.generated.resources.song_format_reset
import org.churchpresenter.strings.generated.resources.song_look_size_down
import org.churchpresenter.strings.generated.resources.song_look_size_up
import org.churchpresenter.strings.generated.resources.text_outline
import org.churchpresenter.strings.generated.resources.tooltip_bold
import org.churchpresenter.strings.generated.resources.tooltip_italic
import org.churchpresenter.strings.generated.resources.tooltip_shadow
import org.churchpresenter.strings.generated.resources.tooltip_underline
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.jetbrains.compose.resources.stringResource

/** Test handles for the formatting bar. */
internal const val FORMAT_BAR_TAG = "song_format_bar"
internal const val FORMAT_SIZE_TAG = "song_format_size"

private const val SIZE_STEP = 10
private val BAR_HEIGHT = 44.dp
private val FONT_WIDTH = 190.dp
private val FIELD_HEIGHT = 30.dp
private val SIZE_LABEL_WIDTH = 44.dp

/**
 * The song editor's formatting bar, as EasyWorship's sits above its slides: font, size, colour,
 * bold, italic, underline, shadow, outline, alignment and auto resize, for the whole song.
 *
 * Each control shows what the song is drawn with -- its own setting where it has one, the
 * profile's ([theme]) where it does not -- and setting one makes it the song's. Reset styles hands
 * them all back to the profile.
 */
@Composable
internal fun SongFormatBar(
    look: SongTextOverrides,
    theme: SongSettings,
    onLookChange: (SongTextOverrides) -> Unit,
    modifier: Modifier = Modifier,
) {
    fun edit(change: SongTextOverrides.() -> SongTextOverrides) = onLookChange(look.change())
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(BAR_HEIGHT)
            .background(AppTheme.colors.surfaceContainer)
            .padding(horizontal = spacing12)
            .testTag(FORMAT_BAR_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        FontSettingsDropdown(
            value = look.font.ifBlank { theme.lyricsFontType },
            fonts = rememberSystemFonts(),
            onValueChange = { v -> edit { copy(font = v) } },
            modifier = Modifier.width(FONT_WIDTH).height(FIELD_HEIGHT),
            fillWidth = true,
        )
        SizeControls(look.sizePercent) { v -> edit { copy(sizePercent = v) } }
        SongColorField(
            color = look.color.ifBlank { theme.lyricsColor },
            onColorChange = { v -> edit { copy(color = v) } },
        )
        BarDivider()
        StyleToggles(look, theme, ::edit)
        BarDivider()
        AlignmentButtons(look.alignment.ifBlank { theme.lyricsHorizontalAlignment }) { v ->
            edit { copy(alignment = v) }
        }
        BarDivider()
        AutoSizeToggle(look.autoSize ?: theme.lyricsFontSizeAutoFit) { on -> edit { copy(autoSize = on) } }
        Spacer(Modifier.weight(1f))
        TooltipIconButton(
            painter = rememberVectorPainter(Icons.Default.FormatClear),
            text = stringResource(Res.string.song_format_reset),
            onClick = { onLookChange(SongTextOverrides()) },
            enabled = look.isCustom,
        )
    }
}

@Composable
private fun StyleToggles(
    look: SongTextOverrides,
    theme: SongSettings,
    edit: (SongTextOverrides.() -> SongTextOverrides) -> Unit,
) {
    val bold = look.bold ?: theme.lyricsBold
    val italic = look.italic ?: theme.lyricsItalic
    val underline = look.underline ?: theme.lyricsUnderline
    val shadow = look.shadow ?: theme.lyricsShadow
    val outline = look.outline ?: theme.outlines.lyrics.enabled
    val names = mapOf(
        TextStyleToggle.Bold to stringResource(Res.string.tooltip_bold),
        TextStyleToggle.Italic to stringResource(Res.string.tooltip_italic),
        TextStyleToggle.Underline to stringResource(Res.string.tooltip_underline),
        TextStyleToggle.Shadow to stringResource(Res.string.tooltip_shadow),
        TextStyleToggle.Outline to stringResource(Res.string.text_outline),
    )
    TextStyleToggles(
        states = mapOf(
            TextStyleToggle.Bold to ToggleableState(bold),
            TextStyleToggle.Italic to ToggleableState(italic),
            TextStyleToggle.Underline to ToggleableState(underline),
            TextStyleToggle.Shadow to ToggleableState(shadow),
            TextStyleToggle.Outline to ToggleableState(outline),
        ),
        onToggle = { style ->
            when (style) {
                TextStyleToggle.Bold -> edit { copy(bold = !bold) }
                TextStyleToggle.Italic -> edit { copy(italic = !italic) }
                TextStyleToggle.Underline -> edit { copy(underline = !underline) }
                TextStyleToggle.Shadow -> edit { copy(shadow = !shadow) }
                TextStyleToggle.Outline -> edit { copy(outline = !outline) }
                TextStyleToggle.Strikethrough -> Unit
            }
        },
        contentDescription = { names[it].orEmpty() },
        shown = names.keys,
    )
}

private val ALIGNMENTS = mapOf(
    TextAlignment.Left to SongTextOverrides.ALIGN_LEFT,
    TextAlignment.Center to SongTextOverrides.ALIGN_CENTER,
    TextAlignment.Right to SongTextOverrides.ALIGN_RIGHT,
)

@Composable
private fun AlignmentButtons(selected: String, onChange: (String) -> Unit) {
    val names = mapOf(
        TextAlignment.Left to stringResource(Res.string.align_left),
        TextAlignment.Center to stringResource(Res.string.align_center),
        TextAlignment.Right to stringResource(Res.string.align_right),
    )
    TextAlignmentButtons(
        horizontal = ALIGNMENTS.entries.firstOrNull { it.value == selected }?.key,
        vertical = null,
        onAlignmentChange = { picked -> ALIGNMENTS[picked]?.let(onChange) },
        contentDescription = { names[it].orEmpty() },
        shown = ALIGNMENTS.keys,
    )
}

/** The size as a percentage of the profile's, a step down and a step up, as EasyWorship's A▼ A▲. */
@Composable
private fun SizeControls(percent: Int, onChange: (Int) -> Unit) {
    val range = SongTextOverrides.MIN_SIZE_PERCENT..SongTextOverrides.MAX_SIZE_PERCENT
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag(FORMAT_SIZE_TAG)) {
        TooltipIconButton(
            painter = rememberVectorPainter(Icons.Default.TextDecrease),
            text = stringResource(Res.string.song_look_size_down),
            onClick = { onChange((percent - SIZE_STEP).coerceIn(range)) },
            enabled = percent > range.first,
        )
        Box(Modifier.width(SIZE_LABEL_WIDTH), contentAlignment = Alignment.Center) {
            Text("$percent%", style = AppTheme.typography.label)
        }
        TooltipIconButton(
            painter = rememberVectorPainter(Icons.Default.TextIncrease),
            text = stringResource(Res.string.song_look_size_up),
            onClick = { onChange((percent + SIZE_STEP).coerceIn(range)) },
            enabled = percent < range.last,
        )
    }
}

/** Auto resize: on, the lyrics shrink to fit the screen; off, they keep the size set. */
@Composable
private fun AutoSizeToggle(on: Boolean, onChange: (Boolean) -> Unit) {
    Checkbox(
        checked = on,
        onCheckedChange = onChange,
        label = stringResource(Res.string.song_format_auto_size),
        compact = true,
    )
}

@Composable
private fun BarDivider() {
    VerticalDivider(Modifier.height(24.dp), color = AppTheme.colors.outlineVariant)
}
