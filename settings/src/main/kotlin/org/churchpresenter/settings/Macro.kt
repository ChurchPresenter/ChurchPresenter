package org.churchpresenter.settings

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.churchpresenter.showcontrol.Action

/**
 * A named list of show-control actions an operator runs in one go (`docs/SHOW_CONTROL.md`,
 * Macros), from a button, a key, the HTTP/WebSocket API or another macro. [name] is what
 * `Action.RunMacro` and the API call it by; [actions] run in order.
 */
@Serializable
data class Macro(
    val id: String,
    val name: String,
    val actions: List<Action> = emptyList(),
    /** The Material icon its key shows, by name (`Church`, `MusicNote`), or blank for none. */
    val icon: String = "",
    /** Its icon's color, `#RRGGBB`, or blank for the one its place in the list gives it. */
    val color: String = "",
    /** Its key's background, `#RRGGBB`, or blank for the theme's own key. */
    val background: String = "",
    /** The Run Macro key slot (1 to [MACRO_KEY_SLOTS]) that runs it, or 0 for none. */
    val keySlot: Int = 0,
    /** Whether it has a key in the Macros deck. */
    val showInDeck: Boolean = true,
    /** Whether running it asks the operator first. */
    val askBeforeRun: Boolean = false,
    /** Whether a run is refused while one is still going, rather than starting it over. */
    val runOnce: Boolean = false,
    // Not built yet -- see the Macro Builder design:
    // val stopOnFailure: Boolean = true,
    // val logRuns: Boolean = false,
    // val trigger: MacroTrigger (time of day, an event) = button and hotkey,
)

/** The colors a macro is offered first, and the one its place in the list gives it when it has none. */
val MACRO_COLORS: List<String> = listOf(
    "#5B8DEF",
    "#A77BF3",
    "#2FB59D",
    "#3FA679",
    "#E2A53B",
    "#D96A8A",
    "#47B3C9",
    "#EF5350",
)

/** This macro's color, `#RRGGBB`: its own, or the one its place [index] in the list gives it. */
fun Macro.colorHex(index: Int): String = color.ifBlank { MACRO_COLORS[index.mod(MACRO_COLORS.size)] }

/** How many Run Macro keys there are. */
const val MACRO_KEY_SLOTS = 12

/**
 * The macro the Run Macro key [slot] (from 1) runs: the one set to that slot, or -- while no macro
 * has a slot of its own, as in settings saved before slots existed -- the one in that place in the list.
 */
fun List<Macro>.forKeySlot(slot: Int): Macro? =
    if (any { it.keySlot > 0 }) firstOrNull { it.keySlot == slot } else getOrNull(slot - 1)

/** The macro [wanted] names, by id or by name in any case, or null for one there is none of. */
fun List<Macro>.macroNamed(wanted: String): Macro? =
    firstOrNull { it.id == wanted } ?: firstOrNull { it.name.equals(wanted.trim(), ignoreCase = true) }

private val macroFileJson = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = false
}

/** [macros] as a macros file: the JSON the Macro Builder exports and imports. */
fun macrosToJson(macros: List<Macro>): String =
    macroFileJson.encodeToString(ListSerializer(Macro.serializer()), macros)

/** The macros in [text], a macros file, or null when it is not one. */
fun macrosFromJson(text: String): List<Macro>? =
    runCatching { macroFileJson.decodeFromString(ListSerializer(Macro.serializer()), text) }.getOrNull()
