@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.window.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.churchpresenter.settings.STTSettings
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.stt.SILENT_STT_URL
import org.churchpresenter.stt.STTManager
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/** Captions on startup: what is dialled at launch, and when it puts itself on air. */
class SttStartupWiringTest {

    private val scope = CoroutineScope(SupervisorJob())
    private val root = AppRootState(
        object : ApplicationScope {
            override fun exitApplication() = Unit
        },
        scope,
        secondaryDisplays = { emptyList() },
    )
    private val manager = STTManager()

    @AfterTest
    fun cleanUp() {
        root.sttManager.dispose()
        manager.dispose()
        scope.cancel()
    }

    private fun startingWith(connect: Boolean, goLive: Boolean) {
        root.appSettings = root.appSettings.copy(
            sttSettings = STTSettings(serverUrl = SILENT_STT_URL, connectOnStartup = connect, goLiveOnStartup = goLive),
        )
    }

    private val captionsOnAir get() = root.presenterManager.isLive(Presenting.STT)

    @Test
    fun `only a switched-on setting with a real address is dialled`() {
        assertFalse(shouldConnectSttOnStartup(STTSettings(serverUrl = "http://server:5000")))
        assertTrue(shouldConnectSttOnStartup(STTSettings(serverUrl = "http://server:5000", connectOnStartup = true)))
        assertFalse(shouldConnectSttOnStartup(STTSettings(serverUrl = "", connectOnStartup = true)))
        assertFalse(shouldConnectSttOnStartup(STTSettings(serverUrl = "http://", connectOnStartup = true)))
    }

    @Test
    fun `switched off, nothing is dialled`() = runComposeUiTest {
        startingWith(connect = false, goLive = true)

        setContent { root.SttStartupWiring() }
        waitForIdle()

        assertEquals(0, root.sttManager.requests.value)
    }

    @Test
    fun `connecting alone puts nothing on air`() = runComposeUiTest {
        startingWith(connect = true, goLive = false)
        setContent { root.SttStartupWiring() }
        waitForIdle()
        assertEquals(1, root.sttManager.requests.value)

        runOnIdle { root.sttManager.applyConnected() }
        waitForIdle()

        assertFalse(captionsOnAir)
    }

    @Test
    fun `captions go on air once the connection is up, and stay down once taken down`() = runComposeUiTest {
        startingWith(connect = true, goLive = true)
        setContent { root.SttStartupWiring() }
        waitForIdle()
        assertFalse(captionsOnAir, "not before the server answers")

        runOnIdle { root.sttManager.applyConnected() }
        waitUntil(timeoutMillis = WAIT_MS) { captionsOnAir }

        runOnIdle { root.presenterManager.setPresentingMode(Presenting.NONE) }
        runOnIdle { root.sttManager.applyDisconnected(reason = "ping timeout") }
        runOnIdle { root.sttManager.applyConnected() }
        waitForIdle()

        assertFalse(captionsOnAir)
    }

    @Test
    fun `ticking the boxes while the app runs does nothing until the next start`() = runComposeUiTest {
        startingWith(connect = false, goLive = false)
        setContent { root.SttStartupWiring() }
        waitForIdle()

        runOnIdle { startingWith(connect = true, goLive = true) }
        waitForIdle()

        assertEquals(0, root.sttManager.requests.value)
    }

    /** Starts waiting on a connection just asked for, does [then], and returns the answer. */
    private fun answerAfter(window: Duration = 1.minutes, then: STTManager.() -> Unit): Boolean = runBlocking {
        manager.connect(SILENT_STT_URL)
        val answer = async(start = CoroutineStart.UNDISPATCHED) { manager.awaitOwnConnection(window) }
        manager.then()
        Snapshot.sendApplyNotifications()
        answer.await()
    }

    @Test
    fun `the connection coming up is waited for`() {
        assertTrue(answerAfter { applyConnected() })
    }

    @Test
    fun `a disconnect by hand ends the wait`() {
        assertFalse(answerAfter { disconnect() })
    }

    @Test
    fun `a connection made by hand is the operator's`() {
        assertFalse(
            answerAfter {
                disconnect()
                connect(SILENT_STT_URL)
                applyConnected()
            },
        )
    }

    @Test
    fun `a server that does not answer in time is given up on`() {
        assertFalse(answerAfter(window = 1.milliseconds) {})
    }

    private companion object {
        const val WAIT_MS = 5_000L
    }
}
