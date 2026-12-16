package org.churchpresenter.schedule

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The buttons on each schedule item, each one the operator can turn off from the panel's options
 * menu. Persisted by `name` in `AppSettings.hiddenScheduleRowButtons`, so a name this build does not
 * know simply hides nothing. A hidden button's job is still a key or a gesture away: double-click to
 * go live, drag to reorder, the context menu or Delete to remove.
 */
enum class ScheduleRowButton {
    MOVE_UP, MOVE_DOWN, NOTE, CUE_ACTIONS, REMOVE, GO_LIVE;

    /** The menu's own test tag for this entry. */
    val menuTag: String get() = "schedule_options_row_button_${name.lowercase()}"
}

/** Which item buttons are hidden, and how the options menu turns one on or off. */
@Immutable
data class ScheduleRowButtons(
    val hidden: Set<String> = emptySet(),
    val onToggle: (ScheduleRowButton) -> Unit = {},
) {
    fun shows(button: ScheduleRowButton): Boolean = button.name !in hidden
}

/** Provided by [ScheduleTab] for its rows and its options menu, rather than passed down every layer. */
internal val LocalScheduleRowButtons = staticCompositionLocalOf { ScheduleRowButtons() }
