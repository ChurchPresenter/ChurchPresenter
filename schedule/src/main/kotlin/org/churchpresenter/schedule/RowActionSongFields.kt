package org.churchpresenter.schedule

import androidx.compose.runtime.Composable
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_field_all_songbooks
import org.churchpresenter.strings.generated.resources.action_field_bible_none
import org.churchpresenter.strings.generated.resources.action_field_language_n
import org.churchpresenter.strings.generated.resources.action_field_songbook
import org.jetbrains.compose.resources.stringResource

/**
 * The language order a Set song language order step sets: a picker per place, in order, and one more
 * to add a language. Picking None takes a place out; picking one already set moves it here.
 */
@Composable
internal fun SongLanguageOrderFields(
    action: Action.SongLanguageOrder,
    names: List<String>,
    onChange: (Action) -> Unit,
) {
    val order = action.languages.map { it.toString() }
    val places = if (order.size < names.size) order + "" else order
    val none = "" to stringResource(Res.string.action_field_bible_none)
    val options = listOf(none) + names.mapIndexed { slot, name -> slot.toString() to name }
    places.forEachIndexed { index, slot ->
        Picker(stringResource(Res.string.action_field_language_n, index + 1), slot, options) { picked ->
            onChange(action.copy(languages = placedAt(order, index, picked).map { it.toInt() }))
        }
    }
}

/** The songbook a Filter songbook step shows, or All songbooks. */
@Composable
internal fun SongbookPicker(action: Action.FilterSongbook, songbooks: List<String>, onChange: (Action) -> Unit) {
    val all = "" to stringResource(Res.string.action_field_all_songbooks)
    Picker(
        stringResource(Res.string.action_field_songbook),
        action.songbook,
        listOf(all) + songbooks.map { it to it },
    ) { onChange(action.copy(songbook = it)) }
}
