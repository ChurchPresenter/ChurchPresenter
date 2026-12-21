package org.churchpresenter.lottiegen.ui
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.SegmentedButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.interaction.rowClick
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.SegmentedOption
import org.churchpresenter.hosanna.composables.selection.Checkbox
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.ControlTag
import org.churchpresenter.lottiegen.GuidedControl
import org.churchpresenter.lottiegen.LottieGenState
import org.churchpresenter.lottiegen.NoControlTag
import org.churchpresenter.lottiegen.editor.ui.OptionDropdown
import org.churchpresenter.lottiegen.model.CANVAS_PRESETS
import org.churchpresenter.lottiegen.model.StyleCatalog
import org.churchpresenter.lottiegen.model.TIMING_PRESETS
import org.churchpresenter.lottiegen.model.canvasPresetIndex
import org.churchpresenter.lottiegen.ui.components.CollapsibleSection
import org.churchpresenter.lottiegen.ui.components.LocalLottieGenPickers
import org.churchpresenter.lottiegen.ui.components.LottieFloatField
import org.churchpresenter.lottiegen.ui.components.LottieIntField
import org.churchpresenter.lottiegen.ui.components.SectionCard
import org.churchpresenter.lottiegen.ui.components.SliderWithLabel
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.DefaultAppShapes
import javax.swing.SwingUtilities

@Composable
internal fun CanvasSection(viewModel: LottieGenState) {
    val cfg = viewModel.config
    // ═══ Canvas ═══
    CollapsibleSection(Strings.sectionCanvas, hint = "${cfg.canvasW} × ${cfg.canvasH}") {
        val canvasIndex = canvasPresetIndex(cfg.canvasW, cfg.canvasH)
        SegmentedButton(
            options = CANVAS_PRESETS.map { SegmentedOption(it.label) },
            selectedIndex = canvasIndex,
            onSelectionChange = { i ->
                val p = CANVAS_PRESETS[i]
                viewModel.updateConfig { it.copy(canvasW = p.width, canvasH = p.height) }
            },
            fillWidth = true,
        )
        FieldRow {
            LottieIntField(
                label = Strings.width,
                value = cfg.canvasW,
                onCommit = { w -> viewModel.updateConfig { c -> c.copy(canvasW = w) } },
                range = MIN_CANVAS_PX..MAX_CANVAS_W_PX,
                modifier = Modifier.weight(1f),
            )
            LottieIntField(
                label = Strings.height,
                value = cfg.canvasH,
                onCommit = { h -> viewModel.updateConfig { c -> c.copy(canvasH = h) } },
                range = MIN_CANVAS_PX..MAX_CANVAS_H_PX,
                modifier = Modifier.weight(1f),
            )
        }
        SliderWithLabel(
            Strings.scale,
            cfg.scaleFactor,
            { viewModel.updateConfig { c -> c.copy(scaleFactor = it) } },
            0.5f..3f,
            unit = "×",
            format = { "%.2f".format(it) },
        )
    }
}

private val MENU_THUMB_WIDTH = 104.dp
private val MENU_THUMB_HEIGHT = 36.dp
private val FIELD_THUMB_WIDTH = 40.dp
private val FIELD_THUMB_HEIGHT = 16.dp
private val THUMB_SHAPE = DefaultAppShapes.xs
private const val LOGO_NONE_KEY = "none"
private const val LOGO_IMPORT_KEY = "import"
private const val LOGO_KEY_PREFIX = "logo:"
private val STYLE_MENU_WIDTH = 340.dp

/** On every drawn style thumbnail; a test waits for it. */
const val LOWER_THIRD_STYLE_THUMBNAIL_TAG = "lowerThirdStyleThumbnail"

/**
 * One style's picture in the Style menu, fitted inside a fixed box on the preview's checkerboard
 * colour so a white lower third still shows; an empty box until the picture has been drawn.
 */
@Composable
private fun StyleThumbnail(picture: ImageBitmap?, width: Dp, height: Dp) {
    Box(
        Modifier
            .size(width, height)
            .clip(THUMB_SHAPE)
            .background(Tokens.CanvasBg)
            .border(1.dp, Tokens.FieldBorder, THUMB_SHAPE),
        contentAlignment = Alignment.Center,
    ) {
        if (picture != null) {
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(spacing02).testTag(LOWER_THIRD_STYLE_THUMBNAIL_TAG),
            )
        }
    }
}

@Composable
internal fun StyleLayoutSection(viewModel: LottieGenState) {
    val cfg = viewModel.config
    // ═══ Style & Layout ═══
    SectionCard(Strings.sectionStyleLayout) {
        FieldRow {
            StyleDropdown(viewModel, Modifier.weight(1f))
            val alignmentLabels = mapOf(
                "left" to Strings.alignLeft,
                "center" to Strings.alignCenter,
                "right" to Strings.alignRight,
            )
            OptionDropdown(
                label = Strings.alignment,
                options = alignmentLabels.keys.toList(),
                selected = cfg.align,
                display = { alignmentLabels[it] ?: it },
                onSelect = { id -> viewModel.updateConfig { it.copy(align = id) } },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** The style, each with a thumbnail of what it looks like. */
@Composable
private fun StyleDropdown(viewModel: LottieGenState, modifier: Modifier) {
    val cfg = viewModel.config
    // Built as soon as the section shows rather than when the menu opens, so the pictures are there by
    // the time anyone looks; the key makes a repeat a no-op.
    LaunchedEffect(cfg) { viewModel.ensureStyleThumbnails() }
    val thumbnails = viewModel.styleThumbnails
    Dropdown(
        entries = StyleCatalog.entries.map { MenuEntry.Item(it.id, it.label) },
        selectedKey = cfg.style,
        onSelect = { id -> viewModel.updateConfig { it.copy(style = id) } },
        modifier = modifier,
        label = Strings.style,
        placeholder = StyleCatalog.labelFor(cfg.style),
        itemLeading = { id -> StyleThumbnail(thumbnails[id], MENU_THUMB_WIDTH, MENU_THUMB_HEIGHT) },
        // Wider than its field, which shares the row with Alignment: a thumbnail and the style's name
        // side by side do not fit in half the panel.
        menuWidth = STYLE_MENU_WIDTH,
        fieldLeading = { StyleThumbnail(thumbnails[cfg.style], FIELD_THUMB_WIDTH, FIELD_THUMB_HEIGHT) },
    )
}

@Composable
internal fun ShapeSection(viewModel: LottieGenState) {
    val cfg = viewModel.config
    // ═══ Shape ═══
    CollapsibleSection(Strings.sectionShape) {
        SliderWithLabel(
            Strings.corners,
            cfg.corners,
            { viewModel.updateConfig { c -> c.copy(corners = it) } },
            0f..2f,
            unit = "em",
            format = { "%.2f".format(it) },
        )
        SliderWithLabel(
            Strings.borderThickness,
            cfg.borderThickness,
            { viewModel.updateConfig { c -> c.copy(borderThickness = it) } },
            0f..5f,
            format = { "%.2f".format(it) },
        )
        Column(verticalArrangement = Arrangement.spacedBy(spacing08)) {
            FieldRow {
                Checkbox(
                    checked = cfg.bgEnabled,
                    onCheckedChange = { viewModel.updateConfig { c -> c.copy(bgEnabled = it) } },
                    label = Strings.showBackground,
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
                Checkbox(
                    checked = cfg.shadowEnabled,
                    onCheckedChange = { viewModel.updateConfig { c -> c.copy(shadowEnabled = it) } },
                    label = Strings.shadow,
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
            }
            FieldRow {
                Checkbox(
                    checked = cfg.hideName,
                    onCheckedChange = { viewModel.updateConfig { c -> c.copy(hideName = it) } },
                    label = Strings.hideName,
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
                Checkbox(
                    checked = cfg.hideInfo,
                    onCheckedChange = { viewModel.updateConfig { c -> c.copy(hideInfo = it) } },
                    label = Strings.hideInfo,
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
            }
            FieldRow {
                Checkbox(
                    checked = cfg.hideDetail,
                    onCheckedChange = { viewModel.updateConfig { c -> c.copy(hideDetail = it) } },
                    label = Strings.hideDetail,
                    modifier = Modifier.weight(1f),
                    compact = true,
                )
                Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun LogoSection(viewModel: LottieGenState) {
    val cfg = viewModel.config
    val pickers = LocalLottieGenPickers.current
    // ═══ Logo ═══
    CollapsibleSection(
        Strings.sectionLogo,
        hint = if (cfg.logoEnabled) cfg.logoSelect.ifEmpty { Strings.logoNone } else Strings.logoNone,
    ) {
        Checkbox(
            checked = cfg.logoEnabled,
            onCheckedChange = { viewModel.updateConfig { c -> c.copy(logoEnabled = it) } },
            label = Strings.showLogo,
            compact = true,
        )

        Dropdown(
            entries = listOf(MenuEntry.Item(LOGO_NONE_KEY, Strings.logoNone)) +
                viewModel.availableLogos.map { MenuEntry.Item(LOGO_KEY_PREFIX + it, it) } +
                MenuEntry.Item(LOGO_IMPORT_KEY, Strings.logoImport),
            selectedKey = if (cfg.logoSelect.isEmpty()) LOGO_NONE_KEY else LOGO_KEY_PREFIX + cfg.logoSelect,
            onSelect = { key ->
                when (key) {
                    LOGO_NONE_KEY -> viewModel.clearLogo()
                    LOGO_IMPORT_KEY -> SwingUtilities.invokeLater {
                        pickers.openFile("Images", "png", "jpg", "jpeg", "svg", "webp")
                            ?.let { viewModel.importAndLoadLogo(it) }
                    }
                    else -> viewModel.selectLogo(key.removePrefix(LOGO_KEY_PREFIX))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = Strings.logoLabel,
            placeholder = cfg.logoSelect.ifEmpty { Strings.logoNone },
        )

        SliderWithLabel(
            Strings.logoSize,
            cfg.logoSize,
            { viewModel.updateConfig { c -> c.copy(logoSize = it) } },
            2f..6f,
            unit = "em",
        )
    }
}

@Composable
internal fun TimingSection(viewModel: LottieGenState) {
    val cfg = viewModel.config
    // ═══ Timing ═══
    CollapsibleSection(
        Strings.sectionTiming,
        hint = "%.1fs".format(cfg.animDuration + cfg.holdDuration),
    ) {
        val timingIndex = TIMING_PRESETS.indexOfFirst {
            it.animDuration == cfg.animDuration && it.holdDuration == cfg.holdDuration
        }
        SegmentedButton(
            options = TIMING_PRESETS.map { SegmentedOption(it.label) },
            selectedIndex = timingIndex,
            onSelectionChange = { i ->
                val p = TIMING_PRESETS[i]
                viewModel.updateConfig { it.copy(animDuration = p.animDuration, holdDuration = p.holdDuration) }
            },
            fillWidth = true,
        )
        FieldRow {
            LottieFloatField(
                label = Strings.animDuration,
                value = cfg.animDuration,
                onCommit = { s -> viewModel.updateConfig { c -> c.copy(animDuration = s) } },
                range = MIN_ANIM_SECONDS..MAX_ANIM_SECONDS,
                step = SECONDS_STEP,
                decimals = 1,
                modifier = Modifier.weight(1f),
            )
            LottieFloatField(
                label = Strings.holdDuration,
                value = cfg.holdDuration,
                onCommit = { s -> viewModel.updateConfig { c -> c.copy(holdDuration = s) } },
                range = 0f..MAX_HOLD_SECONDS,
                step = SECONDS_STEP,
                decimals = 1,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun PositionSection(viewModel: LottieGenState) {
    val cfg = viewModel.config
    // ═══ Position ═══
    CollapsibleSection(Strings.sectionPosition) {
        SliderWithLabel(
            Strings.marginH,
            cfg.marginH,
            { viewModel.updateConfig { c -> c.copy(marginH = it) } },
            0f..10f,
            unit = "rem",
        )
        SliderWithLabel(
            Strings.marginV,
            cfg.marginV,
            { viewModel.updateConfig { c -> c.copy(marginV = it) } },
            0f..10f,
            unit = "rem",
        )
        SliderWithLabel(
            Strings.lineSpacing,
            cfg.lineSpacing,
            { viewModel.updateConfig { c -> c.copy(lineSpacing = it) } },
            MIN_NUDGE_EM..MAX_NUDGE_EM,
            unit = "em",
            format = { "%.2f".format(it) },
        )
    }
}

@Composable
internal fun ActionsSection(viewModel: LottieGenState, controlTag: ControlTag = NoControlTag) {
    val cfg = viewModel.config
    val pickers = LocalLottieGenPickers.current
    // ═══ Actions ═══
    Spacer(Modifier.height(5.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing08),
    ) {
        if (viewModel.hasOutputDir) {
            StandardButton(
                Strings.saveLowerThird,
                { viewModel.saveLowerThird() },
                Modifier.weight(1f).then(controlTag(GuidedControl.SAVE)),
            )
        } else {
            StandardButton(
                Strings.downloadJson,
                {
                    SwingUtilities.invokeLater { pickers.openDirectory()?.let { viewModel.downloadJson(it) } }
                },
                Modifier.weight(1f),
            )
            StandardButton(
                Strings.saveToLibrary,
                { viewModel.savePreset() },
                Modifier.weight(1f),
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
    }
}

@Composable
internal fun LibrarySection(viewModel: LottieGenState, onBatchImport: () -> Unit) {
    val cfg = viewModel.config
    val pickers = LocalLottieGenPickers.current
    // ═══ Library ═══
    SectionCard(
        Strings.sectionLibrary,
        modifier = Modifier.padding(top = spacing02),
        trailing = {
            // Borderless: a filled button would fill the header from edge to edge.
            StandardButton(
                Strings.batchImport,
                onBatchImport,
                hierarchy = ButtonHierarchy.Tertiary,
            )
        },
    ) {
        if (viewModel.presets.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing06)) {
                StandardButton(
                    Strings.applyStyleToAll,
                    { viewModel.applyStyleToAll() },
                    hierarchy = ButtonHierarchy.Secondary,
                    intent = ButtonIntent.Neutral,
                )
                if (viewModel.hasOutputDir) {
                    StandardButton(
                        Strings.saveAllLowerThirds,
                        { viewModel.batchDownloadAll(null) },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                    )
                } else {
                    StandardButton(
                        Strings.saveAllLowerThirds,
                        {
                            SwingUtilities.invokeLater {
                                pickers.openDirectory()?.let {
                                    viewModel.batchDownloadAll(
                                        it,
                                    )
                                }
                            }
                        },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                    )
                }
            }
        }

        if (viewModel.presets.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(vertical = spacing06), contentAlignment = Alignment.Center) {
                Text(Strings.noPresets, fontSize = AppTheme.typography.caption.fontSize, color = Tokens.UnitText)
            }
        } else {
            viewModel.presets.forEachIndexed { i, preset ->
                Row(
                    modifier = Modifier.fillMaxWidth().rowClick { viewModel.loadPreset(i) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing08),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            preset.name,
                            fontSize = AppTheme.typography.caption.fontSize,
                            color = Tokens.PrimaryText,
                            maxLines = 1,
                        )
                        Text(
                            "${preset.config.canvasW}×${preset.config.canvasH} · " +
                                StyleCatalog.labelFor(preset.config.style),
                            fontSize = AppTheme.typography.overline.fontSize,
                            color = Tokens.UnitText,
                            maxLines = 1,
                        )
                    }
                    IconButton(
                        icon = Icons.Default.Close,
                        contentDescription = Strings.editorDelete,
                        onClick = { viewModel.deletePreset(i) },
                        size = IconButtonSize.Small,
                        intent = ButtonIntent.Critical,
                    )
                }
            }
        }
    }
}

/** How far an arrow moves a duration, in seconds. */
private const val SECONDS_STEP = 0.5
