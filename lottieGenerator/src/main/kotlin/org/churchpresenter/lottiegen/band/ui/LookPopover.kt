package org.churchpresenter.lottiegen.band.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.swing.Swing
import kotlinx.coroutines.withContext
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.lottiegen.band.BandColorRole
import org.churchpresenter.lottiegen.band.BandImage
import org.churchpresenter.lottiegen.band.BibleLottieGenViewModel
import org.churchpresenter.lottiegen.ui.Strings
import org.churchpresenter.lottiegen.ui.Tokens
import org.churchpresenter.lottiegen.ui.components.LocalLottieGenPickers
import org.churchpresenter.lottiegen.ui.components.LottieGenPickers
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.DefaultAppShapes
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import java.io.File

private const val MAX_BLUR_PX = 60f
private const val MAX_OFFSET_PERCENT = 100f
private const val MIN_SCALE_PERCENT = 0f
private const val MAX_SCALE_PERCENT = 400f
private const val MAX_ROTATION_DEGREES = 180f
private const val DEFAULT_SCALE_PERCENT = 100
private val POPOVER_WIDTH = 296.dp
private val IMAGE_MARK_SIZE = 14.dp
private val ROW_GAP = spacing08
private val POPOVER_SHAPE = DefaultAppShapes.section
private const val POPOVER_OFFSET_PX = 34

/**
 * Everything one role is drawn with beyond its colour, dropped under its row: the opacity of the
 * colour, the wash over it, the picture standing in for it and — once there is one — its blur.
 * Applied as it is dragged, so the preview answers.
 */
@Composable
internal fun LookPopover(
    viewModel: BibleLottieGenViewModel,
    role: BandColorRole,
    pickImage: (suspend () -> File?)?,
    onDismiss: () -> Unit,
) {
    val cfg = viewModel.config
    val look = cfg.look(role)
    val image = cfg.images[role]
    val pickers = LocalLottieGenPickers.current
    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, POPOVER_OFFSET_PX),
        // A native chooser takes the focus; the popover waits for it rather than closing under it.
        onDismissRequest = { if (!viewModel.choosingImage) onDismiss() },
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                .width(POPOVER_WIDTH)
                .clip(POPOVER_SHAPE)
                .background(Tokens.CardBg)
                .border(1.dp, Tokens.CardBorderOpen, POPOVER_SHAPE)
                .padding(spacing12),
            verticalArrangement = Arrangement.spacedBy(spacing10),
        ) {
            Text(
                roleLabel(role),
                style = AppTheme.typography.subtitleBold,
                color = Tokens.TitleText,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                HexAlphaField(
                    Strings.bandLookWash,
                    look.washColor,
                    look.washAlpha,
                    onChange = { c, a -> viewModel.updateLook(role) { it.copy(washColor = c, washAlpha = a) } },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing08),
            ) {
                PictureButton(onClick = { viewModel.chooseBandImage(role, pickImage ?: { chooseWith(pickers) }) })
                Text(
                    image?.name ?: Strings.bandImageNone,
                    fontSize = AppTheme.typography.overline.fontSize,
                    color = if (image != null) Tokens.OutlineText else Tokens.HintText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (image != null) {
                    IconButton(
                        icon = Icons.Default.Close,
                        contentDescription = Strings.bandImageClear,
                        onClick = { viewModel.clearBandImage(role) },
                        size = IconButtonSize.Compact,
                        hierarchy = ButtonHierarchy.Tertiary,
                        intent = ButtonIntent.Neutral,
                    )
                }
            }
            if (image != null) {
                InlineSlider(
                    label = Strings.bandLookBlur,
                    value = look.blurPx.toFloat(),
                    onValueChange = { v -> viewModel.updateLook(role) { it.copy(blurPx = v.toInt()) } },
                    valueRange = 0f..MAX_BLUR_PX,
                    format = { it.toInt().toString() },
                    unit = Strings.bandUnitPx,
                )
                PictureTransformSliders(viewModel, role, image)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                StandardButton(Strings.ok, onDismiss)
            }
        }
    }
}

/** The picture's own offset, scale and rotation, on top of its cover-fit baseline. */
@Composable
private fun PictureTransformSliders(viewModel: BibleLottieGenViewModel, role: BandColorRole, image: BandImage) {
    fun update(transform: (BandImage) -> BandImage) {
        // Reads the picture from the config passed into this lambda, not the composable's `image`
        // parameter: a fast drag can fire several onValueChange calls before recomposition catches
        // up, and basing each one on the same stale snapshot would drop whatever the others changed.
        viewModel.updateConfig { cfg -> cfg.copy(images = cfg.images + (role to transform(cfg.images[role] ?: image))) }
    }
    val isDefault = image.offsetXPercent == 0 && image.offsetYPercent == 0 &&
        image.scalePercent == DEFAULT_SCALE_PERCENT && image.rotationDegrees == 0
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing06)) {
        Caption(Strings.bandLookPosition, Modifier.weight(1f))
        IconButton(
            icon = Icons.Default.RestartAlt,
            contentDescription = Strings.bandLookReset,
            onClick = {
                update {
                    it.copy(
                        offsetXPercent = 0,
                        offsetYPercent = 0,
                        scalePercent = DEFAULT_SCALE_PERCENT,
                        rotationDegrees = 0,
                    )
                }
            },
            size = IconButtonSize.Compact,
            hierarchy = ButtonHierarchy.Tertiary,
            intent = ButtonIntent.Neutral,
            enabled = !isDefault,
        )
    }
    InlineSlider(
        label = Strings.bandLookOffsetX,
        value = image.offsetXPercent.toFloat(),
        onValueChange = { v -> update { it.copy(offsetXPercent = v.toInt()) } },
        valueRange = -MAX_OFFSET_PERCENT..MAX_OFFSET_PERCENT,
        format = { it.toInt().toString() },
        unit = Strings.bandUnitPercent,
    )
    InlineSlider(
        label = Strings.bandLookOffsetY,
        value = image.offsetYPercent.toFloat(),
        onValueChange = { v -> update { it.copy(offsetYPercent = v.toInt()) } },
        valueRange = -MAX_OFFSET_PERCENT..MAX_OFFSET_PERCENT,
        format = { it.toInt().toString() },
        unit = Strings.bandUnitPercent,
    )
    InlineSlider(
        label = Strings.bandLookScale,
        value = image.scalePercent.toFloat(),
        onValueChange = { v -> update { it.copy(scalePercent = v.toInt()) } },
        valueRange = MIN_SCALE_PERCENT..MAX_SCALE_PERCENT,
        format = { it.toInt().toString() },
        unit = Strings.bandUnitPercent,
    )
    InlineSlider(
        label = Strings.bandLookRotation,
        value = image.rotationDegrees.toFloat(),
        onValueChange = { v -> update { it.copy(rotationDegrees = v.toInt()) } },
        valueRange = -MAX_ROTATION_DEGREES..MAX_ROTATION_DEGREES,
        format = { it.toInt().toString() },
        unit = Strings.bandUnitDegrees,
    )
}

/** The button that opens the picture chooser — the host's when it lends one, Swing's otherwise. */
@Composable
private fun PictureButton(onClick: () -> Unit) {
    StandardButton(
        Strings.bandImageChoose,
        onClick,
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
    )
}

/** [pickers]' picture chooser, on the event thread, for the standalone window that has no host to lend one. */
private suspend fun chooseWith(pickers: LottieGenPickers): File? = withContext(Dispatchers.Swing) {
    pickers.openFile(Strings.bandImage, "png", "jpg", "jpeg", "webp")
}

/** A colour role: its name, its hex, the pencil to its look, and a mark when a picture stands in. */
@Composable
internal fun ColorRoleRow(viewModel: BibleLottieGenViewModel, role: BandColorRole, pickImage: (suspend () -> File?)?) {
    val cfg = viewModel.config
    var lookOpen by remember { mutableStateOf(false) }
    val hasImage = cfg.images.containsKey(role)
    Box {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ROW_GAP)) {
            // The colour's opacity is in its own field, on the row: it is the first thing reached
            // for on a band meant to sit over video.
            HexAlphaField(
                roleLabel(role),
                cfg.colorOf(role),
                cfg.alphaOf(role),
                onChange = { c, a -> viewModel.updateConfig { it.withColor(role, c).withAlpha(role, a) } },
                // Only as wide as the field draws, so the pencil follows it by the row's gap.
                modifier = Modifier.weight(1f, fill = false),
            )
            Tooltip(text = Strings.bandLookTooltip) {
                IconButton(
                    icon = Icons.Default.Edit,
                    contentDescription = Strings.bandLookTooltip,
                    onClick = { lookOpen = !lookOpen },
                    size = IconButtonSize.Medium,
                    hierarchy = ButtonHierarchy.Primary,
                    // Filled while its popover is open, so the row it belongs to is plain.
                    intent = if (lookOpen) ButtonIntent.Default else ButtonIntent.Subtle,
                )
            }
            // The picture mark's slot is kept on every row, so each pencil sits beside its field
            // at the same place down the column, picture or not.
            Box(Modifier.size(IMAGE_MARK_SIZE), contentAlignment = Alignment.Center) {
                if (hasImage) {
                    Icon(
                        Icons.Default.Image,
                        contentDescription = cfg.images[role]?.name,
                        tint = Tokens.Accent,
                        modifier = Modifier.size(IMAGE_MARK_SIZE),
                    )
                }
            }
        }
        if (lookOpen) LookPopover(viewModel, role, pickImage, onDismiss = { lookOpen = false })
    }
}
