package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.churchpresenter.liveoutput.shouldShowPresenterWindowFor
import org.churchpresenter.settings.STTSettings
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.stt.STTManager

/** How long after launch captions may still put themselves on air. Later, a service may be under way. */
private val GO_LIVE_WINDOW = 5.minutes

/**
 * Captions on startup: connects to the captions server when
 * [STTSettings.connectOnStartup] is on, and with [STTSettings.goLiveOnStartup] puts captions on air
 * once that connection is up. Read at launch alone, so ticking either box does nothing until the
 * next start.
 */
@Composable
internal fun AppRootState.SttStartupWiring() {
    LaunchedEffect(Unit) {
        val stt = appSettings.sttSettings
        if (!shouldConnectSttOnStartup(stt)) return@LaunchedEffect
        sttManager.connect(stt.serverUrl)
        if (!stt.goLiveOnStartup || !sttManager.awaitOwnConnection(GO_LIVE_WINDOW)) return@LaunchedEffect
        if (!presenterManager.isLive(Presenting.STT)) {
            presenterManager.previewBus.present(Presenting.STT)
            if (shouldShowPresenterWindowFor(Presenting.STT)) presenterManager.setShowPresenterWindow(true)
        }
    }
}

/** Whether to dial at launch: switched on, and an address that is more than a scheme. */
internal fun shouldConnectSttOnStartup(stt: STTSettings): Boolean =
    stt.connectOnStartup && stt.serverUrl.substringAfter("://").isNotBlank()

/**
 * Waits for the connection just asked for to come up. False once [window] has passed, or as soon as
 * anyone connects or disconnects by hand: from then on captions are the operator's.
 */
internal suspend fun STTManager.awaitOwnConnection(window: Duration): Boolean {
    val own = requests.value
    return withTimeoutOrNull(window) {
        snapshotFlow { connected.value to (requests.value == own) }
            .first { (up, untouched) -> up || !untouched }
            .let { (up, untouched) -> up && untouched }
    } == true
}
