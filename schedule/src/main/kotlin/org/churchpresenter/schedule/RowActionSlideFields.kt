package org.churchpresenter.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.theme.AppShape
import org.churchpresenter.theme.components.GhostButton
import org.churchpresenter.theme.components.SettingsTextField
import java.io.File
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.absolutePathString
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_field_folder
import org.churchpresenter.strings.generated.resources.action_choose_presentation
import org.churchpresenter.strings.generated.resources.browse_directory
import org.churchpresenter.strings.generated.resources.select_folder
import org.churchpresenter.strings.generated.resources.action_field_blank
import org.churchpresenter.strings.generated.resources.action_field_interval
import org.churchpresenter.strings.generated.resources.action_field_interval_slide
import org.churchpresenter.strings.generated.resources.action_field_loop
import org.churchpresenter.strings.generated.resources.action_field_picture
import org.churchpresenter.strings.generated.resources.action_field_presentation
import org.churchpresenter.strings.generated.resources.action_field_slide
import org.churchpresenter.strings.generated.resources.action_switch_off
import org.churchpresenter.strings.generated.resources.action_switch_on
import org.churchpresenter.strings.generated.resources.action_switch_toggle
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The fields of a Pictures or Presentation step: what it opens or shows, which one, or how it plays. */
@Composable
internal fun SlideFields(action: Action, onChange: (Action) -> Unit) {
    when (action) {
        is Action.OpenPictures -> FolderField(action.folder) { onChange(action.copy(folder = it)) }
        is Action.ShowPictures -> FolderField(action.folder) { onChange(action.copy(folder = it)) }
        is Action.OpenPresentation -> DeckField(action.file) { onChange(action.copy(file = it)) }
        is Action.ShowPresentation -> DeckField(action.file) { onChange(action.copy(file = it)) }
        is Action.ShowPicture -> CountField(stringResource(Res.string.action_field_picture), action.index) {
            onChange(action.copy(index = it))
        }
        is Action.GoToSlide -> CountField(stringResource(Res.string.action_field_slide), action.index) {
            onChange(action.copy(index = it))
        }
        is Action.PlaySlideshow -> PlaybackFields(
            Playback(action.loop, action.interval, action.transitionMs, action.animation),
            Res.string.action_field_interval,
        ) { p ->
            onChange(
                action.copy(
                    loop = p.loop,
                    interval = p.interval,
                    transitionMs = p.transitionMs,
                    animation = p.animation,
                ),
            )
        }
        is Action.PlayPresentation -> PlaybackFields(
            Playback(action.loop, action.interval, action.transitionMs, action.animation),
            Res.string.action_field_interval_slide,
        ) { p ->
            onChange(
                action.copy(
                    loop = p.loop,
                    interval = p.interval,
                    transitionMs = p.transitionMs,
                    animation = p.animation,
                ),
            )
        }
        is Action.PresentationBlank -> Picker(
            stringResource(Res.string.action_field_blank),
            action.on.toString(),
            listOf(true, false, null).map { it.toString() to switchLabel(it) },
        ) { onChange(action.copy(on = it.toBooleanStrictOrNull())) }
        is Action.PresentationLoop -> Picker(
            stringResource(Res.string.action_field_loop),
            action.on.toString(),
            listOf(true, false, null).map { it.toString() to switchLabel(it) },
        ) { onChange(action.copy(on = it.toBooleanStrictOrNull())) }
        else -> Unit
    }
}

@Composable
private fun FolderField(folder: String, onPick: (String) -> Unit) {
    PathField(Res.string.action_field_folder, folder, directory = true, onPick = onPick)
}

@Composable
private fun DeckField(file: String, onPick: (String) -> Unit) {
    PathField(Res.string.action_field_presentation, file, directory = false, onPick = onPick)
}

/**
 * A path, typed or chosen with Browse: a folder chooser for a [directory], a file chooser for the
 * forms the Presentation tab opens otherwise. The chooser starts where the path set now is.
 */
@Composable
private fun PathField(label: StringResource, value: String, directory: Boolean, onPick: (String) -> Unit) =
    PathField(label, value, if (directory) null else DECK_FILTER, Res.string.action_choose_presentation, onPick)

/**
 * A path, typed or chosen with Browse: a folder when [filter] is null, else a file it lets through,
 * the chooser titled [chooseTitle]. The chooser starts where the path set now is.
 */
@Composable
internal fun PathField(
    label: StringResource,
    value: String,
    filter: FileNameExtensionFilter?,
    chooseTitle: StringResource,
    onPick: (String) -> Unit,
) {
    val directory = filter == null
    val scope = rememberCoroutineScope()
    val title = stringResource(if (directory) Res.string.select_folder else chooseTitle)
    val text = stringResource(label)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        SettingsTextField(
            value = value,
            onValueChange = onPick,
            label = text,
            fillWidth = true,
            modifier = Modifier.weight(1f).testTag(rowActionFieldTag(text)),
        )
        GhostButton(
            shape = AppShape(6.dp),
            onClick = {
                scope.launch {
                    val start = value.takeIf { it.isNotBlank() }
                        ?.let { File(it).let { f -> if (directory) f else f.parentFile } }?.toPath()
                    FileChooser.platformInstance.chooseSingle(
                        path = start,
                        filters = listOfNotNull(filter),
                        title = title,
                        selectDirectory = directory,
                    )?.let { onPick(it.absolutePathString()) }
                }
            },
        ) { Text(stringResource(Res.string.browse_directory)) }
    }
}

/** The forms the Presentation tab opens: templates and slideshows open like presentations. */
private val DECK_FILTER = FileNameExtensionFilter(
    "Presentations",
    "pptx", "pptm", "potx", "potm", "ppsx", "ppsm", "ppt", "pps", "pot", "key", "pdf",
)

/** The last part of [path]: a folder's or a file's own name. */
internal fun pathName(path: String): String = path.trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\')

/** On, Off, or Toggle for null. */
@Composable
internal fun switchLabel(on: Boolean?): String = stringResource(
    when (on) {
        true -> Res.string.action_switch_on
        false -> Res.string.action_switch_off
        null -> Res.string.action_switch_toggle
    },
)
