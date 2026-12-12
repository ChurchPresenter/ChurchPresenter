package org.churchpresenter.server

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * A browser asking to open the web planner; [decision] is the operator's answer, true to let it in.
 * [deviceName] is what the browser called itself, shown in the prompt.
 */
data class PendingPlannerConnect(
    val clientId: String,
    val deviceName: String,
    val decision: CompletableDeferred<Boolean> = CompletableDeferred(),
)

/**
 * The web planner's state on the server, all of it set by the app: whether it answers, where the
 * calendar and the Bibles are, and the page's words in the app's language.
 *
 * A browser is let in the way a phone is: the API key when it is on, then the operator approves its
 * device id once ([onConnect]). The approval lasts while the app runs; a device on the Allowed list
 * is approved again without a prompt the next time the page connects, so the page remembers its
 * device id and the operator is asked only once.
 */
class WebPlanner {
    /** Whether `/planner` and `/api/planner/` answer; the app's setting. */
    @Volatile var enabled: Boolean = false

    /** The folder `calendar.json` and `presets.json` are in, or null before the app has said. */
    @Volatile var calendarFolder: File? = null
        set(value) {
            if (value != field) calendarStore = null
            field = value
        }

    /** The Bible folder whose every translation the planner can read. */
    @Volatile var bibleFolder: String = ""

    /** The page's words, key to text, in the app's UI language. */
    @Volatile var strings: Map<String, String> = emptyMap()

    /** Emitted when a browser connects; the app answers it the way it answers a phone. */
    val onConnect = MutableSharedFlow<PendingPlannerConnect>(
        extraBufferCapacity = MAX_PENDING_CONNECTS,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** The device ids let in since the app started. */
    private val approved: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Device ids with a prompt open, so one browser cannot raise a pile of them. */
    internal val pending: MutableSet<String> = ConcurrentHashMap.newKeySet()

    internal val library = PlannerLibrary { bibleFolder }

    @Volatile private var calendarStore: PlannerCalendar? = null

    /** The calendar in [calendarFolder], or null before the app has set it. */
    internal fun calendar(): PlannerCalendar? = calendarStore ?: calendarFolder?.let { folder ->
        PlannerCalendar(folder).also { calendarStore = it }
    }

    /** Lets device [clientId] in until the app stops or it is forgotten: the operator allowed it. */
    fun admit(clientId: String) {
        approved += clientId
    }

    /** Whether device [clientId] has been let in. */
    fun isAdmitted(clientId: String): Boolean = clientId in approved

    /** Forgets device [clientId]: the operator removed or blocked it. */
    fun forget(clientId: String) {
        approved.remove(clientId)
    }

    internal companion object {
        const val MAX_PENDING_CONNECTS = 5
    }
}
