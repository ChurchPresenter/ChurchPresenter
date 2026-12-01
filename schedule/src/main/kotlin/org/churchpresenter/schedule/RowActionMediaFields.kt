package org.churchpresenter.schedule

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.churchpresenter.settings.OutputScaleMode
import org.churchpresenter.sharedui.utils.label
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_choose_media
import org.churchpresenter.strings.generated.resources.action_field_loop
import org.churchpresenter.strings.generated.resources.action_field_media
import org.churchpresenter.strings.generated.resources.action_field_mute
import org.churchpresenter.strings.generated.resources.action_field_scale
import org.churchpresenter.strings.generated.resources.action_field_seek_time
import org.churchpresenter.strings.generated.resources.action_field_skip_seconds
import org.churchpresenter.strings.generated.resources.action_field_subtitles
import org.churchpresenter.strings.generated.resources.action_field_volume
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import javax.swing.filechooser.FileNameExtensionFilter

/** The fields of a Media step: the file, the time, the volume, or what it turns on or off. */
@Composable
internal fun MediaFields(action: Action, onChange: (Action) -> Unit) {
    when (action) {
        is Action.OpenMedia -> MediaFileField(action.file) { onChange(action.copy(file = it)) }
        is Action.ShowMedia -> MediaFileField(action.file) { onChange(action.copy(file = it)) }
        is Action.MediaSeek -> if (action.relative) {
            TypedValueField(
                stringResource(Res.string.action_field_skip_seconds),
                action.seconds,
                show = { it.secondsText() },
                read = { it.trim().toDoubleOrNull() },
            ) { onChange(action.copy(seconds = it)) }
        } else {
            TypedValueField(
                stringResource(Res.string.action_field_seek_time),
                action.seconds,
                show = ::clockText,
                read = ::parseClock,
            ) { onChange(action.copy(seconds = it)) }
        }
        is Action.MediaVolume -> TextField(
            stringResource(Res.string.action_field_volume),
            action.percent.toString(),
            MEDIUM,
        ) { typed ->
            typed.filter(Char::isDigit).toIntOrNull()
                ?.let { onChange(action.copy(percent = it.coerceIn(0, MAX_PERCENT))) }
        }
        is Action.MediaMute -> SwitchPicker(Res.string.action_field_mute, action.on) { onChange(action.copy(on = it)) }
        is Action.MediaSubtitles -> SwitchPicker(Res.string.action_field_subtitles, action.on) {
            onChange(action.copy(on = it))
        }
        is Action.MediaLoop -> SwitchPicker(Res.string.action_field_loop, action.on) { onChange(action.copy(on = it)) }
        is Action.MediaScale -> Picker(
            stringResource(Res.string.action_field_scale),
            action.mode,
            OutputScaleMode.entries.map { it.name to stringResource(it.label) },
        ) { onChange(action.copy(mode = it)) }
        else -> Unit
    }
}

/**
 * A field for a [value] typed as text: it keeps what is typed -- `1:`, `-`, `2.` on the way to a
 * number -- and hands on what [read] makes of it only once that is a whole value. It shows [value]
 * afresh only when that differs from what the text already means, as when another step is picked.
 */
@Composable
private fun TypedValueField(
    label: String,
    value: Double,
    show: (Double) -> String,
    read: (String) -> Double?,
    onValue: (Double) -> Unit,
) {
    var text by remember { mutableStateOf(show(value)) }
    // A whole value that is not this step's: another step was picked. Half-typed text is left alone.
    val typed = read(text)
    if (typed != null && typed != value) text = show(value)
    TextField(label, text, MEDIUM) { typed ->
        text = typed
        read(typed)?.let(onValue)
    }
}

@Composable
private fun MediaFileField(file: String, onPick: (String) -> Unit) {
    PathField(Res.string.action_field_media, file, MEDIA_FILTER, Res.string.action_choose_media, onPick)
}

@Composable
private fun SwitchPicker(label: StringResource, on: Boolean?, onPick: (Boolean?) -> Unit) {
    Picker(
        stringResource(label),
        on.toString(),
        listOf(true, false, null).map { it.toString() to switchLabel(it) },
    ) { onPick(it.toBooleanStrictOrNull()) }
}

/** What a Seek or Skip step does, as one line: `1:30`, or `+10 s` / `-10 s`. */
internal fun seekLabel(action: Action.MediaSeek): String =
    if (action.relative) {
        (if (action.seconds >= 0) "+" else "") + "${action.seconds.secondsText()} s"
    } else {
        clockText(action.seconds)
    }

/** How [mode] -- an [OutputScaleMode] name -- reads on screen. */
@Composable
internal fun scaleLabel(mode: String): String =
    OutputScaleMode.entries.firstOrNull { it.name == mode }?.let { stringResource(it.label) } ?: mode

/** [seconds] as a clock reads them: `1:30`, `1:02:05`. */
internal fun clockText(seconds: Double): String {
    val whole = seconds.toLong().coerceAtLeast(0)
    val h = whole / SECONDS_PER_HOUR
    val m = whole % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val s = whole % SECONDS_PER_MINUTE
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** `1:30`, `1:02:05` or plain seconds (`90`), as seconds; null for anything else. */
internal fun parseClock(text: String): Double? {
    val parts = text.trim().split(':')
    if (parts.size > MAX_CLOCK_PARTS || parts.any { it.isBlank() }) return null
    val numbers = parts.map { it.toDoubleOrNull() ?: return null }
    return numbers.fold(0.0) { total, part -> total * SECONDS_PER_MINUTE + part }
}

/** The files the Media tab opens: video and audio. */
private val MEDIA_FILTER = FileNameExtensionFilter(
    "Media",
    "mp4", "mov", "avi", "mkv", "wmv", "flv", "webm", "m4v",
    "mp3", "wav", "flac", "aac", "ogg", "wma", "m4a", "aiff", "opus",
)

private const val SECONDS_PER_MINUTE = 60
private const val MAX_PERCENT = 100
private const val MAX_CLOCK_PARTS = 3
private const val SECONDS_PER_HOUR = 3600
