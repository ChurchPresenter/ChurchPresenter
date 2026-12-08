@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.sharedui.composables

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

/** The copy-link key hands its address to the caller instead of writing to the clipboard itself. */
class CopyLinkIconButtonTest {

    @Test
    fun `pressing it copies the address it was given`() = runDesktopComposeUiTest {
        val copied = mutableListOf<String>()
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) {
                CopyLinkIconButton(url = "http://192.168.1.5:8080", onCopy = { copied += it })
            }
        }

        onNodeWithContentDescription("Copy link").performClick()
        waitForIdle()

        assertEquals(listOf("http://192.168.1.5:8080"), copied)
    }
}
