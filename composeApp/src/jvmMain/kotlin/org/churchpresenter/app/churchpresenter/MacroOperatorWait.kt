package org.churchpresenter.app.churchpresenter

import kotlinx.coroutines.CompletableDeferred

/**
 * Waits for the operator to press Continue, showing them [prompt] in the Macros strip. A second step
 * waiting takes the place of the first; a stopped run takes its prompt away.
 */
internal suspend fun AppRootState.awaitOperator(prompt: String) {
    val gate = CompletableDeferred<Unit>()
    macroContinue?.cancel()
    macroContinue = gate
    macroWaitingFor = prompt
    try {
        gate.await()
    } finally {
        if (macroContinue === gate) {
            macroContinue = null
            macroWaitingFor = null
        }
    }
}

/** Lets the step waiting for the operator run on. */
internal fun AppRootState.continueMacro() {
    macroContinue?.complete(Unit)
}
