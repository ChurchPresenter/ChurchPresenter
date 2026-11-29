package org.churchpresenter.app.churchpresenter

import org.churchpresenter.settings.STT_GLOBAL_KEYS
import org.churchpresenter.settings.STTSettings
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SttStartupLogicTest {
    private val on =
        STTSettings(serverUrl = "https://captions.example/feed", connectOnStartup = true, goLiveOnStartup = true)

    private fun live(stt: STTSettings = on, connected: Boolean = true, onAir: Boolean = false, done: Boolean = false) =
        shouldGoLiveOnStartup(stt, connected = connected, captionsLive = onAir, alreadyDone = done)

    @Test
    fun `connects on startup only when switched on and addressed`() {
        assertTrue(shouldConnectSttOnStartup(on))
        assertFalse(shouldConnectSttOnStartup(on.copy(connectOnStartup = false)))
        assertFalse(shouldConnectSttOnStartup(on.copy(serverUrl = "")))
        assertFalse(shouldConnectSttOnStartup(on.copy(serverUrl = "http://")))
        assertFalse(shouldConnectSttOnStartup(STTSettings()), "off by default: an upgrade changes nothing")
    }

    @Test
    fun `goes live once, after the startup connection is up`() {
        assertTrue(live())
        assertFalse(live(connected = false), "not before it connects")
        assertFalse(live(onAir = true), "not when already on air")
        assertFalse(live(done = true), "a reconnect never overrules the operator")
        assertFalse(live(stt = on.copy(goLiveOnStartup = false)))
        assertFalse(live(stt = on.copy(connectOnStartup = false)), "go live needs connect on startup")
    }

    @Test
    fun `both switches are install-wide, so saving settings keeps them`() {
        assertTrue("connectOnStartup" in STT_GLOBAL_KEYS && "goLiveOnStartup" in STT_GLOBAL_KEYS)
    }
}
