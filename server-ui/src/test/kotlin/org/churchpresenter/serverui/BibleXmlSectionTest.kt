@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.serverui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.server.CompanionServer
import kotlin.test.Test
import kotlin.test.assertEquals

class BibleXmlSectionTest {

    private val on = serverSettings { copy(bibleXmlEnabled = true) }

    @Test
    fun `the switch saves, and is applied to the server`() {
        val server = CompanionServer(shutdownGraceMs = 0)
        serverTab(server = server) { get, _ ->
            assertEquals(false, get().serverSettings.bibleXmlEnabled)

            serverSwitch(Switch.BIBLE_XML).performScrollTo().performClick()
            waitForIdle()

            assertEquals(true, get().serverSettings.bibleXmlEnabled)
            assertEquals(true, server.bibleXmlEnabled)
            assertEquals(false, get().serverSettings.webPlannerEnabled)
        }
    }

    @Test
    fun `no address is offered while the server is stopped`() = runComposeUiTest {
        setContent { MaterialTheme { Column { BibleXmlSection(on, {}, "", {}) } } }

        onNodeWithText("Copy").assertDoesNotExist()
    }

    @Test
    fun `while it runs the localhost address is shown and copied, with no QR code`() = runComposeUiTest {
        var copied = ""
        setContent { MaterialTheme { Column { BibleXmlSection(on, {}, "http://studio-pc:8765", { copied = it }) } } }

        onNodeWithText("http://localhost:8765/api/live/bible.xml").assertIsDisplayed()
        onNodeWithText("QR").assertDoesNotExist()
        onNodeWithText("Copy").performClick()

        assertEquals("http://localhost:8765/api/live/bible.xml", copied)
    }
}
