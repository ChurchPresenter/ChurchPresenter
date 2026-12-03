@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.schedule

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.serialization.json.Json
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.showcontrol.ActionSerializer
import kotlin.test.Test
import kotlin.test.assertEquals

class RowActionFieldsRecomposeTest {

    private val song = ScheduleItem.SongItem("s1", 1, "Amazing Grace", "Hymns", "Hymns::1")

    private val choices = ActionChoices(
        scenes = listOf("Intro"),
        profiles = listOf("Main"),
        macros = listOf("Lights"),
        bibles = listOf(BibleChoice("kjv.spb", "KJV")),
        songbooks = listOf("Hymns"),
        songLanguages = listOf("English"),
    )

    private val samples: List<Action> = ActionKind.entries.map { newAction(it, choices, listOf(song)) } + listOf(
        Action.HttpRequest("http://x", "POST"), Action.AddToSchedule("file"), Action.AddToSchedule("web"),
        Action.AddToSchedule("label"), Action.SelectRow("s1"), Action.ShowScene("Typed"),
    )

    /** An equal action that is not the same object, as a file read back gives. */
    private fun twin(action: Action): Action =
        Json.decodeFromString(ActionSerializer, Json.encodeToString(ActionSerializer, action))

    @Test
    fun `every step's fields redraw for a new callback, an equal step and new choices`() = runComposeUiTest {
        var actions by mutableStateOf(samples)
        var onChange by mutableStateOf<(Action) -> Unit>({})
        var offered by mutableStateOf(choices)
        var rows by mutableStateOf(listOf<ScheduleItem>(song))
        setContent {
            MaterialTheme {
                Column {
                    actions.forEach { RowActionFields(it, offered, rows, onChange) }
                }
            }
        }
        waitForIdle()
        onChange = { }
        waitForIdle()
        actions = samples.map(::twin)
        waitForIdle()
        offered = choices.copy(scenes = listOf("Intro", "Outro"))
        rows = listOf(song, song.copy(id = "s2"))
        waitForIdle()
        assertEquals(samples, actions)
    }
}
