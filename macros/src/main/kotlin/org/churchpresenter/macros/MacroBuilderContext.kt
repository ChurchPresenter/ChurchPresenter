package org.churchpresenter.macros

import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.Macro
import org.churchpresenter.sharedui.utils.ShortcutMap

/** What the Macro Builder needs from the app besides the macros: the schedule, the keys, the server and a run. */
class MacroBuilderContext(
    val rows: List<ScheduleItem>,
    val shortcuts: ShortcutMap,
    /** The companion server's address, for the Companion hint; blank when it is off. */
    val serverUrl: String,
    val running: MacroRunStatus?,
    val onRun: (Macro) -> Unit,
    /** Opens Keyboard Shortcuts, or null where it cannot be opened from here. */
    val onOpenShortcuts: (() -> Unit)? = null,
    /** Opens the MIDI & OSC setup, or null when there is none. */
    val onOpenControl: (() -> Unit)? = null,
)
