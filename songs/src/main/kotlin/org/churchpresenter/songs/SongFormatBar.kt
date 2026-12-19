package org.churchpresenter.songs

import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatClear
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.hosanna.composables.surface.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.SongTextOverrides
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.sharedui.composables.ColorPickerField
import org.churchpresenter.sharedui.composables.FontSettingsDropdown
import org.churchpresenter.sharedui.composables.HorizontalAlignmentButtons
import org.churchpresenter.sharedui.composables.TextStyleButtons
import org.churchpresenter.sharedui.composables.TooltipIconButton
import org.churchpresenter.sharedui.utils.rememberSystemFonts
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.song_format_auto_size
import org.churchpresenter.strings.generated.resources.song_format_reset
import org.churchpresenter.strings.generated.resources.song_look_size_down
import org.churchpresenter.strings.generated.resources.song_look_size_up
import org.churchpresenter.strings.generated.resources.text_outline
import org.churchpresenter.strings.generated.resources.text_style_outline
import org.churchpresenter.theme.components.RaisedCheckbox
import org.churchpresenter.theme.components.TextStyleToggleButton
import org.jetbrains.compose.resources.stringResource

/** Test handles for the formatting bar. */
internal const val FORMAT_BAR_TAG = "song_format_bar"
internal const val FORMAT_SIZE_TAG = "song_format_size"

private const val SIZE_STEP = 10
private val BAR_HEIGHT = 44.dp
private val FONT_WIDTH = 190.dp
private val COLOR_WIDTH = 120.dp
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
        ColorPickerField(
            color = look.color.ifBlank { theme.lyricsColor },
            onColorChange = { v -> edit { copy(color = v) } },
            modifier = Modifier.width(COLOR_WIDTH).height(FIELD_HEIGHT),
        )
        BarDivider()
        StyleToggles(look, theme, ::edit)
        BarDivider()
        HorizontalAlignmentButtons(
            selectedAlignment = look.alignment.ifBlank { theme.lyricsHorizontalAlignment },
            onAlignmentChange = { v -> edit { copy(alignment = v) } },
            leftValue = SongTextOverrides.ALIGN_LEFT,
            centerValue = SongTextOverrides.ALIGN_CENTER,
            rightValue = SongTextOverrides.ALIGN_RIGHT,
        )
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
    val outline = look.outline ?: theme.outlines.lyrics.enabled
    Row(horizontalArrangement = Arrangement.spacedBy(spacing04), verticalAlignment = Alignment.CenterVertically) {
        TextStyleButtons(
            bold = look.bold ?: theme.lyricsBold,
            italic = look.italic ?: theme.lyricsItalic,
            underline = look.underline ?: theme.lyricsUnderline,
            shadow = look.shadow ?: theme.lyricsShadow,
            onBoldChange = { on -> edit { copy(bold = on) } },
            onItalicChange = { on -> edit { copy(italic = on) } },
            onUnderlineChange = { on -> edit { copy(underline = on) } },
            onShadowChange = { on -> edit { copy(shadow = on) } },
        )
        TextStyleToggleButton(
            label = stringResource(Res.string.text_style_outline),
            tooltip = stringResource(Res.string.text_outline),
            isActive = outline,
            fontWeight = FontWeight.Bold,
            onClick = { edit { copy(outline = !outline) } },
        )
    }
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
    Row(
        modifier = Modifier.toggleable(value = on, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing06),
    ) {
        RaisedCheckbox(checked = on, onCheckedChange = null)
        Text(stringResource(Res.string.song_format_auto_size), style = AppTheme.typography.label)
    }
}

@Composable
private fun BarDivider() {
    VerticalDivider(Modifier.height(24.dp), color = AppTheme.colors.outlineVariant)
}
