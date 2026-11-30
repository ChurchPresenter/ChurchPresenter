@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.serverui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.server.CompanionServer
import org.churchpresenter.server.ServerAddress
import org.churchpresenter.server.serverAddresses
import kotlin.test.Test
import kotlin.test.assertEquals

/** The schedule view page's switch, address and QR, and choosing which address the server shows. */
class ScheduleViewSectionTest {

    @Test
    fun `the switch saves, and is applied to the server`() {
        val server = CompanionServer(shutdownGraceMs = 0)
        serverTab(server = server) { get, _ ->
            assertEquals(false, get().serverSettings.scheduleViewEnabled)

            serverSwitch(Switch.SCHEDULE_VIEW).performScrollTo().performClick()
            waitForIdle()

            assertEquals(true, get().serverSettings.scheduleViewEnabled)
            assertEquals(true, server.scheduleViewEnabled)
        }
    }

    private val on = serverSettings { copy(scheduleViewEnabled = true) }

    @Test
    fun `no address is offered while the server is stopped`() = runComposeUiTest {
        setContent { MaterialTheme { Column { ScheduleViewSection(on, {}, "", {}) } } }

        onNodeWithContentDescription("Copy the schedule page address").assertDoesNotExist()
    }

    @Test
    fun `while it runs the page's address is shown and copied`() = runComposeUiTest {
        var copied = ""
        setContent {
            MaterialTheme { Column { ScheduleViewSection(on, {}, "http://studio-pc:8765", { copied = it }) } }
        }

        onNodeWithText("http://studio-pc:8765/schedule/view").assertIsDisplayed()
        onNodeWithContentDescription("Copy the schedule page address").performClick()

        assertEquals("http://studio-pc:8765/schedule/view", copied)
    }

    @Test
    fun `the QR button opens the code for the page, until it is closed`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                Column {
                    ScheduleViewSection(on, {}, "http://studio-pc:8765", {}) { url, dismiss ->
                        TextButton(onClick = dismiss) { Text("code for $url") }
                    }
                }
            }
        }
        val code = "code for http://studio-pc:8765/schedule/view"
        onNodeWithText(code).assertDoesNotExist()

        onNodeWithContentDescription("Show the schedule page QR code").performClick()
        onNodeWithText(code).performClick()

        onNodeWithText(code).assertDoesNotExist()
    }

    @Test
    fun `the QR dialog shows the address and closes`() = runComposeUiTest {
        var closed = 0
        setContent {
            MaterialTheme { ScheduleViewQrContent("http://studio-pc:8765/schedule/view") { closed++ } }
        }

        onNodeWithText("http://studio-pc:8765/schedule/view").assertIsDisplayed()
        onNodeWithText("Close").performClick()

        assertEquals(1, closed)
    }

    private val addresses = listOf(
        ServerAddress("en0", "192.168.5.5", isAutomatic = true),
        ServerAddress("utun3", "100.64.0.2", isAutomatic = false),
    )

    @Test
    fun `the next address is picked in turn, the automatic one as a blank override`() {
        assertEquals("100.64.0.2", nextHostOverride(addresses, "192.168.5.5"))
        assertEquals("", nextHostOverride(addresses, "100.64.0.2"))
        assertEquals("", nextHostOverride(addresses, "typed-by-hand"))
    }

    private fun urlRow(
        url: String,
        offered: List<ServerAddress>,
        block: ComposeUiTest.(picked: () -> List<String>) -> Unit,
    ) = runComposeUiTest {
        val picked = mutableListOf<String>()
        setContent { MaterialTheme { ServerUrlRow(url, {}, null, offered) { picked += it } } }
        block { picked }
    }

    @Test
    fun `the Server URL names its network and offers the next address`() =
        urlRow("http://192.168.5.5:8765", addresses) { picked ->
            onNodeWithText("Network: en0").assertIsDisplayed()

            onNodeWithContentDescription("Show the next network address").performClick()

            assertEquals(listOf("100.64.0.2"), picked())
        }

    @Test
    fun `with one address there is nothing to switch to, and a typed host names no network`() =
        urlRow("http://studio-pc:8765", addresses.take(1)) { _ ->
            onNodeWithContentDescription("Show the next network address").assertDoesNotExist()
            onNodeWithText("Network:", substring = true).assertDoesNotExist()
        }

    @Test
    fun `asked for, this computer's addresses are read`() = runComposeUiTest {
        var read: List<ServerAddress> = emptyList()
        setContent { read = rememberServerAddresses(enabled = true, serverUrl = "http://x:1") }
        val here = serverAddresses()

        waitUntil(timeoutMillis = 5_000) { read == here }
    }

    @Test
    fun `addresses are read only when asked for`() = runComposeUiTest {
        var off: List<ServerAddress>? = null
        setContent { off = rememberServerAddresses(enabled = false, serverUrl = "http://x:1") }
        waitForIdle()

        assertEquals(emptyList(), off)
    }
}
