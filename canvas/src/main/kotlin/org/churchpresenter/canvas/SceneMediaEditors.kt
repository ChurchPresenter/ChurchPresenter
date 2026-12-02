package org.churchpresenter.canvas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import org.churchpresenter.theme.AppShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.theme.ProvideUiScale
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.canvas_bg_color
import org.churchpresenter.strings.generated.resources.canvas_color_1
import org.churchpresenter.strings.generated.resources.canvas_color_2
import org.churchpresenter.strings.generated.resources.canvas_font_color
import org.churchpresenter.strings.generated.resources.canvas_gradient
import org.churchpresenter.strings.generated.resources.canvas_angle
import org.churchpresenter.strings.generated.resources.canvas_source_browser
import org.churchpresenter.strings.generated.resources.canvas_clock_font_size
import org.churchpresenter.strings.generated.resources.position
import org.churchpresenter.strings.generated.resources.canvas_file_path
import org.churchpresenter.strings.generated.resources.vlc_browse
import org.churchpresenter.strings.generated.resources.canvas_scale
import org.churchpresenter.strings.generated.resources.canvas_scale_fit
import org.churchpresenter.strings.generated.resources.canvas_scale_fill
import org.churchpresenter.strings.generated.resources.canvas_scale_stretch
import org.churchpresenter.strings.generated.resources.canvas_scale_none
import org.churchpresenter.strings.generated.resources.canvas_expand_text_field
import org.churchpresenter.strings.generated.resources.canvas_text_content
import org.churchpresenter.strings.generated.resources.close
import org.churchpresenter.strings.generated.resources.canvas_letter_spacing
import org.churchpresenter.strings.generated.resources.canvas_text_curve
import org.churchpresenter.strings.generated.resources.canvas_font
import org.churchpresenter.strings.generated.resources.canvas_align_horizontal
import org.churchpresenter.strings.generated.resources.canvas_align_vertical
import org.churchpresenter.strings.generated.resources.canvas_render_width
import org.churchpresenter.strings.generated.resources.canvas_render_height
import org.churchpresenter.strings.generated.resources.canvas_fps
import org.churchpresenter.strings.generated.resources.canvas_custom_css
import org.churchpresenter.strings.generated.resources.website_url_label
import org.churchpresenter.strings.generated.resources.canvas_select_image_title
import org.churchpresenter.strings.generated.resources.canvas_select_video_title
import org.churchpresenter.strings.generated.resources.canvas_image_files
import org.churchpresenter.strings.generated.resources.canvas_video_files
import org.churchpresenter.strings.generated.resources.canvas_source_color
import org.churchpresenter.strings.generated.resources.canvas_source_image
import org.churchpresenter.strings.generated.resources.canvas_source_text
import org.churchpresenter.strings.generated.resources.canvas_source_video
import org.churchpresenter.strings.generated.resources.canvas_video_loop
import org.churchpresenter.strings.generated.resources.canvas_video_volume
import org.churchpresenter.strings.generated.resources.canvas_transparent_bg
import org.churchpresenter.icons.generated.resources.ic_folder
import kotlinx.coroutines.launch
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.core.models.scene.SceneSource
import org.churchpresenter.sharedui.utils.rememberSystemFonts
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import org.jetbrains.compose.resources.painterResource
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString
import org.churchpresenter.theme.components.DropdownSelector
import org.churchpresenter.theme.components.RaisedButton
import org.churchpresenter.sharedui.composables.ColorPickerField
import org.churchpresenter.sharedui.composables.FontSettingsDropdown
import org.churchpresenter.sharedui.composables.HorizontalAlignmentButtons
import org.churchpresenter.sharedui.composables.LabeledCheckbox
import org.churchpresenter.sharedui.composables.PropertyIntField
import org.churchpresenter.sharedui.composables.PropertySlider
import org.churchpresenter.sharedui.composables.PropertySliderWithInput
import org.churchpresenter.sharedui.composables.PropertyTextField
import org.churchpresenter.sharedui.composables.StyledTextField
import org.churchpresenter.sharedui.composables.TextStyleButtons
import org.churchpresenter.sharedui.composables.VerticalAlignmentButtons
import org.churchpresenter.sharedui.composables.opacityLabel
import org.churchpresenter.sharedui.utils.uiScaledWindowSize
import org.churchpresenter.hosanna.composables.button.StandardButton

/** Two full turns of curve either way; past that the line runs into itself. */
private const val MAX_TEXT_CURVE = 200f

/** The font name needs the room; its size is three digits. */
private const val FONT_NAME_WEIGHT = 2f

/** Tracking, as a percentage of the font size: tight enough to touch, wide enough to space out. */
private const val MIN_LETTER_SPACING = -20f
private const val MAX_LETTER_SPACING = 100f
private const val MAX_ANGLE_DEGREES = 360f
private const val PERCENT_SCALE = 100f
private const val MIN_RENDER_WIDTH = 320
private const val MAX_RENDER_WIDTH = 3840
private const val MIN_RENDER_HEIGHT = 240
private const val MAX_RENDER_HEIGHT = 2160
private const val MAX_FPS = 60

/**
 * The scene sources that come from a file, a URL or plain typing: image, text, colour, video
 * and browser.
 */

@Composable
internal fun ImageProperties(
    source: SceneSource.ImageSource,
    onUpdate: (SceneSource) -> Unit,
    fileChooser: FileChooser
) {
    val scope = rememberCoroutineScope()
    val strFilePath = stringResource(Res.string.canvas_file_path)
    val strSelectImage = stringResource(Res.string.canvas_select_image_title)
    val strImageFiles = stringResource(Res.string.canvas_image_files)
    val strBrowse = stringResource(Res.string.vlc_browse)
    val fitLabel = stringResource(Res.string.canvas_scale_fit)
    val fillLabel = stringResource(Res.string.canvas_scale_fill)
    val stretchLabel = stringResource(Res.string.canvas_scale_stretch)
    val noneLabel = stringResource(Res.string.canvas_scale_none)

    Text(
        stringResource(Res.string.canvas_source_image),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PropertyTextField(strFilePath, source.filePath, Modifier.weight(1f)) { v ->
            onUpdate(source.copy(filePath = v))
        }
        RaisedButton(
            onClick = {
                scope.launch {
                    val imageFilter = FileNameExtensionFilter(
                        strImageFiles,
                        "png", "jpg", "jpeg", "gif", "bmp", "webp", "heic", "heif", "svg"
                    )
                    val startPath = if (source.filePath.isNotEmpty()) {
                        try { Path(source.filePath).parent } catch (_: Exception) { null }
                    } else null
                    val file = fileChooser.chooseSingle(
                        path = startPath,
                        filters = listOf(imageFilter),
                        title = strSelectImage,
                        selectDirectory = false
                    )
                    if (file != null) {
                        onUpdate(source.copy(filePath = file.absolutePathString()))
                    }
                }
            },
            // A square icon key: the default text-button padding made it far wider than its icon.
            modifier = Modifier.size(40.dp),
            shape = AppShape(8.dp),
            contentPadding = PaddingValues(0.dp)
        ) {
            Icon(
                painterResource(IconRes.drawable.ic_folder),
                contentDescription = strBrowse,
                modifier = Modifier.size(16.dp)
            )
        }
    }
    val scaleOptions = listOf(fitLabel, fillLabel, stretchLabel, noneLabel)
    val scaleMap = mapOf("FIT" to fitLabel, "FILL" to fillLabel, "STRETCH" to stretchLabel, "NONE" to noneLabel)
    val reverseMap = mapOf(fitLabel to "FIT", fillLabel to "FILL", stretchLabel to "STRETCH", noneLabel to "NONE")
    DropdownSelector(
        label = stringResource(Res.string.canvas_scale),
        items = scaleOptions,
        selected = scaleMap[source.contentScale] ?: fitLabel,
        onSelectedChange = { onUpdate(source.copy(contentScale = reverseMap[it] ?: "FIT")) },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun TextProperties(source: SceneSource.TextSource, onUpdate: (SceneSource) -> Unit) {
    val isTransparentBg = source.backgroundColor.equals("#00000000", ignoreCase = true)

    val availableFonts = rememberSystemFonts()

    Text(
        stringResource(Res.string.canvas_source_text),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    TextContentEditor(source, onUpdate)
    PropertySliderWithInput(
        stringResource(Res.string.canvas_letter_spacing),
        source.letterSpacing, MIN_LETTER_SPACING, MAX_LETTER_SPACING, "%"
    ) { v -> onUpdate(source.copy(letterSpacing = v)) }
    PropertySliderWithInput(
        stringResource(Res.string.canvas_text_curve),
        source.curve,
        -MAX_TEXT_CURVE,
        MAX_TEXT_CURVE,
        "%"
    ) { v ->
        onUpdate(source.copy(curve = v))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FontSettingsDropdown(
            label = stringResource(Res.string.canvas_font),
            value = source.fontFamily,
            fonts = availableFonts,
            fillWidth = true,
            onValueChange = { onUpdate(source.copy(fontFamily = it)) },
            modifier = Modifier.weight(FONT_NAME_WEIGHT)
        )
        PropertyIntField(
            stringResource(Res.string.canvas_clock_font_size),
            source.fontSize,
            MIN_FONT_SIZE..MAX_FONT_SIZE,
            Modifier.weight(1f)
        ) { onUpdate(source.copy(fontSize = it)) }
    }
    TextStyleButtons(
        bold = source.bold,
        italic = source.italic,
        underline = source.underline,
        shadow = false,
        onBoldChange = { onUpdate(source.copy(bold = it)) },
        onItalicChange = { onUpdate(source.copy(italic = it)) },
        onUnderlineChange = { onUpdate(source.copy(underline = it)) },
        onShadowChange = {},
        strikethrough = source.strikethrough,
        onStrikethroughChange = { onUpdate(source.copy(strikethrough = it)) },
        showShadow = false,
        outline = source.outline,
        onOutlineChange = { onUpdate(source.copy(outline = it)) },
    )
    TextAlignmentRow(source, onUpdate)
    ColorPickerField(
        color = source.fontColor,
        onColorChange = { onUpdate(source.copy(fontColor = it)) },
        label = stringResource(Res.string.canvas_font_color)
    )
    LabeledCheckbox(
        checked = isTransparentBg,
        onCheckedChange = { checked ->
                onUpdate(source.copy(
                    backgroundColor = if (checked) "#00000000" else "#000000"
                ))
            },
        label = stringResource(Res.string.canvas_transparent_bg),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        spacing = 4.dp,
    )
    if (!isTransparentBg) {
        ColorPickerField(
            color = source.backgroundColor,
            onColorChange = { onUpdate(source.copy(backgroundColor = it)) },
            label = stringResource(Res.string.canvas_bg_color)
        )
    }
}

/** The text a text source shows: a short field, and a larger window for writing more. */
@Composable
private fun TextContentEditor(source: SceneSource.TextSource, onUpdate: (SceneSource) -> Unit) {
    var textValue by remember(source.text) { mutableStateOf(source.text) }
    var showTextDialog by remember { mutableStateOf(false) }
    StyledTextField(
        value = textValue,
        onValueChange = {
            textValue = it
            onUpdate(source.copy(text = it))
        },
        label = stringResource(Res.string.canvas_text_content),
        singleLine = false,
        minLines = 2,
        maxLines = 5,
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        text = stringResource(Res.string.canvas_expand_text_field),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable { showTextDialog = true }.padding(vertical = 2.dp)
    )
    if (showTextDialog) {
        DialogWindow(
            onCloseRequest = { showTextDialog = false },
            state = rememberDialogState(size = uiScaledWindowSize(600.dp, 450.dp)),
            title = stringResource(Res.string.canvas_text_content),
            resizable = true
        ) {
            ProvideUiScale {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        StyledTextField(
                            value = textValue,
                            onValueChange = {
                                textValue = it
                                onUpdate(source.copy(text = it))
                            },
                            label = stringResource(Res.string.canvas_text_content),
                            singleLine = false,
                            modifier = Modifier.fillMaxWidth().weight(1f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            StandardButton(
                                text = stringResource(Res.string.close),
                                onClick = { showTextDialog = false },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Where a text source sits in its box, across and down. */
@Composable
private fun TextAlignmentRow(source: SceneSource.TextSource, onUpdate: (SceneSource) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text(
                stringResource(Res.string.canvas_align_horizontal),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalAlignmentButtons(
                selectedAlignment = source.horizontalAlignment,
                onAlignmentChange = { onUpdate(source.copy(horizontalAlignment = it)) },
                leftValue = "left",
                centerValue = "center",
                rightValue = "right"
            )
        }
        Column {
            Text(
                stringResource(Res.string.canvas_align_vertical),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            VerticalAlignmentButtons(
                selectedAlignment = source.verticalAlignment,
                onAlignmentChange = { onUpdate(source.copy(verticalAlignment = it)) },
                topValue = "top",
                middleValue = "center",
                bottomValue = "bottom"
            )
        }
    }
}

@Composable
internal fun ColorProperties(source: SceneSource.ColorSource, onUpdate: (SceneSource) -> Unit) {
    Text(
        stringResource(Res.string.canvas_source_color),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    ColorPickerField(
        color = source.color,
        onColorChange = { onUpdate(source.copy(color = it)) },
        label = stringResource(Res.string.canvas_color_1)
    )
    LabeledCheckbox(
        checked = source.isGradient,
        onCheckedChange = { onUpdate(source.copy(isGradient = it)) },
        label = stringResource(Res.string.canvas_gradient),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        spacing = 4.dp,
    )
    PropertySlider(opacityLabel(Res.string.canvas_color_1), source.sourceOpacity, 0f, 1f) { v ->
        onUpdate(source.copy(sourceOpacity = v))
    }
    if (source.isGradient) {
        ColorPickerField(
            color = source.gradientColor2,
            onColorChange = { onUpdate(source.copy(gradientColor2 = it)) },
            label = stringResource(Res.string.canvas_color_2)
        )
        PropertySlider(opacityLabel(Res.string.canvas_color_2), source.gradientColor2Opacity, 0f, 1f) { v ->
            onUpdate(source.copy(gradientColor2Opacity = v))
        }
        PropertySliderWithInput(
            stringResource(Res.string.canvas_angle),
            source.gradientAngle,
            0f,
            MAX_ANGLE_DEGREES,
            "°"
        ) { v ->
            onUpdate(source.copy(gradientAngle = v))
        }
        PropertySliderWithInput(
            stringResource(Res.string.position),
            source.gradientPosition * PERCENT_SCALE,
            0f,
            PERCENT_SCALE,
            "%"
        ) { v ->
            onUpdate(source.copy(gradientPosition = (v / 100f).coerceIn(0f, 1f)))
        }
    }
}

@Composable
internal fun VideoProperties(
    source: SceneSource.VideoSource,
    onUpdate: (SceneSource) -> Unit,
    fileChooser: FileChooser
) {
    val scope = rememberCoroutineScope()
    val strFilePath = stringResource(Res.string.canvas_file_path)
    val strSelectVideo = stringResource(Res.string.canvas_select_video_title)
    val strVideoFiles = stringResource(Res.string.canvas_video_files)
    val strBrowse = stringResource(Res.string.vlc_browse)

    Text(
        stringResource(Res.string.canvas_source_video),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PropertyTextField(strFilePath, source.filePath, Modifier.weight(1f)) { v ->
            onUpdate(source.copy(filePath = v))
        }
        RaisedButton(
            onClick = {
                scope.launch {
                    val videoFilter = FileNameExtensionFilter(
                        strVideoFiles,
                        "mp4", "mov", "avi", "mkv", "wmv", "flv", "webm", "m4v"
                    )
                    val startPath = if (source.filePath.isNotEmpty()) {
                        try { Path(source.filePath).parent } catch (_: Exception) { null }
                    } else null
                    val file = fileChooser.chooseSingle(
                        path = startPath,
                        filters = listOf(videoFilter),
                        title = strSelectVideo,
                        selectDirectory = false
                    )
                    if (file != null) {
                        onUpdate(source.copy(filePath = file.absolutePathString()))
                    }
                }
            },
            // A square icon key: the default text-button padding made it far wider than its icon.
            modifier = Modifier.size(40.dp),
            shape = AppShape(8.dp),
            contentPadding = PaddingValues(0.dp)
        ) {
            Icon(
                painterResource(IconRes.drawable.ic_folder),
                contentDescription = strBrowse,
                modifier = Modifier.size(16.dp)
            )
        }
    }

    LabeledCheckbox(
        checked = source.loop,
        onCheckedChange = { onUpdate(source.copy(loop = it)) },
        label = stringResource(Res.string.canvas_video_loop),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        spacing = 4.dp,
    )

    PropertySlider(stringResource(Res.string.canvas_video_volume), source.volume, 0f, 1f) { v ->
        onUpdate(source.copy(volume = v))
    }
}

@Composable
internal fun BrowserProperties(source: SceneSource.BrowserSource, onUpdate: (SceneSource) -> Unit) {
    Text(
        stringResource(Res.string.canvas_source_browser),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    PropertyTextField(stringResource(Res.string.website_url_label), source.url) { v ->
        onUpdate(source.copy(url = v))
    }

    val currentUrlFlow = remember(source.id) { SharedBrowserFrameCache.getCurrentUrl(source.id) }
    if (currentUrlFlow != null) {
        val currentUrl by currentUrlFlow.collectAsState()
        if (currentUrl.isNotBlank() && currentUrl != source.url) {
            Text(
                text = currentUrl,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PropertyTextField(
            stringResource(Res.string.canvas_render_width),
            source.renderWidth.toString(),
            Modifier.weight(1f)
        ) { v ->
            v.toIntOrNull()?.let {
                onUpdate(source.copy(renderWidth = it.coerceIn(MIN_RENDER_WIDTH, MAX_RENDER_WIDTH)))
            }
        }
        PropertyTextField(
            stringResource(Res.string.canvas_render_height),
            source.renderHeight.toString(),
            Modifier.weight(1f)
        ) { v ->
            v.toIntOrNull()?.let {
                onUpdate(source.copy(renderHeight = it.coerceIn(MIN_RENDER_HEIGHT, MAX_RENDER_HEIGHT)))
            }
        }
    }
    PropertyTextField(stringResource(Res.string.canvas_fps), source.fps.toString()) { v ->
        v.toIntOrNull()?.let { onUpdate(source.copy(fps = it.coerceIn(1, MAX_FPS))) }
    }
    LabeledCheckbox(
        checked = source.forceTransparent,
        onCheckedChange = { onUpdate(source.copy(forceTransparent = it)) },
        label = stringResource(Res.string.canvas_transparent_bg),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        spacing = 4.dp,
    )
    PropertyTextField(stringResource(Res.string.canvas_custom_css), source.customCss) { v ->
        onUpdate(source.copy(customCss = v))
    }
}
