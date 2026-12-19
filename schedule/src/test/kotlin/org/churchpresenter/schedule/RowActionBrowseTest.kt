@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.schedule

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.schedule.TimerModes
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.showcontrol.Action
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class RowActionBrowseTest {

    private val song = ScheduleItem.SongItem("s1", 1, "Amazing Grace", "Hymns", "Hymns::1")
    private val chooser = mockk<FileChooser>()
    private var saved: List<Action>? = null

    @BeforeTest
    fun setUp() {
        mockkObject(FileChooser.Companion)
        coEvery { FileChooser.platformInstance } returns chooser
    }

    @AfterTest
    fun tearDown() {
        unmockkObject(FileChooser.Companion)
    }

    private fun editor(actions: List<Action>, block: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalTwentyFourHourClock provides true) {
                MaterialTheme {
                    Box(Modifier.size(900.dp, 1400.dp)) {
                        RowActionsDialogContent(song, actions, listOf(song), ActionChoices(), { saved = it }, {})
                    }
                }
            }
        }
        block()
    }

    private fun ComposeUiTest.save(): List<Action> {
        onNodeWithTag(ROW_ACTIONS_SAVE_TAG).performClick()
        waitForIdle()
        return checkNotNull(saved)
    }

    @Test
    fun `Browse starts where the path set is, and a pick is taken while a cancel leaves it`() {
        val picked: Path = Path("/services/Sunday.cps")
        coEvery { chooser.chooseSingle(null, any(), any(), false) } returns picked
        coEvery { chooser.chooseSingle(Path("/pics"), any(), any(), false) } returns null
        coEvery { chooser.chooseSingle(Path("/pics/Easter"), any(), any(), true) } returns null
        val steps = listOf(
            Action.LoadSchedule(),
            Action.ShowPictureFile("/pics/logo.png"),
            Action.OpenPictures("/pics/Easter"),
        )
        editor(steps) {
            val browse = onAllNodesWithText("Browse...")
            browse[0].performClick()
            waitForIdle()
            browse[1].performClick()
            waitForIdle()
            browse[2].performClick()
            waitForIdle()
            assertEquals(
                listOf(
                    Action.LoadSchedule(picked.toAbsolutePath().toString()),
                    Action.ShowPictureFile("/pics/logo.png"),
                    Action.OpenPictures("/pics/Easter"),
                ),
                save(),
            )
        }
        coVerify { chooser.chooseSingle(Path("/pics/Easter"), any(), any(), true) }
    }

    @Test
    fun `every path step takes what Browse picks`() {
        val picked: Path = Path("/picked/thing")
        coEvery { chooser.chooseSingle(any(), any(), any(), any()) } returns picked
        val steps = listOf(
            Action.OpenMedia(),
            Action.ShowMedia(),
            Action.ShowPictures(),
            Action.OpenPresentation(),
            Action.ShowPresentation(),
            Action.PlaySound(),
            Action.AddToSchedule("file", ""),
        )
        editor(steps) {
            val count = onAllNodesWithText("Browse...").fetchSemanticsNodes().size
            assertEquals(steps.size, count)
            repeat(count) { i ->
                onAllNodesWithText("Browse...")[i].performScrollTo().performClick()
                waitForIdle()
            }
            val path = picked.toAbsolutePath().toString()
            assertEquals(
                listOf(
                    Action.OpenMedia(path),
                    Action.ShowMedia(path),
                    Action.ShowPictures(path),
                    Action.OpenPresentation(path),
                    Action.ShowPresentation(path),
                    Action.PlaySound(path),
                    Action.AddToSchedule("file", path),
                ),
                save(),
            )
        }
    }

    @Test
    fun `a timer counts seconds typed, keeps them past what is not a number, and takes a time to count to`() =
        editor(listOf(Action.Timer(TimerModes.DURATION, 60), Action.Timer(TimerModes.CLOCK))) {
            fun type(field: String, text: String) {
                onAllNodes(hasSetTextAction() and hasAnyAncestor(hasTestTag(rowActionFieldTag(field))))[0]
                    .performTextReplacement(text)
                waitForIdle()
            }
            type("Seconds", "soon")
            assertEquals(Action.Timer(TimerModes.DURATION, 60), save()[0])
            type("Seconds", "90")
            val until = onNodeWithText("UNTIL (HH:MM)")
            until.requestFocus()
            waitForIdle()
            listOf(Key.One, Key.Zero, Key.Three, Key.Zero).forEach { key -> until.performKeyInput { pressKey(key) } }
            waitForIdle()
            assertEquals(
                listOf(Action.Timer(TimerModes.DURATION, 90), Action.Timer(TimerModes.CLOCK, until = "10:30")),
                save(),
            )
        }

    @Test
    fun `a step with nothing set says nothing more on its chip`() {
        var shown = emptyList<String>()
        runComposeUiTest {
            setContent {
                shown = listOf(
                    Action.AtemTransition(style = ""), Action.VmixFunction(function = ""), Action.SendOsc("/go"),
                    Action.Message(template = "", text = "Hi"), Action.Message(template = "Nursery"),
                ).map { actionDetail(it, emptyList()) }
            }
            waitForIdle()
        }
        assertEquals(listOf("", "", "/go", "Hi", "Nursery"), shown)
    }
}
