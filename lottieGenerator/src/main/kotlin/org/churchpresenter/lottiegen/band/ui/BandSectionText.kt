package org.churchpresenter.lottiegen.band.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.hosanna.composables.button.SegmentedButton
import org.churchpresenter.hosanna.composables.button.TextStyleToggles
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.SegmentedButtonSize
import org.churchpresenter.hosanna.composables.model.SegmentedOption
import org.churchpresenter.hosanna.composables.model.TextStyleToggle
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.band.BandFontPicker
import org.churchpresenter.lottiegen.band.BibleLottieGenConfig
import org.churchpresenter.lottiegen.band.BibleLottieGenViewModel
import org.churchpresenter.lottiegen.lottie.TextShaping
import org.churchpresenter.lottiegen.lottie.rememberSystemFonts
import org.churchpresenter.lottiegen.model.LottieFont
import org.churchpresenter.lottiegen.ui.Strings
import org.churchpresenter.lottiegen.ui.Tokens
import org.churchpresenter.theme.AppTheme

private const val MIN_PREVIEW_SIZE = 12f
private const val MAX_PREVIEW_SIZE = 200f

/** The Text pane: the sample's face, its two colours and sizes, and the words themselves. */
@Composable
internal fun TextSection(viewModel: BibleLottieGenViewModel, fontPicker: BandFontPicker?) {
    val cfg = viewModel.config
    val kind = cfg.kind.name.lowercase()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val onFont: (String) -> Unit = { v -> viewModel.updateConfig { it.copy(previewFontFamily = v) } }
        if (fontPicker != null) {
            // The host's own picker, listing the machine's fonts each in its own face.
            fontPicker(cfg.previewFontFamily, onFont, Modifier.weight(1f))
        } else {
            val bundledFontNames = LottieFont.entries.map { it.familyName }
            val systemFontNames = rememberSystemFonts().filterNot { it in bundledFontNames }
            val fonts = bundledFontNames + systemFontNames
            Dropdown(
                entries = fonts.map { it to it }.map { MenuEntry.Item(key = it.first, label = it.second) },
                selectedKey = cfg.previewFontFamily,
                onSelect = onFont,
                modifier = Modifier.weight(1f),
                label = Strings.bandPreviewFont,
            )
        }
        // The app's style row, less what Lottie text cannot carry: no underline, no strikethrough.
        val styleNames = mapOf(
            TextStyleToggle.Bold to Strings.bandPreviewBold,
            TextStyleToggle.Italic to Strings.bandPreviewItalic,
            TextStyleToggle.Shadow to Strings.bandPreviewShadow,
        )
        TextStyleToggles(
            states = mapOf(
                TextStyleToggle.Bold to ToggleableState(cfg.previewBold),
                TextStyleToggle.Italic to ToggleableState(cfg.previewItalic),
                TextStyleToggle.Shadow to ToggleableState(cfg.previewShadow),
            ),
            onToggle = { toggled ->
                viewModel.updateConfig {
                    when (toggled) {
                        TextStyleToggle.Bold -> it.copy(previewBold = !it.previewBold)
                        TextStyleToggle.Italic -> it.copy(previewItalic = !it.previewItalic)
                        TextStyleToggle.Shadow -> it.copy(previewShadow = !it.previewShadow)
                        else -> it
                    }
                }
            },
            contentDescription = { styleNames.getValue(it) },
            shown = styleNames.keys,
        )
    }
    // The two colours side by side, each with its opacity; only the opacity reaches the file, the
    // colour is the preview's and the app's Bible settings supply the real one.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HexAlphaField(
            Strings.bandLabel("preview_text_1", kind).substringBefore(' '),
            cfg.previewTextColor,
            cfg.textAlpha,
            onChange = { c, a -> viewModel.updateConfig { it.copy(previewTextColor = c, textAlpha = a) } },
            modifier = Modifier.weight(1f),
        )
        HexAlphaField(
            Strings.bandLabel("reference", kind),
            cfg.previewReferenceColor,
            cfg.referenceAlpha,
            onChange = { c, a -> viewModel.updateConfig { it.copy(previewReferenceColor = c, referenceAlpha = a) } },
            modifier = Modifier.weight(1f),
        )
    }
    SliderGrid(
        listOf(
            GridSlider(
                Strings.bandLabel("text_size", kind),
                cfg.previewTextSizePx,
                MAX_PREVIEW_SIZE,
                MIN_PREVIEW_SIZE,
            ) { v -> viewModel.updateConfig { it.copy(previewTextSizePx = v) } },
            GridSlider(
                Strings.bandLabel("reference_size", kind),
                cfg.previewReferenceSizePx,
                MAX_PREVIEW_SIZE,
                MIN_PREVIEW_SIZE,
            ) { v -> viewModel.updateConfig { it.copy(previewReferenceSizePx = v) } },
        ),
    )
    EnumDropdown(
        Strings.textShaping,
        cfg.textShaping,
        TextShaping.entries,
        { Strings.bandEnumLabel("shaping", it.key) },
    ) { v -> viewModel.updateConfig { it.copy(textShaping = v) } }
    Text(
        Strings.textShapingHint,
        fontSize = AppTheme.typography.overline.fontSize,
        lineHeight = 14.sp,
        color = Tokens.HintText,
    )
    Hairline()
    BandSampleTextFields(viewModel, kind)
}

/** The sample verse and reference the preview draws, one tab per language the layout has a cell for. */
@Composable
private fun BandSampleTextFields(viewModel: BibleLottieGenViewModel, kind: String) {
    val cfg = viewModel.config
    var lang by remember { mutableStateOf(0) }
    // As many tabs as the layout has cells for -- one for [SlotLayout.SINGLE], up to four for a
    // grid -- so a language whose tab has scrolled out of reach by a layout change is never left
    // silently selected.
    val slotCount = cfg.layout.cellCount
    if (lang >= slotCount) lang = 0
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Caption(Strings.bandSampleText, Modifier.weight(1f))
        SegmentedButton(
            options = List(slotCount) { i -> SegmentedOption(Strings.bandLabel("preview_text_${i + 1}", kind)) },
            selectedIndex = lang,
            onSelectionChange = { lang = it },
            size = SegmentedButtonSize.Small,
        )
    }
    val text = previewTextOf(cfg, lang)
    val reference = previewReferenceOf(cfg, lang)
    TextField(
        value = text,
        onValueChange = { v -> viewModel.updateConfig { it.withPreviewText(lang, v) } },
        label = Strings.bandLabel("preview_text_1", kind).substringBefore(' '),
        multiline = true,
    )
    TextField(
        value = reference,
        onValueChange = { v -> viewModel.updateConfig { it.withPreviewReference(lang, v) } },
        label = Strings.bandLabel("reference", kind),
    )
}

/** [cfg]'s preview text for language [index], 0 to 3. */
private fun previewTextOf(cfg: BibleLottieGenConfig, index: Int): String =
    when (index) {
        0 -> cfg.previewText1
        1 -> cfg.previewText2
        2 -> cfg.previewText3
        else -> cfg.previewText4
    }

/** [cfg]'s preview reference for language [index], 0 to 3. */
private fun previewReferenceOf(cfg: BibleLottieGenConfig, index: Int): String =
    when (index) {
        0 -> cfg.previewReference1
        1 -> cfg.previewReference2
        2 -> cfg.previewReference3
        else -> cfg.previewReference4
    }

/** [BibleLottieGenConfig] with language [index]'s preview text replaced by [value]. */
private fun BibleLottieGenConfig.withPreviewText(
    index: Int,
    value: String,
): BibleLottieGenConfig = when (index) {
    0 -> copy(previewText1 = value)
    1 -> copy(previewText2 = value)
    2 -> copy(previewText3 = value)
    else -> copy(previewText4 = value)
}

/** [BibleLottieGenConfig] with language [index]'s preview reference replaced by [value]. */
private fun BibleLottieGenConfig.withPreviewReference(
    index: Int,
    value: String,
): BibleLottieGenConfig = when (index) {
    0 -> copy(previewReference1 = value)
    1 -> copy(previewReference2 = value)
    2 -> copy(previewReference3 = value)
    else -> copy(previewReference4 = value)
}
