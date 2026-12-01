package org.churchpresenter.schedule

import androidx.compose.runtime.Composable
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.sharedui.models.labelRes
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_field_count
import org.churchpresenter.strings.generated.resources.action_field_row
import org.churchpresenter.strings.generated.resources.action_field_macro
import org.churchpresenter.strings.generated.resources.action_field_note
import org.churchpresenter.strings.generated.resources.action_field_section
import org.churchpresenter.strings.generated.resources.action_field_when
import org.churchpresenter.strings.generated.resources.action_if_live_is
import org.churchpresenter.strings.generated.resources.action_if_live_is_not
import org.churchpresenter.strings.generated.resources.action_live_anything
import org.churchpresenter.strings.generated.resources.action_live_nothing
import org.jetbrains.compose.resources.stringResource

/** The fields of the flow, song, display and schedule steps that have one or two things to set. */
@Composable
internal fun FlowFields(action: Action, choices: ActionChoices, rows: List<ScheduleItem>, onChange: (Action) -> Unit) {
    when (action) {
        is Action.RunMacroInBackground -> NamePicker(Res.string.action_field_macro, action.name, choices.macros) {
            onChange(action.copy(name = it))
        }
        is Action.OperatorNote -> TextField(stringResource(Res.string.action_field_note), action.text, FULL) {
            onChange(action.copy(text = it))
        }
        is Action.IfLive -> {
            Picker(stringResource(Res.string.action_field_when), action.content, liveOptions()) {
                onChange(action.copy(content = it))
            }
            Picker(
                "",
                action.live.toString(),
                listOf(
                    "true" to stringResource(Res.string.action_if_live_is),
                    "false" to stringResource(Res.string.action_if_live_is_not),
                ),
            ) { onChange(action.copy(live = it.toBoolean())) }
        }
        is Action.RandomChoice ->
            TextField(stringResource(Res.string.action_field_count), action.count.toString(), MEDIUM) { typed ->
                typed.filter(Char::isDigit).toIntOrNull()?.let { onChange(action.copy(count = it)) }
            }
        is Action.GoToSection -> TextField(stringResource(Res.string.action_field_section), action.label, WIDE) {
            onChange(action.copy(label = it))
        }
        is Action.Blackout -> SwitchPicker(action.on) { onChange(action.copy(on = it)) }
        is Action.SelectRow -> Picker(
            stringResource(Res.string.action_field_row),
            action.rowId,
            rows.filter { it.isContent() }.map { it.id to it.displayText },
        ) { onChange(action.copy(rowId = it)) }
        else -> Unit
    }
}

/** Anything, Nothing, then what can be live, each by its tab's name. */
@Composable
private fun liveOptions(): List<Pair<String, String>> =
    listOf(
        ANY to stringResource(Res.string.action_live_anything),
        NOTHING to stringResource(Res.string.action_live_nothing),
    ) + LIVE_CONTENT.map { (content, tab) -> content to stringResource(tab.labelRes) }

/** What an If something is live step checks, as one line: `Songs is live`. */
@Composable
internal fun liveConditionLabel(action: Action.IfLive): String {
    val what = liveOptions().firstOrNull { it.first == action.content }?.second ?: action.content
    val verb = stringResource(if (action.live) Res.string.action_if_live_is else Res.string.action_if_live_is_not)
    return "$what $verb"
}

private const val ANY = "ANY"
private const val NOTHING = "NOTHING"

/** What the output can show, as the app names it, and the tab it comes from. */
private val LIVE_CONTENT = listOf(
    "BIBLE" to Tabs.BIBLE,
    "LYRICS" to Tabs.SONGS,
    "PICTURES" to Tabs.PICTURES,
    "PRESENTATION" to Tabs.PRESENTATION,
    "MEDIA" to Tabs.MEDIA,
    "LOWER_THIRD" to Tabs.LOWER_THIRD,
    "ANNOUNCEMENTS" to Tabs.ANNOUNCEMENTS,
    "WEBSITE" to Tabs.WEB,
    "CANVAS" to Tabs.CANVAS,
)
