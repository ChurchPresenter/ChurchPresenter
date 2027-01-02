@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.churchpresenter.calendar.PresetStore
import org.churchpresenter.settings.AnnouncementsSettings
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.models.Tabs
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Saving a tab's content as a calendar preset from the main screen: the sheet the screen opens
 * itself, what OK writes to the calendar folder, that Cancel writes nothing, and that a folder which
 * cannot be written to keeps the sheet open with the reason.
 */
class MainDesktopSavePresetTest : MainDesktopComposeHarness() {

    private fun calendar() = File(dir, "calendar").apply { mkdirs() }

    private fun announcing(folder: File = calendar()): AppSettings = showingOnly(Tabs.ANNOUNCEMENTS).copy(
        calendarStorageDirectory = folder.absolutePath,
        announcementsSettings = AnnouncementsSettings(text = "Welcome to church"),
    )

    private fun ComposeUiTest.openSaveSheet() {
        onAllNodesWithContentDescription("Save preset")[0].performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.awaitSheetClosed() =
        waitUntil(timeoutMillis = WAIT_MS) { onAllNodes(hasText("Cancel")).fetchSemanticsNodes().isEmpty() }

    @Test
    fun `OK saves the announcement as a preset, and a second save knows the name`() = root(announcing()) {
        openSaveSheet()
        onNodeWithText("OK").performClick()
        awaitSheetClosed()
        assertEquals(1, PresetStore(calendar()).load().presets.size)

        openSaveSheet()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        onNodeWithText("Cancel").assertDoesNotExist()
        assertEquals(1, PresetStore(calendar()).load().presets.size, "Cancel adds nothing")
    }

    @Test
    fun `a folder that cannot be written to keeps the sheet open, and OK works once it can`() {
        val blocker = File(dir, "not-a-folder").apply { writeText("") }
        val folder = File(blocker, "calendar")
        root(announcing(folder)) {
            openSaveSheet()
            onNodeWithText("OK").performClick()
            val reason = hasText("The preset could not be saved in ${folder.path}.", substring = true)
            waitUntil(timeoutMillis = WAIT_MS) { onAllNodes(reason).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Cancel").assertExists()

            blocker.delete()
            onNodeWithText("OK").performClick()
            awaitSheetClosed()
            assertEquals(1, PresetStore(folder).load().presets.size)
        }
    }

    private companion object {
        const val WAIT_MS = 5_000L
    }
}
