@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.serverui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.server.CompanionServer
import kotlin.test.Test
import kotlin.test.assertEquals

/** The web planner's switch, its address and its QR code. */
class WebPlannerSectionTest {

    @Test
    fun `the switch saves, and is applied to the server`() {
        val server = CompanionServer(shutdownGraceMs = 0)
        serverTab(server = server) { get, _ ->
            assertEquals(false, get().serverSettings.webPlannerEnabled)

            serverSwitch(Switch.WEB_PLANNER).performScrollTo().performClick()
            waitForIdle()

            assertEquals(true, get().serverSettings.webPlannerEnabled)
            assertEquals(true, server.planner.enabled)
        }
    }

    private val on = serverSettings { copy(webPlannerEnabled = true) }

    @Test
    fun `no address is offered while the server is stopped`() = runComposeUiTest {
        setContent { MaterialTheme { Column { WebPlannerSection(on, {}, "", {}) } } }

        onNodeWithText("Copy").assertDoesNotExist()
    }

    @Test
    fun `while it runs the planner's address is shown and copied`() = runComposeUiTest {
        var copied = ""
        setContent { MaterialTheme { Column { WebPlannerSection(on, {}, "http://studio-pc:8765", { copied = it }) } } }

        onNodeWithText("http://studio-pc:8765/planner").assertIsDisplayed()
        onNodeWithText("Copy").performClick()

        assertEquals("http://studio-pc:8765/planner", copied)
    }

    @Test
    fun `the QR button opens the code for the planner, until it is closed`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                Column {
                    WebPlannerSection(on, {}, "http://studio-pc:8765", {}) { url, dismiss ->
                        TextButton(onClick = dismiss) { Text("code for $url") }
                    }
                }
            }
        }
        val code = "code for http://studio-pc:8765/planner"

        onNodeWithText("QR").performClick()
        onNodeWithText(code).performClick()

        onNodeWithText(code).assertDoesNotExist()
    }
}
