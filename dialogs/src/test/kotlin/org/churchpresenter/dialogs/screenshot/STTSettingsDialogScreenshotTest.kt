@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.dialogs.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.unit.dp
import org.churchpresenter.dialogs.STTSettingsDialogContent
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.STTSettings
import org.churchpresenter.sharedui.screenshot.captureComponent
import kotlin.test.Test

/** The caption settings window: captions on startup, the tab's own view and scripture detection. */
class STTSettingsDialogScreenshotTest {

    @Test
    fun `nothing happens on startup`() = shoot("default", STTSettings())

    @Test
    fun `connecting on startup offers going on air`() =
        shoot("connectOnStartup", STTSettings(connectOnStartup = true))

    @Test
    fun `connecting and going on air`() =
        shoot("goLiveOnStartup", STTSettings(connectOnStartup = true, goLiveOnStartup = true))

    private fun shoot(name: String, stt: STTSettings) {
        captureComponent(
            SECTION,
            name,
            drive = { waitUntilAtLeastOneExists(hasText("Close"), timeoutMillis = RESOURCE_TIMEOUT_MS) },
        ) {
            Box(Modifier.size(480.dp, 520.dp)) {
                STTSettingsDialogContent(AppSettings(sttSettings = stt), {}, {})
            }
        }
    }

    private companion object {
        const val SECTION = "sttSettingsDialog"
        const val RESOURCE_TIMEOUT_MS = 5_000L
    }
}
