@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.announcements

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import org.churchpresenter.settings.AnnouncementsSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.models.Presenting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Go Live from each timer mode, and what makes a timer worth scheduling.
 *
 * Go Live restarts the Specific Time and Clock tickers (the play button only previews) and puts the
 * clock's own text on screen, where a countdown puts its formatted time. A timer is worth scheduling
 * when any one of its fields has a value, or the mode has content of its own.
 */
class AnnouncementsTabGoLiveModesTest {

    @Test
    fun `going live in Specific Time starts it for its target and puts the time on screen`() =
        announcementsTab(
            initial = AnnouncementsSettings(
                timerMode = Constants.TIMER_MODE_CLOCK,
                targetHour = 9,
                targetMinute = 30,
                targetSecond = 15,
            ),
        ) { presenter, _ ->
            timerButton(AnnouncementLabel.GO_LIVE).performClick()
            waitForIdle()

            assertEquals(listOf("specificTime 9:30:15"), presenter.started)
            assertTrue(presenter.announcementTickerLive.value, "the ticker is live")
            assertEquals(Presenting.ANNOUNCEMENTS, presenter.onAir.value)
        }

    @Test
    fun `going live on the Clock starts it in its chosen format`() =
        announcementsTab(
            initial = AnnouncementsSettings(
                timerMode = Constants.TIMER_MODE_CLOCK_DISPLAY,
                liveClockFormat = "HH:mm",
            ),
        ) { presenter, _ ->
            timerButton(AnnouncementLabel.GO_LIVE).performClick()
            waitForIdle()

            assertEquals(listOf("clock HH:mm"), presenter.started)
            assertTrue(presenter.announcementTickerLive.value, "the ticker is live")
            assertEquals(Presenting.ANNOUNCEMENTS, presenter.onAir.value)
        }

    @Test
    fun `going live on a countdown starts no ticker of its own`() =
        announcementsTab(initial = AnnouncementsSettings(timerMinutes = 5)) { presenter, _ ->
            timerButton(AnnouncementLabel.GO_LIVE).performClick()
            waitForIdle()

            assertTrue(presenter.started.isEmpty(), "only Specific Time and the Clock restart on Go Live")
            assertTrue(presenter.announcementTickerLive.value)
        }

    @Test
    fun `hours alone make a countdown worth scheduling`() =
        announcementsTab(initial = AnnouncementsSettings(timerHours = 1, timerMinutes = 0, timerSeconds = 0)) { _, _ ->
            timerButton(AnnouncementLabel.ADD_TO_SCHEDULE).assertIsEnabled()
        }

    @Test
    fun `minutes alone make a countdown worth scheduling`() =
        announcementsTab(initial = AnnouncementsSettings(timerHours = 0, timerMinutes = 2, timerSeconds = 0)) { _, _ ->
            timerButton(AnnouncementLabel.ADD_TO_SCHEDULE).assertIsEnabled()
        }

    @Test
    fun `seconds alone make a countdown worth scheduling`() =
        announcementsTab(initial = AnnouncementsSettings(timerHours = 0, timerMinutes = 0, timerSeconds = 9)) { _, _ ->
            timerButton(AnnouncementLabel.ADD_TO_SCHEDULE).assertIsEnabled()
        }

    @Test
    fun `an empty countdown cannot be started`() =
        announcementsTab(initial = AnnouncementsSettings(timerHours = 0, timerMinutes = 0, timerSeconds = 0)) { _, _ ->
            timerButton(AnnouncementLabel.START).assertIsNotEnabled()
        }

    @Test
    fun `a running countdown shows the time the output is counting, not the one it started with`() =
        announcementsTab(initial = AnnouncementsSettings(timerMinutes = 5)) { presenter, _ ->
            annButton(AnnouncementLabel.START).performClick()
            waitForIdle()
            presenter.timerRemainingSeconds.value = 42
            waitForIdle()

            assertTrue(onAllNodesWithText("00:42").fetchSemanticsNodes().isNotEmpty(), "the output's time is shown")
        }

    @Test
    fun `starting the Clock previews it in its format without going live`() =
        announcementsTab(
            initial = AnnouncementsSettings(
                timerMode = Constants.TIMER_MODE_CLOCK_DISPLAY,
                liveClockFormat = "HH:mm:ss",
            ),
        ) { presenter, _ ->
            annButton(AnnouncementLabel.START).performClick()
            waitForIdle()

            assertEquals(listOf("clock HH:mm:ss"), presenter.started)
            assertTrue(hasAnnButton(AnnouncementLabel.PAUSE), "it is running")
            assertFalse(presenter.announcementTickerLive.value, "the play key only previews")
        }

    @Test
    fun `starting a Specific Time previews it without going live`() =
        announcementsTab(
            initial = AnnouncementsSettings(timerMode = Constants.TIMER_MODE_CLOCK, targetHour = 23),
        ) { presenter, _ ->
            annButton(AnnouncementLabel.START).performClick()
            waitForIdle()

            assertEquals(1, presenter.started.size)
            assertTrue(presenter.started.single().startsWith("specificTime 23:"))
            assertFalse(presenter.announcementTickerLive.value, "the play key only previews")
        }
}
