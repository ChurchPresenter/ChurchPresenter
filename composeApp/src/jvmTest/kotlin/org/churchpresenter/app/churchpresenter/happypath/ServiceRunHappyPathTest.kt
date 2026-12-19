@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter.happypath

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import org.churchpresenter.bibletab.bibleFixture
import org.churchpresenter.bibletab.bibleSearch
import org.churchpresenter.schedule.SCHEDULE_ROW_CARD_TAG
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.songs.verseMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Songs tab's own Add to Schedule, as `:songs` tags it -- the rows carry one each too. */
private const val ADD_SELECTED_TAG = "songs_addSelectedToSchedule"

private const val HYMN_FIRST = "come thou fount of every blessing"
private const val HYMN_SECOND = "tune my heart to sing thy grace"
private const val CLOSING = "go now in peace and in the love of christ"
private const val JOHN_3_16 = "For God so loved the world."
private const val NOTICE = "Coffee and cake in the hall after the service"

/**
 * A whole Sunday morning, driven the way the operator drives it: the service is put together from
 * the tabs -- a song found in the library, a verse looked up by its reference, a notice typed -- and
 * then run from the schedule, one row after another, while the output is read the way the room sees it.
 *
 * The per-tab suites cover each tab on its own; what they cannot catch is a tab leaving the next one
 * in a state it cannot start from, or a row put live from the schedule not reaching the output. Only
 * the happy paths are here: this is the sequence the app exists to do every week.
 */
class ServiceRunHappyPathTest : HappyPathHarness() {

    private fun library(): AppSettings {
        song(1, "Come Thou Fount", listOf("Verse 1" to HYMN_FIRST, "Verse 2" to HYMN_SECOND))
        song(2, "Amazing Grace", listOf("Verse 1" to "amazing grace how sweet the sound"))
        song(3, "Benediction Song", listOf("Verse 1" to CLOSING))
        bible("test.spb", bibleFixture)
        return settings(
            Tabs.SONGS,
            Tabs.BIBLE,
            Tabs.ANNOUNCEMENTS,
            songSettings = verseMode(),
            bibleFile = "test.spb",
        )
    }

    // ── What the operator does ──────────────────────────────────────────────────────────────────

    /** Finds [title] in the Songs tab's list, selects it and adds it to the schedule. */
    private fun ComposeUiTest.addSong(title: String) {
        selectTab("Songs")
        clickText(title)
        onNodeWithTag(ADD_SELECTED_TAG).performClick()
        waitForIdle()
        await("the schedule holds \"$title\"") { scheduleShows(title) }
    }

    /** Looks [reference] up in the Bible tab, picks [verseLine] from the browser and schedules it. */
    private fun ComposeUiTest.addVerse(reference: String, verseLine: String, row: String) {
        selectTab("Bible")
        bibleSearch(reference)
        clickText(verseLine)
        clickTabControl("Add to Schedule")
        await("the schedule holds \"$row\"") { scheduleShows(row) }
    }

    /** Types [text] into the Announcements tab and schedules it. */
    private fun ComposeUiTest.addNotice(text: String) {
        selectTab("Announcements")
        onAllNodes(hasSetTextAction())[0].performTextReplacement(text)
        waitForIdle()
        clickTabControl("Add to Schedule")
        await("the schedule holds the notice") { scheduleShows(text.take(NOTICE_ROW_CHARS)) }
    }

    /** The schedule's rows from the top, read off the screen, for the [labels] it is expected to hold. */
    private fun ComposeUiTest.rowOrder(vararg labels: String): List<String> =
        labels.map { label ->
            label to onAllNodes(hasText(label, substring = true) and hasAnyAncestor(hasTestTag(SCHEDULE_ROW_CARD_TAG)))
                .fetchSemanticsNodes().first().boundsInRoot.top
        }.sortedBy { it.second }.map { it.first }

    private fun ComposeUiTest.awaitSong(app: HappyApp, line: String) {
        await("\"$line\" is the song on air") {
            app.presenter.slideContent.value == Presenting.LYRICS &&
                line in app.presenter.displayedLyricSection.value.lines.joinToString()
        }
        awaitOnOutput(app, line)
    }

    private fun ComposeUiTest.putTogetherTheService() {
        addSong("Come Thou Fount")
        addVerse("John 3:16", "16. $JOHN_3_16", "John 3:16")
        addNotice(NOTICE)
        addSong("Benediction Song")
    }

    // ── A service ───────────────────────────────────────────────────────────────────────────────

    @Test
    fun `a service is built from the tabs and run from the schedule top to bottom`() = happyPath(library()) { app ->
        putTogetherTheService()

        assertEquals(4, app.schedule().size)
        assertEquals(
            listOf("Come Thou Fount", "John 3:16", NOTICE.take(NOTICE_ROW_CHARS), "Benediction Song"),
            rowOrder("Come Thou Fount", "John 3:16", NOTICE.take(NOTICE_ROW_CHARS), "Benediction Song"),
            "the rows are in the order they were added",
        )

        takeRowLive("Come Thou Fount")
        awaitSong(app, HYMN_FIRST)
        press(Key.DirectionDown)
        awaitSong(app, HYMN_SECOND)

        takeRowLive("John 3:16")
        await("the verse is on air") {
            app.presenter.slideContent.value == Presenting.BIBLE &&
                app.presenter.selectedVerses.value.singleOrNull()?.verseNumber == 16
        }
        awaitOnOutput(app, JOHN_3_16)

        takeRowLive(NOTICE.take(NOTICE_ROW_CHARS))
        await("the notice is on air") { app.presenter.isLive(Presenting.ANNOUNCEMENTS) }
        awaitOnOutput(app, NOTICE)

        takeRowLive("Benediction Song")
        awaitSong(app, CLOSING)

        clickTabControl("Clear Display")
        await("the room is blank") { !app.presenter.anythingLive }
        assertFalse(CLOSING in outputText(app), "nothing is left on the screen after the service")
    }

    @Test
    fun `the running order is changed in the middle of the service`() = happyPath(library()) { app ->
        putTogetherTheService()
        takeRowLive("Come Thou Fount")
        awaitSong(app, HYMN_FIRST)

        // The sermon runs long: the benediction moves up past the notice and the verse is dropped.
        clickOnScheduleRow("Benediction Song", "Move Up")
        await("the benediction is above the notice") {
            rowOrder("Benediction Song", NOTICE.take(NOTICE_ROW_CHARS)).first() == "Benediction Song"
        }
        clickOnScheduleRow("John 3:16", "Remove")
        await("the verse row is gone") { app.schedule().size == 3 }

        assertTrue(app.presenter.isLive(Presenting.LYRICS), "changing the order does not disturb what is on air")
        awaitOnOutput(app, HYMN_FIRST)

        takeRowLive("Benediction Song")
        awaitSong(app, CLOSING)
    }

    private companion object {
        /** How much of a notice its schedule row is matched by: the row may shorten a long one. */
        const val NOTICE_ROW_CHARS = 20
    }
}
