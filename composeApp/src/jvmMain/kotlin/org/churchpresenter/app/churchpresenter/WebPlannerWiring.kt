package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.server.RemoteApproval
import org.churchpresenter.server.RemoteEventType
import org.churchpresenter.server.remoteAccessDecision
import org.churchpresenter.server.remoteApproval
import org.churchpresenter.settings.calendarFolder
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.allStringResources
import org.jetbrains.compose.resources.getString

/** The strings the web planner page shows: every key with this prefix, prefix and all. */
private const val PLANNER_STRING_PREFIX = "planner_"

/**
 * The web planner's side of the app: its settings handed to the server, its page's words in the
 * app's language, and a browser asking to open it allowed, refused or put to the operator the way
 * a phone is.
 */
@Composable
internal fun MainWindowScope.WebPlannerWiring() {
    with(root) {
        val planner = companionServer.planner
        LaunchedEffect(appSettings) {
            planner.enabled = appSettings.serverSettings.webPlannerEnabled
            planner.bibleFolder = appSettings.bibleSettings.storageDirectory
            // Off the event thread: with no folder chosen, it resolves the app data folder on disk.
            planner.calendarFolder = withContext(Dispatchers.IO) { appSettings.calendarFolder() }
        }

        LaunchedEffect(currentLanguage) {
            planner.strings = withContext(Dispatchers.IO) {
                Res.allStringResources
                    .filterKeys { it.startsWith(PLANNER_STRING_PREFIX) }
                    .mapValues { (_, resource) -> getString(resource) }
            }
        }

        // A device taken off the Allowed list is let in no longer; the page asks again.
        val allowedBefore = remember { HashSet<String>() }
        LaunchedEffect(remoteClientManager.allowedClients) {
            val now = remoteClientManager.allowedClients
            (allowedBefore - now).forEach(planner::forget)
            allowedBefore.clear()
            allowedBefore += now
        }

        LaunchedEffect(Unit) {
            planner.onConnect.collect { pending ->
                val clientId = pending.clientId
                val access = remoteAccessDecision(
                    clientId,
                    remoteClientManager.allowedClients,
                    remoteClientManager.blockedClients,
                    sessionAllowedClients,
                    sessionBlockedClients,
                )
                val label = remoteClientManager.getLabel(clientId).ifBlank { pending.deviceName }
                val allow = {
                    if (remoteClientManager.getLabel(clientId).isBlank() && pending.deviceName.isNotBlank()) {
                        remoteClientManager.setLabel(clientId, pending.deviceName)
                    }
                    pending.decision.complete(true)
                }
                when (
                    val outcome = remoteApproval(
                        access,
                        type = RemoteEventType.PLANNER_CONNECT,
                        title = "",
                        clientId = clientId,
                        clientLabel = label,
                    )
                ) {
                    RemoteApproval.Reject -> pending.decision.complete(false)
                    is RemoteApproval.Approve -> {
                        allow()
                        notifyRemoteActivity(outcome.notification)
                    }
                    is RemoteApproval.Ask -> remoteEventQueue.add(
                        Triple(
                            outcome.event,
                            { allow() },
                            { pending.decision.complete(false) },
                        ),
                    )
                }
            }
        }
    }
}
