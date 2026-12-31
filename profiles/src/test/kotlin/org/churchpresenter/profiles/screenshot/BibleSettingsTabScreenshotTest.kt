@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.profiles.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.unit.dp
import org.churchpresenter.profiles.BibleSettingsTab
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.sharedui.screenshot.captureComponent
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test

class BibleSettingsTabScreenshotTest {

    private val folder: File = Files.createTempDirectory("cp-bible-settings-shot").toFile()

    @AfterTest
    fun cleanUp() {
        folder.deleteRecursively()
    }

    private fun shoot(name: String, bible: BibleSettings) = captureComponent(
        SECTION,
        name,
        drive = {
            waitUntil(timeoutMillis = SCAN_TIMEOUT_MS) {
                onAllNodesWithText("Scanning folder…").fetchSemanticsNodes().isEmpty()
            }
        },
    ) {
        Box(Modifier.size(460.dp, 420.dp)) {
            BibleSettingsTab(
                settings = AppSettings(bibleSettings = bible.copy(storageDirectory = folder.absolutePath)),
                onSettingsChange = {},
            )
        }
    }

    @Test
    fun `bracketed words in italics`() = shoot("italic_brackets_on", BibleSettings(italicBrackets = true))

    @Test
    fun `brackets as written`() = shoot("italic_brackets_off", BibleSettings())

    private companion object {
        const val SECTION = "bibleSettingsTab"
        const val SCAN_TIMEOUT_MS = 10_000L
    }
}
