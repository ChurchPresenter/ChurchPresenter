/*
 * The Background tab's editor column: what the selected surface is, and how it looks.
 *
 * One column for all six surfaces — the tab maps the two Defaults onto a [BackgroundConfig] just
 * like the four content surfaces already are, so the type, the picture, the color and the three
 * look sliders are written once instead of six times.
 */
package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.core.models.songs.SONG_BACKGROUND_MAX_BLUR
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.selection.Slider
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.media.composables.isVlcAvailable
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.operatorBibleSettings
import org.churchpresenter.settings.operatorSongSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.HexColorField
import org.churchpresenter.sharedui.composables.HintTooltip
import org.churchpresenter.sharedui.composables.RecentColors
import org.churchpresenter.sharedui.composables.SettingsScrollbar
import org.churchpresenter.sharedui.composables.SettingsScrollbarGutter
import org.churchpresenter.sharedui.utils.Utils.parseHexColor
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.background_camera_required
import org.churchpresenter.strings.generated.resources.background_color_caption
import org.churchpresenter.strings.generated.resources.background_image_file
import org.churchpresenter.strings.generated.resources.background_video_file
import org.churchpresenter.strings.generated.resources.bottom
import org.churchpresenter.strings.generated.resources.customize_background_opacity
import org.churchpresenter.strings.generated.resources.customize_background_type
import org.churchpresenter.strings.generated.resources.gradient_position
import org.churchpresenter.strings.generated.resources.media_vlc_required
import org.churchpresenter.strings.generated.resources.song_background_blur
import org.churchpresenter.strings.generated.resources.song_background_dim
import org.churchpresenter.strings.generated.resources.song_background_look
import org.churchpresenter.strings.generated.resources.top
import org.churchpresenter.strings.generated.resources.unit_px
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.theme.sunken
import org.jetbrains.compose.resources.stringResource
import java.io.File
import kotlin.math.roundToInt

/** The one editor, for whichever surface the rail has open. */
@Composable
internal fun BackgroundControlsColumn(
    scope: BackgroundScope,
    settings: AppSettings,
    onConfigChange: (BackgroundConfig) -> Unit,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    bibleLowerThirdsDir: File? = null,
    modifier: Modifier = Modifier,
) {
    val config = settings.backgroundSettings.configFor(scope)
    val scrollState = rememberScrollState()
    Box(modifier = modifier.background(AppTheme.colors.surfaceContainer)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(start = 13.dp, top = 12.dp, bottom = 14.dp)
                .padding(end = SettingsScrollbarGutter),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BackgroundTypeSegments(scope = scope, config = config, onConfigChange = onConfigChange)
            BackgroundSourceSection(
                scope = scope,
                settings = settings,
                config = config,
                onConfigChange = onConfigChange,
                onSettingsChange = onSettingsChange,
                bibleLowerThirdsDir = bibleLowerThirdsDir,
            )
            if (config.backgroundType in ADJUSTABLE_TYPES) {
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
                BackgroundLookSliders(config = config, onConfigChange = onConfigChange)
            }
            // Every lower-third surface, whatever its band is set to. The wash falls through on
            // its own field rather than on the band's type, so a surface drawing a picture of its
            // own still has a say in what sits above it.
            if (scope.lowerThird) {
                HorizontalDivider(color = AppTheme.colors.outlineVariant)
                AboveBandSection(
                    scope = scope,
                    settings = settings,
                    config = config,
                    onConfigChange = onConfigChange,
                    onSettingsChange = onSettingsChange,
                )
            }
        }
        SettingsScrollbar(scrollState)
    }
}

/** What kind of background this surface is — the one control that is never dimmed or hidden. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackgroundTypeSegments(
    scope: BackgroundScope,
    config: BackgroundConfig,
    onConfigChange: (BackgroundConfig) -> Unit,
    vlcAvailable: () -> Boolean = { isVlcAvailable },
    probeCapture: () -> Boolean = ::canCaptureCamera,
) {
    val vlcMissingHint = stringResource(Res.string.media_vlc_required)
    val cameraMissingHint = stringResource(Res.string.background_camera_required)
    // Probed once, off the composition thread: isFfmpegAvailable() runs `ffmpeg -version` with a
    // five-second timeout the first time it is asked. Null until it answers, and a null enables the
    // segment — a type that is briefly clickable beats one that is briefly dead for no reason.
    var captureAvailable by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        captureAvailable = withContext(Dispatchers.IO) { probeCapture() }
    }
    BackgroundTypeRow(
        caption = stringResource(Res.string.customize_background_type),
        options = scope.typeOptions(),
        selected = config.backgroundType,
        onSelect = { type ->
            onConfigChange(
                config.copy(
                    backgroundType = type,
                    gradientEnabled = type == Constants.BACKGROUND_GRADIENT,
                ),
            )
        },
        segmentFor = { type, draw ->
            val videoWithoutVlc = type == Constants.BACKGROUND_VIDEO && !vlcAvailable()
            // Camera does not go through VLC — it wants ffmpeg or a DeckLink card.
            val cameraWithoutCapture =
                type == Constants.BACKGROUND_CAMERA && captureAvailable == false
            val disabledHint = when {
                videoWithoutVlc -> vlcMissingHint
                cameraWithoutCapture -> cameraMissingHint
                else -> null
            }
            // A machine without VLC still shows the Video segment, and one with no capture
            // device still shows Camera; hovering says why it is dead, which "it does nothing
            // when clicked" does not.
            val segment = @Composable { draw(disabledHint == null) }
            if (disabledHint != null) HintTooltip(disabledHint, segment) else segment()
        },
    )
}

/**
 * A captioned row of type segments — the band's, and the wash's above it.
 *
 * [segmentFor] wraps one segment before it is drawn, which is how the band hangs a "needs VLC"
 * tooltip on a dead one; it is handed the segment as a function of `enabled` so the wrapper decides
 * both. The wash passes nothing: a color and a transparency are available on every machine.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackgroundTypeRow(
    caption: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    segmentFor: @Composable (type: String, draw: @Composable (enabled: Boolean) -> Unit) -> Unit =
        { _, draw -> draw(true) },
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        PanelCaption(caption)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .sunken(AppTheme.shapes.control, elevationPalette())
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            options.forEach { type ->
                segmentFor(type) { enabled ->
                    Segment(
                        label = stringResource(backgroundTypeLabel(type)),
                        selected = selected == type,
                        enabled = enabled,
                        onClick = { onSelect(type) },
                    )
                }
            }
        }
    }
}

/** Whatever the chosen type needs said about it: a color, a file, or a gradient's two ends. */
@Composable
private fun BackgroundSourceSection(
    scope: BackgroundScope,
    settings: AppSettings,
    config: BackgroundConfig,
    onConfigChange: (BackgroundConfig) -> Unit,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    bibleLowerThirdsDir: File?,
) {
    val onPexelsKey: (String) -> Unit = { key ->
        onSettingsChange { s -> s.copy(stockPhotoSettings = s.stockPhotoSettings.copy(pexelsApiKey = key)) }
    }
    val onPixabayKey: (String) -> Unit = { key ->
        onSettingsChange { s -> s.copy(stockPhotoSettings = s.stockPhotoSettings.copy(pixabayApiKey = key)) }
    }
    when (config.backgroundType) {
        Constants.BACKGROUND_COLOR -> BackgroundColorSection(config, onConfigChange)
        Constants.BACKGROUND_IMAGE -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PanelCaption(stringResource(Res.string.background_image_file))
            ImagePickerRow(
                imagePath = config.backgroundImage,
                onImagePathChange = { onConfigChange(config.copy(backgroundImage = it)) },
                pexelsApiKey = settings.stockPhotoSettings.pexelsApiKey,
                onPexelsApiKeyChange = onPexelsKey,
                pixabayApiKey = settings.stockPhotoSettings.pixabayApiKey,
                onPixabayApiKeyChange = onPixabayKey,
                atemSettings = settings.atemSettings,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Constants.BACKGROUND_VIDEO -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PanelCaption(stringResource(Res.string.background_video_file))
            VideoPickerRow(
                videoPath = config.backgroundVideo,
                onVideoPathChange = { onConfigChange(config.copy(backgroundVideo = it)) },
                pexelsApiKey = settings.stockPhotoSettings.pexelsApiKey,
                onPexelsApiKeyChange = onPexelsKey,
                pixabayApiKey = settings.stockPhotoSettings.pixabayApiKey,
                onPixabayApiKeyChange = onPixabayKey,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Constants.BACKGROUND_CAMERA -> CameraPickerRow(config, onConfigChange = onConfigChange)
        Constants.BACKGROUND_GRADIENT -> BackgroundGradientSection(config, onConfigChange)
        Constants.BACKGROUND_LOTTIE -> {
            // The band generator seeds its sample from the Song/Bible look, which the document no
            // longer keeps: take the one the main window follows.
            val seedSettings = remember(settings) {
                settings.copy(
                    songSettings = settings.operatorSongSettings(),
                    bibleSettings = settings.operatorBibleSettings(),
                )
            }
            LottieBandSourceSection(scope, seedSettings, config, onConfigChange, bibleLowerThirdsDir)
        }
        else -> Unit
    }
}

/** The color itself, and the six one-click solids under it the song panel offers too. */
@Composable
private fun BackgroundColorSection(config: BackgroundConfig, onConfigChange: (BackgroundConfig) -> Unit) {
    BackgroundColorPicker(
        caption = stringResource(Res.string.background_color_caption),
        color = config.backgroundColor,
        onColorChange = { onConfigChange(config.copy(backgroundColor = it)) },
    )
}

/** A captioned color field over the six one-click solids — the band's, and the wash's above it. */
@Composable
internal fun BackgroundColorPicker(
    caption: String,
    color: String,
    onColorChange: (String) -> Unit,
    opacity: Float? = null,
    onColorAndOpacityChange: (String, Float) -> Unit = { hex, _ -> onColorChange(hex) },
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PanelCaption(caption)
        if (opacity == null) {
            HexColorField(
                label = "",
                color = color,
                onColorChange = onColorChange,
                modifier = Modifier.width(COLOR_FIELD_WIDTH),
            )
        } else {
            OpacityColorField(
                label = "",
                color = color,
                opacity = opacity,
                onChange = onColorAndOpacityChange,
                modifier = Modifier.width(COLOR_FIELD_WIDTH),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            backgroundSwatches(RecentColors.colors).forEach { hex ->
                val selected = color.equals(hex, ignoreCase = true)
                Box(
                    Modifier
                        .weight(1f)
                        .height(SWATCH_HEIGHT)
                        .clip(AppTheme.shapes.chip)
                        .background(parseHexColor(hex))
                        .border(
                            2.dp,
                            if (selected) {
                                AppTheme.colors.primary
                            } else {
                                AppTheme.colors.outlineVariant
                            },
                            AppTheme.shapes.chip,
                        )
                        .clickable(role = Role.RadioButton) { onColorChange(hex) }
                        .semantics {
                            contentDescription = hex
                            this.selected = selected
                        },
                )
            }
        }
    }
}

/** A lower third's fade: two colors, their two opacities, and where the transition sits. */
@Composable
private fun BackgroundGradientSection(config: BackgroundConfig, onConfigChange: (BackgroundConfig) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OpacityColorField(
                label = stringResource(Res.string.top),
                color = config.gradientTopColor,
                opacity = config.gradientTopOpacity,
                onChange = { hex, alpha ->
                    onConfigChange(config.copy(gradientTopColor = hex, gradientTopOpacity = alpha))
                },
                modifier = Modifier.weight(1f),
            )
            OpacityColorField(
                label = stringResource(Res.string.bottom),
                color = config.gradientBottomColor,
                opacity = config.gradientBottomOpacity,
                onChange = { hex, alpha ->
                    onConfigChange(config.copy(gradientBottomColor = hex, gradientBottomOpacity = alpha))
                },
                modifier = Modifier.weight(1f),
            )
        }
        CaptionedSlider(
            caption = stringResource(Res.string.gradient_position),
            readout = percentReadout(config.gradientPosition),
            value = config.gradientPosition,
            onValueChange = { onConfigChange(config.copy(gradientPosition = it)) },
        )
    }
}

/**
 * Opacity, dim and blur — the three every background in the app now carries, so one configured
 * here and one a song brings with it can be made to look alike.
 *
 * The four Look presets are the same four the per-song background panel offers, off the same
 * list: a dim and a blur that read well together, so the usual case is one click rather than two
 * sliders. They stay in step with the sliders below because they *are* the sliders' two values.
 */
@Composable
private fun BackgroundLookSliders(config: BackgroundConfig, onConfigChange: (BackgroundConfig) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            PanelCaption(stringResource(Res.string.song_background_look))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                SONG_BACKGROUND_LOOKS.forEach { preset ->
                    PresetButton(
                        label = stringResource(preset.label),
                        selected = config.dim == preset.dim && config.blur == preset.blur,
                        modifier = Modifier.weight(1f),
                    ) { onConfigChange(config.copy(dim = preset.dim, blur = preset.blur)) }
                }
            }
        }
        CaptionedSlider(
            caption = stringResource(Res.string.customize_background_opacity),
            readout = percentReadout(config.backgroundOpacity),
            value = config.backgroundOpacity,
            onValueChange = { onConfigChange(config.copy(backgroundOpacity = it)) },
        )
        CaptionedSlider(
            caption = stringResource(Res.string.song_background_dim),
            readout = "${config.dim}%",
            value = config.dim.toFloat(),
            valueRange = 0f..BACKGROUND_DIM_MAX.toFloat(),
            onValueChange = { onConfigChange(config.copy(dim = it.roundToInt())) },
        )
        CaptionedSlider(
            caption = stringResource(Res.string.song_background_blur),
            readout = "${config.blur}${stringResource(Res.string.unit_px)}",
            value = config.blur.toFloat(),
            valueRange = 0f..SONG_BACKGROUND_MAX_BLUR.toFloat(),
            onValueChange = { onConfigChange(config.copy(blur = it.roundToInt())) },
        )
    }
}

/** A caption over a kit slider that shows its readout at the end — the shape every slider here takes. */
@Composable
internal fun CaptionedSlider(
    caption: String,
    readout: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
) {
    val start = valueRange.start.toDouble()
    val end = valueRange.endInclusive.toDouble()
    val step = if (end - start <= 1.0) FRACTION_STEP else 1.0
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        PanelCaption(caption)
        Slider(
            value = value.toDouble(),
            onValueChange = { onValueChange(it.toFloat()) },
            contentDescription = caption,
            modifier = Modifier.fillMaxWidth(),
            range = NumberRange(start, end, step, decimals = if (step < 1.0) 2 else 0),
            valueText = readout,
        )
    }
}

internal fun percentReadout(fraction: Float): String = "${(fraction * PERCENT).toInt()}%"

/** The types that have something to fade, dim or blur. */
private val ADJUSTABLE_TYPES = setOf(
    Constants.BACKGROUND_COLOR,
    Constants.BACKGROUND_IMAGE,
    Constants.BACKGROUND_VIDEO,
    Constants.BACKGROUND_CAMERA,
)

/** Dim is a percentage, like every other percentage in this tab. */
private const val BACKGROUND_DIM_MAX = 100
private const val PERCENT = 100f
private const val FRACTION_STEP = 0.01
private val COLOR_FIELD_WIDTH = 160.dp
private val SWATCH_HEIGHT = 22.dp
