package org.churchpresenter.dialogs

import androidx.compose.material3.minimumInteractiveComponentSize
import org.churchpresenter.theme.components.toggleRow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.apply
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.customize_theme_accent
import org.churchpresenter.strings.generated.resources.customize_theme_auto
import org.churchpresenter.strings.generated.resources.profile_bg_row
import org.churchpresenter.strings.generated.resources.customize_theme_base
import org.churchpresenter.strings.generated.resources.setup_theme_section_dark
import org.churchpresenter.strings.generated.resources.setup_theme_section_light
import org.churchpresenter.strings.generated.resources.customize_theme_colors
import org.churchpresenter.strings.generated.resources.customize_theme_error
import org.churchpresenter.strings.generated.resources.profile_text_font
import org.churchpresenter.strings.generated.resources.customize_theme_font_default
import org.churchpresenter.strings.generated.resources.customize_theme_margin
import org.churchpresenter.strings.generated.resources.customize_theme_margin_normal
import org.churchpresenter.strings.generated.resources.customize_theme_margin_thin
import org.churchpresenter.strings.generated.resources.customize_theme_margin_thinner
import org.churchpresenter.strings.generated.resources.customize_theme_more_colors_hint
import org.churchpresenter.strings.generated.resources.customize_theme_reset
import org.churchpresenter.strings.generated.resources.customize_theme_reset_color
import org.churchpresenter.strings.generated.resources.customize_theme_secondary
import org.churchpresenter.strings.generated.resources.customize_theme_selection
import org.churchpresenter.strings.generated.resources.customize_theme_success
import org.churchpresenter.strings.generated.resources.profile_group_text
import org.churchpresenter.strings.generated.resources.profile_box_size
import org.churchpresenter.strings.generated.resources.profile_default_value
import org.churchpresenter.strings.generated.resources.customize_theme_text_size_extra_large
import org.churchpresenter.strings.generated.resources.customize_theme_text_size_hint
import org.churchpresenter.strings.generated.resources.schedule_icon_size_large
import org.churchpresenter.strings.generated.resources.schedule_icon_size_small
import org.churchpresenter.strings.generated.resources.customize_theme_title
import org.churchpresenter.strings.generated.resources.customize_theme_use_custom_colors
import org.churchpresenter.strings.generated.resources.customize_theme_use_custom_colors_hint
import org.churchpresenter.strings.generated.resources.customize_theme_use_default_font
import org.churchpresenter.strings.generated.resources.customize_theme_warning
import org.churchpresenter.strings.generated.resources.ok
import org.churchpresenter.strings.generated.resources.preview
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.composables.ColorPickerField
import org.churchpresenter.sharedui.composables.FontSettingsDropdown
import org.churchpresenter.sharedui.composables.SettingsSection
import org.churchpresenter.sharedui.composables.cpColorToHex
import org.churchpresenter.sharedui.utils.rememberSystemFonts
import org.churchpresenter.settings.CustomThemeColors
import org.churchpresenter.settings.ListRowSpacing
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.LocalThemeCustomization
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.theme.UI_FONT_SCALES
import org.churchpresenter.strings.generated.resources.customize_theme_interface_size
import kotlin.math.roundToInt
import kotlin.math.abs
import org.churchpresenter.theme.uiScaleSteps
import org.churchpresenter.theme.UI_SCALES
import org.churchpresenter.theme.components.RaisedSwitch
import org.churchpresenter.theme.components.SegmentTrack
import org.churchpresenter.theme.components.SegmentTrackItem
import org.churchpresenter.theme.customColorScheme
import org.churchpresenter.theme.customSemanticColorsFor
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent

private val PREVIEW_COLUMN_WIDTH = 320.dp
private val SECTION_GAP = 8.dp
private val SECTION_PADDING = 10.dp
private val ROW_GAP = 6.dp
private val SEGMENT_TRACK_HEIGHT = 36.dp
private val BASE_TRACK_WIDTH = 150.dp
private const val COLOR_GRID_COLUMNS = 4
private const val DISABLED_ALPHA = 0.45f

/** The labels of [UI_FONT_SCALES], in the same order. */
private val FONT_SCALE_LABELS: List<StringResource> = listOf(
    Res.string.schedule_icon_size_small,
    Res.string.profile_default_value,
    Res.string.schedule_icon_size_large,
    Res.string.customize_theme_text_size_extra_large,
)

/** The labels of the Margin choices. */
private val ROW_SPACING_LABELS: Map<ListRowSpacing, StringResource> = mapOf(
    ListRowSpacing.NORMAL to Res.string.customize_theme_margin_normal,
    ListRowSpacing.THIN to Res.string.customize_theme_margin_thin,
    ListRowSpacing.THINNER to Res.string.customize_theme_margin_thinner,
)

/**
 * The Customize Theme window, opened from View → Customize Theme… in the native menu bar.
 *
 * Deliberately not a Settings tab: a theme is chosen once, not every time Settings is opened. Nothing
 * changes until Apply or OK — the preview is drawn from the draft, while the window around it keeps
 * the theme that is actually in effect.
 */
@Composable
fun CustomizeThemeDialog(
    isVisible: Boolean,
    currentTheme: ThemeMode,
    initial: ThemeCustomizationChoice,
    onApply: (ThemeCustomizationChoice) -> Unit,
    onDismiss: () -> Unit,
    /** The window it opens in -- see [DialogFrame]. */
    frame: DialogFrame = appDialogFrame,
    /** The largest interface size the main window's screen can take; larger steps are not offered. */
    maxUiScale: Float = UI_SCALES.last(),
) {
    if (!isVisible) return

    val mainWindowState = LocalMainWindowState.current
    val dialogState = rememberCenteredDialogState(
        mainWindowState,
        CUSTOMIZE_THEME_DIALOG_WIDTH,
        CUSTOMIZE_THEME_DIALOG_HEIGHT,
    )

    frame(
        DialogFrameSpec(
            onClose = onDismiss,
            state = dialogState,
            title = stringResource(Res.string.customize_theme_title),
        ),
    ) {
        // A DialogWindow starts from the display's own density, so the applied text size is put back
        // here for the window's chrome; the raw density is kept for the preview, which scales itself.
        val windowDensity = LocalDensity.current
        ChurchPresenterTheme(themeMode = currentTheme) {
            CustomizeThemeContent(
                currentTheme = currentTheme,
                initial = initial,
                previewDensity = windowDensity,
                maxUiScale = maxUiScale,
                onApply = onApply,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
internal fun CustomizeThemeContent(
    currentTheme: ThemeMode,
    initial: ThemeCustomizationChoice,
    previewDensity: Density,
    onApply: (ThemeCustomizationChoice) -> Unit,
    onDismiss: () -> Unit,
    maxUiScale: Float = UI_SCALES.last(),
) {
    var draft by remember { mutableStateOf(initial) }
    val defaultFontLabel = stringResource(Res.string.customize_theme_font_default)

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Scrolls only as a fallback — at the larger text sizes on a short screen.
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(SECTION_GAP),
                ) {
                    ColorsSection(draft = draft, onChange = { draft = it })
                    TextSection(
                        sizes = UiSizes(
                            fontScale = draft.fontScale,
                            uiScale = draft.uiScale,
                            uiScales = uiScaleSteps(maxUiScale),
                        ),
                        fontFamily = draft.fontFamily,
                        defaultLabel = defaultFontLabel,
                        onFontChange = { draft = draft.copy(fontFamily = if (it == defaultFontLabel) "" else it) },
                        onScaleChange = { draft = draft.copy(fontScale = it) },
                        onUiScaleChange = { draft = draft.copy(uiScale = it) },
                        rowSpacing = draft.rowSpacing,
                        onRowSpacingChange = { draft = draft.copy(rowSpacing = it) },
                    )
                }
                SettingsSection(
                    title = stringResource(Res.string.preview),
                    modifier = Modifier.width(PREVIEW_COLUMN_WIDTH).fillMaxHeight(),
                ) {
                    // The draft is provided, not only passed: the preview's rows read the Margin from it.
                    val draftCustomization = draft.toCustomization()
                    CompositionLocalProvider(
                        LocalDensity provides previewDensity,
                        LocalThemeCustomization provides draftCustomization,
                    ) {
                        ChurchPresenterTheme(
                            themeMode = if (draft.useCustomColors) ThemeMode.CUSTOM else currentTheme,
                            customization = draftCustomization,
                        ) {
                            ThemePreviewCard()
                        }
                    }
                }
            }
            HorizontalDivider()
            DialogButtons(
                onReset = { draft = defaultChoice(draft.useCustomColors) },
                onCancel = onDismiss,
                onApply = { onApply(draft) },
                onOk = {
                    onApply(draft)
                    onDismiss()
                },
            )
        }
    }
}

@Composable
private fun DialogButtons(onReset: () -> Unit, onCancel: () -> Unit, onApply: () -> Unit, onOk: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StandardButton(
            text = stringResource(Res.string.customize_theme_reset),
            onClick = onReset,
            hierarchy = ButtonHierarchy.Tertiary,
        )
        Spacer(Modifier.weight(1f))
        // Apply keeps the window open to try another look; OK applies and closes.
        StandardButton(
            text = stringResource(Res.string.cancel),
            onClick = onCancel,
            hierarchy = ButtonHierarchy.Tertiary,
        )
        Spacer(Modifier.size(8.dp))
        StandardButton(
            text = stringResource(Res.string.apply),
            onClick = onApply,
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
        Spacer(Modifier.size(8.dp))
        StandardButton(text = stringResource(Res.string.ok), onClick = onOk)
    }
}

@Composable
private fun ColorsSection(draft: ThemeCustomizationChoice, onChange: (ThemeCustomizationChoice) -> Unit) {
    val enabled = draft.useCustomColors
    SettingsSection(title = stringResource(Res.string.customize_theme_colors)) {
        Column(modifier = Modifier.padding(SECTION_PADDING), verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
            val setUseCustomColors: (Boolean) -> Unit = { onChange(draft.copy(useCustomColors = it)) }
            val interaction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier.toggleRow(enabled, setUseCustomColors, interaction),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(Res.string.customize_theme_use_custom_colors),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        stringResource(Res.string.customize_theme_use_custom_colors_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RaisedSwitch(
                    checked = enabled,
                    onCheckedChange = null,
                    interactionSource = interaction,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                )
            }
            Column(
                modifier = if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA),
                verticalArrangement = Arrangement.spacedBy(ROW_GAP),
            ) {
                AccentAndBaseRow(draft = draft, enabled = enabled, onChange = onChange)
                MoreColorsGrid(draft = draft, enabled = enabled, onChange = onChange)
            }
        }
    }
}

@Composable
private fun AccentAndBaseRow(
    draft: ThemeCustomizationChoice,
    enabled: Boolean,
    onChange: (ThemeCustomizationChoice) -> Unit,
) {
    // Accent and base on one line: they are the two halves of one choice.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(stringResource(Res.string.customize_theme_accent))
        ColorPickerField(
            color = draft.accentHex,
            onColorChange = { if (enabled) onChange(draft.copy(accentHex = it)) },
        )
        Spacer(Modifier.weight(1f))
        FieldLabel(stringResource(Res.string.customize_theme_base))
        val options = listOf(
            false to Res.string.setup_theme_section_light,
            true to Res.string.setup_theme_section_dark,
        )
        SegmentTrack(modifier = Modifier.width(BASE_TRACK_WIDTH).height(SEGMENT_TRACK_HEIGHT)) {
            options.forEach { (dark, label) ->
                SegmentTrackItem(
                    selected = draft.dark == dark,
                    // The track has no disabled state of its own; the row around it is dimmed instead.
                    onClick = { if (enabled) onChange(draft.copy(dark = dark)) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) { Text(stringResource(label), color = LocalContentColor.current, maxLines = 1) }
            }
        }
    }
}

/** One optional colour: its label, the stored hex (blank for automatic), and how to change it. */
private class OptionalColor(
    val label: StringResource,
    val hex: String,
    val automatic: Color,
    val set: (CustomThemeColors, String) -> CustomThemeColors,
)

/**
 * The six optional colours, four to a row. Each shows the colour it will actually paint with — the
 * derived one while it is on Auto — so the grid reads as the palette, not as a form of blanks.
 */
@Composable
private fun MoreColorsGrid(
    draft: ThemeCustomizationChoice,
    enabled: Boolean,
    onChange: (ThemeCustomizationChoice) -> Unit,
) {
    val colors = draft.colors
    val derived = remember(draft) { draft.copy(colors = CustomThemeColors()).toCustomization() }
    val scheme = remember(derived) { customColorScheme(derived) }
    val status = remember(derived) { customSemanticColorsFor(derived) }
    val entries = listOf(
        OptionalColor(Res.string.profile_bg_row, colors.background, scheme.background) { c, v ->
            c.copy(background = v)
        },
        OptionalColor(Res.string.profile_group_text, colors.text, scheme.onSurface) { c, v -> c.copy(text = v) },
        OptionalColor(Res.string.customize_theme_secondary, colors.secondary, scheme.secondary) { c, v ->
            c.copy(secondary = v)
        },
        OptionalColor(Res.string.customize_theme_selection, colors.selection, scheme.primaryContainer) { c, v ->
            c.copy(selection = v)
        },
        OptionalColor(Res.string.customize_theme_success, colors.success, status.success) { c, v ->
            c.copy(success = v)
        },
        OptionalColor(Res.string.customize_theme_warning, colors.warning, status.warning) { c, v ->
            c.copy(warning = v)
        },
        OptionalColor(Res.string.customize_theme_error, colors.error, scheme.error) { c, v -> c.copy(error = v) },
    )
    Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
        entries.chunked(COLOR_GRID_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { entry ->
                    OptionalColorCell(
                        entry = entry,
                        modifier = Modifier.weight(1f),
                        onChange = { hex -> if (enabled) onChange(draft.copy(colors = entry.set(colors, hex))) },
                    )
                }
                repeat(COLOR_GRID_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text(
            stringResource(Res.string.customize_theme_more_colors_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun OptionalColorCell(entry: OptionalColor, modifier: Modifier, onChange: (String) -> Unit) {
    val isAuto = entry.hex.isBlank()
    Column(modifier = modifier) {
        ColorPickerField(
            color = entry.hex.ifBlank { cpColorToHex(entry.automatic) },
            onColorChange = onChange,
            label = stringResource(entry.label),
            modifier = Modifier.fillMaxWidth(),
        )
        // Always one line tall, so a row of cells stays aligned whichever of them are set.
        Text(
            text = stringResource(
                if (isAuto) Res.string.customize_theme_auto else Res.string.customize_theme_reset_color,
            ),
            style = MaterialTheme.typography.labelSmall,
            color = if (isAuto) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            maxLines = 1,
            modifier = Modifier
                .padding(start = 4.dp, top = 2.dp)
                .then(if (isAuto) Modifier else Modifier.clickable { onChange("") }),
        )
    }
}

/** The two sizes the Text section sets, and the interface sizes the screen allows. */
private class UiSizes(val fontScale: Float, val uiScale: Float, val uiScales: List<Float>)

private const val PERCENT = 100
private const val SCALE_MATCH = 0.001f

@Composable
private fun TextSection(
    sizes: UiSizes,
    fontFamily: String,
    defaultLabel: String,
    onFontChange: (String) -> Unit,
    onScaleChange: (Float) -> Unit,
    onUiScaleChange: (Float) -> Unit,
    rowSpacing: ListRowSpacing,
    onRowSpacingChange: (ListRowSpacing) -> Unit,
) {
    val fonts = rememberSystemFonts()
    SettingsSection(title = stringResource(Res.string.profile_text_font)) {
        Column(modifier = Modifier.padding(SECTION_PADDING), verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FontSettingsDropdown(
                    modifier = Modifier.weight(1f),
                    value = fontFamily.ifBlank { defaultLabel },
                    fonts = fonts,
                    fillWidth = true,
                    onValueChange = onFontChange,
                )
                StandardButton(
                    text = stringResource(Res.string.customize_theme_use_default_font),
                    onClick = { onFontChange(defaultLabel) },
                    enabled = fontFamily.isNotBlank(),
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldLabel(stringResource(Res.string.profile_box_size))
                SegmentTrack(modifier = Modifier.weight(1f).height(SEGMENT_TRACK_HEIGHT)) {
                    UI_FONT_SCALES.forEachIndexed { index, scale ->
                        SegmentTrackItem(
                            selected = sizes.fontScale == scale,
                            onClick = { onScaleChange(scale) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) {
                            Text(
                                stringResource(FONT_SCALE_LABELS[index]),
                                color = LocalContentColor.current,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldLabel(stringResource(Res.string.customize_theme_interface_size))
                SegmentTrack(modifier = Modifier.weight(1f).height(SEGMENT_TRACK_HEIGHT)) {
                    sizes.uiScales.forEach { scale ->
                        SegmentTrackItem(
                            selected = abs(sizes.uiScale - scale) < SCALE_MATCH,
                            onClick = { onUiScaleChange(scale) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) {
                            Text("${(scale * PERCENT).roundToInt()}%", color = LocalContentColor.current, maxLines = 1)
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldLabel(stringResource(Res.string.customize_theme_margin))
                SegmentTrack(modifier = Modifier.weight(1f).height(SEGMENT_TRACK_HEIGHT)) {
                    ListRowSpacing.entries.forEach { spacing ->
                        SegmentTrackItem(
                            selected = rowSpacing == spacing,
                            onClick = { onRowSpacingChange(spacing) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) {
                            Text(
                                stringResource(ROW_SPACING_LABELS.getValue(spacing)),
                                color = LocalContentColor.current,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Text(
                stringResource(Res.string.customize_theme_text_size_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FieldLabel(label: String) {
    Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
}
