package org.churchpresenter.app.churchpresenter

import androidx.compose.ui.Alignment
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPosition
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals

/** Longer than a message is up. */
private const val PAST_ONE_MESSAGE_MS = 3_100L

@OptIn(ExperimentalTestApi::class)
class SplashContentTest {

    @Test
    fun `the splash names the app and, in another language, says it is loading`() = runComposeUiTest {
        setContent { SplashContent(language = "de") }

        onNodeWithText("Church Presenter").assertIsDisplayed()
        onNodeWithText("Loading...").assertIsDisplayed()
    }

    @Test
    fun `in English the messages take turns, starting where asked and going round`() = runComposeUiTest {
        setContent { SplashContent(language = "en", firstMessage = SPLASH_MESSAGES.lastIndex) }

        onNodeWithText("Watering the sanctuary plants…").assertIsDisplayed()
        mainClock.advanceTimeBy(PAST_ONE_MESSAGE_MS, ignoreFrameDuration = true)
        onNodeWithText("Warming up the organ…").assertIsDisplayed()
    }

    @Test
    fun `the loading screen takes the launch splash's place, or the middle without one`() {
        assertEquals(WindowPosition(740.dp, 470.dp), splashPosition(Rectangle(740, 470, 440, 140)))
        assertEquals(WindowPosition(Alignment.Center), splashPosition(null))
        // At 150% the launcher reports physical pixels and the window is placed in dp.
        assertEquals(WindowPosition(740.dp, 470.dp), splashPosition(Rectangle(1110, 705, 440, 140), 1.5f))
    }

    @Test
    fun `with no launch splash there is nowhere to take over from`() {
        assertEquals(null, launchSplashBounds())
    }
}
