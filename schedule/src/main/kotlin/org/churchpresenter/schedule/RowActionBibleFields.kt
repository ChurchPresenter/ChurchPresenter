package org.churchpresenter.schedule

import androidx.compose.runtime.Composable
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_field_bible_n
import org.churchpresenter.strings.generated.resources.action_field_bible_none
import org.jetbrains.compose.resources.stringResource

/**
 * The Bible stack a Set Bible order step sets: a picker per place, in order, and one more after them
 * to add a translation. Picking None takes a place out; picking one already set moves it here.
 */
@Composable
internal fun BibleOrderFields(action: Action.BibleOrder, bibles: List<BibleChoice>, onChange: (Action) -> Unit) {
    val order = action.translations
    val places = if (order.size < Constants.MAX_BIBLE_TRANSLATIONS) order + "" else order
    places.forEachIndexed { index, fileName ->
        BiblePicker(
            stringResource(Res.string.action_field_bible_n, index + 1),
            fileName,
            bibles,
        ) { picked -> onChange(action.copy(translations = placedAt(order, index, picked))) }
    }
}

/** [order] with [picked] at [index] -- taken from where else it was -- or that place taken out for blank. */
internal fun placedAt(order: List<String>, index: Int, picked: String): List<String> {
    val without = order.toMutableList().also { if (index < it.size) it.removeAt(index) }
    if (picked.isBlank()) return without
    without.remove(picked)
    without.add(index.coerceAtMost(without.size), picked)
    return without
}

/** A dropdown of None, then the Bibles the app has, by name. */
@Composable
private fun BiblePicker(label: String, value: String, bibles: List<BibleChoice>, onPick: (String) -> Unit) {
    val none = "" to stringResource(Res.string.action_field_bible_none)
    Picker(label, value, listOf(none) + bibles.map { it.fileName to it.name }, onPick = onPick)
}
