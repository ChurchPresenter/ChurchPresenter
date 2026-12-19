package org.churchpresenter.presenter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test
import kotlin.test.assertEquals

/** With crossfade on, words that replace ones a clear was fading out are not crossfaded from them. */
@OptIn(ExperimentalTestApi::class)
class ClearCutCrossfadeTest {

    private fun ComposeUiTest.shown(text: String) =
        onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    /** Changes the words, with or without a cut, and says whether the old ones are drawn a frame on. */
    private fun ComposeUiTest.oldStaysAfterChange(
        old: String,
        cutToo: Boolean,
        content: @Composable (changed: Boolean, cut: Int) -> Unit,
    ): Boolean {
        var changed by mutableStateOf(false)
        var cut by mutableIntStateOf(0)
        setContent { Box(Modifier.size(960.dp, 540.dp)) { content(changed, cut) } }
        waitForIdle()
        mainClock.autoAdvance = false
        runOnUiThread {
            changed = true
            if (cutToo) cut++
        }
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        return shown(old)
    }

    private fun verse(number: Int, text: String) =
        SelectedVerse(bookName = "John", chapter = 3, verseNumber = number, verseText = text)

    @Composable
    private fun Bible(changed: Boolean, cut: Int) = BiblePresenter(
        selectedVerses = listOf(
            if (changed) verse(17, "For God did not send") else verse(16, "For God so loved"),
        ),
        appSettings = AppSettings(),
        crossfadeEnabled = true,
        cut = cut,
    )

    @Composable
    private fun Song(changed: Boolean, cut: Int) = SongPresenter(
        lyricSection = LyricSection(
            header = if (changed) "[Chorus]" else "[Verse 1]",
            type = Constants.SECTION_TYPE_VERSE,
            lines = listOf(if (changed) "My chains are gone" else "Amazing grace"),
        ),
        appSettings = AppSettings(),
        crossfadeEnabled = true,
        cut = cut,
    )

    @Test
    fun `a verse change crossfades from the old verse`() = runComposeUiTest {
        assertEquals(
            true,
            oldStaysAfterChange("For God so loved", cutToo = false) { changed, cut ->
                Bible(changed, cut)
            },
        )
    }

    @Test
    fun `a cut draws the new verse without the old one`() = runComposeUiTest {
        assertEquals(
            false,
            oldStaysAfterChange("For God so loved", cutToo = true) { changed, cut ->
                Bible(changed, cut)
            },
        )
    }

    @Test
    fun `a section change crossfades from the old section`() = runComposeUiTest {
        assertEquals(
            true,
            oldStaysAfterChange("Amazing grace", cutToo = false) { changed, cut ->
                Song(changed, cut)
            },
        )
    }

    @Test
    fun `a cut draws the new section without the old one`() = runComposeUiTest {
        assertEquals(
            false,
            oldStaysAfterChange("Amazing grace", cutToo = true) { changed, cut ->
                Song(changed, cut)
            },
        )
    }
}
