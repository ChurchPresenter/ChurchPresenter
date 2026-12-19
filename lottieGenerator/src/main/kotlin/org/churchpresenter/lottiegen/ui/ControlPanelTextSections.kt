package org.churchpresenter.lottiegen.ui
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.ControlTag
import org.churchpresenter.lottiegen.GuidedControl
import org.churchpresenter.lottiegen.LottieGenState
import org.churchpresenter.lottiegen.NoControlTag
import org.churchpresenter.lottiegen.band.BandFontPicker
import org.churchpresenter.lottiegen.editor.ui.OptionDropdown
import org.churchpresenter.lottiegen.lottie.TextShaping
import org.churchpresenter.lottiegen.lottie.rememberSystemFonts
import org.churchpresenter.lottiegen.model.LottieFont
import org.churchpresenter.lottiegen.ui.components.CollapsibleSection
import org.churchpresenter.lottiegen.ui.components.ColorPickerRow
import org.churchpresenter.lottiegen.ui.components.HiddenFieldWarning
import org.churchpresenter.lottiegen.ui.components.LottieFloatField
import org.churchpresenter.lottiegen.ui.components.LottieIntField
import org.churchpresenter.lottiegen.ui.components.LottieTextField
import org.churchpresenter.lottiegen.ui.components.SectionCard
import org.churchpresenter.theme.AppTheme
import java.text.MessageFormat

private const val BOLD_WEIGHT = 700
private const val NORMAL_WEIGHT = 400

/** A field's own "Hide X" checkbox is checked, so it won't render. */
private fun fieldHiddenTooltip(hideCheckboxLabel: String): String =
    MessageFormat.format(Strings.byKey("field_hidden_tooltip"), hideCheckboxLabel)

@Composable
internal fun TextSection(viewModel: LottieGenState, controlTag: ControlTag = NoControlTag) {
    val cfg = viewModel.config
    // ═══ Text ═══
    SectionCard(Strings.sectionText) {
        LottieTextField(
            value = cfg.nameText,
            onValueChange = { viewModel.updateConfig { c -> c.copy(nameText = it) } },
            label = Strings.name,
            trailingIcon = if (cfg.hideName && cfg.nameText.isNotEmpty()) {
                { HiddenFieldWarning(fieldHiddenTooltip(Strings.hideName)) }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth().then(controlTag(GuidedControl.NAME)),
            singleLine = true,
        )
        LottieTextField(
            value = cfg.infoText,
            onValueChange = { viewModel.updateConfig { c -> c.copy(infoText = it) } },
            label = Strings.info,
            trailingIcon = if (cfg.hideInfo && cfg.infoText.isNotEmpty()) {
                { HiddenFieldWarning(fieldHiddenTooltip(Strings.hideInfo)) }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth().then(controlTag(GuidedControl.INFO)),
            singleLine = true,
        )
        LottieTextField(
            value = cfg.detailText,
            onValueChange = { viewModel.updateConfig { c -> c.copy(detailText = it) } },
            label = Strings.detail,
            trailingIcon = if (cfg.hideDetail && cfg.detailText.isNotEmpty()) {
                { HiddenFieldWarning(fieldHiddenTooltip(Strings.hideDetail)) }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
    }
}

@Composable
internal fun TextStyleSection(viewModel: LottieGenState, fontPicker: BandFontPicker? = null) {
    val cfg = viewModel.config
    CollapsibleSection(Strings.sectionTextStyle, hint = cfg.fontFamily) {
        FontAndSizeRows(viewModel, fontPicker)
        WeightRow(viewModel)
        CaseRow(viewModel)
        DetailWeightAndCaseRow(viewModel)
        TextShapingRow(viewModel)
    }
}

/** Whole lines or letter by letter: written into the file, so the app draws it the same way. */
@Composable
private fun TextShapingRow(viewModel: LottieGenState) {
    OptionDropdown(
        label = Strings.textShaping,
        options = TextShaping.entries.toList(),
        selected = TextShaping.fromKey(viewModel.config.textShaping),
        display = { Strings.bandEnumLabel("shaping", it.key) },
        onSelect = { mode -> viewModel.updateConfig { it.copy(textShaping = mode.key) } },
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        Strings.textShapingHint,
        fontSize = AppTheme.typography.overline.fontSize,
        lineHeight = 14.sp,
        color = Tokens.UnitText,
    )
}

/** The family, the base size, and the two line sizes. */
@Composable
private fun FontAndSizeRows(viewModel: LottieGenState, fontPicker: BandFontPicker?) {
    val cfg = viewModel.config
    FieldRow {
        if (fontPicker != null) {
            // The host's own picker: searchable, grouped, each family shown in its own face.
            fontPicker(
                cfg.fontFamily,
                { viewModel.updateConfig { c -> c.copy(fontFamily = it) } },
                Modifier.weight(1f),
            )
        } else {
            val bundledFontNames = remember { LottieFont.entries.map { it.familyName }.toSet() }
            val systemFontNames = rememberSystemFonts().filterNot { it in bundledFontNames }
            val bundled = LottieFont.entries.map { MenuEntry.Item(it.familyName, it.familyName) }
            val system = systemFontNames.map { MenuEntry.Item(it, it) }
            Dropdown(
                entries = if (system.isEmpty()) bundled else bundled + MenuEntry.Divider + system,
                selectedKey = cfg.fontFamily,
                onSelect = { name -> viewModel.updateConfig { it.copy(fontFamily = name) } },
                modifier = Modifier.weight(1f),
                label = Strings.font,
                placeholder = cfg.fontFamily,
            )
        }
        LottieIntField(
            label = Strings.baseSize,
            value = cfg.baseSize,
            onCommit = { s -> viewModel.updateConfig { c -> c.copy(baseSize = s) } },
            range = MIN_BASE_SIZE..MAX_BASE_SIZE,
            modifier = Modifier.weight(1f),
        )
    }
    FieldRow {
        LottieFloatField(
            label = Strings.nameSize,
            value = cfg.nameSize,
            onCommit = { s -> viewModel.updateConfig { c -> c.copy(nameSize = s) } },
            range = MIN_TEXT_EM..MAX_TEXT_EM,
            step = EM_STEP,
            decimals = 2,
            modifier = Modifier.weight(1f),
        )
        LottieFloatField(
            label = Strings.infoSize,
            value = cfg.infoSize,
            onCommit = { s -> viewModel.updateConfig { c -> c.copy(infoSize = s) } },
            range = MIN_TEXT_EM..MAX_TEXT_EM,
            step = EM_STEP,
            decimals = 2,
            modifier = Modifier.weight(1f),
        )
    }
    FieldRow {
        LottieFloatField(
            label = Strings.detailSize,
            value = cfg.detailSize,
            onCommit = { s -> viewModel.updateConfig { c -> c.copy(detailSize = s) } },
            range = MIN_TEXT_EM..MAX_TEXT_EM,
            step = EM_STEP,
            decimals = 2,
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.weight(1f))
    }
}

/** Bold or regular, per line. */
@Composable
private fun WeightRow(viewModel: LottieGenState) {
    val cfg = viewModel.config
    FieldRow {
        OptionDropdown(
            label = Strings.nameWeight,
            options = listOf(BOLD_WEIGHT, NORMAL_WEIGHT),
            selected = if (cfg.nameWeight >= BOLD_WEIGHT) BOLD_WEIGHT else NORMAL_WEIGHT,
            display = { if (it >= BOLD_WEIGHT) Strings.bold else Strings.normal },
            onSelect = { weight -> viewModel.updateConfig { it.copy(nameWeight = weight) } },
            modifier = Modifier.weight(1f),
        )
        OptionDropdown(
            label = Strings.infoWeight,
            options = listOf(NORMAL_WEIGHT, BOLD_WEIGHT),
            selected = if (cfg.infoWeight >= BOLD_WEIGHT) BOLD_WEIGHT else NORMAL_WEIGHT,
            display = { if (it >= BOLD_WEIGHT) Strings.bold else Strings.normal },
            onSelect = { weight -> viewModel.updateConfig { it.copy(infoWeight = weight) } },
            modifier = Modifier.weight(1f),
        )
    }
}

/** Uppercase or as typed, per line. */
@Composable
private fun CaseRow(viewModel: LottieGenState) {
    val cfg = viewModel.config
    FieldRow {
        OptionDropdown(
            label = Strings.nameTransform,
            options = listOf("uppercase", "none"),
            selected = if (cfg.nameTransform == "uppercase") "uppercase" else "none",
            display = { if (it == "uppercase") Strings.uppercase else Strings.none },
            onSelect = { case -> viewModel.updateConfig { it.copy(nameTransform = case) } },
            modifier = Modifier.weight(1f),
        )
        OptionDropdown(
            label = Strings.infoTransform,
            options = listOf("none", "uppercase"),
            selected = if (cfg.infoTransform == "uppercase") "uppercase" else "none",
            display = { if (it == "uppercase") Strings.uppercase else Strings.none },
            onSelect = { case -> viewModel.updateConfig { it.copy(infoTransform = case) } },
            modifier = Modifier.weight(1f),
        )
    }
}

/** The detail line's weight and case, sharing one row since there is no third line to pair it with. */
@Composable
private fun DetailWeightAndCaseRow(viewModel: LottieGenState) {
    val cfg = viewModel.config
    FieldRow {
        OptionDropdown(
            label = Strings.detailWeight,
            options = listOf(NORMAL_WEIGHT, BOLD_WEIGHT),
            selected = if (cfg.detailWeight >= BOLD_WEIGHT) BOLD_WEIGHT else NORMAL_WEIGHT,
            display = { if (it >= BOLD_WEIGHT) Strings.bold else Strings.normal },
            onSelect = { weight -> viewModel.updateConfig { it.copy(detailWeight = weight) } },
            modifier = Modifier.weight(1f),
        )
        OptionDropdown(
            label = Strings.detailTransform,
            options = listOf("none", "uppercase"),
            selected = if (cfg.detailTransform == "uppercase") "uppercase" else "none",
            display = { if (it == "uppercase") Strings.uppercase else Strings.none },
            onSelect = { case -> viewModel.updateConfig { it.copy(detailTransform = case) } },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun ColorsSection(viewModel: LottieGenState) {
    val cfg = viewModel.config
    // ═══ Colors ═══
    CollapsibleSection(Strings.sectionColors, initiallyExpanded = true) {
        // Two to a line: the panel has room, and six stacked fields push the themes out of sight.
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FieldRow {
                ColorPickerRow(
                    Strings.colorNameText,
                    cfg.nameColor,
                    cfg.nameColorAlpha,
                    { viewModel.updateConfig { c -> c.copy(nameColor = it) } },
                    { viewModel.updateConfig { c -> c.copy(nameColorAlpha = it) } },
                    modifier = Modifier.weight(1f),
                )
                ColorPickerRow(
                    Strings.colorInfoText,
                    cfg.infoColor,
                    cfg.infoColorAlpha,
                    { viewModel.updateConfig { c -> c.copy(infoColor = it) } },
                    { viewModel.updateConfig { c -> c.copy(infoColorAlpha = it) } },
                    modifier = Modifier.weight(1f),
                )
            }
            FieldRow {
                ColorPickerRow(
                    Strings.colorDetailText,
                    cfg.detailColor,
                    cfg.detailColorAlpha,
                    { viewModel.updateConfig { c -> c.copy(detailColor = it) } },
                    { viewModel.updateConfig { c -> c.copy(detailColorAlpha = it) } },
                    modifier = Modifier.weight(1f),
                )
                ColorPickerRow(
                    Strings.colorAccent,
                    cfg.accentColor,
                    cfg.accentColorAlpha,
                    { viewModel.updateConfig { c -> c.copy(accentColor = it) } },
                    { viewModel.updateConfig { c -> c.copy(accentColorAlpha = it) } },
                    modifier = Modifier.weight(1f),
                )
            }
            FieldRow {
                ColorPickerRow(
                    Strings.colorBackground,
                    cfg.bgColor,
                    cfg.bgColorAlpha,
                    { viewModel.updateConfig { c -> c.copy(bgColor = it) } },
                    { viewModel.updateConfig { c -> c.copy(bgColorAlpha = it) } },
                    modifier = Modifier.weight(1f),
                )
                ColorPickerRow(
                    Strings.colorBorder,
                    cfg.borderColor,
                    cfg.borderColorAlpha,
                    { viewModel.updateConfig { c -> c.copy(borderColor = it) } },
                    { viewModel.updateConfig { c -> c.copy(borderColorAlpha = it) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        StandardButton(
            Strings.saveColors,
            { viewModel.saveColorTheme() },
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )

        viewModel.colorThemes.forEachIndexed { i, theme ->
            Row(
                modifier = Modifier.fillMaxWidth().rowClick { viewModel.loadColorTheme(i) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    theme.name,
                    modifier = Modifier.weight(1f),
                    fontSize = AppTheme.typography.caption.fontSize,
                    color = Tokens.LabelText,
                    maxLines = 1,
                )
                IconButton(
                    icon = Icons.Default.Close,
                    contentDescription = Strings.editorDelete,
                    onClick = { viewModel.deleteColorTheme(i) },
                    size = IconButtonSize.Small,
                    intent = ButtonIntent.Critical,
                )
            }
        }
    }
}

/** How far an arrow moves a text size, in ems. */
private const val EM_STEP = 0.05
