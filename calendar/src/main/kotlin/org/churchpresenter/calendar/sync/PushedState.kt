package org.churchpresenter.calendar.sync

import kotlinx.serialization.Serializable
import java.io.File

/**
 * What this desktop last pushed with `PUT /state`: the instance it went to, a hash of the unsealed
 * picture, and when. The boxes themselves cannot tell two pushes apart -- every seal takes a fresh
 * nonce -- so this is what lets [SyncCoordinator] see that nothing changed.
 */
@Serializable
data class PushedState(val instanceId: String = "", val hash: String = "", val at: String = "")

/** `state-sync-<instance>.json` beside `calendar.json`: what keeps an idle round from rewriting the relay. */
class PushedStateStore(folder: File) {
    private val memory = SyncMemory(folder, "state-sync", PushedState.serializer(), PushedState::instanceId)

    internal fun file(instanceId: String): File = memory.file(instanceId)

    /** What was last pushed to [instanceId]; null when nothing is remembered. */
    fun load(instanceId: String): PushedState? = memory.load(instanceId)

    fun save(state: PushedState) = memory.save(state)
}
