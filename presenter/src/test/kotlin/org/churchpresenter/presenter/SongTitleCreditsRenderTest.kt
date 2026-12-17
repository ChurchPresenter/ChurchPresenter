package org.churchpresenter.presenter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SongLayoutExtras
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.SongTitleCredits
import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test

/**
 * What the title line of a lyric page carries when the profile asks for it: who wrote the song, in
 * a line of its own under the title, and the holy names raised in the words as they are drawn.
 */
@OptIn(ExperimentalTestApi::class)
class SongTitleCreditsRenderTest {

    private fun verse(vararg lines: String) = LyricSection(
        header = "[Verse 1]",
        title = "Amazing Grace",
        author = "John Newton",
        composer = "William Walker",
        type = Constants.SECTION_TYPE_VERSE,
        lines = lines.toList(),
    )

    private fun settings(
        credits: SongTitleCredits = SongTitleCredits(),
        holyNames: Boolean = false,
    ) = AppSettings(
        songSettings = SongSettings(
            titleDisplay = Constants.EVERY_PAGE,
            layoutExtras = SongLayoutExtras(titleCredits = credits, capitalizeHolyNames = holyNames),
        ),
    )

    private fun ComposeUiTest.draw(content: @Composable () -> Unit) {
        TestSingletons.latchSkikoHostOs()
        setContent { Box(Modifier.size(960.dp, 540.dp).background(Color.Black)) { content() } }
    }

    @Test
    fun `the title carries the author and composer under it when both are asked for`() = runComposeUiTest {
        draw {
            SongPresenter(
                lyricSection = verse("Amazing grace"),
                appSettings = settings(SongTitleCredits(showAuthor = true, showComposer = true)),
            )
        }
        onNodeWithText("John Newton · William Walker", substring = true).assertExists()
    }

    @Test
    fun `a credits line in a face of its own is drawn, and one in the title's face when blank`() = runComposeUiTest {
        draw {
            SongPresenter(
                lyricSection = verse("Amazing grace"),
                appSettings = settings(SongTitleCredits(showAuthor = true, fontType = "Serif", fontSize = 20)),
            )
        }
        onNodeWithText("John Newton", substring = true).assertExists()
    }

    @Test
    fun `the credits ride under the title on a lower third as well`() = runComposeUiTest {
        draw {
            SongPresenter(
                lyricSection = verse("Amazing grace"),
                appSettings = settings(SongTitleCredits(showComposer = true)),
                isLowerThird = true,
            )
        }
        onNodeWithText("William Walker", substring = true).assertExists()
    }

    @Test
    fun `without credits asked for the title stands alone`() = runComposeUiTest {
        draw { SongPresenter(lyricSection = verse("Amazing grace"), appSettings = settings()) }
        onNodeWithText("John Newton", substring = true).assertDoesNotExist()
    }

    @Test
    fun `holy names written in lowercase are raised in the words when the profile asks`() = runComposeUiTest {
        draw {
            SongPresenter(lyricSection = verse("praise the lord and god"), appSettings = settings(holyNames = true))
        }
        onNodeWithText("praise the Lord and God", substring = true).assertExists()
    }

    @Test
    fun `holy names are left as written when the profile does not ask`() = runComposeUiTest {
        draw { SongPresenter(lyricSection = verse("praise the lord and god"), appSettings = settings()) }
        onNodeWithText("praise the lord and god", substring = true).assertExists()
    }

    @Test
    fun `switching holy names on or off changes the words at once, without reopening the slide`() = runComposeUiTest {
        val current = androidx.compose.runtime.mutableStateOf(settings(holyNames = false))
        draw { SongPresenter(lyricSection = verse("praise god"), appSettings = current.value) }
        onNodeWithText("praise god", substring = true).assertExists()

        current.value = settings(holyNames = true)
        waitForIdle()
        onNodeWithText("praise God", substring = true).assertExists()

        current.value = settings(holyNames = false)
        waitForIdle()
        onNodeWithText("praise god", substring = true).assertExists()
    }

    @Test
    fun `an edit to the list of holy names is used on the next frame`() = runComposeUiTest {
        fun withNames(vararg names: String) = AppSettings(
            songSettings = SongSettings(
                layoutExtras = SongLayoutExtras(capitalizeHolyNames = true, holyNames = names.toList()),
            ),
        )
        val current = androidx.compose.runtime.mutableStateOf(withNames("God"))
        draw { SongPresenter(lyricSection = verse("the shepherd and god"), appSettings = current.value) }
        onNodeWithText("the shepherd and God", substring = true).assertExists()

        current.value = withNames("God", "Shepherd")
        waitForIdle()
        onNodeWithText("the Shepherd and God", substring = true).assertExists()
    }

    @Test
    fun `turning the credits on or off redraws the title line`() = runComposeUiTest {
        val current = androidx.compose.runtime.mutableStateOf(settings())
        draw { SongPresenter(lyricSection = verse("Amazing grace"), appSettings = current.value) }
        onNodeWithText("John Newton", substring = true).assertDoesNotExist()

        current.value = settings(SongTitleCredits(showAuthor = true))
        waitForIdle()
        onNodeWithText("John Newton", substring = true).assertExists()

        current.value = settings(SongTitleCredits(showAuthor = true, fontType = "Serif"))
        waitForIdle()
        onNodeWithText("John Newton", substring = true).assertExists()

        current.value = settings()
        waitForIdle()
        onNodeWithText("John Newton", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the credits ride under a title that shares its row with the song number`() = runComposeUiTest {
        val withNumber = AppSettings(
            songSettings = SongSettings(
                titleDisplay = Constants.EVERY_PAGE,
                songNumberPosition = Constants.ABOVE_VERSE,
                songNumberCorner = Constants.NONE,
                titlePosition = Constants.ABOVE_VERSE,
                layoutExtras = SongLayoutExtras(titleCredits = SongTitleCredits(showAuthor = true)),
            ),
        )
        draw {
            SongPresenter(lyricSection = verse("Amazing grace").copy(songNumber = 42), appSettings = withNumber)
        }
        onNodeWithText("John Newton", substring = true).assertExists()
        onNodeWithText("42", substring = true).assertExists()
    }

    @Test
    fun `auto fit leaves room under the title for the credits line`() = runComposeUiTest {
        val fitted = AppSettings(
            songSettings = SongSettings(
                titleDisplay = Constants.EVERY_PAGE,
                lyricsFontSizeAutoFit = true,
                layoutExtras = SongLayoutExtras(titleCredits = SongTitleCredits(showAuthor = true, fontSize = 30)),
            ),
        )
        val sections = listOf(verse("Amazing grace how sweet the sound that saved a wretch like me"))
        draw { SongPresenter(lyricSection = sections.first(), allLyricSections = sections, appSettings = fitted) }
        onNodeWithText("John Newton", substring = true).assertExists()
    }
}
