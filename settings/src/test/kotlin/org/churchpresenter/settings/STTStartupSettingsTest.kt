package org.churchpresenter.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Captions on startup: off until asked for, one per install, and read back as written. */
class STTStartupSettingsTest {

    @Test
    fun `an older document starts nothing`() {
        val read = settingsJson.decodeFromString(STTSettings.serializer(), """{"serverUrl":"http://x"}""")
        assertFalse(read.connectOnStartup)
        assertFalse(read.goLiveOnStartup)
    }

    @Test
    fun `both switches read back as written`() {
        val ours = STTSettings(connectOnStartup = true, goLiveOnStartup = true)
        val text = settingsJson.encodeToString(STTSettings.serializer(), ours)
        assertEquals(ours, settingsJson.decodeFromString(STTSettings.serializer(), text))
    }

    @Test
    fun `the install's switches hold whatever a profile carries`() {
        val global = AppSettings(sttSettings = STTSettings(connectOnStartup = true, goLiveOnStartup = true))

        val resolved = global.resolvedFor(OutputProfile(sttSettings = STTSettings())).sttSettings

        assertTrue(resolved.connectOnStartup)
        assertTrue(resolved.goLiveOnStartup)
    }
}
