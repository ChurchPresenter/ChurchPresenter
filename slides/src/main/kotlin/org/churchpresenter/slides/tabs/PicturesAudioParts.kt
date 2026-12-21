package org.churchpresenter.slides.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.churchpresenter.hosanna.composables.button.IconButton
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_music_note_add
import org.churchpresenter.icons.generated.resources.ic_warning
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.slides.viewmodel.PicturesViewModel
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.pictures_audio_add
import org.churchpresenter.strings.generated.resources.pictures_audio_add_tooltip
import org.churchpresenter.strings.generated.resources.pictures_audio_choose_title
import org.churchpresenter.strings.generated.resources.pictures_audio_files
import org.churchpresenter.strings.generated.resources.pictures_audio_locate
import org.churchpresenter.strings.generated.resources.pictures_audio_missing_body
import org.churchpresenter.strings.generated.resources.pictures_audio_missing_title
import org.churchpresenter.strings.generated.resources.pictures_audio_remove
import org.churchpresenter.strings.generated.resources.pictures_interval_auto
import org.churchpresenter.strings.generated.resources.pictures_timing
import org.churchpresenter.strings.generated.resources.pictures_timing_fit
import org.churchpresenter.strings.generated.resources.pictures_timing_fixed
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.io.File
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString
import org.churchpresenter.icons.generated.resources.Res as IconRes

private const val TIMING_FIXED = "fixed"
private const val TIMING_FIT = "fit"
private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3600
private const val TENTHS = 10
private val TIMING_FIELD_WIDTH = 160.dp

/** `m:ss`, or `h:mm:ss` from an hour up: a track's or a slideshow's length. */
internal fun audioClock(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val hours = s / SECONDS_PER_HOUR
    val minutes = (s % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
    val seconds = s % SECONDS_PER_MINUTE
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

/** Seconds with one decimal place when it has one: 5, 37.5. */
internal fun secondsText(seconds: Float): String {
    val tenths = Math.round(seconds * TENTHS)
    return if (tenths % TENTHS == 0) (tenths / TENTHS).toString() else "%.1f".format(tenths.toFloat() / TENTHS)
}

/** The pictures the slideshow shows: the folder's, less the hidden ones. */
internal fun PicturesViewModel.visiblePictureCount(): Int = images.count { !isHidden(it) }

/** The chooser's filter for audio: the same extensions as `Constants.AUDIO_EXTENSIONS`. */
internal fun audioFileFilter(label: String) = FileNameExtensionFilter(
    label, "mp3", "wav", "flac", "aac", "ogg", "wma", "m4a", "aiff", "opus",
)

/**
 * Asks for audio files, starting in [startFolder]; null when the operator cancels. Several at once
 * when [multiple].
 */
internal suspend fun chooseAudioFiles(
    title: String,
    filterLabel: String,
    startFolder: File?,
    multiple: Boolean,
): List<String>? {
    val filters = listOf(audioFileFilter(filterLabel))
    val start = startFolder?.let { Path(it.absolutePath) }
    val chooser = FileChooser.platformInstance
    val chosen = if (multiple) {
        chooser.chooseMultiple(path = start, filters = filters, title = title, selectDirectory = false)
    } else {
        chooser.chooseSingle(path = start, filters = filters, title = title, selectDirectory = false)?.let(::listOf)
    }
    return chosen?.map { it.absolutePathString() }?.takeIf { it.isNotEmpty() }
}

/** A launcher for [chooseAudioFiles] with the tab's own words, handing what was picked to [onChosen]. */
@Composable
internal fun rememberAudioChooser(
    viewModel: PicturesViewModel,
    multiple: Boolean,
    onChosen: (List<String>) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    val title = stringResource(Res.string.pictures_audio_choose_title)
    val filterLabel = stringResource(Res.string.pictures_audio_files)
    return {
        scope.launch {
            val start = viewModel.soundtrack?.tracks?.firstOrNull()?.let { File(it).parentFile }
                ?: viewModel.selectedFolder
            chooseAudioFiles(title, filterLabel, start, multiple)?.let(onChosen)
        }
    }
}

/** Add audio: the outlined note beside Fit to screen, only while the folder has none. */
@Composable
internal fun PicturesAddAudioButton(viewModel: PicturesViewModel) {
    if (!viewModel.audioAvailable || viewModel.soundtrack != null) return
    val choose = rememberAudioChooser(viewModel, multiple = true, onChosen = viewModel::addTracks)
    Tooltip(text = stringResource(Res.string.pictures_audio_add_tooltip)) {
        IconButton(
            icon = painterResource(IconRes.drawable.ic_music_note_add),
            contentDescription = stringResource(Res.string.pictures_audio_add),
            onClick = choose,
            hierarchy = ButtonHierarchy.Secondary,
            enabled = viewModel.images.isNotEmpty(),
        )
    }
}

/** Timing: a fixed interval, or the pictures spread across the audio. Only with audio. */
@Composable
internal fun PicturesTimingDropdown(viewModel: PicturesViewModel) {
    val soundtrack = viewModel.soundtrack ?: return
    if (!viewModel.audioAvailable) return
    val fixed = stringResource(Res.string.pictures_timing_fixed)
    val fit = stringResource(Res.string.pictures_timing_fit)
    Dropdown(
        entries = listOf(MenuEntry.Item(TIMING_FIXED, fixed), MenuEntry.Item(TIMING_FIT, fit)),
        selectedKey = if (soundtrack.fitToAudio) TIMING_FIT else TIMING_FIXED,
        onSelect = { viewModel.setFitToAudio(it == TIMING_FIT) },
        modifier = Modifier.width(TIMING_FIELD_WIDTH),
        label = stringResource(Res.string.pictures_timing),
    )
}

/** With Fit to audio, the interval the audio gives each picture, shown and not editable. */
@Composable
internal fun PicturesAutoIntervalField(viewModel: PicturesViewModel) {
    val label = stringResource(Res.string.pictures_interval_auto)
    val value = Math.round(viewModel.effectiveInterval * TENTHS).toDouble() / TENTHS
    NumberField(
        value = value,
        onValueChange = {},
        label = label,
        range = NumberRange(0.0, Double.MAX_VALUE),
        actions = stepActions(label),
        modifier = Modifier.width(PICTURES_SETTING_BOX_WIDTH),
        enabled = false,
    )
}

/**
 * The band shown when a track is not where it was: the pictures still play, and the operator can
 * find the file or take the audio off.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PicturesMissingAudioBand(viewModel: PicturesViewModel) {
    val missing = viewModel.missingTracks.firstOrNull() ?: return
    val file = File(missing)
    val locate = rememberAudioChooser(viewModel, multiple = false) { chosen ->
        chosen.firstOrNull()?.let { viewModel.relocateTrack(missing, it) }
    }
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing16, vertical = spacing04)
            .clip(AppTheme.shapes.m)
            .background(AppTheme.colors.warningContainer)
            .padding(horizontal = spacing12, vertical = spacing08),
        horizontalArrangement = Arrangement.spacedBy(spacing12),
        verticalArrangement = Arrangement.spacedBy(spacing08),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(IconRes.drawable.ic_warning),
            contentDescription = null,
            tint = AppTheme.colors.warning,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.widthIn(min = 260.dp, max = 560.dp)) {
            Text(
                text = stringResource(Res.string.pictures_audio_missing_title, file.name),
                style = AppTheme.typography.bodySemiBold,
                color = AppTheme.colors.onWarningContainer,
            )
            Text(
                text = stringResource(Res.string.pictures_audio_missing_body, file.parent.orEmpty()),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onWarningContainer,
            )
        }
        StandardButton(
            text = stringResource(Res.string.pictures_audio_locate),
            onClick = locate,
            intent = ButtonIntent.Warning,
        )
        StandardButton(
            text = stringResource(Res.string.pictures_audio_remove),
            onClick = viewModel::removeAudio,
            hierarchy = ButtonHierarchy.Tertiary,
        )
    }
}
