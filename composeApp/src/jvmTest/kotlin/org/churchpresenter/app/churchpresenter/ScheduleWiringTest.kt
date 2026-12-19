@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import org.churchpresenter.canvas.SceneViewModel
import org.churchpresenter.core.models.io.LatestWriteQueue
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.schedule.SCHEDULE_ROW_CARD_TAG
import org.churchpresenter.server.ScheduleViewState
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.models.Presenting
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScheduleWiringTest : MainDesktopComposeHarness() {

    private val scenesFile get() = File(System.getProperty("user.home"), ".churchpresenter/scenes.json")

    @BeforeTest
    fun clearScenes() {
        scenesFile.delete()
    }

    @AfterTest
    fun removeScenes() {
        scenesFile.delete()
    }

    private fun ComposeUiTest.clickRow(label: String) {
        onAllNodes(hasText(label, substring = true) and hasAnyAncestor(hasTestTag(SCHEDULE_ROW_CARD_TAG)))[0]
            .performMouseInput { click(Offset(LABEL_START_PX, centerY)) }
        waitForIdle()
    }

    private fun Wiring.applied(base: AppSettings): AppSettings = settingsChanges.fold(base) { s, change -> change(s) }

    @Test
    fun `zooming the schedule in saves the larger zoom`() {
        val wiring = Wiring()
        val base = settings()
        root(base, wiring = wiring) { _ ->
            onAllNodes(hasContentDescription("Zoom In") and isEnabled())[0].performClick()
            waitForIdle()
        }
        assertTrue(wiring.applied(base).scheduleItemZoomPercent > base.scheduleItemZoomPercent)
    }

    @Test
    fun `clicking an announcement row loads it into the announcement settings`() {
        val wiring = Wiring()
        val base = settings()
        root(base, wiring = wiring) { actions ->
            actions.addAnnouncement(
                ScheduleItem.AnnouncementItem(id = "a", text = "Coffee after the service", textColor = "#FF0000"),
            )
            waitForIdle()
            clickRow("Coffee after the service")
        }
        val loaded = wiring.settingsChanges.map { it(base).announcementsSettings }
            .filter { it.text == "Coffee after the service" }
        assertEquals(listOf("#FF0000"), loaded.map { it.textColor })
    }

    @Test
    fun `clicking a ministry row opens no tab and changes no setting`() {
        val wiring = Wiring()
        root(wiring = wiring) { actions ->
            actions.addRow(ScheduleItem.MinistryItem(id = "m", title = "Prayer time"), null)
            actions.addAnnouncement(ScheduleItem.AnnouncementItem(id = "a", text = "Coffee after the service"))
            waitForIdle()
            val tabsBefore = wiring.tabChanges.size
            val settingsBefore = wiring.settingsChanges.size
            clickRow("Prayer time")
            assertEquals(tabsBefore, wiring.tabChanges.size)
            assertEquals(settingsBefore, wiring.settingsChanges.size)
            clickRow("Coffee after the service")
            assertTrue(wiring.settingsChanges.size > settingsBefore, "a row click does reach the screen")
        }
    }

    @Test
    fun `a row on the output is published as live, then done once cleared`() {
        val scene = SceneViewModel(LatestWriteQueue { task -> task.run() }).addScene("Opening")
        val presenter = PresenterManager()
        val wiring = Wiring()
        fun state() = wiring.scheduleViews.lastOrNull()?.singleOrNull()?.state
        root(wiring = wiring, presenterManager = presenter) { actions ->
            actions.addRow(ScheduleItem.SceneItem("c", scene.id, "Opening"), null)
            waitForIdle()
            assertEquals(ScheduleViewState.UPCOMING, state())

            actions.presentScene(scene.id)
            // The harness's go-live is a stub, so the output is switched here as the app would.
            runOnIdle { presenter.setPresentingMode(Presenting.CANVAS) }
            waitUntil(timeoutMillis = SETTLE_WAIT_MS) { state() == ScheduleViewState.LIVE }

            runOnIdle { presenter.setPresentingMode(Presenting.NONE) }
            waitUntil(timeoutMillis = SETTLE_WAIT_MS) { state() == ScheduleViewState.DONE }
        }
    }

    @Test
    fun `presenting a saved scene puts that scene on the output`() {
        val scene = SceneViewModel(LatestWriteQueue { task -> task.run() }).addScene("Opening")
        val presenter = PresenterManager()
        root(presenterManager = presenter) { actions ->
            actions.presentScene(scene.id)
            waitForIdle()
            assertEquals(scene.id, presenter.activeScene.value?.id)
        }
    }

    @Test
    fun `clicking a lower-third row puts its preset on the output`() {
        val folder = File(dir, "LowerThirds").apply { mkdirs() }
        File(folder, "Pastor.json").writeText("{}")
        val base = settings()
        val appSettings = base.copy(
            streamingSettings = base.streamingSettings.copy(lowerThirdFolder = folder.absolutePath),
        )
        val presenter = PresenterManager()
        root(appSettings, presenterManager = presenter) { actions ->
            val row = ScheduleItem.LowerThirdItem(
                id = "l",
                presetId = "p",
                presetLabel = "Pastor",
                pauseAtFrame = false,
                pauseDurationMs = 0,
            )
            actions.addRow(row, null)
            waitForIdle()
            onAllNodes(hasText("Pastor", substring = true) and hasAnyAncestor(hasTestTag(SCHEDULE_ROW_CARD_TAG)))[0]
                .performMouseInput { doubleClick(Offset(LABEL_START_PX, centerY)) }
            waitUntil(timeoutMillis = SETTLE_WAIT_MS) { presenter.currentLowerThirdName.value == "Pastor" }
            assertEquals("{}", presenter.lottieJsonContent.value)
        }
    }

    private companion object {
        const val LABEL_START_PX = 4f
        const val SETTLE_WAIT_MS = 5_000L
    }
}
