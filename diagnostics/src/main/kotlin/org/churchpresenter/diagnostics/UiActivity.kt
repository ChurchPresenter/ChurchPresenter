package org.churchpresenter.diagnostics

import java.awt.AWTEvent
import java.awt.KeyboardFocusManager
import java.awt.Toolkit
import java.awt.event.AWTEventListener
import java.awt.event.MouseEvent

/**
 * What the person did just before a stall, so a stall with none of the app's code on its stack still
 * says what set it off: the last few things done ([note]: a dialog opened, a tab chosen, a drag
 * started, an output shown), whether the mouse was held or dragging (a column or panel being
 * resized), and which window was active. [UiStallReporter] adds it to each stall it sends
 * ([stallTags], [stallExtras]); each [note] is also a breadcrumb.
 *
 * Mouse events reach it on the event thread, before the stall; a stall is described once it is
 * over, on the event thread too, before the events queued behind it are dispatched, so the mouse
 * state is the one the stall began with.
 */
class UiActivity(
    private val clock: () -> Long = System::currentTimeMillis,
    private val crumb: (String) -> Unit = { CrashReporter.breadcrumb(it, category = CATEGORY) },
    private val activeWindow: () -> String? = ::activeWindowName,
) {
    private val recent = ArrayDeque<Action>()

    @Volatile private var pressedAt = NONE

    @Volatile private var draggedAt = NONE

    /** Hands every mouse press, drag and release to [pointer]. */
    val listener = AWTEventListener { event -> (event as? MouseEvent)?.let { pointer(it.id) } }

    /** The person did [what] to [name]: `dialog` and the code that opened it, `tab` and its name, … */
    @Synchronized
    fun note(what: String, name: String) {
        val label = "$what:$name"
        recent.addLast(Action(label, clock()))
        if (recent.size > KEEP) recent.removeFirst()
        crumb(label)
    }

    /** A mouse event's id: pressed, dragged or released. */
    fun pointer(id: Int) {
        when (id) {
            MouseEvent.MOUSE_PRESSED -> {
                pressedAt = clock()
                draggedAt = NONE
            }
            MouseEvent.MOUSE_DRAGGED -> draggedAt = clock()
            MouseEvent.MOUSE_RELEASED -> pressedAt = NONE
        }
    }

    /**
     * The tags for a stall that began at [startedAt]: what the mouse was doing (`stall.input`), the
     * last thing done in the [AFTER_MS] before it (`stall.after`), and the active window
     * (`stall.window`).
     */
    @Synchronized
    fun stallTags(startedAt: Long): Map<String, String> = buildMap {
        put("stall.input", input(startedAt))
        lastBefore(startedAt)?.let { put("stall.after", it.label) }
        activeWindow()?.let { put("stall.window", it) }
    }

    /** How long before [startedAt] the last thing was done, and the last few with how long before. */
    @Synchronized
    fun stallExtras(startedAt: Long): Map<String, String> = buildMap {
        lastBefore(startedAt)?.let { put("stall.after.ms", (startedAt - it.at).coerceAtLeast(0).toString()) }
        if (recent.isNotEmpty()) {
            put("stall.recent", recent.joinToString(", ") { "${it.label} ${startedAt - it.at}ms before" })
        }
    }

    private fun input(startedAt: Long): String = when {
        pressedAt == NONE -> INPUT_NONE
        draggedAt != NONE && startedAt - draggedAt <= DRAG_RECENT_MS -> INPUT_DRAGGING
        else -> INPUT_PRESSED
    }

    private fun lastBefore(startedAt: Long): Action? = recent.lastOrNull()?.takeIf { startedAt - it.at <= AFTER_MS }

    private class Action(val label: String, val at: Long)

    companion object {
        /** The trail the app writes and its stall reporter reads. */
        val shared = UiActivity()

        /** The breadcrumb category of a [note]. */
        const val CATEGORY = "ui"

        /** The name the main window goes by in `stall.window`. */
        const val MAIN_WINDOW = "main"

        /** The name an output window goes by in `stall.window`. */
        const val OUTPUT_WINDOW = "output"

        /** How long before a stall the last thing done still counts as what set it off. */
        const val AFTER_MS = 5_000L

        /** How recently the mouse must have moved while held for the stall to count as during a drag. */
        const val DRAG_RECENT_MS = 1_000L

        const val INPUT_NONE = "none"
        const val INPUT_PRESSED = "pressed"
        const val INPUT_DRAGGING = "dragging"

        private const val KEEP = 5
        private const val NONE = -1L

        /** Starts listening to the mouse for [shared]. */
        fun install(toolkit: Toolkit = Toolkit.getDefaultToolkit()) {
            toolkit.addAWTEventListener(
                shared.listener,
                AWTEvent.MOUSE_EVENT_MASK or AWTEvent.MOUSE_MOTION_EVENT_MASK,
            )
        }

        /**
         * The first frame past [skipping]'s on the calling thread's stack, by its [groupName]: the code
         * that called into [skipping]. "unknown" when there is none.
         */
        fun callerOf(skipping: String): String = StackWalker.getInstance().walk { frames ->
            frames.dropWhile { it.className != skipping }
                .dropWhile { it.className == skipping }
                .findFirst()
                .map { it.toStackTraceElement().groupName }
                .orElse(UNKNOWN_CALLER)
        }

        /** What `callerOf` says when [skipping] is not on the stack. */
        const val UNKNOWN_CALLER = "unknown"
    }
}

/**
 * The active window's name, with AWT's own numbered names (`frame0`, `dialog3`) kept to their kind
 * so they do not split one window into many values.
 */
internal fun activeWindowName(): String? =
    KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow?.name?.let(::windowKind)

internal fun windowKind(name: String): String =
    if (AWT_DEFAULT_NAME.matches(name)) name.trimEnd { it.isDigit() } else name

private val AWT_DEFAULT_NAME = Regex("(frame|dialog|win)\\d+")
