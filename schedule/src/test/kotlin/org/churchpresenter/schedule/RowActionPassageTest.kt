@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.schedule

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.showcontrol.Action
import kotlin.test.Test
import kotlin.test.assertEquals

class RowActionPassageTest {

    private val song = ScheduleItem.SongItem("s1", 1, "Amazing Grace", "Hymns", "Hymns::1")

    private val books = listOf(
        PassageBook("Genesis", listOf(31, 25)),
        PassageBook("Song", listOf(5)),
        PassageBook("Song of Songs", listOf(17, 17)),
        PassageBook("John", listOf(51, 25, 36)),
    )

    private class Seen {
        var saved: List<Action>? = null
    }

    private fun editor(action: Action, block: ComposeUiTest.(Seen) -> Unit) = runComposeUiTest {
        val seen = Seen()
        setContent {
            MaterialTheme {
                Box(Modifier.size(900.dp, 1400.dp)) {
                    RowActionsDialogContent(
                        song,
                        listOf(action),
                        listOf(song),
                        ActionChoices(passageBooks = books),
                        { seen.saved = it },
                        {},
                    )
                }
            }
        }
        block(seen)
    }

    private fun ComposeUiTest.save(seen: Seen): Action {
        onNodeWithTag(ROW_ACTIONS_SAVE_TAG).performClick()
        waitForIdle()
        return checkNotNull(seen.saved).single()
    }

    private fun ComposeUiTest.pick(field: String, option: String) {
        onNodeWithTag(rowActionFieldTag(field)).performScrollTo().performClick()
        waitForIdle()
        onAllNodes(hasText(option)).onLast().performClick()
        waitForIdle()
    }

    @Test
    fun `a reference names its book by the longest name it starts with, any case`() {
        assertEquals(Triple(2, 2, 4), passageOf("Song of Songs 2:4", books))
        assertEquals(Triple(1, 1, 3), passageOf("song 1:3", books))
        assertEquals(Triple(3, 3, 16), passageOf(" john 3:16 ", books))
    }

    @Test
    fun `numbers past a book's end are kept to it, and what names nothing starts at the beginning`() {
        assertEquals(Triple(3, 3, 36), passageOf("John 9:99", books))
        assertEquals(Triple(3, 1, 1), passageOf("John", books))
        assertEquals(Triple(0, 1, 1), passageOf("", books))
        assertEquals(Triple(0, 1, 1), passageOf("Genesis 0:0", books))
        assertEquals(Triple(0, 1, 1), passageOf("Nowhere 4:2", books))
    }

    @Test
    fun `a book with no chapters known still reads as its first verse`() {
        val empty = listOf(PassageBook("Obadiah", emptyList()))
        assertEquals(Triple(0, 1, 1), passageOf("Obadiah 4:9", empty))
    }

    @Test
    fun `a passage reads as the Bible tab takes it`() {
        assertEquals("John 3:16", passageReference(books, 3, 3, 16))
        assertEquals("Song of Songs 1:1", passageReference(books, 2, 1, 1))
    }

    @Test
    fun `a passage is picked by book, chapter and verse, each new book or chapter starting over`() =
        editor(Action.ShowPassage("Genesis 2:5")) { seen ->
            onNodeWithTag(rowActionFieldTag("Passage")).assertDoesNotExist()
            pick("Book", "John")
            assertEquals(Action.ShowPassage("John 1:1"), save(seen))
            pick("Chapter", "3")
            assertEquals(Action.ShowPassage("John 3:1"), save(seen))
            pick("Verse", "2")
            assertEquals(Action.ShowPassage("John 3:2"), save(seen))
        }

    @Test
    fun `every on-off step starts switched on`() {
        val switches = listOf(
            ActionKind.MEDIA_MUTE, ActionKind.MEDIA_SUBTITLES, ActionKind.MEDIA_LOOP, ActionKind.PRESENTATION_BLANK,
            ActionKind.PRESENTATION_LOOP, ActionKind.CAPTIONS, ActionKind.OUTPUT_SWITCH, ActionKind.OBS_STREAM,
            ActionKind.OBS_RECORD, ActionKind.BLACKOUT, ActionKind.HOLD_SCREEN,
        )
        assertEquals(
            listOf(
                Action.MediaMute(true), Action.MediaSubtitles(true), Action.MediaLoop(true),
                Action.PresentationBlank(true), Action.PresentationLoop(true), Action.Captions(true),
                Action.SwitchOutput(on = true), Action.ObsStream(true),
                Action.ObsRecord(true), Action.Blackout(true), Action.HoldScreen(on = true),
            ),
            switches.map { newAction(it, ActionChoices(), emptyList()) },
        )
    }
}
